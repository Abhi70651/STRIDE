package com.stride.fitness.feature.activityselection.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.stride.fitness.feature.activityselection.TrackRoute
import kotlinx.serialization.Serializable

@Serializable
data object TrackDestination

fun NavGraphBuilder.trackScreen() {
    composable<TrackDestination> { TrackRoute() }
}
