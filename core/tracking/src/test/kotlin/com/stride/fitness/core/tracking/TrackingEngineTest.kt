package com.stride.fitness.core.tracking

import com.stride.fitness.core.testing.FakePersonalRecordRepository
import com.stride.fitness.core.testing.FakeTrackingRepository
import com.stride.fitness.core.testing.FakeUserProfileRepository
import com.stride.fitness.core.testing.FakeWorkoutRepository
import com.stride.fitness.core.tracking.coach.AudioCoach
import com.stride.fitness.core.tracking.coach.WorkoutMilestone
import com.stride.fitness.core.tracking.model.GpsSignal
import com.stride.fitness.core.tracking.model.LiveMetrics
import com.stride.fitness.core.tracking.model.LocationEvent
import com.stride.fitness.core.tracking.model.LocationSample
import com.stride.fitness.core.tracking.model.TrackingError
import com.stride.fitness.core.tracking.model.TrackingStatus
import com.stride.fitness.domain.model.ActivityType
import com.stride.fitness.domain.model.Split
import com.stride.fitness.domain.model.UserProfile
import com.stride.fitness.domain.model.WorkoutStatus
import com.stride.fitness.domain.usecase.RecalculatePersonalRecords
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class TrackingEngineTest {

    private val provider = FakeLocationProvider()
    private val trackingRepository = FakeTrackingRepository()
    private val profiles = FakeUserProfileRepository()
    private val coach = RecordingCoach()

    private fun TestScope.engine(scope: CoroutineScope = backgroundScope) = TrackingEngine(
        locationProvider = provider,
        trackingRepository = trackingRepository,
        userProfileRepository = profiles,
        recalculatePersonalRecords = RecalculatePersonalRecords(FakeWorkoutRepository(), FakePersonalRecordRepository()),
        monotonicClock = { testScheduler.currentTime * 1_000_000L },
        wallClock = Clock.fixed(Instant.parse("2026-12-19T07:00:00Z"), ZoneOffset.UTC),
        audioCoach = coach,
        config = TrackingConfig(),
        scope = scope,
    )

    /** Moves virtual time to [seconds] and runs everything due. */
    private fun TestScope.at(seconds: Int) {
        advanceTimeBy(seconds * 1_000L - testScheduler.currentTime)
        runCurrent()
    }

    private fun TestScope.emit(sample: LocationSample) {
        provider.events.tryEmit(LocationEvent.Fix(sample))
        runCurrent()
    }

    /** One fix per second from [from] to [to] seconds, moving north at [speed] m/s from [startNorth]. */
    private fun TestScope.run(from: Int, to: Int, speed: Double = 3.0, startNorth: Double = 0.0) {
        for (s in from..to) {
            at(s)
            emit(fix(startNorth + (s - from) * speed, s.toDouble()))
        }
    }

    private suspend fun TestScope.started(activityType: ActivityType = ActivityType.RUNNING): TrackingEngine {
        val engine = engine()
        engine.start(activityType).join()
        runCurrent()
        return engine
    }

    @Test
    fun `start creates one in-progress workout with one location subscription`() = runTest {
        val engine = started()

        assertEquals(TrackingStatus.ACTIVE, engine.state.value.status)
        assertEquals(1, provider.activeSubscriptions)
        assertEquals(WorkoutStatus.IN_PROGRESS, trackingRepository.workouts.value.values.single().status)

        engine.start(ActivityType.RUNNING).join() // double tap / repeated service intent
        engine.resume().join()
        runCurrent()
        assertEquals(1, provider.subscriptions)
        assertEquals(1, trackingRepository.workouts.value.size)
    }

    @Test
    fun `distance and pace come from accepted fixes`() = runTest {
        val engine = started()
        run(0, 60)

        val metrics = engine.state.value.metrics
        assertEquals(180.0, metrics.distanceM, 0.01)
        assertEquals(60_000L, metrics.elapsedMs)
        assertEquals(333.3, metrics.currentPaceSecKm!!, 0.5)
        assertEquals(333.3, metrics.averagePaceSecKm!!, 0.5)
        assertEquals(3.0 * 3.6, metrics.currentSpeedMps!! * 3.6, 0.05)
        assertEquals(GpsSignal.GOOD, engine.state.value.gps.signal)
        assertEquals(5f, engine.state.value.gps.accuracyM)
    }

    @Test
    fun `pace is not shown before there is reliable data`() = runTest {
        val engine = started()
        run(0, 1)
        assertNull(engine.state.value.metrics.currentPaceSecKm)
        assertNull(engine.state.value.metrics.averagePaceSecKm)
    }

    @Test
    fun `nothing is added while paused and recording continues after resume`() = runTest {
        val engine = started()
        run(0, 20) // 60 m
        engine.pause().join()
        run(21, 80, startNorth = 63.0) // walking while paused: ignored
        assertEquals(60.0, engine.state.value.metrics.distanceM, 0.01)
        assertEquals(20_000L, engine.state.value.metrics.elapsedMs)

        engine.resume().join()
        run(81, 100, startNorth = 243.0)
        val metrics = engine.state.value.metrics
        assertEquals(60.0 + 19 * 3.0, metrics.distanceM, 0.01) // the gap across the pause is not counted
        assertEquals(40_000L, metrics.elapsedMs)
        assertEquals(listOf(WorkoutMilestone.STARTED, WorkoutMilestone.PAUSED, WorkoutMilestone.RESUMED), coach.milestones)
    }

    @Test
    fun `losing the signal is reported and recovered without inventing distance`() = runTest {
        val engine = started()
        run(0, 5)
        at(20) // tunnel: no fixes for 15 s
        assertEquals(GpsSignal.LOST, engine.state.value.gps.signal)
        assertEquals(20_000L, engine.state.value.metrics.elapsedMs) // the timer keeps running

        at(21)
        emit(fix(15.0 + 16 * 3.0, 21.0))
        assertEquals(GpsSignal.GOOD, engine.state.value.gps.signal)
        assertEquals(15.0 + 48.0, engine.state.value.metrics.distanceM, 0.01)
        assertTrue(coach.milestones.containsAll(listOf(WorkoutMilestone.GPS_SIGNAL_LOST, WorkoutMilestone.GPS_SIGNAL_RESTORED)))
    }

    @Test
    fun `switching location off mid-workout shows the GPS as disabled`() = runTest {
        val engine = started()
        run(0, 3)
        provider.events.tryEmit(LocationEvent.ProviderDisabled)
        runCurrent()
        assertEquals(GpsSignal.DISABLED, engine.state.value.gps.signal)
        assertEquals(TrackingStatus.ACTIVE, engine.state.value.status)
    }

    @Test
    fun `finishing saves the workout with splits exactly once`() = runTest {
        val engine = started()
        run(0, 400) // 1 200 m

        val first = engine.finish()
        val second = engine.finish() // notification + screen at the same time
        first.join()
        second.join()
        engine.finish().join()

        val state = engine.state.value
        assertEquals(TrackingStatus.FINISHED, state.status)
        val id = state.completedWorkoutId!!
        val saved = trackingRepository.workouts.value.getValue(id)
        assertEquals(WorkoutStatus.COMPLETED, saved.status)
        assertEquals(1_200.0, saved.distanceM, 0.01)
        assertEquals(400_000L, saved.durationMs)
        assertNotNull(saved.endTime)
        assertEquals(1, trackingRepository.completeCalls)
        assertEquals(1, trackingRepository.workouts.value.size)
        assertEquals(listOf(1_000.0, 200.0), trackingRepository.splits.getValue(id).map(Split::distanceM).map { Math.round(it * 1000) / 1000.0 })
        assertEquals(0, provider.activeSubscriptions)
        assertEquals(401, trackingRepository.points.getValue(id).size)

        engine.acknowledgeCompletion().join()
        assertEquals(TrackingStatus.IDLE, engine.state.value.status)
    }

    @Test
    fun `a failed save keeps the session so finishing can be retried`() = runTest {
        val engine = started()
        run(0, 30)
        trackingRepository.failWrites = true
        engine.finish().join()
        assertEquals(TrackingStatus.PAUSED, engine.state.value.status)
        assertEquals(TrackingError.SAVE_FAILED, engine.state.value.error)

        trackingRepository.failWrites = false
        engine.finish().join()
        assertEquals(TrackingStatus.FINISHED, engine.state.value.status)
        assertEquals(90.0, trackingRepository.workouts.value.values.single().distanceM, 0.01)
    }

    @Test
    fun `calories are only estimated when the profile has a weight`() = runTest {
        profiles.profile.value = UserProfile(weightKg = 70.0)
        val engine = started()
        run(0, 120)
        engine.finish().join()
        assertNotNull(trackingRepository.workouts.value.getValue(1).caloriesKcal)

        profiles.profile.value = UserProfile()
        engine.acknowledgeCompletion().join()
        engine.start(ActivityType.RUNNING).join()
        runCurrent()
        run(121, 240)
        engine.finish().join()
        assertNull(trackingRepository.workouts.value.getValue(2).caloriesKcal)
    }

    @Test
    fun `start is refused without precise location permission`() = runTest {
        provider.permissionGranted = false
        val engine = started()
        assertEquals(TrackingStatus.IDLE, engine.state.value.status)
        assertEquals(TrackingError.PERMISSION_DENIED, engine.state.value.error)
        assertTrue(trackingRepository.workouts.value.isEmpty())
        assertEquals(0, provider.subscriptions)
    }

    @Test
    fun `start is refused while location is switched off`() = runTest {
        provider.locationEnabled = false
        val engine = started()
        assertEquals(TrackingError.GPS_DISABLED, engine.state.value.error)
        assertTrue(trackingRepository.workouts.value.isEmpty())
    }

    @Test
    fun `revoked permission pauses the session instead of recording garbage`() = runTest {
        provider.failWith = SecurityException("revoked")
        val engine = started()
        assertEquals(TrackingStatus.PAUSED, engine.state.value.status)
        assertEquals(TrackingError.PERMISSION_DENIED, engine.state.value.error)
        assertFalse(engine.state.value.isReceivingLocation)
    }

    @Test
    fun `GPS points are written in batches, not one write per fix`() = runTest {
        val engine = started()
        run(0, 59)
        engine.pause().join()
        val id = engine.state.value.workoutId!!
        assertEquals(60, trackingRepository.points.getValue(id).size)
        assertTrue("appends ${trackingRepository.appendCalls}", trackingRepository.appendCalls in 4..8)
    }

    @Test
    fun `progress is persisted periodically while recording`() = runTest {
        val engine = started()
        run(0, 25)
        val stored = trackingRepository.workouts.value.values.single()
        assertEquals(WorkoutStatus.IN_PROGRESS, stored.status)
        assertTrue("stored ${stored.distanceM}", stored.distanceM >= 45.0)
        assertTrue(engine.state.value.metrics.distanceM >= stored.distanceM)
    }

    @Test
    fun `discarding deletes the unfinished workout`() = runTest {
        val engine = started()
        run(0, 10)
        engine.discard().join()
        assertEquals(TrackingStatus.IDLE, engine.state.value.status)
        assertTrue(trackingRepository.workouts.value.isEmpty())
        assertEquals(0, provider.activeSubscriptions)
    }

    @Test
    fun `an unfinished session is recovered paused after the process dies`() = runTest {
        // "Process A" records for 5 minutes, persists, then dies without finishing.
        val processA = CoroutineScope(StandardTestDispatcher(testScheduler) + Job())
        val engineA = engine(processA)
        engineA.start(ActivityType.RUNNING).join()
        runCurrent()
        run(0, 300) // 900 m
        at(312) // periodic persistence flushes the last batch
        processA.cancel()
        runCurrent()

        // "Process B" starts fresh and finds the session in storage.
        val engineB = engine()
        engineB.recoverUnfinished().join()
        val recovered = engineB.state.value
        assertEquals(TrackingStatus.PAUSED, recovered.status)
        assertTrue(recovered.isRecovered)
        assertFalse(recovered.isReceivingLocation) // no automatic restart of tracking
        assertEquals(900.0, recovered.metrics.distanceM, 0.01)
        assertTrue(recovered.metrics.elapsedMs >= 300_000L)

        engineB.finish().join()
        val saved = trackingRepository.workouts.value.values.single()
        assertEquals(WorkoutStatus.COMPLETED, saved.status)
        assertEquals(900.0, saved.distanceM, 0.01)
    }

    @Test
    fun `recovery runs only once and never replaces an active session`() = runTest {
        val engine = started()
        run(0, 5)
        engine.recoverUnfinished().join()
        assertFalse(engine.state.value.isRecovered)
        assertEquals(TrackingStatus.ACTIVE, engine.state.value.status)
    }

    private class RecordingCoach : AudioCoach {
        val milestones = mutableListOf<WorkoutMilestone>()
        val splits = mutableListOf<Split>()
        override fun announceDistance(split: Split, totalDistanceM: Double, elapsedMs: Long) {
            splits += split
        }
        override fun announcePace(currentPaceSecKm: Double?, averagePaceSecKm: Double?) = Unit
        override fun announceMilestone(milestone: WorkoutMilestone, metrics: LiveMetrics) {
            milestones += milestone
        }
    }
}
