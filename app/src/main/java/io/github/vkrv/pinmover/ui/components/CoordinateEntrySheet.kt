package io.github.vkrv.pinmover.ui.components

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.input.KeyboardType
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.domain.CoordinateEntry
import io.github.vkrv.pinmover.domain.CoordinateEntryField
import io.github.vkrv.pinmover.domain.CoordinateEntryInput
import io.github.vkrv.pinmover.domain.CoordinateEntryResult
import io.github.vkrv.pinmover.domain.CoordinateError
import io.github.vkrv.pinmover.domain.GeoCoordinate
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import io.github.vkrv.pinmover.ui.theme.PinMoverThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoordinateEntrySheet(
    initialLatitude: String,
    initialLongitude: String,
    onConfirm: (GeoCoordinate) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = PinMoverThemeTokens.spacing
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()
    val errorBringIntoView = remember { BringIntoViewRequester() }
    var latitude by rememberSaveable { mutableStateOf(initialLatitude) }
    var longitude by rememberSaveable { mutableStateOf(initialLongitude) }
    var pair by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var errorField by rememberSaveable { mutableStateOf<String?>(null) }
    val emptyMessage = stringResource(R.string.error_empty)
    val notANumberMessage = stringResource(R.string.error_not_a_number)
    val latitudeRangeMessage = stringResource(R.string.error_latitude_range)
    val longitudeRangeMessage = stringResource(R.string.error_longitude_range)

    fun messageFor(error: CoordinateError): String = when (error) {
        CoordinateError.EMPTY -> emptyMessage
        CoordinateError.NOT_A_NUMBER -> notANumberMessage
        CoordinateError.LATITUDE_OUT_OF_RANGE -> latitudeRangeMessage
        CoordinateError.LONGITUDE_OUT_OF_RANGE -> longitudeRangeMessage
    }

    LaunchedEffect(error, errorField) {
        if (error != null) {
            errorBringIntoView.bringIntoView()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { testTagsAsResourceId = true }
                .imePadding()
                .padding(horizontal = spacing.md)
                .padding(bottom = spacing.lg)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = stringResource(R.string.enter_coordinates),
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
            OutlinedTextField(
                value = latitude,
                onValueChange = {
                    latitude = it
                    error = null
                    errorField = null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(PinMoverTestTags.LATITUDE),
                label = { Text(stringResource(R.string.latitude_label)) },
                singleLine = true,
                isError = errorField == CoordinateEntryField.LATITUDE.name,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            FieldError(
                visible = errorField == CoordinateEntryField.LATITUDE.name,
                message = error,
                bringIntoViewRequester = errorBringIntoView,
            )
            OutlinedTextField(
                value = longitude,
                onValueChange = {
                    longitude = it
                    error = null
                    errorField = null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(PinMoverTestTags.LONGITUDE),
                label = { Text(stringResource(R.string.longitude_label)) },
                singleLine = true,
                isError = errorField == CoordinateEntryField.LONGITUDE.name,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            FieldError(
                visible = errorField == CoordinateEntryField.LONGITUDE.name,
                message = error,
                bringIntoViewRequester = errorBringIntoView,
            )
            OutlinedTextField(
                value = pair,
                onValueChange = {
                    pair = it
                    error = null
                    errorField = null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(PinMoverTestTags.COORDINATE_PAIR),
                label = { Text(stringResource(R.string.coordinate_pair_label)) },
                singleLine = true,
                isError = errorField == CoordinateEntryField.PAIR.name,
            )
            FieldError(
                visible = errorField == CoordinateEntryField.PAIR.name ||
                    (error != null && errorField == null),
                message = error,
                bringIntoViewRequester = errorBringIntoView,
            )
            OutlinedButton(
                onClick = {
                    val pasted = readClipboard(context)
                    if (pasted.isNullOrBlank()) {
                        error = emptyMessage
                        errorField = null
                    } else if (pasted.contains(',')) {
                        pair = pasted
                    } else {
                        latitude = pasted
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = spacing.minTouch)
                    .testTag(PinMoverTestTags.PASTE_COORDINATES),
            ) {
                Text(stringResource(R.string.paste_coordinates))
            }
            Button(
                onClick = {
                    focusManager.clearFocus()
                    when (
                        val result = CoordinateEntry.validate(
                            CoordinateEntryInput(latitude, longitude, pair),
                        )
                    ) {
                        is CoordinateEntryResult.Ready -> onConfirm(result.coordinate)
                        is CoordinateEntryResult.Invalid -> {
                            error = messageFor(result.error)
                            errorField = result.field.name
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = spacing.startHeight)
                    .testTag(PinMoverTestTags.CONFIRM_COORDINATES),
            ) {
                Text(stringResource(R.string.confirm_coordinates))
            }
        }
    }
}

@Composable
private fun FieldError(
    visible: Boolean,
    message: String?,
    bringIntoViewRequester: BringIntoViewRequester,
) {
    if (!visible || message == null) return
    Text(
        text = message,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier
            .bringIntoViewRequester(bringIntoViewRequester)
            .testTag(PinMoverTestTags.RESULT),
    )
}

private fun readClipboard(context: Context): String? {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return null
    val clip = clipboard.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()
}
