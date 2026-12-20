package com.stride.fitness.core.tracking

import com.stride.fitness.core.tracking.model.TrackingStatus

/**
 * The session state machine plus the workout timer.
 *
 * ```
 * IDLE --start--> ACTIVE <--pause/resume--> PAUSED
 *                   |                         |
 *                   +--beginFinish--> FINISHING <+
 *                                       |    \--finishFailed--> PAUSED
 *                                       v
 *                                    FINISHED --reset--> IDLE
 * IDLE --restorePaused--> PAUSED   (recovery after process death)
 * ```
 *
 * The timer is driven by a monotonic clock, so wall-clock changes (time zone, NTP sync,
 * manual changes) cannot stretch or shrink a workout. Every transition returns false when it is
 * not allowed from the current state, which makes repeated commands (double taps, notification +
 * screen) harmless.
 */
class WorkoutStateManager(private val clock: MonotonicClock) {

    var status: TrackingStatus = TrackingStatus.IDLE
        private set

    private var accumulatedMs = 0L
    private var activeSinceNanos: Long? = null

    fun start(): Boolean {
        if (status != TrackingStatus.IDLE) return false
        accumulatedMs = 0
        activeSinceNanos = clock.elapsedRealtimeNanos()
        status = TrackingStatus.ACTIVE
        return true
    }

    fun pause(): Boolean {
        if (status != TrackingStatus.ACTIVE) return false
        stopTimer()
        status = TrackingStatus.PAUSED
        return true
    }

    fun resume(): Boolean {
        if (status != TrackingStatus.PAUSED) return false
        activeSinceNanos = clock.elapsedRealtimeNanos()
        status = TrackingStatus.ACTIVE
        return true
    }

    /** Restores a session found in the database after the process died; it comes back paused. */
    fun restorePaused(elapsedMs: Long): Boolean {
        if (status != TrackingStatus.IDLE) return false
        accumulatedMs = elapsedMs.coerceAtLeast(0)
        activeSinceNanos = null
        status = TrackingStatus.PAUSED
        return true
    }

    /** Freezes the timer for the final save. Only the first call succeeds. */
    fun beginFinish(): Boolean {
        if (status != TrackingStatus.ACTIVE && status != TrackingStatus.PAUSED) return false
        stopTimer()
        status = TrackingStatus.FINISHING
        return true
    }

    /** The save failed: return to PAUSED so the user can retry without losing anything. */
    fun finishFailed(): Boolean {
        if (status != TrackingStatus.FINISHING) return false
        status = TrackingStatus.PAUSED
        return true
    }

    fun markFinished(): Boolean {
        if (status != TrackingStatus.FINISHING) return false
        status = TrackingStatus.FINISHED
        return true
    }

    fun reset() {
        status = TrackingStatus.IDLE
        accumulatedMs = 0
        activeSinceNanos = null
    }

    /** Timer value now: running time excluding pauses. */
    fun elapsedMs(): Long = accumulatedMs + (activeSinceNanos?.let { nanosToMs(clock.elapsedRealtimeNanos() - it) } ?: 0)

    /**
     * Timer value at the moment a fix was taken, or `null` if the fix was taken while not
     * recording (e.g. a stale fix delivered just after resume).
     */
    fun activeElapsedAt(fixNanos: Long): Long? {
        val since = activeSinceNanos ?: return null
        if (status != TrackingStatus.ACTIVE || fixNanos < since) return null
        return accumulatedMs + nanosToMs(fixNanos - since)
    }

    private fun stopTimer() {
        accumulatedMs = elapsedMs()
        activeSinceNanos = null
    }

    private fun nanosToMs(nanos: Long) = (nanos / 1_000_000L).coerceAtLeast(0)
}
