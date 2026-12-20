package com.stride.fitness.core.tracking.model

import com.stride.fitness.domain.model.ActivityType
import com.stride.fitness.domain.model.RoutePoint
import java.time.Instant

/** One raw fix as delivered by the platform, before any filtering. */
data class LocationSample(
    val latitude: Double,
    val longitude: Double,
    val altitudeM: Double?,
    val horizontalAccuracyM: Float?,
    val speedMps: Float?,
    val bearingDeg: Float?,
    /** UTC wall-clock time of the fix. Stored for display only, never used for durations. */
    val timeEpochMs: Long,
    /** Monotonic time of the fix (`SystemClock.elapsedRealtimeNanos` base). Used for all durations. */
    val elapsedRealtimeNanos: Long,
)

/** What a [com.stride.fitness.core.tracking.LocationProvider] emits. */
sealed interface LocationEvent {
    data class Fix(val sample: LocationSample) : LocationEvent

    /** The user switched location off in system settings. */
    data object ProviderDisabled : LocationEvent

    data object ProviderEnabled : LocationEvent
}

enum class TrackingStatus {
    /** No session. */
    IDLE,

    /** Recording: the timer runs and accepted GPS samples add distance. */
    ACTIVE,

    /** Timer stopped, no distance is added. Also the state of a recovered session. */
    PAUSED,

    /** Final save in progress; further commands are ignored. */
    FINISHING,

    /** Saved; [TrackingState.completedWorkoutId] holds the workout id until acknowledged. */
    FINISHED,
}

enum class GpsSignal {
    /** Waiting for the first fix. */
    SEARCHING,

    /** Accuracy at or better than the preferred accuracy (10 m by default). */
    GOOD,

    /** Usable but noisier than preferred. */
    FAIR,

    /** Worse than the rejection threshold: samples are recorded raw but not used. */
    POOR,

    /** No fix for a while (tunnel, indoors). Distance resumes when fixes return. */
    LOST,

    /** Location is switched off on the device. */
    DISABLED,
}

data class GpsStatus(
    val signal: GpsSignal = GpsSignal.SEARCHING,
    /** Horizontal accuracy of the latest fix in metres, if known. */
    val accuracyM: Float? = null,
)

/**
 * Metrics shown while recording. All values are SI (metres, ms, m/s, s/km); `null` means there
 * is not enough reliable data yet and the UI must show a placeholder instead of a number.
 */
data class LiveMetrics(
    val distanceM: Double = 0.0,
    /** Timer value: time since start minus manual pauses. */
    val elapsedMs: Long = 0,
    /** Part of [elapsedMs] spent actually moving. */
    val movingTimeMs: Long = 0,
    val currentPaceSecKm: Double? = null,
    val averagePaceSecKm: Double? = null,
    val bestPaceSecKm: Double? = null,
    val currentSpeedMps: Double? = null,
    val averageSpeedMps: Double? = null,
    val maxSpeedMps: Double = 0.0,
    val elevationGainM: Double = 0.0,
    val completedSplits: Int = 0,
)

enum class TrackingError {
    /** Precise location permission is missing or was revoked. */
    PERMISSION_DENIED,

    /** Location is switched off; tracking cannot start. */
    GPS_DISABLED,

    /** The platform refused or failed to deliver location updates. */
    LOCATION_UNAVAILABLE,

    /** Recording continues but the latest GPS batch could not be written yet (retried). */
    PERSISTENCE_FAILED,

    /** The final save failed; the session is paused and can be finished again. */
    SAVE_FAILED,

    /** The session could not be created. */
    START_FAILED,
}

data class TrackingState(
    val status: TrackingStatus = TrackingStatus.IDLE,
    val workoutId: Long? = null,
    val activityType: ActivityType? = null,
    val startedAt: Instant? = null,
    val metrics: LiveMetrics = LiveMetrics(),
    val gps: GpsStatus = GpsStatus(),
    val route: List<RoutePoint> = emptyList(),
    /** True when the session was restored from the database after the app process died. */
    val isRecovered: Boolean = false,
    /** True while the location subscription is running (service alive). */
    val isReceivingLocation: Boolean = false,
    val error: TrackingError? = null,
    val completedWorkoutId: Long? = null,
) {
    val hasSession: Boolean
        get() = status == TrackingStatus.ACTIVE || status == TrackingStatus.PAUSED || status == TrackingStatus.FINISHING
}
