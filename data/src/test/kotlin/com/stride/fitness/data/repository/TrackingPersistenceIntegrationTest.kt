package com.stride.fitness.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.stride.fitness.core.database.StrideDatabase
import com.stride.fitness.core.tracking.LocationProvider
import com.stride.fitness.core.tracking.LocationRequestConfig
import com.stride.fitness.core.tracking.TrackingConfig
import com.stride.fitness.core.tracking.TrackingEngine
import com.stride.fitness.core.tracking.coach.SilentAudioCoach
import com.stride.fitness.core.tracking.model.LocationEvent
import com.stride.fitness.core.tracking.model.LocationSample
import com.stride.fitness.core.tracking.model.TrackingStatus
import com.stride.fitness.domain.model.ActivityType
import com.stride.fitness.domain.model.GpsRejectReason
import com.stride.fitness.domain.model.LocationPoint
import com.stride.fitness.domain.model.Split
import com.stride.fitness.domain.model.WorkoutStatus
import com.stride.fitness.domain.usecase.RecalculatePersonalRecords
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * Integration tests on a real (in-memory) Room database: the tracking repository on its own,
 * and the full tracking engine writing through it. Room runs on the test dispatcher so the
 * engine's virtual clock and the database stay in step.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34]) // API 35+ sandboxes need Java 21; this machine builds with JDK 17
class TrackingPersistenceIntegrationTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var db: StrideDatabase
    private lateinit var tracking: OfflineTrackingRepository
    private lateinit var workouts: OfflineWorkoutRepository

    private val start = Instant.parse("2026-12-19T07:00:00Z")

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), StrideDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCoroutineContext(dispatcher)
            .build()
        tracking = OfflineTrackingRepository(db.workoutDao(), db.locationPointDao())
        workouts = OfflineWorkoutRepository(db.workoutDao())
    }

    @After
    fun tearDown() = db.close()

    // ---------------------------------------------------------------- repository

    @Test
    fun `a new session is stored in progress and kept out of history`() = runTest(dispatcher) {
        val id = tracking.createInProgressWorkout(ActivityType.HIKING, start)

        val unfinished = tracking.findUnfinishedWorkout()!!
        assertEquals(id, unfinished.id)
        assertEquals(WorkoutStatus.IN_PROGRESS, unfinished.status)
        assertEquals(ActivityType.HIKING, unfinished.activityType)
        assertTrue(workouts.observeCompletedWorkouts().first().isEmpty())
    }

    @Test
    fun `points are read back in recording order with their tracking data`() = runTest(dispatcher) {
        val id = tracking.createInProgressWorkout(ActivityType.RUNNING, start)
        tracking.appendPoints(id, listOf(point(1, accepted = true), point(2, accepted = false, reason = GpsRejectReason.INACCURATE)))
        tracking.appendPoints(id, listOf(point(3, accepted = true, segment = 1)))

        val all = tracking.getPoints(id)
        assertEquals(listOf(1_000L, 2_000L, 3_000L), all.map { it.activeElapsedMs })
        assertEquals(GpsRejectReason.INACCURATE, all[1].rejectReason)
        assertFalse(all[1].isAccepted)
        assertEquals(1, all[2].segment)
        assertEquals(listOf(1_000L, 3_000L), tracking.getAcceptedPoints(id).map { it.activeElapsedMs })
    }

    @Test
    fun `completion is atomic and happens only once`() = runTest(dispatcher) {
        val id = tracking.createInProgressWorkout(ActivityType.RUNNING, start)
        val finished = tracking.findUnfinishedWorkout()!!.copy(
            status = WorkoutStatus.COMPLETED,
            endTime = start.plusSeconds(1_500),
            durationMs = 1_500_000,
            movingTimeMs = 1_450_000,
            distanceM = 5_000.0,
        )
        val splits = (1..5).map { Split(splitNumber = it, distanceM = 1_000.0, durationMs = 300_000, paceSecKm = 300.0, elevationGainM = 0.0) }

        assertTrue(tracking.completeWorkout(finished, splits))
        assertFalse(tracking.completeWorkout(finished.copy(distanceM = 9_999.0), splits)) // repeated finish

        val detail = workouts.getWorkoutDetail(id)!!
        assertEquals(WorkoutStatus.COMPLETED, detail.workout.status)
        assertEquals(5_000.0, detail.workout.distanceM, 0.0)
        assertEquals(5, detail.splits.size)
        assertEquals(1, workouts.observeCompletedWorkouts().first().size)
        assertNull(tracking.findUnfinishedWorkout())

        // A late progress snapshot must not reopen or alter the completed workout.
        tracking.updateProgress(finished.copy(status = WorkoutStatus.PAUSED, distanceM = 1.0))
        assertEquals(WorkoutStatus.COMPLETED, workouts.getWorkoutDetail(id)!!.workout.status)
    }

    @Test
    fun `discarding removes the session and its points but never a completed workout`() = runTest(dispatcher) {
        val id = tracking.createInProgressWorkout(ActivityType.RUNNING, start)
        tracking.appendPoints(id, listOf(point(1, accepted = true)))
        assertTrue(tracking.discardUnfinishedWorkout(id))
        assertNull(workouts.getWorkoutDetail(id))
        assertTrue(tracking.getPoints(id).isEmpty())

        val other = tracking.createInProgressWorkout(ActivityType.RUNNING, start)
        tracking.completeWorkout(tracking.findUnfinishedWorkout()!!.copy(status = WorkoutStatus.COMPLETED, endTime = start), emptyList())
        assertFalse(tracking.discardUnfinishedWorkout(other))
        assertNotNull(workouts.getWorkoutDetail(other))
    }

    // ---------------------------------------------------------------- engine + Room

    @Test
    fun `a recorded workout is completed in Room with splits and retrievable points`() = runTest(dispatcher) {
        val provider = ScriptedLocationProvider()
        val engine = engine(provider, backgroundScope)
        engine.start(ActivityType.RUNNING).join()
        runCurrent()
        record(provider, 0, 400) // 1 200 m at 3 m/s
        engine.finish().join()
        runCurrent()

        val id = engine.state.value.completedWorkoutId!!
        val detail = workouts.getWorkoutDetail(id)!!
        assertEquals(WorkoutStatus.COMPLETED, detail.workout.status)
        assertEquals(1_200.0, detail.workout.distanceM, 0.01)
        assertEquals(400_000L, detail.workout.durationMs)
        assertEquals(333.3, detail.workout.avgPaceSecKm!!, 0.5)
        assertEquals(listOf(1, 2), detail.splits.map { it.splitNumber })
        assertEquals(1_000.0, detail.splits[0].distanceM, 1e-6)
        assertEquals(200.0, detail.splits[1].distanceM, 1e-6)
        assertEquals(401, tracking.getPoints(id).size)
        assertEquals(401, tracking.getAcceptedPoints(id).size)
        assertEquals(listOf(detail.workout), workouts.observeCompletedWorkouts().first())
    }

    @Test
    fun `an interrupted session is recovered from Room after process recreation`() = runTest(dispatcher) {
        // Process A records for five minutes, then dies without finishing.
        val providerA = ScriptedLocationProvider()
        val processA = CoroutineScope(StandardTestDispatcher(testScheduler) + Job())
        val engineA = engine(providerA, processA)
        engineA.start(ActivityType.RUNNING).join()
        runCurrent()
        record(providerA, 0, 300) // 900 m
        at(312) // periodic persistence
        processA.cancel()
        runCurrent()

        // Process B: new repository and engine instances over the same database file.
        tracking = OfflineTrackingRepository(db.workoutDao(), db.locationPointDao())
        val engineB = engine(ScriptedLocationProvider(), backgroundScope)
        engineB.recoverUnfinished().join()
        runCurrent()

        val recovered = engineB.state.value
        assertEquals(TrackingStatus.PAUSED, recovered.status)
        assertTrue(recovered.isRecovered)
        assertFalse(recovered.isReceivingLocation)
        assertEquals(900.0, recovered.metrics.distanceM, 0.01)
        assertTrue(recovered.metrics.elapsedMs >= 300_000L)

        engineB.finish().join()
        runCurrent()
        val saved = workouts.observeCompletedWorkouts().first().single()
        assertEquals(900.0, saved.distanceM, 0.01)
        assertEquals(1, db.workoutDao().observeCompleted().first().size)
        assertNull(tracking.findUnfinishedWorkout())
    }

    // ---------------------------------------------------------------- helpers

    private fun TestScope.engine(provider: LocationProvider, scope: CoroutineScope) = TrackingEngine(
        locationProvider = provider,
        trackingRepository = tracking,
        userProfileRepository = OfflineUserProfileRepository(db.userProfileDao()),
        recalculatePersonalRecords = RecalculatePersonalRecords(workouts, OfflinePersonalRecordRepository(db.personalRecordDao())),
        monotonicClock = { testScheduler.currentTime * 1_000_000L },
        wallClock = Clock.fixed(start, ZoneOffset.UTC),
        audioCoach = SilentAudioCoach(),
        config = TrackingConfig(),
        scope = scope,
    )

    private fun TestScope.at(seconds: Int) {
        advanceTimeBy(seconds * 1_000L - testScheduler.currentTime)
        runCurrent()
    }

    private fun TestScope.record(provider: ScriptedLocationProvider, from: Int, to: Int, speed: Double = 3.0) {
        for (s in from..to) {
            at(s)
            provider.events.tryEmit(LocationEvent.Fix(fix((s - from) * speed, s)))
            runCurrent()
        }
    }

    private fun fix(northM: Double, seconds: Int) = LocationSample(
        latitude = 52.0 + northM / METRES_PER_DEGREE,
        longitude = 4.0,
        altitudeM = null,
        horizontalAccuracyM = 5f,
        speedMps = null,
        bearingDeg = null,
        timeEpochMs = start.toEpochMilli() + seconds * 1_000L,
        elapsedRealtimeNanos = seconds * 1_000_000_000L,
    )

    private fun point(n: Int, accepted: Boolean, reason: GpsRejectReason? = null, segment: Int = 0) = LocationPoint(
        latitude = 52.0 + n * 0.0001,
        longitude = 4.0,
        altitudeM = null,
        accuracyM = 5f,
        speedMps = null,
        bearingDeg = null,
        timestamp = start.plusSeconds(n.toLong()),
        isAccepted = accepted,
        segment = segment,
        activeElapsedMs = n * 1_000L,
        rejectReason = reason,
    )

    private class ScriptedLocationProvider : LocationProvider {
        val events = MutableSharedFlow<LocationEvent>(extraBufferCapacity = 256)
        override fun hasPreciseLocationPermission() = true
        override fun isLocationEnabled() = true
        override fun locationUpdates(config: LocationRequestConfig): Flow<LocationEvent> = flow { events.collect { emit(it) } }
    }

    private companion object {
        val METRES_PER_DEGREE = com.stride.fitness.core.tracking.calc.DistanceCalculator.EARTH_RADIUS_M * Math.PI / 180.0
    }
}
