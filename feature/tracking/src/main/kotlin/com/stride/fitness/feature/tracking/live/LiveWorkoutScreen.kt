package com.stride.fitness.feature.tracking.live

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stride.fitness.core.common.units.MetricFormatter
import com.stride.fitness.core.common.units.UnitSystem
import com.stride.fitness.core.designsystem.component.EmptyState
import com.stride.fitness.core.designsystem.component.LoadingState
import com.stride.fitness.core.designsystem.component.MetricDisplay
import com.stride.fitness.core.designsystem.component.MetricSize
import com.stride.fitness.core.designsystem.component.RouteMap
import com.stride.fitness.core.designsystem.component.StrideCard
import com.stride.fitness.core.designsystem.component.StrideCardStyle
import com.stride.fitness.core.designsystem.component.StridePrimaryButton
import com.stride.fitness.core.designsystem.component.StrideSecondaryButton
import com.stride.fitness.core.designsystem.component.labelRes
import com.stride.fitness.core.designsystem.icon.StrideIcon
import com.stride.fitness.core.designsystem.icon.StrideIcons
import com.stride.fitness.core.designsystem.theme.StrideTheme
import com.stride.fitness.core.tracking.model.GpsSignal
import com.stride.fitness.core.tracking.model.LiveMetrics
import com.stride.fitness.core.tracking.model.TrackingError
import com.stride.fitness.core.tracking.model.TrackingState
import com.stride.fitness.core.tracking.model.TrackingStatus
import com.stride.fitness.feature.tracking.R
import com.stride.fitness.core.designsystem.R as DesignR

@Composable
fun LiveWorkoutRoute(
    onClose: () -> Unit,
    onWorkoutSaved: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LiveWorkoutViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalActivity.current

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val fine = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarse = result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val blocked = !fine && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION)
        viewModel.onPermissionResult(fineGranted = fine, approximateOnly = coarse && !fine, blocked = blocked)
    }

    LifecycleResumeEffect(Unit) {
        viewModel.onScreenVisible()
        onPauseOrDispose {}
    }

    val completedId = state.tracking.completedWorkoutId
    LaunchedEffect(state.tracking.status, completedId) {
        if (state.tracking.status == TrackingStatus.FINISHED && completedId != null) {
            onWorkoutSaved(completedId)
            viewModel.onSavedWorkoutShown()
        }
    }

    LiveWorkoutScreen(
        state = state,
        actions = LiveWorkoutActions(
            onClose = onClose,
            onPause = viewModel::pause,
            onResume = viewModel::resume,
            onFinish = viewModel::finish,
            onDiscard = {
                viewModel.discard()
                onClose()
            },
            onRequestPermission = { permissionLauncher.launch(requestedPermissions()) },
            onRetry = viewModel::retryPendingAction,
            onDismissPrompt = viewModel::dismissPrompt,
            onDismissError = viewModel::clearError,
        ),
        modifier = modifier,
    )
}

private fun requestedPermissions(): Array<String> = buildList {
    add(Manifest.permission.ACCESS_FINE_LOCATION)
    add(Manifest.permission.ACCESS_COARSE_LOCATION)
    // Asked together so the workout notification can be shown; recording works without it.
    if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
}.toTypedArray()

class LiveWorkoutActions(
    val onClose: () -> Unit,
    val onPause: () -> Unit,
    val onResume: () -> Unit,
    val onFinish: () -> Unit,
    val onDiscard: () -> Unit,
    val onRequestPermission: () -> Unit,
    val onRetry: () -> Unit,
    val onDismissPrompt: () -> Unit,
    val onDismissError: () -> Unit,
)

@Composable
fun LiveWorkoutScreen(state: LiveWorkoutUiState, actions: LiveWorkoutActions, modifier: Modifier = Modifier) {
    val tracking = state.tracking
    val error = tracking.error
    Box(modifier.fillMaxSize()) {
        when {
            tracking.hasSession -> TrackingContent(state, actions)
            tracking.status == TrackingStatus.FINISHED -> LoadingState(Modifier.fillMaxSize())
            state.prompt != null -> CenteredPanel { PromptCard(state.prompt, actions, inSession = false) }
            error != null -> CenteredPanel { StartErrorCard(error, actions) }
            state.isStarting -> CenteredPanel {
                LoadingState()
                Text(stringResource(R.string.live_starting), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            }
            else -> CenteredPanel {
                EmptyState(
                    icon = StrideIcons.Track,
                    title = stringResource(R.string.live_no_session_title),
                    message = stringResource(R.string.live_no_session_message),
                    actionLabel = stringResource(R.string.live_back),
                    onAction = actions.onClose,
                )
            }
        }
    }
}

@Composable
private fun CenteredPanel(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(StrideTheme.spacing.screenHorizontal),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content() }
}

