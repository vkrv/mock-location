package io.github.vkrv.pinmover.ui.places

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.domain.CoordinateFormatter
import io.github.vkrv.pinmover.domain.HistoryPolicy
import io.github.vkrv.pinmover.domain.PlaceKind
import io.github.vkrv.pinmover.domain.SavedPlace
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import io.github.vkrv.pinmover.ui.components.EmptyState
import io.github.vkrv.pinmover.ui.theme.PinMoverThemeTokens
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlacesScreen(
    favorites: List<SavedPlace>,
    history: List<SavedPlace>,
    onOpenPlace: (SavedPlace) -> Unit,
    onStartPlace: (SavedPlace) -> Unit,
    onRename: (SavedPlace, String) -> Unit,
    onDelete: suspend (SavedPlace) -> SavedPlace?,
    onUndoDelete: suspend (SavedPlace) -> Unit,
    onGoToMap: () -> Unit,
) {
    val spacing = PinMoverThemeTokens.spacing
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<SavedPlace?>(null) }
    var renameValue by remember { mutableStateOf("") }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val source = if (tab == 0) favorites else history
    val visible = HistoryPolicy.filter(source, query)
    val deletedMessage = stringResource(R.string.places_deleted)
    val undoLabel = stringResource(R.string.places_undo)

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag(PinMoverTestTags.PLACES),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_places)) }) },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .testTag(PinMoverTestTags.PLACES_UNDO)
                    .semantics { testTagsAsResourceId = true },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    text = { Text(stringResource(R.string.places_tab_favorites)) },
                    modifier = Modifier.testTag(PinMoverTestTags.PLACES_TAB_FAVORITES),
                )
                Tab(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    text = { Text(stringResource(R.string.places_tab_history)) },
                    modifier = Modifier.testTag(PinMoverTestTags.PLACES_TAB_HISTORY),
                )
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.md, vertical = spacing.sm)
                    .testTag(PinMoverTestTags.PLACES_SEARCH),
                singleLine = true,
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null)
                },
                placeholder = { Text(stringResource(R.string.places_search_placeholder)) },
            )
            when {
                source.isEmpty() && tab == 0 -> EmptyState(
                    title = stringResource(R.string.places_empty_favorites_title),
                    body = stringResource(R.string.places_empty),
                    actionLabel = stringResource(R.string.places_go_to_map),
                    onAction = onGoToMap,
                    modifier = Modifier.testTag(PinMoverTestTags.PLACES_EMPTY),
                )
                source.isEmpty() -> EmptyState(
                    title = stringResource(R.string.places_empty_history_title),
                    body = stringResource(R.string.places_empty_history),
                    actionLabel = stringResource(R.string.places_go_to_map),
                    onAction = onGoToMap,
                    modifier = Modifier.testTag(PinMoverTestTags.PLACES_EMPTY),
                )
                visible.isEmpty() -> EmptyState(
                    title = stringResource(R.string.places_search_empty_title),
                    body = stringResource(R.string.places_search_empty),
                    modifier = Modifier.testTag(PinMoverTestTags.PLACES_SEARCH_EMPTY),
                )
                else -> LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(PinMoverTestTags.PLACES_LIST),
                ) {
                    items(visible, key = { "${it.kind}-${it.id}" }) { place ->
                        PlaceRow(
                            place = place,
                            onOpen = { onOpenPlace(place) },
                            onStart = { onStartPlace(place) },
                            onRename = {
                                renameTarget = place
                                renameValue = place.name
                            },
                            onDelete = {
                                scope.launch {
                                    val removed = onDelete(place) ?: return@launch
                                    val result = snackbarHostState.showSnackbar(
                                        message = deletedMessage,
                                        actionLabel = undoLabel,
                                        duration = SnackbarDuration.Long,
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        onUndoDelete(removed)
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    val target = renameTarget
    if (target != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            modifier = Modifier
                .testTag(PinMoverTestTags.PLACES_RENAME_DIALOG)
                .semantics { testTagsAsResourceId = true },
            title = { Text(stringResource(R.string.places_rename_title)) },
            text = {
                OutlinedTextField(
                    value = renameValue,
                    onValueChange = { renameValue = it },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(PinMoverTestTags.PLACES_RENAME_FIELD),
                    label = { Text(stringResource(R.string.places_rename_label)) },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRename(target, renameValue)
                        renameTarget = null
                    },
                    modifier = Modifier.testTag(PinMoverTestTags.PLACES_RENAME_CONFIRM),
                ) {
                    Text(stringResource(R.string.places_rename_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text(stringResource(R.string.places_rename_cancel))
                }
            },
        )
    }
}

@Composable
fun PlaceRow(
    place: SavedPlace,
    onOpen: () -> Unit,
    onStart: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val spacing = PinMoverThemeTokens.spacing
    var menuOpen by remember { mutableStateOf(false) }
    val overflowDescription = stringResource(R.string.places_row_overflow, place.name)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = spacing.minTouch)
            .clickable(onClick = onOpen)
            .padding(horizontal = spacing.md, vertical = spacing.sm)
            .testTag(PinMoverTestTags.PLACE_ROW),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(
                    color = if (place.kind == PlaceKind.Favorite) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (place.kind == PlaceKind.Favorite) {
                    Icons.Rounded.Bookmark
                } else {
                    Icons.Rounded.History
                },
                contentDescription = null,
                tint = if (place.kind == PlaceKind.Favorite) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            Text(text = place.name, style = MaterialTheme.typography.titleMedium)
            Text(
                text = CoordinateFormatter.formatPair(place.coordinate),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (place.kind == PlaceKind.History) {
                Text(
                    text = DateUtils.getRelativeTimeSpanString(place.timestampMs).toString(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
        Box {
            IconButton(
                onClick = { menuOpen = true },
                modifier = Modifier
                    .testTag(PinMoverTestTags.PLACE_OVERFLOW)
                    .semantics { contentDescription = overflowDescription },
            ) {
                Icon(Icons.Rounded.MoreVert, contentDescription = overflowDescription)
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                modifier = Modifier.semantics { testTagsAsResourceId = true },
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.places_action_start)) },
                    onClick = {
                        menuOpen = false
                        onStart()
                    },
                    modifier = Modifier.testTag(PinMoverTestTags.PLACE_START),
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.places_action_rename)) },
                    onClick = {
                        menuOpen = false
                        onRename()
                    },
                    modifier = Modifier.testTag(PinMoverTestTags.PLACE_RENAME),
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.places_action_delete)) },
                    onClick = {
                        menuOpen = false
                        onDelete()
                    },
                    modifier = Modifier.testTag(PinMoverTestTags.PLACE_DELETE),
                )
            }
        }
    }
}
