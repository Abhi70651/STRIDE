package com.stride.fitness.feature.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stride.fitness.core.common.units.MetricConversions
import com.stride.fitness.core.common.units.MetricFormatter
import com.stride.fitness.core.common.units.UnitSystem
import com.stride.fitness.core.designsystem.component.BarEntry
import com.stride.fitness.core.designsystem.component.EmptyState
import com.stride.fitness.core.designsystem.component.ErrorState
import com.stride.fitness.core.designsystem.component.LoadingState
import com.stride.fitness.core.designsystem.component.MetricDisplay
import com.stride.fitness.core.designsystem.component.MetricRow
import com.stride.fitness.core.designsystem.component.MetricSize
import com.stride.fitness.core.designsystem.component.SectionHeader
import com.stride.fitness.core.designsystem.component.SimpleBarChart
import com.stride.fitness.core.designsystem.component.StrideCard
import com.stride.fitness.core.designsystem.component.StrideScreenHeader
import com.stride.fitness.core.designsystem.component.labelRes
import com.stride.fitness.core.designsystem.icon.StrideIcons
import com.stride.fitness.core.designsystem.theme.StrideTheme
import com.stride.fitness.domain.model.PeriodStatistics
import com.stride.fitness.domain.model.PersonalRecord
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ProgressRoute(modifier: Modifier = Modifier, viewModel: ProgressViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ProgressScreen(state, viewModel::retry, modifier)
}

@Composable
fun ProgressScreen(state: ProgressUiState, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = StrideTheme.spacing
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.md),
    ) {
        StrideScreenHeader(title = stringResource(R.string.progress_title))
        when (state) {
            ProgressUiState.Loading -> LoadingState()
            ProgressUiState.Error -> ErrorState(stringResource(R.string.progress_error), onRetry = onRetry)
            is ProgressUiState.Success -> {
                SectionHeader(stringResource(R.string.progress_this_week))
                PeriodCard(state.week, state.units)
                SectionHeader(stringResource(R.string.progress_this_month))
                PeriodCard(state.month, state.units)
                SectionHeader(stringResource(R.string.progress_distance_trend, ProgressViewModel.TREND_WEEKS))
                TrendCard(state)
                SectionHeader(stringResource(R.string.progress_personal_records))
                RecordsSection(state)
            }
        }
    }
}

@Composable
private fun PeriodCard(stats: PeriodStatistics, units: UnitSystem) {
    StrideCard(Modifier.fillMaxWidth()) {
        if (stats.isEmpty) {
            Text(stringResource(R.string.progress_period_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@StrideCard
        }
        val distance = MetricFormatter.distance(stats.totalDistanceM, units)
        MetricDisplay(distance.value, stringResource(R.string.progress_distance), unit = distance.unit, size = MetricSize.Large)
        Spacer(Modifier.height(StrideTheme.spacing.md))
        MetricRow {
            MetricDisplay(stats.workoutCount.toString(), stringResource(R.string.progress_workouts))
            MetricDisplay(MetricFormatter.duration(stats.totalMovingTimeMs), stringResource(R.string.progress_time))
            val pace = MetricFormatter.pace(stats.averagePaceSecKm, units)
            MetricDisplay(pace.value, stringResource(R.string.progress_avg_pace), unit = pace.unit)
        }
        Spacer(Modifier.height(StrideTheme.spacing.md))
        MetricRow {
            val elevation = MetricFormatter.elevation(stats.totalElevationGainM, units)
            MetricDisplay(elevation.value, stringResource(R.string.progress_elevation), unit = elevation.unit)
            val longest = MetricFormatter.distance(stats.longestDistanceM, units)
            MetricDisplay(longest.value, stringResource(R.string.progress_longest), unit = longest.unit)
        }
    }
}

private val weekLabelFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())

@Composable
private fun TrendCard(state: ProgressUiState.Success) {
    StrideCard(Modifier.fillMaxWidth()) {
        if (!state.hasTrendData) {
            EmptyState(
                icon = StrideIcons.Progress,
                title = stringResource(R.string.progress_trend_empty_title),
                message = stringResource(R.string.progress_trend_empty_message),
            )
            return@StrideCard
        }
        val entries = state.trend.map { week ->
            val amount = when (state.units) {
                UnitSystem.METRIC -> MetricConversions.metresToKilometres(week.distanceM)
                UnitSystem.IMPERIAL -> MetricConversions.metresToMiles(week.distanceM)
            }
            BarEntry(
                label = week.weekStart.format(weekLabelFormatter),
                value = amount,
                spokenValue = MetricFormatter.distance(week.distanceM, state.units).toString(),
            )
        }
        SimpleBarChart(entries)
    }
}

@Composable
private fun RecordsSection(state: ProgressUiState.Success) {
    if (state.records.isEmpty()) {
        StrideCard(Modifier.fillMaxWidth()) {
            EmptyState(
                icon = StrideIcons.Trophy,
                title = stringResource(R.string.progress_records_empty_title),
                message = stringResource(R.string.progress_records_empty_message),
            )
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(StrideTheme.spacing.md)) {
        state.records.forEach { (activity, records) ->
            StrideCard(Modifier.fillMaxWidth()) {
                Text(stringResource(activity.labelRes).uppercase(), style = MaterialTheme.typography.labelLarge)
                records.forEachIndexed { index, record ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    RecordRow(record, state.units)
                }
            }
        }
    }
}

@Composable
private fun RecordRow(record: PersonalRecord, units: UnitSystem) {
    Row(Modifier.fillMaxWidth().padding(vertical = StrideTheme.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Text(recordDistanceLabel(record.distanceM), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(MetricFormatter.duration(record.durationMs), style = MaterialTheme.typography.titleMedium)
            val pace = MetricFormatter.pace(
                MetricConversions.paceSecondsPerKm(record.distanceM, record.durationMs / 1_000.0),
                units,
            )
            Text(pace.toString(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Standard record distances read better as names ("5K", "1 mile") than as converted numbers. */
@Composable
private fun recordDistanceLabel(distanceM: Double): String = when {
    kotlin.math.abs(distanceM - MetricConversions.METRES_PER_MILE) < 1.0 -> stringResource(R.string.progress_record_mile)
    distanceM % 1_000.0 == 0.0 -> stringResource(R.string.progress_record_km, (distanceM / 1_000).toInt())
    else -> MetricFormatter.distance(distanceM, UnitSystem.METRIC).toString()
}
