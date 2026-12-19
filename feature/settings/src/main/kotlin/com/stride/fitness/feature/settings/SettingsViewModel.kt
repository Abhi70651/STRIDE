package com.stride.fitness.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stride.fitness.core.common.units.MetricConversions
import com.stride.fitness.core.common.units.UnitSystem
import com.stride.fitness.domain.model.ThemePreference
import com.stride.fitness.domain.repository.SettingsRepository
import com.stride.fitness.domain.repository.UserProfileRepository
import com.stride.fitness.domain.usecase.UpdateUserProfileUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SettingsUiState {
    data object Loading : SettingsUiState
    data class Success(val theme: ThemePreference, val units: UnitSystem) : SettingsUiState
    data object Error : SettingsUiState
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    profileRepository: UserProfileRepository,
    private val updateUserProfile: UpdateUserProfileUseCase,
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> =
        combine(settingsRepository.observeSettings(), profileRepository.observeProfile()) { settings, profile ->
            SettingsUiState.Success(settings.theme, profile.preferredUnits) as SettingsUiState
        }
            .catch { emit(SettingsUiState.Error) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState.Loading)

    fun setTheme(theme: ThemePreference) {
        viewModelScope.launch { settingsRepository.setTheme(theme) }
    }

    fun setUnits(units: UnitSystem) {
        viewModelScope.launch {
            updateUserProfile {
                val split = if (units == UnitSystem.METRIC) MetricConversions.METRES_PER_KILOMETRE else MetricConversions.METRES_PER_MILE
                it.copy(preferredUnits = units, splitDistanceM = split)
            }
        }
    }
}
