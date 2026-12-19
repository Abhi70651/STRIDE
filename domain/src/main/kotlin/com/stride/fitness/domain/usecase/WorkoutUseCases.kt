package com.stride.fitness.domain.usecase

import com.stride.fitness.domain.model.LocationPoint
import com.stride.fitness.domain.model.Split
import com.stride.fitness.domain.model.Workout
import com.stride.fitness.domain.model.WorkoutDetail
import com.stride.fitness.domain.model.WorkoutStatus
import com.stride.fitness.domain.repository.WorkoutRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Thrown (wrapped in [Result.failure]) when a workout fails validation before saving. */
class InvalidWorkoutException(message: String) : IllegalArgumentException(message)

fun interface SaveWorkoutUseCase {
    suspend operator fun invoke(workout: Workout, splits: List<Split>, points: List<LocationPoint>): Result<Long>
}

fun interface GetWorkoutHistoryUseCase {
    operator fun invoke(): Flow<List<Workout>>
}

fun interface GetRecentWorkoutsUseCase {
    operator fun invoke(limit: Int): Flow<List<Workout>>
}

fun interface GetWorkoutByIdUseCase {
    suspend operator fun invoke(id: Long): WorkoutDetail?
}

fun interface DeleteWorkoutUseCase {
    /** Fails with [NoSuchElementException] when the workout does not exist. */
    suspend operator fun invoke(id: Long): Result<Unit>
}

class SaveWorkoutUseCaseImpl @Inject constructor(
    private val workoutRepository: WorkoutRepository,
    private val recalculatePersonalRecords: RecalculatePersonalRecords,
) : SaveWorkoutUseCase {

    override suspend fun invoke(workout: Workout, splits: List<Split>, points: List<LocationPoint>): Result<Long> =
        runSuspendCatching {
            validate(workout, splits)
            val id = workoutRepository.saveWorkout(workout, splits, points)
            if (workout.status == WorkoutStatus.COMPLETED) {
                recalculatePersonalRecords(workout.activityType)
            }
            id
        }

    private fun validate(workout: Workout, splits: List<Split>) {
        fun check(condition: Boolean, message: String) {
            if (!condition) throw InvalidWorkoutException(message)
        }
        check(workout.distanceM.isFinite() && workout.distanceM >= 0, "Distance must be a non-negative number")
        check(workout.durationMs >= 0, "Duration must not be negative")
        check(workout.movingTimeMs in 0..workout.durationMs, "Moving time must be between 0 and the total duration")
        check(workout.endTime == null || !workout.endTime.isBefore(workout.startTime), "Workout ends before it starts")
        check(workout.status != WorkoutStatus.COMPLETED || workout.endTime != null, "A completed workout needs an end time")
        check(splits.map { it.splitNumber }.toSet().size == splits.size, "Split numbers must be unique")
    }
}

class GetWorkoutHistoryUseCaseImpl @Inject constructor(
    private val workoutRepository: WorkoutRepository,
) : GetWorkoutHistoryUseCase {
    override fun invoke(): Flow<List<Workout>> = workoutRepository.observeCompletedWorkouts()
}

class GetRecentWorkoutsUseCaseImpl @Inject constructor(
    private val workoutRepository: WorkoutRepository,
) : GetRecentWorkoutsUseCase {
    override fun invoke(limit: Int): Flow<List<Workout>> {
        require(limit > 0) { "limit must be positive" }
        return workoutRepository.observeRecentWorkouts(limit)
    }
}

class GetWorkoutByIdUseCaseImpl @Inject constructor(
    private val workoutRepository: WorkoutRepository,
) : GetWorkoutByIdUseCase {
    override suspend fun invoke(id: Long): WorkoutDetail? = workoutRepository.getWorkoutDetail(id)
}

class DeleteWorkoutUseCaseImpl @Inject constructor(
    private val workoutRepository: WorkoutRepository,
    private val recalculatePersonalRecords: RecalculatePersonalRecords,
) : DeleteWorkoutUseCase {
    override suspend fun invoke(id: Long): Result<Unit> = runSuspendCatching {
        val existing = workoutRepository.getWorkoutDetail(id)
            ?: throw NoSuchElementException("Workout $id does not exist")
        workoutRepository.deleteWorkout(id)
        // A deleted workout may have held a record; rebuild records from what remains.
        recalculatePersonalRecords(existing.workout.activityType)
    }
}

/** Like [runCatching] but never swallows coroutine cancellation. */
internal inline fun <T> runSuspendCatching(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}
