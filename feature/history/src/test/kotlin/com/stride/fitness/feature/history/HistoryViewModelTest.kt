package com.stride.fitness.feature.history

import com.stride.fitness.core.testing.FakeUserProfileRepository
import com.stride.fitness.core.testing.FakeWorkoutRepository
import com.stride.fitness.core.testing.MainDispatcherRule
import com.stride.fitness.core.testing.TestData
import com.stride.fitness.domain.model.ActivityType
import com.stride.fitness.domain.usecase.GetWorkoutHistoryUseCaseImpl
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneOffset

class HistoryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val workouts = FakeWorkoutRepository()

    private fun viewModel() = HistoryViewModel(
        GetWorkoutHistoryUseCaseImpl(workouts),
        FakeUserProfileRepository(),
        Clock.fixed(Instant.parse("2026-12-02T12:00:00Z"), ZoneOffset.UTC),
    )

    @Test
    fun `no workouts yields the first-run empty state`() = runTest {
        val vm = viewModel()
        backgroundScope.launch { vm.uiState.collect {} }

        val state = vm.uiState.first { it is HistoryUiState.Success } as HistoryUiState.Success
        assertFalse(state.hasAnyWorkouts)
        assertTrue(state.groups.isEmpty())
    }

    @Test
    fun `workouts are grouped by month newest first and can be filtered`() = runTest {
        workouts.saveWorkout(TestData.workout(Instant.parse("2026-11-03T07:00:00Z"), distanceM = 5_000.0), emptyList(), emptyList())
        workouts.saveWorkout(TestData.workout(Instant.parse("2026-12-01T07:00:00Z"), distanceM = 3_000.0, activityType = ActivityType.WALKING), emptyList(), emptyList())
        workouts.saveWorkout(TestData.workout(Instant.parse("2026-12-02T07:00:00Z"), distanceM = 7_000.0), emptyList(), emptyList())
        val vm = viewModel()
        backgroundScope.launch { vm.uiState.collect {} }

        val all = vm.uiState.first { it is HistoryUiState.Success } as HistoryUiState.Success
        assertEquals(listOf(YearMonth.of(2026, 12), YearMonth.of(2026, 11)), all.groups.map { it.month })
        assertEquals(10_000.0, all.groups.first().totalDistanceM, 1e-9)

        vm.setFilter(ActivityType.WALKING)
        val walking = vm.uiState.first { (it as? HistoryUiState.Success)?.filter == ActivityType.WALKING } as HistoryUiState.Success
        assertEquals(1, walking.groups.single().workouts.size)
        assertTrue(walking.hasAnyWorkouts)

        vm.setFilter(ActivityType.CYCLING)
        val cycling = vm.uiState.first { (it as? HistoryUiState.Success)?.filter == ActivityType.CYCLING } as HistoryUiState.Success
        assertTrue(cycling.groups.isEmpty())
        assertTrue(cycling.hasAnyWorkouts)
    }
}
