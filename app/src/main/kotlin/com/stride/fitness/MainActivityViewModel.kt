package com.stride.fitness

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stride.fitness.domain.model.ThemePreference
import com.stride.fitness.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

sealed interface MainActivityUiState {
    data object Loading : MainActivityUiState
    data class Ready(val theme: ThemePreference) : MainActivityUiState
}

@HiltViewModel
class MainActivityViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
) : ViewModel() {
    val uiState: StateFlow<MainActivityUiState> = settingsRepository.observeSettings()
        .map<_, MainActivityUiState> { MainActivityUiState.Ready(it.theme) }
        // Unreadable preferences must not block startup: fall back to the system theme.
        .catch { emit(MainActivityUiState.Ready(ThemePreference.SYSTEM)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainActivityUiState.Loading)
}
