package com.stride.fitness.feature.tracking.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptionsBuilder
import androidx.navigation.compose.composable
import com.stride.fitness.domain.model.ActivityType
import com.stride.fitness.feature.tracking.live.LiveWorkoutRoute
import com.stride.fitness.feature.tracking.summary.WorkoutSummaryRoute
import kotlinx.serialization.Serializable

/**
 * Live workout screen. [startActivityType] is set only when the user tapped "Start" on the Track
 * tab; the ViewModel consumes it once (saved across process death), so re-opening the screen
 * never starts a second workout.
 */
@Serializable
data class LiveWorkoutDestination(val startActivityType: String? = null)

@Serializable
data class WorkoutSummaryDestination(val workoutId: Long)

fun NavController.navigateToLiveWorkout(startActivityType: ActivityType? = null, builder: NavOptionsBuilder.() -> Unit = {}) =
    navigate(LiveWorkoutDestination(startActivityType?.name)) {
        launchSingleTop = true
        builder()
    }

fun NavController.navigateToWorkoutSummary(workoutId: Long, builder: NavOptionsBuilder.() -> Unit = {}) =
    navigate(WorkoutSummaryDestination(workoutId), builder)

fun NavGraphBuilder.liveWorkoutScreen(onClose: () -> Unit, onWorkoutSaved: (Long) -> Unit) {
    composable<LiveWorkoutDestination> { LiveWorkoutRoute(onClose = onClose, onWorkoutSaved = onWorkoutSaved) }
}

fun NavGraphBuilder.workoutSummaryScreen(onBack: () -> Unit) {
    composable<WorkoutSummaryDestination> { WorkoutSummaryRoute(onBack = onBack) }
}
