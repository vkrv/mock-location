package io.github.vkrv.pinmover.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.domain.CoordinateError
import io.github.vkrv.pinmover.domain.CoordinateParseResult
import io.github.vkrv.pinmover.domain.CoordinateParser
import io.github.vkrv.pinmover.domain.GeoCoordinate
import io.github.vkrv.pinmover.domain.SetupEvaluator
import io.github.vkrv.pinmover.domain.SetupIssue
import io.github.vkrv.pinmover.domain.SetupStep
import io.github.vkrv.pinmover.engine.MockEngineStatus
import io.github.vkrv.pinmover.engine.MockEngineStore
import io.github.vkrv.pinmover.service.MockLocationService
import io.github.vkrv.pinmover.setup.AndroidSetupChecker
import io.github.vkrv.pinmover.setup.SetupIntents
import io.github.vkrv.pinmover.setup.SetupPreferences
import io.github.vkrv.pinmover.ui.home.EngineHomeScreen
import io.github.vkrv.pinmover.ui.setup.GuidedSetupScreen

private enum class AppGate {
    Setup,
    Home,
}

@Composable
fun PinMoverApp() {
    val context = LocalContext.current
    val activity = context as? android.app.Activity
    val preferences = remember { SetupPreferences(context) }
    val checker = remember { AndroidSetupChecker(context, preferences) }

    var facts by remember { mutableStateOf(checker.snapshot(activity)) }
    var evaluation by remember { mutableStateOf(SetupEvaluator.evaluate(facts)) }
    var gate by rememberSaveable { mutableStateOf(initialGate(preferences, evaluation).name) }
    var setupStep by rememberSaveable { mutableStateOf(initialStep(preferences, evaluation).name) }
    var intentFailed by rememberSaveable { mutableStateOf(false) }
    var mockAppRevoked by rememberSaveable { mutableStateOf(false) }

    var latitude by rememberSaveable { mutableStateOf("") }
    var longitude by rememberSaveable { mutableStateOf("") }
    var resultMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var resultIsError by rememberSaveable { mutableStateOf(false) }
    var pendingStart by rememberSaveable { mutableStateOf(false) }

    val engineStatus by MockEngineStore.status.collectAsStateWithLifecycle()

    val emptyMessage = stringResource(R.string.error_empty)
    val notANumberMessage = stringResource(R.string.error_not_a_number)
    val latitudeRangeMessage = stringResource(R.string.error_latitude_range)
    val longitudeRangeMessage = stringResource(R.string.error_longitude_range)
    val permissionDeniedMessage = stringResource(R.string.error_location_permission)
    val locationDisabledMessage = stringResource(R.string.error_location_disabled)
    val blockedStartMessage = stringResource(R.string.home_blocked_start)

    fun refreshSetup() {
        val previousMockSelected = facts.mockLocationAppSelected
        facts = checker.snapshot(activity)
        evaluation = SetupEvaluator.evaluate(facts)
        if (previousMockSelected && !facts.mockLocationAppSelected) {
            mockAppRevoked = true
        }
        if (facts.mockLocationAppSelected) {
            mockAppRevoked = false
        }
        intentFailed = false
        val currentStep = SetupStep.valueOf(setupStep)
        if (gate == AppGate.Setup.name &&
            currentStep != SetupStep.Welcome &&
            currentStep != SetupStep.Ready &&
            SetupEvaluator.isComplete(currentStep, facts)
        ) {
            setupStep = SetupEvaluator.skipCompleted(currentStep, facts).name
        }
        if (evaluation.ready && !preferences.flowFinished && preferences.welcomeSeen) {
            setupStep = SetupStep.Ready.name
        }
        if (evaluation.ready && preferences.flowFinished) {
            gate = AppGate.Home.name
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshSetup()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(engineStatus) {
        if (engineStatus is MockEngineStatus.BlockedNotMockApp) {
            mockAppRevoked = true
            refreshSetup()
        }
    }

    fun parseOrError(): GeoCoordinate? {
        return when (val parsed = CoordinateParser.parse(latitude, longitude)) {
            is CoordinateParseResult.Success -> {
                resultIsError = false
                resultMessage = null
                parsed.coordinate
            }
            is CoordinateParseResult.Failure -> {
                resultIsError = true
                resultMessage = when (parsed.error) {
                    CoordinateError.EMPTY -> emptyMessage
                    CoordinateError.NOT_A_NUMBER -> notANumberMessage
                    CoordinateError.LATITUDE_OUT_OF_RANGE -> latitudeRangeMessage
                    CoordinateError.LONGITUDE_OUT_OF_RANGE -> longitudeRangeMessage
                }
                null
            }
        }
    }

    fun startEngine(coordinate: GeoCoordinate) {
        refreshSetup()
        if (!evaluation.ready) {
            resultIsError = true
            resultMessage = blockedStartMessage
            gate = AppGate.Setup.name
            setupStep = evaluation.firstIncompleteStep.name
            return
        }
        if (!facts.deviceLocationEnabled) {
            resultIsError = true
            resultMessage = locationDisabledMessage
            return
        }
        MockLocationService.start(context, coordinate)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        preferences.locationPermissionRequested = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            preferences.notificationPermissionRequested = true
        }
        refreshSetup()
        val locationGranted = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
        if (pendingStart) {
            pendingStart = false
            if (!locationGranted) {
                resultIsError = true
                resultMessage = permissionDeniedMessage
            } else {
                parseOrError()?.let(::startEngine)
            }
        }
    }

    fun requestPermissionsThenStart() {
        val needed = buildList {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (needed.isEmpty()) {
            parseOrError()?.let(::startEngine)
        } else {
            pendingStart = true
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    fun openSetup(step: SetupStep) {
        gate = AppGate.Setup.name
        setupStep = step.name
        preferences.markWelcomeSeen()
    }

    fun handleFix(issue: SetupIssue) {
        when (issue) {
            SetupIssue.DeveloperOptionsUnavailable -> openSetup(SetupStep.DeveloperOptions)
            SetupIssue.DeveloperOptionsOff -> {
                if (!SetupIntents.launch(context, SetupIntents.aboutPhone())) {
                    openSetup(SetupStep.DeveloperOptions)
                }
            }
            SetupIssue.MockMarkerMissing,
            SetupIssue.MockAppNotSelected,
            -> {
                if (!facts.developerOptionsReachable ||
                    !SetupIntents.launch(context, SetupIntents.developerOptions())
                ) {
                    openSetup(SetupStep.MockLocationApp)
                }
            }
            SetupIssue.LocationPermissionDenied -> openSetup(SetupStep.LocationPermission)
            SetupIssue.LocationPermissionPermanentlyDenied -> {
                SetupIntents.launch(context, SetupIntents.appDetails(context.packageName))
            }
            SetupIssue.DeviceLocationOff -> {
                SetupIntents.launch(context, SetupIntents.locationSource())
            }
            SetupIssue.NotificationsDenied -> {
                SetupIntents.launch(context, SetupIntents.appNotifications(context.packageName))
            }
        }
    }

    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .fillMaxSize()
            .semantics { testTagsAsResourceId = true },
    ) {
        if (gate == AppGate.Setup.name) {
            GuidedSetupScreen(
                step = SetupStep.valueOf(setupStep),
                facts = facts,
                evaluation = evaluation,
                preferences = preferences,
                onStepChange = { setupStep = it.name },
                onFinished = {
                    refreshSetup()
                    gate = AppGate.Home.name
                },
                onRefresh = { refreshSetup() },
                intentFailed = intentFailed,
                onIntentFailed = { intentFailed = true },
            )
        } else {
            EngineHomeScreen(
                latitude = latitude,
                longitude = longitude,
                onLatitudeChange = { latitude = it },
                onLongitudeChange = { longitude = it },
                resultMessage = resultMessage,
                resultIsError = resultIsError,
                engineStatus = engineStatus,
                evaluation = evaluation,
                mockAppRevoked = mockAppRevoked || engineStatus is MockEngineStatus.BlockedNotMockApp,
                onStart = {
                    if (parseOrError() != null) {
                        if (!evaluation.ready) {
                            resultIsError = true
                            resultMessage = blockedStartMessage
                            openSetup(evaluation.firstIncompleteStep)
                        } else {
                            requestPermissionsThenStart()
                        }
                    }
                },
                onStop = { MockLocationService.stop(context) },
                onFinishSetup = { openSetup(evaluation.firstIncompleteStep) },
                onFixIssue = ::handleFix,
            )
        }
    }
}

private fun initialGate(preferences: SetupPreferences, evaluation: io.github.vkrv.pinmover.domain.SetupEvaluation): AppGate {
    if (evaluation.ready) {
        preferences.markFlowFinished()
        return AppGate.Home
    }
    if (preferences.flowFinished) {
        return AppGate.Home
    }
    return AppGate.Setup
}

private fun initialStep(preferences: SetupPreferences, evaluation: io.github.vkrv.pinmover.domain.SetupEvaluation): SetupStep {
    if (!preferences.welcomeSeen) return SetupStep.Welcome
    return evaluation.firstIncompleteStep
}
