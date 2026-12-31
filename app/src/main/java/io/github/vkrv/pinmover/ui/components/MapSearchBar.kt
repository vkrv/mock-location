package io.github.vkrv.pinmover.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import io.github.vkrv.pinmover.ui.theme.PinMoverThemeTokens

@Composable
fun MapSearchBar(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = PinMoverThemeTokens.spacing
    val placeholder = stringResource(R.string.search_placeholder)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = spacing.startHeight)
            .testTag(PinMoverTestTags.SEARCH)
            .semantics {
                contentDescription = placeholder
            }
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(spacing.cardCorner),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(start = spacing.sm)
                    .testTag(PinMoverTestTags.TITLE),
            )
        }
    }
}
