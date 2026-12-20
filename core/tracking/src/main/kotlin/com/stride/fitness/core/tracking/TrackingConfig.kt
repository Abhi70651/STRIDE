package com.stride.fitness.core.tracking

import com.stride.fitness.domain.model.ActivityType

/** How often the platform is asked for fixes. */
data class LocationRequestConfig(
    val intervalMs: Long = 1_000,
    val minUpdateIntervalMs: Long = 500,
)

/**
 * GPS noise-filter tuning. These are starting values for outdoor use, not guarantees: they are
 * meant to be adjusted after real-world testing (raw samples are stored to make that possible).
 */
data class GpsFilterConfig(
    /** Fixes less accurate than this are recorded raw but never used for distance. */
    val maxAccuracyM: Float = 20f,
    /** Accuracy considered "good" for the signal indicator. */
    val preferredAccuracyM: Float = 10f,
    /** Movement smaller than this from the last accepted fix is treated as standing still. */
    val minDisplacementM: Double = 3.0,
    /** Device-reported speed below this, with movement within the accuracy radius, is drift. */
    val stationarySpeedMps: Float = 0.4f,
    /** Fastest plausible speed for the activity; faster implied movement is a GPS jump. */
    val maxSpeedMps: Double,
    /** After this many consecutive "jumps" the filter trusts the new position (re-anchors). */
    val reanchorAfterJumps: Int = 5,
) {
    companion object {
        fun forActivity(activityType: ActivityType): GpsFilterConfig = GpsFilterConfig(
            maxSpeedMps = when (activityType) {
                ActivityType.RUNNING -> 12.5 // ~45 km/h: above any sprint, below car-speed jumps
                ActivityType.WALKING -> 7.0 // allows breaking into a run
                ActivityType.HIKING -> 7.0
                ActivityType.CYCLING -> 30.0 // ~108 km/h: steep descents
            },
        )
    }
}

data class TrackingConfig(
    val location: LocationRequestConfig = LocationRequestConfig(),
    /** No fix for this long marks the signal as lost. */
    val signalLostAfterMs: Long = 10_000,
    /** GPS points are written in batches of this size... */
    val persistBatchSize: Int = 15,
    /** ...or at least this often, whichever comes first. */
    val persistIntervalMs: Long = 10_000,
    /** Current pace uses accepted samples from this trailing window. */
    val paceWindowMs: Long = 20_000,
    /** Maximum vertices kept for the on-screen route preview. */
    val routePreviewMaxPoints: Int = 400,
    /** UI timer refresh. */
    val tickIntervalMs: Long = 1_000,
)
