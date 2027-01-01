package io.github.vkrv.pinmover.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.domain.CoordinateFormatter
import io.github.vkrv.pinmover.domain.GeoCoordinate
import io.github.vkrv.pinmover.engine.MockEngineStatus
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import io.github.vkrv.pinmover.ui.theme.PinMoverThemeTokens


@Composable
fun SelectedPinSheet(
    pin: GeoCoordinate?,
    placeLabel: String?,
    engineStatus: MockEngineStatus,
    setupReady: Boolean,
    pendingMove: GeoCoordinate?,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onFinishSetup: () -> Unit,
    onEnterCoordinates: () -> Unit,
    onConfirmMove: () -> Unit,
    onCancelMove: () -> Unit,
    favorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    onOpenJoystick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val spacing = PinMoverThemeTokens.spacing
    val fontScale = LocalDensity.current.fontScale
    val running = engineStatus is MockEngineStatus.Running || engineStatus is MockEngineStatus.Starting
    val stopping = engineStatus is MockEngineStatus.Stopping
    val headlineCoordinate = when (engineStatus) {
        is MockEngineStatus.Running -> engineStatus.coordinate
        else -> pin
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag(PinMoverTestTags.PIN_SHEET),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
        shadowElevation = 4.dp,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
        ),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val preferredDetails = (168.dp * fontScale).coerceAtLeast(168.dp)
        val reservedForActions = (if (running) 280.dp else 220.dp) * fontScale.coerceAtLeast(1f)
        val detailsMax = if (constraints.hasBoundedHeight) {
            minOf(preferredDetails, (maxHeight - reservedForActions).coerceAtLeast(72.dp))
        } else {
            preferredDetails
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            if (engineStatus is MockEngineStatus.Running) {
                SessionStatusChip(
                    text = stringResource(R.string.status_chip_running),
                    contentDescription = stringResource(R.string.status_chip_running),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = detailsMax)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(
                    text = when {
                        engineStatus is MockEngineStatus.Starting ->
                            stringResource(R.string.status_starting_short)
                        stopping -> stringResource(R.string.status_stopping)
                        pin == null -> stringResource(R.string.map_empty_pin)
                        else -> stringResource(R.string.map_selected_pin)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.testTag(PinMoverTestTags.PIN_LABEL),
                )
                if (!placeLabel.isNullOrBlank() && pin != null) {
                    Text(
                        text = placeLabel,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                if (headlineCoordinate != null) {
                    Text(
                        text = CoordinateFormatter.formatPair(headlineCoordinate),
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        modifier = Modifier.testTag(PinMoverTestTags.PIN_COORDINATE),
                    )
                } else {
                    Text(
                        text = stringResource(R.string.map_empty_pin_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (pendingMove != null) {
                    Text(
                        text = stringResource(
                            R.string.map_move_pending,
                            CoordinateFormatter.formatPair(pendingMove),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            val status = statusLine(engineStatus)
            Text(
                text = status,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(PinMoverTestTags.STATUS),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                FilledTonalIconButton(
                    onClick = onEnterCoordinates,
                    modifier = Modifier.testTag(PinMoverTestTags.ENTER_COORDINATES),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditLocationAlt,
                        contentDescription = stringResource(R.string.enter_coordinates),
                    )
                }
                TextButton(
                    onClick = onEnterCoordinates,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.enter_coordinates))
                }
                FilledTonalIconButton(
                    onClick = onToggleFavorite,
                    enabled = pin != null,
                    modifier = Modifier.testTag(PinMoverTestTags.FAVORITE),
                ) {
                    Icon(
                        imageVector = if (favorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkAdd,
                        contentDescription = stringResource(
                            if (favorite) R.string.places_unfavorite else R.string.places_favorite,
                        ),
                    )
                }
            }
            when {
                pendingMove != null -> {
                    StartStopButton(
                        label = stringResource(R.string.move_mock_here),
                        contentDescription = stringResource(R.string.move_mock_here),
                        onClick = onConfirmMove,
                        testTag = PinMoverTestTags.MOVE_MOCK,
                    )
                    TextButton(onClick = onCancelMove, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.cancel_move))
                    }
                }
                !setupReady && !running -> StartStopButton(
                    label = stringResource(R.string.finish_setup),
                    contentDescription = stringResource(R.string.finish_setup),
                    onClick = onFinishSetup,
                    testTag = PinMoverTestTags.FINISH_SETUP,
                )
                running -> {
                    TextButton(
                        onClick = onOpenJoystick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(PinMoverTestTags.JOYSTICK_ENTRY),
                    ) {
                        Text(stringResource(R.string.joystick_entry))
                    }
                    StartStopButton(
                        label = stringResource(R.string.stop_and_restore),
                        contentDescription = stringResource(
                            R.string.stop_content_description,
                            pin?.let(CoordinateFormatter::formatPair).orEmpty(),
                        ) + ". " + status,
                        onClick = onStop,
                        stop = true,
                        loading = engineStatus is MockEngineStatus.Starting,
                        testTag = PinMoverTestTags.STOP,
                    )
                }
                else -> StartStopButton(
                    label = stringResource(R.string.start_mock_location),
                    contentDescription = stringResource(
                        R.string.start_content_description,
                        pin?.let(CoordinateFormatter::formatPair).orEmpty(),
                    ) + ". " + status,
                    onClick = onStart,
                    enabled = setupReady && pin != null && !stopping,
                    loading = stopping,
                    testTag = PinMoverTestTags.START,
                )
            }
        }
        }
    }
}

@Composable
private fun statusLine(status: MockEngineStatus): String = when (status) {
    MockEngineStatus.Idle -> stringResource(R.string.status_idle)
    is MockEngineStatus.Starting -> stringResource(R.string.status_starting_short)
    is MockEngineStatus.Running -> {
        if (status.fusedMockActive) {
            stringResource(R.string.status_running_fused_short)
        } else {
            stringResource(R.string.status_running_providers_short)
        }
    }
    MockEngineStatus.Stopping -> stringResource(R.string.status_stopping)
    MockEngineStatus.BlockedNotMockApp -> stringResource(R.string.status_blocked_mock_app)
    is MockEngineStatus.Failed -> stringResource(R.string.status_failed, status.message)
}
