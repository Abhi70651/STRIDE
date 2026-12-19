package com.stride.fitness.data.repository

import com.stride.fitness.core.database.dao.BackupMetadataDao
import com.stride.fitness.core.database.dao.PersonalRecordDao
import com.stride.fitness.core.database.dao.UserProfileDao
import com.stride.fitness.core.database.dao.WorkoutDao
import com.stride.fitness.core.datastore.StridePreferencesDataSource
import com.stride.fitness.data.mapper.parseEnumOrNull
import com.stride.fitness.data.mapper.toDomain
import com.stride.fitness.data.mapper.toEntity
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
import com.stride.fitness.domain.repository.BackupMetadataRepository
import com.stride.fitness.domain.repository.PersonalRecordRepository
import com.stride.fitness.domain.repository.SettingsRepository
import com.stride.fitness.domain.repository.UserProfileRepository
import com.stride.fitness.domain.repository.WorkoutRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject

/*
 * Offline-first repositories: the on-device Room database and DataStore are the single source
 * of truth. A future backup/sync layer will read from these, never bypass them.
 */

internal class OfflineWorkoutRepository @Inject constructor(
    private val workoutDao: WorkoutDao,
) : WorkoutRepository {

    override fun observeCompletedWorkouts(): Flow<List<Workout>> =
        workoutDao.observeCompleted().map { list -> list.map { it.toDomain() } }

    override fun observeCompletedWorkoutsBetween(from: Instant, until: Instant): Flow<List<Workout>> =
        workoutDao.observeCompletedBetween(from, until).map { list -> list.map { it.toDomain() } }

    override fun observeRecentWorkouts(limit: Int): Flow<List<Workout>> =
        workoutDao.observeRecentCompleted(limit).map { list -> list.map { it.toDomain() } }

    override suspend fun getWorkoutDetail(id: Long): WorkoutDetail? = workoutDao.getWithSplits(id)?.toDomain()

    override suspend fun getCompletedWorkoutsWithSplits(activityType: ActivityType): List<WorkoutDetail> =
        workoutDao.getCompletedWithSplits(activityType.name).map { it.toDomain() }

    override suspend fun saveWorkout(workout: Workout, splits: List<Split>, points: List<LocationPoint>): Long =
        workoutDao.saveWorkoutWithDetails(
            workout = workout.toEntity(),
            splits = splits.map { it.toEntity(workout.id) },
            points = points.map { it.toEntity(workout.id) },
        )

    override suspend fun deleteWorkout(id: Long): Boolean = workoutDao.deleteById(id) > 0
}

internal class OfflinePersonalRecordRepository @Inject constructor(
    private val dao: PersonalRecordDao,
) : PersonalRecordRepository {

    override fun observeRecords(): Flow<List<PersonalRecord>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun replaceRecords(activityType: ActivityType, records: List<PersonalRecord>) =
        dao.replaceForActivity(activityType.name, records.map { it.toEntity() })
}

internal class OfflineUserProfileRepository @Inject constructor(
    private val dao: UserProfileDao,
) : UserProfileRepository {

    /** No row yet means the user has not edited their profile: expose defaults, store nothing. */
    override fun observeProfile(): Flow<UserProfile> = dao.observe().map { it?.toDomain() ?: UserProfile() }

    override suspend fun saveProfile(profile: UserProfile) = dao.upsert(profile.toEntity())
}

internal class OfflineBackupMetadataRepository @Inject constructor(
    private val dao: BackupMetadataDao,
) : BackupMetadataRepository {

    override fun observeBackups(): Flow<List<BackupMetadata>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun recordBackup(metadata: BackupMetadata): Long = dao.insert(metadata.toEntity())
}

internal class DataStoreSettingsRepository @Inject constructor(
    private val dataSource: StridePreferencesDataSource,
) : SettingsRepository {

    override fun observeSettings(): Flow<AppSettings> = dataSource.preferences.map { stored ->
        val defaults = AppSettings()
        AppSettings(
            theme = parseEnumOrNull<ThemePreference>(stored.themeName) ?: defaults.theme,
            weeklyDistanceGoalM = stored.weeklyDistanceGoalM?.takeIf { it.isFinite() && it > 0 },
            lastActivityType = parseEnumOrNull<ActivityType>(stored.lastActivityTypeName) ?: defaults.lastActivityType,
        )
    }

    override suspend fun setTheme(theme: ThemePreference) = dataSource.setThemeName(theme.name)

    override suspend fun setWeeklyDistanceGoal(metres: Double?) {
        require(metres == null || (metres.isFinite() && metres > 0)) { "Goal must be a positive distance" }
        dataSource.setWeeklyDistanceGoal(metres)
    }

    override suspend fun setLastActivityType(activityType: ActivityType) =
        dataSource.setLastActivityTypeName(activityType.name)
}
