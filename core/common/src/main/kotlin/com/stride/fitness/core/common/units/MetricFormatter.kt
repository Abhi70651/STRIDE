package com.stride.fitness.core.common.units

import java.util.Locale
import kotlin.math.roundToLong

/** A formatted number together with its unit label, e.g. `"5.23"` + `"km"`. */
data class FormattedValue(val value: String, val unit: String) {
    override fun toString(): String = if (unit.isEmpty()) value else "$value $unit"
}

/**
 * Formats raw SI values (metres, seconds, m/s) for display in the user's [UnitSystem].
 * Uses [Locale.ROOT] for digits so values are stable regardless of device locale.
 */
object MetricFormatter {
    const val PLACEHOLDER = "--"

    /** Shown instead of a pace when there is not enough reliable data. */
    const val PACE_PLACEHOLDER = "--:--"

    fun distance(metres: Double, units: UnitSystem): FormattedValue {
        val (amount, unit) = when (units) {
            UnitSystem.METRIC -> MetricConversions.metresToKilometres(metres) to "km"
            UnitSystem.IMPERIAL -> MetricConversions.metresToMiles(metres) to "mi"
        }
        return FormattedValue(String.format(Locale.ROOT, "%.2f", amount), unit)
    }

    /** Pace input is always seconds per kilometre; converted when [units] is imperial. */
    fun pace(secPerKm: Double?, units: UnitSystem): FormattedValue {
        val unit = if (units == UnitSystem.METRIC) "/km" else "/mi"
        val seconds = when (units) {
            UnitSystem.METRIC -> secPerKm?.takeIf { it.isFinite() && it > 0 }
            UnitSystem.IMPERIAL -> secPerKm?.let(MetricConversions::paceSecPerKmToSecPerMile)
        } ?: return FormattedValue(PACE_PLACEHOLDER, unit)
        return FormattedValue(secondsToPace(seconds), unit)
    }

    fun speed(mps: Double, units: UnitSystem): FormattedValue = when (units) {
        UnitSystem.METRIC -> FormattedValue(
            String.format(Locale.ROOT, "%.1f", MetricConversions.metresPerSecondToKilometresPerHour(mps)),
            "km/h",
        )
        UnitSystem.IMPERIAL -> FormattedValue(
            String.format(Locale.ROOT, "%.1f", MetricConversions.metresPerSecondToMilesPerHour(mps)),
            "mph",
        )
    }

    /**
     * Formats a pace in seconds as `m:ss` (e.g. 330.0 → "5:30"). Rounds to the nearest second,
     * carrying into minutes (359.6 → "6:00"). Returns [PACE_PLACEHOLDER] for invalid input.
     */
    fun secondsToPace(seconds: Double): String {
        if (!seconds.isFinite() || seconds <= 0.0) return PACE_PLACEHOLDER
        val total = seconds.roundToLong()
        return String.format(Locale.ROOT, "%d:%02d", total / 60, total % 60)
    }

    /** Formats a duration as `h:mm:ss`, or `m:ss` when under an hour. Negative input → "0:00". */
    fun duration(durationMs: Long): String {
        val totalSeconds = (durationMs.coerceAtLeast(0L) / 1_000L)
        val hours = totalSeconds / 3_600
        val minutes = (totalSeconds % 3_600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
        }
    }

    fun elevation(metres: Double, units: UnitSystem): FormattedValue = when (units) {
        UnitSystem.METRIC -> FormattedValue(metres.coerceAtLeast(0.0).roundToLong().toString(), "m")
        UnitSystem.IMPERIAL -> FormattedValue((metres.coerceAtLeast(0.0) * FEET_PER_METRE).roundToLong().toString(), "ft")
    }

    private const val FEET_PER_METRE = 3.280839895
}
