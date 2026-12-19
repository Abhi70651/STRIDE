package com.stride.fitness.core.common.units

/**
 * Pure unit conversions used across the app. All functions are total: invalid input
 * (negative, NaN or infinite values) yields `null` or `0.0` instead of throwing, so that
 * noisy sensor data can never crash the UI.
 */
object MetricConversions {
    const val METRES_PER_KILOMETRE = 1_000.0
    const val METRES_PER_MILE = 1_609.344
    const val KILOMETRES_PER_MILE = 1.609344
    const val SECONDS_PER_HOUR = 3_600.0
    private const val MPS_TO_KMH = 3.6

    /** Minimum speed (m/s) considered "moving" when deriving a pace; avoids absurd paces. */
    const val MIN_SPEED_FOR_PACE_MPS = 0.3

    fun metresToKilometres(metres: Double): Double =
        if (metres.isValidNonNegative()) metres / METRES_PER_KILOMETRE else 0.0

    fun kilometresToMetres(kilometres: Double): Double =
        if (kilometres.isValidNonNegative()) kilometres * METRES_PER_KILOMETRE else 0.0

    fun kilometresToMiles(kilometres: Double): Double =
        if (kilometres.isValidNonNegative()) kilometres / KILOMETRES_PER_MILE else 0.0

    fun milesToKilometres(miles: Double): Double =
        if (miles.isValidNonNegative()) miles * KILOMETRES_PER_MILE else 0.0

    fun metresToMiles(metres: Double): Double =
        if (metres.isValidNonNegative()) metres / METRES_PER_MILE else 0.0

    fun metresPerSecondToKilometresPerHour(mps: Double): Double =
        if (mps.isValidNonNegative()) mps * MPS_TO_KMH else 0.0

    fun metresPerSecondToMilesPerHour(mps: Double): Double =
        if (mps.isValidNonNegative()) mps * SECONDS_PER_HOUR / METRES_PER_MILE else 0.0

    /**
     * Average pace in seconds per kilometre for [distanceMetres] covered in [durationSeconds].
     * Returns `null` when no meaningful pace exists (no distance, or no time).
     */
    fun paceSecondsPerKm(distanceMetres: Double, durationSeconds: Double): Double? {
        if (!distanceMetres.isValidPositive() || !durationSeconds.isValidPositive()) return null
        return durationSeconds / (distanceMetres / METRES_PER_KILOMETRE)
    }

    /** Pace in seconds per kilometre from an instantaneous speed; `null` when (almost) stationary. */
    fun speedToPaceSecondsPerKm(mps: Double): Double? {
        if (!mps.isFinite() || mps < MIN_SPEED_FOR_PACE_MPS) return null
        return METRES_PER_KILOMETRE / mps
    }

    /** Converts a per-kilometre pace into a per-mile pace (a mile takes longer). */
    fun paceSecPerKmToSecPerMile(secPerKm: Double): Double? =
        if (secPerKm.isValidPositive()) secPerKm * KILOMETRES_PER_MILE else null

    private fun Double.isValidNonNegative() = isFinite() && this >= 0.0
    private fun Double.isValidPositive() = isFinite() && this > 0.0
}
