package com.stride.fitness.core.tracking.calc

import com.stride.fitness.core.tracking.GpsFilterConfig
import com.stride.fitness.core.tracking.METRES_PER_DEGREE
import com.stride.fitness.core.tracking.fix
import com.stride.fitness.domain.model.ActivityType
import com.stride.fitness.domain.model.GpsRejectReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DistanceCalculatorTest {

    @Test
    fun `one degree of latitude is a ninetieth of a quarter meridian`() {
        assertEquals(METRES_PER_DEGREE, DistanceCalculator.haversineMetres(0.0, 0.0, 1.0, 0.0), 1e-6)
        assertEquals(111_195.08, DistanceCalculator.haversineMetres(10.0, 20.0, 11.0, 20.0), 0.01)
    }

    @Test
    fun `known long distance matches the published haversine value`() {
        // Big Ben to the Statue of Liberty: ~5 574.8 km on a 6 371 km sphere.
        val d = DistanceCalculator.haversineMetres(51.5007, -0.1246, 40.6892, -74.0445)
        assertEquals(5_574_800.0, d, 1_500.0)
    }

    @Test
    fun `distance is symmetric and zero for identical points`() {
        val a = DistanceCalculator.haversineMetres(52.0, 4.0, 52.001, 4.002)
        val b = DistanceCalculator.haversineMetres(52.001, 4.002, 52.0, 4.0)
        assertEquals(a, b, 1e-9)
        assertEquals(0.0, DistanceCalculator.haversineMetres(52.0, 4.0, 52.0, 4.0), 0.0)
    }

    @Test
    fun `invalid coordinates are detected`() {
        assertFalse(DistanceCalculator.isValidCoordinate(91.0, 0.0))
        assertFalse(DistanceCalculator.isValidCoordinate(0.0, 181.0))
        assertFalse(DistanceCalculator.isValidCoordinate(Double.NaN, 4.0))
        assertFalse(DistanceCalculator.isValidCoordinate(0.0, 0.0))
        assertTrue(DistanceCalculator.isValidCoordinate(-33.9, 151.2))
    }
}

class GpsFilterTest {

    private fun filter() = GpsFilter(GpsFilterConfig.forActivity(ActivityType.RUNNING))

    private fun FilterDecision.distance() = (this as FilterDecision.Accept).distanceM

    @Test
    fun `first accurate fix is accepted with zero distance`() {
        assertEquals(FilterDecision.Accept(0.0), filter().evaluate(fix(0.0, 1.0)))
    }

    @Test
    fun `inaccurate, missing-accuracy and invalid fixes are rejected`() {
        val f = filter()
        assertEquals(FilterDecision.Reject(GpsRejectReason.INACCURATE), f.evaluate(fix(0.0, 1.0, accuracyM = 25f)))
        assertEquals(FilterDecision.Reject(GpsRejectReason.INACCURATE), f.evaluate(fix(0.0, 2.0, accuracyM = null)))
        val nullIsland = fix(0.0, 3.0).copy(latitude = 0.0, longitude = 0.0)
        assertEquals(FilterDecision.Reject(GpsRejectReason.INVALID_COORDINATES), f.evaluate(nullIsland))
    }

    @Test
    fun `duplicate and out-of-order timestamps are dropped`() {
        val f = filter()
        f.evaluate(fix(0.0, 5.0))
        assertEquals(FilterDecision.Duplicate, f.evaluate(fix(10.0, 5.0)))
        assertEquals(FilterDecision.Duplicate, f.evaluate(fix(10.0, 4.0)))
    }

    @Test
    fun `stationary jitter adds no distance`() {
        val f = filter()
        f.evaluate(fix(0.0, 0.0))
        val jitter = listOf(1.5, -1.0, 2.0, 0.5, -2.0, 1.0)
        jitter.forEachIndexed { i, north ->
            assertEquals(FilterDecision.Reject(GpsRejectReason.STATIONARY), f.evaluate(fix(north, i + 1.0)))
        }
    }

    @Test
    fun `drift within the accuracy radius is rejected when the receiver reports no speed`() {
        val f = filter()
        f.evaluate(fix(0.0, 0.0, accuracyM = 12f))
        val drift = f.evaluate(fix(8.0, 1.0, accuracyM = 12f, speedMps = 0.1f))
        assertEquals(FilterDecision.Reject(GpsRejectReason.STATIONARY), drift)
    }

    @Test
    fun `slow walking is not lost to the displacement threshold`() {
        val f = filter()
        f.evaluate(fix(0.0, 0.0))
        var total = 0.0
        for (s in 1..30) { // 1 m/s for 30 s: individual 1 m steps are below the 3 m threshold
            (f.evaluate(fix(s.toDouble(), s.toDouble())) as? FilterDecision.Accept)?.let { total += it.distanceM }
        }
        // Everything up to the last accepted fix is counted; at most one sub-threshold step is pending.
        assertEquals(30.0, total, 3.0)
        assertTrue(total >= 27.0)
    }

    @Test
    fun `a single GPS jump is rejected and does not move the anchor`() {
        val f = filter()
        f.evaluate(fix(0.0, 0.0))
        assertEquals(FilterDecision.Reject(GpsRejectReason.IMPLAUSIBLE_SPEED), f.evaluate(fix(400.0, 1.0)))
        assertEquals(6.0, f.evaluate(fix(6.0, 2.0)).distance(), 0.01)
    }

    @Test
    fun `repeated consistent jumps re-anchor without counting the jump`() {
        val f = filter()
        f.evaluate(fix(0.0, 0.0))
        repeat(4) { assertTrue(f.evaluate(fix(1_000.0 + it * 3, 1.0 + it)) is FilterDecision.Reject) }
        val reanchor = f.evaluate(fix(1_012.0, 5.0))
        assertEquals(FilterDecision.Accept(0.0, startsNewSegment = true), reanchor)
        assertEquals(4.0, f.evaluate(fix(1_016.0, 6.0)).distance(), 0.01)
    }

    @Test
    fun `movement after a long signal gap is counted when the implied speed is plausible`() {
        val f = filter()
        f.evaluate(fix(0.0, 0.0))
        // 60 s tunnel at 3 m/s
        assertEquals(180.0, f.evaluate(fix(180.0, 60.0)).distance(), 0.01)
    }

    @Test
    fun `a new segment never bridges the gap`() {
        val f = filter()
        f.evaluate(fix(0.0, 0.0))
        f.startSegment()
        assertEquals(FilterDecision.Accept(0.0), f.evaluate(fix(250.0, 120.0)))
    }

    @Test
    fun `cycling allows speeds that would be a jump for running`() {
        val f = GpsFilter(GpsFilterConfig.forActivity(ActivityType.CYCLING))
        f.evaluate(fix(0.0, 0.0))
        assertEquals(15.0, f.evaluate(fix(15.0, 0.5)).distance(), 0.01) // 30 m/s
    }
}
