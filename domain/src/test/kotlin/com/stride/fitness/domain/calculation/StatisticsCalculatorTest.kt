package com.stride.fitness.domain.calculation

import com.stride.fitness.core.testing.TestData
import com.stride.fitness.domain.model.WorkoutStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class StatisticsCalculatorTest {

    private val zone: ZoneId = ZoneOffset.UTC

    private fun at(date: String, time: String = "08:00") =
        LocalDate.parse(date).atTime(java.time.LocalTime.parse(time)).toInstant(ZoneOffset.UTC)

    @Test
    fun `week starts on Monday and spans seven days`() {
        // 2026-12-02 is a Wednesday
        val week = StatisticsCalculator.weekContaining(LocalDate.of(2026, 12, 2))
        assertEquals(LocalDate.of(2026, 11, 30), week.start)
        assertEquals(LocalDate.of(2026, 12, 6), week.endInclusive)
        // A Monday is the start of its own week
        assertEquals(LocalDate.of(2026, 11, 30), StatisticsCalculator.weekContaining(LocalDate.of(2026, 11, 30)).start)
    }

    @Test
    fun `month range handles February in a leap year`() {
        val month = StatisticsCalculator.monthContaining(LocalDate.of(2028, 2, 10))
        assertEquals(LocalDate.of(2028, 2, 1), month.start)
        assertEquals(LocalDate.of(2028, 2, 29), month.endInclusive)
    }

    @Test
    fun `summary totals only completed workouts`() {
        val range = StatisticsCalculator.weekContaining(LocalDate.of(2026, 12, 2))
        val workouts = listOf(
            TestData.workout(at("2026-11-30"), distanceM = 5_000.0, durationMs = 1_500_000),
            TestData.workout(at("2026-12-01"), distanceM = 10_000.0, durationMs = 3_300_000),
            TestData.workout(at("2026-12-02"), distanceM = 3_000.0, durationMs = 900_000, status = WorkoutStatus.IN_PROGRESS),
        )

        val stats = StatisticsCalculator.summarize(workouts, range)

        assertEquals(2, stats.workoutCount)
        assertEquals(15_000.0, stats.totalDistanceM, 1e-9)
        assertEquals(4_800_000L, stats.totalDurationMs)
        assertEquals(10_000.0, stats.longestDistanceM, 1e-9)
        // 4800 s over 15 km = 320 s/km
        assertEquals(320.0, stats.averagePaceSecKm!!, 1e-9)
    }

    @Test
    fun `empty period has zero totals and no pace`() {
        val range = StatisticsCalculator.weekContaining(LocalDate.of(2026, 12, 2))
        val stats = StatisticsCalculator.summarize(emptyList(), range)
        assertTrue(stats.isEmpty)
        assertEquals(0.0, stats.totalDistanceM, 0.0)
        assertNull(stats.averagePaceSecKm)
    }

    @Test
    fun `daily activity includes empty days and groups by local date`() {
        val range = DateRange(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 3))
        val workouts = listOf(
            TestData.workout(at("2026-12-01", "07:00"), distanceM = 4_000.0),
            TestData.workout(at("2026-12-01", "19:00"), distanceM = 6_000.0),
            TestData.workout(at("2026-12-03"), distanceM = 2_000.0),
        )

        val daily = StatisticsCalculator.dailyActivity(workouts, range, zone)

        assertEquals(3, daily.size)
        assertEquals(listOf(2, 0, 1), daily.map { it.workoutCount })
        assertEquals(listOf(10_000.0, 0.0, 2_000.0), daily.map { it.distanceM })
    }

    @Test
    fun `daily activity respects the time zone`() {
        // 23:30 UTC on Dec 1 is already Dec 2 in UTC+2
        val workout = TestData.workout(at("2026-12-01", "23:30"))
        val range = DateRange(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2))
        val daily = StatisticsCalculator.dailyActivity(listOf(workout), range, ZoneOffset.ofHours(2))
        assertEquals(listOf(0, 1), daily.map { it.workoutCount })
    }

    @Test
    fun `weekly distances bucket days into Monday-based weeks`() {
        val range = DateRange(LocalDate.of(2026, 11, 23), LocalDate.of(2026, 12, 6))
        val workouts = listOf(
            TestData.workout(at("2026-11-24"), distanceM = 5_000.0),
            TestData.workout(at("2026-11-29"), distanceM = 7_000.0),
            TestData.workout(at("2026-12-02"), distanceM = 8_000.0),
        )

        val weekly = StatisticsCalculator.weeklyDistances(StatisticsCalculator.dailyActivity(workouts, range, zone))

        assertEquals(listOf(LocalDate.of(2026, 11, 23), LocalDate.of(2026, 11, 30)), weekly.map { it.weekStart })
        assertEquals(listOf(12_000.0, 8_000.0), weekly.map { it.distanceM })
    }

    @Test(expected = IllegalArgumentException::class)
    fun `date range rejects end before start`() {
        DateRange(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 1))
    }
}
