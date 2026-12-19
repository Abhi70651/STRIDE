package com.stride.fitness.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stride.fitness.core.common.units.UnitSystem
import com.stride.fitness.domain.model.PeriodStatistics
import com.stride.fitness.domain.model.Workout
import com.stride.fitness.domain.repository.SettingsRepository
import com.stride.fitness.domain.repository.UserProfileRepository
import com.stride.fitness.domain.usecase.GetRecentWorkoutsUseCase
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
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

enum class Greeting { MORNING, AFTERNOON, EVENING }

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data object Error : HomeUiState
    data class Success(
        val greeting: Greeting,
        val displayName: String,
        val today: LocalDate,
        val units: UnitSystem,
        val week: PeriodStatistics,
        val weeklyGoalM: Double?,
        val recentWorkouts: List<Workout>,
    ) : HomeUiState {
        /** 0..1 progress towards the weekly goal, or `null` when no goal is set. */
        val goalProgress: Float? get() = weeklyGoalM?.let { (week.totalDistanceM / it).toFloat().coerceIn(0f, 1f) }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    getWeeklyStatistics: GetWeeklyStatisticsUseCase,
    getRecentWorkouts: GetRecentWorkoutsUseCase,
    profileRepository: UserProfileRepository,
    settingsRepository: SettingsRepository,
    private val clock: Clock,
) : ViewModel() {

    private val reload = MutableStateFlow(0)

    val uiState: StateFlow<HomeUiState> = reload
        .flatMapLatest {
            combine(
                getWeeklyStatistics(),
                getRecentWorkouts(RECENT_WORKOUT_COUNT),
                profileRepository.observeProfile(),
                settingsRepository.observeSettings(),
            ) { week, recent, profile, settings ->
                val now = LocalTime.now(clock)
                HomeUiState.Success(
                    greeting = greetingFor(now),
                    displayName = profile.displayName,
                    today = LocalDate.now(clock),
                    units = profile.preferredUnits,
                    week = week,
                    weeklyGoalM = settings.weeklyDistanceGoalM,
                    recentWorkouts = recent,
                ) as HomeUiState
            }
                .onStart { emit(HomeUiState.Loading) }
                .catch { emit(HomeUiState.Error) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HomeUiState.Loading)

    fun retry() {
        reload.value++
    }

    companion object {
        const val RECENT_WORKOUT_COUNT = 3
        private const val STOP_TIMEOUT_MS = 5_000L

        fun greetingFor(time: LocalTime): Greeting = when (time.hour) {
            in 5..11 -> Greeting.MORNING
            in 12..17 -> Greeting.AFTERNOON
            else -> Greeting.EVENING
        }
    }
}
