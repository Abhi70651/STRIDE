package com.stride.fitness.feature.progress.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.stride.fitness.feature.progress.ProgressRoute
import kotlinx.serialization.Serializable

@Serializable
data object ProgressDestination

fun NavGraphBuilder.progressScreen() {
    composable<ProgressDestination> { ProgressRoute() }
}
