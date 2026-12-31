package io.github.vkrv.pinmover.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.vkrv.pinmover.R

enum class HomeDestination {
    Map,
    Places,
    Routes,
    Settings,
}

@Composable
fun PinMoverAppScaffold(
    destination: HomeDestination,
    onDestination: (HomeDestination) -> Unit,
    hideNavigation: Boolean,
    content: @Composable () -> Unit,
) {
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (!hideNavigation && !wide) {
                NavigationBar(modifier = Modifier.testTag(PinMoverTestTags.NAV_BAR)) {
                    HomeDestination.entries.forEach { item ->
                        NavigationBarItem(
                            selected = destination == item,
                            onClick = { onDestination(item) },
                            icon = { Icon(item.icon(), contentDescription = null) },
                            label = { Text(stringResource(item.label())) },
                            modifier = Modifier.testTag(item.tag()),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Row(modifier = Modifier.fillMaxSize()) {
            if (!hideNavigation && wide) {
                NavigationRail(modifier = Modifier.testTag(PinMoverTestTags.NAV_RAIL)) {
                    HomeDestination.entries.forEach { item ->
                        NavigationRailItem(
                            selected = destination == item,
                            onClick = { onDestination(item) },
                            icon = { Icon(item.icon(), contentDescription = stringResource(item.label())) },
                            label = { Text(stringResource(item.label())) },
                            modifier = Modifier.testTag(item.tag()),
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        if (hideNavigation) {
                            PaddingValues()
                        } else {
                            PaddingValues(bottom = innerPadding.calculateBottomPadding())
                        },
                    )
                    .then(
                        if (!hideNavigation && wide) {
                            Modifier.navigationBarsPadding()
                        } else {
                            Modifier
                        },
                    ),
            ) {
                content()
            }
        }
    }
}

private fun HomeDestination.icon() = when (this) {
    HomeDestination.Map -> Icons.Rounded.Map
    HomeDestination.Places -> Icons.Rounded.Bookmark
    HomeDestination.Routes -> Icons.Rounded.Route
    HomeDestination.Settings -> Icons.Rounded.Settings
}

private fun HomeDestination.label() = when (this) {
    HomeDestination.Map -> R.string.nav_map
    HomeDestination.Places -> R.string.nav_places
    HomeDestination.Routes -> R.string.nav_routes
    HomeDestination.Settings -> R.string.nav_settings
}

private fun HomeDestination.tag() = when (this) {
    HomeDestination.Map -> PinMoverTestTags.NAV_MAP
    HomeDestination.Places -> PinMoverTestTags.NAV_PLACES
    HomeDestination.Routes -> PinMoverTestTags.NAV_ROUTES
    HomeDestination.Settings -> PinMoverTestTags.NAV_SETTINGS
}