@Composable
private fun TrackingContent(state: LiveWorkoutUiState, actions: LiveWorkoutActions) {
    val tracking = state.tracking
    val metrics = tracking.metrics
    val units = state.units
    val spacing = StrideTheme.spacing
    var showFinishDialog by rememberSaveable { mutableStateOf(false) }
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(horizontal = spacing.screenHorizontal)) {
        TopRow(tracking, actions.onClose)
        StatusBanner(tracking, actions)

        Spacer(Modifier.height(spacing.sm))
        PaceHero(metrics, units, isPaused = tracking.status == TrackingStatus.PAUSED)

        Spacer(Modifier.height(spacing.md))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val distance = MetricFormatter.distance(metrics.distanceM, units)
            MetricDisplay(distance.value, stringResource(R.string.live_distance), unit = distance.unit, size = MetricSize.Large)
            MetricDisplay(
                MetricFormatter.duration(metrics.elapsedMs),
                stringResource(R.string.live_time),
                size = MetricSize.Large,
                horizontalAlignment = Alignment.End,
            )
        }

        Spacer(Modifier.height(spacing.md))
        SecondaryMetrics(metrics, tracking, units)

        Spacer(Modifier.height(spacing.md))
        RouteCard(tracking, Modifier.weight(1f).fillMaxWidth())

        state.prompt?.let {
            Spacer(Modifier.height(spacing.sm))
            PromptCard(it, actions, inSession = true)
        }

        Spacer(Modifier.height(spacing.md))
        Controls(
            status = tracking.status,
            onPause = actions.onPause,
            onResume = actions.onResume,
            onFinish = { showFinishDialog = true },
        )
        Spacer(Modifier.height(spacing.md))
    }

    if (showFinishDialog) {
        FinishDialog(
            metrics = metrics,
            units = units,
            onSave = {
                showFinishDialog = false
                actions.onFinish()
            },
            onDiscard = {
                showFinishDialog = false
                showDiscardDialog = true
            },
            onDismiss = { showFinishDialog = false },
        )
    }
    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(stringResource(R.string.live_discard_title)) },
            text = { Text(stringResource(R.string.live_discard_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    actions.onDiscard()
                }) { Text(stringResource(R.string.live_discard), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDiscardDialog = false }) { Text(stringResource(R.string.live_cancel)) } },
        )
    }
}

@Composable
private fun TopRow(tracking: TrackingState, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose) {
            StrideIcon(StrideIcons.Back, contentDescription = stringResource(DesignR.string.designsystem_navigate_back))
        }
        Text(
            text = tracking.activityType?.let { stringResource(it.labelRes) }.orEmpty().uppercase(),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (tracking.status == TrackingStatus.PAUSED) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    stringResource(R.string.live_paused).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
        }
        GpsIndicator(tracking)
    }
}

@Composable
private fun GpsIndicator(tracking: TrackingState) {
    val signal = tracking.gps.signal
    val (icon, color) = when (signal) {
        GpsSignal.GOOD -> StrideIcons.Gps to MaterialTheme.colorScheme.onSurface
        GpsSignal.FAIR, GpsSignal.SEARCHING -> StrideIcons.Gps to MaterialTheme.colorScheme.onSurfaceVariant
        GpsSignal.POOR, GpsSignal.LOST, GpsSignal.DISABLED -> StrideIcons.GpsOff to MaterialTheme.colorScheme.error
    }
    val description = "${stringResource(R.string.live_gps_accuracy)}: ${signal.name.lowercase()}"
    StrideIcon(icon, contentDescription = description, tint = color, modifier = Modifier.padding(8.dp).size(24.dp))
}

