package com.stride.fitness.domain.model

import com.stride.fitness.core.common.units.UnitSystem
import java.time.Instant

/**
 * The single local user profile. There is no account: this lives only on the device.
 * Body measurements are optional and only used for calorie estimates.
 */
data class UserProfile(
    val displayName: String = "",
    val weightKg: Double? = null,
    val heightCm: Double? = null,
    val preferredUnits: UnitSystem = UnitSystem.METRIC,
    val voiceCoach: Boolean = false,
    val autoPause: Boolean = true,
    val splitDistanceM: Double = DEFAULT_SPLIT_DISTANCE_M,
) {
    companion object {
        const val DEFAULT_SPLIT_DISTANCE_M = 1_000.0
        val WEIGHT_RANGE_KG = 20.0..400.0
        val HEIGHT_RANGE_CM = 80.0..250.0
        const val MAX_NAME_LENGTH = 40
    }
}

enum class ThemePreference {
    SYSTEM,
    LIGHT,
    DARK,
}

/** App-level preferences that are not part of the user's profile. */
data class AppSettings(
    val theme: ThemePreference = ThemePreference.SYSTEM,
    /** Weekly distance target in metres; `null` until the user sets one. */
    val weeklyDistanceGoalM: Double? = null,
    val lastActivityType: ActivityType = ActivityType.RUNNING,
)

/** Fastest time over a standard distance for one activity type. */
data class PersonalRecord(
    val id: Long = 0,
    val activityType: ActivityType,
    val distanceM: Double,
    val durationMs: Long,
    val workoutId: Long,
    val achievedAt: Instant,
)

enum class BackupType {
    MANUAL,
    AUTOMATIC,
}

/** Bookkeeping for a backup file; the backup feature itself arrives in a later phase. */
data class BackupMetadata(
    val id: Long = 0,
    val backupId: String,
    val createdAt: Instant,
    val backupType: BackupType,
    val fileName: String,
    val checksum: String,
    val encrypted: Boolean,
    val remoteFileId: String?,
)
