package io.github.vkrv.pinmover.ui.overlay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.domain.RouteSpeed
import io.github.vkrv.pinmover.domain.RouteSpeedPreset
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import kotlin.math.hypot
import kotlin.math.min

@Composable
fun JoystickOverlay(
    collapsed: Boolean,
    padSizeDp: Int,
    opacity: Float,
    speedMps: Double,
    onVector: (Float, Float) -> Unit,
    onSpeed: (Double) -> Unit,
    onCollapse: () -> Unit,
    onExpand: () -> Unit,
    onClose: () -> Unit,
    onDragWindow: (Float, Float) -> Unit,
    onDragWindowEnd: () -> Unit,
) {
    val overlayDescription = stringResource(R.string.joystick_pad)
    Box(
        modifier = Modifier.semantics {
            testTagsAsResourceId = true
            contentDescription = overlayDescription
        },
    ) {
        if (collapsed) {
            val expandDescription = stringResource(R.string.joystick_expand)
            val puckRing = MaterialTheme.colorScheme.primary
            val puckFill = MaterialTheme.colorScheme.primaryContainer
            Surface(
                onClick = onExpand,
                modifier = Modifier
                    .size(48.dp)
                    .testTag(PinMoverTestTags.JOYSTICK_PUCK)
                    .semantics { contentDescription = expandDescription }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragEnd = onDragWindowEnd,
                            onDragCancel = onDragWindowEnd,
                            onDrag = { change, amount ->
                                change.consume()
                                onDragWindow(amount.x, amount.y)
                            },
                        )
                    },
                shape = CircleShape,
                color = puckFill.copy(alpha = opacity),
                shadowElevation = 6.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(24.dp)) {
                        drawCircle(
                            color = puckRing,
                            radius = size.minDimension / 2.4f,
                            style = Stroke(width = 4f),
                        )
                        drawCircle(
                            color = puckRing,
                            radius = size.minDimension / 6f,
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.testTag(PinMoverTestTags.JOYSTICK),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = opacity),
                    shadowElevation = 8.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(
                            modifier = Modifier.pointerInput(Unit) {
                                detectDragGestures(
                                    onDragEnd = onDragWindowEnd,
                                    onDragCancel = onDragWindowEnd,
                                    onDrag = { change, amount ->
                                        change.consume()
                                        onDragWindow(amount.x, amount.y)
                                    },
                                )
                            },
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = onCollapse,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag(PinMoverTestTags.JOYSTICK_COLLAPSE),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.UnfoldLess,
                                    contentDescription = stringResource(R.string.joystick_collapse),
                                    modifier = Modifier.size(24.dp),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            IconButton(
                                onClick = onClose,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag(PinMoverTestTags.JOYSTICK_CLOSE),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.joystick_close),
                                    modifier = Modifier.size(24.dp),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        JoystickPad(
                            sizeDp = padSizeDp,
                            onVector = onVector,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = opacity),
                    shadowElevation = 4.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SpeedChip(
                            label = stringResource(R.string.route_speed_walk),
                            selected = RouteSpeed.presetOf(speedMps) == RouteSpeedPreset.Walk,
                            tag = PinMoverTestTags.JOYSTICK_WALK,
                            onClick = { onSpeed(RouteSpeed.WALK_MPS) },
                        )
                        SpeedChip(
                            label = stringResource(R.string.route_speed_cycle),
                            selected = RouteSpeed.presetOf(speedMps) == RouteSpeedPreset.Cycle,
                            tag = PinMoverTestTags.JOYSTICK_CYCLE,
                            onClick = { onSpeed(RouteSpeed.CYCLE_MPS) },
                        )
                        SpeedChip(
                            label = stringResource(R.string.route_speed_drive),
                            selected = RouteSpeed.presetOf(speedMps) == RouteSpeedPreset.Drive,
                            tag = PinMoverTestTags.JOYSTICK_DRIVE,
                            onClick = { onSpeed(RouteSpeed.DRIVE_MPS) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun JoystickPad(
    sizeDp: Int,
    onVector: (Float, Float) -> Unit,
) {
    val ring = MaterialTheme.colorScheme.primary
    val knob = MaterialTheme.colorScheme.primaryContainer
    val onKnob = MaterialTheme.colorScheme.onPrimaryContainer
    val haptics = LocalHapticFeedback.current
    var knobX by remember { mutableFloatStateOf(0f) }
    var knobY by remember { mutableFloatStateOf(0f) }
    val description = stringResource(R.string.joystick_pad)
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .testTag(PinMoverTestTags.JOYSTICK_PAD)
            .semantics { contentDescription = description }
            .pointerInput(sizeDp) {
                detectDragGestures(
                    onDragStart = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                    onDragEnd = {
                        knobX = 0f
                        knobY = 0f
                        onVector(0f, 0f)
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                    onDragCancel = {
                        knobX = 0f
                        knobY = 0f
                        onVector(0f, 0f)
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        val radius = minOf(size.width, size.height) / 2f
                        val nextX = knobX + amount.x
                        val nextY = knobY + amount.y
                        val mag = hypot(nextX, nextY)
                        val scale = if (mag > radius && mag > 0f) radius / mag else 1f
                        knobX = nextX * scale
                        knobY = nextY * scale
                        onVector(knobX / radius, knobY / radius)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(sizeDp.dp)) {
            val radius = min(size.width, size.height) / 2f
            drawCircle(color = ring.copy(alpha = 0.18f), radius = radius)
            drawCircle(color = ring, radius = radius, style = Stroke(width = 4f))
            val knobRadius = radius * 0.34f
            drawCircle(
                color = knob,
                radius = knobRadius,
                center = Offset(center.x + knobX, center.y + knobY),
            )
            drawCircle(
                color = onKnob,
                radius = knobRadius * 0.28f,
                center = Offset(center.x + knobX, center.y + knobY),
            )
        }
    }
}

@Composable
private fun SpeedChip(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { androidx.compose.material3.Text(label) },
        modifier = Modifier.testTag(tag),
    )
}
