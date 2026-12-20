package com.stride.fitness.feature.tracking.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.stride.fitness.core.common.units.MetricFormatter
import com.stride.fitness.core.tracking.TrackingIntents
import com.stride.fitness.core.tracking.model.TrackingStatus
import com.stride.fitness.core.designsystem.component.labelRes
import com.stride.fitness.feature.tracking.R
import com.stride.fitness.core.designsystem.R as DesignR

/** Builds the ongoing workout notification with pause/resume and finish actions. */
internal class TrackingNotifications(private val context: Context) {

    private val manager = NotificationManagerCompat.from(context)

    fun createChannel() {
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_LOW)
                .setName(context.getString(R.string.tracking_channel_name))
                .setDescription(context.getString(R.string.tracking_channel_description))
                .setShowBadge(false)
                .build(),
        )
    }

    @SuppressLint("MissingPermission") // checked: without POST_NOTIFICATIONS the update is skipped
    fun notify(model: NotificationModel, elapsedMs: Long) {
        val canPost = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED || android.os.Build.VERSION.SDK_INT < 33
        if (canPost) manager.notify(NOTIFICATION_ID, build(model, elapsedMs))
    }

    fun build(model: NotificationModel, elapsedMs: Long): Notification {
        val activity = model.activityType?.let { context.getString(it.labelRes) }
            ?: context.getString(R.string.tracking_notification_starting)
        val distance = MetricFormatter.distance(model.distanceM10 * 10.0, model.units)
        val isActive = model.status == TrackingStatus.ACTIVE

        val text = when {
            model.status == TrackingStatus.FINISHING -> context.getString(R.string.tracking_notification_saving)
            model.status == TrackingStatus.PAUSED ->
                context.getString(R.string.tracking_notification_paused, MetricFormatter.duration(elapsedMs))
            model.isSignalLost -> context.getString(R.string.tracking_notification_searching_gps)
            else -> {
                val pace = MetricFormatter.pace(model.averagePaceSecKm?.toDouble(), model.units)
                context.getString(R.string.tracking_notification_avg_pace, pace.toString())
            }
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stride_notification)
            .setContentTitle(context.getString(R.string.tracking_notification_title, activity, distance.toString()))
            .setContentText(text)
            .setContentIntent(openAppIntent())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setShowWhen(isActive)
            .setUsesChronometer(isActive)
            // Chronometer base: the system ticks the timer, so no per-second updates are needed.
            .setWhen(System.currentTimeMillis() - elapsedMs)

        when (model.status) {
            TrackingStatus.ACTIVE -> builder
                .addAction(DesignR.drawable.ic_stride_pause, context.getString(R.string.tracking_action_pause), serviceIntent(TrackingService.ACTION_PAUSE, 1))
                .addAction(DesignR.drawable.ic_stride_stop, context.getString(R.string.tracking_action_finish), serviceIntent(TrackingService.ACTION_FINISH, 2))
            TrackingStatus.PAUSED -> builder
                .addAction(DesignR.drawable.ic_stride_play, context.getString(R.string.tracking_action_resume), serviceIntent(TrackingService.ACTION_RESUME, 3))
                .addAction(DesignR.drawable.ic_stride_stop, context.getString(R.string.tracking_action_finish), serviceIntent(TrackingService.ACTION_FINISH, 2))
            else -> Unit
        }
        return builder.build()
    }

    private fun serviceIntent(action: String, requestCode: Int): PendingIntent = PendingIntent.getService(
        context,
        requestCode,
        TrackingService.intent(context, action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Opens the app on the live workout screen (the app module handles the extra). */
    private fun openAppIntent(): PendingIntent? {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        launch.putExtra(TrackingIntents.EXTRA_OPEN_LIVE_WORKOUT, true)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    companion object {
        const val CHANNEL_ID = "workout_tracking"
        const val NOTIFICATION_ID = 1001
    }
}
