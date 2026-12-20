package com.stride.fitness.core.tracking.calc

import com.stride.fitness.domain.model.RoutePoint

/**
 * Keeps a bounded number of route vertices for drawing, so a long workout never holds thousands
 * of points in memory or in UI state. When full, every second vertex is dropped and the minimum
 * spacing doubles; the start point and the newest point are always kept.
 */
class RouteThinner(private val maxPoints: Int, private var minSpacingM: Double = 5.0) {

    init {
        require(maxPoints >= 4) { "maxPoints must be at least 4" }
    }

    private val points = ArrayList<RoutePoint>()
    private var latest: RoutePoint? = null

    /** Snapshot for UI state; a new list instance only when the route changed. */
    var snapshot: List<RoutePoint> = emptyList()
        private set

    fun add(point: RoutePoint) {
        latest = point
        val last = points.lastOrNull()
        if (last == null ||
            DistanceCalculator.haversineMetres(last.latitude, last.longitude, point.latitude, point.longitude) >= minSpacingM
        ) {
            points += point
            if (points.size > maxPoints) {
                val kept = points.filterIndexed { index, _ -> index % 2 == 0 }
                points.clear()
                points += kept
                minSpacingM *= 2
            }
        }
        snapshot = if (points.last() == point) points.toList() else points + point
    }

    companion object {
        fun thin(route: List<RoutePoint>, maxPoints: Int): List<RoutePoint> {
            if (route.size <= maxPoints) return route
            val step = route.size.toDouble() / (maxPoints - 1)
            return List(maxPoints - 1) { route[(it * step).toInt()] } + route.last()
        }
    }
}
