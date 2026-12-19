package com.stride.fitness.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/** STRIDE brand palette. */
object StrideColors {
    val White = Color(0xFFFFFFFF)
    val Ink = Color(0xFF111111)
    val Volt = Color(0xFFC8F31D)
    val Grey = Color(0xFF777777)

    // Supporting tones derived from the palette.
    val LightSurfaceContainer = Color(0xFFF3F3F3)
    val LightSurfaceContainerHigh = Color(0xFFEAEAEA)
    val DarkSurfaceContainer = Color(0xFF1C1C1C)
    val DarkSurfaceContainerHigh = Color(0xFF262626)

    /*
     * #777777 reaches only ~4.5:1 on white and ~4.1:1 on #111111, just under WCAG AA for
     * small text. It is used for outlines and inactive icons (3:1 is enough for those);
     * small secondary text uses these slightly adjusted greys, which pass AA (>= 4.5:1).
     */
    val LightSecondaryText = Color(0xFF5E5E5E) // 6.4:1 on #FFFFFF
    val DarkSecondaryText = Color(0xFFA3A3A3) // 7.6:1 on #111111

    val ErrorLight = Color(0xFFB3261E)
    val ErrorDark = Color(0xFFFFB4AB)
}
