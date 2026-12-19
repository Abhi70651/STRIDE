package com.stride.fitness.core.database.di

import android.content.Context
import androidx.room.Room
import com.stride.fitness.core.database.StrideDatabase
import com.stride.fitness.core.database.dao.BackupMetadataDao
import com.stride.fitness.core.database.dao.LocationPointDao
import com.stride.fitness.core.database.dao.PersonalRecordDao
import com.stride.fitness.core.database.dao.UserProfileDao
import com.stride.fitness.core.database.dao.WorkoutDao
import com.stride.fitness.core.database.migration.StrideMigrations
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): StrideDatabase =
        Room.databaseBuilder(context, StrideDatabase::class.java, StrideDatabase.NAME)
            .addMigrations(*StrideMigrations.ALL)
            .build()

    @Provides
    fun provideWorkoutDao(db: StrideDatabase): WorkoutDao = db.workoutDao()

    @Provides
    fun provideLocationPointDao(db: StrideDatabase): LocationPointDao = db.locationPointDao()

    @Provides
    fun providePersonalRecordDao(db: StrideDatabase): PersonalRecordDao = db.personalRecordDao()

    @Provides
    fun provideUserProfileDao(db: StrideDatabase): UserProfileDao = db.userProfileDao()

    @Provides
    fun provideBackupMetadataDao(db: StrideDatabase): BackupMetadataDao = db.backupMetadataDao()
}
