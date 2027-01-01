package io.github.vkrv.pinmover.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.settings.OemFamily
import io.github.vkrv.pinmover.settings.OemKeepRunning
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import io.github.vkrv.pinmover.ui.theme.PinMoverThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeepRunningScreen(onBack: () -> Unit) {
    val spacing = PinMoverThemeTokens.spacing
    val context = LocalContext.current
    val guide = remember { OemKeepRunning.guide() }
    val title = stringResource(titleRes(guide.family))
    val steps = stepRes(guide.family).map { stringResource(it) }
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag(PinMoverTestTags.KEEP_RUNNING),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_keep_running)) },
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
                text = stringResource(R.string.keep_running_body),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
            steps.forEachIndexed { index, step ->
                Text(
                    text = stringResource(R.string.keep_running_step, index + 1, step),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            Text(
                text = stringResource(R.string.keep_running_cannot_change),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = { OemKeepRunning.openBatterySettings(context) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = spacing.minTouch)
                    .testTag(PinMoverTestTags.KEEP_RUNNING_BATTERY),
            ) {
                Text(stringResource(R.string.keep_running_open_battery))
            }
            if (guide.family != OemFamily.Pixel && guide.family != OemFamily.Other) {
                FilledTonalButton(
                    onClick = { OemKeepRunning.openOemSettings(context, guide) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = spacing.minTouch)
                        .testTag(PinMoverTestTags.KEEP_RUNNING_OEM),
                ) {
                    Text(stringResource(R.string.keep_running_open_oem))
                }
            }
        }
    }
}

private fun titleRes(family: OemFamily): Int = when (family) {
    OemFamily.Samsung -> R.string.keep_running_samsung_title
    OemFamily.Xiaomi -> R.string.keep_running_xiaomi_title
    OemFamily.Huawei -> R.string.keep_running_huawei_title
    OemFamily.OnePlusOppoRealme -> R.string.keep_running_oneplus_title
    OemFamily.Vivo -> R.string.keep_running_vivo_title
    OemFamily.Pixel -> R.string.keep_running_pixel_title
    OemFamily.Other -> R.string.keep_running_other_title
}

private fun stepRes(family: OemFamily): List<Int> = when (family) {
    OemFamily.Samsung -> listOf(
        R.string.keep_running_samsung_1,
        R.string.keep_running_samsung_2,
        R.string.keep_running_samsung_3,
    )
    OemFamily.Xiaomi -> listOf(
        R.string.keep_running_xiaomi_1,
        R.string.keep_running_xiaomi_2,
        R.string.keep_running_xiaomi_3,
    )
    OemFamily.Huawei -> listOf(
        R.string.keep_running_huawei_1,
        R.string.keep_running_huawei_2,
    )
    OemFamily.OnePlusOppoRealme -> listOf(
        R.string.keep_running_oneplus_1,
        R.string.keep_running_oneplus_2,
        R.string.keep_running_oneplus_3,
    )
    OemFamily.Vivo -> listOf(
        R.string.keep_running_vivo_1,
        R.string.keep_running_vivo_2,
        R.string.keep_running_vivo_3,
    )
    OemFamily.Pixel -> listOf(
        R.string.keep_running_pixel_1,
        R.string.keep_running_pixel_2,
    )
    OemFamily.Other -> listOf(
        R.string.keep_running_other_1,
        R.string.keep_running_other_2,
    )
}
