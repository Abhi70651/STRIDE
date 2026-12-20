package com.stride.fitness.feature.activityselection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stride.fitness.core.common.units.UnitSystem
import com.stride.fitness.core.tracking.TrackingEngine
import com.stride.fitness.core.tracking.model.TrackingState
import com.stride.fitness.core.tracking.model.TrackingStatus
import com.stride.fitness.domain.model.ActivityType
import com.stride.fitness.domain.repository.SettingsRepository
import com.stride.fitness.domain.repository.UserProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** A recording that exists right now (active, paused or recovered after a crash). */
data class SessionSummary(
    val activityType: ActivityType,
    val isPaused: Boolean,
    val isRecovered: Boolean,
    val distanceM: Double,
    val elapsedMs: Long,
)

data class TrackUiState(
    val activities: List<ActivityType> = ActivityType.entries,
    val selected: ActivityType? = null,
    val units: UnitSystem = UnitSystem.METRIC,
    /** Non-null while a session exists: starting another one is not offered. */
    val session: SessionSummary? = null,
    /** Set when a workout was finished (e.g. from the notification) and not yet viewed. */
    val savedWorkoutId: Long? = null,
)

@HiltViewModel
class TrackViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val trackingEngine: TrackingEngine,
    userProfileRepository: UserProfileRepository,
) : ViewModel() {

    private val selected = settingsRepository.observeSettings()
        .map<_, ActivityType?> { it.lastActivityType }
        .catch { emit(ActivityType.RUNNING) }

    private val units = userProfileRepository.observeProfile().map { it.preferredUnits }.catch { emit(UnitSystem.METRIC) }

    val uiState: StateFlow<TrackUiState> = combine(selected, units, trackingEngine.state) { selected, units, tracking ->
        TrackUiState(selected = selected, units = units, session = tracking.toSummary(), savedWorkoutId = tracking.completedWorkoutId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TrackUiState())

    init {
        // Surfaces a session interrupted by process death (shown paused, never auto-restarted).
        trackingEngine.recoverUnfinished()
    }

    /** Remembers the choice so the next session starts with the same activity preselected. */
    fun selectActivity(activityType: ActivityType) {
        viewModelScope.launch { settingsRepository.setLastActivityType(activityType) }
    }

    /** The saved workout's summary was opened from here. */
    fun onSavedWorkoutOpened() {
        trackingEngine.acknowledgeCompletion()
    }

    private fun TrackingState.toSummary(): SessionSummary? {
        val type = activityType ?: return null
        if (!hasSession) return null
        return SessionSummary(
            activityType = type,
            isPaused = status != TrackingStatus.ACTIVE,
            isRecovered = isRecovered,
            distanceM = metrics.distanceM,
            elapsedMs = metrics.elapsedMs,
        )
    }
}
