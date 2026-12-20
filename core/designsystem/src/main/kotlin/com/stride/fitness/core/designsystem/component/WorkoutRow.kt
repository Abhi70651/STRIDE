package com.stride.fitness.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.stride.fitness.core.common.units.MetricFormatter
import com.stride.fitness.core.common.units.UnitSystem
import com.stride.fitness.core.designsystem.icon.StrideIcon
import com.stride.fitness.domain.model.Workout
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)

/** One workout in a list: activity icon, date, distance, duration and pace. Tappable when [onClick] is set. */
@Composable
fun WorkoutRow(workout: Workout, units: UnitSystem, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val activity = stringResource(workout.activityType.labelRes)
    val date = dateFormatter.format(workout.startTime.atZone(ZoneId.systemDefault()))
    val distance = MetricFormatter.distance(workout.distanceM, units).toString()
    val duration = MetricFormatter.duration(workout.durationMs)
    val pace = MetricFormatter.pace(workout.avgPaceSecKm, units).toString()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 12.dp)
            .clearAndSetSemantics { contentDescription = "$activity, $date, $distance, $duration, $pace" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainer) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                StrideIcon(workout.activityType.iconRes, contentDescription = null)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(activity, style = MaterialTheme.typography.titleMedium)
            Text(date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(distance, style = MaterialTheme.typography.titleMedium)
            Text("$duration · $pace", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
