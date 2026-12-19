package com.stride.fitness.domain.calculation

import com.stride.fitness.core.common.units.MetricConversions
import com.stride.fitness.domain.model.ActivityType
import com.stride.fitness.domain.model.PersonalRecord
import com.stride.fitness.domain.model.Split
import com.stride.fitness.domain.model.WorkoutDetail
import com.stride.fitness.domain.model.WorkoutStatus
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Derives best efforts from workout splits.
 *
 * A best effort over distance D is the fastest run of consecutive *full* splits whose combined
 * nominal distance equals D. For example, with 1 km splits the 5 km record is the fastest
 * window of 5 consecutive full kilometre splits anywhere in a workout, not just the first 5 km.
 * Targets that are not a whole multiple of a workout's split length are skipped for that
 * workout, because they cannot be measured exactly from splits alone.
 */
object PersonalRecordCalculator {

    private const val ONE_MILE_M = MetricConversions.METRES_PER_MILE

    /** Splits within 0.5 % of the nominal split length count as full splits. */
    private const val FULL_SPLIT_TOLERANCE = 0.995

    fun targetDistancesM(activityType: ActivityType): List<Double> = when (activityType) {
        ActivityType.RUNNING,
        ActivityType.WALKING,
        ActivityType.HIKING,
        -> listOf(1_000.0, ONE_MILE_M, 5_000.0, 10_000.0)
        ActivityType.CYCLING -> listOf(10_000.0, 20_000.0, 40_000.0)
    }

    /** Best record per target distance across [workouts] of [activityType]. */
    fun bestEfforts(activityType: ActivityType, workouts: List<WorkoutDetail>): List<PersonalRecord> {
        val eligible = workouts.filter {
            it.workout.activityType == activityType && it.workout.status == WorkoutStatus.COMPLETED
        }
        return targetDistancesM(activityType).mapNotNull { target ->
            eligible
                .mapNotNull { detail -> fastestWindowMs(detail.splits, target)?.let { detail to it } }
                .minByOrNull { (_, durationMs) -> durationMs }
                ?.let { (detail, durationMs) ->
                    PersonalRecord(
                        activityType = activityType,
                        distanceM = target,
                        durationMs = durationMs,
                        workoutId = detail.workout.id,
                        achievedAt = detail.workout.endTime ?: detail.workout.startTime,
                    )
                }
        }
    }

    /**
     * Fastest time (ms) for [targetM] over consecutive full splits, scaled to the exact target
     * distance; `null` if the workout has no such window.
     */
    internal fun fastestWindowMs(splits: List<Split>, targetM: Double): Long? {
        val valid = splits.filter { it.distanceM > 0 && it.durationMs > 0 }.sortedBy { it.splitNumber }
        val nominal = valid.maxOfOrNull { it.distanceM } ?: return null
        val windowSize = (targetM / nominal).roundToInt()
        if (windowSize < 1 || abs(windowSize * nominal - targetM) > 1.0) return null

        var best: Long? = null
        val window = ArrayDeque<Split>()
        for (split in valid) {
            val isFull = split.distanceM >= nominal * FULL_SPLIT_TOLERANCE
            val isConsecutive = window.lastOrNull()?.let { split.splitNumber == it.splitNumber + 1 } ?: true
            if (!isFull || !isConsecutive) window.clear()
            if (!isFull) continue
            window.addLast(split)
            if (window.size > windowSize) window.removeFirst()
            if (window.size == windowSize) {
                val distance = window.sumOf { it.distanceM }
                val scaled = (window.sumOf { it.durationMs } * (targetM / distance)).roundToLong()
                if (best == null || scaled < best) best = scaled
            }
        }
        return best
    }
}
