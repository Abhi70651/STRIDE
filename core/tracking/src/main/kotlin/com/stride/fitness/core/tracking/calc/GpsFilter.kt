package com.stride.fitness.core.tracking.calc

import com.stride.fitness.core.tracking.GpsFilterConfig
import com.stride.fitness.core.tracking.model.LocationSample
import com.stride.fitness.domain.model.GpsRejectReason

sealed interface FilterDecision {
    /**
     * Sample is trusted. [distanceM] is the distance from the previous accepted sample that may be
     * added to the total (0 for the first sample of a segment). [startsNewSegment] is true when
     * the filter had to re-anchor after repeated jumps: no distance is bridged across it.
     */
    data class Accept(val distanceM: Double, val startsNewSegment: Boolean = false) : FilterDecision

    data class Reject(val reason: GpsRejectReason) : FilterDecision

    /** Same or older timestamp than a sample already seen; dropped without storing. */
    data object Duplicate : FilterDecision
}

/**
 * Decides which raw fixes may contribute distance. Stateful: it remembers the last accepted fix
 * ("anchor") of the current segment.
 *
 * Distance is always measured from the anchor, not from the previous raw fix. Rejecting a
 * "stationary" sample therefore never loses movement: slow walking simply accumulates until it
 * clears the displacement threshold and is then counted in one step.
 */
class GpsFilter(private val config: GpsFilterConfig) {

    private var anchor: LocationSample? = null
    private var lastSeenNanos: Long? = null
    private var consecutiveJumps = 0

    /** Starts a new segment (start or resume): the next accepted fix adds no distance. */
    fun startSegment() {
        anchor = null
        consecutiveJumps = 0
    }

    fun evaluate(sample: LocationSample): FilterDecision {
        val previousNanos = lastSeenNanos
        if (previousNanos != null && sample.elapsedRealtimeNanos <= previousNanos) return FilterDecision.Duplicate
        lastSeenNanos = sample.elapsedRealtimeNanos

        if (!DistanceCalculator.isValidCoordinate(sample.latitude, sample.longitude)) {
            return FilterDecision.Reject(GpsRejectReason.INVALID_COORDINATES)
        }
        val accuracy = sample.horizontalAccuracyM
        if (accuracy == null || !accuracy.isFinite() || accuracy <= 0f || accuracy > config.maxAccuracyM) {
            return FilterDecision.Reject(GpsRejectReason.INACCURATE)
        }

        val last = anchor ?: run {
            anchor = sample
            return FilterDecision.Accept(distanceM = 0.0)
        }

        val distance = DistanceCalculator.haversineMetres(last.latitude, last.longitude, sample.latitude, sample.longitude)
        val seconds = (sample.elapsedRealtimeNanos - last.elapsedRealtimeNanos) / 1e9

        // Allow for both fixes' error radius before calling the movement impossible.
        val slack = accuracy + (last.horizontalAccuracyM ?: 0f)
        val impliedSpeed = (distance - slack).coerceAtLeast(0.0) / seconds
        if (impliedSpeed > config.maxSpeedMps) {
            consecutiveJumps++
            if (consecutiveJumps >= config.reanchorAfterJumps) {
                // The anchor itself was probably the bad fix (or the user really moved, e.g. after
                // a long signal gap). Trust the new position without counting the jump.
                anchor = sample
                consecutiveJumps = 0
                return FilterDecision.Accept(distanceM = 0.0, startsNewSegment = true)
            }
            return FilterDecision.Reject(GpsRejectReason.IMPLAUSIBLE_SPEED)
        }
        consecutiveJumps = 0

        // The epsilon keeps a move of exactly the threshold from failing on floating-point rounding.
        if (distance < config.minDisplacementM - 1e-6) return FilterDecision.Reject(GpsRejectReason.STATIONARY)
        val reportedSpeed = sample.speedMps
        if (reportedSpeed != null && reportedSpeed < config.stationarySpeedMps && distance < accuracy) {
            // Receiver says we are not moving and the shift is within the error radius: drift.
            return FilterDecision.Reject(GpsRejectReason.STATIONARY)
        }

        anchor = sample
        return FilterDecision.Accept(distanceM = distance)
    }
}
