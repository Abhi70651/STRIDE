package com.stride.fitness.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class StrideCardStyle {
    /** Subtle grey container; the default for content groups. */
    Filled,

    /** Volt-green highlight with black content, for the one thing that matters most on a screen. */
    Highlight,

    /** Transparent with a hairline border; used for selectable options. */
    Outlined,
}

@Composable
fun StrideCard(
    modifier: Modifier = Modifier,
    style: StrideCardStyle = StrideCardStyle.Filled,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val (container, contentColor) = when (style) {
        StrideCardStyle.Filled -> colors.surfaceContainer to colors.onSurface
        StrideCardStyle.Highlight -> colors.primaryContainer to colors.onPrimaryContainer
        StrideCardStyle.Outlined -> Color.Transparent to colors.onSurface
    }
    val cardColors = CardDefaults.cardColors(containerColor = container, contentColor = contentColor)
    val border = if (style == StrideCardStyle.Outlined) BorderStroke(1.dp, colors.outline) else null
    val shape = MaterialTheme.shapes.large

    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier, shape = shape, colors = cardColors, border = border) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    } else {
        Card(modifier = modifier, shape = shape, colors = cardColors, border = border) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    }
}
