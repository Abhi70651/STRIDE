package com.stride.fitness.domain.usecase

import com.stride.fitness.domain.calculation.DateRange
import com.stride.fitness.domain.calculation.PersonalRecordCalculator
import com.stride.fitness.domain.calculation.StatisticsCalculator
import com.stride.fitness.domain.model.ActivityType
import com.stride.fitness.domain.model.DailyActivity
import com.stride.fitness.domain.model.PeriodStatistics
import com.stride.fitness.domain.model.PersonalRecord
import com.stride.fitness.domain.model.WeeklyDistance
import com.stride.fitness.domain.repository.PersonalRecordRepository
import com.stride.fitness.domain.repository.WorkoutRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

fun interface GetWeeklyStatisticsUseCase {
    /** Statistics for the current week (Monday–Sunday) in the device time zone. */
    operator fun invoke(): Flow<PeriodStatistics>
}

fun interface GetMonthlyStatisticsUseCase {
    /** Statistics for the current calendar month in the device time zone. */
    operator fun invoke(): Flow<PeriodStatistics>
}

fun interface GetPersonalRecordsUseCase {
    operator fun invoke(): Flow<List<PersonalRecord>>
}

fun interface GetDailyActivityUseCase {
    operator fun invoke(range: DateRange): Flow<List<DailyActivity>>
}

fun interface GetWeeklyDistanceTrendUseCase {
    /** Distance per week for the last [weeks] weeks including the current one, oldest first. */
    operator fun invoke(weeks: Int): Flow<List<WeeklyDistance>>
}

class GetWeeklyStatisticsUseCaseImpl @Inject constructor(
    private val workoutRepository: WorkoutRepository,
    private val clock: Clock,
) : GetWeeklyStatisticsUseCase {
    override fun invoke(): Flow<PeriodStatistics> =
        observePeriod(workoutRepository, clock, StatisticsCalculator.weekContaining(LocalDate.now(clock)))
}

class GetMonthlyStatisticsUseCaseImpl @Inject constructor(
    private val workoutRepository: WorkoutRepository,
    private val clock: Clock,
) : GetMonthlyStatisticsUseCase {
    override fun invoke(): Flow<PeriodStatistics> =
        observePeriod(workoutRepository, clock, StatisticsCalculator.monthContaining(LocalDate.now(clock)))
}

private fun observePeriod(repository: WorkoutRepository, clock: Clock, range: DateRange): Flow<PeriodStatistics> {
    val (from, until) = range.toInstants(clock.zone)
    return repository.observeCompletedWorkoutsBetween(from, until)
        .map { StatisticsCalculator.summarize(it, range) }
}

class GetPersonalRecordsUseCaseImpl @Inject constructor(
    private val personalRecordRepository: PersonalRecordRepository,
) : GetPersonalRecordsUseCase {
    override fun invoke(): Flow<List<PersonalRecord>> = personalRecordRepository.observeRecords()
}

class GetDailyActivityUseCaseImpl @Inject constructor(
    private val workoutRepository: WorkoutRepository,
    private val clock: Clock,
) : GetDailyActivityUseCase {
    override fun invoke(range: DateRange): Flow<List<DailyActivity>> {
        val (from, until) = range.toInstants(clock.zone)
        return workoutRepository.observeCompletedWorkoutsBetween(from, until)
            .map { StatisticsCalculator.dailyActivity(it, range, clock.zone) }
    }
}

class GetWeeklyDistanceTrendUseCaseImpl @Inject constructor(
    private val getDailyActivity: GetDailyActivityUseCase,
    private val clock: Clock,
) : GetWeeklyDistanceTrendUseCase {
    override fun invoke(weeks: Int): Flow<List<WeeklyDistance>> {
        require(weeks > 0) { "weeks must be positive" }
        val currentWeek = StatisticsCalculator.weekContaining(LocalDate.now(clock))
        val range = DateRange(currentWeek.start.minusWeeks(weeks - 1L), currentWeek.endInclusive)
        return getDailyActivity(range).map(StatisticsCalculator::weeklyDistances)
    }
}

/** Rebuilds personal records for one activity type from all of its completed workouts. */
class RecalculatePersonalRecords @Inject constructor(
    private val workoutRepository: WorkoutRepository,
    private val personalRecordRepository: PersonalRecordRepository,
) {
    suspend operator fun invoke(activityType: ActivityType) {
        val workouts = workoutRepository.getCompletedWorkoutsWithSplits(activityType)
        val records = PersonalRecordCalculator.bestEfforts(activityType, workouts)
        personalRecordRepository.replaceRecords(activityType, records)
    }
}
