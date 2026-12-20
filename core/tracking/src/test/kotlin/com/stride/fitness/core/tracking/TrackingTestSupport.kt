package com.stride.fitness.core.tracking

import com.stride.fitness.core.tracking.calc.DistanceCalculator
import com.stride.fitness.core.tracking.model.LocationEvent
import com.stride.fitness.core.tracking.model.LocationSample
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow

/** Metres per degree of latitude on the haversine sphere. */
val METRES_PER_DEGREE: Double = DistanceCalculator.EARTH_RADIUS_M * Math.PI / 180.0

const val START_LAT = 52.0
const val START_LON = 4.0

/** A fix [northM] metres north of the start, taken [seconds] after time zero. */
fun fix(
    northM: Double,
    seconds: Double,
    accuracyM: Float? = 5f,
    speedMps: Float? = null,
    altitudeM: Double? = null,
    eastM: Double = 0.0,
) = LocationSample(
    latitude = START_LAT + northM / METRES_PER_DEGREE,
    longitude = START_LON + eastM / (METRES_PER_DEGREE * Math.cos(Math.toRadians(START_LAT))),
    altitudeM = altitudeM,
    horizontalAccuracyM = accuracyM,
    speedMps = speedMps,
    bearingDeg = null,
    timeEpochMs = 1_800_000_000_000L + (seconds * 1_000).toLong(),
    elapsedRealtimeNanos = (seconds * 1e9).toLong(),
)

/** Scriptable [LocationProvider]: tests push events and inspect subscriptions. */
class FakeLocationProvider : LocationProvider {
    val events = MutableSharedFlow<LocationEvent>(extraBufferCapacity = 256)
    var permissionGranted = true
    var locationEnabled = true
    var failWith: Exception? = null
    var subscriptions = 0
        private set
    var activeSubscriptions = 0
        private set

    override fun hasPreciseLocationPermission() = permissionGranted
    override fun isLocationEnabled() = locationEnabled

    override fun locationUpdates(config: LocationRequestConfig): Flow<LocationEvent> = flow {
        failWith?.let { throw it }
        subscriptions++
        activeSubscriptions++
        try {
            events.collect { emit(it) }
        } finally {
            activeSubscriptions--
        }
    }
}
