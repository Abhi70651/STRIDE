package com.stride.fitness.core.tracking.coach

import com.stride.fitness.core.tracking.model.LiveMetrics
import com.stride.fitness.domain.model.Split
import javax.inject.Inject

/*
 * Audio coach foundation. The tracking engine already calls these hooks at the right moments;
 * the spoken implementation (TextToSpeech, respecting the profile's voice-coach switch and
 * audio focus) arrives in the next phase. Until then [SilentAudioCoach] is bound.
 */

enum class WorkoutMilestone {
    STARTED,
    PAUSED,
    RESUMED,
    FINISHED,
    GPS_SIGNAL_LOST,
    GPS_SIGNAL_RESTORED,
}

/** Called each time a split (e.g. a kilometre) is completed. */
fun interface DistanceAnnouncer {
    fun announceDistance(split: Split, totalDistanceM: Double, elapsedMs: Long)
}

/** Called after each split with the latest pace figures (`null` = not enough data). */
fun interface PaceAnnouncer {
    fun announcePace(currentPaceSecKm: Double?, averagePaceSecKm: Double?)
}

/** Called on session events such as start, pause or GPS loss. */
fun interface MilestoneAnnouncer {
    fun announceMilestone(milestone: WorkoutMilestone, metrics: LiveMetrics)
}

interface AudioCoach : DistanceAnnouncer, PaceAnnouncer, MilestoneAnnouncer

/** No-op coach used until voice coaching is implemented. */
class SilentAudioCoach @Inject constructor() : AudioCoach {
    override fun announceDistance(split: Split, totalDistanceM: Double, elapsedMs: Long) = Unit
    override fun announcePace(currentPaceSecKm: Double?, averagePaceSecKm: Double?) = Unit
    override fun announceMilestone(milestone: WorkoutMilestone, metrics: LiveMetrics) = Unit
}
