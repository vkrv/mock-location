package io.github.vkrv.pinmover.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Stop must stay visually distinct from Start in both brand and dynamic
 * themes. Dynamic secondary can resolve to slate gray on API 36, so Stop
 * uses the error / error-container roles and falls back when contrast fails.
 */
object StopColors {
    fun containerAndContent(scheme: ColorScheme, darkTheme: Boolean): Pair<Color, Color> {
        val candidates = listOf(
            scheme.error to scheme.onError,
            scheme.errorContainer to scheme.onErrorContainer,
            if (darkTheme) DarkErrorContainer to Color(0xFFF9DEDC) else LightError to LightOnError,
            if (darkTheme) DarkError to DarkOnError else StopCopperAccessible to Sand,
        )
        return candidates.firstOrNull { contrastRatio(it.first, it.second) >= 4.5f }
            ?: if (darkTheme) DarkErrorContainer to Color(0xFFF9DEDC) else LightError to LightOnError
    }

    fun contrastRatio(first: Color, second: Color): Float {
        val lighter = maxOf(first.luminance(), second.luminance())
        val darker = minOf(first.luminance(), second.luminance())
        return (lighter + 0.05f) / (darker + 0.05f)
    }
}
