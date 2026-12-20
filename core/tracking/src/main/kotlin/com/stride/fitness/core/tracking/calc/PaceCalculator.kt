package com.stride.fitness.core.tracking.calc

/** Pace (seconds per km) and speed helpers. Every function returns `null` instead of guessing. */
object PaceCalculator {

    /** Below this speed a pace is meaningless (slower than ~55 min/km): the user is standing. */
    const val MIN_SPEED_FOR_PACE_MPS = 0.3

    /** Averages need at least this much distance to be shown. */
    const val MIN_DISTANCE_FOR_AVERAGE_M = 10.0

    fun speedToPaceSecPerKm(speedMps: Double?): Double? =
        speedMps?.takeIf { it.isFinite() && it >= MIN_SPEED_FOR_PACE_MPS }?.let { 1_000.0 / it }

    fun averageSpeedMps(distanceM: Double, timeMs: Long): Double? =
        if (timeMs <= 0 || distanceM < MIN_DISTANCE_FOR_AVERAGE_M) null else distanceM / (timeMs / 1_000.0)

    fun averagePaceSecPerKm(distanceM: Double, timeMs: Long): Double? =
        speedToPaceSecPerKm(averageSpeedMps(distanceM, timeMs))
}

/**
 * Current speed over a trailing time window of accepted fixes, which smooths single noisy fixes.
 * Times are workout-timer milliseconds, so pauses never stretch the window.
 */
class RollingPaceWindow(
    private val windowMs: Long,
    /** Minimum time span inside the window before a value is reported. */
    private val minSpanMs: Long = 5_000,
    private val minSamples: Int = 3,
    /** No accepted fix for this long means the user has stopped. */
    private val stoppedAfterMs: Long = 10_000,
) {
    private data class Entry(val timeMs: Long, val cumulativeDistanceM: Double)

    private val entries = ArrayDeque<Entry>()

    fun clear() = entries.clear()

    fun add(timeMs: Long, cumulativeDistanceM: Double) {
        entries.addLast(Entry(timeMs, cumulativeDistanceM))
        while (entries.size > minSamples && timeMs - entries.first().timeMs > windowMs) entries.removeFirst()
    }

    /** Speed in m/s at timer value [nowMs], or `null` if there is not enough reliable data. */
    fun speedMps(nowMs: Long): Double? {
        if (entries.size < minSamples) return null
        val first = entries.first()
        val last = entries.last()
        if (nowMs - last.timeMs > stoppedAfterMs) return 0.0
        val spanMs = last.timeMs - first.timeMs
        if (spanMs < minSpanMs) return null
        return (last.cumulativeDistanceM - first.cumulativeDistanceM) / (spanMs / 1_000.0)
    }

    /** Span of the current window, used to decide whether a value is good enough for "best pace". */
    fun spanMs(): Long = if (entries.size < 2) 0 else entries.last().timeMs - entries.first().timeMs
}
