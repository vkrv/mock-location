package io.github.vkrv.pinmover.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import io.github.vkrv.pinmover.ui.theme.LightPrimaryContainer
import io.github.vkrv.pinmover.ui.theme.Sand
import io.github.vkrv.pinmover.ui.theme.Teal

@Composable
fun WelcomeBrandMark(
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val teal = Teal
    val sand = Sand
    val track = LightPrimaryContainer
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp)
            .testTag(PinMoverTestTags.SETUP_ILLUSTRATION)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(196.dp)) {
            val radius = size.minDimension / 2f
            drawCircle(color = track, radius = radius)
            drawCircle(color = teal, radius = radius * 0.78f)
            val pin = Path().apply {
                val cx = size.width / 2f
                val top = size.height * 0.22f
                val bottom = size.height * 0.78f
                moveTo(cx, bottom)
                cubicTo(
                    cx - radius * 0.42f,
                    size.height * 0.52f,
                    cx - radius * 0.34f,
                    top,
                    cx,
                    top,
                )
                cubicTo(
                    cx + radius * 0.34f,
                    top,
                    cx + radius * 0.42f,
                    size.height * 0.52f,
                    cx,
                    bottom,
                )
                close()
            }
            drawPath(pin, color = sand)
            drawCircle(
                color = teal,
                radius = radius * 0.12f,
                center = Offset(size.width / 2f, size.height * 0.40f),
            )
            drawCircle(
                color = sand.copy(alpha = 0.35f),
                radius = radius * 0.92f,
                style = Stroke(width = 3.dp.toPx()),
            )
        }
    }
}
