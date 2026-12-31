package io.github.vkrv.pinmover.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class PinMoverSpacing(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
    val screenCompact: Dp = 16.dp,
    val screenMedium: Dp = 24.dp,
    val minTouch: Dp = 48.dp,
    val startHeight: Dp = 56.dp,
    val startHorizontalPadding: Dp = 24.dp,
    val cardCorner: Dp = 28.dp,
    val chipCorner: Dp = 8.dp,
)

val LocalPinMoverSpacing = staticCompositionLocalOf { PinMoverSpacing() }
