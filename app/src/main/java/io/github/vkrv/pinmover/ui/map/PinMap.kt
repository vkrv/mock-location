package io.github.vkrv.pinmover.ui.map

import android.graphics.Color as AndroidColor
import android.view.Gravity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.vkrv.pinmover.domain.GeoCoordinate
import io.github.vkrv.pinmover.domain.MapEndpoints
import io.github.vkrv.pinmover.map.MapHttp
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import kotlin.math.roundToInt
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

private val PinWidth = 40.dp
private val PinHeight = 52.dp
private val PinSheetClearance = 280.dp

@Composable
fun PinMap(
    darkTheme: Boolean,
    selectedPin: GeoCoordinate?,
    cameraTarget: GeoCoordinate?,
    cameraZoom: Double,
    recenterNonce: Int,
    reducedMotion: Boolean,
    onMapClick: (GeoCoordinate) -> Unit,
    onMapLongClick: (GeoCoordinate) -> Unit,
    onTilesFailed: () -> Unit,
    onTilesReady: () -> Unit,
    modifier: Modifier = Modifier,
    mapContentDescription: String,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentClick by rememberUpdatedState(onMapClick)
    val currentLongClick by rememberUpdatedState(onMapLongClick)
    val currentTilesFailed by rememberUpdatedState(onTilesFailed)
    val currentTilesReady by rememberUpdatedState(onTilesReady)
    val currentPin by rememberUpdatedState(selectedPin)
    val mapView = remember {
        MapHttp.install(context)
        val options = MapLibreMapOptions.createFromAttributes(context)
            .textureMode(true)
            .attributionEnabled(true)
            .logoEnabled(false)
            .compassEnabled(false)
            .rotateGesturesEnabled(false)
            .tiltGesturesEnabled(false)
            .attributionGravity(Gravity.BOTTOM or Gravity.START)
        MapView(context, options).apply {
            setBackgroundColor(mapLoadColor(darkTheme))
        }
    }
    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReady by remember { mutableStateOf(false) }
    var pinScreen by remember { mutableStateOf<Offset?>(null) }

    fun updatePinScreen() {
        val map = mapRef
        val pin = currentPin
        pinScreen = if (map == null || pin == null || !styleReady) {
            null
        } else {
            val point = map.projection.toScreenLocation(LatLng(pin.latitude, pin.longitude))
            Offset(point.x, point.y)
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        mapView.onCreate(null)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            mapView.onStart()
        }
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            mapView.onResume()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    DisposableEffect(mapView) {
        val failListener = MapView.OnDidFailLoadingMapListener {
            currentTilesFailed()
        }
        mapView.addOnDidFailLoadingMapListener(failListener)
        val renderedListener = MapView.OnDidFinishRenderingMapListener { fully ->
            if (fully) {
                currentTilesReady()
            }
        }
        mapView.addOnDidFinishRenderingMapListener(renderedListener)
        onDispose {
            mapView.removeOnDidFailLoadingMapListener(failListener)
            mapView.removeOnDidFinishRenderingMapListener(renderedListener)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = {
                mapView.getMapAsync { map ->
                    mapRef = map
                    map.uiSettings.isAttributionEnabled = true
                    map.uiSettings.isLogoEnabled = false
                    map.uiSettings.setAttributionMargins(16, 0, 0, 280)
                    map.addOnMapClickListener { latLng ->
                        currentClick(GeoCoordinate(latLng.latitude, latLng.longitude))
                        true
                    }
                    map.addOnMapLongClickListener { latLng ->
                        currentLongClick(GeoCoordinate(latLng.latitude, latLng.longitude))
                        true
                    }
                    map.addOnCameraMoveListener { updatePinScreen() }
                    map.addOnCameraIdleListener { updatePinScreen() }
                }
                mapView
            },
            modifier = Modifier
                .fillMaxSize()
                .testTag(PinMoverTestTags.MAP)
                .semantics { contentDescription = mapContentDescription },
        )

        val screen = pinScreen
        if (screen != null) {
            val pinWidthPx = with(density) { PinWidth.toPx() }
            val pinHeightPx = with(density) { PinHeight.toPx() }
            Canvas(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (screen.x - pinWidthPx / 2f).roundToInt(),
                            (screen.y - pinHeightPx).roundToInt(),
                        )
                    }
                    .size(PinWidth, PinHeight)
                    .testTag(PinMoverTestTags.MAP_PIN),
            ) {
                val path = Path().apply {
                    val cx = size.width / 2f
                    val top = size.height * 0.08f
                    val bottom = size.height * 0.96f
                    moveTo(cx, bottom)
                    cubicTo(cx - size.width * 0.42f, size.height * 0.62f, cx - size.width * 0.38f, top, cx, top)
                    cubicTo(cx + size.width * 0.38f, top, cx + size.width * 0.42f, size.height * 0.62f, cx, bottom)
                    close()
                }
                drawPath(path, Color(0xFF0F6E6B))
                drawPath(path, Color(0xFFF4F1EA), style = Stroke(width = 3.dp.toPx()))
                drawCircle(
                    color = Color(0xFFF4F1EA),
                    radius = size.width * 0.14f,
                    center = Offset(size.width / 2f, size.height * 0.36f),
                )
            }
        }
    }

    val styleUrl = MapEndpoints.styleUrl(darkTheme)
    LaunchedEffect(mapRef, styleUrl) {
        val map = mapRef ?: return@LaunchedEffect
        styleReady = false
        pinScreen = null
        map.setStyle(Style.Builder().fromUri(styleUrl)) { style ->
            if (darkTheme) {
                DarkMapStyle.apply(style)
            }
            styleReady = true
            map.uiSettings.isAttributionEnabled = true
            updatePinScreen()
        }
    }

    LaunchedEffect(darkTheme) {
        mapView.setBackgroundColor(mapLoadColor(darkTheme))
    }

    LaunchedEffect(mapRef, styleReady, selectedPin) {
        val map = mapRef ?: return@LaunchedEffect
        if (!styleReady) return@LaunchedEffect
        val bottomPadding = if (selectedPin != null) {
            with(density) { PinSheetClearance.roundToPx() }
        } else {
            0
        }
        map.setPadding(0, 0, 0, bottomPadding)
        updatePinScreen()
    }

    LaunchedEffect(mapRef, styleReady, cameraTarget, cameraZoom, recenterNonce, selectedPin) {
        val map = mapRef ?: return@LaunchedEffect
        if (!styleReady) return@LaunchedEffect
        val target = cameraTarget ?: GeoCoordinate(20.0, 0.0)
        val update = CameraUpdateFactory.newCameraPosition(
            CameraPosition.Builder()
                .target(LatLng(target.latitude, target.longitude))
                .zoom(cameraZoom)
                .build(),
        )
        if (reducedMotion) {
            map.moveCamera(update)
        } else {
            map.animateCamera(update, 300)
        }
        updatePinScreen()
    }
}

internal fun mapLoadColor(darkTheme: Boolean): Int =
    if (darkTheme) AndroidColor.parseColor("#1B2428") else AndroidColor.parseColor("#F4F1EA")
