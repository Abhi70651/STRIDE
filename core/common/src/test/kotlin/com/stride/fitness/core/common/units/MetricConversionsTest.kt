package com.stride.fitness.core.common.units

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MetricConversionsTest {

    private val delta = 1e-9

    @Test
    fun `metres to kilometres`() {
        assertEquals(5.0, MetricConversions.metresToKilometres(5_000.0), delta)
        assertEquals(0.0, MetricConversions.metresToKilometres(0.0), delta)
        assertEquals(42.195, MetricConversions.metresToKilometres(42_195.0), delta)
    }

    @Test
    fun `invalid distances convert to zero instead of throwing`() {
        assertEquals(0.0, MetricConversions.metresToKilometres(-10.0), delta)
        assertEquals(0.0, MetricConversions.metresToKilometres(Double.NaN), delta)
        assertEquals(0.0, MetricConversions.metresToKilometres(Double.POSITIVE_INFINITY), delta)
    }

    @Test
    fun `kilometres to miles`() {
        assertEquals(1.0, MetricConversions.kilometresToMiles(1.609344), delta)
        assertEquals(26.218757, MetricConversions.kilometresToMiles(42.195), 1e-6)
        assertEquals(0.0, MetricConversions.kilometresToMiles(-1.0), delta)
    }

    @Test
    fun `miles to kilometres round-trips`() {
        val km = 10.0
        assertEquals(km, MetricConversions.milesToKilometres(MetricConversions.kilometresToMiles(km)), delta)
    }

    @Test
    fun `metres to miles`() {
        assertEquals(1.0, MetricConversions.metresToMiles(1_609.344), delta)
    }

    @Test
    fun `metres per second to kilometres per hour`() {
        assertEquals(36.0, MetricConversions.metresPerSecondToKilometresPerHour(10.0), delta)
        assertEquals(10.8, MetricConversions.metresPerSecondToKilometresPerHour(3.0), delta)
        assertEquals(0.0, MetricConversions.metresPerSecondToKilometresPerHour(-3.0), delta)
    }

    @Test
    fun `metres per second to miles per hour`() {
        assertEquals(22.369362920544, MetricConversions.metresPerSecondToMilesPerHour(10.0), 1e-9)
    }

    @Test
    fun `average pace from distance and duration`() {
        // 5 km in 25 minutes -> 5:00 /km = 300 s/km
        assertEquals(300.0, MetricConversions.paceSecondsPerKm(5_000.0, 1_500.0)!!, delta)
        // 10 km in 55 min -> 330 s/km
        assertEquals(330.0, MetricConversions.paceSecondsPerKm(10_000.0, 3_300.0)!!, delta)
    }

    @Test
    fun `pace is undefined without distance or time`() {
        assertNull(MetricConversions.paceSecondsPerKm(0.0, 600.0))
        assertNull(MetricConversions.paceSecondsPerKm(1_000.0, 0.0))
        assertNull(MetricConversions.paceSecondsPerKm(Double.NaN, 600.0))
    }

    @Test
    fun `pace from speed ignores near-stationary readings`() {
        assertEquals(250.0, MetricConversions.speedToPaceSecondsPerKm(4.0)!!, delta)
        assertNull(MetricConversions.speedToPaceSecondsPerKm(0.1))
        assertNull(MetricConversions.speedToPaceSecondsPerKm(Double.NaN))
    }

    @Test
    fun `per-km pace converts to per-mile pace`() {
        assertEquals(482.8032, MetricConversions.paceSecPerKmToSecPerMile(300.0)!!, 1e-9)
        assertNull(MetricConversions.paceSecPerKmToSecPerMile(0.0))
    }
}
