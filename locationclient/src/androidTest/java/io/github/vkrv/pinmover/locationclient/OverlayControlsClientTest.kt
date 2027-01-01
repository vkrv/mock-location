package io.github.vkrv.pinmover.locationclient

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
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Separate-UID proof that the floating playback widget, notification actions,
 * and joystick change what this client receives while PinMover is in the
 * background and this client is in front.
 */
@RunWith(AndroidJUnit4::class)
class OverlayControlsClientTest {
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
        stopPinMoverIfRunning()
        stopGpsListener()
        shell("appops set $PINMOVER_PACKAGE SYSTEM_ALERT_WINDOW deny")
        device.wakeUp()
        dismissKeyguard()
    }

    @Test
    fun widgetPauseRewindAndFastForwardChangeClientFixes() {
        startRouteFromDebugLaunch()
        val first = waitForMockNearRoute(TIMEOUT_MS)
        assertNotNull("GPS listener never received a mock fix on the route", first)

        leavePinMoverForClient()
        waitForOverlay("pinmover_widget_pause")
        tapOverlay("pinmover_widget_pause")
        SystemClock.sleep(1_500)
        val pauseStart = gpsFixes.size
        SystemClock.sleep(PAUSE_HOLD_MS)
        val paused = gpsFixes.drop(pauseStart).filter { isMockFix(it) }
        assertTrue("Pause produced fewer than three GPS fixes", paused.size >= 3)
        val hold = paused.first()
        paused.forEach { fix ->
            assertTrue(
                "Paused mock moved from ${hold.latitude},${hold.longitude} to ${fix.latitude},${fix.longitude}",
                matches(fix, hold.latitude, hold.longitude),
            )
            assertTrue("Paused mock speed was ${fix.speed}", !fix.hasSpeed() || fix.speed <= 0.15f)
        }

        val beforeForward = paused.last()
        tapOverlay("pinmover_widget_forward")
        SystemClock.sleep(1_500)
        val afterForward = waitForMovedFix(gpsFixes, beforeForward, TIMEOUT_MS)
        assertNotNull("Widget fast-forward did not jump the mock along the route", afterForward)
        assertTrue(nearRoute(afterForward!!))
        assertTrue("Seek jump was only ${distanceMeters(beforeForward, afterForward)}m", distanceMeters(beforeForward, afterForward) > 20.0)

        val beforeRewind = afterForward
        tapOverlay("pinmover_widget_rewind")
        SystemClock.sleep(1_500)
        val afterRewind = waitForMovedFix(gpsFixes, beforeRewind, TIMEOUT_MS)
        assertNotNull("Widget rewind did not jump the mock along the route", afterRewind)
        assertTrue(nearRoute(afterRewind!!))
    }

    @Test
    fun notificationPauseRewindAndFastForwardChangeClientFixes() {
        startRouteFromDebugLaunch()
        assertNotNull(waitForMockNearRoute(TIMEOUT_MS))
        leavePinMoverForClient()

        clickNotificationAction("Pause")
        device.pressBack()
        waitForPausedMock()
        val pauseStart = gpsFixes.size
        SystemClock.sleep(PAUSE_HOLD_MS)
        val paused = gpsFixes.drop(pauseStart).filter { isMockFix(it) }
        assertTrue("Notification pause produced fewer than three GPS fixes", paused.size >= 3)
        val hold = paused.first()
        paused.forEach { fix ->
            assertTrue(matches(fix, hold.latitude, hold.longitude))
            assertTrue(!fix.hasSpeed() || fix.speed <= 0.15f)
        }

        clickNotificationAction("Fast-forward")
        device.pressBack()
        SystemClock.sleep(1_500)
        val afterForward = waitForMovedFix(gpsFixes, hold, TIMEOUT_MS)
        assertNotNull("Notification fast-forward did not jump the mock", afterForward)
        assertTrue(distanceMeters(hold, afterForward!!) > 20.0)

        clickNotificationAction("Rewind")
        device.pressBack()
        SystemClock.sleep(1_500)
        val afterRewind = waitForMovedFix(gpsFixes, afterForward, TIMEOUT_MS)
        assertNotNull("Notification rewind did not jump the mock", afterRewind)
    }

    @Test
    fun joystickDragMovesClientLocationNorth() {
        startJoystickFromDebugLaunch()
        val first = waitForMockFix(TIMEOUT_MS)
        assertNotNull("GPS listener never received a mock fix for the joystick session", first)
        leavePinMoverForClient()
        tapOverlay("pinmover_joystick_drive")
        val pad = waitForOverlay("pinmover_joystick_pad")
        val bounds = pad.visibleBounds
        val startX = bounds.centerX()
        val startY = bounds.centerY()
        val beforeDrag = gpsFixes.size
        // UiAutomator swipe steps are about 5 ms each. Hold north long enough
        // for several 1 Hz ticks at Drive speed so the client sees a clear jump.
        device.swipe(startX, startY, startX, startY - (bounds.height() / 2).coerceAtLeast(40), 400)
        SystemClock.sleep(3_000)
        val afterDrag = gpsFixes.drop(beforeDrag).filter { isMockFix(it) }
        val moved = afterDrag.lastOrNull()
        assertNotNull("Joystick drag produced no mock fix", moved)
        assertTrue(
            "Joystick north drag did not increase latitude from ${first!!.latitude} to ${moved!!.latitude}",
            moved.latitude > first.latitude + 0.00002,
        )
        if (afterDrag.any { it.hasSpeed() }) {
            assertTrue(
                "Joystick drag never reported a moving mock speed",
                afterDrag.any { it.hasSpeed() && it.speed > 0.2f },
            )
        }
    }

    private fun startRouteFromDebugLaunch() {
        device.pressHome()
        shell("am force-stop $PINMOVER_PACKAGE")
        shell(
            "am start -W -n $PINMOVER_PACKAGE/.MainActivity " +
                "--ez pinmover_start_route true --es pinmover_night_mode no",
        )
        completeSetupIfNeeded()
        val deadline = SystemClock.elapsedRealtime() + UI_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            val xml = dumpHierarchy()
            if (xml.contains("pinmover_playback_sheet") || xml.contains("pinmover_widget")) return
            SystemClock.sleep(400)
        }
        throw AssertionError("PinMover did not start route playback")
    }

    private fun startJoystickFromDebugLaunch() {
        device.pressHome()
        shell("am force-stop $PINMOVER_PACKAGE")
        shell(
            "am start -W -n $PINMOVER_PACKAGE/.MainActivity " +
                "--ez pinmover_start_joystick true --es pinmover_night_mode no",
        )
        completeSetupIfNeeded()
        val deadline = SystemClock.elapsedRealtime() + UI_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            val xml = dumpHierarchy()
            if (xml.contains("pinmover_joystick") || xml.contains("Mock location on")) return
            SystemClock.sleep(400)
        }
        throw AssertionError("PinMover did not start the joystick")
    }

    private fun leavePinMoverForClient() {
        device.pressHome()
        startClientActivity()
        SystemClock.sleep(800)
    }

    private fun waitForOverlay(tag: String): androidx.test.uiautomator.UiObject2 {
        val deadline = SystemClock.elapsedRealtime() + UI_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            device.findObject(By.res(tag))?.let { return it }
            device.findObject(By.res(PINMOVER_PACKAGE, tag))?.let { return it }
            SystemClock.sleep(300)
        }
        throw AssertionError("Missing overlay control $tag")
    }

    private fun tapOverlay(tag: String) {
        waitForOverlay(tag).click()
    }

    private fun clickNotificationAction(label: String) {
        val deadline = SystemClock.elapsedRealtime() + UI_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            device.openNotification()
            SystemClock.sleep(400)
            val action = device.findObject(By.desc(label))
                ?: device.findObject(By.text(label))
            if (action != null) {
                try {
                    // Coordinate taps can land on the notification body after the
                    // 1 Hz shade rebuild and open PinMover instead of the action.
                    action.click()
                } catch (_: androidx.test.uiautomator.StaleObjectException) {
                    SystemClock.sleep(300)
                    continue
                }
                SystemClock.sleep(500)
                if (pinMoverUiInFront()) {
                    device.pressBack()
                    startClientActivity()
                    SystemClock.sleep(300)
                    continue
                }
                return
            }
            SystemClock.sleep(300)
        }
        throw AssertionError("Missing notification action $label")
    }

    private fun pinMoverUiInFront(): Boolean {
        val xml = dumpHierarchy()
        return xml.contains("package=\"$PINMOVER_PACKAGE\"") &&
            (
                xml.contains("pinmover_start") ||
                    xml.contains("pinmover_stop") ||
                    xml.contains("pinmover_playback_sheet") ||
                    xml.contains("pinmover_search")
                )
    }

    private fun waitForPausedMock() {
        val deadline = SystemClock.elapsedRealtime() + TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            val latest = gpsFixes.lastOrNull { isMockFix(it) }
            if (latest != null && (!latest.hasSpeed() || latest.speed <= 0.15f)) return
            SystemClock.sleep(200)
        }
    }

    private fun completeSetupIfNeeded() {
        val deadline = SystemClock.elapsedRealtime() + UI_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            val xml = dumpHierarchy()
            if (xml.contains("pinmover_playback_sheet") ||
                xml.contains("pinmover_start") ||
                xml.contains("pinmover_joystick") ||
                xml.contains("Mock location on")
            ) {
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

    private fun waitForMockNearRoute(timeoutMs: Long): Location? {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            gpsFixes.lastOrNull { isMockFix(it) && nearRoute(it) }?.let { return it }
            SystemClock.sleep(200)
        }
        return gpsFixes.lastOrNull { isMockFix(it) && nearRoute(it) }
    }

    private fun waitForMockFix(timeoutMs: Long): Location? {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            gpsFixes.lastOrNull { isMockFix(it) }?.let { return it }
            SystemClock.sleep(200)
        }
        return gpsFixes.lastOrNull { isMockFix(it) }
    }

    private fun waitForMovedFix(fixes: List<Location>, origin: Location, timeoutMs: Long): Location? {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            fixes.lastOrNull { isMockFix(it) && distanceMeters(origin, it) > 20.0 }?.let { return it }
            SystemClock.sleep(200)
        }
        return fixes.lastOrNull { isMockFix(it) && distanceMeters(origin, it) > 20.0 }
    }

    private fun nearRoute(location: Location): Boolean {
        val minLat = 48.8570
        val maxLat = 48.8630
        val minLon = 2.2930
        val maxLon = 2.2995
        return location.latitude in minLat..maxLat && location.longitude in minLon..maxLon
    }

    private fun prepareDevice() {
        shell("settings put secure location_mode 3")
        shell("cmd location set-location-enabled true")
        shell("appops set $PINMOVER_PACKAGE android:mock_location allow")
        shell("appops set $PINMOVER_PACKAGE SYSTEM_ALERT_WINDOW allow")
        shell("pm grant $PINMOVER_PACKAGE android.permission.ACCESS_COARSE_LOCATION")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            shell("pm grant $PINMOVER_PACKAGE android.permission.POST_NOTIFICATIONS")
        }
        shell("am start -W -n $PINMOVER_PACKAGE/.MainActivity")
        completeSetupIfNeeded()
        if (dumpHierarchy().contains("pinmover_setup_not_now")) {
            tapResource("pinmover_setup_not_now")
        }
    }

    private fun stopPinMoverIfRunning() {
        try {
            shell("am start -W -n $PINMOVER_PACKAGE/.MainActivity")
            device.findObject(By.res("pinmover_stop"))?.click()
        } catch (_: Throwable) {
        }
        shell("am force-stop $PINMOVER_PACKAGE")
    }

    private fun tapResource(tag: String) {
        waitForObject(tag).click()
    }

    private fun waitForObject(tag: String): androidx.test.uiautomator.UiObject2 {
        val deadline = SystemClock.elapsedRealtime() + UI_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            device.findObject(By.res(tag))?.let { return it }
            SystemClock.sleep(300)
        }
        throw AssertionError("Missing field $tag")
    }

    private fun dumpHierarchy(): String {
        val dump = java.io.File(context.cacheDir, "pinmover-overlay-ui.xml")
        device.dumpWindowHierarchy(dump)
        return dump.readText()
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
        manager.requestLocationUpdates(
            LocationManager.GPS_PROVIDER,
            500L,
            0f,
            listener,
            Looper.getMainLooper(),
        )
    }

    private fun stopGpsListener() {
        val listener = gpsListener ?: return
        context.getSystemService(LocationManager::class.java).removeUpdates(listener)
        gpsListener = null
    }

    private fun matches(location: Location, latitude: Double, longitude: Double): Boolean =
        kotlin.math.abs(location.latitude - latitude) < 0.00005 &&
            kotlin.math.abs(location.longitude - longitude) < 0.00005

    private fun distanceMeters(from: Location, to: Location): Double {
        val result = FloatArray(1)
        Location.distanceBetween(from.latitude, from.longitude, to.latitude, to.longitude, result)
        return result[0].toDouble()
    }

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

    private fun shell(command: String): String {
        val pfd = instrumentation.uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(pfd).bufferedReader().use { it.readText() }
    }

    companion object {
        private const val PINMOVER_PACKAGE = "io.github.vkrv.pinmover"
        private const val CLIENT_PACKAGE = "io.github.vkrv.pinmover.locationclient"
        private const val TIMEOUT_MS = 25_000L
        private const val UI_TIMEOUT_MS = 20_000L
        private const val PAUSE_HOLD_MS = 4_000L
    }
}
