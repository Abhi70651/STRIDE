package com.stride.fitness.domain.repository

import com.stride.fitness.domain.model.ActivityType
import com.stride.fitness.domain.model.AppSettings
import com.stride.fitness.domain.model.BackupMetadata
import com.stride.fitness.domain.model.LocationPoint
import com.stride.fitness.domain.model.PersonalRecord
import com.stride.fitness.domain.model.Split
import com.stride.fitness.domain.model.ThemePreference
import com.stride.fitness.domain.model.UserProfile
import com.stride.fitness.domain.model.Workout
import com.stride.fitness.domain.model.WorkoutDetail
import kotlinx.coroutines.flow.Flow
import java.time.Instant

interface WorkoutRepository {
    /** Completed workouts, newest first. */
    fun observeCompletedWorkouts(): Flow<List<Workout>>

    /** Completed workouts whose start time is in [[from], [until]), newest first. */
    fun observeCompletedWorkoutsBetween(from: Instant, until: Instant): Flow<List<Workout>>

    fun observeRecentWorkouts(limit: Int): Flow<List<Workout>>

    suspend fun getWorkoutDetail(id: Long): WorkoutDetail?

    /** Completed workouts of one type with their splits; used to (re)compute personal records. */
    suspend fun getCompletedWorkoutsWithSplits(activityType: ActivityType): List<WorkoutDetail>

    /**
     * Inserts or replaces a workout together with its splits and GPS points atomically.
     * @return the workout id.
     */
    suspend fun saveWorkout(workout: Workout, splits: List<Split>, points: List<LocationPoint>): Long

    /** @return true if a workout was deleted. */
    suspend fun deleteWorkout(id: Long): Boolean
}

/**
 * Persistence for a workout while it is being recorded. A workout row is created when tracking
 * starts (status IN_PROGRESS), GPS points are appended in batches, and completion turns the same
 * row into a COMPLETED workout, so a session can be recovered after the process dies and can
 * never be saved twice.
 */
interface TrackingRepository {
    /** Creates the IN_PROGRESS row for a new session. @return the workout id. */
    suspend fun createInProgressWorkout(activityType: ActivityType, startTime: Instant): Long

    suspend fun appendPoints(workoutId: Long, points: List<LocationPoint>)

    /** Stores a progress snapshot (status IN_PROGRESS or PAUSED). Ignored once the workout is completed. */
    suspend fun updateProgress(workout: Workout)

    /** The most recent workout that was never completed, if any. */
    suspend fun findUnfinishedWorkout(): Workout?

    /** Every stored point (raw and accepted) of a workout, in recording order. */
    suspend fun getPoints(workoutId: Long): List<LocationPoint>

    /** Accepted points only, in recording order (route drawing). */
    suspend fun getAcceptedPoints(workoutId: Long): List<LocationPoint>

    /**
     * Atomically marks the workout COMPLETED with its final metrics and replaces its splits.
     * @return false when the workout does not exist or was already completed (nothing changes).
     */
    suspend fun completeWorkout(workout: Workout, splits: List<Split>): Boolean

    /** Deletes an unfinished workout and its points. @return true if something was deleted. */
    suspend fun discardUnfinishedWorkout(workoutId: Long): Boolean
}

interface PersonalRecordRepository {
    fun observeRecords(): Flow<List<PersonalRecord>>

    /** Atomically replaces every record of [activityType] with [records]. */
    suspend fun replaceRecords(activityType: ActivityType, records: List<PersonalRecord>)
}

interface UserProfileRepository {
    /** Emits the stored profile, or defaults when the user has not saved one yet. */
    fun observeProfile(): Flow<UserProfile>

    suspend fun saveProfile(profile: UserProfile)
}

interface SettingsRepository {
    fun observeSettings(): Flow<AppSettings>

    suspend fun setTheme(theme: ThemePreference)

    /** `null` clears the goal. */
    suspend fun setWeeklyDistanceGoal(metres: Double?)

    suspend fun setLastActivityType(activityType: ActivityType)
}

interface BackupMetadataRepository {
    fun observeBackups(): Flow<List<BackupMetadata>>

    suspend fun recordBackup(metadata: BackupMetadata): Long
}
