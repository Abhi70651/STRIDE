package com.stride.fitness.feature.activityselection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stride.fitness.core.common.units.MetricFormatter
import com.stride.fitness.core.common.units.UnitSystem
import com.stride.fitness.core.designsystem.component.SectionHeader
import com.stride.fitness.core.designsystem.component.StrideCard
import com.stride.fitness.core.designsystem.component.StrideCardStyle
import com.stride.fitness.core.designsystem.component.StridePrimaryButton
import com.stride.fitness.core.designsystem.component.StrideScreenHeader
import com.stride.fitness.core.designsystem.component.iconRes
import com.stride.fitness.core.designsystem.component.labelRes
import com.stride.fitness.core.designsystem.icon.StrideIcon
import com.stride.fitness.core.designsystem.icon.StrideIcons
import com.stride.fitness.core.designsystem.theme.StrideTheme
import com.stride.fitness.domain.model.ActivityType

@Composable
fun TrackRoute(
    onStartWorkout: (ActivityType) -> Unit,
    onOpenLiveWorkout: () -> Unit,
    onOpenWorkoutSummary: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TrackViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TrackScreen(
        state = state,
        onSelect = viewModel::selectActivity,
        onStart = onStartWorkout,
        onOpenLiveWorkout = onOpenLiveWorkout,
        onOpenSavedWorkout = { id ->
            viewModel.onSavedWorkoutOpened()
            onOpenWorkoutSummary(id)
        },
        modifier = modifier,
    )
}

@Composable
fun TrackScreen(
    state: TrackUiState,
    onSelect: (ActivityType) -> Unit,
    onStart: (ActivityType) -> Unit,
    onOpenLiveWorkout: () -> Unit,
    onOpenSavedWorkout: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = StrideTheme.spacing
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.md),
    ) {
        StrideScreenHeader(
            title = stringResource(R.string.track_title),
            subtitle = stringResource(R.string.track_subtitle),
        )

        val session = state.session
        if (session != null) {
            SessionCard(session, state.units, onOpenLiveWorkout, Modifier.padding(top = spacing.sm))
        } else if (state.savedWorkoutId != null) {
            val id = state.savedWorkoutId
            StrideCard(style = StrideCardStyle.Highlight, modifier = Modifier.fillMaxWidth().padding(top = spacing.sm)) {
                Text(stringResource(R.string.track_saved_title), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(spacing.md))
                StridePrimaryButton(stringResource(R.string.track_view_summary), { onOpenSavedWorkout(id) })
            }
        }

        SectionHeader(stringResource(R.string.track_choose_activity))
        ActivityGrid(state.activities, state.selected, onSelect)

        Spacer(Modifier.height(spacing.lg))
        StrideCard(style = StrideCardStyle.Filled, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StrideIcon(StrideIcons.Lock, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(spacing.sm))
                Text(stringResource(R.string.track_gps_title), style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(spacing.xs))
            Text(
                stringResource(R.string.track_gps_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(spacing.lg))
        val selected = state.selected
        StridePrimaryButton(
            text = if (selected != null) {
                stringResource(R.string.track_start_activity, stringResource(selected.labelRes))
            } else {
                stringResource(R.string.track_start)
            },
            leadingIcon = StrideIcons.Track,
            // One session at a time: while one exists, the card above leads back to it.
            enabled = selected != null && session == null,
            onClick = { selected?.let(onStart) },
        )
    }
}

@Composable
private fun SessionCard(session: SessionSummary, units: UnitSystem, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val title = when {
        session.isRecovered -> R.string.track_recovered_title
        session.isPaused -> R.string.track_paused_title
        else -> R.string.track_in_progress_title
    }
    StrideCard(style = StrideCardStyle.Highlight, modifier = modifier.fillMaxWidth()) {
        Text(stringResource(title), style = MaterialTheme.typography.titleLarge)
        Text(
            stringResource(
                R.string.track_in_progress_detail,
                stringResource(session.activityType.labelRes),
                MetricFormatter.distance(session.distanceM, units).toString(),
                MetricFormatter.duration(session.elapsedMs),
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(StrideTheme.spacing.md))
        StridePrimaryButton(stringResource(R.string.track_return_to_workout), onOpen, leadingIcon = StrideIcons.Play)
    }
}

@Composable
private fun ActivityGrid(activities: List<ActivityType>, selected: ActivityType?, onSelect: (ActivityType) -> Unit) {
    val spacing = StrideTheme.spacing
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(spacing.md)) {
        activities.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
                row.forEach { activity ->
                    ActivityOption(
                        activity = activity,
                        isSelected = activity == selected,
                        onClick = { onSelect(activity) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ActivityOption(activity: ActivityType, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    StrideCard(
        style = if (isSelected) StrideCardStyle.Highlight else StrideCardStyle.Outlined,
        modifier = modifier.selectable(selected = isSelected, onClick = onClick, role = Role.RadioButton),
    ) {
        StrideIcon(activity.iconRes, contentDescription = null, modifier = Modifier.size(32.dp))
        Spacer(Modifier.height(StrideTheme.spacing.lg))
        Text(stringResource(activity.labelRes), style = MaterialTheme.typography.titleLarge)
    }
}
