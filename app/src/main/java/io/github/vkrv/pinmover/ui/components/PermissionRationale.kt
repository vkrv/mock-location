package io.github.vkrv.pinmover.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.vkrv.pinmover.ui.theme.PinMoverThemeTokens

@Composable
fun PermissionRationale(
    body: String,
    modifier: Modifier = Modifier,
) {
    val spacing = PinMoverThemeTokens.spacing
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
