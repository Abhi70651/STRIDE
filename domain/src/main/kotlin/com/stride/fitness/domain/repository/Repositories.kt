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
