package io.github.vkrv.pinmover.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.domain.CoordinateError
import io.github.vkrv.pinmover.domain.CoordinateFormatter
import io.github.vkrv.pinmover.domain.CoordinateParseResult
import io.github.vkrv.pinmover.domain.CoordinateParser

object PinMoverTestTags {
    const val TITLE = "pinmover_title"
    const val PURPOSE = "pinmover_purpose"
    const val LATITUDE = "pinmover_latitude"
    const val LONGITUDE = "pinmover_longitude"
    const val CHECK = "pinmover_check"
    const val RESULT = "pinmover_result"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PinMoverApp() {
    var latitude by rememberSaveable { mutableStateOf("") }
    var longitude by rememberSaveable { mutableStateOf("") }
    var resultMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var resultIsError by rememberSaveable { mutableStateOf(false) }

    val emptyMessage = stringResource(R.string.error_empty)
    val notANumberMessage = stringResource(R.string.error_not_a_number)
    val latitudeRangeMessage = stringResource(R.string.error_latitude_range)
    val longitudeRangeMessage = stringResource(R.string.error_longitude_range)
    val successTemplate = stringResource(R.string.coordinate_ok)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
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
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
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
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    Button(
                        onClick = {
                            when (val parsed = CoordinateParser.parse(latitude, longitude)) {
                                is CoordinateParseResult.Success -> {
                                    resultIsError = false
                                    resultMessage = CoordinateFormatter.formatSuccessMessage(
                                        successTemplate,
                                        parsed.coordinate,
                                    )
                                }
                                is CoordinateParseResult.Failure -> {
                                    resultIsError = true
                                    resultMessage = when (parsed.error) {
                                        CoordinateError.EMPTY -> emptyMessage
                                        CoordinateError.NOT_A_NUMBER -> notANumberMessage
                                        CoordinateError.LATITUDE_OUT_OF_RANGE -> latitudeRangeMessage
                                        CoordinateError.LONGITUDE_OUT_OF_RANGE -> longitudeRangeMessage
                                    }
                                }
                            }
                        },
                        modifier = Modifier.testTag(PinMoverTestTags.CHECK),
                    ) {
                        Text(stringResource(R.string.check_coordinates))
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
