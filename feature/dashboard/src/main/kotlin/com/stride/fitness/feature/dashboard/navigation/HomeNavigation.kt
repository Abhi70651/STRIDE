package com.stride.fitness.feature.dashboard.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.stride.fitness.feature.dashboard.HomeRoute
import kotlinx.serialization.Serializable

@Serializable
data object HomeDestination

fun NavGraphBuilder.homeScreen(onStartActivity: () -> Unit, onSetGoal: () -> Unit, onOpenWorkout: (Long) -> Unit) {
    composable<HomeDestination> {
        HomeRoute(onStartActivity = onStartActivity, onSetGoal = onSetGoal, onOpenWorkout = onOpenWorkout)
    }
}
