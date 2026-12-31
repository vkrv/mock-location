package io.github.vkrv.pinmover.ui.routes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.domain.SavedRoute
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import io.github.vkrv.pinmover.ui.components.EmptyState
import io.github.vkrv.pinmover.ui.theme.PinMoverThemeTokens
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutesScreen(
    routes: List<SavedRoute>,
    importError: String?,
    onNewRoute: () -> Unit,
    onImportGpx: () -> Unit,
    onOpenRoute: (SavedRoute) -> Unit,
    onStartRoute: (SavedRoute) -> Unit,
    onDelete: suspend (SavedRoute) -> SavedRoute?,
    onUndoDelete: suspend (SavedRoute) -> Unit,
    onDismissImportError: () -> Unit,
) {
    val spacing = PinMoverThemeTokens.spacing
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val deletedMessage = stringResource(R.string.routes_deleted)
    val undoLabel = stringResource(R.string.places_undo)

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag(PinMoverTestTags.ROUTES),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_routes)) }) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNewRoute,
                modifier = Modifier.testTag(PinMoverTestTags.ROUTE_NEW),
            ) {
                Icon(Icons.Rounded.Route, contentDescription = stringResource(R.string.routes_new))
            }
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.semantics { testTagsAsResourceId = true },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.md, vertical = spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                FilledTonalButton(
                    onClick = onImportGpx,
                    modifier = Modifier.testTag(PinMoverTestTags.ROUTE_IMPORT),
                ) {
                    Icon(Icons.Rounded.FileOpen, contentDescription = null)
                    Text(
                        text = stringResource(R.string.routes_import_gpx),
                        modifier = Modifier.padding(start = spacing.xs),
                    )
                }
            }
            if (importError != null) {
                EmptyState(
                    title = stringResource(R.string.routes_import_error_title),
                    body = importError,
                    actionLabel = stringResource(R.string.routes_import_dismiss),
                    onAction = onDismissImportError,
                    modifier = Modifier.testTag(PinMoverTestTags.ROUTE_IMPORT_ERROR),
                )
            } else if (routes.isEmpty()) {
                EmptyState(
                    title = stringResource(R.string.routes_empty_title),
                    body = stringResource(R.string.routes_empty),
                    actionLabel = stringResource(R.string.routes_new),
                    onAction = onNewRoute,
                    modifier = Modifier.testTag(PinMoverTestTags.ROUTES_EMPTY),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(PinMoverTestTags.ROUTES_LIST),
                ) {
                    items(routes, key = { it.id }) { route ->
                        RouteRow(
                            route = route,
                            onOpen = { onOpenRoute(route) },
                            onStart = { onStartRoute(route) },
                            onDelete = {
                                scope.launch {
                                    val removed = onDelete(route) ?: return@launch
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
}

@Composable
private fun RouteRow(
    route: SavedRoute,
    onOpen: () -> Unit,
    onStart: () -> Unit,
    onDelete: () -> Unit,
) {
    val spacing = PinMoverThemeTokens.spacing
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = spacing.minTouch)
            .clickable(onClick = onOpen)
            .padding(horizontal = spacing.md, vertical = spacing.sm)
            .testTag(PinMoverTestTags.ROUTE_ROW),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Icon(
            imageVector = Icons.Rounded.Route,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = route.name, style = MaterialTheme.typography.titleMedium)
            Text(
                text = pluralStringResource(
                    R.plurals.routes_waypoint_count,
                    route.waypointCount,
                    route.waypointCount,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(
            onClick = { menuOpen = true },
            modifier = Modifier.semantics {
                contentDescription = route.name
            },
        ) {
            Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.places_row_overflow, route.name))
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.routes_action_start)) },
                onClick = {
                    menuOpen = false
                    onStart()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.places_action_delete)) },
                onClick = {
                    menuOpen = false
                    onDelete()
                },
            )
        }
    }
}
