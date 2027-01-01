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
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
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
 * Separate-UID proof that a short route feeds moving GPS and fused mocks,
 * holds while paused, jumps on seek, continues in background and screen-off,
 * then restores the real location after Stop.
 */
@RunWith(AndroidJUnit4::class)
class RoutePlaybackClientTest {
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
        stopPinMoverIfRunning()
        stopGpsListener()
        stopFusedListener()
        device.wakeUp()
        dismissKeyguard()
    }

    @Test
    fun routePlaybackMovesHoldsSeeksAndRestores() {
        startRouteFromDebugLaunch()
        val first = waitForMockNearRoute(TIMEOUT_MS)
        assertNotNull("GPS listener never received a mock fix on the route", first)
        assertTrue(isMockFix(first!!))
        assertFusedMockIfPlayServicesPresent()

        val moving = collectMovingFixes(gpsFixes, MOVE_WINDOW_MS)
        assertTrue("Route playback did not move the GPS mock: $moving", moved(moving))
        moving.forEach { fix ->
            assertTrue("GPS fix left the route corridor", nearRoute(fix))
            assertTrue(isMockFix(fix))
        }
        assertTimestampsAdvance(moving, "route-play", "GPS")
        if (playServicesAvailable()) {
            val fusedMoving = collectMovingFixes(fusedFixes, MOVE_WINDOW_MS)
            assertTrue("Route playback did not move the fused mock: $fusedMoving", moved(fusedMoving))
            fusedMoving.forEach { fix ->
                assertTrue("Fused fix left the route corridor", nearRoute(fix))
                assertTrue(isMockFix(fix))
            }
            assertTimestampsAdvance(fusedMoving, "route-play", "fused")
        } else {
            Log.i(TAG, "Skipping fused movement assertion: ${playServicesSkipReason()}")
        }

        device.pressHome()
        SystemClock.sleep(1_000)
        val background = collectMovingFixes(gpsFixes, BACKGROUND_HOLD_MS)
        assertTrue("No GPS updates while PinMover was in the background", background.size >= 2)
        background.forEach { assertTrue(isMockFix(it) && nearRoute(it)) }
        assertTimestampsAdvance(background, "background-home", "GPS")

        shell("input keyevent KEYCODE_SLEEP")
        SystemClock.sleep(1_000)
        val screenOff = collectMovingFixes(gpsFixes, SCREEN_OFF_HOLD_MS)
        assertTrue("No GPS updates while the screen was off", screenOff.size >= 2)
        screenOff.forEach { assertTrue(isMockFix(it) && nearRoute(it)) }
        assertTimestampsAdvance(screenOff, "screen-off", "GPS")

        device.wakeUp()
        dismissKeyguard()
        bringPinMoverToFront()
        waitForObject("pinmover_playback_pause")
        tapResource("pinmover_playback_pause")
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

        val beforeSeek = paused.last()
        tapResource("pinmover_playback_forward")
        SystemClock.sleep(1_500)
        val afterSeek = waitForMovedFix(gpsFixes, beforeSeek, TIMEOUT_MS)
        assertNotNull("Seek forward did not jump the mock along the route", afterSeek)
        assertTrue(nearRoute(afterSeek!!))
        val jump = distanceMeters(beforeSeek, afterSeek)
        assertTrue("Seek jump was only ${jump}m", jump > 20.0)

        tapResource("pinmover_stop")
        gpsFixes.clear()
        fusedFixes.clear()
        startClientActivity()
        startGpsListener()
        startFusedListenerIfAvailable()
        val restored = waitForNonMockFix(gpsFixes, TIMEOUT_MS)
        assertNotNull("After stop, the client never observed a restored non-mock GPS location", restored)
        assertFalse(isMockFix(restored!!))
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
            if (xml.contains("pinmover_playback_sheet") || xml.contains("Mock location on")) return
            SystemClock.sleep(400)
        }
        throw AssertionError("PinMover did not start route playback")
    }

    private fun completeSetupIfNeeded() {
        val deadline = SystemClock.elapsedRealtime() + UI_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            val xml = dumpHierarchy()
            if (xml.contains("pinmover_playback_sheet") ||
                xml.contains("pinmover_start") ||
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

    private fun collectMovingFixes(fixes: List<Location>, windowMs: Long): List<Location> {
        val start = fixes.size
        SystemClock.sleep(windowMs)
        return fixes.drop(start).filter { isMockFix(it) }
    }

    private fun moved(fixes: List<Location>): Boolean {
        if (fixes.size < 2) return false
        return distanceMeters(fixes.first(), fixes.last()) > 8.0
    }

    private fun waitForMockNearRoute(timeoutMs: Long): Location? {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            gpsFixes.lastOrNull { isMockFix(it) && nearRoute(it) }?.let { return it }
            SystemClock.sleep(200)
        }
        return gpsFixes.lastOrNull { isMockFix(it) && nearRoute(it) }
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

    private fun assertFusedMockIfPlayServicesPresent() {
        if (!playServicesAvailable()) {
            Log.i(TAG, "Skipping fused assertion: ${playServicesSkipReason()}")
            return
        }
        val deadline = SystemClock.elapsedRealtime() + TIMEOUT_MS
        var match: Location? = null
        while (SystemClock.elapsedRealtime() < deadline) {
            match = fusedFixes.lastOrNull { isMockFix(it) && nearRoute(it) }
            if (match != null) break
            SystemClock.sleep(200)
        }
        assertNotNull("Fused client never received a mock fix on the route", match)
    }

    private fun assertTimestampsAdvance(fixes: List<Location>, phase: String, label: String) {
        assertTrue("$label produced fewer than two fixes during $phase", fixes.size >= 2)
        assertTrue("$label wall time did not advance during $phase", fixes.last().time > fixes.first().time)
        assertTrue(
            "$label elapsed realtime did not advance during $phase",
            fixes.last().elapsedRealtimeNanos > fixes.first().elapsedRealtimeNanos,
        )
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
        shell("am start -W -n $PINMOVER_PACKAGE/.MainActivity")
        completeSetupIfNeeded()
        if (dumpHierarchy().contains("pinmover_setup_not_now")) {
            tapResource("pinmover_setup_not_now")
        }
    }

    private fun stopPinMoverIfRunning() {
        try {
            bringPinMoverToFront()
            device.findObject(By.res("pinmover_stop"))?.click()
        } catch (error: Throwable) {
            Log.w(TAG, "Best-effort PinMover stop failed", error)
        }
    }

    private fun bringPinMoverToFront() {
        shell("am start -W -n $PINMOVER_PACKAGE/.MainActivity")
        SystemClock.sleep(500)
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
        val dump = java.io.File(context.cacheDir, "pinmover-route-ui.xml")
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

    private fun startFusedListenerIfAvailable() {
        if (!playServicesAvailable()) return
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.locations.forEach { fusedFixes.add(Location(it)) }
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

    private fun waitForNonMockFix(fixes: List<Location>, timeoutMs: Long): Location? {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            fixes.lastOrNull { !isMockFix(it) }?.let { return it }
            SystemClock.sleep(200)
        }
        return fixes.lastOrNull { !isMockFix(it) }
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
        private const val TAG = "PinMoverRouteClient"
        private const val PINMOVER_PACKAGE = "io.github.vkrv.pinmover"
        private const val CLIENT_PACKAGE = "io.github.vkrv.pinmover.locationclient"
        private const val TIMEOUT_MS = 25_000L
        private const val UI_TIMEOUT_MS = 20_000L
        private const val MOVE_WINDOW_MS = 6_000L
        private const val BACKGROUND_HOLD_MS = 12_000L
        private const val SCREEN_OFF_HOLD_MS = 12_000L
        private const val PAUSE_HOLD_MS = 4_000L
    }
}
