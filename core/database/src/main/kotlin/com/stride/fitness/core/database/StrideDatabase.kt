package com.stride.fitness.core.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.stride.fitness.core.database.converter.Converters
import com.stride.fitness.core.database.dao.BackupMetadataDao
import com.stride.fitness.core.database.dao.LocationPointDao
import com.stride.fitness.core.database.dao.PersonalRecordDao
import com.stride.fitness.core.database.dao.UserProfileDao
import com.stride.fitness.core.database.dao.WorkoutDao
import com.stride.fitness.core.database.entity.BackupMetadataEntity
import com.stride.fitness.core.database.entity.LocationPointEntity
import com.stride.fitness.core.database.entity.PersonalRecordEntity
import com.stride.fitness.core.database.entity.SplitEntity
import com.stride.fitness.core.database.entity.UserProfileEntity
import com.stride.fitness.core.database.entity.WorkoutEntity

@Database(
    entities = [
        WorkoutEntity::class,
        LocationPointEntity::class,
        SplitEntity::class,
        UserProfileEntity::class,
        PersonalRecordEntity::class,
        BackupMetadataEntity::class,
    ],
    version = StrideDatabase.VERSION,
    exportSchema = true,
    autoMigrations = [
        // v2: location_points gains segment, activeElapsedMs and rejectReason (purely additive).
        AutoMigration(from = 1, to = 2),
    ],
)
@TypeConverters(Converters::class)
abstract class StrideDatabase : RoomDatabase() {
    abstract fun workoutDao(): WorkoutDao
    abstract fun locationPointDao(): LocationPointDao
    abstract fun personalRecordDao(): PersonalRecordDao
    abstract fun userProfileDao(): UserProfileDao
    abstract fun backupMetadataDao(): BackupMetadataDao

    companion object {
        const val NAME = "stride.db"
        const val VERSION = 2
    }
}
