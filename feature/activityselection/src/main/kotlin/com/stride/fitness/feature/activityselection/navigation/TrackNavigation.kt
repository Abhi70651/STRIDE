package com.stride.fitness.feature.activityselection.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.stride.fitness.domain.model.ActivityType
import com.stride.fitness.feature.activityselection.TrackRoute
import kotlinx.serialization.Serializable

@Serializable
data object TrackDestination

fun NavGraphBuilder.trackScreen(
    onStartWorkout: (ActivityType) -> Unit,
    onOpenLiveWorkout: () -> Unit,
    onOpenWorkoutSummary: (Long) -> Unit,
) {
    composable<TrackDestination> {
        TrackRoute(onStartWorkout = onStartWorkout, onOpenLiveWorkout = onOpenLiveWorkout, onOpenWorkoutSummary = onOpenWorkoutSummary)
    }
}
