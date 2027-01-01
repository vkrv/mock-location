package io.github.vkrv.pinmover.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Dynamic dark schemes on some devices land near black. DESIGN.md keeps the
 * app background on the brand dark surface `#1B2428` and forbids pure black.
 */
object DarkSurfaceFloor {
    fun lift(scheme: ColorScheme): ColorScheme = scheme.copy(
        background = atLeast(scheme.background, SandDark),
        surface = atLeast(scheme.surface, SandDark),
        surfaceVariant = atLeast(scheme.surfaceVariant, DarkSurfaceContainer),
        surfaceContainerLowest = atLeast(scheme.surfaceContainerLowest, Color(0xFF141C1F)),
        surfaceContainerLow = atLeast(scheme.surfaceContainerLow, Color(0xFF1F292D)),
        surfaceContainer = atLeast(scheme.surfaceContainer, DarkSurfaceContainer),
        surfaceContainerHigh = atLeast(scheme.surfaceContainerHigh, DarkSurfaceContainerHigh),
        surfaceContainerHighest = atLeast(scheme.surfaceContainerHighest, DarkSurfaceContainerHighest),
    )

    private fun atLeast(color: Color, floor: Color): Color =
        if (color.luminance() < floor.luminance()) floor else color
}
