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
import androidx.test.uiautomator.Until
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.Tasks
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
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
 * Separate-UID client that proves PinMover's mock is visible in the
 * foreground, after Home, with the screen off, and in Doze, then restored
 * after stop.
 */
@RunWith(AndroidJUnit4::class)
class MockLocationClientTest {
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
    private val fusedFixes = CopyOnWriteArrayList<Location>()
    private var gpsListener: LocationListener? = null
    private var fusedCallback: LocationCallback? = null

    @Before
    fun setUp() {
        assumeTrue(
            "PinMover must be installed as a separate package before this client test",
            isPackageInstalled(PINMOVER_PACKAGE),
        )
        prepareDevice()
        startClientActivity()
        startGpsListener()
        startFusedListenerIfAvailable()
        device.wakeUp()
        dismissKeyguard()
    }

    @After
    fun tearDown() {
        leaveDoze()
        stopPinMoverIfRunning()
        stopGpsListener()
        stopFusedListener()
        device.wakeUp()
        dismissKeyguard()
    }

    @Test
    fun separateClientReadsMockThenStopRestoresRealLocation() {
        startPinMoverFromUi()
        startClientActivity()
        startGpsListener()
        val gpsMock = waitForMatchingFix(gpsFixes, MOCK_LAT, MOCK_LON, TIMEOUT_MS)
        assertNotNull("GPS listener on the separate client never received the mock coordinate", gpsMock)
        assertTrue("GPS mock fix should remain marked as mock", isMockFix(gpsMock!!))
        assertFusedMockIfPlayServicesPresent()

        assertHoldsMock("foreground", HOLD_WINDOW_MS)

        device.pressHome()
        SystemClock.sleep(1_000)
        assertHoldsMock("background-home", BACKGROUND_HOLD_MS)

        shell("input keyevent KEYCODE_SLEEP")
        SystemClock.sleep(1_000)
        assertHoldsMock("screen-off", SCREEN_OFF_HOLD_MS)

        val dozeEntered = enterDoze()
        if (dozeEntered) {
            assertHoldsMock("doze", DOZE_HOLD_MS)
            leaveDoze()
        } else {
            Log.i(TAG, "Skipping doze assertion: emulator did not enter force-idle")
        }

        device.wakeUp()
        dismissKeyguard()
        stopPinMoverFromUi()

        // Drop the pre-mock real fixes. A restore check must observe a new
        // callback after Stop, not an earlier sample still sitting in the list.
        gpsFixes.clear()
        fusedFixes.clear()
        startClientActivity()
        startGpsListener()
        startFusedListenerIfAvailable()

        val restored = waitForNonMockFix(gpsFixes, TIMEOUT_MS)
        assertNotNull("After stop, the client never observed a restored non-mock GPS location", restored)
        assertFalse(
            "After stop, GPS still reported the mocked coordinate",
            matches(restored!!, MOCK_LAT, MOCK_LON),
        )
        assertFalse("After stop, the restored GPS fix is still marked mock", isMockFix(restored))
        Log.i(
            TAG,
            "Restored GPS fix lat=${restored.latitude} lon=${restored.longitude} mock=${isMockFix(restored)}",
        )
        assertFusedRestoredIfPlayServicesPresent()
    }

