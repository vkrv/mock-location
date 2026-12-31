package io.github.vkrv.pinmover.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import io.github.vkrv.pinmover.PinMoverApplication
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.domain.GeoCoordinate
import io.github.vkrv.pinmover.domain.HistoryPolicy
import io.github.vkrv.pinmover.domain.SavedPlace
import io.github.vkrv.pinmover.domain.SetupEvaluator
import io.github.vkrv.pinmover.domain.SetupIssue
import io.github.vkrv.pinmover.domain.SetupStep
import io.github.vkrv.pinmover.engine.MockEngineStatus
import io.github.vkrv.pinmover.engine.MockEngineStore
import io.github.vkrv.pinmover.map.MapPreferences
import io.github.vkrv.pinmover.service.MockLocationService
import io.github.vkrv.pinmover.setup.AndroidSetupChecker
import io.github.vkrv.pinmover.setup.SetupIntents
import io.github.vkrv.pinmover.setup.SetupPreferences
import io.github.vkrv.pinmover.ui.home.MapHomeScreen
import io.github.vkrv.pinmover.ui.places.PlacesScreen
import io.github.vkrv.pinmover.ui.settings.EmptyDestinationScreen
import io.github.vkrv.pinmover.ui.settings.LicenseScreen
import io.github.vkrv.pinmover.ui.settings.SettingsScreen
import io.github.vkrv.pinmover.ui.setup.GuidedSetupScreen
import kotlinx.coroutines.launch

private enum class AppGate {
    Setup,
    Home,
}