/** At most one banner, most important first. Never hides the metrics. */
@Composable
private fun StatusBanner(tracking: TrackingState, actions: LiveWorkoutActions) {
    val context = LocalContext.current
    val message: Int? = when {
        tracking.error == TrackingError.SAVE_FAILED -> R.string.live_save_failed
        tracking.error == TrackingError.PERMISSION_DENIED -> R.string.error_permission_revoked
        tracking.error == TrackingError.LOCATION_UNAVAILABLE -> R.string.error_location_unavailable
        tracking.isRecovered -> R.string.live_recovered
        tracking.status == TrackingStatus.PAUSED -> null
        tracking.gps.signal == GpsSignal.DISABLED -> R.string.live_gps_disabled
        tracking.gps.signal == GpsSignal.LOST -> R.string.live_gps_lost
        tracking.gps.signal == GpsSignal.SEARCHING -> R.string.live_gps_searching
        tracking.gps.signal == GpsSignal.POOR -> R.string.live_gps_poor
        tracking.error == TrackingError.PERSISTENCE_FAILED -> R.string.live_persist_failed
        else -> null
    }
    if (message == null) return
    val isWarning = tracking.error != null || tracking.gps.signal == GpsSignal.DISABLED || tracking.gps.signal == GpsSignal.LOST
    StrideCard(
        style = if (isWarning) StrideCardStyle.Outlined else StrideCardStyle.Filled,
        contentPadding = 14.dp,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(stringResource(message), style = MaterialTheme.typography.bodyMedium)
        if (tracking.gps.signal == GpsSignal.DISABLED && tracking.status == TrackingStatus.ACTIVE) {
            TextButton(onClick = { context.openLocationSettings() }) { Text(stringResource(R.string.live_open_location_settings).uppercase()) }
        }
        if (tracking.error == TrackingError.PERMISSION_DENIED || tracking.error == TrackingError.LOCATION_UNAVAILABLE) {
            TextButton(onClick = actions.onDismissError) { Text(stringResource(R.string.live_cancel).uppercase()) }
        }
    }
}

/** The hero number: current pace, readable at arm's length while running. */
@Composable
private fun PaceHero(metrics: LiveMetrics, units: UnitSystem, isPaused: Boolean) {
    val pace = MetricFormatter.pace(if (isPaused) null else metrics.currentPaceSecKm, units)
    val label = stringResource(R.string.live_current_pace)
    Column(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$label ${pace.value} ${pace.unit}" },
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = pace.value,
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 96.sp, lineHeight = 100.sp, letterSpacing = (-0.04).em),
                fontWeight = FontWeight.Black,
                modifier = Modifier.alignByBaseline(),
            )
            Spacer(Modifier.width(6.dp))
            Text(pace.unit, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.alignByBaseline())
        }
        Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SecondaryMetrics(metrics: LiveMetrics, tracking: TrackingState, units: UnitSystem) {
    val avgPace = MetricFormatter.pace(metrics.averagePaceSecKm, units)
    val speed = metrics.currentSpeedMps?.takeIf { tracking.status == TrackingStatus.ACTIVE }?.let { MetricFormatter.speed(it, units) }
    val accuracy = tracking.gps.accuracyM?.takeIf {
        tracking.gps.signal != GpsSignal.LOST && tracking.gps.signal != GpsSignal.DISABLED
    }?.let { stringResource(R.string.live_accuracy_value, Math.round(it)) }

    StrideCard(style = StrideCardStyle.Filled, contentPadding = 16.dp, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            MetricDisplay(avgPace.value, stringResource(R.string.live_avg_pace), unit = avgPace.unit, modifier = Modifier.weight(1f))
            MetricDisplay(
                speed?.value ?: MetricFormatter.PLACEHOLDER,
                stringResource(R.string.live_speed),
                unit = speed?.unit ?: if (units == UnitSystem.METRIC) "km/h" else "mph",
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            MetricDisplay(accuracy ?: MetricFormatter.PLACEHOLDER, stringResource(R.string.live_gps_accuracy), modifier = Modifier.weight(1f))
            MetricDisplay(MetricFormatter.duration(metrics.movingTimeMs), stringResource(R.string.live_moving_time), modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun RouteCard(tracking: TrackingState, modifier: Modifier = Modifier) {
    StrideCard(style = StrideCardStyle.Outlined, contentPadding = 0.dp, modifier = modifier.heightIn(min = 96.dp)) {
        if (tracking.route.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.live_route_waiting),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            RouteMap(
                route = tracking.route,
                contentDescription = stringResource(R.string.live_route_description),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun Controls(status: TrackingStatus, onPause: () -> Unit, onResume: () -> Unit, onFinish: () -> Unit) {
    if (status == TrackingStatus.FINISHING) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            LinearProgressIndicator(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.live_saving), style = MaterialTheme.typography.titleMedium)
        }
        return
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (status == TrackingStatus.ACTIVE) {
            StridePrimaryButton(stringResource(R.string.live_pause), onPause, Modifier.weight(1f), leadingIcon = StrideIcons.Pause)
        } else {
            StridePrimaryButton(stringResource(R.string.live_resume), onResume, Modifier.weight(1f), leadingIcon = StrideIcons.Play)
        }
        StrideSecondaryButton(stringResource(R.string.live_finish), onFinish, Modifier.weight(1f), leadingIcon = StrideIcons.Stop)
    }
}

@Composable
private fun FinishDialog(metrics: LiveMetrics, units: UnitSystem, onSave: () -> Unit, onDiscard: () -> Unit, onDismiss: () -> Unit) {
    val message = if (metrics.distanceM < 10.0) {
        stringResource(R.string.live_finish_empty_message)
    } else {
        stringResource(
            R.string.live_finish_message,
            MetricFormatter.distance(metrics.distanceM, units).toString(),
            MetricFormatter.duration(metrics.elapsedMs),
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.live_finish_title)) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onSave) { Text(stringResource(R.string.live_finish_save)) } },
        dismissButton = {
            Row {
                TextButton(onClick = onDiscard) { Text(stringResource(R.string.live_discard), color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.live_finish_keep_going)) }
            }
        },
    )
}