    private fun assertHoldsMock(phase: String, holdMs: Long) {
        val gpsStart = gpsFixes.size
        val fusedStart = fusedFixes.size
        val startedAt = SystemClock.elapsedRealtime()
        SystemClock.sleep(holdMs)
        val gpsWindow = gpsFixes.drop(gpsStart)
        val fusedWindow = fusedFixes.drop(fusedStart)
        Log.i(
            TAG,
            "Hold $phase for ${SystemClock.elapsedRealtime() - startedAt}ms: " +
                "gps=${gpsWindow.size} fused=${fusedWindow.size}",
        )
        assertTrue("No GPS updates arrived during $phase", gpsWindow.isNotEmpty())
        gpsWindow.forEach { fix ->
            assertTrue(
                "GPS snapped away from the mock during $phase: ${fix.latitude},${fix.longitude}",
                matches(fix, MOCK_LAT, MOCK_LON),
            )
            assertTrue("GPS fix lost the mock flag during $phase", isMockFix(fix))
        }
        assertTimestampsAdvance(gpsWindow, phase, "GPS")
        if (playServicesAvailable()) {
            assertTrue("No fused updates arrived during $phase", fusedWindow.isNotEmpty())
            fusedWindow.forEach { fix ->
                assertTrue(
                    "Fused snapped away from the mock during $phase: ${fix.latitude},${fix.longitude}",
                    matches(fix, MOCK_LAT, MOCK_LON),
                )
            }
            assertTimestampsAdvance(fusedWindow, phase, "Fused")
        } else {
            Log.i(TAG, "Skipping fused $phase assertion: ${playServicesSkipReason()}")
        }
    }

    private fun assertTimestampsAdvance(fixes: List<Location>, phase: String, label: String) {
        assertTrue("$label produced fewer than two fixes during $phase", fixes.size >= 2)
        val first = fixes.first()
        val last = fixes.last()
        assertTrue(
            "$label wall time did not advance during $phase: ${first.time} -> ${last.time}",
            last.time > first.time,
        )
        assertTrue(
            "$label elapsed realtime did not advance during $phase: " +
                "${first.elapsedRealtimeNanos} -> ${last.elapsedRealtimeNanos}",
            last.elapsedRealtimeNanos > first.elapsedRealtimeNanos,
        )
    }

    private fun assertFusedMockIfPlayServicesPresent() {
        if (!playServicesAvailable()) {
            Log.i(TAG, "Skipping fused assertion: ${playServicesSkipReason()}")
            return
        }
        val fusedMock = waitForMatchingFix(fusedFixes, MOCK_LAT, MOCK_LON, TIMEOUT_MS)
        assertNotNull(
            "FusedLocationProviderClient on the separate client never received the mock coordinate",
            fusedMock,
        )
        assertTrue("Fused mock fix should remain marked as mock", isMockFix(fusedMock!!))
    }

