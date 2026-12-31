package io.github.vkrv.pinmover.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.domain.GeoDistance
import io.github.vkrv.pinmover.domain.GeoCoordinate
import io.github.vkrv.pinmover.domain.PlaceSearchHit
import io.github.vkrv.pinmover.domain.PlaceSearchOutcome
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import io.github.vkrv.pinmover.ui.theme.PinMoverThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceSearchScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    outcome: PlaceSearchOutcome,
    recentSearches: List<String>,
    selectedPin: GeoCoordinate?,
    onBack: () -> Unit,
    onSelect: (PlaceSearchHit) -> Unit,
    onEnterCoordinates: () -> Unit,
    onRecent: (String) -> Unit,
) {
    val spacing = PinMoverThemeTokens.spacing
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.search_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag(PinMoverTestTags.SEARCH_BACK),
                    ) {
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
                .imePadding()
                .padding(horizontal = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(PinMoverTestTags.SEARCH_FIELD),
                placeholder = { Text(stringResource(R.string.search_placeholder)) },
                singleLine = true,
            )
            Text(
                text = stringResource(R.string.search_attribution),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when {
                query.isBlank() -> {
                    CoordinateShortcut(onEnterCoordinates)
                    recentSearches.forEach { recent ->
                        Text(
                            text = recent,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = spacing.minTouch)
                                .clickable { onRecent(recent) }
                                .padding(vertical = spacing.sm),
                        )
                    }
                }
                outcome is PlaceSearchOutcome.NeedsNetwork -> {
                    Text(
                        text = stringResource(R.string.search_needs_network),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.testTag(PinMoverTestTags.SEARCH_ERROR),
                    )
                    CoordinateShortcut(onEnterCoordinates)
                }
                outcome is PlaceSearchOutcome.Empty -> {
                    Text(
                        text = stringResource(R.string.search_no_results),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.testTag(PinMoverTestTags.SEARCH_EMPTY),
                    )
                    CoordinateShortcut(onEnterCoordinates)
                }
                outcome is PlaceSearchOutcome.Results -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    itemsIndexed(outcome.hits) { index, hit ->
                        SearchResultRow(
                            hit = hit,
                            selectedPin = selectedPin,
                            onClick = { onSelect(hit) },
                            testTag = if (index == 0) {
                                PinMoverTestTags.SEARCH_RESULT
                            } else {
                                "${PinMoverTestTags.SEARCH_RESULT}_$index"
                            },
                        )
                    }
                }
                query.trim().length >= 2 -> Text(
                    text = stringResource(R.string.search_searching),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CoordinateShortcut(onEnterCoordinates: () -> Unit) {
    val spacing = PinMoverThemeTokens.spacing
    TextButton(
        onClick = onEnterCoordinates,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = spacing.minTouch)
            .testTag(PinMoverTestTags.ENTER_COORDINATES),
    ) {
        Text(stringResource(R.string.enter_coordinates))
    }
}

@Composable
private fun SearchResultRow(
    hit: PlaceSearchHit,
    selectedPin: GeoCoordinate?,
    onClick: () -> Unit,
    testTag: String,
) {
    val spacing = PinMoverThemeTokens.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = spacing.minTouch)
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Icon(
            imageVector = Icons.Rounded.Place,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = hit.name, style = MaterialTheme.typography.bodyLarge)
            val locality = buildString {
                if (hit.locality.isNotBlank()) append(hit.locality)
                if (selectedPin != null) {
                    if (isNotEmpty()) append(" · ")
                    append(GeoDistance.format(GeoDistance.metersBetween(selectedPin, hit.coordinate)))
                }
            }
            if (locality.isNotBlank()) {
                Text(
                    text = locality,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
    }
}
