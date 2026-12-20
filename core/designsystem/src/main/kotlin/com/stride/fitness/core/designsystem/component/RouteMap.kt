package com.stride.fitness.core.designsystem.component

import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.stride.fitness.core.designsystem.theme.StrideColors
import com.stride.fitness.domain.model.RoutePoint
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

/**
 * Offline route preview: the GPS track drawn to scale on a plain canvas (no map tiles, so no
 * network access and no location ever leaves the device). Marks the start with a ring and the
 * latest position with a volt dot. The path is rebuilt only when [route] or the size changes.
 */
@Composable
fun RouteMap(
    route: List<RoutePoint>,
    contentDescription: String,
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.onSurface,
    showCurrentPosition: Boolean = true,
) {
    val startFill = MaterialTheme.colorScheme.surface
    Spacer(
        modifier
            .semantics { this.contentDescription = contentDescription }
            .drawWithCache {
                val padding = 16.dp.toPx()
                val projected = project(route, size.width, size.height, padding)
                val path = Path().apply {
                    projected.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
                }
                val stroke = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val markerRadius = 6.dp.toPx()
                onDrawBehind {
                    if (projected.isEmpty()) return@onDrawBehind
                    if (projected.size > 1) drawPath(path, lineColor, style = stroke)
                    val start = projected.first()
                    drawCircle(startFill, markerRadius, start)
                    drawCircle(lineColor, markerRadius, start, style = Stroke(2.5.dp.toPx()))
                    if (showCurrentPosition) {
                        val current = projected.last()
                        drawCircle(StrideColors.Ink, markerRadius + 2.dp.toPx(), current)
                        drawCircle(StrideColors.Volt, markerRadius, current)
                    }
                }
            },
    )
}

/** Equirectangular projection around the route's mean latitude, fitted into the canvas. */
private fun project(route: List<RoutePoint>, width: Float, height: Float, padding: Float): List<Offset> {
    if (route.isEmpty() || width <= 0f || height <= 0f) return emptyList()
    val meanLat = route.sumOf { it.latitude } / route.size
    val xScale = cos(Math.toRadians(meanLat))
    val xs = route.map { it.longitude * xScale }
    val ys = route.map { -it.latitude }
    val minX = xs.min()
    val minY = ys.min()
    val spanX = xs.max() - minX
    val spanY = ys.max() - minY
    val usableW = width - 2 * padding
    val usableH = height - 2 * padding
    // A single point or a dead-straight line must not divide by zero.
    val scale = min(
        if (spanX > 0) usableW / spanX else Double.MAX_VALUE,
        if (spanY > 0) usableH / spanY else Double.MAX_VALUE,
    ).let { if (it == Double.MAX_VALUE) 0.0 else it }
    val offsetX = padding + (usableW - spanX * scale) / 2
    val offsetY = padding + (usableH - spanY * scale) / 2
    return xs.indices.map { i ->
        Offset(
            x = max(0.0, offsetX + (xs[i] - minX) * scale).toFloat(),
            y = max(0.0, offsetY + (ys[i] - minY) * scale).toFloat(),
        )
    }
}
