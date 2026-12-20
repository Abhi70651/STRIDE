package com.stride.fitness.core.tracking.calc

import com.stride.fitness.domain.model.Split
import kotlin.math.roundToLong

/**
 * Builds splits incrementally from (cumulative distance, timer time) progress. Boundaries are
 * interpolated between the two fixes that straddle them and distances are never rounded, so
 * a 1 km split is exactly 1 000 m and its time is not biased by the fix interval.
 */
class SplitCalculator(val splitDistanceM: Double) {

    init {
        require(splitDistanceM > 0) { "Split distance must be positive" }
    }

    private val completed = mutableListOf<Split>()
    private var splitStartMs = 0.0
    private var splitStartGainM = 0.0

    val completedSplits: List<Split> get() = completed

    /**
     * Records progress from ([fromDistanceM], [fromMs]) to ([toDistanceM], [toMs]).
     * @return splits completed by this step (usually none, occasionally one).
     */
    fun advance(fromDistanceM: Double, fromMs: Long, toDistanceM: Double, toMs: Long, totalGainM: Double): List<Split> {
        if (toDistanceM <= fromDistanceM) return emptyList()
        val added = mutableListOf<Split>()
        while (toDistanceM >= (completed.size + 1) * splitDistanceM) {
            val boundary = (completed.size + 1) * splitDistanceM
            val fraction = (boundary - fromDistanceM) / (toDistanceM - fromDistanceM)
            val boundaryMs = fromMs + fraction.coerceIn(0.0, 1.0) * (toMs - fromMs)
            val durationMs = (boundaryMs - splitStartMs).roundToLong().coerceAtLeast(0)
            val split = Split(
                splitNumber = completed.size + 1,
                distanceM = splitDistanceM,
                durationMs = durationMs,
                paceSecKm = paceFor(splitDistanceM, durationMs),
                elevationGainM = (totalGainM - splitStartGainM).coerceAtLeast(0.0),
            )
            completed += split
            added += split
            splitStartMs = boundaryMs
            splitStartGainM = totalGainM
        }
        return added
    }

    /**
     * All splits for a finished workout: the completed ones plus the incomplete final split, which
     * is kept (not dropped or rounded) and gets the remaining timer time.
     */
    fun finalSplits(totalDistanceM: Double, totalElapsedMs: Long, totalGainM: Double): List<Split> {
        val remainder = totalDistanceM - completed.size * splitDistanceM
        if (remainder < MIN_FINAL_SPLIT_M) return completed.toList()
        val durationMs = (totalElapsedMs - splitStartMs).roundToLong().coerceAtLeast(0)
        return completed + Split(
            splitNumber = completed.size + 1,
            distanceM = remainder,
            durationMs = durationMs,
            paceSecKm = if (remainder >= MIN_DISTANCE_FOR_PACE_M) paceFor(remainder, durationMs) else null,
            elevationGainM = (totalGainM - splitStartGainM).coerceAtLeast(0.0),
        )
    }

    private fun paceFor(distanceM: Double, durationMs: Long): Double? =
        if (durationMs <= 0) null else (durationMs / 1_000.0) / (distanceM / 1_000.0)

    companion object {
        /** A final split shorter than this is GPS noise at the finish, not a split. */
        const val MIN_FINAL_SPLIT_M = 1.0

        /** Pace of a very short final split would be misleading, so it is left empty. */
        const val MIN_DISTANCE_FOR_PACE_M = 50.0
    }
}
