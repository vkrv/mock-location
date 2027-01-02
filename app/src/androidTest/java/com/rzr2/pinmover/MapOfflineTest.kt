package com.rzr2.pinmover

import android.Manifest
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.rzr2.pinmover.domain.MapEndpoints
import com.rzr2.pinmover.ui.PinMoverTestTags
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MapOfflineTest {
    @get:Rule
    val permissionRule: GrantPermissionRule = GrantPermissionRule.grant(
        Manifest.permission.ACCESS_COARSE_LOCATION,
    )

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun prepare() {
        DeviceSetup.makeReady()
        MapEndpoints.reset()
    }

    @After
    fun tearDown() {
        scenario?.close()
        DeviceSetup.stopMockSession()
        MapEndpoints.reset()
        DeviceSetup.shell("svc wifi enable")
        DeviceSetup.shell("svc data enable")
    }

    @Test
    fun fakeMapHostShowsFallbackAndCoordinatesStillStartMocking() {
        val intent = Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_MAP_STYLE_URL, "https://127.0.0.1:1/unreachable-style.json")
            .putExtra(MainActivity.EXTRA_PHOTON_BASE_URL, "https://127.0.0.1:1")
        scenario = ActivityScenario.launch(intent)
        composeRule.waitUntil(35_000) {
            runCatching {
                composeRule.onNodeWithTag(PinMoverTestTags.MAP_FALLBACK).assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithText("Map unavailable. Enter coordinates or search.").assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.ENTER_COORDINATES).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(PinMoverTestTags.LATITUDE).performTextReplacement("48.8584")
        composeRule.onNodeWithTag(PinMoverTestTags.LONGITUDE).performTextReplacement("2.2945")
        composeRule.onNodeWithTag(PinMoverTestTags.CONFIRM_COORDINATES).performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(10_000) {
            runCatching {
                composeRule.onNodeWithTag(PinMoverTestTags.PIN_COORDINATE).assertIsDisplayed()
                composeRule.onNodeWithTag(PinMoverTestTags.START).assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag(PinMoverTestTags.START).performClick()
        composeRule.waitUntil(15_000) {
            runCatching {
                composeRule.onNodeWithText("Mock location on", substring = true).assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        val mock = DeviceSetup.waitForMockGps(48.8584, 2.2945, 20_000)
        assertNotNull("Coordinate entry should start mocking even when map tiles fail", mock)
        composeRule.onNodeWithTag(PinMoverTestTags.STOP).performClick()
    }
}
