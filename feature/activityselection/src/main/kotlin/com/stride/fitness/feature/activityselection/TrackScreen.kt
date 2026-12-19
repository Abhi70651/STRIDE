package com.stride.fitness.feature.activityselection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import kotlinx.coroutines.launch

@Composable
fun TrackRoute(modifier: Modifier = Modifier, viewModel: TrackViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TrackScreen(state = state, onSelect = viewModel::selectActivity, modifier = modifier)
}

@Composable
fun TrackScreen(state: TrackUiState, onSelect: (ActivityType) -> Unit, modifier: Modifier = Modifier) {
    val spacing = StrideTheme.spacing
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val notAvailableMessage = stringResource(R.string.track_not_available)

    Box(modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.screenHorizontal, vertical = spacing.md),
        ) {
            StrideScreenHeader(
                title = stringResource(R.string.track_title),
                subtitle = stringResource(R.string.track_subtitle),
            )
            SectionHeader(stringResource(R.string.track_choose_activity))
            ActivityGrid(state.activities, state.selected, onSelect)

            Spacer(Modifier.height(spacing.lg))
            StrideCard(style = StrideCardStyle.Filled, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.track_gps_title), style = MaterialTheme.typography.titleMedium)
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
                enabled = selected != null,
                onClick = {
                    if (!state.isTrackingAvailable) {
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(notAvailableMessage)
                        }
                    }
                },
            )
        }
        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter))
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
