package com.stride.fitness.data.mapper

import com.stride.fitness.core.common.units.UnitSystem
import com.stride.fitness.domain.model.ActivityType
import com.stride.fitness.domain.model.UserProfile
import com.stride.fitness.domain.model.Workout
import com.stride.fitness.domain.model.WorkoutStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class EntityMappersTest {

    private val workout = Workout(
        id = 7,
        activityType = ActivityType.HIKING,
        startTime = Instant.parse("2026-12-01T07:00:00Z"),
        endTime = Instant.parse("2026-12-01T09:00:00Z"),
        durationMs = 7_200_000,
        movingTimeMs = 6_900_000,
        distanceM = 12_345.6,
        avgPaceSecKm = 558.9,
        bestPaceSecKm = 420.0,
        avgSpeedMps = 1.79,
        maxSpeedMps = 3.1,
        elevationGainM = 640.0,
        caloriesKcal = 910.0,
        status = WorkoutStatus.COMPLETED,
        notes = "Ridge loop",
        createdAt = Instant.parse("2026-12-01T09:00:05Z"),
    )

    @Test
    fun `workout survives a round trip through the entity`() {
        val entity = workout.toEntity()
        assertEquals("HIKING", entity.activityType)
        assertEquals("COMPLETED", entity.status)
        assertEquals(workout, entity.toDomain())
    }

    @Test
    fun `profile survives a round trip through the entity`() {
        val profile = UserProfile("Alex", 68.5, 172.0, UnitSystem.IMPERIAL, voiceCoach = true, autoPause = false, splitDistanceM = 1_609.344)
        assertEquals(profile, profile.toEntity().toDomain())
    }

    @Test(expected = StoredDataException::class)
    fun `unknown stored enum value is reported as corruption`() {
        workout.toEntity().copy(activityType = "SWIMMING").toDomain()
    }

    @Test
    fun `lenient preference parsing returns null for unknown values`() {
        assertNull(parseEnumOrNull<ActivityType>("SWIMMING"))
        assertNull(parseEnumOrNull<ActivityType>(null))
        assertEquals(ActivityType.CYCLING, parseEnumOrNull<ActivityType>("CYCLING"))
    }
}
