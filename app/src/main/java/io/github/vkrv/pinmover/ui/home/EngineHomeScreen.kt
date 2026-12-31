package io.github.vkrv.pinmover.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.domain.CoordinateFormatter
import io.github.vkrv.pinmover.domain.SetupEvaluation
import io.github.vkrv.pinmover.domain.SetupIssue
import io.github.vkrv.pinmover.engine.MockEngineStatus
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import io.github.vkrv.pinmover.ui.components.ReadinessBanner
import io.github.vkrv.pinmover.ui.components.StartStopButton
import io.github.vkrv.pinmover.ui.theme.PinMoverThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EngineHomeScreen(
    latitude: String,
    longitude: String,
    onLatitudeChange: (String) -> Unit,
    onLongitudeChange: (String) -> Unit,
    resultMessage: String?,
    resultIsError: Boolean,
    engineStatus: MockEngineStatus,
    evaluation: SetupEvaluation,
    mockAppRevoked: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onFinishSetup: () -> Unit,
    onFixIssue: (SetupIssue) -> Unit,
) {
    val spacing = PinMoverThemeTokens.spacing
    val mockingActive = engineStatus is MockEngineStatus.Running ||
        engineStatus is MockEngineStatus.Starting ||
        engineStatus is MockEngineStatus.Stopping
    val running = engineStatus is MockEngineStatus.Running || engineStatus is MockEngineStatus.Starting

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        modifier = Modifier.testTag(PinMoverTestTags.TITLE),
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .padding(horizontal = spacing.screenCompact, vertical = spacing.xs)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = stringResource(R.string.purpose),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.testTag(PinMoverTestTags.PURPOSE),
            )
            Text(
                text = stringResource(R.string.step_notice),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            evaluation.primaryBlockingIssue?.let { issue ->
                ReadinessBanner(
                    message = bannerMessage(issue, mockAppRevoked),
                    actionLabel = bannerAction(issue),
                    onAction = {
                        onFixIssue(issue)
                    },
                )
            }
            if (evaluation.notificationsDenied) {
                ReadinessBanner(
                    message = stringResource(R.string.banner_notifications),
                    actionLabel = stringResource(R.string.setup_open_notification_settings),
                    onAction = { onFixIssue(SetupIssue.NotificationsDenied) },
                    warning = true,
                    testTag = PinMoverTestTags.NOTIFICATION_BANNER,
                )
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.status_heading),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = statusText(engineStatus),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.testTag(PinMoverTestTags.STATUS),
                    )
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Text(
                        text = stringResource(R.string.coordinate_heading),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    OutlinedTextField(
                        value = latitude,
                        onValueChange = onLatitudeChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(PinMoverTestTags.LATITUDE),
                        label = { Text(stringResource(R.string.latitude_label)) },
                        singleLine = true,
                        enabled = !mockingActive,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    OutlinedTextField(
                        value = longitude,
                        onValueChange = onLongitudeChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(PinMoverTestTags.LONGITUDE),
                        label = { Text(stringResource(R.string.longitude_label)) },
                        singleLine = true,
                        enabled = !mockingActive,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    if (!evaluation.ready && !running) {
                        StartStopButton(
                            label = stringResource(R.string.finish_setup),
                            contentDescription = stringResource(R.string.finish_setup),
                            onClick = onFinishSetup,
                            testTag = PinMoverTestTags.FINISH_SETUP,
                        )
                    } else if (running) {
                        StartStopButton(
                            label = stringResource(R.string.stop_and_restore),
                            contentDescription = stringResource(R.string.stop_and_restore),
                            onClick = onStop,
                            stop = true,
                            loading = engineStatus is MockEngineStatus.Starting,
                            testTag = PinMoverTestTags.STOP,
                        )
                    } else {
                        StartStopButton(
                            label = stringResource(R.string.start_mock_location),
                            contentDescription = stringResource(R.string.start_mock_location),
                            onClick = onStart,
                            enabled = evaluation.ready && engineStatus !is MockEngineStatus.Stopping,
                            loading = engineStatus is MockEngineStatus.Stopping,
                            testTag = PinMoverTestTags.START,
                        )
                    }
                    if (!running && evaluation.ready) {
                        StartStopButton(
                            label = stringResource(R.string.stop_mocking),
                            contentDescription = stringResource(R.string.stop_mocking),
                            onClick = onStop,
                            enabled = false,
                            stop = true,
                            testTag = PinMoverTestTags.STOP,
                        )
                    }
                    resultMessage?.let { message ->
                        Text(
                            text = message,
                            color = if (resultIsError) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.testTag(PinMoverTestTags.RESULT),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(spacing.xs))
        }
    }
}

@Composable
private fun bannerMessage(issue: SetupIssue, mockAppRevoked: Boolean): String = when (issue) {
    SetupIssue.DeveloperOptionsUnavailable -> stringResource(R.string.banner_developer_unavailable)
    SetupIssue.DeveloperOptionsOff -> stringResource(R.string.banner_developer_off)
    SetupIssue.MockMarkerMissing -> stringResource(R.string.setup_mock_missing_marker)
    SetupIssue.MockAppNotSelected -> if (mockAppRevoked) {
        stringResource(R.string.banner_mock_revoked)
    } else {
        stringResource(R.string.banner_mock_app)
    }
    SetupIssue.LocationPermissionDenied -> stringResource(R.string.banner_location_permission)
    SetupIssue.LocationPermissionPermanentlyDenied -> stringResource(R.string.banner_location_permanent)
    SetupIssue.DeviceLocationOff -> stringResource(R.string.banner_device_location)
    SetupIssue.NotificationsDenied -> stringResource(R.string.banner_notifications)
}

@Composable
private fun bannerAction(issue: SetupIssue): String = when (issue) {
    SetupIssue.DeveloperOptionsUnavailable -> stringResource(R.string.finish_setup)
    SetupIssue.DeveloperOptionsOff -> stringResource(R.string.setup_open_about_phone)
    SetupIssue.MockMarkerMissing,
    SetupIssue.MockAppNotSelected,
    -> stringResource(R.string.setup_open_developer_options)
    SetupIssue.LocationPermissionDenied -> stringResource(R.string.setup_allow)
    SetupIssue.LocationPermissionPermanentlyDenied -> stringResource(R.string.setup_open_app_settings)
    SetupIssue.DeviceLocationOff -> stringResource(R.string.setup_open_location_settings)
    SetupIssue.NotificationsDenied -> stringResource(R.string.setup_open_notification_settings)
}

@Composable
private fun statusText(status: MockEngineStatus): String = when (status) {
    MockEngineStatus.Idle -> stringResource(R.string.status_idle)
    is MockEngineStatus.Starting -> stringResource(
        R.string.status_starting,
        CoordinateFormatter.formatPair(status.coordinate),
    )
    is MockEngineStatus.Running -> {
        val pair = CoordinateFormatter.formatPair(status.coordinate)
        if (status.fusedMockActive) {
            stringResource(R.string.status_running_fused, pair)
        } else {
            stringResource(R.string.status_running_providers, pair)
        }
    }
    MockEngineStatus.Stopping -> stringResource(R.string.status_stopping)
    MockEngineStatus.BlockedNotMockApp -> stringResource(R.string.status_blocked_mock_app)
    is MockEngineStatus.Failed -> stringResource(R.string.status_failed, status.message)
}
