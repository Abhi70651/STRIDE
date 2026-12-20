package com.stride.fitness.data.mapper

import com.stride.fitness.core.common.units.UnitSystem
import com.stride.fitness.core.database.entity.BackupMetadataEntity
import com.stride.fitness.core.database.entity.LocationPointEntity
import com.stride.fitness.core.database.entity.PersonalRecordEntity
import com.stride.fitness.core.database.entity.SplitEntity
import com.stride.fitness.core.database.entity.UserProfileEntity
import com.stride.fitness.core.database.entity.WorkoutEntity
import com.stride.fitness.core.database.entity.WorkoutWithSplits
import com.stride.fitness.domain.model.ActivityType
import com.stride.fitness.domain.model.BackupMetadata
import com.stride.fitness.domain.model.BackupType
import com.stride.fitness.domain.model.GpsRejectReason
import com.stride.fitness.domain.model.LocationPoint
import com.stride.fitness.domain.model.PersonalRecord
import com.stride.fitness.domain.model.Split
import com.stride.fitness.domain.model.UserProfile
import com.stride.fitness.domain.model.Workout
import com.stride.fitness.domain.model.WorkoutDetail
import com.stride.fitness.domain.model.WorkoutStatus

/** Thrown when a stored value cannot be mapped to a domain type (indicates data corruption). */
class StoredDataException(message: String) : IllegalStateException(message)

/** Strict enum lookup: unknown stored names are reported, never silently replaced. */
internal inline fun <reified E : Enum<E>> parseStoredEnum(value: String, column: String): E =
    enumValues<E>().firstOrNull { it.name == value }
        ?: throw StoredDataException("Unknown value '$value' in column '$column'")

/** Lenient lookup for preferences, where a default is a safe fallback. */
internal inline fun <reified E : Enum<E>> parseEnumOrNull(value: String?): E? =
    value?.let { name -> enumValues<E>().firstOrNull { it.name == name } }

fun WorkoutEntity.toDomain() = Workout(
    id = id,
    activityType = parseStoredEnum<ActivityType>(activityType, "workouts.activityType"),
    startTime = startTime,
    endTime = endTime,
    durationMs = durationMs,
    movingTimeMs = movingTimeMs,
    distanceM = distanceM,
    avgPaceSecKm = avgPaceSecKm,
    bestPaceSecKm = bestPaceSecKm,
    avgSpeedMps = avgSpeedMps,
    maxSpeedMps = maxSpeedMps,
    elevationGainM = elevationGainM,
    caloriesKcal = caloriesKcal,
    status = parseStoredEnum<WorkoutStatus>(status, "workouts.status"),
    notes = notes,
    createdAt = createdAt,
)

fun Workout.toEntity() = WorkoutEntity(
    id = id,
    activityType = activityType.name,
    startTime = startTime,
    endTime = endTime,
    durationMs = durationMs,
    movingTimeMs = movingTimeMs,
    distanceM = distanceM,
    avgPaceSecKm = avgPaceSecKm,
    bestPaceSecKm = bestPaceSecKm,
    avgSpeedMps = avgSpeedMps,
    maxSpeedMps = maxSpeedMps,
    elevationGainM = elevationGainM,
    caloriesKcal = caloriesKcal,
    status = status.name,
    notes = notes,
    createdAt = createdAt,
)

fun SplitEntity.toDomain() = Split(
    id = id,
    workoutId = workoutId,
    splitNumber = splitNumber,
    distanceM = distanceM,
    durationMs = durationMs,
    paceSecKm = paceSecKm,
    elevationGainM = elevationGainM,
)

fun Split.toEntity(workoutId: Long) = SplitEntity(
    id = id,
    workoutId = workoutId,
    splitNumber = splitNumber,
    distanceM = distanceM,
    durationMs = durationMs,
    paceSecKm = paceSecKm,
    elevationGainM = elevationGainM,
)

fun WorkoutWithSplits.toDomain() = WorkoutDetail(
    workout = workout.toDomain(),
    splits = splits.map { it.toDomain() }.sortedBy { it.splitNumber },
)

fun LocationPointEntity.toDomain() = LocationPoint(
    id = id,
    workoutId = workoutId,
    latitude = latitude,
    longitude = longitude,
    altitudeM = altitudeM,
    accuracyM = accuracyM,
    speedMps = speedMps,
    bearingDeg = bearingDeg,
    timestamp = timestamp,
    isAccepted = isAccepted,
    segment = segment,
    activeElapsedMs = activeElapsedMs,
    rejectReason = rejectReason?.let { parseStoredEnum<GpsRejectReason>(it, "location_points.rejectReason") },
)

fun LocationPoint.toEntity(workoutId: Long) = LocationPointEntity(
    id = id,
    workoutId = workoutId,
    latitude = latitude,
    longitude = longitude,
    altitudeM = altitudeM,
    accuracyM = accuracyM,
    speedMps = speedMps,
    bearingDeg = bearingDeg,
    timestamp = timestamp,
    isAccepted = isAccepted,
    segment = segment,
    activeElapsedMs = activeElapsedMs,
    rejectReason = rejectReason?.name,
)

fun UserProfileEntity.toDomain() = UserProfile(
    displayName = displayName,
    weightKg = weightKg,
    heightCm = heightCm,
    preferredUnits = parseStoredEnum<UnitSystem>(preferredUnits, "user_profile.preferredUnits"),
    voiceCoach = voiceCoach,
    autoPause = autoPause,
    splitDistanceM = splitDistanceM,
)

fun UserProfile.toEntity() = UserProfileEntity(
    displayName = displayName,
    weightKg = weightKg,
    heightCm = heightCm,
    preferredUnits = preferredUnits.name,
    voiceCoach = voiceCoach,
    autoPause = autoPause,
    splitDistanceM = splitDistanceM,
)

fun PersonalRecordEntity.toDomain() = PersonalRecord(
    id = id,
    activityType = parseStoredEnum<ActivityType>(activityType, "personal_records.activityType"),
    distanceM = distanceM,
    durationMs = durationMs,
    workoutId = workoutId,
    achievedAt = achievedAt,
)

fun PersonalRecord.toEntity() = PersonalRecordEntity(
    id = id,
    activityType = activityType.name,
    distanceM = distanceM,
    durationMs = durationMs,
    workoutId = workoutId,
    achievedAt = achievedAt,
)

fun BackupMetadataEntity.toDomain() = BackupMetadata(
    id = id,
    backupId = backupId,
    createdAt = createdAt,
    backupType = parseStoredEnum<BackupType>(backupType, "backup_metadata.backupType"),
    fileName = fileName,
    checksum = checksum,
    encrypted = encrypted,
    remoteFileId = remoteFileId,
)

fun BackupMetadata.toEntity() = BackupMetadataEntity(
    id = id,
    backupId = backupId,
    createdAt = createdAt,
    backupType = backupType.name,
    fileName = fileName,
    checksum = checksum,
    encrypted = encrypted,
    remoteFileId = remoteFileId,
)
