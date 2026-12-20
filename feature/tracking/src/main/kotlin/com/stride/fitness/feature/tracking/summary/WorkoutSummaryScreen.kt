package com.stride.fitness.feature.tracking.summary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stride.fitness.core.common.units.MetricFormatter
import com.stride.fitness.core.common.units.UnitSystem
import com.stride.fitness.core.designsystem.component.EmptyState
import com.stride.fitness.core.designsystem.component.ErrorState
import com.stride.fitness.core.designsystem.component.LoadingState
import com.stride.fitness.core.designsystem.component.MetricDisplay
import com.stride.fitness.core.designsystem.component.MetricRow
import com.stride.fitness.core.designsystem.component.MetricSize
import com.stride.fitness.core.designsystem.component.RouteMap
import com.stride.fitness.core.designsystem.component.SectionHeader
import com.stride.fitness.core.designsystem.component.StrideCard
import com.stride.fitness.core.designsystem.component.StrideCardStyle
import com.stride.fitness.core.designsystem.component.StrideScreenHeader
import com.stride.fitness.core.designsystem.component.labelRes
import com.stride.fitness.core.designsystem.icon.StrideIcons
import com.stride.fitness.core.designsystem.theme.StrideTheme
import com.stride.fitness.domain.model.Split
import com.stride.fitness.domain.model.Workout
import com.stride.fitness.feature.tracking.R
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt

@Composable
fun WorkoutSummaryRoute(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: WorkoutSummaryViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    WorkoutSummaryScreen(state, onBack, viewModel::load, modifier)
}

@Composable
fun WorkoutSummaryScreen(state: WorkoutSummaryUiState, onBack: () -> Unit, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = StrideTheme.spacing
    when (state) {
        WorkoutSummaryUiState.Loading -> LoadingState(modifier.fillMaxSize())
        WorkoutSummaryUiState.Error -> ErrorState(stringResource(R.string.summary_error), modifier.fillMaxSize(), onRetry)
        WorkoutSummaryUiState.NotFound -> EmptyState(
            icon = StrideIcons.History,
            title = stringResource(R.string.summary_not_found),
            message = "",
            modifier = modifier.fillMaxSize(),
            actionLabel = stringResource(R.string.live_back),
            onAction = onBack,
        )
        is WorkoutSummaryUiState.Success -> LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = spacing.md),
        ) {
            val workout = state.workout
            item {
                val date = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                    .format(workout.startTime.atZone(ZoneId.systemDefault()))
                StrideScreenHeader(title = stringResource(workout.activityType.labelRes), subtitle = date, onBack = onBack)
            }
            item { HeadlineCard(workout, state.units) }
            if (state.route.size >= 2) {
                item { SectionHeader(stringResource(R.string.summary_route)) }
                item {
                    StrideCard(style = StrideCardStyle.Outlined, contentPadding = 0.dp, modifier = Modifier.fillMaxWidth()) {
                        RouteMap(
                            route = state.route,
                            contentDescription = stringResource(R.string.summary_route_description),
                            modifier = Modifier.fillMaxWidth().height(220.dp),
                        )
                    }
                }
            }
            item { DetailsCard(workout, state.units, Modifier.padding(top = spacing.lg)) }
            item { SectionHeader(stringResource(R.string.summary_splits)) }
            if (state.splits.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.summary_no_splits),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                item { SplitHeader() }
                items(state.splits, key = { it.splitNumber }) { split ->
                    SplitRow(split, state.units)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            item { Spacer(Modifier.height(spacing.xl)) }
        }
    }
}

@Composable
private fun HeadlineCard(workout: Workout, units: UnitSystem) {
    val distance = MetricFormatter.distance(workout.distanceM, units)
    StrideCard(style = StrideCardStyle.Highlight, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        MetricDisplay(distance.value, stringResource(R.string.live_distance), unit = distance.unit, size = MetricSize.Hero)
        Spacer(Modifier.height(16.dp))
        MetricRow {
            MetricDisplay(MetricFormatter.duration(workout.durationMs), stringResource(R.string.summary_duration))
            val pace = MetricFormatter.pace(workout.avgPaceSecKm, units)
            MetricDisplay(pace.value, stringResource(R.string.summary_avg_pace), unit = pace.unit)
        }
    }
}

@Composable
private fun DetailsCard(workout: Workout, units: UnitSystem, modifier: Modifier = Modifier) {
    StrideCard(style = StrideCardStyle.Filled, modifier = modifier.fillMaxWidth()) {
        val best = MetricFormatter.pace(workout.bestPaceSecKm, units)
        val avgSpeed = MetricFormatter.speed(workout.avgSpeedMps, units)
        val maxSpeed = MetricFormatter.speed(workout.maxSpeedMps, units)
        val elevation = MetricFormatter.elevation(workout.elevationGainM, units)
        Row(Modifier.fillMaxWidth()) {
            MetricDisplay(MetricFormatter.duration(workout.movingTimeMs), stringResource(R.string.summary_moving_time), modifier = Modifier.weight(1f))
            MetricDisplay(best.value, stringResource(R.string.summary_best_pace), unit = best.unit, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            MetricDisplay(avgSpeed.value, stringResource(R.string.summary_avg_speed), unit = avgSpeed.unit, modifier = Modifier.weight(1f))
            MetricDisplay(maxSpeed.value, stringResource(R.string.summary_max_speed), unit = maxSpeed.unit, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        MetricDisplay(elevation.value, stringResource(R.string.summary_elevation), unit = elevation.unit)
        Spacer(Modifier.height(12.dp))
        val calories = workout.caloriesKcal
        Text(stringResource(R.string.summary_calories).uppercase(), style = MaterialTheme.typography.labelSmall)
        Text(
            text = if (calories != null) stringResource(R.string.summary_calories_value, calories.roundToInt()) else stringResource(R.string.summary_calories_unknown),
            style = if (calories != null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
        )
    }
}

private val SplitColumnWeights = floatArrayOf(0.5f, 1.2f, 1f, 1.1f, 0.8f)

@Composable
private fun SplitHeader() {
    val labels = listOf(
        R.string.summary_split_header_number,
        R.string.summary_split_header_distance,
        R.string.summary_split_header_time,
        R.string.summary_split_header_pace,
        R.string.summary_split_header_elevation,
    )
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        labels.forEachIndexed { i, label ->
            Text(
                stringResource(label).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = if (i == 0) TextAlign.Start else TextAlign.End,
                modifier = Modifier.weight(SplitColumnWeights[i]),
            )
        }
    }
}

@Composable
private fun SplitRow(split: Split, units: UnitSystem) {
    val distance = MetricFormatter.distance(split.distanceM, units).toString()
    val time = MetricFormatter.duration(split.durationMs)
    val pace = MetricFormatter.pace(split.paceSecKm, units).toString()
    val elevation = MetricFormatter.elevation(split.elevationGainM, units).toString()
    val cells = listOf(split.splitNumber.toString(), distance, time, pace, elevation)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
            .clearAndSetSemantics { contentDescription = "${split.splitNumber}: $distance, $time, $pace, $elevation" },
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        cells.forEachIndexed { i, cell ->
            Text(
                cell,
                style = if (i == 3) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                textAlign = if (i == 0) TextAlign.Start else TextAlign.End,
                modifier = Modifier.weight(SplitColumnWeights[i]),
            )
        }
    }
}
