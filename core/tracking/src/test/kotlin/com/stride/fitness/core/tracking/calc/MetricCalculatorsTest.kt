package com.stride.fitness.core.tracking.calc

import com.stride.fitness.domain.model.RoutePoint
import com.stride.fitness.domain.model.ActivityType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaceCalculatorTest {

    @Test
    fun `speed converts to pace in seconds per kilometre`() {
        assertEquals(360.0, PaceCalculator.speedToPaceSecPerKm(1_000.0 / 360.0)!!, 1e-9)
        assertEquals(200.0, PaceCalculator.speedToPaceSecPerKm(5.0)!!, 1e-9)
    }

    @Test
    fun `no pace is invented for standing still or missing data`() {
        assertNull(PaceCalculator.speedToPaceSecPerKm(null))
        assertNull(PaceCalculator.speedToPaceSecPerKm(0.0))
        assertNull(PaceCalculator.speedToPaceSecPerKm(0.1))
        assertNull(PaceCalculator.speedToPaceSecPerKm(Double.NaN))
    }

    @Test
    fun `average speed and pace need some distance and time`() {
        assertEquals(2.5, PaceCalculator.averageSpeedMps(5_000.0, 2_000_000)!!, 1e-9)
        assertEquals(400.0, PaceCalculator.averagePaceSecPerKm(5_000.0, 2_000_000)!!, 1e-9)
        assertNull(PaceCalculator.averageSpeedMps(5.0, 10_000))
        assertNull(PaceCalculator.averageSpeedMps(5_000.0, 0))
    }

    @Test
    fun `rolling window reports nothing until it has enough reliable samples`() {
        val window = RollingPaceWindow(windowMs = 20_000)
        window.add(0, 0.0)
        window.add(1_000, 3.0)
        assertNull(window.speedMps(1_000))
        window.add(2_000, 6.0)
        assertNull(window.speedMps(2_000)) // span 2 s < 5 s
        repeat(5) { window.add(3_000L + it * 1_000, 9.0 + it * 3) }
        assertEquals(3.0, window.speedMps(7_000)!!, 1e-9)
    }

    @Test
    fun `rolling window smooths a single noisy sample`() {
        val window = RollingPaceWindow(windowMs = 20_000)
        var d = 0.0
        for (s in 0..20) {
            d += if (s == 10) 9.0 else 3.0 // one fix 6 m too far
            window.add(s * 1_000L, d)
        }
        val speed = window.speedMps(20_000)!!
        assertTrue("speed $speed should stay close to 3 m/s", speed in 3.0..3.4)
    }

    @Test
    fun `window only covers the trailing period`() {
        val window = RollingPaceWindow(windowMs = 10_000)
        var d = 0.0
        for (s in 0..30) {
            d += if (s <= 15) 2.0 else 4.0
            window.add(s * 1_000L, d)
        }
        assertEquals(4.0, window.speedMps(30_000)!!, 1e-9)
    }

    @Test
    fun `stopping drops current speed to zero after the stop timeout`() {
        val window = RollingPaceWindow(windowMs = 20_000, stoppedAfterMs = 10_000)
        for (s in 0..10) window.add(s * 1_000L, s * 3.0)
        assertEquals(3.0, window.speedMps(12_000)!!, 1e-9)
        assertEquals(0.0, window.speedMps(21_000)!!, 0.0)
    }
}

class SplitCalculatorTest {

    /** Feeds progress at [speedMps] in [stepMs] increments up to [totalM]. */
    private fun SplitCalculator.run(totalM: Double, speedMps: Double, stepMs: Long = 1_000) {
        var t = 0L
        var d = 0.0
        while (d < totalM) {
            val nextT = t + stepMs
            val nextD = minOf(totalM, d + speedMps * stepMs / 1_000.0)
            advance(d, t, nextD, nextT, 0.0)
            t = nextT
            d = nextD
        }
    }

    @Test
    fun `constant pace gives equal full splits and keeps the partial final split`() {
        val calc = SplitCalculator(1_000.0)
        calc.run(2_500.0, speedMps = 4.0)
        val splits = calc.finalSplits(totalDistanceM = 2_500.0, totalElapsedMs = 625_000, totalGainM = 0.0)

        assertEquals(listOf(1, 2, 3), splits.map { it.splitNumber })
        assertEquals(listOf(1_000.0, 1_000.0, 500.0), splits.map { it.distanceM })
        assertEquals(listOf(250_000L, 250_000L, 125_000L), splits.map { it.durationMs })
        assertEquals(250.0, splits[0].paceSecKm!!, 1e-9)
        assertEquals(250.0, splits[2].paceSecKm!!, 1e-9)
    }

