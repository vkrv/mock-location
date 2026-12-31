package io.github.vkrv.pinmover.ui

import android.Manifest
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.domain.CoordinateError
import io.github.vkrv.pinmover.domain.CoordinateFormatter
import io.github.vkrv.pinmover.domain.CoordinateParseResult
import io.github.vkrv.pinmover.domain.CoordinateParser
import io.github.vkrv.pinmover.domain.GeoCoordinate
import io.github.vkrv.pinmover.engine.MockEngineStatus
import io.github.vkrv.pinmover.engine.MockEngineStore
import io.github.vkrv.pinmover.service.MockLocationService

object PinMoverTestTags {
    const val TITLE = "pinmover_title"
    const val PURPOSE = "pinmover_purpose"
    const val LATITUDE = "pinmover_latitude"
    const val LONGITUDE = "pinmover_longitude"
    const val START = "pinmover_start"
    const val STOP = "pinmover_stop"
    const val STATUS = "pinmover_status"
    const val RESULT = "pinmover_result"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PinMoverApp() {
    val context = LocalContext.current
    var latitude by rememberSaveable { mutableStateOf("") }
    var longitude by rememberSaveable { mutableStateOf("") }
    var resultMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var resultIsError by rememberSaveable { mutableStateOf(false) }
    var pendingStart by rememberSaveable { mutableStateOf(false) }

    val engineStatus by MockEngineStore.status.collectAsStateWithLifecycle()
    val mockingActive = engineStatus is MockEngineStatus.Running ||
        engineStatus is MockEngineStatus.Starting ||
        engineStatus is MockEngineStatus.Stopping

    val emptyMessage = stringResource(R.string.error_empty)
    val notANumberMessage = stringResource(R.string.error_not_a_number)
    val latitudeRangeMessage = stringResource(R.string.error_latitude_range)
    val longitudeRangeMessage = stringResource(R.string.error_longitude_range)
    val permissionDeniedMessage = stringResource(R.string.error_location_permission)
    val locationDisabledMessage = stringResource(R.string.error_location_disabled)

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
        val locationManager = context.getSystemService(LocationManager::class.java)
        if (locationManager != null && !isDeviceLocationEnabled(locationManager)) {
            resultIsError = true
            resultMessage = locationDisabledMessage
            return
        }
        MockLocationService.start(context, coordinate)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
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

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .semantics { testTagsAsResourceId = true },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        modifier = Modifier.testTag(PinMoverTestTags.TITLE),
                    )
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.status_heading),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = statusText(engineStatus),
                        modifier = Modifier.testTag(PinMoverTestTags.STATUS),
                    )
                }
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.coordinate_heading),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    OutlinedTextField(
                        value = latitude,
                        onValueChange = { latitude = it },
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
                        onValueChange = { longitude = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(PinMoverTestTags.LONGITUDE),
                        label = { Text(stringResource(R.string.longitude_label)) },
                        singleLine = true,
                        enabled = !mockingActive,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = {
                                if (parseOrError() != null) {
                                    requestPermissionsThenStart()
                                }
                            },
                            enabled = !mockingActive,
                            modifier = Modifier.testTag(PinMoverTestTags.START),
                        ) {
                            Text(stringResource(R.string.start_mocking))
                        }
                        OutlinedButton(
                            onClick = { MockLocationService.stop(context) },
                            enabled = engineStatus is MockEngineStatus.Running ||
                                engineStatus is MockEngineStatus.Starting,
                            modifier = Modifier.testTag(PinMoverTestTags.STOP),
                        ) {
                            Text(stringResource(R.string.stop_mocking))
                        }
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
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

private fun isDeviceLocationEnabled(locationManager: LocationManager): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        locationManager.isLocationEnabled
    } else {
        locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
            locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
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
