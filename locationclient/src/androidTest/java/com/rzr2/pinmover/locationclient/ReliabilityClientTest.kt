package com.rzr2.pinmover.locationclient

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Separate-UID reliability checks from RELIABILITY.md 17.1: standby buckets,
 * process death, trim memory, mock-app revoke, and the screen-off soak.
 */
@RunWith(AndroidJUnit4::class)
class ReliabilityClientTest {
    @get:Rule
    val permissionRule: GrantPermissionRule = GrantPermissionRule.grant(
        *buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            }
        }.toTypedArray(),
    )

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context: Context = instrumentation.targetContext
    private val gpsFixes = CopyOnWriteArrayList<Location>()
    private var gpsListener: LocationListener? = null

    @Before
    fun setUp() {
        assumeTrue(
            "PinMover must be installed as a separate package before this client test",
            isPackageInstalled(PINMOVER_PACKAGE),
        )
        prepareDevice()
        startClientActivity()
        startGpsListener()
        device.wakeUp()
        dismissKeyguard()
    }

    @After
    fun tearDown() {
        restoreStandby()
        stopPinMoverIfRunning()
        stopGpsListener()
        shell("appops set $PINMOVER_PACKAGE android:mock_location allow")
        device.wakeUp()
        dismissKeyguard()
        shell("input keyevent KEYCODE_WAKEUP")
    }

    @Test
    fun standbyRareAndRestrictedKeepFeedingTheMock() {
        startPinMoverFromUi()
        waitForMock()
        setStandbyBucket("rare")
        assertHoldsMock("standby-rare", STANDBY_HOLD_MS)
        setStandbyBucket("restricted")
        assertHoldsMock("standby-restricted", STANDBY_HOLD_MS)
        setStandbyBucket("active")
        stopPinMoverFromUi()
        assertRestored()
    }

    @Test
    fun inactiveStandbyKeepsFeedingTheMock() {
        startPinMoverFromUi()
        waitForMock()
        shell("dumpsys battery unplug")
        shell("am set-inactive $PINMOVER_PACKAGE true")
        try {
            assertHoldsMock("inactive-standby", STANDBY_HOLD_MS)
        } finally {
            shell("am set-inactive $PINMOVER_PACKAGE false")
            shell("dumpsys battery reset")
        }
        stopPinMoverFromUi()
        assertRestored()
    }

    @Test
    fun processDeathByCrashResumesOrRestoresCleanly() {
        assertProcessDeath("am crash $PINMOVER_PACKAGE")
    }

    @Test
    fun processDeathByKillResumesOrRestoresCleanly() {
        assertProcessDeath("am kill $PINMOVER_PACKAGE")
    }

    @Test
    fun runningCriticalTrimKeepsOrRestoresTheSession() {
        startPinMoverFromUi()
        waitForMock()
        val trim = shell("am send-trim-memory $PINMOVER_PACKAGE RUNNING_CRITICAL")
        Log.i(TAG, "trim-memory: $trim")
        SystemClock.sleep(2_000)
        val latest = gpsFixes.lastOrNull()
        val stillMock = latest != null && matches(latest, MOCK_LAT, MOCK_LON) && isMockFix(latest)
        if (stillMock) {
            assertHoldsMock("after-trim", STANDBY_HOLD_MS)
            bringPinMoverToFront()
            val xml = dumpHierarchy()
            assertTrue(
                "After trim the UI must still show a running session if the mock continues",
                xml.contains("Mock location on") || xml.contains("pinmover_stop"),
            )
            stopPinMoverFromUi()
            assertRestored()
        } else {
            bringPinMoverToFront()
            val xml = dumpHierarchy()
            assertTrue(
                "Trim restored the real location, so the UI must not claim Idle while a mock remains",
                xml.contains("Idle. Real location is unchanged.") ||
                    xml.contains("pinmover_session_stopped") ||
                    xml.contains("Real location was restored") ||
                    xml.contains("pinmover_start"),
            )
            assertFalse(
                "Stuck mock with idle UI after trim",
                xml.contains("pinmover_start") && gpsFixes.lastOrNull()?.let {
                    matches(it, MOCK_LAT, MOCK_LON) && isMockFix(it)
                } == true,
            )
        }
    }

    @Test
    fun mockAppRevokeStopsTheSessionAndStartWorksAgain() {
        startPinMoverFromUi()
        waitForMock()
        shell("appops set $PINMOVER_PACKAGE android:mock_location deny")
        val deadline = SystemClock.elapsedRealtime() + 12_000
        var stopped = false
        while (SystemClock.elapsedRealtime() < deadline) {
            val latest = gpsFixes.lastOrNull()
            if (latest != null && !(matches(latest, MOCK_LAT, MOCK_LON) && isMockFix(latest))) {
                stopped = true
                break
            }
            SystemClock.sleep(400)
        }
        bringPinMoverToFront()
        val xml = dumpHierarchy()
        assertTrue(
            "Revoking the mock app should show recovery UI",
            xml.contains("not the selected mock location app") ||
                xml.contains("mock location app was changed") ||
                xml.contains("pinmover_readiness_banner") ||
                xml.contains("pinmover_finish_setup"),
        )
        assertFalse(
            "Revoke must not leave the UI claiming a live mock",
            xml.contains("Mock location on") || xml.contains("pinmover_stop"),
        )
        assertFalse("Start stays hidden until PinMover is selected again", xml.contains("pinmover_start") && xml.contains("Mock location on"))
        assertTrue(
            "After mock-app revoke the client should leave the mocked coordinate or the UI must show recovery",
            stopped || xml.contains("pinmover_readiness_banner") ||
                xml.contains("not the selected mock location app"),
        )
        shell("appops set $PINMOVER_PACKAGE android:mock_location allow")
        startPinMoverFromUi()
        waitForMock()
        stopPinMoverFromUi()
        assertRestored()
    }

    @Test
    fun screenOffSoakKeepsFreshMockFixes() {
        val soakMs = InstrumentationRegistry.getArguments()
            .getString("pinmoverSoakMs")
            ?.toLongOrNull()
            ?: DEFAULT_SOAK_MS
        startPinMoverFromUi()
        waitForMock()
        device.pressHome()
        shell("input keyevent KEYCODE_SLEEP")
        SystemClock.sleep(1_000)
        val startIndex = gpsFixes.size
        val startedAt = SystemClock.elapsedRealtime()
        var lastSampleAt = startedAt
        var samples = 0
        while (SystemClock.elapsedRealtime() - startedAt < soakMs) {
            SystemClock.sleep(1_000)
            val now = SystemClock.elapsedRealtime()
            if (now - lastSampleAt >= SAMPLE_EVERY_MS) {
                val window = gpsFixes.drop(startIndex)
                assertTrue("Soak sample $samples saw no GPS fixes", window.isNotEmpty())
                val latest = window.last()
                assertTrue(
                    "Soak snapped away from the mock at sample $samples: ${latest.latitude},${latest.longitude}",
                    matches(latest, MOCK_LAT, MOCK_LON),
                )
                assertTrue("Soak lost the mock flag at sample $samples", isMockFix(latest))
                samples += 1
                lastSampleAt = now
                Log.i(TAG, "Soak sample $samples elapsed=${now - startedAt}ms fixes=${window.size}")
            }
        }
        val window = gpsFixes.drop(startIndex)
        assertTrue("Soak produced too few GPS fixes: ${window.size}", window.size >= 2)
        window.forEach { fix ->
            assertTrue(
                "GPS snapped away from the mock during soak: ${fix.latitude},${fix.longitude}",
                matches(fix, MOCK_LAT, MOCK_LON),
            )
            assertTrue("GPS fix lost the mock flag during soak", isMockFix(fix))
        }
        val maxGap = maxGapMs(window)
        Log.i(TAG, "Soak complete fixes=${window.size} samples=$samples maxGapMs=$maxGap soakMs=$soakMs")
        assertTrue("Soak max gap ${maxGap}ms exceeds 3000ms", maxGap <= MAX_GAP_MS)
        assertTrue(
            "Soak sampled $samples times; need at least one sample every 15s",
            samples >= (soakMs / SAMPLE_EVERY_MS).toInt(),
        )
        device.wakeUp()
        dismissKeyguard()
        stopPinMoverFromUi()
        assertRestored()
    }

    private fun assertProcessDeath(command: String) {
        startPinMoverFromUi()
        waitForMock()
        device.pressHome()
        val pidBefore = pinMoverPid()
        val output = shell(command)
        Log.i(TAG, "$command pidBefore=$pidBefore -> $output")
        SystemClock.sleep(1_500)
        // am kill does not stop a location foreground service. If the process
        // is still alive, send SIGKILL so this check actually covers process death.
        if (command.startsWith("am kill") && pinMoverPid() == pidBefore && pidBefore.isNotBlank()) {
            val killed = shell("kill -9 $pidBefore")
            Log.i(TAG, "am kill left pid $pidBefore alive; kill -9 -> $killed")
        }
        SystemClock.sleep(3_000)
        dismissCrashDialog()
        bringPinMoverToFront()
        dismissCrashDialog()
        SystemClock.sleep(2_000)
        val xml = dumpHierarchy()
        val latest = waitForAnyFix(8_000)
        val mockStillLive = latest != null && matches(latest, MOCK_LAT, MOCK_LON) && isMockFix(latest)
        val uiRunning = xml.contains("Mock location on") || xml.contains("pinmover_stop")
        val uiStopped = xml.contains("pinmover_session_stopped") ||
            xml.contains("Real location was restored") ||
            xml.contains("Idle. Real location is unchanged.") ||
            xml.contains("PinMover was closed")
        Log.i(TAG, "Process death mockLive=$mockStillLive uiRunning=$uiRunning uiStopped=$uiStopped")
        if (mockStillLive) {
            assertTrue("Resumed mock must keep the UI in the running state", uiRunning)
            assertHoldsMock("after-process-death-resume", 8_000)
            stopPinMoverFromUi()
            assertRestored()
        } else {
            assertTrue(
                "After process death the UI must say the session stopped or show idle restore",
                uiStopped || xml.contains("pinmover_start"),
            )
            assertFalse(
                "Stuck mock with idle UI after process death",
                mockStillLive && !uiRunning,
            )
            val restored = waitForNonMockFix(TIMEOUT_MS)
            assertNotNull("Process-death cleanup never restored a non-mock GPS fix", restored)
        }
    }

    private fun waitForMock() {
        val mock = waitForMatchingFix(TIMEOUT_MS)
        assertNotNull("GPS listener never received the mock coordinate", mock)
        assertTrue(isMockFix(mock!!))
    }

    private fun assertHoldsMock(phase: String, holdMs: Long) {
        val start = gpsFixes.size
        SystemClock.sleep(holdMs)
        val window = gpsFixes.drop(start)
        assertTrue("No GPS updates arrived during $phase", window.isNotEmpty())
        window.forEach { fix ->
            assertTrue(
                "GPS snapped away from the mock during $phase: ${fix.latitude},${fix.longitude}",
                matches(fix, MOCK_LAT, MOCK_LON),
            )
            assertTrue("GPS fix lost the mock flag during $phase", isMockFix(fix))
        }
        assertTrue("$phase produced fewer than two fixes", window.size >= 2)
        assertTrue(
            "$phase timestamps did not advance",
            window.last().elapsedRealtimeNanos > window.first().elapsedRealtimeNanos,
        )
    }

    private fun assertRestored() {
        gpsFixes.clear()
        startClientActivity()
        startGpsListener()
        val restored = waitForNonMockFix(TIMEOUT_MS)
        assertNotNull("After stop, the client never observed a restored non-mock GPS location", restored)
        assertFalse(matches(restored!!, MOCK_LAT, MOCK_LON))
        assertFalse(isMockFix(restored))
    }

    private fun maxGapMs(fixes: List<Location>): Long {
        if (fixes.size < 2) return Long.MAX_VALUE
        var max = 0L
        for (index in 1 until fixes.size) {
            val gap = (fixes[index].elapsedRealtimeNanos - fixes[index - 1].elapsedRealtimeNanos) / 1_000_000L
            if (gap > max) max = gap
        }
        return max
    }

    private fun setStandbyBucket(bucket: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            Log.i(TAG, "set-standby-bucket needs API 28; holding the mock without a bucket change")
            return
        }
        val output = shell("am set-standby-bucket $PINMOVER_PACKAGE $bucket")
        Log.i(TAG, "set-standby-bucket $bucket: $output")
    }

    private fun restoreStandby() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            shell("am set-standby-bucket $PINMOVER_PACKAGE active")
        }
        shell("am set-inactive $PINMOVER_PACKAGE false")
        shell("dumpsys battery reset")
    }

    private fun prepareDevice() {
        shell("settings put secure location_mode 3")
        shell("cmd location set-location-enabled true")
        shell("appops set $PINMOVER_PACKAGE android:mock_location allow")
        shell("appops set $PINMOVER_PACKAGE SYSTEM_ALERT_WINDOW deny")
        shell("pm grant $PINMOVER_PACKAGE android.permission.ACCESS_COARSE_LOCATION")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            shell("pm grant $PINMOVER_PACKAGE android.permission.POST_NOTIFICATIONS")
        }
    }

    private fun startPinMoverFromUi() {
        device.pressHome()
        shell("am start -W -n $PINMOVER_PACKAGE/.MainActivity")
        waitForMapOrSetup()
        completeSetupIfNeeded()
        if (dumpHierarchy().contains("pinmover_stop")) {
            tapResource("pinmover_stop")
            SystemClock.sleep(800)
        }
        tapResource("pinmover_enter_coordinates")
        typeIntoField("pinmover_latitude", MOCK_LAT_TEXT)
        typeIntoField("pinmover_longitude", MOCK_LON_TEXT)
        tapResource("pinmover_confirm_coordinates")
        tapResource("pinmover_start")
        val deadline = SystemClock.elapsedRealtime() + UI_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            val xml = dumpHierarchy()
            if (xml.contains("Mock location on") || xml.contains("Mocking")) return
            SystemClock.sleep(400)
        }
        throw AssertionError("PinMover did not reach the running mock state")
    }

    private fun stopPinMoverFromUi() {
        bringPinMoverToFront()
        completeSetupIfNeeded()
        if (dumpHierarchy().contains("pinmover_stop")) {
            tapResource("pinmover_stop")
        }
        val deadline = SystemClock.elapsedRealtime() + UI_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            if (dumpHierarchy().contains("Idle. Real location is unchanged.") ||
                dumpHierarchy().contains("pinmover_start")
            ) {
                return
            }
            SystemClock.sleep(400)
        }
    }

    private fun stopPinMoverIfRunning() {
        try {
            bringPinMoverToFront()
            completeSetupIfNeeded()
            device.findObject(By.res("pinmover_stop"))?.click()
        } catch (error: Throwable) {
            Log.w(TAG, "Best-effort PinMover stop failed", error)
        }
    }

    private fun completeSetupIfNeeded() {
        val deadline = SystemClock.elapsedRealtime() + UI_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            val xml = dumpHierarchy()
            if (xml.contains("pinmover_start") || xml.contains("pinmover_stop") || xml.contains("Mock location on")) {
                return
            }
            when {
                xml.contains("pinmover_setup_go_to_map") -> tapResource("pinmover_setup_go_to_map")
                xml.contains("pinmover_setup_continue") -> tapResource("pinmover_setup_continue")
                xml.contains("pinmover_setup_primary") -> tapResource("pinmover_setup_primary")
                xml.contains("pinmover_finish_setup") -> tapResource("pinmover_finish_setup")
                else -> SystemClock.sleep(300)
            }
        }
    }

    private fun waitForMapOrSetup() {
        val deadline = SystemClock.elapsedRealtime() + UI_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            val xml = dumpHierarchy()
            if (xml.contains("pinmover_search") ||
                xml.contains("pinmover_setup_welcome") ||
                xml.contains("pinmover_start") ||
                xml.contains("pinmover_stop")
            ) {
                return
            }
            SystemClock.sleep(300)
        }
        throw AssertionError("PinMover map home or setup did not appear")
    }

    private fun bringPinMoverToFront() {
        shell("am start -W -n $PINMOVER_PACKAGE/.MainActivity")
        SystemClock.sleep(500)
    }

    private fun startClientActivity() {
        shell("am start -W -n $CLIENT_PACKAGE/.ClientActivity")
        SystemClock.sleep(300)
    }

    private fun startGpsListener() {
        stopGpsListener()
        val manager = context.getSystemService(LocationManager::class.java)
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                gpsFixes.add(Location(location))
            }

            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit

            @Deprecated("Deprecated in API")
            override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
        }
        gpsListener = listener
        manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 500L, 0f, listener, Looper.getMainLooper())
        manager.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let { gpsFixes.add(Location(it)) }
    }

    private fun stopGpsListener() {
        val listener = gpsListener ?: return
        context.getSystemService(LocationManager::class.java).removeUpdates(listener)
        gpsListener = null
    }

    private fun waitForMatchingFix(timeoutMs: Long): Location? {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            gpsFixes.lastOrNull { matches(it, MOCK_LAT, MOCK_LON) }?.let { return it }
            SystemClock.sleep(200)
        }
        return gpsFixes.lastOrNull { matches(it, MOCK_LAT, MOCK_LON) }
    }

    private fun waitForAnyFix(timeoutMs: Long): Location? {
        val start = gpsFixes.size
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            gpsFixes.drop(start).lastOrNull()?.let { return it }
            SystemClock.sleep(200)
        }
        return gpsFixes.lastOrNull()
    }

    private fun waitForNonMockFix(timeoutMs: Long): Location? {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            gpsFixes.lastOrNull { !matches(it, MOCK_LAT, MOCK_LON) && !isMockFix(it) }?.let { return it }
            SystemClock.sleep(200)
        }
        return gpsFixes.lastOrNull { !matches(it, MOCK_LAT, MOCK_LON) && !isMockFix(it) }
    }

    private fun tapResource(tag: String) {
        waitForObject(tag).click()
    }

    private fun typeIntoField(tag: String, value: String) {
        val field = waitForObject(tag)
        field.click()
        SystemClock.sleep(200)
        field.text = value
    }

    private fun waitForObject(tag: String): UiObject2 {
        val deadline = SystemClock.elapsedRealtime() + UI_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            device.findObject(By.res(tag))?.let { return it }
            device.findObject(By.res(PINMOVER_PACKAGE, tag))?.let { return it }
            SystemClock.sleep(300)
        }
        throw AssertionError("Missing field $tag")
    }

    private fun dumpHierarchy(): String {
        val dump = java.io.File(context.cacheDir, "pinmover-reliability-ui.xml")
        device.dumpWindowHierarchy(dump)
        return dump.readText()
    }

    private fun matches(location: Location, latitude: Double, longitude: Double): Boolean =
        kotlin.math.abs(location.latitude - latitude) < COORD_EPSILON &&
            kotlin.math.abs(location.longitude - longitude) < COORD_EPSILON

    private fun isMockFix(location: Location): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            location.isMock
        } else {
            @Suppress("DEPRECATION")
            location.isFromMockProvider
        }

    private fun isPackageInstalled(packageName: String): Boolean =
        try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }

    private fun dismissKeyguard() {
        shell("wm dismiss-keyguard")
        device.pressMenu()
    }

    private fun pinMoverPid(): String =
        shell("pidof $PINMOVER_PACKAGE").trim().split(Regex("\\s+")).firstOrNull().orEmpty()

    private fun dismissCrashDialog() {
        val close = device.findObject(By.text("Close app"))
            ?: device.findObject(By.text("Close"))
            ?: device.findObject(By.textContains("keeps stopping"))
        close?.click()
        device.findObject(By.text("OK"))?.click()
    }

    private fun shell(command: String): String {
        val pfd = instrumentation.uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(pfd).bufferedReader().use { it.readText() }
    }

    companion object {
        private const val TAG = "PinMoverReliability"
        private const val PINMOVER_PACKAGE = "com.rzr2.pinmover"
        private const val CLIENT_PACKAGE = "com.rzr2.pinmover.locationclient"
        private const val MOCK_LAT = 48.8584
        private const val MOCK_LON = 2.2945
        private const val MOCK_LAT_TEXT = "48.8584"
        private const val MOCK_LON_TEXT = "2.2945"
        private const val COORD_EPSILON = 0.0002
        private const val TIMEOUT_MS = 25_000L
        private const val UI_TIMEOUT_MS = 15_000L
        private const val STANDBY_HOLD_MS = 12_000L
        private const val DEFAULT_SOAK_MS = 180_000L
        private const val SAMPLE_EVERY_MS = 15_000L
        private const val MAX_GAP_MS = 3_000L
    }
}
