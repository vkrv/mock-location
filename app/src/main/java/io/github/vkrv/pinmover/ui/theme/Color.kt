package io.github.vkrv.pinmover.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

val Ink = Color(0xFF102027)
val Teal = Color(0xFF0F6E6B)
val TealDark = Color(0xFF084C4A)
val Sand = Color(0xFFF4F1EA)
val SandDark = Color(0xFF1B2428)
val Copper = Color(0xFFC46B3A)
val LightPrimaryContainer = Color(0xFFD4EBE9)
val DarkPrimary = Color(0xFF7DCDC8)

val LightSecondary = Copper
val DarkSecondary = Color(0xFFE0A07A)
/** Darker copper so sand Stop labels meet 4.5:1 on the light brand fallback. */
val StopCopperAccessible = Color(0xFF9A4E28)
val LightTertiary = Color(0xFF3D5A80)
val DarkTertiary = Color(0xFFA8C0E0)
val LightSurfaceContainer = Color(0xFFE7E2D8)
val DarkSurfaceContainer = Color(0xFF243036)
val LightOutline = Color(0xFF6F7C80)
val DarkOutline = Color(0xFF8A969A)
val LightError = Color(0xFFB3261E)
val DarkError = Color(0xFFF2B8B5)
val LightOnSurfaceVariant = Color(0xFF3F4C50)
val DarkOnSurfaceVariant = Color(0xFFC5CED1)
val LightSurfaceContainerHigh = Color(0xFFDDD7CC)
val DarkSurfaceContainerHigh = Color(0xFF2C3A40)
val LightSurfaceContainerHighest = Color(0xFFD4CEC3)
val DarkSurfaceContainerHighest = Color(0xFF334249)
val LightSecondaryContainer = Color(0xFFF3D9C8)
val DarkSecondaryContainer = Color(0xFF6B3A22)
val LightTertiaryContainer = Color(0xFFD6E0EE)
val DarkTertiaryContainer = Color(0xFF2A3F5C)
val LightErrorContainer = Color(0xFFF9DEDC)
val DarkErrorContainer = Color(0xFF8C1D18)
val LightOnError = Color(0xFFF4F1EA)
val DarkOnError = Color(0xFF601410)

val PinMoverLightColors = lightColorScheme(
    primary = Teal,
    onPrimary = Sand,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = Ink,
    secondary = LightSecondary,
    onSecondary = Sand,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = Ink,
    tertiary = LightTertiary,
    onTertiary = Sand,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = Ink,
    background = Sand,
    onBackground = Ink,
    surface = Sand,
    onSurface = Ink,
    surfaceVariant = LightSurfaceContainer,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = Sand,
    surfaceContainerLow = Color(0xFFEFEBE3),
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    outline = LightOutline,
    outlineVariant = Color(0xFFC3C0B8),
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = Color(0xFF410E0B),
    inverseSurface = Ink,
    inverseOnSurface = Sand,
    inversePrimary = DarkPrimary,
    scrim = Color(0xFF000000),
)

val PinMoverDarkColors = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = Ink,
    primaryContainer = TealDark,
    onPrimaryContainer = Sand,
    secondary = DarkSecondary,
    onSecondary = Ink,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = Sand,
    tertiary = DarkTertiary,
    onTertiary = Ink,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = Sand,
    background = SandDark,
    onBackground = Sand,
    surface = SandDark,
    onSurface = Sand,
    surfaceVariant = DarkSurfaceContainer,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF141C1F),
    surfaceContainerLow = Color(0xFF1F292D),
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    outline = DarkOutline,
    outlineVariant = Color(0xFF4A585C),
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = Color(0xFFF9DEDC),
    inverseSurface = Sand,
    inverseOnSurface = Ink,
    inversePrimary = Teal,
    scrim = Color(0xFF000000),
)
