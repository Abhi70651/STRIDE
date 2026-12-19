package com.stride.fitness.domain.usecase

import com.stride.fitness.domain.model.UserProfile
import com.stride.fitness.domain.repository.UserProfileRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Reasons a profile cannot be saved; mapped to user-facing messages by the UI. */
enum class ProfileValidationError {
    NAME_TOO_LONG,
    WEIGHT_OUT_OF_RANGE,
    HEIGHT_OUT_OF_RANGE,
    SPLIT_DISTANCE_INVALID,
}

class ProfileValidationException(val errors: Set<ProfileValidationError>) :
    IllegalArgumentException("Invalid profile: $errors")

/**
 * Applies [transform] to the *currently stored* profile, validates and saves the result.
 * Several screens edit different fields (units in Settings, body data in Profile); reading
 * the latest stored value first means one screen never overwrites another screen's change.
 */
fun interface UpdateUserProfileUseCase {
    suspend operator fun invoke(transform: (UserProfile) -> UserProfile): Result<UserProfile>
}

class UpdateUserProfileUseCaseImpl @Inject constructor(
    private val repository: UserProfileRepository,
) : UpdateUserProfileUseCase {
    override suspend fun invoke(transform: (UserProfile) -> UserProfile): Result<UserProfile> = runSuspendCatching {
        val updated = transform(repository.observeProfile().first()).let { it.copy(displayName = it.displayName.trim()) }
        val errors = validate(updated)
        if (errors.isNotEmpty()) throw ProfileValidationException(errors)
        repository.saveProfile(updated)
        updated
    }

    companion object {
        fun validate(profile: UserProfile): Set<ProfileValidationError> = buildSet {
            if (profile.displayName.trim().length > UserProfile.MAX_NAME_LENGTH) add(ProfileValidationError.NAME_TOO_LONG)
            if (profile.weightKg != null && profile.weightKg !in UserProfile.WEIGHT_RANGE_KG) {
                add(ProfileValidationError.WEIGHT_OUT_OF_RANGE)
            }
            if (profile.heightCm != null && profile.heightCm !in UserProfile.HEIGHT_RANGE_CM) {
                add(ProfileValidationError.HEIGHT_OUT_OF_RANGE)
            }
            if (!profile.splitDistanceM.isFinite() || profile.splitDistanceM <= 0.0) {
                add(ProfileValidationError.SPLIT_DISTANCE_INVALID)
            }
        }
    }
}
