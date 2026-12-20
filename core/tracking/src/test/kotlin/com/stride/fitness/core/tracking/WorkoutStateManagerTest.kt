package com.stride.fitness.core.tracking

import com.stride.fitness.core.tracking.model.TrackingStatus
import com.stride.fitness.domain.model.ActivityType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutStateManagerTest {

    private var nowNanos = 0L
    private val manager = WorkoutStateManager { nowNanos }

    private fun advanceSeconds(s: Long) {
        nowNanos += s * 1_000_000_000L
    }

    @Test
    fun `timer runs only while active`() {
        manager.start()
        advanceSeconds(60)
        assertTrue(manager.pause())
        advanceSeconds(300) // paused: must not count
        assertEquals(60_000L, manager.elapsedMs())
        assertTrue(manager.resume())
        advanceSeconds(30)
        assertEquals(90_000L, manager.elapsedMs())
    }

    @Test
    fun `invalid transitions are refused`() {
        assertFalse(manager.pause())
        assertFalse(manager.resume())
        assertFalse(manager.beginFinish())
        manager.start()
        assertFalse(manager.start())
        assertFalse(manager.resume())
        assertEquals(TrackingStatus.ACTIVE, manager.status)
    }

    @Test
    fun `finish can only begin once`() {
        manager.start()
        assertTrue(manager.beginFinish())
        assertFalse(manager.beginFinish())
        assertFalse(manager.pause())
        assertTrue(manager.markFinished())
        assertFalse(manager.beginFinish())
        assertEquals(TrackingStatus.FINISHED, manager.status)
    }

    @Test
    fun `failed save returns to paused with the timer intact`() {
        manager.start()
        advanceSeconds(100)
        manager.beginFinish()
        advanceSeconds(50)
        assertTrue(manager.finishFailed())
        assertEquals(TrackingStatus.PAUSED, manager.status)
        assertEquals(100_000L, manager.elapsedMs())
    }

    @Test
    fun `fixes taken before resume are stale`() {
        manager.start()
        advanceSeconds(10)
        manager.pause()
        advanceSeconds(20)
        manager.resume() // resumed at t = 30 s
        assertNull(manager.activeElapsedAt(25_000_000_000L))
        assertEquals(12_000L, manager.activeElapsedAt(32_000_000_000L))
    }

    @Test
    fun `restored session comes back paused with its elapsed time`() {
        assertTrue(manager.restorePaused(1_234_000))
        assertEquals(TrackingStatus.PAUSED, manager.status)
        advanceSeconds(1_000)
        assertEquals(1_234_000L, manager.elapsedMs())
    }

    @Test
    fun `timer ignores wall clock entirely`() {
        // The manager only sees the monotonic source; there is no wall clock to change.
        manager.start()
        advanceSeconds(42)
        assertEquals(42_000L, manager.elapsedMs())
    }
}

class WorkoutMetricsAccumulatorTest {

    private fun accumulator() = WorkoutMetricsAccumulator(ActivityType.RUNNING, splitDistanceM = 1_000.0)

    @Test
    fun `moving time excludes standing still`() {
        val acc = accumulator()
        acc.startSegment()
        for (s in 0..60) acc.onSample(fix(s * 3.0, s.toDouble()), s * 1_000L) // 60 s running
        for (s in 61..120) acc.onSample(fix(180.0 + (s % 2), s.toDouble()), s * 1_000L) // 60 s standing
        for (s in 121..150) acc.onSample(fix(180.0 + (s - 120) * 3.0, s.toDouble()), s * 1_000L) // 30 s running

        assertEquals(270.0, acc.distanceM, 0.5)
        // ~90 s moving; the pair spanning the stop is excluded, so it can be slightly lower
        assertTrue("moving ${acc.movingTimeMs}", acc.movingTimeMs in 85_000L..91_000L)
    }

    @Test
    fun `no distance is bridged across a pause`() {
        val acc = accumulator()
        acc.startSegment()
        for (s in 0..10) acc.onSample(fix(s * 3.0, s.toDouble()), s * 1_000L)
        // Paused, user walks 500 m, resumes: the new segment starts from zero distance.
        acc.startSegment()
        for (s in 0..10) acc.onSample(fix(530.0 + s * 3.0, 200.0 + s), 10_000L + s * 1_000L)
        assertEquals(60.0, acc.distanceM, 0.1)
    }

    @Test
    fun `current pace needs reliable data, then follows the window`() {
        val acc = accumulator()
        acc.startSegment()
        acc.onSample(fix(0.0, 0.0), 0)
        assertNull(acc.snapshot(0, isActive = true).currentPaceSecKm)
        for (s in 1..30) acc.onSample(fix(s * 3.0, s.toDouble()), s * 1_000L)
        val metrics = acc.snapshot(30_000, isActive = true)
        assertEquals(333.3, metrics.currentPaceSecKm!!, 0.5)
        assertEquals(3.0, metrics.currentSpeedMps!!, 0.01)
        assertEquals(333.3, metrics.bestPaceSecKm!!, 0.5)
        assertNull(acc.snapshot(30_000, isActive = false).currentPaceSecKm)
    }

    @Test
    fun `replaying stored points rebuilds the same totals and splits`() {
        val live = accumulator()
        live.startSegment()
        val stored = mutableListOf<com.stride.fitness.domain.model.LocationPoint>()
        for (s in 0..400) {
            live.onSample(fix(s * 3.0, s.toDouble(), altitudeM = s * 0.1), s * 1_000L).point?.let(stored::add)
        }
        live.startSegment()
        for (s in 0..100) {
            live.onSample(fix(1_500.0 + s * 3.0, 600.0 + s), 410_000L + s * 1_000L).point?.let(stored::add)
        }

        val replayed = accumulator()
        stored.forEach(replayed::replay)

        assertEquals(live.distanceM, replayed.distanceM, 1e-6)
        assertEquals(live.movingTimeMs, replayed.movingTimeMs)
        assertEquals(live.elevationGainM, replayed.elevationGainM, 1e-6)
        assertEquals(live.finalSplits(520_000), replayed.finalSplits(520_000))
        assertEquals(live.segment, replayed.segment)
    }

    @Test
    fun `rejected fixes are kept as raw points with a reason`() {
        val acc = accumulator()
        acc.startSegment()
        acc.onSample(fix(0.0, 0.0), 0)
        val outcome = acc.onSample(fix(0.0, 1.0, accuracyM = 50f), 1_000)
        assertFalse(outcome.point!!.isAccepted)
        assertEquals(com.stride.fitness.domain.model.GpsRejectReason.INACCURATE, outcome.point.rejectReason)
        assertEquals(1_000L, outcome.point.activeElapsedMs)
    }
}
