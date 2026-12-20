package com.stride.fitness.data.di

import com.stride.fitness.core.common.coroutines.ApplicationScope
import com.stride.fitness.core.common.coroutines.Dispatcher
import com.stride.fitness.core.common.coroutines.StrideDispatchers
import com.stride.fitness.data.repository.DataStoreSettingsRepository
import com.stride.fitness.data.repository.OfflineBackupMetadataRepository
import com.stride.fitness.data.repository.OfflinePersonalRecordRepository
import com.stride.fitness.data.repository.OfflineUserProfileRepository
import com.stride.fitness.data.repository.OfflineTrackingRepository
import com.stride.fitness.data.repository.OfflineWorkoutRepository
import com.stride.fitness.domain.repository.BackupMetadataRepository
import com.stride.fitness.domain.repository.PersonalRecordRepository
import com.stride.fitness.domain.repository.SettingsRepository
import com.stride.fitness.domain.repository.TrackingRepository
import com.stride.fitness.domain.repository.UserProfileRepository
import com.stride.fitness.domain.repository.WorkoutRepository
import com.stride.fitness.domain.usecase.DeleteWorkoutUseCase
import com.stride.fitness.domain.usecase.DeleteWorkoutUseCaseImpl
import com.stride.fitness.domain.usecase.GetDailyActivityUseCase
import com.stride.fitness.domain.usecase.GetDailyActivityUseCaseImpl
import com.stride.fitness.domain.usecase.GetMonthlyStatisticsUseCase
import com.stride.fitness.domain.usecase.GetMonthlyStatisticsUseCaseImpl
import com.stride.fitness.domain.usecase.GetPersonalRecordsUseCase
import com.stride.fitness.domain.usecase.GetPersonalRecordsUseCaseImpl
import com.stride.fitness.domain.usecase.GetRecentWorkoutsUseCase
import com.stride.fitness.domain.usecase.GetRecentWorkoutsUseCaseImpl
import com.stride.fitness.domain.usecase.GetWeeklyDistanceTrendUseCase
import com.stride.fitness.domain.usecase.GetWeeklyDistanceTrendUseCaseImpl
import com.stride.fitness.domain.usecase.GetWeeklyStatisticsUseCase
import com.stride.fitness.domain.usecase.GetWeeklyStatisticsUseCaseImpl
import com.stride.fitness.domain.usecase.GetWorkoutByIdUseCase
import com.stride.fitness.domain.usecase.GetWorkoutByIdUseCaseImpl
import com.stride.fitness.domain.usecase.GetWorkoutHistoryUseCase
import com.stride.fitness.domain.usecase.GetWorkoutHistoryUseCaseImpl
import com.stride.fitness.domain.usecase.SaveWorkoutUseCase
import com.stride.fitness.domain.usecase.SaveWorkoutUseCaseImpl
import com.stride.fitness.domain.usecase.UpdateUserProfileUseCase
import com.stride.fitness.domain.usecase.UpdateUserProfileUseCaseImpl
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class RepositoryModule {
    @Binds abstract fun workoutRepository(impl: OfflineWorkoutRepository): WorkoutRepository
    @Binds abstract fun personalRecordRepository(impl: OfflinePersonalRecordRepository): PersonalRecordRepository
    @Binds abstract fun userProfileRepository(impl: OfflineUserProfileRepository): UserProfileRepository
    @Binds abstract fun backupMetadataRepository(impl: OfflineBackupMetadataRepository): BackupMetadataRepository
    @Binds abstract fun settingsRepository(impl: DataStoreSettingsRepository): SettingsRepository
    @Binds abstract fun trackingRepository(impl: OfflineTrackingRepository): TrackingRepository
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class UseCaseModule {
    @Binds abstract fun saveWorkout(impl: SaveWorkoutUseCaseImpl): SaveWorkoutUseCase
    @Binds abstract fun getWorkoutHistory(impl: GetWorkoutHistoryUseCaseImpl): GetWorkoutHistoryUseCase
    @Binds abstract fun getRecentWorkouts(impl: GetRecentWorkoutsUseCaseImpl): GetRecentWorkoutsUseCase
    @Binds abstract fun getWorkoutById(impl: GetWorkoutByIdUseCaseImpl): GetWorkoutByIdUseCase
    @Binds abstract fun deleteWorkout(impl: DeleteWorkoutUseCaseImpl): DeleteWorkoutUseCase
    @Binds abstract fun getWeeklyStatistics(impl: GetWeeklyStatisticsUseCaseImpl): GetWeeklyStatisticsUseCase
    @Binds abstract fun getMonthlyStatistics(impl: GetMonthlyStatisticsUseCaseImpl): GetMonthlyStatisticsUseCase
    @Binds abstract fun getPersonalRecords(impl: GetPersonalRecordsUseCaseImpl): GetPersonalRecordsUseCase
    @Binds abstract fun getDailyActivity(impl: GetDailyActivityUseCaseImpl): GetDailyActivityUseCase
    @Binds abstract fun getWeeklyDistanceTrend(impl: GetWeeklyDistanceTrendUseCaseImpl): GetWeeklyDistanceTrendUseCase
    @Binds abstract fun updateUserProfile(impl: UpdateUserProfileUseCaseImpl): UpdateUserProfileUseCase
}

@Module
@InstallIn(SingletonComponent::class)
internal object CoroutinesModule {
    @Provides
    @Dispatcher(StrideDispatchers.IO)
    fun ioDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @Dispatcher(StrideDispatchers.Default)
    fun defaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

    @Provides
    @Singleton
    @ApplicationScope
    fun applicationScope(@Dispatcher(StrideDispatchers.Default) dispatcher: CoroutineDispatcher): CoroutineScope =
        CoroutineScope(SupervisorJob() + dispatcher)
}

@Module
@InstallIn(SingletonComponent::class)
internal object TimeModule {
    /** System clock in the device zone; injected so date logic is testable with a fixed clock. */
    @Provides
    fun clock(): Clock = Clock.systemDefaultZone()
}
