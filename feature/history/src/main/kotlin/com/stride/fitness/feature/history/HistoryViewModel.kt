package com.stride.fitness.feature.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stride.fitness.core.common.units.UnitSystem
import com.stride.fitness.domain.model.ActivityType
import com.stride.fitness.domain.model.Workout
import com.stride.fitness.domain.repository.UserProfileRepository
import com.stride.fitness.domain.usecase.GetWorkoutHistoryUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

data class MonthGroup(val month: YearMonth, val workouts: List<Workout>, val totalDistanceM: Double)

sealed interface HistoryUiState {
    data object Loading : HistoryUiState
    data object Error : HistoryUiState
    data class Success(
        val groups: List<MonthGroup>,
        val filter: ActivityType?,
        val units: UnitSystem,
        /** True when the user has recorded anything at all (distinguishes the two empty states). */
        val hasAnyWorkouts: Boolean,
    ) : HistoryUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val getWorkoutHistory: GetWorkoutHistoryUseCase,
    private val profileRepository: UserProfileRepository,
    private val clock: Clock,
) : ViewModel() {

    private val filter = MutableStateFlow<ActivityType?>(null)
    private val reload = MutableStateFlow(0)

    val uiState: StateFlow<HistoryUiState> = reload
        .flatMapLatest {
            combine(getWorkoutHistory(), profileRepository.observeProfile(), filter) { workouts, profile, activity ->
                val visible = if (activity == null) workouts else workouts.filter { it.activityType == activity }
                HistoryUiState.Success(
                    groups = groupByMonth(visible, clock.zone),
                    filter = activity,
                    units = profile.preferredUnits,
                    hasAnyWorkouts = workouts.isNotEmpty(),
                ) as HistoryUiState
            }
                .onStart { emit(HistoryUiState.Loading) }
                .catch { emit(HistoryUiState.Error) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState.Loading)

    fun setFilter(activityType: ActivityType?) {
        filter.value = activityType
    }

    fun retry() {
        reload.value++
    }

    companion object {
        /** Groups newest-first workouts by calendar month, preserving order. */
        fun groupByMonth(workouts: List<Workout>, zone: ZoneId): List<MonthGroup> =
            workouts.groupBy { YearMonth.from(it.startTime.atZone(zone)) }
                .map { (month, list) -> MonthGroup(month, list, list.sumOf { it.distanceM }) }
    }
}
