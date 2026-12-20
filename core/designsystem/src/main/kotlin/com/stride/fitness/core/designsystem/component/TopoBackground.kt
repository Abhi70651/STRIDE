package com.stride.fitness.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.stride.fitness.core.designsystem.theme.StrideColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val CharcoalTop = Color(0xFF262626)
private val CharcoalBottom = StrideColors.Ink

/**
 * STRIDE hero backdrop: deep charcoal gradient, faint topographic contours, and an abstract
 * running route with small volt markers. Drawn procedurally (no bitmaps, no network) and cached
 * until the size changes. Always dark in both themes, so content on it must use light colours;
 * keep it behind headings only, never behind live workout metrics.
 */
fun Modifier.strideTopoBackground(): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    val gradient = Brush.linearGradient(listOf(CharcoalTop, CharcoalBottom), Offset(0f, 0f), Offset(w, h))

    // Contours: nested, gently distorted loops around two "hills".
    val contourStroke = Stroke(width = 1.dp.toPx())
    val contours = buildList {
        addAll(contourRings(center = Offset(w * 0.82f, h * 0.18f), baseRadius = h * 0.10f, step = h * 0.085f, rings = 9, seed = 0.0))
        addAll(contourRings(center = Offset(w * 0.08f, h * 1.05f), baseRadius = h * 0.12f, step = h * 0.09f, rings = 6, seed = 1.7))
    }

    // Abstract route: a smooth S across the lower right, with markers along it.
    val route = Path().apply {
        moveTo(w * 0.38f, h * 1.02f)
        cubicTo(w * 0.52f, h * 0.70f, w * 0.98f, h * 0.86f, w * 0.80f, h * 0.55f)
        cubicTo(w * 0.66f, h * 0.30f, w * 0.90f, h * 0.18f, w * 1.04f, h * 0.10f)
    }
    val routeStroke = Stroke(
        width = 2.5.dp.toPx(),
        cap = StrokeCap.Round,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 7.dp.toPx())),
    )
    val markers = listOf(Offset(w * 0.80f, h * 0.55f), Offset(w * 0.565f, h * 0.83f))
    val markerRadius = 3.5.dp.toPx()

    onDrawBehind {
        drawRect(gradient)
        contours.forEach { drawPath(it, Color.White.copy(alpha = 0.07f), style = contourStroke) }
        drawPath(route, StrideColors.Volt.copy(alpha = 0.55f), style = routeStroke)
        markers.forEach {
            drawCircle(StrideColors.Volt.copy(alpha = 0.25f), markerRadius * 2.4f, it)
            drawCircle(StrideColors.Volt, markerRadius, it)
        }
    }
}

/** Convenience container with the backdrop and padding-free content. */
@Composable
fun StrideHeroSurface(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.strideTopoBackground(), content = content)
}

private fun contourRings(center: Offset, baseRadius: Float, step: Float, rings: Int, seed: Double): List<Path> =
    (0 until rings).map { ring ->
        val radius = baseRadius + ring * step
        Path().apply {
            val segments = 72
            for (i in 0..segments) {
                val theta = 2 * PI * i / segments
                // Low-frequency wobble makes rings read as terrain rather than circles.
                val wobble = 1 + 0.10 * sin(3 * theta + seed + ring * 0.35) + 0.05 * sin(5 * theta - seed * 2 - ring * 0.2)
                val x = center.x + (radius * wobble * cos(theta)).toFloat()
                val y = center.y + (radius * wobble * 0.82 * sin(theta)).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
    }