@Composable
fun PinMoverApp(darkTheme: Boolean = isSystemInDarkTheme()) {
    val context = LocalContext.current
    val activity = context as? android.app.Activity
    val preferences = remember { SetupPreferences(context) }
    val mapPreferences = remember { MapPreferences(context) }
    val placesRepository = remember { PinMoverApplication.repository(context) }
    val checker = remember { AndroidSetupChecker(context, preferences) }
    val scope = rememberCoroutineScope()

    var facts by remember { mutableStateOf(checker.snapshot(activity)) }
    var evaluation by remember { mutableStateOf(SetupEvaluator.evaluate(facts)) }
    var gate by rememberSaveable { mutableStateOf(initialGate(preferences, evaluation).name) }
    var setupStep by rememberSaveable { mutableStateOf(initialStep(preferences, evaluation).name) }
    var intentFailed by rememberSaveable { mutableStateOf(false) }
    var destination by rememberSaveable { mutableStateOf(HomeDestination.Map.name) }
    var licensesOpen by rememberSaveable { mutableStateOf(false) }
    var searchVisible by rememberSaveable { mutableStateOf(false) }
    var pendingStartLat by rememberSaveable { mutableStateOf<Double?>(null) }
    var pendingStartLon by rememberSaveable { mutableStateOf<Double?>(null) }
    var pinReloadNonce by rememberSaveable { mutableIntStateOf(0) }
    var currentPinLat by rememberSaveable { mutableStateOf<Double?>(null) }
    var currentPinLon by rememberSaveable { mutableStateOf<Double?>(null) }
    var currentPinLabel by rememberSaveable { mutableStateOf<String?>(null) }
    var currentPinFavorite by remember { mutableStateOf(false) }

    val engineStatus by MockEngineStore.status.collectAsStateWithLifecycle()
    val favorites by placesRepository.observeFavorites().collectAsStateWithLifecycle(emptyList())
    val history by placesRepository.observeHistory().collectAsStateWithLifecycle(emptyList())

    fun refreshSetup() {
        facts = checker.snapshot(activity)
        evaluation = SetupEvaluator.evaluate(facts)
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
            refreshSetup()
        }
    }

    fun startEngine(coordinate: GeoCoordinate) {
        refreshSetup()
        if (!evaluation.ready) {
            gate = AppGate.Setup.name
            setupStep = evaluation.firstIncompleteStep.name
            return
        }
        mapPreferences.savePin(coordinate, currentPinLabel ?: mapPreferences.lastLabel())
        scope.launch {
            placesRepository.recordHistory(
                coordinate,
                currentPinLabel ?: mapPreferences.lastLabel(),
            )
        }
        MockLocationService.start(context, coordinate)
    }

    fun selectPlace(place: SavedPlace) {
        mapPreferences.savePin(place.coordinate, place.name)
        currentPinLat = place.coordinate.latitude
        currentPinLon = place.coordinate.longitude
        currentPinLabel = place.name
        pinReloadNonce += 1
        destination = HomeDestination.Map.name
        searchVisible = false
    }

    fun refreshFavoriteFlag(coordinate: GeoCoordinate?) {
        if (coordinate == null) {
            currentPinFavorite = false
            return
        }
        scope.launch {
            currentPinFavorite = placesRepository.isFavorite(coordinate)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        preferences.locationPermissionRequested = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            preferences.notificationPermissionRequested = true
        }
        refreshSetup()
        val pending = pendingStartLat?.let { lat ->
            pendingStartLon?.let { lon -> GeoCoordinate(lat, lon) }
        }
        pendingStartLat = null
        pendingStartLon = null
        if (pending != null && evaluation.ready) {
            startEngine(pending)
        }
    }

    fun requestPermissionsThenStart(coordinate: GeoCoordinate) {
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
            startEngine(coordinate)
        } else {
            pendingStartLat = coordinate.latitude
            pendingStartLon = coordinate.longitude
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

    Box(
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
                    destination = HomeDestination.Map.name
                },
                onRefresh = { refreshSetup() },
                intentFailed = intentFailed,
                onIntentFailed = { intentFailed = true },
            )
        } else {
            val current = HomeDestination.valueOf(destination)
            PinMoverAppScaffold(
                destination = current,
                onDestination = {
                    destination = it.name
                    licensesOpen = false
                    searchVisible = false
                },
                hideNavigation = licensesOpen || searchVisible,
            ) {
                when {
                    licensesOpen -> LicenseScreen(onBack = { licensesOpen = false })
                    current == HomeDestination.Map -> MapHomeScreen(
                        darkTheme = darkTheme,
                        engineStatus = engineStatus,
                        evaluation = evaluation,
                        onStart = { coordinate ->
                            if (!evaluation.ready) {
                                openSetup(evaluation.firstIncompleteStep)
                            } else {
                                requestPermissionsThenStart(coordinate)
                            }
                        },
                        onStop = { MockLocationService.stop(context) },
                        onFinishSetup = { openSetup(evaluation.firstIncompleteStep) },
                        onFixIssue = ::handleFix,
                        onSearchVisible = { searchVisible = it },
                        pinReloadNonce = pinReloadNonce,
                        favorite = currentPinFavorite,
                        onToggleFavorite = { coordinate, label ->
                            scope.launch {
                                if (placesRepository.isFavorite(coordinate)) {
                                    placesRepository.favorites()
                                        .firstOrNull {
                                            HistoryPolicy.sameCoordinate(it.coordinate, coordinate)
                                        }
                                        ?.let { placesRepository.delete(it) }
                                } else {
                                    placesRepository.saveFavorite(coordinate, label)
                                }
                                currentPinFavorite = placesRepository.isFavorite(coordinate)
                            }
                        },
                        onPinChanged = { coordinate, label ->
                            currentPinLat = coordinate?.latitude
                            currentPinLon = coordinate?.longitude
                            currentPinLabel = label
                            refreshFavoriteFlag(coordinate)
                        },
                    )
                    current == HomeDestination.Places -> PlacesScreen(
                        favorites = favorites,
                        history = history,
                        onOpenPlace = ::selectPlace,
                        onStartPlace = { place ->
                            selectPlace(place)
                            if (!evaluation.ready) {
                                openSetup(evaluation.firstIncompleteStep)
                            } else {
                                requestPermissionsThenStart(place.coordinate)
                            }
                        },
                        onRename = { place, name ->
                            scope.launch { placesRepository.rename(place, name) }
                        },
                        onDelete = { place -> placesRepository.delete(place) },
                        onUndoDelete = { place -> placesRepository.restore(place) },
                        onGoToMap = { destination = HomeDestination.Map.name },
                    )
                    current == HomeDestination.Routes -> EmptyDestinationScreen(
                        title = stringResource(R.string.nav_routes),
                        body = stringResource(R.string.routes_empty),
                    )
                    else -> SettingsScreen(
                        onOpenSetup = { openSetup(evaluation.firstIncompleteStep) },
                        onOpenLicenses = { licensesOpen = true },
                    )
                }
            }
        }
    }
}

private fun initialGate(
    preferences: SetupPreferences,
    evaluation: io.github.vkrv.pinmover.domain.SetupEvaluation,
): AppGate {
    if (evaluation.ready) {
        preferences.markFlowFinished()
        return AppGate.Home
    }
    if (preferences.flowFinished) {
        return AppGate.Home
    }
    return AppGate.Setup
}

private fun initialStep(
    preferences: SetupPreferences,
    evaluation: io.github.vkrv.pinmover.domain.SetupEvaluation,
): SetupStep {
    if (!preferences.welcomeSeen) return SetupStep.Welcome
    return evaluation.firstIncompleteStep
}
