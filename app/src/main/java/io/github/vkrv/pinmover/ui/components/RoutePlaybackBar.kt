package io.github.vkrv.pinmover.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.domain.SpeedFormatter
import io.github.vkrv.pinmover.engine.PlaybackSessionState
import io.github.vkrv.pinmover.engine.ScanDirection
import io.github.vkrv.pinmover.settings.AppearancePreferences
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import io.github.vkrv.pinmover.ui.theme.PinMoverThemeTokens
import androidx.compose.ui.platform.LocalContext
import kotlin.math.roundToInt

@Composable
fun RoutePlaybackBar(
    session: PlaybackSessionState,
    onRewind: () -> Unit,
    onPauseResume: () -> Unit,
    onFastForward: () -> Unit,
    onRate: (Double) -> Unit,
    onSeek: (Float) -> Unit,
    onHoldScan: (ScanDirection?) -> Unit,
    onStop: () -> Unit,
    onOpenJoystick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val spacing = PinMoverThemeTokens.spacing
    val units = AppearancePreferences(LocalContext.current).units
    val fix = session.fix
    val sheetMaxHeight = (LocalConfiguration.current.screenHeightDp * 0.52f).dp
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = sheetMaxHeight)
            .testTag(PinMoverTestTags.PLAYBACK_SHEET),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
        shadowElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = sheetMaxHeight)
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                SessionStatusChip(
                    text = if (fix.paused) {
                        stringResource(R.string.playback_paused_chip)
                    } else {
                        stringResource(R.string.status_chip_running)
                    },
                )
                Text(text = session.routeName, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = stringResource(
                        R.string.playback_progress,
                        fix.waypointIndex,
                        fix.waypointCount,
                        formatDistance(fix.distanceRemainingMeters),
                        SpeedFormatter.format(fix.speedMps.toDouble(), units),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (fix.loopCount > 0) {
                    Text(
                        text = stringResource(R.string.playback_loop_count, fix.loopCount),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Slider(
                    value = fix.progress,
                    onValueChange = onSeek,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(PinMoverTestTags.PLAYBACK_SCRUBBER),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ScanIconButton(
                        onClick = onRewind,
                        onHoldScan = onHoldScan,
                        direction = ScanDirection.Backward,
                        testTag = PinMoverTestTags.PLAYBACK_REWIND,
                        contentDescription = stringResource(R.string.playback_rewind),
                    ) {
                        Icon(Icons.Rounded.FastRewind, contentDescription = null)
                    }
                    FilledIconButton(
                        onClick = onPauseResume,
                        modifier = Modifier
                            .size(56.dp)
                            .testTag(PinMoverTestTags.PLAYBACK_PAUSE),
                    ) {
                        Icon(
                            imageVector = if (fix.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = stringResource(
                                if (fix.paused) R.string.playback_resume else R.string.playback_pause,
                            ),
                        )
                    }
                    ScanIconButton(
                        onClick = onFastForward,
                        onHoldScan = onHoldScan,
                        direction = ScanDirection.Forward,
                        testTag = PinMoverTestTags.PLAYBACK_FORWARD,
                        contentDescription = stringResource(R.string.playback_fast_forward),
                    ) {
                        Icon(Icons.Rounded.FastForward, contentDescription = null)
                    }
                    FilterChip(
                        selected = true,
                        onClick = {
                            val next = when (fix.rate) {
                                0.5 -> 1.0
                                1.0 -> 2.0
                                2.0 -> 4.0
                                else -> 0.5
                            }
                            onRate(next)
                        },
                        label = { Text(stringResource(R.string.playback_rate, formatRate(fix.rate))) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(PinMoverTestTags.PLAYBACK_RATE),
                    )
                }
            }
            androidx.compose.material3.TextButton(
                onClick = onOpenJoystick,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(PinMoverTestTags.JOYSTICK_ENTRY),
            ) {
                Text(stringResource(R.string.joystick_entry))
            }
            StartStopButton(
                label = stringResource(R.string.stop_and_restore),
                contentDescription = stringResource(R.string.stop_and_restore),
                onClick = onStop,
                stop = true,
                testTag = PinMoverTestTags.STOP,
            )
        }
    }
}

@Composable
private fun ScanIconButton(
    onClick: () -> Unit,
    onHoldScan: (ScanDirection?) -> Unit,
    direction: ScanDirection,
    testTag: String,
    contentDescription: String,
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
                this.contentDescription = contentDescription
                onClick(label = contentDescription) {
                    onClick()
                    true
                }
                onLongClick(label = contentDescription) {
                    onHoldScan(direction)
                    true
                }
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

private fun formatDistance(meters: Double): String =
    if (meters >= 1000) {
        String.format("%.1f km", meters / 1000.0)
    } else {
        "${meters.roundToInt()} m"
    }

private fun formatRate(rate: Double): String =
    if (rate == rate.toInt().toDouble()) "${rate.toInt()}x" else "${rate}x"
