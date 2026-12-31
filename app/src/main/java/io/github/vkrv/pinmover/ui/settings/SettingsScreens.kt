package io.github.vkrv.pinmover.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.vkrv.pinmover.BuildConfig
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.domain.RouteSpeed
import io.github.vkrv.pinmover.overlay.OverlayPermission
import io.github.vkrv.pinmover.overlay.OverlayPreferences
import io.github.vkrv.pinmover.service.MockLocationService
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import io.github.vkrv.pinmover.ui.theme.PinMoverThemeTokens
import kotlin.math.min

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenSetup: () -> Unit,
    onOpenLicenses: () -> Unit,
    onRequestOverlay: () -> Unit = {},
) {
    val spacing = PinMoverThemeTokens.spacing
    val context = LocalContext.current
    val overlayPreferences = remember { OverlayPreferences(context) }
    var showWidget by remember { mutableStateOf(overlayPreferences.showPlaybackWidget) }
    var joystickSize by remember { mutableIntStateOf(overlayPreferences.joystickSizeDp) }
    var joystickOpacity by remember { mutableFloatStateOf(overlayPreferences.joystickOpacity) }
    var defaultSpeed by remember { mutableStateOf(overlayPreferences.defaultSpeedMps) }
    val overlayGranted = OverlayPermission.canDraw(context)
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_settings)) }) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = spacing.md)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            SettingsRow(
                title = stringResource(R.string.settings_setup),
                body = stringResource(R.string.settings_setup_body),
                onClick = onOpenSetup,
            )
            Text(
                text = stringResource(R.string.settings_mock_session),
                style = MaterialTheme.typography.titleMedium,
            )
            SettingsRow(
                title = stringResource(R.string.overlay_rationale_title),
                body = stringResource(
                    if (overlayGranted) {
                        R.string.settings_overlay_status_on
                    } else {
                        R.string.settings_overlay_status_off
                    },
                ),
                onClick = onRequestOverlay,
                testTag = PinMoverTestTags.SETTINGS_OVERLAY,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(PinMoverTestTags.SETTINGS_WIDGET),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_show_widget),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.settings_show_widget_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = showWidget,
                    onCheckedChange = { enabled ->
                        showWidget = enabled
                        overlayPreferences.showPlaybackWidget = enabled
                        if (enabled && !overlayGranted) onRequestOverlay()
                        MockLocationService.notifyOverlaysChanged(context)
                    },
                )
            }
            Text(
                text = stringResource(R.string.settings_default_speed),
                style = MaterialTheme.typography.titleMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                FilterChip(
                    selected = RouteSpeed.presetOf(defaultSpeed) == io.github.vkrv.pinmover.domain.RouteSpeedPreset.Walk,
                    onClick = {
                        defaultSpeed = RouteSpeed.WALK_MPS
                        overlayPreferences.defaultSpeedMps = defaultSpeed
                    },
                    label = { Text(stringResource(R.string.route_speed_walk)) },
                )
                FilterChip(
                    selected = RouteSpeed.presetOf(defaultSpeed) == io.github.vkrv.pinmover.domain.RouteSpeedPreset.Cycle,
                    onClick = {
                        defaultSpeed = RouteSpeed.CYCLE_MPS
                        overlayPreferences.defaultSpeedMps = defaultSpeed
                    },
                    label = { Text(stringResource(R.string.route_speed_cycle)) },
                )
                FilterChip(
                    selected = RouteSpeed.presetOf(defaultSpeed) == io.github.vkrv.pinmover.domain.RouteSpeedPreset.Drive,
                    onClick = {
                        defaultSpeed = RouteSpeed.DRIVE_MPS
                        overlayPreferences.defaultSpeedMps = defaultSpeed
                    },
                    label = { Text(stringResource(R.string.route_speed_drive)) },
                )
            }
            Text(
                text = stringResource(R.string.settings_joystick_size),
                style = MaterialTheme.typography.titleMedium,
            )
            Slider(
                value = joystickSize.toFloat(),
                onValueChange = {
                    joystickSize = it.toInt()
                    overlayPreferences.joystickSizeDp = joystickSize
                },
                onValueChangeFinished = { MockLocationService.notifyOverlaysChanged(context) },
                valueRange = 96f..168f,
                modifier = Modifier.testTag(PinMoverTestTags.SETTINGS_JOYSTICK_SIZE),
            )
            Text(
                text = stringResource(R.string.settings_joystick_opacity),
                style = MaterialTheme.typography.titleMedium,
            )
            Slider(
                value = joystickOpacity,
                onValueChange = {
                    joystickOpacity = it
                    overlayPreferences.joystickOpacity = joystickOpacity
                },
                onValueChangeFinished = { MockLocationService.notifyOverlaysChanged(context) },
                valueRange = 0.45f..1f,
                modifier = Modifier.testTag(PinMoverTestTags.SETTINGS_JOYSTICK_OPACITY),
            )
            JoystickPreview(sizeDp = joystickSize, opacity = joystickOpacity)
            SettingsRow(
                title = stringResource(R.string.settings_privacy),
                body = stringResource(R.string.settings_privacy_body),
            )
            SettingsRow(
                title = stringResource(R.string.settings_licenses),
                body = stringResource(R.string.settings_licenses_body),
                onClick = onOpenLicenses,
                testTag = PinMoverTestTags.LICENSES,
            )
            SettingsRow(
                title = stringResource(R.string.settings_about),
                body = stringResource(R.string.settings_about_body, BuildConfig.VERSION_NAME),
            )
        }
    }
}

@Composable
private fun JoystickPreview(
    sizeDp: Int,
    opacity: Float,
) {
    val ring = MaterialTheme.colorScheme.primary
    val knob = MaterialTheme.colorScheme.primaryContainer
    val description = stringResource(R.string.settings_joystick_preview)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(PinMoverTestTags.SETTINGS_JOYSTICK_PREVIEW),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = opacity),
            tonalElevation = 2.dp,
        ) {
            Canvas(
                modifier = Modifier
                    .padding(12.dp)
                    .size(sizeDp.dp)
                    .semantics { contentDescription = description },
            ) {
                val radius = min(size.width, size.height) / 2f
                drawCircle(color = ring.copy(alpha = 0.18f), radius = radius)
                drawCircle(color = ring, radius = radius, style = Stroke(width = 4f))
                drawCircle(color = knob, radius = radius * 0.34f)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicenseScreen(onBack: () -> Unit) {
    val spacing = PinMoverThemeTokens.spacing
    val context = LocalContext.current
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag(PinMoverTestTags.LICENSE_SCREEN),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_licenses)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.setup_back),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = spacing.md)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Text(
                text = stringResource(R.string.license_map),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = stringResource(R.string.license_search),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = stringResource(R.string.license_maplibre),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = stringResource(R.string.license_osm_link),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = spacing.minTouch)
                    .clickable {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.openstreetmap.org/copyright")),
                        )
                    },
            )
        }
    }
}

@Composable
fun EmptyDestinationScreen(
    title: String,
    body: String,
) {
    val spacing = PinMoverThemeTokens.spacing
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(spacing.lg),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text = title, style = MaterialTheme.typography.headlineSmallEmphasized)
        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = spacing.sm),
        )
    }
}

@Composable
private fun SettingsRow(
    title: String,
    body: String,
    onClick: (() -> Unit)? = null,
    testTag: String? = null,
) {
    val spacing = PinMoverThemeTokens.spacing
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = spacing.minTouch)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = spacing.xs),
        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
