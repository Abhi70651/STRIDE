package com.stride.fitness.feature.history.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.stride.fitness.feature.history.HistoryRoute
import kotlinx.serialization.Serializable

@Serializable
data object HistoryDestination

fun NavGraphBuilder.historyScreen(onStartActivity: () -> Unit, onOpenWorkout: (Long) -> Unit) {
    composable<HistoryDestination> { HistoryRoute(onStartActivity = onStartActivity, onOpenWorkout = onOpenWorkout) }
}
