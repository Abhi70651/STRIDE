package com.stride.fitness.feature.activityselection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stride.fitness.domain.model.ActivityType
import com.stride.fitness.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TrackUiState(
    val activities: List<ActivityType> = ActivityType.entries,
    val selected: ActivityType? = null,
    /**
     * GPS recording (foreground service + LocationManager) is delivered in the next phase.
     * The UI reads this flag instead of pretending a session can start.
     */
    val isTrackingAvailable: Boolean = false,
)

@HiltViewModel
class TrackViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val uiState: StateFlow<TrackUiState> = settingsRepository.observeSettings()
        .map { TrackUiState(selected = it.lastActivityType) }
        .catch { emit(TrackUiState(selected = ActivityType.RUNNING)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TrackUiState())

    /** Remembers the choice so the next session starts with the same activity preselected. */
    fun selectActivity(activityType: ActivityType) {
        viewModelScope.launch { settingsRepository.setLastActivityType(activityType) }
    }
}
