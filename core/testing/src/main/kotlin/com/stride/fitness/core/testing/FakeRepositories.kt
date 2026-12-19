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
