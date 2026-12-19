package com.stride.fitness.core.testing

import com.stride.fitness.domain.model.ActivityType
import com.stride.fitness.domain.model.Split
import com.stride.fitness.domain.model.Workout
import com.stride.fitness.domain.model.WorkoutStatus
import java.time.Instant

/** Builders for test fixtures. Used only by unit tests, never shipped in the app. */
object TestData {

    fun workout(
        start: Instant,
        distanceM: Double = 5_000.0,
        durationMs: Long = 1_500_000,
        activityType: ActivityType = ActivityType.RUNNING,
        status: WorkoutStatus = WorkoutStatus.COMPLETED,
        id: Long = 0,
    ) = Workout(
        id = id,
        activityType = activityType,
        startTime = start,
        endTime = start.plusMillis(durationMs),
        durationMs = durationMs,
        movingTimeMs = durationMs,
        distanceM = distanceM,
        avgPaceSecKm = null,
        bestPaceSecKm = null,
        avgSpeedMps = 0.0,
        maxSpeedMps = 0.0,
        elevationGainM = 0.0,
        caloriesKcal = null,
        status = status,
        notes = null,
        createdAt = start,
    )

    /** Splits of [splitDistanceM] each with the given per-split durations in seconds. */
    fun splits(vararg durationsSec: Int, splitDistanceM: Double = 1_000.0): List<Split> =
        durationsSec.mapIndexed { index, sec ->
            Split(
                splitNumber = index + 1,
                distanceM = splitDistanceM,
                durationMs = sec * 1_000L,
                paceSecKm = sec * (1_000.0 / splitDistanceM),
                elevationGainM = 0.0,
            )
        }
}
