package com.stride.fitness.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.background
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stride.fitness.core.common.units.MetricFormatter
import com.stride.fitness.core.common.units.UnitSystem
import com.stride.fitness.core.designsystem.component.EmptyState
import com.stride.fitness.core.designsystem.component.ErrorState
import com.stride.fitness.core.designsystem.component.GoalProgressBar
import com.stride.fitness.core.designsystem.component.LoadingState
import com.stride.fitness.core.designsystem.component.MetricDisplay
import com.stride.fitness.core.designsystem.component.MetricRow
import com.stride.fitness.core.designsystem.component.MetricSize
import com.stride.fitness.core.designsystem.component.SectionHeader
import com.stride.fitness.core.designsystem.component.StrideCard
import com.stride.fitness.core.designsystem.component.StrideCardStyle
import com.stride.fitness.core.designsystem.component.StridePrimaryButton
import com.stride.fitness.core.designsystem.component.StrideHeroSurface
import com.stride.fitness.core.designsystem.component.StrideTextButton
import com.stride.fitness.core.designsystem.component.WorkoutRow
import com.stride.fitness.core.designsystem.icon.StrideIcons
import com.stride.fitness.core.designsystem.theme.StrideColors
import com.stride.fitness.core.designsystem.theme.StrideTheme
import com.stride.fitness.domain.model.PeriodStatistics
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun HomeRoute(
    onStartActivity: () -> Unit,
    onSetGoal: () -> Unit,
    onOpenWorkout: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(state, onStartActivity, onSetGoal, viewModel::retry, modifier, onOpenWorkout)
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    onStartActivity: () -> Unit,
    onSetGoal: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenWorkout: (Long) -> Unit = {},
) {
    val spacing = StrideTheme.spacing
    when (state) {
        HomeUiState.Loading -> LoadingState(modifier.fillMaxSize())
        HomeUiState.Error -> ErrorState(stringResource(R.string.home_error), modifier.fillMaxSize(), onRetry)
        is HomeUiState.Success -> LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = spacing.md),
        ) {
            item { Header(state) }
            item { WeekCard(state, onSetGoal, Modifier.padding(top = spacing.lg)) }
            item {
                StridePrimaryButton(
                    text = stringResource(R.string.home_start_activity),
                    onClick = onStartActivity,
                    leadingIcon = StrideIcons.Track,
                    modifier = Modifier.padding(top = spacing.lg),
                )
            }
            item { SectionHeader(stringResource(R.string.home_recent_workouts)) }
            if (state.recentWorkouts.isEmpty()) {
                item {
                    EmptyState(
                        icon = StrideIcons.History,
                        title = stringResource(R.string.home_no_workouts_title),
                        message = stringResource(R.string.home_no_workouts_message),
                    )
                }
            } else {
                items(state.recentWorkouts, key = { it.id }) { workout ->
                    WorkoutRow(workout, state.units, onClick = { onOpenWorkout(workout.id) })
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

/** Brand hero on the topographic backdrop; the backdrop is always dark, so text is light. */
@Composable
private fun Header(state: HomeUiState.Success) {
    val date = remember(state.today) { state.today.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)) }
    val greeting = stringResource(
        when (state.greeting) {
            Greeting.MORNING -> R.string.home_greeting_morning
            Greeting.AFTERNOON -> R.string.home_greeting_afternoon
            Greeting.EVENING -> R.string.home_greeting_evening
        },
    )
    StrideHeroSurface(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large),
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.home_brand),
                    style = MaterialTheme.typography.headlineSmall,
                    color = StrideColors.White,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.size(6.dp))
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(StrideColors.Volt),
                )
            }
            Text(
                text = stringResource(R.string.home_tagline),
                style = MaterialTheme.typography.labelMedium,
                color = StrideColors.Volt,
            )
            Spacer(Modifier.height(StrideTheme.spacing.xl))
            Text(date.uppercase(), style = MaterialTheme.typography.labelMedium, color = StrideColors.White.copy(alpha = 0.72f))
            Text(
                text = if (state.displayName.isBlank()) greeting else stringResource(R.string.home_greeting_with_name, greeting, state.displayName),
                style = MaterialTheme.typography.headlineLarge,
                color = StrideColors.White,
            )
        }
    }
}

@Composable
private fun WeekCard(state: HomeUiState.Success, onSetGoal: () -> Unit, modifier: Modifier = Modifier) {
    val distance = MetricFormatter.distance(state.week.totalDistanceM, state.units)
    StrideCard(modifier = modifier.fillMaxWidth(), style = StrideCardStyle.Highlight) {
        MetricDisplay(
            value = distance.value,
            unit = distance.unit,
            label = stringResource(R.string.home_this_week),
            size = MetricSize.Hero,
        )
        Spacer(Modifier.height(StrideTheme.spacing.md))
        MetricRow {
            MetricDisplay(value = state.week.workoutCount.toString(), label = stringResource(R.string.home_workouts))
            MetricDisplay(value = MetricFormatter.duration(state.week.totalMovingTimeMs), label = stringResource(R.string.home_time))
            val pace = MetricFormatter.pace(state.week.averagePaceSecKm, state.units)
            MetricDisplay(value = pace.value, unit = pace.unit, label = stringResource(R.string.home_avg_pace))
        }
        Spacer(Modifier.height(StrideTheme.spacing.lg))
        val progress = state.goalProgress
        if (progress != null && state.weeklyGoalM != null) {
            val goal = MetricFormatter.distance(state.weeklyGoalM, state.units)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.home_weekly_goal).uppercase(), style = MaterialTheme.typography.labelMedium)
                Text(
                    stringResource(R.string.home_goal_progress, distance.value, goal.toString()),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Spacer(Modifier.height(StrideTheme.spacing.sm))
            GoalProgressBar(progress)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.home_no_goal),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                StrideTextButton(stringResource(R.string.home_set_goal), onSetGoal)
            }
        }
    }
}

@Preview
@Composable
private fun HomeScreenEmptyPreview() {
    StrideTheme {
        HomeScreen(
            state = HomeUiState.Success(
                greeting = Greeting.MORNING,
                displayName = "",
                today = LocalDate.of(2026, 12, 2),
                units = UnitSystem.METRIC,
                week = PeriodStatistics(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 6), 0, 0.0, 0, 0, 0.0, 0.0, 0.0, null),
                weeklyGoalM = null,
                recentWorkouts = emptyList(),
            ),
            onStartActivity = {},
            onSetGoal = {},
            onRetry = {},
        )
    }
}
