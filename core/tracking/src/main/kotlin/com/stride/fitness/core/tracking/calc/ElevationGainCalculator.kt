package com.stride.fitness.core.tracking.calc

/**
 * Cumulative climb from GPS altitude, which is noisy (often ±10 m). Altitudes are smoothed and
 * a climb only counts once it exceeds [thresholdM] above the last low point, so jitter on flat
 * ground adds nothing.
 */
class ElevationGainCalculator(
    private val thresholdM: Double = 4.0,
    private val smoothing: Double = 0.3,
    /** Fewer altitude samples than this and the result is reported as unreliable. */
    private val minSamplesForReliable: Int = 10,
) {
    private var smoothed: Double? = null
    private var reference: Double? = null
    private var samples = 0

    var gainM: Double = 0.0
        private set

    val isReliable: Boolean get() = samples >= minSamplesForReliable

    fun add(altitudeM: Double?) {
        if (altitudeM == null || !altitudeM.isFinite()) return
        samples++
        val value = smoothed?.let { it + smoothing * (altitudeM - it) } ?: altitudeM
        smoothed = value
        val ref = reference
        when {
            ref == null -> reference = value
            value - ref >= thresholdM -> {
                gainM += value - ref
                reference = value
            }
            ref - value >= thresholdM -> reference = value
        }
    }
}