@Composable
private fun PromptCard(prompt: LocationPrompt, actions: LiveWorkoutActions, inSession: Boolean) {
    val context = LocalContext.current
    val (title, message) = when (prompt) {
        LocationPrompt.REQUEST_PERMISSION -> R.string.permission_title to R.string.permission_message
        LocationPrompt.APPROXIMATE_ONLY -> R.string.permission_approximate_title to R.string.permission_approximate_message
        LocationPrompt.PERMISSION_BLOCKED -> R.string.permission_blocked_title to R.string.permission_blocked_message
        LocationPrompt.LOCATION_OFF -> R.string.location_off_title to R.string.location_off_message
        LocationPrompt.START_REFUSED -> null to R.string.start_refused_message
    }
    StrideCard(style = StrideCardStyle.Filled, modifier = Modifier.fillMaxWidth()) {
        if (title != null) {
            Text(stringResource(title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
        }
        Text(stringResource(message), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(16.dp))
        when (prompt) {
            LocationPrompt.REQUEST_PERMISSION ->
                StridePrimaryButton(stringResource(R.string.permission_allow), actions.onRequestPermission, leadingIcon = StrideIcons.Gps)
            LocationPrompt.APPROXIMATE_ONLY -> {
                StridePrimaryButton(stringResource(R.string.permission_allow), actions.onRequestPermission, leadingIcon = StrideIcons.Gps)
                Spacer(Modifier.height(8.dp))
                StrideSecondaryButton(stringResource(R.string.permission_open_settings), { context.openAppSettings() })
            }
            LocationPrompt.PERMISSION_BLOCKED ->
                StridePrimaryButton(stringResource(R.string.permission_open_settings), { context.openAppSettings() })
            LocationPrompt.LOCATION_OFF ->
                StridePrimaryButton(stringResource(R.string.live_open_location_settings), { context.openLocationSettings() })
            LocationPrompt.START_REFUSED ->
                StridePrimaryButton(stringResource(R.string.try_again), actions.onRetry)
        }
        Spacer(Modifier.height(8.dp))
        TextButton(
            onClick = if (inSession) actions.onDismissPrompt else actions.onClose,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) { Text(stringResource(if (inSession) R.string.live_cancel else R.string.live_back).uppercase()) }
    }
}

@Composable
private fun StartErrorCard(error: TrackingError, actions: LiveWorkoutActions) {
    val context = LocalContext.current
    val message = when (error) {
        TrackingError.PERMISSION_DENIED -> R.string.permission_blocked_message
        TrackingError.GPS_DISABLED -> R.string.location_off_message
        TrackingError.LOCATION_UNAVAILABLE -> R.string.error_location_unavailable
        TrackingError.START_FAILED, TrackingError.SAVE_FAILED, TrackingError.PERSISTENCE_FAILED -> R.string.error_start_failed
    }
    StrideCard(style = StrideCardStyle.Filled, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(message), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(16.dp))
        when (error) {
            TrackingError.PERMISSION_DENIED -> StridePrimaryButton(stringResource(R.string.permission_open_settings), { context.openAppSettings() })
            TrackingError.GPS_DISABLED -> StridePrimaryButton(stringResource(R.string.live_open_location_settings), { context.openLocationSettings() })
            else -> Unit
        }
        Spacer(Modifier.height(8.dp))
        TextButton(
            onClick = {
                actions.onDismissError()
                actions.onClose()
            },
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) { Text(stringResource(R.string.live_back).uppercase()) }
    }
}

private fun Context.openAppSettings() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

private fun Context.openLocationSettings() {
    startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
