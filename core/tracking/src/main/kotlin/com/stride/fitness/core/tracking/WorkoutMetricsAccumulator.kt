package com.stride.fitness.core.tracking

import com.stride.fitness.core.tracking.calc.DistanceCalculator
import com.stride.fitness.core.tracking.calc.ElevationGainCalculator
import com.stride.fitness.core.tracking.calc.FilterDecision
import com.stride.fitness.core.tracking.calc.GpsFilter
import com.stride.fitness.core.tracking.calc.PaceCalculator
import com.stride.fitness.core.tracking.calc.RollingPaceWindow
import com.stride.fitness.core.tracking.calc.RouteThinner
import com.stride.fitness.core.tracking.calc.SplitCalculator
import com.stride.fitness.core.tracking.model.LiveMetrics
import com.stride.fitness.core.tracking.model.LocationSample
import com.stride.fitness.domain.model.RoutePoint
import com.stride.fitness.domain.model.ActivityType
import com.stride.fitness.domain.model.LocationPoint
import com.stride.fitness.domain.model.Split
import java.time.Instant

/**
 * Turns a stream of raw fixes into workout metrics. Holds only running totals, a small pace
 * window and a thinned route, never the full list of fixes (those go to the database).
 */
class WorkoutMetricsAccumulator(
    activityType: ActivityType,
    splitDistanceM: Double,
    private val filterConfig: GpsFilterConfig = GpsFilterConfig.forActivity(activityType),
    paceWindowMs: Long = 20_000,
    routeMaxPoints: Int = 400,
) {
    /** Result of one raw fix: the point to store (null for duplicates) and any splits it completed. */
    data class SampleOutcome(val point: LocationPoint?, val newSplits: List<Split>)

    private val filter = GpsFilter(filterConfig)
    private val paceWindow = RollingPaceWindow(paceWindowMs)
    private val elevation = ElevationGainCalculator()
    private val splits = SplitCalculator(splitDistanceM)
    private val route = RouteThinner(routeMaxPoints)

    /** Pair speed below this counts as standing, not moving time. */
    private val movingSpeedThresholdMps = when (activityType) {
        ActivityType.WALKING, ActivityType.HIKING -> 0.3
        ActivityType.RUNNING -> 0.5
        ActivityType.CYCLING -> 1.0
    }

    var distanceM = 0.0
        private set
    var movingTimeMs = 0L
        private set
    var maxSpeedMps = 0.0
        private set

    /** Current segment number; -1 until the first [startSegment]. */
    var segment = -1
        private set

    private var lastAcceptedMs: Long? = null
    private var lastAcceptedSegment = -1
    private var lastLatitude = 0.0
    private var lastLongitude = 0.0

    val elevationGainM: Double get() = if (elevation.isReliable) elevation.gainM else 0.0
    val routePreview: List<RoutePoint> get() = route.snapshot
    val completedSplitCount: Int get() = splits.completedSplits.size

    /** Called on start and on every resume. Distance never bridges two segments. */
    fun startSegment() {
        segment++
        filter.startSegment()
        paceWindow.clear()
    }

    fun onSample(sample: LocationSample, activeElapsedMs: Long): SampleOutcome {
        val decision = filter.evaluate(sample)
        if (decision is FilterDecision.Duplicate) return SampleOutcome(null, emptyList())
        if (decision is FilterDecision.Reject) {
            return SampleOutcome(sample.toPoint(activeElapsedMs, accepted = false, decision), emptyList())
        }
        decision as FilterDecision.Accept
        if (decision.startsNewSegment) {
            segment++
            paceWindow.clear()
        }
        val newSplits = applyAccepted(sample.latitude, sample.longitude, sample.altitudeM, activeElapsedMs, decision.distanceM)
        return SampleOutcome(sample.toPoint(activeElapsedMs, accepted = true, decision), newSplits)
    }

    /**
     * Rebuilds totals from a stored point (recovery after process death). The filter's decisions
     * were stored with the points, so only accepted points are replayed.
     */
    fun replay(point: LocationPoint) {
        val activeMs = point.activeElapsedMs ?: return
        if (!point.isAccepted) return
        val distance = if (point.segment == segment && lastAcceptedMs != null) {
            DistanceCalculator.haversineMetres(lastLatitude, lastLongitude, point.latitude, point.longitude)
        } else {
            segment = point.segment
            paceWindow.clear()
            0.0
        }
        applyAccepted(point.latitude, point.longitude, point.altitudeM, activeMs, distance)
    }

    private fun applyAccepted(latitude: Double, longitude: Double, altitudeM: Double?, activeMs: Long, distance: Double): List<Split> {
        val previousMs = lastAcceptedMs
        val previousDistance = distanceM

        elevation.add(altitudeM)
        if (previousMs != null && lastAcceptedSegment == segment && activeMs > previousMs) {
            val dtMs = activeMs - previousMs
            if (distance / (dtMs / 1_000.0) >= movingSpeedThresholdMps) movingTimeMs += dtMs
        }
        distanceM += distance

        paceWindow.add(activeMs, distanceM)
        val windowSpeed = paceWindow.speedMps(activeMs)
        if (windowSpeed != null && paceWindow.spanMs() >= BEST_PACE_MIN_SPAN_MS && windowSpeed <= filterConfig.maxSpeedMps) {
            maxSpeedMps = maxOf(maxSpeedMps, windowSpeed)
        }

        route.add(RoutePoint(latitude, longitude))
        lastAcceptedMs = activeMs
        lastAcceptedSegment = segment
        lastLatitude = latitude
        lastLongitude = longitude

        return splits.advance(previousDistance, previousMs ?: activeMs, distanceM, activeMs, elevation.gainM)
    }

    fun snapshot(elapsedMs: Long, isActive: Boolean): LiveMetrics {
        val moving = movingTimeMs.coerceAtMost(elapsedMs)
        val currentSpeed = if (isActive) paceWindow.speedMps(elapsedMs) else null
        val averageSpeed = PaceCalculator.averageSpeedMps(distanceM, moving)
        return LiveMetrics(
            distanceM = distanceM,
            elapsedMs = elapsedMs,
            movingTimeMs = moving,
            currentPaceSecKm = PaceCalculator.speedToPaceSecPerKm(currentSpeed),
            averagePaceSecKm = PaceCalculator.speedToPaceSecPerKm(averageSpeed),
            bestPaceSecKm = PaceCalculator.speedToPaceSecPerKm(maxSpeedMps.takeIf { it > 0 }),
            currentSpeedMps = currentSpeed,
            averageSpeedMps = averageSpeed,
            maxSpeedMps = maxSpeedMps,
            elevationGainM = elevationGainM,
            completedSplits = completedSplitCount,
        )
    }

    fun finalSplits(totalElapsedMs: Long): List<Split> = splits.finalSplits(distanceM, totalElapsedMs, elevationGainM)

    private fun LocationSample.toPoint(activeMs: Long, accepted: Boolean, decision: FilterDecision) = LocationPoint(
        latitude = latitude,
        longitude = longitude,
        altitudeM = altitudeM,
        accuracyM = horizontalAccuracyM,
        speedMps = speedMps,
        bearingDeg = bearingDeg,
        timestamp = Instant.ofEpochMilli(timeEpochMs),
        isAccepted = accepted,
        segment = segment.coerceAtLeast(0),
        activeElapsedMs = activeMs,
        rejectReason = (decision as? FilterDecision.Reject)?.reason,
    )

    private companion object {
        /** "Best pace" and "max speed" only use windows at least this long, to ignore spikes. */
        const val BEST_PACE_MIN_SPAN_MS = 15_000L
    }
}
