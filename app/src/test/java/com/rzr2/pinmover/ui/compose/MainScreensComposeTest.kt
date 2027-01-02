package com.rzr2.pinmover.ui.compose

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.rzr2.pinmover.domain.GeoCoordinate
import com.rzr2.pinmover.domain.PlaceKind
import com.rzr2.pinmover.domain.PlaceSearchHit
import com.rzr2.pinmover.domain.PlaceSearchOutcome
import com.rzr2.pinmover.domain.SavedPlace
import com.rzr2.pinmover.domain.SavedRoute
import com.rzr2.pinmover.domain.SetupEvaluator
import com.rzr2.pinmover.domain.SetupStep
import com.rzr2.pinmover.setup.SetupPreferences
import com.rzr2.pinmover.ui.PinMoverTestTags
import com.rzr2.pinmover.ui.overlay.OverlayRationaleScreen
import com.rzr2.pinmover.ui.places.PlacesScreen
import com.rzr2.pinmover.ui.routes.RouteEditorScreen
import com.rzr2.pinmover.ui.routes.RoutesScreen
import com.rzr2.pinmover.ui.search.PlaceSearchScreen
import com.rzr2.pinmover.ui.settings.KeepRunningScreen
import com.rzr2.pinmover.ui.settings.LicenseScreen
import com.rzr2.pinmover.ui.settings.SettingsScreen
import com.rzr2.pinmover.ui.setup.GuidedSetupScreen
import com.rzr2.pinmover.ui.theme.PinMoverTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class MainScreensComposeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun setupWelcomeShowsContinueAndNotNow() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val facts = incompleteFacts()
        composeRule.setContent {
            PinMoverTheme(darkTheme = false, dynamicColor = false) {
                GuidedSetupScreen(
                    step = SetupStep.Welcome,
                    facts = facts,
                    evaluation = SetupEvaluator.evaluate(facts),
                    preferences = SetupPreferences(context),
                    onStepChange = {},
                    onFinished = {},
                    onRefresh = {},
                    intentFailed = false,
                    onIntentFailed = {},
                )
            }
        }

        composeRule.onNodeWithTag(PinMoverTestTags.SETUP_WELCOME).assertIsDisplayed()
        composeRule.onNodeWithText("Set up mock location").assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.SETUP_CONTINUE).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.SETUP_NOT_NOW).assertIsDisplayed()
    }

    @Test
    fun setupMockAppStepShowsNotSelected() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val facts = incompleteFacts()
        composeRule.setContent {
            PinMoverTheme(darkTheme = false, dynamicColor = false) {
                GuidedSetupScreen(
                    step = SetupStep.MockLocationApp,
                    facts = facts,
                    evaluation = SetupEvaluator.evaluate(facts),
                    preferences = SetupPreferences(context),
                    onStepChange = {},
                    onFinished = {},
                    onRefresh = {},
                    intentFailed = false,
                    onIntentFailed = {},
                )
            }
        }

        composeRule.onNodeWithText("Select PinMover as the mock location app").assertIsDisplayed()
        composeRule.onNodeWithText("Not selected yet").assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.SETUP_PRIMARY).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.SETUP_PROGRESS).assertIsDisplayed()
    }

    @Test
    fun placesEmptyFavoritesShowsGoToMap() {
        composeRule.setContent {
            PinMoverTheme(darkTheme = false, dynamicColor = false) {
                PlacesScreen(
                    favorites = emptyList(),
                    history = emptyList(),
                    onOpenPlace = {},
                    onStartPlace = {},
                    onRename = { _, _ -> },
                    onDelete = { null },
                    onUndoDelete = {},
                    onGoToMap = {},
                )
            }
        }

        composeRule.onNodeWithTag(PinMoverTestTags.PLACES).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.PLACES_EMPTY).assertIsDisplayed()
        composeRule.onNodeWithText("No favorites yet").assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.PLACES_TAB_HISTORY).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No history yet").assertIsDisplayed()
    }

    @Test
    fun placesPopulatedShowsFavoriteRow() {
        val place = SavedPlace(
            id = 1L,
            name = "Eiffel Tower",
            coordinate = GeoCoordinate(48.8584, 2.2945),
            timestampMs = 1_000L,
            kind = PlaceKind.Favorite,
        )
        composeRule.setContent {
            PinMoverTheme(darkTheme = false, dynamicColor = false) {
                PlacesScreen(
                    favorites = listOf(place),
                    history = emptyList(),
                    onOpenPlace = {},
                    onStartPlace = {},
                    onRename = { _, _ -> },
                    onDelete = { null },
                    onUndoDelete = {},
                    onGoToMap = {},
                )
            }
        }

        composeRule.onNodeWithTag(PinMoverTestTags.PLACE_ROW).assertIsDisplayed()
        composeRule.onNodeWithText("Eiffel Tower").assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.PLACE_OVERFLOW).assertIsDisplayed()
    }

    @Test
    fun routesEmptyShowsNewRouteAndImport() {
        composeRule.setContent {
            PinMoverTheme(darkTheme = false, dynamicColor = false) {
                RoutesScreen(
                    routes = emptyList(),
                    importError = null,
                    onNewRoute = {},
                    onImportGpx = {},
                    onOpenRoute = {},
                    onStartRoute = {},
                    onDelete = { null },
                    onUndoDelete = {},
                    onDismissImportError = {},
                )
            }
        }

        composeRule.onNodeWithTag(PinMoverTestTags.ROUTES).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.ROUTES_EMPTY).assertIsDisplayed()
        composeRule.onNodeWithText("No routes yet").assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.ROUTE_NEW).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.ROUTE_IMPORT).assertIsDisplayed()
    }

    @Test
    fun routesGpxErrorShowsDismiss() {
        composeRule.setContent {
            PinMoverTheme(darkTheme = false, dynamicColor = false) {
                RoutesScreen(
                    routes = emptyList(),
                    importError = "This file is not valid GPX.",
                    onNewRoute = {},
                    onImportGpx = {},
                    onOpenRoute = {},
                    onStartRoute = {},
                    onDelete = { null },
                    onUndoDelete = {},
                    onDismissImportError = {},
                )
            }
        }

        composeRule.onNodeWithTag(PinMoverTestTags.ROUTE_IMPORT_ERROR).assertIsDisplayed()
        composeRule.onNodeWithText("This file is not valid GPX.").assertIsDisplayed()
        composeRule.onNodeWithText("Dismiss").assertIsDisplayed()
    }

    @Test
    fun routesPopulatedShowsSavedRoute() {
        val route = SavedRoute(
            id = 7L,
            name = "Seine loop",
            waypoints = listOf(
                GeoCoordinate(48.8584, 2.2945),
                GeoCoordinate(48.8602, 2.2978),
            ),
            speedMps = 1.4,
            loop = true,
            reverse = false,
            updatedAtMs = 2_000L,
        )
        composeRule.setContent {
            PinMoverTheme(darkTheme = false, dynamicColor = false) {
                RoutesScreen(
                    routes = listOf(route),
                    importError = null,
                    onNewRoute = {},
                    onImportGpx = {},
                    onOpenRoute = {},
                    onStartRoute = {},
                    onDelete = { null },
                    onUndoDelete = {},
                    onDismissImportError = {},
                )
            }
        }

        composeRule.onNodeWithTag(PinMoverTestTags.ROUTE_ROW).assertIsDisplayed()
        composeRule.onNodeWithText("Seine loop").assertIsDisplayed()
    }

    @Test
    fun routeEditorShowsNameAndDisabledActions() {
        composeRule.setContent {
            PinMoverTheme(darkTheme = false, dynamicColor = false) {
                RouteEditorScreen(
                    darkTheme = false,
                    initial = null,
                    onBack = {},
                    onSave = {},
                    onStart = {},
                    onImportGpx = {},
                )
            }
        }

        composeRule.waitUntil(5_000) {
            runCatching {
                composeRule.onNodeWithTag(PinMoverTestTags.ROUTE_EDITOR).assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag(PinMoverTestTags.ROUTE_EDITOR).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.ROUTE_SAVE).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.ROUTE_START).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.ROUTE_ADD_COORDINATES).assertIsDisplayed()
    }

    @Test
    fun searchIdleShowsFieldAndCoordinateShortcut() {
        composeRule.setContent {
            PinMoverTheme(darkTheme = false, dynamicColor = false) {
                PlaceSearchScreen(
                    query = "",
                    onQueryChange = {},
                    outcome = PlaceSearchOutcome.Idle,
                    recentSearches = listOf("Eiffel"),
                    selectedPin = null,
                    onBack = {},
                    onSelect = {},
                    onEnterCoordinates = {},
                    onRecent = {},
                )
            }
        }

        composeRule.onNodeWithTag(PinMoverTestTags.SEARCH_FIELD).assertIsDisplayed()
        composeRule.onNodeWithText("Eiffel").assertIsDisplayed()
        composeRule.onNodeWithText("Enter coordinates").assertIsDisplayed()
    }

    @Test
    fun searchEmptyStateRenders() {
        composeRule.setContent {
            PinMoverTheme(darkTheme = false, dynamicColor = false) {
                PlaceSearchScreen(
                    query = "zzzz",
                    onQueryChange = {},
                    outcome = PlaceSearchOutcome.Empty,
                    recentSearches = emptyList(),
                    selectedPin = null,
                    onBack = {},
                    onSelect = {},
                    onEnterCoordinates = {},
                    onRecent = {},
                )
            }
        }
        composeRule.onNodeWithTag(PinMoverTestTags.SEARCH_EMPTY).assertIsDisplayed()
    }

    @Test
    fun searchOfflineStateRenders() {
        composeRule.setContent {
            PinMoverTheme(darkTheme = false, dynamicColor = false) {
                PlaceSearchScreen(
                    query = "Eiffel",
                    onQueryChange = {},
                    outcome = PlaceSearchOutcome.NeedsNetwork,
                    recentSearches = emptyList(),
                    selectedPin = null,
                    onBack = {},
                    onSelect = {},
                    onEnterCoordinates = {},
                    onRecent = {},
                )
            }
        }
        composeRule.onNodeWithTag(PinMoverTestTags.SEARCH_ERROR).assertIsDisplayed()
        composeRule.onNodeWithText("Search needs a network. You can still enter coordinates.")
            .assertIsDisplayed()
    }

    @Test
    fun searchResultsShowNameAndLocality() {
        val hit = PlaceSearchHit(
            name = "Eiffel Tower",
            locality = "5 Avenue Anatole France, Avenue Anatole France, Paris",
            coordinate = GeoCoordinate(48.8584, 2.2945),
        )
        composeRule.setContent {
            PinMoverTheme(darkTheme = false, dynamicColor = false) {
                PlaceSearchScreen(
                    query = "Eiffel",
                    onQueryChange = {},
                    outcome = PlaceSearchOutcome.Results(listOf(hit)),
                    recentSearches = emptyList(),
                    selectedPin = null,
                    onBack = {},
                    onSelect = {},
                    onEnterCoordinates = {},
                    onRecent = {},
                )
            }
        }

        composeRule.onNodeWithTag(PinMoverTestTags.SEARCH_RESULT).assertIsDisplayed()
        composeRule.onNodeWithText("Eiffel Tower").assertIsDisplayed()
        composeRule.onNodeWithText("5 Avenue Anatole France, Avenue Anatole France, Paris")
            .assertIsDisplayed()
    }

    @Test
    fun settingsShowsSetupUnitsAndAppearance() {
        composeRule.setContent {
            PinMoverTheme(darkTheme = false, dynamicColor = false) {
                SettingsScreen(
                    evaluation = readyEvaluation(),
                    onOpenSetup = {},
                    onOpenLicenses = {},
                    onOpenKeepRunning = {},
                    onFixIssue = {},
                )
            }
        }

        composeRule.onNodeWithTag(PinMoverTestTags.SETTINGS).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.SETTINGS_UNITS).assertIsDisplayed()
        composeRule.onNodeWithText("Keep last pin").assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.SETTINGS_KEEP_RUNNING).assertExists()
    }

    @Test
    fun keepRunningScreenRenders() {
        composeRule.setContent {
            PinMoverTheme(darkTheme = false, dynamicColor = false) {
                KeepRunningScreen(onBack = {})
            }
        }
        composeRule.onNodeWithTag(PinMoverTestTags.KEEP_RUNNING).assertIsDisplayed()
    }

    @Test
    fun licenseScreenRenders() {
        composeRule.setContent {
            PinMoverTheme(darkTheme = false, dynamicColor = false) {
                LicenseScreen(onBack = {})
            }
        }
        composeRule.onNodeWithTag(PinMoverTestTags.LICENSE_SCREEN).assertIsDisplayed()
    }

    @Test
    fun overlayRationaleScreenRenders() {
        composeRule.setContent {
            PinMoverTheme(darkTheme = false, dynamicColor = false) {
                OverlayRationaleScreen(onAllow = {}, onNotNow = {})
            }
        }
        composeRule.onNodeWithTag(PinMoverTestTags.OVERLAY_RATIONALE).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.OVERLAY_ALLOW).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.OVERLAY_NOT_NOW).assertIsDisplayed()
    }
}
