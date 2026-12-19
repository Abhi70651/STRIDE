package com.stride.fitness.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stride.fitness.core.common.units.MetricConversions
import com.stride.fitness.core.common.units.UnitSystem
import com.stride.fitness.domain.model.UserProfile
import com.stride.fitness.domain.repository.SettingsRepository
import com.stride.fitness.domain.repository.UserProfileRepository
import com.stride.fitness.domain.usecase.ProfileValidationError
import com.stride.fitness.domain.usecase.ProfileValidationException
import com.stride.fitness.domain.usecase.UpdateUserProfileUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

/** Text-field draft; values are parsed only when the user taps Save. */
data class ProfileForm(
    val displayName: String = "",
    val weightKg: String = "",
    val heightCm: String = "",
    /** Expressed in the user's distance unit (km or mi). */
    val weeklyGoal: String = "",
)

enum class FormField { NAME, WEIGHT, HEIGHT, GOAL }

enum class FieldError { INVALID_NUMBER, OUT_OF_RANGE, TOO_LONG }

enum class SaveStatus { IDLE, SAVING, SAVED, FAILED }

data class ProfileUiState(
    val isLoading: Boolean = true,
    val form: ProfileForm = ProfileForm(),
    val errors: Map<FormField, FieldError> = emptyMap(),
    val units: UnitSystem = UnitSystem.METRIC,
    val voiceCoach: Boolean = false,
    val autoPause: Boolean = true,
    val splitDistanceM: Double = UserProfile.DEFAULT_SPLIT_DISTANCE_M,
    val saveStatus: SaveStatus = SaveStatus.IDLE,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val profileRepository: UserProfileRepository,
    private val settingsRepository: SettingsRepository,
    private val updateUserProfile: UpdateUserProfileUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        // Load the form once; afterwards it belongs to the user until they save.
        viewModelScope.launch {
            try {
                val profile = profileRepository.observeProfile().first()
                val settings = settingsRepository.observeSettings().first()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        form = ProfileForm(
                            displayName = profile.displayName,
                            weightKg = profile.weightKg?.let(::formatNumber).orEmpty(),
                            heightCm = profile.heightCm?.let(::formatNumber).orEmpty(),
                            weeklyGoal = settings.weeklyDistanceGoalM
                                ?.let { m -> formatNumber(metresToUserUnit(m, profile.preferredUnits)) }
                                .orEmpty(),
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, saveStatus = SaveStatus.FAILED) }
            }
        }
        // Toggles and units are saved instantly and always mirror storage.
        viewModelScope.launch {
            profileRepository.observeProfile().collect { profile ->
                _uiState.update {
                    it.copy(
                        units = profile.preferredUnits,
                        voiceCoach = profile.voiceCoach,
                        autoPause = profile.autoPause,
                        splitDistanceM = profile.splitDistanceM,
                    )
                }
            }
        }
    }

    fun onFormChange(form: ProfileForm) {
        _uiState.update { it.copy(form = form, saveStatus = SaveStatus.IDLE) }
    }

    fun setUnits(units: UnitSystem) {
        val current = _uiState.value
        if (current.units == units) return
        // Convert the goal draft so the number keeps meaning the same distance.
        val goalDraft = current.form.weeklyGoal.toDoubleOrNullLenient()
            ?.let { formatNumber(metresToUserUnit(userUnitToMetres(it, current.units), units)) }
            ?: current.form.weeklyGoal
        _uiState.update { it.copy(form = it.form.copy(weeklyGoal = goalDraft)) }
        update { profile ->
            // Keep splits aligned with the unit system (1 km or 1 mile).
            val split = if (units == UnitSystem.METRIC) MetricConversions.METRES_PER_KILOMETRE else MetricConversions.METRES_PER_MILE
            profile.copy(preferredUnits = units, splitDistanceM = split)
        }
    }

    fun setVoiceCoach(enabled: Boolean) = update { it.copy(voiceCoach = enabled) }

    fun setAutoPause(enabled: Boolean) = update { it.copy(autoPause = enabled) }

    fun save() {
        val state = _uiState.value
        val parsed = parseForm(state.form, state.units)
        if (parsed.errors.isNotEmpty()) {
            _uiState.update { it.copy(errors = parsed.errors, saveStatus = SaveStatus.IDLE) }
            return
        }
        _uiState.update { it.copy(errors = emptyMap(), saveStatus = SaveStatus.SAVING) }
        viewModelScope.launch {
            val result = updateUserProfile {
                it.copy(displayName = parsed.displayName, weightKg = parsed.weightKg, heightCm = parsed.heightCm)
            }
            val goalSaved = result.isSuccess && runCatchingNonCancel { settingsRepository.setWeeklyDistanceGoal(parsed.weeklyGoalM) }
            _uiState.update {
                it.copy(
                    errors = (result.exceptionOrNull() as? ProfileValidationException)?.errors?.toFieldErrors().orEmpty(),
                    saveStatus = if (goalSaved) SaveStatus.SAVED else SaveStatus.FAILED,
                )
            }
        }
    }

    private fun update(transform: (UserProfile) -> UserProfile) {
        viewModelScope.launch {
            if (updateUserProfile(transform).isFailure) _uiState.update { it.copy(saveStatus = SaveStatus.FAILED) }
        }
    }

    internal data class ParsedForm(
        val displayName: String,
        val weightKg: Double?,
        val heightCm: Double?,
        val weeklyGoalM: Double?,
        val errors: Map<FormField, FieldError>,
    )

    companion object {
        private const val MAX_GOAL_KM = 1_000.0

        internal fun parseForm(form: ProfileForm, units: UnitSystem): ParsedForm {
            val errors = mutableMapOf<FormField, FieldError>()
            fun optionalNumber(text: String, field: FormField, range: ClosedFloatingPointRange<Double>): Double? {
                if (text.isBlank()) return null
                val value = text.toDoubleOrNullLenient()
                when {
                    value == null -> errors[field] = FieldError.INVALID_NUMBER
                    value !in range -> errors[field] = FieldError.OUT_OF_RANGE
                }
                return value
            }

            val name = form.displayName.trim()
            if (name.length > UserProfile.MAX_NAME_LENGTH) errors[FormField.NAME] = FieldError.TOO_LONG
            val weight = optionalNumber(form.weightKg, FormField.WEIGHT, UserProfile.WEIGHT_RANGE_KG)
            val height = optionalNumber(form.heightCm, FormField.HEIGHT, UserProfile.HEIGHT_RANGE_CM)
            val maxGoal = metresToUserUnit(MAX_GOAL_KM * 1_000, units)
            val goal = optionalNumber(form.weeklyGoal, FormField.GOAL, Double.MIN_VALUE..maxGoal)
            return ParsedForm(name, weight, height, goal?.let { userUnitToMetres(it, units) }, errors)
        }

        internal fun metresToUserUnit(metres: Double, units: UnitSystem): Double = when (units) {
            UnitSystem.METRIC -> MetricConversions.metresToKilometres(metres)
            UnitSystem.IMPERIAL -> MetricConversions.metresToMiles(metres)
        }

        internal fun userUnitToMetres(value: Double, units: UnitSystem): Double = when (units) {
            UnitSystem.METRIC -> MetricConversions.kilometresToMetres(value)
            UnitSystem.IMPERIAL -> MetricConversions.kilometresToMetres(MetricConversions.milesToKilometres(value))
        }

        /** Drops a trailing ".0" and limits to one decimal: 70.0 → "70", 20.12 → "20.1". */
        internal fun formatNumber(value: Double): String {
            val rounded = Math.round(value * 10) / 10.0
            return if (rounded % 1.0 == 0.0) rounded.toLong().toString() else String.format(Locale.ROOT, "%.1f", rounded)
        }

        private fun Set<ProfileValidationError>.toFieldErrors(): Map<FormField, FieldError> = associate {
            when (it) {
                ProfileValidationError.NAME_TOO_LONG -> FormField.NAME to FieldError.TOO_LONG
                ProfileValidationError.WEIGHT_OUT_OF_RANGE -> FormField.WEIGHT to FieldError.OUT_OF_RANGE
                ProfileValidationError.HEIGHT_OUT_OF_RANGE -> FormField.HEIGHT to FieldError.OUT_OF_RANGE
                ProfileValidationError.SPLIT_DISTANCE_INVALID -> FormField.GOAL to FieldError.INVALID_NUMBER
            }
        }
    }
}

/** Accepts both "70.5" and "70,5" (comma decimal locales). */
internal fun String.toDoubleOrNullLenient(): Double? =
    trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

private suspend fun runCatchingNonCancel(block: suspend () -> Unit): Boolean = try {
    block()
    true
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    false
}
