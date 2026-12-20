package com.stride.fitness.feature.tracking.service

import android.content.Context
import androidx.core.content.ContextCompat
import com.stride.fitness.core.tracking.TrackingController
import com.stride.fitness.domain.model.ActivityType
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Starts the foreground service; called from a user tap while the app is on screen. */
internal class TrackingServiceController @Inject constructor(
    @ApplicationContext private val context: Context,
) : TrackingController {

    override fun startWorkout(activityType: ActivityType): Boolean =
        startService { TrackingService.startIntent(context, activityType) }

    override fun resumeWorkout(): Boolean = startService { TrackingService.intent(context, TrackingService.ACTION_RESUME) }

    private inline fun startService(intent: () -> android.content.Intent): Boolean = try {
        ContextCompat.startForegroundService(context, intent())
        true
    } catch (e: IllegalStateException) {
        // Android 12+: ForegroundServiceStartNotAllowedException when the app is in the background.
        false
    } catch (e: SecurityException) {
        false
    }
}