    private fun prepareDevice() {
        shell("settings put secure location_mode 3")
        shell("cmd location set-location-enabled true")
        shell("appops set $PINMOVER_PACKAGE android:mock_location allow")
        shell("appops set $PINMOVER_PACKAGE SYSTEM_ALERT_WINDOW deny")
        shell("pm grant $PINMOVER_PACKAGE android.permission.ACCESS_COARSE_LOCATION")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            shell("pm grant $CLIENT_PACKAGE android.permission.ACCESS_BACKGROUND_LOCATION")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            shell("pm grant $PINMOVER_PACKAGE android.permission.POST_NOTIFICATIONS")
        }
        val appOps = shell("appops get $PINMOVER_PACKAGE android:mock_location")
        Log.i(TAG, "PinMover mock_location app-op: $appOps")
        assertTrue(
            "Failed to select PinMover as the mock location app: $appOps",
            appOps.contains("allow", ignoreCase = true),
        )
    }

    private fun completeSetupIfNeeded() {
        val deadline = SystemClock.elapsedRealtime() + UI_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            val xml = dumpHierarchy()
            if (reachedMapHome(xml)) return
            when {
                xml.contains("pinmover_setup_go_to_map") -> tapResource("pinmover_setup_go_to_map")
                xml.contains("pinmover_setup_continue") -> tapResource("pinmover_setup_continue")
                xml.contains("pinmover_setup_primary") -> tapResource("pinmover_setup_primary")
                xml.contains("pinmover_finish_setup") -> tapResource("pinmover_finish_setup")
                else -> SystemClock.sleep(300)
            }
        }
        if (reachedMapHome(dumpHierarchy())) return
        throw AssertionError("PinMover did not reach the map home after setup")
    }

    private fun reachedMapHome(xml: String): Boolean =
        xml.contains("pinmover_start") ||
            xml.contains("pinmover_stop") ||
            xml.contains("Mock location on") ||
            xml.contains("Mocking")

    private fun startPinMoverFromUi() {
        device.pressHome()
        shell("am start -W -n $PINMOVER_PACKAGE/.MainActivity")
        waitForMapOrSetup()
        completeSetupIfNeeded()
        tapResource("pinmover_enter_coordinates")
        typeIntoField("pinmover_latitude", MOCK_LAT_TEXT)
        typeIntoField("pinmover_longitude", MOCK_LON_TEXT)
        tapResource("pinmover_confirm_coordinates")
        tapResource("pinmover_start")
        val deadline = SystemClock.elapsedRealtime() + UI_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            val xml = dumpHierarchy()
            if (xml.contains("Mock location on") || xml.contains("Mocking")) return
            if (xml.contains("not the selected mock location app")) {
                throw AssertionError("PinMover started but was not the selected mock location app")
            }
            SystemClock.sleep(400)
        }
        throw AssertionError("PinMover did not reach the running mock state")
    }

    private fun stopPinMoverFromUi() {
        bringPinMoverToFront()
        completeSetupIfNeeded()
        tapResource("pinmover_stop")
        if (waitForIdleAfterStop()) return
        // API 37 dumps can keep the running sheet after Stop has already restored location.
        bringPinMoverToFront()
        if (waitForIdleAfterStop()) return
        // A fresh process rebuilds the accessibility tree from the idle engine status.
        relaunchPinMoverFresh()
        if (waitForIdleAfterStop()) return
        throw AssertionError("PinMover did not return to idle after stop")
    }

    private fun waitForIdleAfterStop(): Boolean {
        val deadline = SystemClock.elapsedRealtime() + UI_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            val xml = dumpHierarchy()
            if (xml.contains("Idle. Real location is unchanged.") || xml.contains("pinmover_start")) {
                return true
            }
            // API 37 dumps can keep the running sheet after Stop has already
            // restored location. The ongoing notification is the live signal.
            val dumpStillRunning = xml.contains("pinmover_stop") || xml.contains("Mock location on")
            if (dumpStillRunning && !mockNotificationVisible()) {
                return true
            }
            SystemClock.sleep(400)
        }
        return !mockNotificationVisible()
    }

    private fun mockNotificationVisible(): Boolean =
        shell("dumpsys notification --noredact").contains("PinMover is mocking location")

    private fun stopPinMoverIfRunning() {
        try {
            bringPinMoverToFront()
            hideKeyboard()
            try {
                completeSetupIfNeeded()
            } catch (_: Throwable) {
                // Best-effort cleanup should not fail the test teardown.
            }
            device.findObject(By.res("pinmover_stop"))?.click()
        } catch (error: Throwable) {
            Log.w(TAG, "Best-effort PinMover stop failed", error)
        }
    }

    private fun bringPinMoverToFront() {
        shell("am start -W -n $PINMOVER_PACKAGE/.MainActivity")
        SystemClock.sleep(500)
    }

    private fun relaunchPinMoverFresh() {
        shell("am start -W -S -n $PINMOVER_PACKAGE/.MainActivity")
        SystemClock.sleep(800)
    }

    private fun typeIntoField(tag: String, value: String) {
        val field = waitForObject(tag)
        field.click()
        SystemClock.sleep(200)
        field.text = value
        hideKeyboard()
    }

    private fun tapResource(tag: String) {
        waitForObject(tag).click()
        hideKeyboard()
    }

    private fun waitForObject(tag: String): UiObject2 {
        val deadline = SystemClock.elapsedRealtime() + UI_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            hideKeyboard()
            device.findObject(By.res(tag))?.let { return it }
            swipeUp()
            SystemClock.sleep(300)
        }
        val xml = dumpHierarchy()
        Log.e(TAG, "Missing node tag=$tag\n$xml")
        throw AssertionError("Missing field $tag")
    }

    private fun hideKeyboard() {
        val dump = shell("dumpsys input_method")
        if (!dump.contains("mInputShown=true")) return
        // BACK and Escape both dismiss the coordinate sheet on API 29.
        // The sheet already pads for the IME, so leave the keyboard up.
        if (dumpHierarchy().contains("pinmover_confirm_coordinates") ||
            dumpHierarchy().contains("Use this pin")
        ) {
            return
        }
        shell("input keyevent KEYCODE_ESCAPE")
        SystemClock.sleep(300)
    }

    private fun waitForMapOrSetup() {
        val deadline = SystemClock.elapsedRealtime() + UI_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            val xml = dumpHierarchy()
            if (xml.contains("pinmover_search") ||
                xml.contains("pinmover_setup_welcome") ||
                xml.contains("pinmover_setup_continue") ||
                xml.contains("pinmover_start") ||
                xml.contains("pinmover_stop") ||
                xml.contains("pinmover_finish_setup")
            ) {
                return
            }
            SystemClock.sleep(300)
        }
        val xml = dumpHierarchy()
        Log.e(TAG, "PinMover map home or setup did not appear\n$xml")
        throw AssertionError("PinMover map home or setup did not appear")
    }

    private fun waitForUiText(text: String) {
        val deadline = SystemClock.elapsedRealtime() + UI_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            if (dumpHierarchy().contains(text)) return
            SystemClock.sleep(300)
        }
        val xml = dumpHierarchy()
        Log.e(TAG, "PinMover UI did not show '$text'\n$xml")
        throw AssertionError("PinMover UI did not show '$text'")
    }

    private fun swipeUp() {
        device.swipe(
            device.displayWidth / 2,
            (device.displayHeight * 0.7).toInt(),
            device.displayWidth / 2,
            (device.displayHeight * 0.3).toInt(),
            20,
        )
    }

    private fun dumpHierarchy(): String {
        val dump = java.io.File(context.cacheDir, "pinmover-ui.xml")
        device.dumpWindowHierarchy(dump)
        return dump.readText()
    }

    private fun enterDoze(): Boolean {
        shell("dumpsys battery unplug")
        val output = shell("dumpsys deviceidle force-idle")
        Log.i(TAG, "deviceidle force-idle: $output")
        val state = shell("dumpsys deviceidle get deep")
        Log.i(TAG, "deviceidle deep state: $state")
        return output.contains("now forced in", ignoreCase = true) ||
            state.contains("IDLE", ignoreCase = true)
    }

    private fun leaveDoze() {
        shell("dumpsys deviceidle unforce")
        shell("dumpsys battery reset")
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
                Log.i(
                    TAG,
                    "GPS fix lat=${location.latitude} lon=${location.longitude} mock=${isMockFix(location)}",
                )
            }

            override fun onProviderEnabled(provider: String) {
                Log.i(TAG, "GPS provider enabled: $provider")
            }

            override fun onProviderDisabled(provider: String) {
                Log.i(TAG, "GPS provider disabled: $provider")
            }

            @Deprecated("Deprecated in API")
            override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
        }
        gpsListener = listener
        manager.requestLocationUpdates(
            LocationManager.GPS_PROVIDER,
            500L,
            0f,
            listener,
            Looper.getMainLooper(),
        )
        manager.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let { location ->
            gpsFixes.add(Location(location))
            Log.i(TAG, "GPS last known lat=${location.latitude} lon=${location.longitude}")
        }
    }

    private fun stopGpsListener() {
        val listener = gpsListener ?: return
        context.getSystemService(LocationManager::class.java).removeUpdates(listener)
        gpsListener = null
    }

    private fun startFusedListenerIfAvailable() {
        if (!playServicesAvailable()) {
            Log.i(TAG, "Not registering fused listener: ${playServicesSkipReason()}")
            return
        }
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.locations.forEach { location ->
                    fusedFixes.add(Location(location))
                    Log.i(
                        TAG,
                        "Fused fix lat=${location.latitude} lon=${location.longitude} mock=${isMockFix(location)}",
                    )
                }
            }
        }
        fusedCallback = callback
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 500L)
            .setMinUpdateIntervalMillis(250L)
            .build()
        Tasks.await(
            LocationServices.getFusedLocationProviderClient(context)
                .requestLocationUpdates(request, callback, Looper.getMainLooper()),
            10,
            TimeUnit.SECONDS,
        )
    }

    private fun stopFusedListener() {
        val callback = fusedCallback ?: return
        LocationServices.getFusedLocationProviderClient(context).removeLocationUpdates(callback)
        fusedCallback = null
    }

    private fun waitForMatchingFix(
        fixes: List<Location>,
        latitude: Double,
        longitude: Double,
        timeoutMs: Long,
    ): Location? {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            latestMatching(fixes, latitude, longitude)?.let { return it }
            SystemClock.sleep(200)
        }
        return latestMatching(fixes, latitude, longitude)
    }

    private fun assertFusedRestoredIfPlayServicesPresent() {
        if (!playServicesAvailable()) {
            Log.i(TAG, "Skipping fused restore assertion: ${playServicesSkipReason()}")
            return
        }
        val restored = waitForNonMockFix(fusedFixes, TIMEOUT_MS)
        assertNotNull(
            "After stop, the fused client never observed a restored non-mock location",
            restored,
        )
        assertFalse(
            "After stop, fused still reported the mocked coordinate",
            matches(restored!!, MOCK_LAT, MOCK_LON),
        )
        assertFalse("After stop, the restored fused fix is still marked mock", isMockFix(restored))
        Log.i(
            TAG,
            "Restored fused fix lat=${restored.latitude} lon=${restored.longitude} mock=${isMockFix(restored)}",
        )
    }

    private fun waitForNonMockFix(fixes: List<Location>, timeoutMs: Long): Location? {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            latestNonMock(fixes)?.let { return it }
            SystemClock.sleep(200)
        }
        return latestNonMock(fixes)
    }

    private fun latestNonMock(fixes: List<Location>): Location? =
        fixes.lastOrNull { fix ->
            !matches(fix, MOCK_LAT, MOCK_LON) && !isMockFix(fix)
        }

    private fun latestMatching(
        fixes: List<Location>,
        latitude: Double,
        longitude: Double,
    ): Location? = fixes.lastOrNull { matches(it, latitude, longitude) }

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

    private fun playServicesAvailable(): Boolean =
        GoogleApiAvailability.getInstance()
            .isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS

    private fun playServicesSkipReason(): String {
        val status = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context)
        return "Google Play services unavailable on this image (status=$status)"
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

    private fun shell(command: String): String {
        val pfd = instrumentation.uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(pfd).bufferedReader().use { it.readText() }
    }

    companion object {
        private const val TAG = "PinMoverClientTest"
        private const val PINMOVER_PACKAGE = "com.rzr2.pinmover"
        private const val CLIENT_PACKAGE = "com.rzr2.pinmover.locationclient"
        private const val MOCK_LAT = 48.8584
        private const val MOCK_LON = 2.2945
        private const val MOCK_LAT_TEXT = "48.8584"
        private const val MOCK_LON_TEXT = "2.2945"
        private const val COORD_EPSILON = 0.0002
        private const val TIMEOUT_MS = 25_000L
        private const val UI_TIMEOUT_MS = 15_000L
        private const val HOLD_WINDOW_MS = 8_000L
        private const val BACKGROUND_HOLD_MS = 45_000L
        private const val SCREEN_OFF_HOLD_MS = 60_000L
        private const val DOZE_HOLD_MS = 60_000L
    }
}
