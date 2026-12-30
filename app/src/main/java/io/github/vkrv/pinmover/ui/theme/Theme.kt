package io.github.vkrv.pinmover.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = Teal,
    onPrimary = Sand,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = Ink,
    secondary = Copper,
    onSecondary = Sand,
    background = Sand,
    onBackground = Ink,
    surface = Sand,
    onSurface = Ink,
)

private val DarkColors = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = Ink,
    primaryContainer = TealDark,
    onPrimaryContainer = Sand,
    secondary = Copper,
    onSecondary = Ink,
    background = SandDark,
    onBackground = Sand,
    surface = SandDark,
    onSurface = Sand,
)

@Composable
fun PinMoverTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content,
    )
}
