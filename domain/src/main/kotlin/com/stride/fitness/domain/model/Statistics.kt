package com.stride.fitness.domain.model

import java.time.LocalDate

/** Aggregated totals for completed workouts within [startDate]..[endDate] (inclusive). */
data class PeriodStatistics(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val workoutCount: Int,
    val totalDistanceM: Double,
    val totalDurationMs: Long,
    val totalMovingTimeMs: Long,
    val totalElevationGainM: Double,
    val totalCaloriesKcal: Double,
    val longestDistanceM: Double,
    /** Distance-weighted average pace over the period; `null` with no distance. */
    val averagePaceSecKm: Double?,
) {
    val isEmpty: Boolean get() = workoutCount == 0
}

/** Totals for one calendar day; days without workouts are included with zeros. */
data class DailyActivity(
    val date: LocalDate,
    val workoutCount: Int,
    val distanceM: Double,
    val durationMs: Long,
)

/** Distance covered in the week that starts on [weekStart]. */
data class WeeklyDistance(
    val weekStart: LocalDate,
    val distanceM: Double,
)
