package io.github.vkrv.pinmover.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.vkrv.pinmover.ui.theme.PinMoverExpressiveMotion
import io.github.vkrv.pinmover.ui.theme.PinMoverThemeTokens
import io.github.vkrv.pinmover.ui.theme.Sand
import io.github.vkrv.pinmover.ui.theme.StopCopperAccessible

@Composable
fun StartStopButton(
    label: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    stop: Boolean = false,
    testTag: String,
) {
    val spacing = PinMoverThemeTokens.spacing
    PinMoverExpressiveMotion {
        val scheme = MaterialTheme.colorScheme
        val stopColors = accessibleStopColors(scheme.secondary, scheme.onSecondary)
        val colors = if (stop) {
            ButtonDefaults.buttonColors(
                containerColor = stopColors.first,
                contentColor = stopColors.second,
            )
        } else {
            ButtonDefaults.buttonColors()
        }
        Button(
            onClick = onClick,
            enabled = enabled && !loading,
            colors = colors,
            shape = RoundedCornerShape(percent = 50),
            contentPadding = PaddingValues(
                horizontal = spacing.startHorizontalPadding,
                vertical = spacing.sm,
            ),
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = spacing.startHeight)
                .testTag(testTag)
                .semantics { this.contentDescription = contentDescription },
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.heightIn(max = 24.dp),
                    color = if (stop) stopColors.second else MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                )
            } else {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLargeEmphasized,
                )
            }
        }
    }
}

private fun accessibleStopColors(container: Color, content: Color): Pair<Color, Color> {
    return if (contrastRatio(container, content) >= 4.5f) {
        container to content
    } else {
        StopCopperAccessible to Sand
    }
}

private fun contrastRatio(first: Color, second: Color): Float {
    val lighter = maxOf(first.luminance(), second.luminance())
    val darker = minOf(first.luminance(), second.luminance())
    return (lighter + 0.05f) / (darker + 0.05f)
}
