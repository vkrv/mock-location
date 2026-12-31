package io.github.vkrv.pinmover.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import io.github.vkrv.pinmover.ui.theme.PinMoverThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupStepScaffold(
    title: String,
    progressCurrent: Int?,
    progressTotal: Int,
    progressLabel: String?,
    onBack: (() -> Unit)?,
    primaryLabel: String,
    onPrimary: () -> Unit,
    modifier: Modifier = Modifier,
    primaryEnabled: Boolean = true,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    statusLabel: String? = null,
    statusKind: SetupStatusKind = SetupStatusKind.Needed,
    stepTag: String = PinMoverTestTags.SETUP_STEP,
    primaryTag: String = PinMoverTestTags.SETUP_PRIMARY,
    secondaryTag: String = PinMoverTestTags.SETUP_SECONDARY,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = PinMoverThemeTokens.spacing
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag(stepTag),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            if (onBack != null) {
                TopAppBar(
                    title = { },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .sizeIn(minWidth = spacing.minTouch, minHeight = spacing.minTouch)
                                .testTag(PinMoverTestTags.SETUP_BACK),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.setup_back),
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.screenCompact, vertical = spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Button(
                    onClick = onPrimary,
                    enabled = primaryEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = spacing.startHeight)
                        .testTag(primaryTag),
                ) {
                    Text(
                        text = primaryLabel,
                        style = MaterialTheme.typography.labelLargeEmphasized,
                    )
                }
                if (secondaryLabel != null && onSecondary != null) {
                    TextButton(
                        onClick = onSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = spacing.minTouch)
                            .testTag(secondaryTag),
                    ) {
                        Text(secondaryLabel)
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = spacing.screenCompact)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            if (progressCurrent != null && progressLabel != null) {
                SetupProgressIndicator(
                    current = progressCurrent,
                    total = progressTotal,
                    label = progressLabel,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmallEmphasized,
                modifier = Modifier.testTag(PinMoverTestTags.SETUP_TITLE),
            )
            content()
            if (statusLabel != null) {
                SetupStatusChip(
                    label = statusLabel,
                    kind = statusKind,
                )
            }
            Spacer(modifier = Modifier.height(spacing.md))
        }
    }
}

@Composable
fun SetupInstructionCard(
    lines: List<String>,
    modifier: Modifier = Modifier,
) {
    val spacing = PinMoverThemeTokens.spacing
    androidx.compose.material3.Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            lines.forEachIndexed { index, line ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(spacing.xl)
                            .background(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = (index + 1).toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
fun SetupCheckRow(
    label: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    warning: Boolean = false,
) {
    val spacing = PinMoverThemeTokens.spacing
    val kind = when {
        warning -> SetupStatusKind.Warning
        checked -> SetupStatusKind.Done
        else -> SetupStatusKind.Needed
    }
    val color = when (kind) {
        SetupStatusKind.Done -> MaterialTheme.colorScheme.primary
        SetupStatusKind.Needed -> MaterialTheme.colorScheme.error
        SetupStatusKind.Warning -> MaterialTheme.colorScheme.secondary
    }
    val icon = when (kind) {
        SetupStatusKind.Done -> Icons.Rounded.CheckCircle
        SetupStatusKind.Needed -> Icons.Rounded.ErrorOutline
        SetupStatusKind.Warning -> Icons.Rounded.WarningAmber
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = spacing.minTouch),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
    }
}
