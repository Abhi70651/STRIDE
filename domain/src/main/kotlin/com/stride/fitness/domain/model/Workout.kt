package com.stride.fitness.domain.model

import java.time.Instant

enum class ActivityType {
    RUNNING,
    WALKING,
    CYCLING,
    HIKING,
}

enum class WorkoutStatus {
    /** Recording is active. */
    IN_PROGRESS,

    /** Recording paused by the user or auto-pause. */
    PAUSED,

    /** Finished and saved; only completed workouts count towards statistics. */
    COMPLETED,
}

/**
 * A recorded workout. All values are stored in SI units (metres, milliseconds, m/s);
 * conversion to the user's preferred units happens only at display time.
 */
data class Workout(
    val id: Long = 0,
    val activityType: ActivityType,
    val startTime: Instant,
    val endTime: Instant?,
    val durationMs: Long,
    val movingTimeMs: Long,
    val distanceM: Double,
    val avgPaceSecKm: Double?,
    val bestPaceSecKm: Double?,
    val avgSpeedMps: Double,
    val maxSpeedMps: Double,
    val elevationGainM: Double,
    val caloriesKcal: Double?,
    val status: WorkoutStatus,
    val notes: String?,
    val createdAt: Instant,
)

/** One split (e.g. each kilometre) of a workout. */
data class Split(
    val id: Long = 0,
    val workoutId: Long = 0,
    val splitNumber: Int,
    val distanceM: Double,
    val durationMs: Long,
    val paceSecKm: Double?,
    val elevationGainM: Double,
)

/** A single GPS fix recorded during a workout. */
data class LocationPoint(
    val id: Long = 0,
    val workoutId: Long = 0,
    val latitude: Double,
    val longitude: Double,
    val altitudeM: Double?,
    val accuracyM: Float?,
    val speedMps: Float?,
    val bearingDeg: Float?,
    val timestamp: Instant,
    /** False when the point was rejected by the GPS noise filter (kept for diagnostics). */
    val isAccepted: Boolean,
    /**
     * Continuous stretch of recording the point belongs to. A new segment starts on every
     * resume (and when the filter re-anchors after a GPS jump); distance never bridges segments.
     */
    val segment: Int = 0,
    /** Workout timer value (pauses excluded) when the fix was taken; `null` for legacy rows. */
    val activeElapsedMs: Long? = null,
    /** Why the GPS filter rejected this point; `null` when accepted. */
    val rejectReason: GpsRejectReason? = null,
)

/** A vertex of a route drawing (accepted fixes only, usually thinned). */
data class RoutePoint(val latitude: Double, val longitude: Double)

/** Why a raw GPS sample was not used for distance. Stored so the filter can be tuned later. */
enum class GpsRejectReason {
    INVALID_COORDINATES,
    INACCURATE,
    STATIONARY,
    IMPLAUSIBLE_SPEED,
}

/** A workout together with its splits, as shown on a summary screen. */
data class WorkoutDetail(
    val workout: Workout,
    val splits: List<Split>,
)