    @Test
    fun `boundary time is interpolated between straddling fixes`() {
        val calc = SplitCalculator(1_000.0)
        // Fix at 990 m (300 s), next at 1 010 m (304 s): the boundary is crossed at 302 s.
        val done = calc.advance(990.0, 300_000, 1_010.0, 304_000, 0.0)
        assertEquals(302_000L, done.single().durationMs)
    }

    @Test
    fun `distances are not rounded before splitting`() {
        val calc = SplitCalculator(1_000.0)
        calc.advance(0.0, 0, 999.6, 300_000, 0.0)
        assertTrue(calc.completedSplits.isEmpty()) // 999.6 m must not round up to a full km
        val splits = calc.finalSplits(999.6, 300_000, 0.0)
        assertEquals(999.6, splits.single().distanceM, 1e-9)
    }

    @Test
    fun `one long step can complete several splits`() {
        val calc = SplitCalculator(1_000.0)
        val done = calc.advance(0.0, 0, 3_000.0, 900_000, 0.0)
        assertEquals(3, done.size)
        assertTrue(done.all { it.durationMs == 300_000L })
    }

    @Test
    fun `a negligible final remainder is not reported as a split`() {
        val calc = SplitCalculator(1_000.0)
        calc.advance(0.0, 0, 1_000.4, 300_100, 0.0)
        assertEquals(1, calc.finalSplits(1_000.4, 300_100, 0.0).size)
    }

    @Test
    fun `split elevation is the gain inside that split`() {
        val calc = SplitCalculator(1_000.0)
        calc.advance(0.0, 0, 1_000.0, 300_000, 12.0)
        calc.advance(1_000.0, 300_000, 2_000.0, 600_000, 20.0)
        assertEquals(listOf(12.0, 8.0), calc.completedSplits.map { it.elevationGainM })
    }

    @Test
    fun `mile splits are supported`() {
        val calc = SplitCalculator(1_609.344)
        calc.run(3_300.0, speedMps = 3.0)
        val splits = calc.finalSplits(3_300.0, 1_100_000, 0.0)
        assertEquals(3, splits.size)
        assertEquals(3_300.0 - 2 * 1_609.344, splits.last().distanceM, 1e-9)
    }
}

class ElevationGainCalculatorTest {

    @Test
    fun `noise on flat ground adds no gain`() {
        val calc = ElevationGainCalculator()
        listOf(10.0, 12.0, 9.0, 11.5, 8.0, 12.0, 10.0, 9.5, 11.0, 10.0, 12.0, 8.5).forEach(calc::add)
        assertEquals(0.0, calc.gainM, 0.0)
        assertTrue(calc.isReliable)
    }

    @Test
    fun `a steady climb is measured`() {
        val calc = ElevationGainCalculator()
        (0..100).forEach { calc.add(it * 0.5) } // 0 -> 50 m
        assertTrue("gain ${calc.gainM}", calc.gainM in 40.0..50.0)
    }

    @Test
    fun `too few altitude samples are unreliable`() {
        val calc = ElevationGainCalculator()
        calc.add(10.0)
        calc.add(null)
        assertTrue(!calc.isReliable)
    }
}

class CalorieEstimatorTest {

    @Test
    fun `no estimate without body weight`() {
        assertNull(CalorieEstimator.estimateKcal(ActivityType.RUNNING, null, 1_800_000, 3.0))
    }

    @Test
    fun `running estimate follows MET times weight times hours`() {
        // 10.8 km/h -> 10.8 MET; 70 kg; 0.5 h -> 378 kcal
        assertEquals(378.0, CalorieEstimator.estimateKcal(ActivityType.RUNNING, 70.0, 1_800_000, 3.0)!!, 1e-6)
    }
}

class RouteThinnerTest {

    @Test
    fun `route stays bounded and keeps the first and newest point`() {
        val thinner = RouteThinner(maxPoints = 50)
        val first = RoutePoint(52.0, 4.0)
        var last = first
        for (i in 0 until 2_000) {
            last = RoutePoint(52.0 + i * 0.0001, 4.0)
            thinner.add(last)
        }
        assertTrue(thinner.snapshot.size <= 51)
        assertEquals(first, thinner.snapshot.first())
        assertEquals(last, thinner.snapshot.last())
    }
}
