package com.stride.fitness.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.stride.fitness.core.database.entity.BackupMetadataEntity
import com.stride.fitness.core.database.entity.LocationPointEntity
import com.stride.fitness.core.database.entity.PersonalRecordEntity
import com.stride.fitness.core.database.entity.UserProfileEntity
import kotlinx.coroutines.flow.Flow

/** GPS points. The tracking engine appends them in batches while a workout is recorded. */
@Dao
interface LocationPointDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(point: LocationPointEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(points: List<LocationPointEntity>)

    /** Recording order. Row ids are monotonic, unlike wall-clock timestamps. */
    @Query("SELECT * FROM location_points WHERE workoutId = :workoutId ORDER BY id ASC")
    suspend fun getForWorkoutInRecordingOrder(workoutId: Long): List<LocationPointEntity>

    @Query("SELECT * FROM location_points WHERE workoutId = :workoutId AND isAccepted = 1 ORDER BY id ASC")
    suspend fun getAcceptedInRecordingOrder(workoutId: Long): List<LocationPointEntity>

    @Query("SELECT * FROM location_points WHERE workoutId = :workoutId ORDER BY timestamp ASC")
    suspend fun getForWorkout(workoutId: Long): List<LocationPointEntity>

    @Query("SELECT * FROM location_points WHERE workoutId = :workoutId AND isAccepted = 1 ORDER BY timestamp ASC")
    suspend fun getAcceptedForWorkout(workoutId: Long): List<LocationPointEntity>
}

@Dao
abstract class PersonalRecordDao {
    @Query("SELECT * FROM personal_records ORDER BY activityType ASC, distanceM ASC")
    abstract fun observeAll(): Flow<List<PersonalRecordEntity>>

    @Query("DELETE FROM personal_records WHERE activityType = :activityType")
    protected abstract suspend fun deleteForActivity(activityType: String)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertAll(records: List<PersonalRecordEntity>)

    @Transaction
    open suspend fun replaceForActivity(activityType: String, records: List<PersonalRecordEntity>) {
        require(records.all { it.activityType == activityType }) { "Records must all be of type $activityType" }
        deleteForActivity(activityType)
        insertAll(records.map { it.copy(id = 0) })
    }
}

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = ${UserProfileEntity.SINGLETON_ID}")
    fun observe(): Flow<UserProfileEntity?>

    @Upsert
    suspend fun upsert(profile: UserProfileEntity)
}

@Dao
interface BackupMetadataDao {
    @Query("SELECT * FROM backup_metadata ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<BackupMetadataEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(metadata: BackupMetadataEntity): Long
}
