package com.stride.fitness.domain.usecase

import com.stride.fitness.core.common.units.UnitSystem
import com.stride.fitness.core.testing.FakePersonalRecordRepository
import com.stride.fitness.core.testing.FakeUserProfileRepository
import com.stride.fitness.core.testing.FakeWorkoutRepository
import com.stride.fitness.core.testing.TestData
import com.stride.fitness.domain.model.UserProfile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class WorkoutUseCasesTest {

    private val workouts = FakeWorkoutRepository()
    private val records = FakePersonalRecordRepository()
    private val recalculate = RecalculatePersonalRecords(workouts, records)
    private val save = SaveWorkoutUseCaseImpl(workouts, recalculate)
    private val delete = DeleteWorkoutUseCaseImpl(workouts, recalculate)

    private val start = Instant.parse("2026-12-01T07:00:00Z")

    @Test
    fun `saving a completed workout stores it and updates personal records`() = runTest {
        val id = save(TestData.workout(start), TestData.splits(300, 300, 300, 300, 300), emptyList()).getOrThrow()

        assertEquals(id, workouts.getWorkoutDetail(id)!!.workout.id)
        val byDistance = records.records.value.associateBy { it.distanceM }
        assertEquals(1_500_000L, byDistance.getValue(5_000.0).durationMs)
        assertEquals(id, byDistance.getValue(5_000.0).workoutId)
    }

    @Test
    fun `invalid workouts are rejected without being stored`() = runTest {
        val negative = TestData.workout(start).copy(distanceM = -1.0)
        val result = save(negative, emptyList(), emptyList())

        assertTrue(result.exceptionOrNull() is InvalidWorkoutException)
        assertTrue(workouts.observeCompletedWorkouts().first().isEmpty())
    }

    @Test
    fun `end time before start time is rejected`() = runTest {
        val backwards = TestData.workout(start).copy(endTime = start.minusSeconds(1))
        assertTrue(save(backwards, emptyList(), emptyList()).exceptionOrNull() is InvalidWorkoutException)
    }

    @Test
    fun `deleting the record-holding workout recalculates records`() = runTest {
        val slowId = save(TestData.workout(start), TestData.splits(330), emptyList()).getOrThrow()
        val fastId = save(TestData.workout(start.plusSeconds(86_400)), TestData.splits(290), emptyList()).getOrThrow()
        assertEquals(fastId, records.records.value.single().workoutId)

        delete(fastId).getOrThrow()

        val remaining = records.records.value.single()
        assertEquals(slowId, remaining.workoutId)
        assertEquals(330_000L, remaining.durationMs)
    }

    @Test
    fun `deleting a missing workout fails`() = runTest {
        assertTrue(delete(42).exceptionOrNull() is NoSuchElementException)
    }

    @Test
    fun `weekly statistics use the injected clock`() = runTest {
        // Wednesday 2026-12-02 in UTC: the week is Mon 30 Nov – Sun 6 Dec
        val clock = Clock.fixed(Instant.parse("2026-12-02T12:00:00Z"), ZoneOffset.UTC)
        save(TestData.workout(Instant.parse("2026-11-29T08:00:00Z"), distanceM = 9_000.0), emptyList(), emptyList())
        save(TestData.workout(Instant.parse("2026-11-30T08:00:00Z"), distanceM = 5_000.0), emptyList(), emptyList())
        save(TestData.workout(Instant.parse("2026-12-02T08:00:00Z"), distanceM = 4_000.0), emptyList(), emptyList())

        val stats = GetWeeklyStatisticsUseCaseImpl(workouts, clock)().first()

        assertEquals(2, stats.workoutCount)
        assertEquals(9_000.0, stats.totalDistanceM, 1e-9)
    }

    @Test
    fun `weekly trend covers the requested number of weeks`() = runTest {
        val clock = Clock.fixed(Instant.parse("2026-12-02T12:00:00Z"), ZoneOffset.UTC)
        save(TestData.workout(Instant.parse("2026-11-24T08:00:00Z"), distanceM = 6_000.0), emptyList(), emptyList())

        val trend = GetWeeklyDistanceTrendUseCaseImpl(GetDailyActivityUseCaseImpl(workouts, clock), clock)(4).first()

        assertEquals(4, trend.size)
        assertEquals(listOf(0.0, 0.0, 6_000.0, 0.0), trend.map { it.distanceM })
    }

    @Test
    fun `profile validation rejects out-of-range body measurements`() = runTest {
        val repo = FakeUserProfileRepository()
        val updateProfile = UpdateUserProfileUseCaseImpl(repo)

        val result = updateProfile { it.copy(weightKg = 5.0, heightCm = 400.0) }

        val errors = (result.exceptionOrNull() as ProfileValidationException).errors
        assertEquals(setOf(ProfileValidationError.WEIGHT_OUT_OF_RANGE, ProfileValidationError.HEIGHT_OUT_OF_RANGE), errors)
        assertEquals(UserProfile(), repo.profile.value)
    }

    @Test
    fun `profile update trims the name and keeps fields it did not change`() = runTest {
        val repo = FakeUserProfileRepository(UserProfile(preferredUnits = UnitSystem.IMPERIAL))
        val updateProfile = UpdateUserProfileUseCaseImpl(repo)
        updateProfile { it.copy(displayName = "  Sam  ", weightKg = 70.0) }.getOrThrow()
        assertEquals("Sam", repo.profile.value.displayName)
        assertEquals(UnitSystem.IMPERIAL, repo.profile.value.preferredUnits)
    }
}
