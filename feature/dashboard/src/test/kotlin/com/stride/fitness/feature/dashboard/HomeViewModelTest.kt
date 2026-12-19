package com.stride.fitness.feature.dashboard

import com.stride.fitness.core.common.units.UnitSystem
import com.stride.fitness.core.testing.FakeSettingsRepository
import com.stride.fitness.core.testing.FakeUserProfileRepository
import com.stride.fitness.core.testing.FakeWorkoutRepository
import com.stride.fitness.core.testing.MainDispatcherRule
import com.stride.fitness.core.testing.TestData
import com.stride.fitness.domain.model.AppSettings
import com.stride.fitness.domain.model.UserProfile
import com.stride.fitness.domain.usecase.GetRecentWorkoutsUseCaseImpl
import com.stride.fitness.domain.usecase.GetWeeklyStatisticsUseCaseImpl
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

class HomeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val clock = Clock.fixed(Instant.parse("2026-12-02T08:30:00Z"), ZoneOffset.UTC)
    private val workouts = FakeWorkoutRepository()
    private val profile = FakeUserProfileRepository(UserProfile(displayName = "Sam", preferredUnits = UnitSystem.IMPERIAL))
    private val settings = FakeSettingsRepository(AppSettings(weeklyDistanceGoalM = 20_000.0))

    private fun viewModel() = HomeViewModel(
        getWeeklyStatistics = GetWeeklyStatisticsUseCaseImpl(workouts, clock),
        getRecentWorkouts = GetRecentWorkoutsUseCaseImpl(workouts),
        profileRepository = profile,
        settingsRepository = settings,
        clock = clock,
    )

    @Test
    fun `empty database shows zero totals and no recent workouts`() = runTest {
        val vm = viewModel()
        backgroundScope.launch { vm.uiState.collect {} }

        val state = vm.uiState.first { it is HomeUiState.Success } as HomeUiState.Success

        assertEquals(Greeting.MORNING, state.greeting)
        assertEquals("Sam", state.displayName)
        assertEquals(LocalDate.of(2026, 12, 2), state.today)
        assertEquals(UnitSystem.IMPERIAL, state.units)
        assertEquals(0, state.week.workoutCount)
        assertTrue(state.recentWorkouts.isEmpty())
        assertEquals(0f, state.goalProgress)
    }

    @Test
    fun `weekly goal progress reflects this week's workouts`() = runTest {
        workouts.saveWorkout(TestData.workout(Instant.parse("2026-12-01T07:00:00Z"), distanceM = 5_000.0), emptyList(), emptyList())
        val vm = viewModel()
        backgroundScope.launch { vm.uiState.collect {} }

        val state = vm.uiState.first { it is HomeUiState.Success } as HomeUiState.Success

        assertEquals(1, state.week.workoutCount)
        assertEquals(0.25f, state.goalProgress)
        assertEquals(1, state.recentWorkouts.size)
    }

    @Test
    fun `no goal means no progress`() = runTest {
        settings.setWeeklyDistanceGoal(null)
        val vm = viewModel()
        backgroundScope.launch { vm.uiState.collect {} }

        val state = vm.uiState.first { it is HomeUiState.Success } as HomeUiState.Success
        assertNull(state.goalProgress)
    }

    @Test
    fun `greeting follows the time of day`() {
        assertEquals(Greeting.MORNING, HomeViewModel.greetingFor(LocalTime.of(5, 0)))
        assertEquals(Greeting.AFTERNOON, HomeViewModel.greetingFor(LocalTime.of(12, 0)))
        assertEquals(Greeting.EVENING, HomeViewModel.greetingFor(LocalTime.of(18, 0)))
        assertEquals(Greeting.EVENING, HomeViewModel.greetingFor(LocalTime.of(2, 0)))
    }
}
