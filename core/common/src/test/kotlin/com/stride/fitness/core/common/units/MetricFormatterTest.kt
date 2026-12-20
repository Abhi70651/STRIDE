package com.stride.fitness.core.common.units

import org.junit.Assert.assertEquals
import org.junit.Test

class MetricFormatterTest {

    @Test
    fun `seconds to pace formats minutes and zero-padded seconds`() {
        assertEquals("5:30", MetricFormatter.secondsToPace(330.0))
        assertEquals("4:05", MetricFormatter.secondsToPace(245.0))
        assertEquals("12:00", MetricFormatter.secondsToPace(720.0))
    }

    @Test
    fun `seconds to pace rounds and carries into the next minute`() {
        assertEquals("6:00", MetricFormatter.secondsToPace(359.6))
        assertEquals("5:59", MetricFormatter.secondsToPace(359.4))
    }

    @Test
    fun `seconds to pace returns placeholder for invalid input`() {
        assertEquals(MetricFormatter.PACE_PLACEHOLDER, MetricFormatter.secondsToPace(0.0))
        assertEquals(MetricFormatter.PACE_PLACEHOLDER, MetricFormatter.secondsToPace(-5.0))
        assertEquals(MetricFormatter.PACE_PLACEHOLDER, MetricFormatter.secondsToPace(Double.NaN))
    }

    @Test
    fun `distance in metric and imperial`() {
        assertEquals(FormattedValue("5.23", "km"), MetricFormatter.distance(5_230.0, UnitSystem.METRIC))
        assertEquals(FormattedValue("3.11", "mi"), MetricFormatter.distance(5_000.0, UnitSystem.IMPERIAL))
        assertEquals("0.00 km", MetricFormatter.distance(0.0, UnitSystem.METRIC).toString())
    }

    @Test
    fun `pace converts to per-mile in imperial`() {
        assertEquals(FormattedValue("5:00", "/km"), MetricFormatter.pace(300.0, UnitSystem.METRIC))
        assertEquals(FormattedValue("8:03", "/mi"), MetricFormatter.pace(300.0, UnitSystem.IMPERIAL))
        assertEquals(FormattedValue("--:--", "/km"), MetricFormatter.pace(null, UnitSystem.METRIC))
    }

    @Test
    fun `speed in kmh and mph`() {
        assertEquals(FormattedValue("36.0", "km/h"), MetricFormatter.speed(10.0, UnitSystem.METRIC))
        assertEquals(FormattedValue("22.4", "mph"), MetricFormatter.speed(10.0, UnitSystem.IMPERIAL))
    }

    @Test
    fun `duration switches to hours when needed`() {
        assertEquals("0:00", MetricFormatter.duration(0))
        assertEquals("25:07", MetricFormatter.duration(1_507_000))
        assertEquals("1:02:03", MetricFormatter.duration(3_723_000))
        assertEquals("0:00", MetricFormatter.duration(-1_000))
    }

    @Test
    fun `elevation in metres and feet`() {
        assertEquals(FormattedValue("120", "m"), MetricFormatter.elevation(120.4, UnitSystem.METRIC))
        assertEquals(FormattedValue("394", "ft"), MetricFormatter.elevation(120.0, UnitSystem.IMPERIAL))
    }
}
