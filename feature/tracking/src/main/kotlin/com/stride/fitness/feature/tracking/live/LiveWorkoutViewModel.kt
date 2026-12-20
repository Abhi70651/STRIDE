package com.stride.fitness.feature.tracking.live

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.stride.fitness.core.common.units.UnitSystem
import com.stride.fitness.core.tracking.LocationProvider
import com.stride.fitness.core.tracking.TrackingController
import com.stride.fitness.core.tracking.TrackingEngine
import com.stride.fitness.core.tracking.model.TrackingState
import com.stride.fitness.domain.model.ActivityType
import com.stride.fitness.domain.repository.UserProfileRepository
import com.stride.fitness.feature.tracking.navigation.LiveWorkoutDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Something the user must do before recording can start or resume. */
enum class LocationPrompt {
    /** Ask for precise location (system dialog). */
    REQUEST_PERMISSION,

    /** Only approximate location was granted. */
    APPROXIMATE_ONLY,

    /** Denied with "don't ask again": only app settings can fix it. */
    PERMISSION_BLOCKED,

    /** Location services are switched off. */
    LOCATION_OFF,

    /** The platform refused to start the service (app was not in the foreground). */
    START_REFUSED,
}

/** What the prompt was for, so granting it continues the right action. */
enum class PendingAction { START, RESUME }

data class LiveWorkoutUiState(
    val tracking: TrackingState = TrackingState(),
    val units: UnitSystem = UnitSystem.METRIC,
    val prompt: LocationPrompt? = null,
    /** A start was requested and is being processed by the service. */
    val isStarting: Boolean = false,
)

@HiltViewModel
class LiveWorkoutViewModel @Inject constructor(
    private val engine: TrackingEngine,
    private val controller: TrackingController,
    private val locationProvider: LocationProvider,
    private val savedStateHandle: SavedStateHandle,
    userProfileRepository: UserProfileRepository,
) : ViewModel() {

    private val startActivityType: ActivityType? = savedStateHandle.toRoute<LiveWorkoutDestination>().startActivityType
        ?.let { name -> ActivityType.entries.firstOrNull { it.name == name } }

    /** Persisted so a recreated screen (rotation, process death) never starts a second workout. */
    private var startConsumed: Boolean
        get() = savedStateHandle[KEY_START_CONSUMED] ?: false
        set(value) {
            savedStateHandle[KEY_START_CONSUMED] = value
        }

    private val prompt = MutableStateFlow<LocationPrompt?>(null)
    private val isStarting = MutableStateFlow(startActivityType != null && !startConsumed)
    private var pendingAction = if (startActivityType != null) PendingAction.START else PendingAction.RESUME

    private val units = userProfileRepository.observeProfile().map { it.preferredUnits }.catch { emit(UnitSystem.METRIC) }

    val uiState: StateFlow<LiveWorkoutUiState> =
        combine(engine.state, units, prompt, isStarting) { tracking, units, prompt, starting ->
            LiveWorkoutUiState(tracking, units, prompt, starting && !tracking.hasSession && tracking.error == null)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LiveWorkoutUiState(engine.state.value))

    init {
        // A session interrupted by process death is shown (paused) instead of being lost.
        engine.recoverUnfinished()
    }

    /** Called whenever the screen becomes visible (also after returning from settings). */
    fun onScreenVisible() {
        if (pendingAction == PendingAction.START && startActivityType != null && !startConsumed) {
            tryStart(startActivityType)
        } else if (prompt.value == LocationPrompt.LOCATION_OFF && locationProvider.isLocationEnabled()) {
            prompt.value = null
        }
    }

    private fun tryStart(activityType: ActivityType) {
        if (!checkLocationReady(PendingAction.START)) return
        startConsumed = true
        isStarting.value = true
        if (!controller.startWorkout(activityType)) {
            startConsumed = false
            isStarting.value = false
            prompt.value = LocationPrompt.START_REFUSED
        }
    }

    /** @return true when permission and location services allow recording now. */
    private fun checkLocationReady(action: PendingAction): Boolean {
        pendingAction = action
        val missing = when {
            !locationProvider.hasPreciseLocationPermission() -> prompt.value.takeIf {
                it == LocationPrompt.PERMISSION_BLOCKED || it == LocationPrompt.APPROXIMATE_ONLY
            } ?: LocationPrompt.REQUEST_PERMISSION
            !locationProvider.isLocationEnabled() -> LocationPrompt.LOCATION_OFF
            else -> null
        }
        prompt.value = missing
        return missing == null
    }

    /**
     * Result of the system permission dialog.
     * @param approximateOnly coarse granted, fine denied.
     * @param blocked denied and the system will no longer show the dialog.
     */
    fun onPermissionResult(fineGranted: Boolean, approximateOnly: Boolean, blocked: Boolean) {
        if (fineGranted) {
            prompt.value = null
            retryPendingAction()
            return
        }
        prompt.value = when {
            approximateOnly -> LocationPrompt.APPROXIMATE_ONLY
            blocked -> LocationPrompt.PERMISSION_BLOCKED
            else -> LocationPrompt.REQUEST_PERMISSION
        }
    }

    fun retryPendingAction() {
        when (pendingAction) {
            PendingAction.START -> startActivityType?.takeIf { !startConsumed }?.let(::tryStart)
            PendingAction.RESUME -> resume()
        }
    }

    fun dismissPrompt() {
        prompt.value = null
    }

    fun pause() {
        engine.pause()
    }

    fun resume() {
        if (!checkLocationReady(PendingAction.RESUME)) return
        // Always through the service: a recovered session has no service running yet.
        if (!controller.resumeWorkout()) prompt.value = LocationPrompt.START_REFUSED
    }

    fun finish() {
        engine.finish()
    }

    fun discard() {
        engine.discard()
    }

    fun clearError() {
        engine.clearError()
    }

    /** The saved workout is being shown; the engine can return to idle. */
    fun onSavedWorkoutShown() {
        isStarting.value = false
        engine.acknowledgeCompletion()
    }

    private companion object {
        const val KEY_START_CONSUMED = "start_consumed"
    }
}
