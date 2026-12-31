package io.github.vkrv.pinmover.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.vkrv.pinmover.BuildConfig
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import io.github.vkrv.pinmover.ui.theme.PinMoverThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenSetup: () -> Unit,
    onOpenLicenses: () -> Unit,
) {
    val spacing = PinMoverThemeTokens.spacing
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
