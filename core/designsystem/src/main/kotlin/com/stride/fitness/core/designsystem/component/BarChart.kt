package com.stride.fitness.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Immutable
data class BarEntry(val label: String, val value: Double, val spokenValue: String)

/**
 * Minimal vertical bar chart drawn on a Canvas (no charting library).
 * The last bar is emphasised as "current". Zero values draw a short stub so the
 * x-axis stays readable. Exposed to accessibility services as a text summary.
 */
@Composable
fun SimpleBarChart(
    entries: List<BarEntry>,
    modifier: Modifier = Modifier,
    chartHeight: androidx.compose.ui.unit.Dp = 140.dp,
) {
    val colors = MaterialTheme.colorScheme
    val current = colors.primary
    val past = colors.outline
    val summary = entries.joinToString("; ") { "${it.label}: ${it.spokenValue}" }
    val max = entries.maxOfOrNull { it.value }?.takeIf { it > 0 } ?: 1.0

    Column(modifier.fillMaxWidth().semantics { contentDescription = summary }) {
        Canvas(Modifier.fillMaxWidth().height(chartHeight)) {
            if (entries.isEmpty()) return@Canvas
            val slot = size.width / entries.size
            val barWidth = slot * 0.56f
            val stub = 3.dp.toPx()
            entries.forEachIndexed { index, entry ->
                val h = ((entry.value / max) * size.height).toFloat().coerceAtLeast(stub)
                drawRoundRect(
                    color = if (index == entries.lastIndex) current else past,
                    topLeft = Offset(x = slot * index + (slot - barWidth) / 2, y = size.height - h),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(barWidth / 4, barWidth / 4),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            entries.forEach { entry ->
                Text(
                    text = entry.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
