package com.stride.fitness.feature.history

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stride.fitness.core.common.units.MetricFormatter
import com.stride.fitness.core.designsystem.component.EmptyState
import com.stride.fitness.core.designsystem.component.ErrorState
import com.stride.fitness.core.designsystem.component.LoadingState
import com.stride.fitness.core.designsystem.component.SectionHeader
import com.stride.fitness.core.designsystem.component.StrideScreenHeader
import com.stride.fitness.core.designsystem.component.WorkoutRow
import com.stride.fitness.core.designsystem.component.labelRes
import com.stride.fitness.core.designsystem.icon.StrideIcons
import com.stride.fitness.core.designsystem.theme.StrideTheme
import com.stride.fitness.domain.model.ActivityType
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HistoryRoute(
    onStartActivity: () -> Unit,
    onOpenWorkout: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HistoryScreen(state, viewModel::setFilter, onStartActivity, viewModel::retry, modifier, onOpenWorkout)
}

@Composable
fun HistoryScreen(
    state: HistoryUiState,
    onFilterChange: (ActivityType?) -> Unit,
    onStartActivity: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenWorkout: (Long) -> Unit = {},
) {
    val spacing = StrideTheme.spacing
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = spacing.md),
    ) {
        item { StrideScreenHeader(title = stringResource(R.string.history_title)) }
        when (state) {
            HistoryUiState.Loading -> item { LoadingState() }
            HistoryUiState.Error -> item { ErrorState(stringResource(R.string.history_error), onRetry = onRetry) }
            is HistoryUiState.Success -> {
                if (!state.hasAnyWorkouts) {
                    item {
                        EmptyState(
                            icon = StrideIcons.History,
                            title = stringResource(R.string.history_empty_title),
                            message = stringResource(R.string.history_empty_message),
                            actionLabel = stringResource(R.string.history_empty_action),
                            onAction = onStartActivity,
                        )
                    }
                } else {
                    item { FilterRow(state.filter, onFilterChange) }
                    if (state.groups.isEmpty()) {
                        item {
                            EmptyState(
                                icon = StrideIcons.Filter,
                                title = stringResource(R.string.history_filter_empty_title),
                                message = stringResource(R.string.history_filter_empty_message),
                            )
                        }
                    }
                    state.groups.forEach { group ->
                        item(key = "header-${group.month}") {
                            val monthName = group.month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
                            SectionHeader(
                                title = "$monthName ${group.month.year}",
                                trailing = {
                                    Text(
                                        MetricFormatter.distance(group.totalDistanceM, state.units).toString(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                            )
                        }
                        items(group.workouts, key = { it.id }) { workout ->
                            WorkoutRow(workout, state.units, onClick = { onOpenWorkout(workout.id) })
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterRow(selected: ActivityType?, onFilterChange: (ActivityType?) -> Unit) {
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = StrideTheme.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(StrideTheme.spacing.sm),
    ) {
        FilterChip(
            selected = selected == null,
            onClick = { onFilterChange(null) },
            label = { Text(stringResource(R.string.history_filter_all)) },
            colors = chipColors,
        )
        ActivityType.entries.forEach { type ->
            FilterChip(
                selected = selected == type,
                onClick = { onFilterChange(if (selected == type) null else type) },
                label = { Text(stringResource(type.labelRes)) },
                colors = chipColors,
            )
        }
    }
}
