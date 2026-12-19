package com.stride.fitness.feature.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stride.fitness.core.common.units.UnitSystem
import com.stride.fitness.domain.model.ActivityType
import com.stride.fitness.domain.model.PeriodStatistics
import com.stride.fitness.domain.model.PersonalRecord
import com.stride.fitness.domain.model.WeeklyDistance
import com.stride.fitness.domain.repository.UserProfileRepository
import com.stride.fitness.domain.usecase.GetMonthlyStatisticsUseCase
import com.stride.fitness.domain.usecase.GetPersonalRecordsUseCase
import com.stride.fitness.domain.usecase.GetWeeklyDistanceTrendUseCase
import com.stride.fitness.domain.usecase.GetWeeklyStatisticsUseCase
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
import javax.inject.Inject

sealed interface ProgressUiState {
    data object Loading : ProgressUiState
    data object Error : ProgressUiState
    data class Success(
        val week: PeriodStatistics,
        val month: PeriodStatistics,
        val trend: List<WeeklyDistance>,
        /** Records grouped by activity, in [ActivityType] order, each sorted by distance. */
        val records: Map<ActivityType, List<PersonalRecord>>,
        val units: UnitSystem,
    ) : ProgressUiState {
        val hasTrendData: Boolean get() = trend.any { it.distanceM > 0 }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProgressViewModel @Inject constructor(
    getWeeklyStatistics: GetWeeklyStatisticsUseCase,
    getMonthlyStatistics: GetMonthlyStatisticsUseCase,
    getWeeklyDistanceTrend: GetWeeklyDistanceTrendUseCase,
    getPersonalRecords: GetPersonalRecordsUseCase,
    profileRepository: UserProfileRepository,
) : ViewModel() {

    private val reload = MutableStateFlow(0)

    val uiState: StateFlow<ProgressUiState> = reload
        .flatMapLatest {
            combine(
                getWeeklyStatistics(),
                getMonthlyStatistics(),
                getWeeklyDistanceTrend(TREND_WEEKS),
                getPersonalRecords(),
                profileRepository.observeProfile(),
            ) { week, month, trend, records, profile ->
                ProgressUiState.Success(
                    week = week,
                    month = month,
                    trend = trend,
                    records = records
                        .sortedWith(compareBy({ it.activityType.ordinal }, { it.distanceM }))
                        .groupBy { it.activityType },
                    units = profile.preferredUnits,
                ) as ProgressUiState
            }
                .onStart { emit(ProgressUiState.Loading) }
                .catch { emit(ProgressUiState.Error) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgressUiState.Loading)

    fun retry() {
        reload.value++
    }

    companion object {
        const val TREND_WEEKS = 8
    }
}
