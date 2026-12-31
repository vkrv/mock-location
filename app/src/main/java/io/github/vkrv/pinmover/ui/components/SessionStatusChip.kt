package io.github.vkrv.pinmover.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import io.github.vkrv.pinmover.ui.theme.PinMoverThemeTokens

@Composable
fun SessionStatusChip(
    text: String,
    modifier: Modifier = Modifier,
    contentDescription: String = text,
) {
    val spacing = PinMoverThemeTokens.spacing
    Surface(
        modifier = modifier
            .testTag(PinMoverTestTags.STATUS_CHIP)
            .semantics {
                this.contentDescription = contentDescription
                liveRegion = LiveRegionMode.Polite
            },
        shape = RoundedCornerShape(spacing.chipCorner),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLargeEmphasized,
            modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs),
        )
    }
}
