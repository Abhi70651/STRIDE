package com.stride.fitness.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

enum class MetricSize { Hero, Large, Medium }

/**
 * A number with its unit and an uppercase caption, e.g. `12.40 km / THIS WEEK`.
 * Read by screen readers as a single phrase ("This week: 12.40 km").
 */
@Composable
fun MetricDisplay(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    size: MetricSize = MetricSize.Medium,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
) {
    val valueStyle: TextStyle = when (size) {
        MetricSize.Hero -> MaterialTheme.typography.displayLarge
        MetricSize.Large -> MaterialTheme.typography.displaySmall
        MetricSize.Medium -> MaterialTheme.typography.headlineMedium
    }
    val spoken = listOfNotNull(label, value, unit).joinToString(" ")
    Column(
        modifier = modifier.clearAndSetSemantics { contentDescription = spoken },
        horizontalAlignment = horizontalAlignment,
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(text = value, style = valueStyle, modifier = Modifier.alignByBaseline())
            if (unit != null) {
                Spacer(Modifier.width(4.dp))
                Text(
                    text = unit,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = LocalContentColor.current.copy(alpha = 0.72f),
        )
    }
}

/** Evenly spaced row of metrics (e.g. distance · time · pace). */
@Composable
fun MetricRow(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
        content = content,
    )
}

/** Thick rounded progress bar for goals. [progress] is clamped to 0..1. */
@Composable
fun GoalProgressBar(progress: Float, modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = modifier.fillMaxWidth().height(10.dp),
        color = LocalContentColor.current,
        trackColor = LocalContentColor.current.copy(alpha = 0.16f),
        strokeCap = StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}
