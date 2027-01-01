package io.github.vkrv.pinmover.ui.routes

import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.domain.GeoCoordinate
import io.github.vkrv.pinmover.domain.RouteSpeed
import io.github.vkrv.pinmover.domain.RouteSpeedPreset
import io.github.vkrv.pinmover.domain.SavedRoute
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import io.github.vkrv.pinmover.ui.components.CoordinateEntrySheet
import io.github.vkrv.pinmover.ui.components.StartStopButton
import io.github.vkrv.pinmover.ui.map.PinMap
import io.github.vkrv.pinmover.ui.theme.PinMoverThemeTokens

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RouteEditorScreen(
    darkTheme: Boolean,
    initial: SavedRoute?,
    seedWaypoints: List<GeoCoordinate> = emptyList(),
    onBack: () -> Unit,
    onSave: (SavedRouteDraft) -> Unit,
    onStart: (SavedRouteDraft) -> Unit,
    onImportGpx: () -> Unit,
) {
    val spacing = PinMoverThemeTokens.spacing
    val context = LocalContext.current
    val reducedMotion = remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }
    val waypoints = remember {
        mutableStateListOf<GeoCoordinate>().also { list ->
            list.addAll(initial?.waypoints ?: seedWaypoints)
        }
    }
    val undoStack = remember { mutableStateListOf<List<GeoCoordinate>>() }
    var name by rememberSaveable { mutableStateOf(initial?.name.orEmpty()) }
    var speed by rememberSaveable { mutableDoubleStateOf(initial?.speedMps ?: RouteSpeed.WALK_MPS) }
    var loop by rememberSaveable { mutableStateOf(initial?.loop ?: false) }
    var reverse by rememberSaveable { mutableStateOf(initial?.reverse ?: false) }
    var tilesFailed by rememberSaveable { mutableStateOf(false) }
    var tilesReady by rememberSaveable { mutableStateOf(false) }
    var coordinateOpen by rememberSaveable { mutableStateOf(false) }
    val camera = waypoints.firstOrNull() ?: GeoCoordinate(48.8584, 2.2945)
    val fontScale = LocalDensity.current.fontScale
    val sheetFraction = if (fontScale >= 1.5f) 0.80f else 0.58f
    val sheetMaxHeight = (LocalConfiguration.current.screenHeightDp * sheetFraction).dp

    LaunchedEffect(Unit) {
        delay(30_000)
        if (!tilesReady && !tilesFailed) {
            tilesFailed = true
        }
    }

    fun snapshot() = waypoints.toList()

    fun pushUndo() {
        undoStack.add(snapshot())
    }

    fun draft() = SavedRouteDraft(
        id = initial?.id ?: 0L,
        name = name,
        waypoints = waypoints.toList(),
        speedMps = speed,
        loop = loop,
        reverse = reverse,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag(PinMoverTestTags.ROUTE_EDITOR),
    ) {
        if (tilesFailed) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = spacing.lg)
                    .testTag(PinMoverTestTags.MAP_FALLBACK),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = stringResource(R.string.map_unavailable_body),
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
        } else {
            PinMap(
                darkTheme = darkTheme,
                selectedPin = waypoints.lastOrNull(),
                cameraTarget = camera,
                cameraZoom = if (waypoints.isEmpty()) 12.0 else 14.0,
                recenterNonce = 0,
                reducedMotion = reducedMotion,
                onMapClick = { coordinate ->
                    pushUndo()
                    waypoints.add(coordinate)
                },
                onMapLongClick = { coordinate ->
                    pushUndo()
                    waypoints.add(coordinate)
                },
                onTilesFailed = { tilesFailed = true },
                onTilesReady = {
                    tilesReady = true
                    tilesFailed = false
                },
                mapContentDescription = stringResource(R.string.route_editor_map),
                routeWaypoints = waypoints.toList(),
                onWaypointMoved = { index, coordinate ->
                    if (index in waypoints.indices) {
                        waypoints[index] = coordinate
                    }
                },
            )
            if (tilesReady) {
                Box(
                    modifier = Modifier
                        .size(1.dp)
                        .testTag(PinMoverTestTags.MAP_READY)
                        .semantics { contentDescription = PinMoverTestTags.MAP_READY },
                )
            }
        }
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = { Text(stringResource(R.string.route_editor_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.setup_back),
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val previous = undoStack.removeLastOrNull() ?: return@IconButton
                            waypoints.clear()
                            waypoints.addAll(previous)
                        },
                        enabled = undoStack.isNotEmpty(),
                        modifier = Modifier.testTag(PinMoverTestTags.ROUTE_UNDO),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = stringResource(R.string.route_undo))
                    }
                },
                modifier = Modifier.statusBarsPadding(),
            )
            Box(modifier = Modifier.weight(1f))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = sheetMaxHeight),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 2.dp,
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
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text(stringResource(R.string.route_name_label)) },
                        )
                        Text(
                            text = stringResource(R.string.route_editor_hint, waypoints.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = { coordinateOpen = true },
                            modifier = Modifier.testTag(PinMoverTestTags.ROUTE_ADD_COORDINATES),
                        ) {
                            Text(stringResource(R.string.route_add_coordinates))
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Column(
                                modifier = Modifier.padding(spacing.sm),
                                verticalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                Text(
                                    text = stringResource(R.string.route_speed_heading),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                                ) {
                                    SpeedChip(
                                        label = stringResource(R.string.route_speed_walk),
                                        selected = RouteSpeed.presetOf(speed) == RouteSpeedPreset.Walk,
                                        tag = PinMoverTestTags.ROUTE_SPEED_WALK,
                                        onClick = { speed = RouteSpeed.WALK_MPS },
                                    )
                                    SpeedChip(
                                        label = stringResource(R.string.route_speed_cycle),
                                        selected = RouteSpeed.presetOf(speed) == RouteSpeedPreset.Cycle,
                                        tag = PinMoverTestTags.ROUTE_SPEED_CYCLE,
                                        onClick = { speed = RouteSpeed.CYCLE_MPS },
                                    )
                                    SpeedChip(
                                        label = stringResource(R.string.route_speed_drive),
                                        selected = RouteSpeed.presetOf(speed) == RouteSpeedPreset.Drive,
                                        tag = PinMoverTestTags.ROUTE_SPEED_DRIVE,
                                        onClick = { speed = RouteSpeed.DRIVE_MPS },
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.route_speed_custom, speed),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Slider(
                                    value = speed.toFloat(),
                                    onValueChange = { speed = RouteSpeed.clamp(it.toDouble()) },
                                    valueRange = RouteSpeed.MIN_MPS.toFloat()..RouteSpeed.MAX_MPS.toFloat(),
                                )
                            }
                        }
                        ToggleRow(
                            label = stringResource(R.string.route_loop),
                            body = stringResource(R.string.route_loop_body),
                            checked = loop,
                            onCheckedChange = { loop = it },
                            testTag = PinMoverTestTags.ROUTE_LOOP,
                        )
                        ToggleRow(
                            label = stringResource(R.string.route_reverse),
                            body = stringResource(R.string.route_reverse_body),
                            checked = reverse,
                            onCheckedChange = { reverse = it },
                            testTag = PinMoverTestTags.ROUTE_REVERSE,
                        )
                        TextButton(onClick = onImportGpx) {
                            Text(stringResource(R.string.routes_import_gpx))
                        }
                    }
                    StartStopButton(
                        label = stringResource(R.string.route_start),
                        contentDescription = stringResource(R.string.route_start),
                        onClick = { onStart(draft()) },
                        enabled = waypoints.size >= 2,
                        testTag = PinMoverTestTags.ROUTE_START,
                    )
                    FilledTonalButton(
                        onClick = { onSave(draft()) },
                        enabled = waypoints.size >= 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = spacing.startHeight)
                            .testTag(PinMoverTestTags.ROUTE_SAVE),
                    ) {
                        Text(stringResource(R.string.route_save))
                    }
                }
            }
        }
    }

    if (coordinateOpen) {
        CoordinateEntrySheet(
            initialLatitude = "",
            initialLongitude = "",
            onConfirm = { coordinate ->
                pushUndo()
                waypoints.add(coordinate)
                coordinateOpen = false
            },
            onDismiss = { coordinateOpen = false },
        )
    }
}

@Composable
private fun ToggleRow(
    label: String,
    body: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    val spacing = PinMoverThemeTokens.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = spacing.minTouch),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.titleSmall)
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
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
        label = { Text(label) },
        modifier = Modifier.testTag(tag),
    )
}

data class SavedRouteDraft(
    val id: Long,
    val name: String,
    val waypoints: List<GeoCoordinate>,
    val speedMps: Double,
    val loop: Boolean,
    val reverse: Boolean,
)
