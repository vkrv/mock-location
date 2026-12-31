package io.github.vkrv.pinmover.ui.overlay

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import io.github.vkrv.pinmover.ui.components.StartStopButton
import io.github.vkrv.pinmover.ui.theme.PinMoverThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverlayRationaleScreen(
    onAllow: () -> Unit,
    onNotNow: () -> Unit,
) {
    val spacing = PinMoverThemeTokens.spacing
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag(PinMoverTestTags.OVERLAY_RATIONALE),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.overlay_rationale_title)) }) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Text(
                text = stringResource(R.string.overlay_rationale_heading),
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
            Text(
                text = stringResource(R.string.overlay_rationale_body),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = stringResource(R.string.overlay_rationale_denial),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StartStopButton(
                label = stringResource(R.string.overlay_allow),
                contentDescription = stringResource(R.string.overlay_allow),
                onClick = onAllow,
                testTag = PinMoverTestTags.OVERLAY_ALLOW,
            )
            OutlinedButton(
                onClick = onNotNow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(PinMoverTestTags.OVERLAY_NOT_NOW),
            ) {
                Text(stringResource(R.string.setup_not_now))
            }
        }
    }
}
