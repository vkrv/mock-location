package io.github.vkrv.pinmover.ui.setup

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.domain.SetupEvaluation
import io.github.vkrv.pinmover.domain.SetupEvaluator
import io.github.vkrv.pinmover.domain.SetupFacts
import io.github.vkrv.pinmover.domain.SetupStep
import io.github.vkrv.pinmover.setup.DeveloperOptionsGuide
import io.github.vkrv.pinmover.setup.OemPath
import io.github.vkrv.pinmover.setup.SetupIntents
import io.github.vkrv.pinmover.setup.SetupPreferences
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import io.github.vkrv.pinmover.ui.components.PermissionRationale
import io.github.vkrv.pinmover.ui.components.SetupCheckRow
import io.github.vkrv.pinmover.ui.components.SetupInstructionCard
import io.github.vkrv.pinmover.ui.components.SetupStepScaffold
import io.github.vkrv.pinmover.ui.theme.PinMoverThemeTokens

@Composable
fun GuidedSetupScreen(
    step: SetupStep,
    facts: SetupFacts,
    evaluation: SetupEvaluation,
    preferences: SetupPreferences,
    onStepChange: (SetupStep) -> Unit,
    onFinished: () -> Unit,
    onRefresh: () -> Unit,
    intentFailed: Boolean,
    onIntentFailed: () -> Unit,
) {
    val context = LocalContext.current
    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        preferences.locationPermissionRequested = true
        onRefresh()
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        preferences.notificationPermissionRequested = true
        onRefresh()
    }

    val progress = if (step == SetupStep.Welcome) {
        null
    } else {
        stringResource(
            R.string.setup_progress,
            evaluation.numberedProgress.coerceAtLeast(SetupEvaluator.numberedProgress(step)),
            evaluation.numberedTotal,
        )
    }

    fun goBack() {
        val previous = when (step) {
            SetupStep.Welcome -> null
            SetupStep.DeveloperOptions -> SetupStep.Welcome
            SetupStep.MockLocationApp -> SetupStep.DeveloperOptions
            SetupStep.LocationPermission -> SetupStep.MockLocationApp
            SetupStep.DeviceLocation -> SetupStep.LocationPermission
            SetupStep.Notifications -> SetupStep.DeviceLocation
            SetupStep.Ready -> SetupStep.Notifications
        }
        if (previous != null) onStepChange(previous)
    }

    fun continueForward() {
        onStepChange(SetupEvaluator.stepAfter(step, facts))
    }

    when (step) {
        SetupStep.Welcome -> SetupStepScaffold(
            title = stringResource(R.string.setup_welcome_title),
            progressLabel = progress,
            onBack = null,
            primaryLabel = stringResource(R.string.setup_continue),
            onPrimary = {
                preferences.markWelcomeSeen()
                continueForward()
            },
            secondaryLabel = stringResource(R.string.setup_not_now),
            onSecondary = {
                preferences.markFlowFinished()
                onFinished()
            },
            stepTag = PinMoverTestTags.SETUP_WELCOME,
            primaryTag = PinMoverTestTags.SETUP_CONTINUE,
            secondaryTag = PinMoverTestTags.SETUP_NOT_NOW,
        ) {
            Text(
                text = stringResource(R.string.setup_welcome_body),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.testTag(PinMoverTestTags.PURPOSE),
            )
            Text(
                text = stringResource(R.string.setup_welcome_checks_heading),
                style = MaterialTheme.typography.titleMedium,
            )
            SetupInstructionCard(
                lines = listOf(
                    stringResource(R.string.setup_welcome_check_developer),
                    stringResource(R.string.setup_welcome_check_mock_app),
                    stringResource(R.string.setup_welcome_check_location),
                    stringResource(R.string.setup_welcome_check_device_location),
                    stringResource(R.string.setup_welcome_check_notifications),
                ),
            )
        }

        SetupStep.DeveloperOptions -> {
            val unavailable = !facts.developerOptionsReachable
            SetupStepScaffold(
                title = stringResource(
                    if (unavailable) {
                        R.string.setup_developer_unavailable_title
                    } else {
                        R.string.setup_developer_title
                    },
                ),
                progressLabel = stringResource(R.string.setup_progress, 1, evaluation.numberedTotal),
                onBack = ::goBack,
                primaryLabel = if (unavailable) {
                    stringResource(R.string.setup_continue)
                } else if (facts.developerOptionsEnabled) {
                    stringResource(R.string.setup_continue)
                } else {
                    stringResource(R.string.setup_open_about_phone)
                },
                onPrimary = {
                    when {
                        unavailable || facts.developerOptionsEnabled -> continueForward()
                        else -> {
                            val launched = SetupIntents.launch(context, SetupIntents.aboutPhone())
                            if (!launched) onIntentFailed()
                        }
                    }
                },
                secondaryLabel = if (!unavailable && !facts.developerOptionsEnabled) {
                    stringResource(R.string.setup_continue)
                } else {
                    null
                },
                onSecondary = if (!unavailable && !facts.developerOptionsEnabled) {
                    { continueForward() }
                } else {
                    null
                },
                statusText = when {
                    unavailable -> stringResource(R.string.setup_status_unavailable)
                    facts.developerOptionsEnabled -> stringResource(R.string.setup_status_on)
                    else -> stringResource(R.string.setup_status_off)
                },
            ) {
                if (unavailable) {
                    Text(
                        text = stringResource(R.string.setup_developer_unavailable_body),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.setup_developer_body),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = stringResource(R.string.setup_developer_pixel_path),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val oemPath = oemPathString(DeveloperOptionsGuide.pathFor(Build.MANUFACTURER))
                    if (oemPath != null) {
                        Text(
                            text = oemPath,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    SetupInstructionCard(
                        lines = listOf(
                            stringResource(R.string.setup_developer_step_1),
                            stringResource(R.string.setup_developer_step_2),
                            stringResource(R.string.setup_developer_step_3),
                        ),
                    )
                }
                if (intentFailed) {
                    Text(
                        text = stringResource(R.string.setup_developer_intent_failed),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        SetupStep.MockLocationApp -> SetupStepScaffold(
            title = stringResource(R.string.setup_mock_title),
            progressLabel = stringResource(R.string.setup_progress, 2, evaluation.numberedTotal),
            onBack = ::goBack,
            primaryLabel = if (facts.mockLocationAppSelected) {
                stringResource(R.string.setup_continue)
            } else {
                stringResource(R.string.setup_open_developer_options)
            },
            onPrimary = {
                if (facts.mockLocationAppSelected) {
                    continueForward()
                } else if (!facts.developerOptionsReachable) {
                    onIntentFailed()
                } else {
                    val launched = SetupIntents.launch(context, SetupIntents.developerOptions())
                    if (!launched) onIntentFailed()
                }
            },
            secondaryLabel = if (!facts.mockLocationAppSelected) {
                stringResource(R.string.setup_continue)
            } else {
                null
            },
            onSecondary = if (!facts.mockLocationAppSelected) {
                { continueForward() }
            } else {
                null
            },
            statusText = if (facts.mockLocationAppSelected) {
                stringResource(R.string.setup_status_checked)
            } else {
                stringResource(R.string.setup_status_not_selected)
            },
        ) {
            Text(
                text = stringResource(R.string.setup_mock_body),
                style = MaterialTheme.typography.bodyLarge,
            )
            SetupInstructionCard(
                lines = listOf(
                    stringResource(R.string.setup_mock_step_1),
                    stringResource(R.string.setup_mock_step_2),
                    stringResource(R.string.setup_mock_step_3),
                ),
            )
            if (!facts.mockLocationMarkerDeclared) {
                Text(
                    text = stringResource(R.string.setup_mock_missing_marker),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (intentFailed || !facts.developerOptionsReachable) {
                Text(
                    text = stringResource(R.string.setup_developer_intent_failed),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        SetupStep.LocationPermission -> {
            val permanentlyDenied = facts.coarseLocationPermanentlyDenied
            SetupStepScaffold(
                title = stringResource(R.string.setup_location_title),
                progressLabel = stringResource(R.string.setup_progress, 3, evaluation.numberedTotal),
                onBack = ::goBack,
                primaryLabel = when {
                    facts.coarseLocationGranted -> stringResource(R.string.setup_continue)
                    permanentlyDenied -> stringResource(R.string.setup_open_app_settings)
                    else -> stringResource(R.string.setup_allow)
                },
                onPrimary = {
                    when {
                        facts.coarseLocationGranted -> continueForward()
                        permanentlyDenied -> {
                            SetupIntents.launch(context, SetupIntents.appDetails(context.packageName))
                        }
                        else -> {
                            preferences.locationPermissionRequested = true
                            locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                        }
                    }
                },
                secondaryLabel = if (!facts.coarseLocationGranted && !permanentlyDenied) {
                    stringResource(R.string.setup_open_app_settings)
                } else {
                    null
                },
                onSecondary = if (!facts.coarseLocationGranted && !permanentlyDenied) {
                    {
                        SetupIntents.launch(context, SetupIntents.appDetails(context.packageName))
                    }
                } else {
                    null
                },
                statusText = when {
                    facts.coarseLocationGranted -> stringResource(R.string.setup_status_allowed)
                    permanentlyDenied -> stringResource(R.string.setup_status_denied)
                    else -> stringResource(R.string.setup_status_needed)
                },
            ) {
                PermissionRationale(
                    body = when {
                        facts.coarseLocationGranted -> stringResource(R.string.setup_location_body)
                        permanentlyDenied -> stringResource(R.string.setup_location_permanent_body)
                        preferences.locationPermissionRequested ->
                            stringResource(R.string.setup_location_denied_body)
                        else -> stringResource(R.string.setup_location_body)
                    },
                )
            }
        }

        SetupStep.DeviceLocation -> SetupStepScaffold(
            title = stringResource(R.string.setup_device_location_title),
            progressLabel = stringResource(R.string.setup_progress, 4, evaluation.numberedTotal),
            onBack = ::goBack,
            primaryLabel = if (facts.deviceLocationEnabled) {
                stringResource(R.string.setup_continue)
            } else {
                stringResource(R.string.setup_open_location_settings)
            },
            onPrimary = {
                if (facts.deviceLocationEnabled) {
                    continueForward()
                } else {
                    SetupIntents.launch(context, SetupIntents.locationSource())
                }
            },
            statusText = if (facts.deviceLocationEnabled) {
                stringResource(R.string.setup_status_on)
            } else {
                stringResource(R.string.setup_status_off)
            },
        ) {
            Text(
                text = stringResource(R.string.setup_device_location_body),
                style = MaterialTheme.typography.bodyLarge,
            )
        }

        SetupStep.Notifications -> SetupStepScaffold(
            title = stringResource(R.string.setup_notifications_title),
            progressLabel = stringResource(R.string.setup_progress, 5, evaluation.numberedTotal),
            onBack = ::goBack,
            primaryLabel = when {
                facts.notificationsGranted -> stringResource(R.string.setup_continue)
                facts.notificationsRequired && !preferences.notificationPermissionRequested ->
                    stringResource(R.string.setup_allow)
                else -> stringResource(R.string.setup_continue)
            },
            onPrimary = {
                when {
                    facts.notificationsGranted -> continueForward()
                    facts.notificationsRequired &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !preferences.notificationPermissionRequested -> {
                        preferences.notificationPermissionRequested = true
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    else -> continueForward()
                }
            },
            secondaryLabel = if (!facts.notificationsGranted) {
                stringResource(R.string.setup_open_notification_settings)
            } else {
                null
            },
            onSecondary = if (!facts.notificationsGranted) {
                {
                    SetupIntents.launch(context, SetupIntents.appNotifications(context.packageName))
                }
            } else {
                null
            },
            statusText = if (facts.notificationsGranted) {
                stringResource(R.string.setup_status_allowed)
            } else {
                stringResource(R.string.setup_status_denied)
            },
        ) {
            Text(
                text = stringResource(R.string.setup_notifications_body),
                style = MaterialTheme.typography.bodyLarge,
            )
            if (!facts.notificationsGranted) {
                Text(
                    text = stringResource(R.string.setup_notifications_denied_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        SetupStep.Ready -> SetupStepScaffold(
            title = stringResource(R.string.setup_ready_title),
            progressLabel = stringResource(R.string.setup_progress, 6, evaluation.numberedTotal),
            onBack = ::goBack,
            primaryLabel = stringResource(R.string.setup_go_to_map),
            onPrimary = {
                preferences.markFlowFinished()
                onFinished()
            },
            primaryEnabled = evaluation.ready,
            stepTag = PinMoverTestTags.SETUP_READY,
            primaryTag = PinMoverTestTags.SETUP_GO_TO_MAP,
            statusText = if (evaluation.ready) {
                stringResource(R.string.setup_status_ready)
            } else {
                stringResource(R.string.setup_status_needed)
            },
        ) {
            Text(
                text = stringResource(R.string.setup_ready_body),
                style = MaterialTheme.typography.bodyLarge,
            )
            val spacing = PinMoverThemeTokens.spacing
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                SetupCheckRow(
                    label = stringResource(R.string.setup_ready_developer),
                    checked = facts.developerOptionsEnabled && facts.developerOptionsReachable,
                )
                SetupCheckRow(
                    label = stringResource(R.string.setup_ready_mock_app),
                    checked = facts.mockLocationAppSelected,
                )
                SetupCheckRow(
                    label = stringResource(R.string.setup_ready_location_permission),
                    checked = facts.coarseLocationGranted,
                )
                SetupCheckRow(
                    label = stringResource(R.string.setup_ready_device_location),
                    checked = facts.deviceLocationEnabled,
                )
                SetupCheckRow(
                    label = if (facts.notificationsGranted) {
                        stringResource(R.string.setup_ready_notifications)
                    } else {
                        stringResource(R.string.setup_ready_notifications_warning)
                    },
                    checked = facts.notificationsGranted,
                    warning = !facts.notificationsGranted,
                )
            }
            if (!evaluation.ready) {
                Text(
                    text = stringResource(R.string.home_blocked_start),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun oemPathString(path: OemPath): String? = when (path) {
    OemPath.Pixel -> null
    OemPath.Samsung -> stringResource(R.string.setup_developer_samsung_path)
    OemPath.Xiaomi -> stringResource(R.string.setup_developer_xiaomi_path)
    OemPath.Huawei -> stringResource(R.string.setup_developer_huawei_path)
    OemPath.OnePlus -> stringResource(R.string.setup_developer_oneplus_path)
    OemPath.Oppo -> stringResource(R.string.setup_developer_oppo_path)
    OemPath.Vivo -> stringResource(R.string.setup_developer_vivo_path)
    OemPath.Generic -> stringResource(R.string.setup_developer_generic_path)
}
