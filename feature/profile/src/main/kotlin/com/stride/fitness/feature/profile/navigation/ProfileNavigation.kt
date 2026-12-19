package com.stride.fitness.feature.profile.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.stride.fitness.feature.profile.ProfileRoute
import kotlinx.serialization.Serializable

@Serializable
data object ProfileDestination

fun NavGraphBuilder.profileScreen(onOpenSettings: () -> Unit) {
    composable<ProfileDestination> { ProfileRoute(onOpenSettings = onOpenSettings) }
}
