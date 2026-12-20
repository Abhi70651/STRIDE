package com.stride.fitness.core.tracking.calc

import com.stride.fitness.domain.model.ActivityType

/**
 * Rough energy estimate: MET x body weight (kg) x moving hours, with METs from the Compendium of
 * Physical Activities chosen by average speed. Returns `null` without a body weight: an estimate
 * built on an assumed weight would be invented data.
 */
object CalorieEstimator {

    fun estimateKcal(activityType: ActivityType, weightKg: Double?, movingTimeMs: Long, averageSpeedMps: Double?): Double? {
        if (weightKg == null || weightKg <= 0 || movingTimeMs <= 0 || averageSpeedMps == null) return null
        val met = met(activityType, averageSpeedMps * 3.6)
        return met * weightKg * (movingTimeMs / 3_600_000.0)
    }

    internal fun met(activityType: ActivityType, kmh: Double): Double = when (activityType) {
        // Running cost is close to 1 MET per km/h across normal paces.
        ActivityType.RUNNING -> kmh.coerceIn(6.0, 23.0)
        ActivityType.WALKING -> when {
            kmh < 3.2 -> 2.8
            kmh < 4.8 -> 3.5
            kmh < 5.6 -> 4.3
            kmh < 6.4 -> 5.0
            else -> 7.0
        }
        ActivityType.HIKING -> 6.0
        ActivityType.CYCLING -> when {
            kmh < 16.0 -> 4.0
            kmh < 19.2 -> 6.8
            kmh < 22.4 -> 8.0
            kmh < 25.6 -> 10.0
            else -> 12.0
        }
    }
}
