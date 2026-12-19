package com.stride.fitness.domain.calculation

import com.stride.fitness.core.testing.TestData
import com.stride.fitness.domain.model.ActivityType
import com.stride.fitness.domain.model.Split
import com.stride.fitness.domain.model.WorkoutDetail
import com.stride.fitness.domain.model.WorkoutStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class PersonalRecordCalculatorTest {

    private val start = Instant.parse("2026-12-01T07:00:00Z")

    @Test
    fun `fastest window is found anywhere in the workout`() {
        // 1 km splits: the fastest 2 consecutive km are splits 3+4 (290 + 280 s)
        val splits = TestData.splits(320, 310, 290, 280, 330)
        assertEquals(570_000L, PersonalRecordCalculator.fastestWindowMs(splits, 2_000.0))
        assertEquals(280_000L, PersonalRecordCalculator.fastestWindowMs(splits, 1_000.0))
    }

    @Test
    fun `partial final split is not used`() {
        val splits = TestData.splits(300, 300) + Split(splitNumber = 3, distanceM = 400.0, durationMs = 100_000, paceSecKm = 250.0, elevationGainM = 0.0)
        assertEquals(300_000L, PersonalRecordCalculator.fastestWindowMs(splits, 1_000.0))
        assertNull(PersonalRecordCalculator.fastestWindowMs(splits, 5_000.0))
    }

    @Test
    fun `gap in split numbers breaks a window`() {
        val splits = listOf(
            Split(splitNumber = 1, distanceM = 1_000.0, durationMs = 300_000, paceSecKm = 300.0, elevationGainM = 0.0),
            Split(splitNumber = 3, distanceM = 1_000.0, durationMs = 300_000, paceSecKm = 300.0, elevationGainM = 0.0),
        )
        assertNull(PersonalRecordCalculator.fastestWindowMs(splits, 2_000.0))
    }

    @Test
    fun `targets that are not a multiple of the split length are skipped`() {
        // 1 mile cannot be measured from 1 km splits
        assertNull(PersonalRecordCalculator.fastestWindowMs(TestData.splits(300, 300, 300), PersonalRecordCalculator.targetDistancesM(ActivityType.RUNNING)[1]))
        // ...but can from 1 mile splits
        val mileSplits = TestData.splits(480, 470, splitDistanceM = 1_609.344)
        assertEquals(470_000L, PersonalRecordCalculator.fastestWindowMs(mileSplits, 1_609.344))
    }

    @Test
    fun `best efforts pick the fastest workout per distance`() {
        val slow = WorkoutDetail(TestData.workout(start, id = 1), TestData.splits(330, 330, 330, 330, 330))
        val fast = WorkoutDetail(TestData.workout(start.plusSeconds(86_400), id = 2), TestData.splits(300, 290, 300, 310, 300))

        val records = PersonalRecordCalculator.bestEfforts(ActivityType.RUNNING, listOf(slow, fast))
            .associateBy { it.distanceM }

        assertEquals(setOf(1_000.0, 5_000.0), records.keys)
        assertEquals(290_000L, records.getValue(1_000.0).durationMs)
        assertEquals(1_500_000L, records.getValue(5_000.0).durationMs)
        assertEquals(2L, records.getValue(5_000.0).workoutId)
    }

    @Test
    fun `other activity types and unfinished workouts are ignored`() {
        val cycling = WorkoutDetail(TestData.workout(start, activityType = ActivityType.CYCLING, id = 1), TestData.splits(100))
        val inProgress = WorkoutDetail(TestData.workout(start, status = WorkoutStatus.IN_PROGRESS, id = 2), TestData.splits(200))
        assertTrue(PersonalRecordCalculator.bestEfforts(ActivityType.RUNNING, listOf(cycling, inProgress)).isEmpty())
    }
}
