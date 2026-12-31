package io.github.vkrv.pinmover.ui.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.engine.PlaybackWidgetUiState
import io.github.vkrv.pinmover.engine.ScanDirection
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun PlaybackWidgetOverlay(
    state: PlaybackWidgetUiState,
    onRewind: () -> Unit,
    onPauseResume: () -> Unit,
    onFastForward: () -> Unit,
    onRate: (Double) -> Unit,
    onHoldScan: (ScanDirection?) -> Unit,
    onCollapse: () -> Unit,
    onExpand: () -> Unit,
    onClose: () -> Unit,
    onResumeRoute: () -> Unit,
    onStopAndRestore: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    Box(
        modifier = Modifier.semantics {
            testTagsAsResourceId = true
            contentDescription = state.routeName.ifBlank { "Playback controls" }
        },
    ) {
        if (state.collapsed) {
            WidgetPuck(state = state, onExpand = onExpand, onDrag = onDrag, onDragEnd = onDragEnd)
        } else {
            WidgetPill(
                state = state,
                onRewind = onRewind,
                onPauseResume = onPauseResume,
                onFastForward = onFastForward,
                onRate = onRate,
                onHoldScan = onHoldScan,
                onCollapse = onCollapse,
                onClose = onClose,
                onResumeRoute = onResumeRoute,
                onStopAndRestore = onStopAndRestore,
                onDrag = onDrag,
                onDragEnd = onDragEnd,
            )
        }
    }
}

@Composable
private fun WidgetPuck(
    state: PlaybackWidgetUiState,
    onExpand: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val description = stringResource(
        if (state.paused) R.string.widget_puck_paused else R.string.widget_puck_playing,
    )
    Surface(
        onClick = onExpand,
        modifier = Modifier
            .size(48.dp)
            .testTag(PinMoverTestTags.WIDGET_PUCK)
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragEnd,
                    onDrag = { change, amount ->
                        change.consume()
                        onDrag(amount.x, amount.y)
                    },
                )
            },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        shadowElevation = 6.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (state.puckShowsPauseGlyph) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun WidgetPill(
    state: PlaybackWidgetUiState,
    onRewind: () -> Unit,
    onPauseResume: () -> Unit,
    onFastForward: () -> Unit,
    onRate: (Double) -> Unit,
    onHoldScan: (ScanDirection?) -> Unit,
    onCollapse: () -> Unit,
    onClose: () -> Unit,
    onResumeRoute: () -> Unit,
    onStopAndRestore: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    var confirmStop by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier
            .widthIn(min = 280.dp, max = 340.dp)
            .testTag(PinMoverTestTags.WIDGET),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 8.dp,
        tonalElevation = 3.dp,
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DragHandle,
                    contentDescription = stringResource(R.string.widget_drag_handle),
                    modifier = Modifier
                        .size(48.dp)
                        .padding(12.dp)
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragEnd = onDragEnd,
                                onDragCancel = onDragEnd,
                                onDrag = { change, amount ->
                                    change.consume()
                                    onDrag(amount.x, amount.y)
                                },
                            )
                        }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                    waitForUpOrCancellation()
                                }
                                if (up == null) {
                                    confirmStop = true
                                    waitForUpOrCancellation()
                                }
                            }
                        },
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ScanControl(
                    onClick = onRewind,
                    onHoldScan = onHoldScan,
                    direction = ScanDirection.Backward,
                    testTag = PinMoverTestTags.WIDGET_REWIND,
                    description = stringResource(R.string.playback_rewind),
                ) {
                    Icon(Icons.Rounded.FastRewind, contentDescription = null)
                }
                FilledIconButton(
                    onClick = if (state.showResumeRoute) onResumeRoute else onPauseResume,
                    modifier = Modifier
                        .size(56.dp)
                        .testTag(
                            if (state.showResumeRoute) {
                                PinMoverTestTags.WIDGET_RESUME_ROUTE
                            } else {
                                PinMoverTestTags.WIDGET_PAUSE
                            },
                        ),
                ) {
                    Icon(
                        imageVector = if (state.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = stringResource(
                            when {
                                state.showResumeRoute -> R.string.widget_resume_route
                                state.paused -> R.string.playback_resume
                                else -> R.string.playback_pause
                            },
                        ),
                    )
                }
                ScanControl(
                    onClick = onFastForward,
                    onHoldScan = onHoldScan,
                    direction = ScanDirection.Forward,
                    testTag = PinMoverTestTags.WIDGET_FORWARD,
                    description = stringResource(R.string.playback_fast_forward),
                ) {
                    Icon(Icons.Rounded.FastForward, contentDescription = null)
                }
                FilterChip(
                    selected = true,
                    onClick = {
                        val next = when (state.rate) {
                            0.5 -> 1.0
                            1.0 -> 2.0
                            2.0 -> 4.0
                            else -> 0.5
                        }
                        onRate(next)
                    },
                    label = {
                        Text(
                            if (state.rate == state.rate.toInt().toDouble()) {
                                "${state.rate.toInt()}x"
                            } else {
                                "${state.rate}x"
                            },
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(PinMoverTestTags.WIDGET_RATE),
                )
            }
            if (state.showResumeRoute) {
                Text(
                    text = stringResource(R.string.widget_resume_route),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 12.dp, bottom = 4.dp),
                )
            } else if (state.showRateLabel) {
                Text(
                    text = stringResource(R.string.playback_rate, formatRate(state.rate)),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .testTag(PinMoverTestTags.WIDGET_PROGRESS),
                )
                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag(PinMoverTestTags.WIDGET_COLLAPSE),
                ) {
                    Icon(
                        Icons.Rounded.UnfoldLess,
                        contentDescription = stringResource(R.string.widget_collapse),
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag(PinMoverTestTags.WIDGET_CLOSE),
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.widget_close),
                    )
                }
            }
            if (confirmStop) {
                Text(
                    text = stringResource(R.string.widget_stop_confirm),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = { confirmStop = false }) {
                        Text(stringResource(R.string.places_rename_cancel))
                    }
                    TextButton(
                        onClick = {
                            confirmStop = false
                            onStopAndRestore()
                        },
                    ) { Text(stringResource(R.string.stop_mocking)) }
                }
            }
        }
    }
}

@Composable
private fun ScanControl(
    onClick: () -> Unit,
    onHoldScan: (ScanDirection?) -> Unit,
    direction: ScanDirection,
    testTag: String,
    description: String,
    icon: @Composable () -> Unit,
) {
    var skipClick by remember { mutableStateOf(false) }
    FilledIconButton(
        onClick = {
            if (!skipClick) onClick()
            skipClick = false
        },
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag)
            .semantics {
                role = Role.Button
                contentDescription = description
            }
            .pointerInput(direction) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        waitForUpOrCancellation()
                    }
                    if (up == null) {
                        skipClick = true
                        onHoldScan(direction)
                        waitForUpOrCancellation()
                        onHoldScan(null)
                    }
                }
            },
    ) {
        icon()
    }
}

private fun formatRate(rate: Double): String =
    if (rate == rate.toInt().toDouble()) "${rate.toInt()}x" else "${rate}x"
