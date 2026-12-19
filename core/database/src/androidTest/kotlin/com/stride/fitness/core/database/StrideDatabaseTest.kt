package com.stride.fitness.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.stride.fitness.core.database.entity.LocationPointEntity
import com.stride.fitness.core.database.entity.PersonalRecordEntity
import com.stride.fitness.core.database.entity.SplitEntity
import com.stride.fitness.core.database.entity.UserProfileEntity
import com.stride.fitness.core.database.entity.WorkoutEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

/**
 * Runs on a device: `.\gradlew.bat :core:database:connectedDebugAndroidTest`.
 * Uses an in-memory database, so nothing on the phone is touched.
 */
@RunWith(AndroidJUnit4::class)
class StrideDatabaseTest {

    private lateinit var db: StrideDatabase
    private val start = Instant.parse("2026-12-01T07:00:00Z")

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, StrideDatabase::class.java).build()
    }

    @After
    fun tearDown() = db.close()

    private fun workout(start: Instant, status: String = "COMPLETED") = WorkoutEntity(
        activityType = "RUNNING", startTime = start, endTime = start.plusSeconds(1_500), durationMs = 1_500_000,
        movingTimeMs = 1_480_000, distanceM = 5_000.0, avgPaceSecKm = 300.0, bestPaceSecKm = 280.0, avgSpeedMps = 3.3,
        maxSpeedMps = 4.1, elevationGainM = 12.0, caloriesKcal = 350.0, status = status, notes = null, createdAt = start,
    )

    private fun split(n: Int) = SplitEntity(workoutId = 0, splitNumber = n, distanceM = 1_000.0, durationMs = 300_000, paceSecKm = 300.0, elevationGainM = 2.0)

    private fun point(t: Instant) = LocationPointEntity(
        workoutId = 0, latitude = 52.0, longitude = 4.0, altitudeM = 3.0, accuracyM = 5f, speedMps = 3f,
        bearingDeg = 90f, timestamp = t, isAccepted = true,
    )

    @Test
    fun saveStoresWorkoutWithChildrenAtomically() = runTest {
        val id = db.workoutDao().saveWorkoutWithDetails(workout(start), listOf(split(1), split(2)), listOf(point(start)))

        val stored = db.workoutDao().getWithSplits(id)!!
        assertEquals(2, stored.splits.size)
        assertEquals(start, stored.workout.startTime)
        assertEquals(1, db.locationPointDao().getForWorkout(id).size)
    }

    @Test
    fun resavingReplacesChildrenInsteadOfDuplicating() = runTest {
        val id = db.workoutDao().saveWorkoutWithDetails(workout(start), listOf(split(1), split(2)), emptyList())
        db.workoutDao().saveWorkoutWithDetails(workout(start).copy(id = id), listOf(split(1)), emptyList())
        assertEquals(1, db.workoutDao().getWithSplits(id)!!.splits.size)
    }

    @Test
    fun deletingWorkoutCascadesToChildrenAndRecords() = runTest {
        val id = db.workoutDao().saveWorkoutWithDetails(workout(start), listOf(split(1)), listOf(point(start)))
        db.personalRecordDao().replaceForActivity(
            "RUNNING",
            listOf(PersonalRecordEntity(activityType = "RUNNING", distanceM = 1_000.0, durationMs = 300_000, workoutId = id, achievedAt = start)),
        )

        assertEquals(1, db.workoutDao().deleteById(id))

        assertNull(db.workoutDao().getWithSplits(id))
        assertTrue(db.locationPointDao().getForWorkout(id).isEmpty())
        assertTrue(db.personalRecordDao().observeAll().first().isEmpty())
    }

    @Test
    fun rangeQueryIsHalfOpenAndExcludesUnfinishedWorkouts() = runTest {
        val dao = db.workoutDao()
        dao.saveWorkoutWithDetails(workout(start), emptyList(), emptyList())
        dao.saveWorkoutWithDetails(workout(start.plusSeconds(86_400)), emptyList(), emptyList())
        dao.saveWorkoutWithDetails(workout(start.plusSeconds(3_600), status = "IN_PROGRESS"), emptyList(), emptyList())

        val day = dao.observeCompletedBetween(start, start.plusSeconds(86_400)).first()
        assertEquals(listOf(start), day.map { it.startTime })
    }

    @Test
    fun profileIsSingleRowUpsert() = runTest {
        val dao = db.userProfileDao()
        assertNull(dao.observe().first())
        dao.upsert(UserProfileEntity(displayName = "A", weightKg = null, heightCm = null, preferredUnits = "METRIC", voiceCoach = false, autoPause = true, splitDistanceM = 1_000.0))
        dao.upsert(UserProfileEntity(displayName = "B", weightKg = 70.0, heightCm = null, preferredUnits = "IMPERIAL", voiceCoach = false, autoPause = true, splitDistanceM = 1_609.344))
        assertEquals("B", dao.observe().first()!!.displayName)
    }
}
