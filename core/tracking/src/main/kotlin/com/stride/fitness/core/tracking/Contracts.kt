package com.stride.fitness.core.tracking

import com.stride.fitness.core.tracking.model.LocationEvent
import com.stride.fitness.domain.model.ActivityType
import kotlinx.coroutines.flow.Flow

/** Source of GPS fixes. The Android implementation wraps `LocationManager`. */
interface LocationProvider {
    /** ACCESS_FINE_LOCATION is granted (approximate location is not enough for distance). */
    fun hasPreciseLocationPermission(): Boolean

    /** Location services are switched on. */
    fun isLocationEnabled(): Boolean

    /**
     * Cold flow of location events. Collecting subscribes to the platform; cancelling the
     * collection removes the listener. Throws [SecurityException] if permission is missing.
     */
    fun locationUpdates(config: LocationRequestConfig): Flow<LocationEvent>
}

/** Monotonic time source (`SystemClock.elapsedRealtimeNanos` on Android); immune to wall-clock changes. */
fun interface MonotonicClock {
    fun elapsedRealtimeNanos(): Long
}

/**
 * Starts work that needs the foreground service. Must only be called from an explicit user
 * action while the app is visible (Android forbids starting location services from the background).
 */
interface TrackingController {
    /** @return false if the platform refused to start the service (the app was not in the foreground). */
    fun startWorkout(activityType: ActivityType): Boolean

    /** Resumes a paused or recovered session, restarting the service if needed. @return false if refused. */
    fun resumeWorkout(): Boolean
}

/** Extra on the launch intent that asks the app to open the live workout screen. */
object TrackingIntents {
    const val EXTRA_OPEN_LIVE_WORKOUT = "com.stride.fitness.extra.OPEN_LIVE_WORKOUT"
}
