package com.stride.fitness.core.testing

import com.stride.fitness.domain.model.ActivityType
import com.stride.fitness.domain.model.AppSettings
import com.stride.fitness.domain.model.LocationPoint
import com.stride.fitness.domain.model.PersonalRecord
import com.stride.fitness.domain.model.Split
import com.stride.fitness.domain.model.ThemePreference
import com.stride.fitness.domain.model.UserProfile
import com.stride.fitness.domain.model.Workout
import com.stride.fitness.domain.model.WorkoutDetail
import com.stride.fitness.domain.model.WorkoutStatus
import com.stride.fitness.domain.repository.PersonalRecordRepository
import com.stride.fitness.domain.repository.SettingsRepository
import com.stride.fitness.domain.repository.TrackingRepository
import com.stride.fitness.domain.repository.UserProfileRepository
import com.stride.fitness.domain.repository.WorkoutRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.Instant

/** In-memory [WorkoutRepository] mirroring the Room implementation's ordering and filtering. */
class FakeWorkoutRepository : WorkoutRepository {
    private val details = MutableStateFlow<Map<Long, WorkoutDetail>>(emptyMap())
    private var nextId = 1L

    private val completedNewestFirst: Flow<List<Workout>> = details.map { map ->
        map.values.map { it.workout }
            .filter { it.status == WorkoutStatus.COMPLETED }
            .sortedByDescending { it.startTime }
    }

    override fun observeCompletedWorkouts(): Flow<List<Workout>> = completedNewestFirst

    override fun observeCompletedWorkoutsBetween(from: Instant, until: Instant): Flow<List<Workout>> =
        completedNewestFirst.map { list -> list.filter { !it.startTime.isBefore(from) && it.startTime.isBefore(until) } }

    override fun observeRecentWorkouts(limit: Int): Flow<List<Workout>> = completedNewestFirst.map { it.take(limit) }

    override suspend fun getWorkoutDetail(id: Long): WorkoutDetail? = details.value[id]

    override suspend fun getCompletedWorkoutsWithSplits(activityType: ActivityType): List<WorkoutDetail> =
        details.value.values.filter {
            it.workout.activityType == activityType && it.workout.status == WorkoutStatus.COMPLETED
        }

    override suspend fun saveWorkout(workout: Workout, splits: List<Split>, points: List<LocationPoint>): Long {
        val id = if (workout.id == 0L) nextId++ else workout.id
        val saved = WorkoutDetail(workout.copy(id = id), splits.map { it.copy(workoutId = id) })
        details.update { it + (id to saved) }
        return id
    }

    override suspend fun deleteWorkout(id: Long): Boolean {
        val existed = details.value.containsKey(id)
        details.update { it - id }
        return existed
    }
}

class FakePersonalRecordRepository : PersonalRecordRepository {
    val records = MutableStateFlow<List<PersonalRecord>>(emptyList())

    override fun observeRecords(): Flow<List<PersonalRecord>> = records

    override suspend fun replaceRecords(activityType: ActivityType, records: List<PersonalRecord>) {
        this.records.update { current -> current.filterNot { it.activityType == activityType } + records }
    }
}

class FakeUserProfileRepository(initial: UserProfile = UserProfile()) : UserProfileRepository {
    val profile = MutableStateFlow(initial)

    override fun observeProfile(): Flow<UserProfile> = profile

    override suspend fun saveProfile(profile: UserProfile) {
        this.profile.value = profile
    }
}

class FakeSettingsRepository(initial: AppSettings = AppSettings()) : SettingsRepository {
    val settings = MutableStateFlow(initial)

    override fun observeSettings(): Flow<AppSettings> = settings

    override suspend fun setTheme(theme: ThemePreference) = settings.update { it.copy(theme = theme) }

    override suspend fun setWeeklyDistanceGoal(metres: Double?) =
        settings.update { it.copy(weeklyDistanceGoalM = metres) }

    override suspend fun setLastActivityType(activityType: ActivityType) =
        settings.update { it.copy(lastActivityType = activityType) }
}

/**
 * In-memory [TrackingRepository] with the same rules as the Room implementation: completion
 * happens at most once, progress updates never touch a completed workout. Counts writes so
 * tests can check that GPS points are batched.
 */
class FakeTrackingRepository : TrackingRepository {
    val workouts = MutableStateFlow<Map<Long, Workout>>(emptyMap())
    val splits = mutableMapOf<Long, List<Split>>()
    val points = mutableMapOf<Long, MutableList<LocationPoint>>()
    var appendCalls = 0
        private set
    var completeCalls = 0
        private set
    var failWrites = false
    private var nextId = 1L

    override suspend fun createInProgressWorkout(activityType: ActivityType, startTime: Instant): Long {
        val id = nextId++
        workouts.update {
            it + (id to TestData.workout(startTime, distanceM = 0.0, durationMs = 0, activityType = activityType, status = WorkoutStatus.IN_PROGRESS, id = id).copy(endTime = null))
        }
        return id
    }

    override suspend fun appendPoints(workoutId: Long, points: List<LocationPoint>) {
        check(!failWrites) { "write failed" }
        appendCalls++
        this.points.getOrPut(workoutId) { mutableListOf() } += points.map { it.copy(workoutId = workoutId) }
    }

    override suspend fun updateProgress(workout: Workout) {
        check(!failWrites) { "write failed" }
        val stored = workouts.value[workout.id] ?: return
        if (stored.status == WorkoutStatus.COMPLETED) return
        workouts.update { it + (workout.id to workout) }
    }

    override suspend fun findUnfinishedWorkout(): Workout? =
        workouts.value.values.filter { it.status != WorkoutStatus.COMPLETED }.maxByOrNull { it.startTime }

    override suspend fun getPoints(workoutId: Long): List<LocationPoint> = points[workoutId].orEmpty().toList()

    override suspend fun getAcceptedPoints(workoutId: Long): List<LocationPoint> = getPoints(workoutId).filter { it.isAccepted }

    override suspend fun completeWorkout(workout: Workout, splits: List<Split>): Boolean {
        check(!failWrites) { "write failed" }
        completeCalls++
        val stored = workouts.value[workout.id] ?: return false
        if (stored.status == WorkoutStatus.COMPLETED) return false
        workouts.update { it + (workout.id to workout) }
        this.splits[workout.id] = splits
        return true
    }

    override suspend fun discardUnfinishedWorkout(workoutId: Long): Boolean {
        val stored = workouts.value[workoutId] ?: return false
        if (stored.status == WorkoutStatus.COMPLETED) return false
        workouts.update { it - workoutId }
        points.remove(workoutId)
        return true
    }
}
