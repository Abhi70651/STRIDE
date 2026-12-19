package com.stride.fitness.domain.calculation

import com.stride.fitness.core.common.units.MetricConversions
import com.stride.fitness.domain.model.DailyActivity
import com.stride.fitness.domain.model.PeriodStatistics
import com.stride.fitness.domain.model.WeeklyDistance
import com.stride.fitness.domain.model.Workout
import com.stride.fitness.domain.model.WorkoutStatus
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Inclusive calendar-date range. */
data class DateRange(val start: LocalDate, val endInclusive: LocalDate) {
    init {
        require(!endInclusive.isBefore(start)) { "endInclusive ($endInclusive) is before start ($start)" }
    }

    /** Start of [start] (inclusive) and start of the day after [endInclusive] (exclusive). */
    fun toInstants(zone: ZoneId): Pair<Instant, Instant> =
        start.atStartOfDay(zone).toInstant() to endInclusive.plusDays(1).atStartOfDay(zone).toInstant()
}

/** Pure aggregation logic for statistics screens. Only [WorkoutStatus.COMPLETED] workouts count. */
object StatisticsCalculator {

    /** Weeks start on Monday (ISO-8601). */
    val FIRST_DAY_OF_WEEK: DayOfWeek = DayOfWeek.MONDAY

    fun weekContaining(date: LocalDate): DateRange {
        val start = date.with(TemporalAdjusters.previousOrSame(FIRST_DAY_OF_WEEK))
        return DateRange(start, start.plusDays(6))
    }

    fun monthContaining(date: LocalDate): DateRange =
        DateRange(date.withDayOfMonth(1), date.with(TemporalAdjusters.lastDayOfMonth()))

    fun summarize(workouts: List<Workout>, range: DateRange): PeriodStatistics {
        val completed = workouts.filter { it.status == WorkoutStatus.COMPLETED }
        val totalDistance = completed.sumOf { it.distanceM.coerceAtLeast(0.0) }
        val totalMoving = completed.sumOf { it.movingTimeMs.coerceAtLeast(0) }
        return PeriodStatistics(
            startDate = range.start,
            endDate = range.endInclusive,
            workoutCount = completed.size,
            totalDistanceM = totalDistance,
            totalDurationMs = completed.sumOf { it.durationMs.coerceAtLeast(0) },
            totalMovingTimeMs = totalMoving,
            totalElevationGainM = completed.sumOf { it.elevationGainM.coerceAtLeast(0.0) },
            totalCaloriesKcal = completed.sumOf { it.caloriesKcal?.coerceAtLeast(0.0) ?: 0.0 },
            longestDistanceM = completed.maxOfOrNull { it.distanceM } ?: 0.0,
            averagePaceSecKm = MetricConversions.paceSecondsPerKm(totalDistance, totalMoving / 1_000.0),
        )
    }

    /** One entry per day in [range], in date order; days without workouts have zero totals. */
    fun dailyActivity(workouts: List<Workout>, range: DateRange, zone: ZoneId): List<DailyActivity> {
        val byDate = workouts
            .filter { it.status == WorkoutStatus.COMPLETED }
            .groupBy { it.startTime.atZone(zone).toLocalDate() }
        return generateSequence(range.start) { it.plusDays(1) }
            .takeWhile { !it.isAfter(range.endInclusive) }
            .map { date ->
                val day = byDate[date].orEmpty()
                DailyActivity(
                    date = date,
                    workoutCount = day.size,
                    distanceM = day.sumOf { it.distanceM.coerceAtLeast(0.0) },
                    durationMs = day.sumOf { it.durationMs.coerceAtLeast(0) },
                )
            }
            .toList()
    }

    /** Sums [daily] into consecutive weeks, oldest first. Partial weeks at either end are kept. */
    fun weeklyDistances(daily: List<DailyActivity>): List<WeeklyDistance> =
        daily.groupBy { weekContaining(it.date).start }
            .toSortedMap()
            .map { (weekStart, days) -> WeeklyDistance(weekStart, days.sumOf { it.distanceM }) }
}
