package com.rzr2.pinmover.ui.home

import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterCenterFocus
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.rzr2.pinmover.R
import com.rzr2.pinmover.domain.CoordinateFormatter
import com.rzr2.pinmover.domain.GeoCoordinate
import com.rzr2.pinmover.domain.PlaceSearchOutcome
import com.rzr2.pinmover.domain.SetupEvaluation
import com.rzr2.pinmover.domain.SetupIssue
import com.rzr2.pinmover.engine.InterruptReason
import com.rzr2.pinmover.engine.MockEngineStatus
import com.rzr2.pinmover.engine.MockSessionStore
import com.rzr2.pinmover.engine.PlaybackSessionState
import com.rzr2.pinmover.map.MapHttp
import com.rzr2.pinmover.map.MapPreferences
import com.rzr2.pinmover.settings.AppearancePreferences
import com.rzr2.pinmover.search.PhotonPlaceSearchClient
import com.rzr2.pinmover.search.PlaceSearchController
import com.rzr2.pinmover.ui.PinMoverTestTags
import com.rzr2.pinmover.ui.components.CoordinateEntrySheet
import com.rzr2.pinmover.ui.components.MapSearchBar
import com.rzr2.pinmover.ui.components.ReadinessBanner
import com.rzr2.pinmover.ui.components.RoutePlaybackBar
import com.rzr2.pinmover.ui.components.SelectedPinSheet
import com.rzr2.pinmover.ui.map.PinMap
import com.rzr2.pinmover.ui.search.PlaceSearchScreen
import com.rzr2.pinmover.ui.theme.PinMoverThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MapHomeScreen(
    darkTheme: Boolean,
    engineStatus: MockEngineStatus,
    evaluation: SetupEvaluation,
    onStart: (GeoCoordinate) -> Unit,
    onStop: () -> Unit,
    onFinishSetup: () -> Unit,
    onFixIssue: (SetupIssue) -> Unit,
    onSearchVisible: (Boolean) -> Unit = {},
    pinReloadNonce: Int = 0,
    favorite: Boolean = false,
    onToggleFavorite: (GeoCoordinate, String?) -> Unit = { _, _ -> },
    onPinChanged: (GeoCoordinate?, String?) -> Unit = { _, _ -> },
    playback: PlaybackSessionState? = null,
    routeWaypoints: List<GeoCoordinate> = emptyList(),
    onPlaybackRewind: () -> Unit = {},
    onPlaybackPauseResume: () -> Unit = {},
    onPlaybackFastForward: () -> Unit = {},
    onPlaybackRate: (Double) -> Unit = {},
    onPlaybackSeek: (Float) -> Unit = {},
    onPlaybackHoldScan: (com.rzr2.pinmover.engine.ScanDirection?) -> Unit = {},
    onOpenJoystick: () -> Unit = {},
) {
    val spacing = PinMoverThemeTokens.spacing
    val context = LocalContext.current
    val preferences = remember { MapPreferences(context) }
    val appearance = remember { AppearancePreferences(context) }
    val sessionStore = remember { MockSessionStore(context) }
    val searchController = remember {
        PlaceSearchController(PhotonPlaceSearchClient(MapHttp.userAgent()))
    }
    val scope = rememberCoroutineScope()
    val language = LocalLocale.current.platformLocale.language.ifBlank { "en" }
    val reducedMotion = remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }

    val restoredPin = if (appearance.keepLastPin) preferences.lastPin() else null
    var pinLat by rememberSaveable { mutableStateOf(restoredPin?.latitude) }
    var pinLon by rememberSaveable { mutableStateOf(restoredPin?.longitude) }
    var placeLabel by rememberSaveable { mutableStateOf(if (appearance.keepLastPin) preferences.lastLabel() else null) }
    var interrupted by remember { mutableStateOf(sessionStore.read().interrupted) }
    var interruptReason by remember { mutableStateOf(sessionStore.read().interruptReason) }
    var cameraLat by rememberSaveable { mutableStateOf(pinLat ?: 20.0) }
    var cameraLon by rememberSaveable { mutableStateOf(pinLon ?: 0.0) }
    var cameraZoom by rememberSaveable { mutableStateOf(if (pinLat != null) 14.0 else 2.0) }
    var recenterNonce by rememberSaveable { mutableIntStateOf(0) }
    var tilesFailed by rememberSaveable { mutableStateOf(false) }
    var tilesReady by rememberSaveable { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var coordinateOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var searchOutcome by remember { mutableStateOf<PlaceSearchOutcome>(PlaceSearchOutcome.Idle) }
    var recents by remember { mutableStateOf(preferences.recentSearches()) }
    var pendingLat by rememberSaveable { mutableStateOf<Double?>(null) }
    var pendingLon by rememberSaveable { mutableStateOf<Double?>(null) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    var reverseJob by remember { mutableStateOf<Job?>(null) }

    val pin = pinLat?.let { lat -> pinLon?.let { lon -> GeoCoordinate(lat, lon) } }
    val pendingMove = pendingLat?.let { lat -> pendingLon?.let { lon -> GeoCoordinate(lat, lon) } }
    val running = engineStatus is MockEngineStatus.Running || engineStatus is MockEngineStatus.Starting
    val playbackPin = playback?.fix?.coordinate

    fun persist(coordinate: GeoCoordinate, label: String?) {
        preferences.savePin(coordinate, label)
    }

    fun applyPin(coordinate: GeoCoordinate, label: String?, reverse: Boolean) {
        if (running) {
            pendingLat = coordinate.latitude
            pendingLon = coordinate.longitude
            return
        }
        pinLat = coordinate.latitude
        pinLon = coordinate.longitude
        placeLabel = label
        cameraLat = coordinate.latitude
        cameraLon = coordinate.longitude
        cameraZoom = 14.0
        persist(coordinate, label)
        onPinChanged(coordinate, label)
        if (reverse) {
            reverseJob?.cancel()
            reverseJob = scope.launch {
                val hit = runCatching {
                    PhotonPlaceSearchClient(MapHttp.userAgent()).reverse(coordinate, language)
                }.getOrNull()
                if (hit != null && pinLat == coordinate.latitude && pinLon == coordinate.longitude) {
                    placeLabel = hit.name
                    persist(coordinate, hit.name)
                    onPinChanged(coordinate, hit.name)
                }
            }
        }
    }

    fun runSearch(nextQuery: String) {
        query = nextQuery
        searchJob?.cancel()
        searchJob = scope.launch {
            searchOutcome = searchController.search(
                query = nextQuery,
                bias = pin ?: GeoCoordinate(cameraLat, cameraLon),
                language = language,
            )
        }
    }

    LaunchedEffect(Unit) {
        delay(30_000)
        if (!tilesReady && !tilesFailed) {
            tilesFailed = true
        }
    }

    LaunchedEffect(engineStatus) {
        val record = withContext(Dispatchers.IO) { sessionStore.read() }
        interrupted = record.interrupted
        interruptReason = record.interruptReason
    }

    LaunchedEffect(searchOpen) {
        onSearchVisible(searchOpen)
    }

    LaunchedEffect(playback?.routeId) {
        val start = playback?.fix?.coordinate ?: return@LaunchedEffect
        cameraLat = start.latitude
        cameraLon = start.longitude
        cameraZoom = 14.0
        recenterNonce += 1
    }

    LaunchedEffect(pinReloadNonce) {
        if (pinReloadNonce == 0) return@LaunchedEffect
        val restored = preferences.lastPin() ?: return@LaunchedEffect
        pinLat = restored.latitude
        pinLon = restored.longitude
        placeLabel = preferences.lastLabel()
        cameraLat = restored.latitude
        cameraLon = restored.longitude
        cameraZoom = 14.0
        pendingLat = null
        pendingLon = null
        onPinChanged(restored, preferences.lastLabel())
    }

    LaunchedEffect(pinLat, pinLon, placeLabel) {
        onPinChanged(pin, placeLabel)
    }

    if (searchOpen) {
        PlaceSearchScreen(
            query = query,
            onQueryChange = ::runSearch,
            outcome = searchOutcome,
            recentSearches = recents,
            selectedPin = pin,
            onBack = { searchOpen = false },
            onSelect = { hit ->
                preferences.rememberSearch(hit.name)
                recents = preferences.recentSearches()
                applyPin(hit.coordinate, hit.name, reverse = false)
                searchOpen = false
                query = ""
                searchOutcome = PlaceSearchOutcome.Idle
            },
            onEnterCoordinates = {
                searchOpen = false
                coordinateOpen = true
            },
            onRecent = { recent -> runSearch(recent) },
        )
        if (coordinateOpen) {
            CoordinateEntrySheet(
                initialLatitude = pinLat?.toString().orEmpty(),
                initialLongitude = pinLon?.toString().orEmpty(),
                onConfirm = { coordinate ->
                    applyPin(coordinate, null, reverse = true)
                    coordinateOpen = false
                },
                onDismiss = { coordinateOpen = false },
            )
        }
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val sheetMaxHeight = (maxHeight - 88.dp).coerceAtLeast(240.dp)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag(
                    if (tilesFailed) {
                        PinMoverTestTags.MAP_FALLBACK
                    } else {
                        PinMoverTestTags.MAP
                    },
                ),
        ) {
            if (tilesFailed) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = spacing.lg)
                        .padding(top = spacing.xl, bottom = 280.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = stringResource(R.string.map_unavailable_body),
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                    )
                }
            } else {
                PinMap(
                    darkTheme = darkTheme,
                    selectedPin = playbackPin ?: pin,
                    cameraTarget = GeoCoordinate(cameraLat, cameraLon),
                    cameraZoom = cameraZoom,
                    recenterNonce = recenterNonce,
                    reducedMotion = reducedMotion,
                    onMapClick = { coordinate -> applyPin(coordinate, null, reverse = true) },
                    onMapLongClick = { coordinate -> applyPin(coordinate, null, reverse = true) },
                    onTilesFailed = { tilesFailed = true },
                    onTilesReady = {
                        tilesReady = true
                        tilesFailed = false
                    },
                    mapContentDescription = pin?.let {
                        stringResource(R.string.map_content_description, CoordinateFormatter.formatPair(it))
                    } ?: stringResource(R.string.map_content_description_empty),
                    routeWaypoints = routeWaypoints,
                    playbackPosition = playbackPin,
                )
            }
            if (tilesReady && !tilesFailed) {
                Box(
                    modifier = Modifier
                        .size(1.dp)
                        .testTag(PinMoverTestTags.MAP_READY)
                        .semantics { contentDescription = PinMoverTestTags.MAP_READY },
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = spacing.md),
        ) {
            MapSearchBar(
                onClick = { searchOpen = true },
                modifier = Modifier.padding(top = spacing.xs),
            )
            evaluation.primaryBlockingIssue?.let { issue ->
                ReadinessBanner(
                    message = bannerMessage(issue, engineStatus),
                    actionLabel = bannerAction(issue),
                    onAction = { onFixIssue(issue) },
                    modifier = Modifier.padding(top = spacing.sm),
                )
            }
            if (interrupted && engineStatus !is MockEngineStatus.Running) {
                ReadinessBanner(
                    message = interruptMessage(interruptReason),
                    actionLabel = stringResource(R.string.session_stopped_dismiss),
                    onAction = {
                        sessionStore.consumeInterrupted()
                        interrupted = false
                    },
                    warning = true,
                    testTag = PinMoverTestTags.SESSION_STOPPED_BANNER,
                    modifier = Modifier.padding(top = spacing.sm),
                )
            }
            if (evaluation.notificationsDenied) {
                ReadinessBanner(
                    message = stringResource(R.string.banner_notifications),
                    actionLabel = stringResource(R.string.setup_open_notification_settings),
                    onAction = { onFixIssue(SetupIssue.NotificationsDenied) },
                    warning = true,
                    testTag = PinMoverTestTags.NOTIFICATION_BANNER,
                    modifier = Modifier.padding(top = spacing.sm),
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = spacing.md)
                .padding(bottom = spacing.xs),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            horizontalAlignment = Alignment.End,
        ) {
            Text(
                text = stringResource(R.string.map_attribution),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .align(Alignment.Start)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.86f))
                    .padding(horizontal = spacing.xs, vertical = spacing.xxs)
                    .testTag(PinMoverTestTags.ATTRIBUTION),
            )
            if (pin != null) {
                FilledTonalIconButton(
                    onClick = {
                        cameraLat = pin.latitude
                        cameraLon = pin.longitude
                        cameraZoom = 14.0
                        recenterNonce += 1
                    },
                    modifier = Modifier.testTag(PinMoverTestTags.RECENTER),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FilterCenterFocus,
                        contentDescription = stringResource(R.string.recenter_pin),
                    )
                }
            }
            if (playback != null && running) {
                RoutePlaybackBar(
                    session = playback,
                    onRewind = onPlaybackRewind,
                    onPauseResume = onPlaybackPauseResume,
                    onFastForward = onPlaybackFastForward,
                    onRate = onPlaybackRate,
                    onSeek = onPlaybackSeek,
                    onHoldScan = onPlaybackHoldScan,
                    onStop = onStop,
                    onOpenJoystick = onOpenJoystick,
                )
            } else {
                SelectedPinSheet(
                    modifier = Modifier.heightIn(max = sheetMaxHeight),
                    pin = pin,
                    placeLabel = placeLabel,
                    engineStatus = engineStatus,
                    setupReady = evaluation.ready,
                    pendingMove = pendingMove,
                    favorite = favorite,
                    onToggleFavorite = { pin?.let { onToggleFavorite(it, placeLabel) } },
                    onStart = { pin?.let(onStart) },
                    onStop = onStop,
                    onFinishSetup = onFinishSetup,
                    onEnterCoordinates = { coordinateOpen = true },
                    onConfirmMove = {
                        pendingMove?.let { coordinate ->
                            pinLat = coordinate.latitude
                            pinLon = coordinate.longitude
                            cameraLat = coordinate.latitude
                            cameraLon = coordinate.longitude
                            persist(coordinate, placeLabel)
                            onStart(coordinate)
                        }
                        pendingLat = null
                        pendingLon = null
                    },
                    onCancelMove = {
                        pendingLat = null
                        pendingLon = null
                    },
                    onOpenJoystick = onOpenJoystick,
                )
            }
        }
    }

    if (coordinateOpen) {
        CoordinateEntrySheet(
            initialLatitude = pinLat?.toString().orEmpty(),
            initialLongitude = pinLon?.toString().orEmpty(),
            onConfirm = { coordinate ->
                applyPin(coordinate, null, reverse = true)
                coordinateOpen = false
            },
            onDismiss = { coordinateOpen = false },
        )
    }
}

@Composable
private fun bannerMessage(issue: SetupIssue, engineStatus: MockEngineStatus): String = when (issue) {
    SetupIssue.DeveloperOptionsUnavailable -> stringResource(R.string.banner_developer_unavailable)
    SetupIssue.DeveloperOptionsOff -> stringResource(R.string.banner_developer_off)
    SetupIssue.MockMarkerMissing -> stringResource(R.string.setup_mock_missing_marker)
    SetupIssue.MockAppNotSelected -> if (engineStatus is MockEngineStatus.BlockedNotMockApp) {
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
private fun interruptMessage(reason: InterruptReason): String = when (reason) {
    InterruptReason.Reboot -> stringResource(R.string.session_stopped_reboot)
    InterruptReason.PermissionLost -> stringResource(R.string.session_stopped_permission)
    InterruptReason.LocationOff -> stringResource(R.string.session_stopped_location_off)
    InterruptReason.MockAppRevoked -> stringResource(R.string.banner_mock_revoked)
    InterruptReason.ResumeFailed,
    InterruptReason.ProcessClosed,
    InterruptReason.None,
    -> stringResource(R.string.session_stopped_closed)
}
