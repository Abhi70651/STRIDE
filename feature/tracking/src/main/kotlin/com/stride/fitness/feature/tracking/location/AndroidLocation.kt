package com.stride.fitness.feature.tracking.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import com.stride.fitness.core.tracking.LocationProvider
import com.stride.fitness.core.tracking.LocationRequestConfig
import com.stride.fitness.core.tracking.MonotonicClock
import com.stride.fitness.core.tracking.model.LocationEvent
import com.stride.fitness.core.tracking.model.LocationSample
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject

/**
 * [LocationProvider] on the platform `LocationManager` GPS provider (no Google Play Services).
 * Fixes are never logged: coordinates are personal data.
 */
internal class LocationManagerProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) : LocationProvider {

    private val locationManager: LocationManager = context.getSystemService(LocationManager::class.java)

    override fun hasPreciseLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    override fun isLocationEnabled(): Boolean =
        LocationManagerCompat.isLocationEnabled(locationManager) &&
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)

    @SuppressLint("MissingPermission") // checked below; a revoke mid-call surfaces as SecurityException
    override fun locationUpdates(config: LocationRequestConfig): Flow<LocationEvent> = callbackFlow {
        if (!hasPreciseLocationPermission()) throw SecurityException("ACCESS_FINE_LOCATION not granted")

        val listener = object : LocationListenerCompat {
            override fun onLocationChanged(location: Location) {
                trySend(LocationEvent.Fix(location.toSample()))
            }

            override fun onProviderDisabled(provider: String) {
                trySend(LocationEvent.ProviderDisabled)
            }

            override fun onProviderEnabled(provider: String) {
                trySend(LocationEvent.ProviderEnabled)
            }
        }
        val request = LocationRequestCompat.Builder(config.intervalMs)
            .setQuality(LocationRequestCompat.QUALITY_HIGH_ACCURACY)
            .setMinUpdateIntervalMillis(config.minUpdateIntervalMs)
            // Displacement filtering happens in GpsFilter so stationary fixes still update the UI.
            .setMinUpdateDistanceMeters(0f)
            .build()

        // Callbacks only enqueue into the channel, so the main looper is never blocked.
        LocationManagerCompat.requestLocationUpdates(
            locationManager,
            LocationManager.GPS_PROVIDER,
            request,
            listener,
            Looper.getMainLooper(),
        )
        if (!isLocationEnabled()) trySend(LocationEvent.ProviderDisabled)

        awaitClose { LocationManagerCompat.removeUpdates(locationManager, listener) }
    }

    private fun Location.toSample() = LocationSample(
        latitude = latitude,
        longitude = longitude,
        altitudeM = if (hasAltitude()) altitude else null,
        horizontalAccuracyM = if (hasAccuracy()) accuracy else null,
        speedMps = if (hasSpeed()) speed else null,
        bearingDeg = if (hasBearing()) bearing else null,
        timeEpochMs = time,
        // Same time base as SystemClock.elapsedRealtimeNanos(); 0 only from broken mock providers.
        elapsedRealtimeNanos = elapsedRealtimeNanos.takeIf { it > 0 } ?: SystemClock.elapsedRealtimeNanos(),
    )
}

internal class AndroidMonotonicClock @Inject constructor() : MonotonicClock {
    override fun elapsedRealtimeNanos(): Long = SystemClock.elapsedRealtimeNanos()
}
