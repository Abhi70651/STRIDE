package com.stride.fitness.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

/*
 * Room entities. Enum-like columns are stored as their stable string names (e.g. "RUNNING")
 * so that reordering enum constants can never corrupt stored data; the :data layer maps them
 * to domain enums. Instants are stored as epoch milliseconds via [com.stride.fitness.core.database.converter.Converters].
 */

@Entity(
    tableName = "workouts",
    indices = [Index("startTime"), Index("status")],
)
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val activityType: String,
    val startTime: Instant,
    val endTime: Instant?,
    val durationMs: Long,
    val movingTimeMs: Long,
    val distanceM: Double,
    val avgPaceSecKm: Double?,
    val bestPaceSecKm: Double?,
    val avgSpeedMps: Double,
    val maxSpeedMps: Double,
    val elevationGainM: Double,
    val caloriesKcal: Double?,
    val status: String,
    val notes: String?,
    val createdAt: Instant,
)

@Entity(
    tableName = "location_points",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["workoutId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["workoutId", "timestamp"])],
)
data class LocationPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val latitude: Double,
    val longitude: Double,
    val altitudeM: Double?,
    val accuracyM: Float?,
    val speedMps: Float?,
    val bearingDeg: Float?,
    val timestamp: Instant,
    @ColumnInfo(defaultValue = "1") val isAccepted: Boolean,
    // Added in schema version 2 (additive auto-migration).
    @ColumnInfo(defaultValue = "0") val segment: Int = 0,
    val activeElapsedMs: Long? = null,
    val rejectReason: String? = null,
)

@Entity(
    tableName = "splits",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["workoutId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["workoutId", "splitNumber"], unique = true)],
)
data class SplitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val splitNumber: Int,
    val distanceM: Double,
    val durationMs: Long,
    val paceSecKm: Double?,
    val elevationGainM: Double,
)

/** Single-row table: the app has exactly one local profile with id [SINGLETON_ID]. */
@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val displayName: String,
    val weightKg: Double?,
    val heightCm: Double?,
    val preferredUnits: String,
    val voiceCoach: Boolean,
    val autoPause: Boolean,
    val splitDistanceM: Double,
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}

@Entity(
    tableName = "personal_records",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["workoutId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["activityType", "distanceM"], unique = true),
        Index("workoutId"),
    ],
)
data class PersonalRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val activityType: String,
    val distanceM: Double,
    val durationMs: Long,
    val workoutId: Long,
    val achievedAt: Instant,
)

@Entity(
    tableName = "backup_metadata",
    indices = [Index(value = ["backupId"], unique = true)],
)
data class BackupMetadataEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val backupId: String,
    val createdAt: Instant,
    val backupType: String,
    val fileName: String,
    val checksum: String,
    val encrypted: Boolean,
    val remoteFileId: String?,
)
