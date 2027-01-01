package com.rzr2.pinmover.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rzr2.pinmover.PinMoverApplication
import com.rzr2.pinmover.R
import com.rzr2.pinmover.debug.DebugLaunch
import com.rzr2.pinmover.domain.GeoCoordinate
import com.rzr2.pinmover.domain.GpxParseException
import com.rzr2.pinmover.domain.GpxParser
import com.rzr2.pinmover.domain.HistoryPolicy
import com.rzr2.pinmover.domain.SavedPlace
import com.rzr2.pinmover.domain.SavedRoute
import com.rzr2.pinmover.domain.SetupEvaluator
import com.rzr2.pinmover.setup.StartPermissions
import com.rzr2.pinmover.domain.SetupIssue
import com.rzr2.pinmover.domain.SetupStep
import com.rzr2.pinmover.engine.InterruptReason
import com.rzr2.pinmover.engine.MockEngineStatus
import com.rzr2.pinmover.engine.MockEngineStore
import com.rzr2.pinmover.engine.PlaybackStore
import com.rzr2.pinmover.engine.SessionHealth
import com.rzr2.pinmover.engine.SessionHealthIssue
import com.rzr2.pinmover.engine.SessionRestorer
import com.rzr2.pinmover.map.MapPreferences
import com.rzr2.pinmover.overlay.OverlayPermission
import com.rzr2.pinmover.overlay.OverlayPreferences
import com.rzr2.pinmover.service.MockLocationService
import com.rzr2.pinmover.setup.AndroidSetupChecker
import com.rzr2.pinmover.setup.SetupIntents
import com.rzr2.pinmover.setup.SetupPreferences
import com.rzr2.pinmover.ui.home.MapHomeScreen
import com.rzr2.pinmover.ui.overlay.OverlayRationaleScreen
import com.rzr2.pinmover.ui.places.PlacesScreen
import com.rzr2.pinmover.ui.routes.RouteEditorScreen
import com.rzr2.pinmover.ui.routes.RoutesScreen
import com.rzr2.pinmover.ui.routes.SavedRouteDraft
import com.rzr2.pinmover.ui.settings.KeepRunningScreen
import com.rzr2.pinmover.ui.settings.LicenseScreen
import com.rzr2.pinmover.ui.settings.SettingsScreen
import com.rzr2.pinmover.ui.setup.GuidedSetupScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val overlayPreferences = remember { OverlayPreferences(context) }
    val placesRepository = remember { PinMoverApplication.repository(context) }
    val routesRepository = remember { PinMoverApplication.routes(context) }
    val checker = remember { AndroidSetupChecker(context, preferences) }
    val scope = rememberCoroutineScope()

    var facts by remember { mutableStateOf(checker.snapshot(activity)) }
    var evaluation by remember { mutableStateOf(SetupEvaluator.evaluate(facts)) }
    var gate by rememberSaveable { mutableStateOf(initialGate(preferences, evaluation).name) }
    var setupStep by rememberSaveable { mutableStateOf(initialStep(preferences, evaluation).name) }
    var intentFailed by rememberSaveable { mutableStateOf(false) }
    var destination by rememberSaveable { mutableStateOf(HomeDestination.Map.name) }
    var licensesOpen by rememberSaveable { mutableStateOf(false) }
    var keepRunningOpen by rememberSaveable { mutableStateOf(false) }
    var searchVisible by rememberSaveable { mutableStateOf(false) }
    var pendingStartLat by rememberSaveable { mutableStateOf<Double?>(null) }
    var pendingStartLon by rememberSaveable { mutableStateOf<Double?>(null) }
    var pinReloadNonce by rememberSaveable { mutableIntStateOf(0) }
    var currentPinLat by rememberSaveable { mutableStateOf<Double?>(null) }
    var currentPinLon by rememberSaveable { mutableStateOf<Double?>(null) }
    var currentPinLabel by rememberSaveable { mutableStateOf<String?>(null) }
    var currentPinFavorite by remember { mutableStateOf(false) }
    var routeEditorOpen by rememberSaveable { mutableStateOf(false) }
    var editingRouteId by rememberSaveable { mutableStateOf(0L) }
    var importError by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingRouteStart by remember { mutableStateOf<SavedRoute?>(null) }
    var activeRouteWaypoints by remember { mutableStateOf<List<GeoCoordinate>>(emptyList()) }
    var overlayRationaleOpen by rememberSaveable { mutableStateOf(false) }
    var pendingJoystickAfterOverlay by rememberSaveable { mutableStateOf(false) }

    // Engine status must update the sheet even if lifecycle collection stalls
    // after Stop while MapLibre keeps the last frame on screen.
    val engineStatus by MockEngineStore.status.collectAsState()
    val playback by PlaybackStore.state.collectAsStateWithLifecycle()
    val favorites by placesRepository.observeFavorites().collectAsStateWithLifecycle(emptyList())
    val history by placesRepository.observeHistory().collectAsStateWithLifecycle(emptyList())
    val routes by routesRepository.observeRoutes().collectAsStateWithLifecycle(emptyList())
    val editingRoute = routes.firstOrNull { it.id == editingRouteId }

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
                scope.launch(Dispatchers.IO) {
                    SessionRestorer.onVisibleLaunch(context)
                }
                val latest = checker.snapshot(activity)
                val running = MockEngineStore.current() is MockEngineStatus.Running ||
                    MockEngineStore.current() is MockEngineStatus.Starting
                if (running) {
                    when (
                        SessionHealth.evaluate(
                            mockAppSelected = latest.mockLocationAppSelected,
                            coarseLocationGranted = latest.coarseLocationGranted,
                            deviceLocationEnabled = latest.deviceLocationEnabled,
                        )
                    ) {
                        SessionHealthIssue.MockAppRevoked -> {
                            MockLocationService.stop(context)
                            scope.launch(Dispatchers.IO) {
                                SessionRestorer.interrupt(context, InterruptReason.MockAppRevoked)
                            }
                        }
                        SessionHealthIssue.LocationPermissionLost -> {
                            MockLocationService.stop(context)
                            scope.launch(Dispatchers.IO) {
                                SessionRestorer.interrupt(context, InterruptReason.PermissionLost)
                            }
                        }
                        SessionHealthIssue.DeviceLocationOff -> {
                            MockLocationService.stop(context)
                            scope.launch(Dispatchers.IO) {
                                SessionRestorer.interrupt(context, InterruptReason.LocationOff)
                            }
                        }
                        SessionHealthIssue.Healthy -> Unit
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && pendingJoystickAfterOverlay) {
                if (OverlayPermission.canDraw(context)) {
                    overlayRationaleOpen = false
                    pendingJoystickAfterOverlay = false
                    MockLocationService.startJoystick(context)
                    MockLocationService.notifyOverlaysChanged(context)
                }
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

    fun startRouteSession(route: SavedRoute) {
        refreshSetup()
        if (!evaluation.ready) {
            gate = AppGate.Setup.name
            setupStep = evaluation.firstIncompleteStep.name
            return
        }
        activeRouteWaypoints = route.playbackWaypoints()
        destination = HomeDestination.Map.name
        routeEditorOpen = false
        MockLocationService.startRoute(
            context = context,
            routeId = route.id,
            name = route.name,
            waypoints = route.waypoints,
            speedMps = route.speedMps,
            loop = route.loop,
            reverse = route.reverse,
        )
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
    ) { result ->
        if (result.containsKey(Manifest.permission.ACCESS_COARSE_LOCATION)) {
            preferences.locationPermissionRequested = true
        }
        refreshSetup()
        val pending = pendingStartLat?.let { lat ->
            pendingStartLon?.let { lon -> GeoCoordinate(lat, lon) }
        }
        pendingStartLat = null
        pendingStartLon = null
        val pendingRoute = pendingRouteStart
        pendingRouteStart = null
        if (pendingRoute != null && evaluation.ready) {
            startRouteSession(pendingRoute)
        } else if (pending != null && evaluation.ready) {
            startEngine(pending)
        }
    }

    val gpxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val parsed = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        GpxParser.parse(stream)
                    } ?: throw GpxParseException("This file could not be opened.")
                }
                val saved = routesRepository.save(
                    name = parsed.name ?: "Imported route",
                    waypoints = parsed.waypoints,
                    speedMps = 1.4,
                    loop = false,
                    reverse = false,
                )
                importError = null
                editingRouteId = saved.id
                routeEditorOpen = true
                destination = HomeDestination.Routes.name
            } catch (error: Exception) {
                importError = error.message ?: "This file is not valid GPX."
                destination = HomeDestination.Routes.name
                routeEditorOpen = false
            }
        }
    }

    LaunchedEffect(Unit) {
        if (DebugLaunch.gpxError != null) {
            importError = DebugLaunch.gpxError
            destination = HomeDestination.Routes.name
        }
        if (DebugLaunch.openRoutes || DebugLaunch.seedRoute || DebugLaunch.startRoute) {
            destination = HomeDestination.Routes.name
        }
        if (DebugLaunch.seedRoute || DebugLaunch.startRoute) {
            val existing = routesRepository.routes().firstOrNull { it.name == DEMO_ROUTE_NAME }
            val route = existing ?: routesRepository.save(
                name = DEMO_ROUTE_NAME,
                waypoints = DEMO_ROUTE_WAYPOINTS,
                speedMps = 13.0,
                loop = false,
                reverse = false,
            )
            if (DebugLaunch.seedRoute && !DebugLaunch.startRoute) {
                editingRouteId = route.id
                routeEditorOpen = true
            }
            if (DebugLaunch.startRoute) {
                startRouteSession(route)
                delay(900)
                DebugLaunch.playbackRate?.let { MockLocationService.setRate(context, it) }
                if (DebugLaunch.playbackPaused) {
                    MockLocationService.pause(context)
                }
                if (DebugLaunch.widgetCollapsed) {
                    overlayPreferences.widgetCollapsed = true
                    MockLocationService.notifyOverlaysChanged(context)
                }
            }
        }
        if (DebugLaunch.overlayRationale) {
            overlayRationaleOpen = true
        }
    }

    fun requestJoystick() {
        if (!OverlayPermission.canDraw(context)) {
            overlayRationaleOpen = true
            pendingJoystickAfterOverlay = true
            return
        }
        MockLocationService.startJoystick(context)
    }

    fun neededPermissions(): List<String> = StartPermissions.neededToStart(
        locationGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED,
    )

    fun requestPermissionsThenStart(coordinate: GeoCoordinate) {
        val needed = neededPermissions()
        if (needed.isEmpty()) {
            startEngine(coordinate)
        } else {
            pendingStartLat = coordinate.latitude
            pendingStartLon = coordinate.longitude
            pendingRouteStart = null
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    LaunchedEffect(evaluation.ready) {
        if (DebugLaunch.startJoystick) {
            delay(400)
            val pin = mapPreferences.lastPin() ?: GeoCoordinate(48.8584, 2.2945)
            if (MockEngineStore.current() !is MockEngineStatus.Running) {
                mapPreferences.savePin(pin, mapPreferences.lastLabel())
                requestPermissionsThenStart(pin)
                delay(900)
            }
            requestJoystick()
        }
        val host = activity as? com.rzr2.pinmover.MainActivity
        if (host?.tileStart == true) {
            val pin = mapPreferences.lastPin()
            if (pin != null && evaluation.ready) {
                requestPermissionsThenStart(pin)
            }
        }
    }

    fun requestPermissionsThenStartRoute(route: SavedRoute) {
        val needed = neededPermissions()
        if (needed.isEmpty()) {
            startRouteSession(route)
        } else {
            pendingRouteStart = route
            pendingStartLat = null
            pendingStartLon = null
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    fun persistDraft(draft: SavedRouteDraft, thenStart: Boolean) {
        scope.launch {
            val saved = routesRepository.save(
                name = draft.name,
                waypoints = draft.waypoints,
                speedMps = draft.speedMps,
                loop = draft.loop,
                reverse = draft.reverse,
                id = draft.id,
            )
            routeEditorOpen = false
            editingRouteId = 0L
            if (thenStart) {
                if (!evaluation.ready) {
                    gate = AppGate.Setup.name
                    setupStep = evaluation.firstIncompleteStep.name
                    preferences.markWelcomeSeen()
                } else {
                    requestPermissionsThenStartRoute(saved)
                }
            }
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
        BackHandler(enabled = routeEditorOpen) {
            routeEditorOpen = false
            editingRouteId = 0L
        }
        BackHandler(enabled = overlayRationaleOpen) {
            overlayRationaleOpen = false
            pendingJoystickAfterOverlay = false
        }
        BackHandler(enabled = licensesOpen) { licensesOpen = false }
        BackHandler(enabled = keepRunningOpen) { keepRunningOpen = false }
        if (overlayRationaleOpen) {
            OverlayRationaleScreen(
                onAllow = {
                    pendingJoystickAfterOverlay = pendingJoystickAfterOverlay || overlayPreferences.joystickEnabled
                    SetupIntents.launch(context, OverlayPermission.settingsIntent(context))
                },
                onNotNow = {
                    overlayRationaleOpen = false
                    pendingJoystickAfterOverlay = false
                },
            )
        } else if (gate == AppGate.Setup.name) {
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
                    keepRunningOpen = false
                    searchVisible = false
                },
                hideNavigation = licensesOpen || keepRunningOpen || searchVisible || routeEditorOpen,
            ) {
                when {
                    licensesOpen -> LicenseScreen(onBack = { licensesOpen = false })
                    keepRunningOpen -> KeepRunningScreen(onBack = { keepRunningOpen = false })
                    routeEditorOpen -> RouteEditorScreen(
                        darkTheme = darkTheme,
                        initial = editingRoute,
                        seedWaypoints = if (editingRoute == null && DebugLaunch.seedRoute) {
                            DEMO_ROUTE_WAYPOINTS
                        } else {
                            emptyList()
                        },
                        onBack = {
                            routeEditorOpen = false
                            editingRouteId = 0L
                        },
                        onSave = { persistDraft(it, thenStart = false) },
                        onStart = { persistDraft(it, thenStart = true) },
                        onImportGpx = { gpxLauncher.launch(arrayOf("*/*")) },
                    )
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
                        playback = playback,
                        routeWaypoints = if (playback != null) activeRouteWaypoints else emptyList(),
                        onPlaybackRewind = { MockLocationService.rewind(context) },
                        onPlaybackPauseResume = {
                            if (playback?.fix?.paused == true) {
                                MockLocationService.resume(context)
                            } else {
                                MockLocationService.pause(context)
                            }
                        },
                        onPlaybackFastForward = { MockLocationService.fastForward(context) },
                        onPlaybackRate = { MockLocationService.setRate(context, it) },
                        onPlaybackSeek = { MockLocationService.seekProgress(context, it) },
                        onPlaybackHoldScan = { MockLocationService.holdScan(context, it) },
                        onOpenJoystick = { requestJoystick() },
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
                    current == HomeDestination.Routes -> RoutesScreen(
                        routes = routes,
                        importError = importError,
                        onNewRoute = {
                            editingRouteId = 0L
                            routeEditorOpen = true
                        },
                        onImportGpx = { gpxLauncher.launch(arrayOf("*/*")) },
                        onOpenRoute = { route ->
                            editingRouteId = route.id
                            routeEditorOpen = true
                        },
                        onStartRoute = { route ->
                            if (!evaluation.ready) {
                                openSetup(evaluation.firstIncompleteStep)
                            } else {
                                requestPermissionsThenStartRoute(route)
                            }
                        },
                        onDelete = { route -> routesRepository.delete(route) },
                        onUndoDelete = { route -> routesRepository.restore(route) },
                        onDismissImportError = { importError = null },
                    )
                    else -> SettingsScreen(
                        evaluation = evaluation,
                        onOpenSetup = { openSetup(evaluation.firstIncompleteStep) },
                        onOpenLicenses = { licensesOpen = true },
                        onOpenKeepRunning = { keepRunningOpen = true },
                        onFixIssue = ::handleFix,
                        onRequestOverlay = { overlayRationaleOpen = true },
                    )
                }
            }
        }
    }
}

private fun initialGate(
    preferences: SetupPreferences,
    evaluation: com.rzr2.pinmover.domain.SetupEvaluation,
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
    evaluation: com.rzr2.pinmover.domain.SetupEvaluation,
): SetupStep {
    if (!preferences.welcomeSeen) return SetupStep.Welcome
    return evaluation.firstIncompleteStep
}

private const val DEMO_ROUTE_NAME = "Seine loop"

private val DEMO_ROUTE_WAYPOINTS = listOf(
    GeoCoordinate(48.8584, 2.2945),
    GeoCoordinate(48.8602, 2.2978),
    GeoCoordinate(48.8616, 2.2939),
    GeoCoordinate(48.8584, 2.2945),
)
