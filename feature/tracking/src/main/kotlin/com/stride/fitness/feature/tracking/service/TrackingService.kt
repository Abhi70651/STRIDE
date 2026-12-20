package com.stride.fitness.feature.tracking.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.stride.fitness.core.common.units.UnitSystem
import com.stride.fitness.core.tracking.TrackingEngine
import com.stride.fitness.core.tracking.model.TrackingStatus
import com.stride.fitness.domain.model.ActivityType
import com.stride.fitness.domain.repository.UserProfileRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Foreground service (type `location`) that keeps the process and GPS alive while a workout is
 * recorded with the screen locked or the app in the background.
 *
 * - Only started by an explicit user action ([TrackingServiceController]) while the app is visible.
 * - START_NOT_STICKY: after a force-stop or reboot the workout is never restarted automatically;
 *   the engine offers the unfinished session for resume/finish on the next launch instead.
 * - Stops itself as soon as the engine is no longer recording (finished, discarded, failed).
 */
@AndroidEntryPoint
class TrackingService : Service() {

    @Inject lateinit var engine: TrackingEngine

    @Inject lateinit var userProfileRepository: UserProfileRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var notifications: TrackingNotifications
    private var isForeground = false
    private var observeJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        notifications = TrackingNotifications(this)
        notifications.createChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val activityType = intent.getStringExtra(EXTRA_ACTIVITY_TYPE)
                    ?.let { name -> ActivityType.entries.firstOrNull { it.name == name } }
                if (activityType != null && promoteToForeground()) {
                    scope.launch {
                        engine.start(activityType).join()
                        observeEngine()
                    }
                } else {
                    stopTracking()
                }
            }
            ACTION_RESUME -> if (promoteToForeground()) {
                scope.launch {
                    engine.resume().join()
                    observeEngine()
                }
            } else {
                stopTracking()
            }
            ACTION_PAUSE -> engine.pause()
            ACTION_FINISH -> engine.finish()
            else -> if (!isForeground) stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    /** Must run within seconds of startForegroundService(); false if the platform refuses. */
    private fun promoteToForeground(): Boolean {
        if (isForeground) return true
        return try {
            ServiceCompat.startForeground(
                this,
                TrackingNotifications.NOTIFICATION_ID,
                notifications.build(NotificationModel.starting(), elapsedMs = 0),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
            )
            isForeground = true
            true
        } catch (e: SecurityException) {
            false // location permission revoked
        } catch (e: IllegalStateException) {
            false // ForegroundServiceStartNotAllowedException: app no longer in the foreground
        }
    }

    private fun observeEngine() {
        if (observeJob?.isActive == true) return
        val units = userProfileRepository.observeProfile().map { it.preferredUnits }.catch { emit(UnitSystem.METRIC) }
        observeJob = scope.launch {
            combine(engine.state, units, NotificationModel::from)
                .distinctUntilChanged()
                .collect { model ->
                    if (model.keepsServiceAlive) {
                        notifications.notify(model, engine.state.value.metrics.elapsedMs)
                    } else {
                        stopTracking()
                    }
                }
        }
    }

    private fun stopTracking() {
        observeJob?.cancel()
        if (isForeground) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            isForeground = false
        }
        stopSelf()
    }

    override fun onDestroy() {
        // Releases the GPS listener; an ACTIVE session is paused, never silently left recording.
        engine.onServiceStopped()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        internal const val ACTION_START = "com.stride.fitness.tracking.START"
        internal const val ACTION_RESUME = "com.stride.fitness.tracking.RESUME"
        internal const val ACTION_PAUSE = "com.stride.fitness.tracking.PAUSE"
        internal const val ACTION_FINISH = "com.stride.fitness.tracking.FINISH"
        private const val EXTRA_ACTIVITY_TYPE = "activity_type"

        internal fun intent(context: Context, action: String) = Intent(context, TrackingService::class.java).setAction(action)

        internal fun startIntent(context: Context, activityType: ActivityType) =
            intent(context, ACTION_START).putExtra(EXTRA_ACTIVITY_TYPE, activityType.name)
    }
}

/** What the notification shows; equality decides when it is re-posted (not on every timer tick). */
internal data class NotificationModel(
    val status: TrackingStatus,
    val activityType: ActivityType?,
    val units: UnitSystem,
    val distanceM10: Long,
    val averagePaceSecKm: Long?,
    val isSignalLost: Boolean,
    val isReceivingLocation: Boolean,
) {
    val keepsServiceAlive: Boolean
        get() = status == TrackingStatus.ACTIVE || status == TrackingStatus.FINISHING ||
            (status == TrackingStatus.PAUSED && isReceivingLocation)

    companion object {
        fun starting() = NotificationModel(TrackingStatus.ACTIVE, null, UnitSystem.METRIC, 0, null, false, true)

        fun from(state: com.stride.fitness.core.tracking.model.TrackingState, units: UnitSystem) = NotificationModel(
            status = state.status,
            activityType = state.activityType,
            units = units,
            // Re-post every 10 m at most: enough to look live without waking the system each second.
            distanceM10 = (state.metrics.distanceM / 10).toLong(),
            averagePaceSecKm = state.metrics.averagePaceSecKm?.toLong(),
            isSignalLost = state.gps.signal == com.stride.fitness.core.tracking.model.GpsSignal.LOST ||
                state.gps.signal == com.stride.fitness.core.tracking.model.GpsSignal.DISABLED,
            isReceivingLocation = state.isReceivingLocation,
        )
    }
}
