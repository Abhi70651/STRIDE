package com.stride.fitness.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Light: white canvas, ink-black primary actions, volt-green used as a highlight fill with
 * black content (volt on white text would fail contrast).
 * Dark: ink canvas, volt primary actions with black content.
 */
internal val LightColors: ColorScheme = lightColorScheme(
    primary = StrideColors.Ink,
    onPrimary = StrideColors.White,
    primaryContainer = StrideColors.Volt,
    onPrimaryContainer = StrideColors.Ink,
    secondary = StrideColors.Ink,
    onSecondary = StrideColors.White,
    secondaryContainer = StrideColors.Volt,
    onSecondaryContainer = StrideColors.Ink,
    tertiary = StrideColors.Volt,
    onTertiary = StrideColors.Ink,
    background = StrideColors.White,
    onBackground = StrideColors.Ink,
    surface = StrideColors.White,
    onSurface = StrideColors.Ink,
    surfaceVariant = StrideColors.LightSurfaceContainer,
    onSurfaceVariant = StrideColors.LightSecondaryText,
    surfaceContainerLowest = StrideColors.White,
    surfaceContainerLow = StrideColors.LightSurfaceContainer,
    surfaceContainer = StrideColors.LightSurfaceContainer,
    surfaceContainerHigh = StrideColors.LightSurfaceContainerHigh,
    surfaceContainerHighest = StrideColors.LightSurfaceContainerHigh,
    outline = StrideColors.Grey,
    outlineVariant = StrideColors.LightSurfaceContainerHigh,
    error = StrideColors.ErrorLight,
    onError = StrideColors.White,
)

internal val DarkColors: ColorScheme = darkColorScheme(
    primary = StrideColors.Volt,
    onPrimary = StrideColors.Ink,
    primaryContainer = StrideColors.Volt,
    onPrimaryContainer = StrideColors.Ink,
    secondary = StrideColors.Volt,
    onSecondary = StrideColors.Ink,
    secondaryContainer = StrideColors.Volt,
    onSecondaryContainer = StrideColors.Ink,
    tertiary = StrideColors.Volt,
    onTertiary = StrideColors.Ink,
    background = StrideColors.Ink,
    onBackground = StrideColors.White,
    surface = StrideColors.Ink,
    onSurface = StrideColors.White,
    surfaceVariant = StrideColors.DarkSurfaceContainer,
    onSurfaceVariant = StrideColors.DarkSecondaryText,
    surfaceContainerLowest = StrideColors.Ink,
    surfaceContainerLow = StrideColors.DarkSurfaceContainer,
    surfaceContainer = StrideColors.DarkSurfaceContainer,
    surfaceContainerHigh = StrideColors.DarkSurfaceContainerHigh,
    surfaceContainerHighest = StrideColors.DarkSurfaceContainerHigh,
    outline = StrideColors.Grey,
    outlineVariant = StrideColors.DarkSurfaceContainerHigh,
    error = StrideColors.ErrorDark,
    onError = StrideColors.Ink,
)

val StrideShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** Consistent spacing scale (4 dp grid). */
@Immutable
data class StrideSpacing(
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
    val xxl: Dp = 48.dp,
    /** Horizontal padding of every screen. */
    val screenHorizontal: Dp = 20.dp,
)

val LocalStrideSpacing = staticCompositionLocalOf { StrideSpacing() }

@Composable
fun StrideTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = StrideTypography,
        shapes = StrideShapes,
        content = content,
    )
}

/** Shorthand for `LocalStrideSpacing.current` inside composables. */
object StrideTheme {
    val spacing: StrideSpacing
        @Composable get() = LocalStrideSpacing.current
}
