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
 * Separate-UID proof that starting mock from a saved favorite still feeds
 * GPS and fused clients, then Stop restores the real location.
 */
@RunWith(AndroidJUnit4::class)
class FavoriteStartClientTest {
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
    fun startingMockFromFavoriteUpdatesClientThenStopRestores() {
        saveFavoriteFromUi()
        startFavoriteFromPlaces()
        startClientActivity()
        startGpsListener()
        val gpsMock = waitForMatchingFix(gpsFixes, MOCK_LAT, MOCK_LON, TIMEOUT_MS)
        assertNotNull("GPS listener never received the mock started from a favorite", gpsMock)
        assertTrue("GPS mock fix should remain marked as mock", isMockFix(gpsMock!!))
        assertFusedMockIfPlayServicesPresent()

        stopPinMoverFromUi()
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
    }

    private fun saveFavoriteFromUi() {
        device.pressHome()
        shell("am start -W -n $PINMOVER_PACKAGE/.MainActivity")
        waitForMapOrSetup()
        completeSetupIfNeeded()
        tapResource("pinmover_enter_coordinates")
        typeIntoField("pinmover_latitude", MOCK_LAT_TEXT)
        typeIntoField("pinmover_longitude", MOCK_LON_TEXT)
        tapResource("pinmover_confirm_coordinates")
        tapResource("pinmover_favorite")
        SystemClock.sleep(500)
    }

    private fun startFavoriteFromPlaces() {
        tapResource("pinmover_nav_places")
        waitForObject("pinmover_place_overflow")
        tapResource("pinmover_place_overflow")
        tapResource("pinmover_place_start")
        val deadline = SystemClock.elapsedRealtime() + UI_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            val xml = dumpHierarchy()
            if (xml.contains("Mock location on") || xml.contains("Mocking")) return
            SystemClock.sleep(400)
        }
        throw AssertionError("PinMover did not start mocking from the saved favorite")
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
        val xml = dumpHierarchy()
        Log.e(TAG, "Idle sentence missing after favorite stop\n$xml")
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
    }

    private fun tapResource(tag: String) {
        waitForObject(tag).click()
    }

    private fun waitForObject(tag: String): UiObject2 {
        val deadline = SystemClock.elapsedRealtime() + UI_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            device.findObject(By.res(tag))?.let { return it }
            SystemClock.sleep(300)
        }
        val xml = dumpHierarchy()
        Log.e(TAG, "Missing node tag=$tag\n$xml")
        throw AssertionError("Missing field $tag")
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

    private fun dumpHierarchy(): String {
        val dump = java.io.File(context.cacheDir, "pinmover-ui.xml")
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
        if (!playServicesAvailable()) {
            Log.i(TAG, "Skipping fused listener: ${playServicesSkipReason()}")
            return
        }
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

    private fun assertFusedMockIfPlayServicesPresent() {
        if (!playServicesAvailable()) {
            Log.i(TAG, "Skipping fused assertion: ${playServicesSkipReason()}")
            return
        }
        val fusedMock = waitForMatchingFix(fusedFixes, MOCK_LAT, MOCK_LON, TIMEOUT_MS)
        assertNotNull("Fused client never received the mock started from a favorite", fusedMock)
        assertTrue("Fused mock fix should remain marked as mock", isMockFix(fusedMock!!))
    }

    private fun waitForMatchingFix(
        fixes: List<Location>,
        latitude: Double,
        longitude: Double,
        timeoutMs: Long,
    ): Location? {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            fixes.lastOrNull { matches(it, latitude, longitude) }?.let { return it }
            SystemClock.sleep(200)
        }
        return fixes.lastOrNull { matches(it, latitude, longitude) }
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
        fixes.lastOrNull { fix -> !matches(fix, MOCK_LAT, MOCK_LON) && !isMockFix(fix) }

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
        private const val TAG = "PinMoverFavoriteClient"
        private const val PINMOVER_PACKAGE = "com.rzr2.pinmover"
        private const val CLIENT_PACKAGE = "com.rzr2.pinmover.locationclient"
        private const val MOCK_LAT = 48.8584
        private const val MOCK_LON = 2.2945
        private const val MOCK_LAT_TEXT = "48.8584"
        private const val MOCK_LON_TEXT = "2.2945"
        private const val COORD_EPSILON = 0.0002
        private const val TIMEOUT_MS = 25_000L
        private const val UI_TIMEOUT_MS = 15_000L
    }
}
