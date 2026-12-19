package com.stride.fitness.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.stride.fitness.core.database.entity.LocationPointEntity
import com.stride.fitness.core.database.entity.SplitEntity
import com.stride.fitness.core.database.entity.WorkoutEntity
import com.stride.fitness.core.database.entity.WorkoutWithSplits
import kotlinx.coroutines.flow.Flow
import java.time.Instant

@Dao
abstract class WorkoutDao {

    @Query("SELECT * FROM workouts WHERE status = 'COMPLETED' ORDER BY startTime DESC")
    abstract fun observeCompleted(): Flow<List<WorkoutEntity>>

    /** [from] inclusive, [until] exclusive. */
    @Query(
        """
        SELECT * FROM workouts
        WHERE status = 'COMPLETED' AND startTime >= :from AND startTime < :until
        ORDER BY startTime DESC
        """,
    )
    abstract fun observeCompletedBetween(from: Instant, until: Instant): Flow<List<WorkoutEntity>>

    @Query("SELECT * FROM workouts WHERE status = 'COMPLETED' ORDER BY startTime DESC LIMIT :limit")
    abstract fun observeRecentCompleted(limit: Int): Flow<List<WorkoutEntity>>

    @Transaction
    @Query("SELECT * FROM workouts WHERE id = :id")
    abstract suspend fun getWithSplits(id: Long): WorkoutWithSplits?

    @Transaction
    @Query("SELECT * FROM workouts WHERE status = 'COMPLETED' AND activityType = :activityType")
    abstract suspend fun getCompletedWithSplits(activityType: String): List<WorkoutWithSplits>

    @Query("DELETE FROM workouts WHERE id = :id")
    abstract suspend fun deleteById(id: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertWorkout(workout: WorkoutEntity): Long

    @Update
    protected abstract suspend fun updateWorkout(workout: WorkoutEntity): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertSplits(splits: List<SplitEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertPoints(points: List<LocationPointEntity>)

    @Query("DELETE FROM splits WHERE workoutId = :workoutId")
    protected abstract suspend fun deleteSplits(workoutId: Long)

    @Query("DELETE FROM location_points WHERE workoutId = :workoutId")
    protected abstract suspend fun deletePoints(workoutId: Long)

    /**
     * Inserts a new workout (id == 0) or replaces an existing one, together with its splits and
     * points, in a single transaction. Children are rewritten so the stored set always matches
     * what was passed in. Updating an id that does not exist fails instead of silently inserting.
     */
    @Transaction
    open suspend fun saveWorkoutWithDetails(
        workout: WorkoutEntity,
        splits: List<SplitEntity>,
        points: List<LocationPointEntity>,
    ): Long {
        val id = if (workout.id == 0L) {
            insertWorkout(workout)
        } else {
            check(updateWorkout(workout) == 1) { "Workout ${workout.id} does not exist" }
            deleteSplits(workout.id)
            deletePoints(workout.id)
            workout.id
        }
        insertSplits(splits.map { it.copy(id = 0, workoutId = id) })
        insertPoints(points.map { it.copy(id = 0, workoutId = id) })
        return id
    }
}
