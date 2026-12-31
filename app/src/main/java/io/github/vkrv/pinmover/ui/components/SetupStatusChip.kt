package io.github.vkrv.pinmover.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import io.github.vkrv.pinmover.ui.theme.PinMoverThemeTokens

enum class SetupStatusKind {
    Done,
    Needed,
    Warning,
}

@Composable
fun SetupStatusChip(
    label: String,
    kind: SetupStatusKind,
    modifier: Modifier = Modifier,
) {
    val spacing = PinMoverThemeTokens.spacing
    val container = when (kind) {
        SetupStatusKind.Done -> MaterialTheme.colorScheme.primaryContainer
        SetupStatusKind.Needed -> MaterialTheme.colorScheme.errorContainer
        SetupStatusKind.Warning -> MaterialTheme.colorScheme.secondaryContainer
    }
    val content = when (kind) {
        SetupStatusKind.Done -> MaterialTheme.colorScheme.onPrimaryContainer
        SetupStatusKind.Needed -> MaterialTheme.colorScheme.onErrorContainer
        SetupStatusKind.Warning -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    val icon = when (kind) {
        SetupStatusKind.Done -> Icons.Rounded.CheckCircle
        SetupStatusKind.Needed -> Icons.Rounded.ErrorOutline
        SetupStatusKind.Warning -> Icons.Rounded.WarningAmber
    }
    Surface(
        modifier = modifier
            .heightIn(min = spacing.minTouch)
            .testTag(PinMoverTestTags.SETUP_STATUS)
            .semantics { contentDescription = label },
        shape = RoundedCornerShape(spacing.chipCorner),
        color = container,
        contentColor = content,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLargeEmphasized,
            )
        }
    }
}
