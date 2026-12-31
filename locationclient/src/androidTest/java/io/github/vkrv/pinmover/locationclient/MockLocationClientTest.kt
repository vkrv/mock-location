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
import androidx.core.content.ContextCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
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
 * Separate-UID client that proves PinMover's mock is visible, survives screen
 * off, and is removed on stop.
 */
@RunWith(AndroidJUnit4::class)
class MockLocationClientTest {
    @get:Rule
    val permissionRule: GrantPermissionRule = GrantPermissionRule.grant(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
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
    fun separateClientReadsMockThenStopRestoresRealLocation() {
        startPinMoverFromUi()
        val gpsMock = waitForMatchingFix(gpsFixes, MOCK_LAT, MOCK_LON, TIMEOUT_MS)
        assertNotNull("GPS listener on the separate client never received the mock coordinate", gpsMock)
        assertTrue("GPS mock fix should remain marked as mock", isMockFix(gpsMock!!))

        assertFusedMockIfPlayServicesPresent()

        device.sleep()
        SystemClock.sleep(SCREEN_OFF_WAIT_MS)
        val gpsAfterScreenOff = latestMatching(gpsFixes, MOCK_LAT, MOCK_LON)
        assertNotNull("Mock GPS fix disappeared while the screen was off", gpsAfterScreenOff)
        assertTrue(
            "Screen-off GPS fix should still be the mocked coordinate",
            matches(gpsAfterScreenOff!!, MOCK_LAT, MOCK_LON),
        )
        if (playServicesAvailable()) {
            val fusedAfterScreenOff = latestMatching(fusedFixes, MOCK_LAT, MOCK_LON)
            assertNotNull("Mock fused fix disappeared while the screen was off", fusedAfterScreenOff)
        } else {
            Log.i(TAG, "Skipping fused screen-off assertion: ${playServicesSkipReason()}")
        }

        device.wakeUp()
        dismissKeyguard()
        stopPinMoverFromUi()

        val restored = waitForNonMockFix(TIMEOUT_MS)
        assertNotNull("After stop, the client never observed a restored non-mock location", restored)
        assertFalse(
            "After stop, GPS still reported the mocked coordinate",
            matches(restored!!, MOCK_LAT, MOCK_LON),
        )
        assertFalse("After stop, the restored GPS fix is still marked mock", isMockFix(restored))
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
        shell("pm grant $PINMOVER_PACKAGE android.permission.ACCESS_COARSE_LOCATION")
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

    private fun startPinMoverFromUi() {
        device.pressHome()
        shell("am start -W -n $PINMOVER_PACKAGE/.MainActivity")
        assertTrue(
            "PinMover UI did not appear",
            waitForPinMoverControl("pinmover_start") ||
                device.wait(Until.hasObject(By.text("Start")), UI_TIMEOUT_MS),
        )
        setCoordinateField("pinmover_latitude", "Latitude", MOCK_LAT_TEXT)
        setCoordinateField("pinmover_longitude", "Longitude", MOCK_LON_TEXT)
        hideKeyboard()
        val start = findPinMoverObject("pinmover_start")
            ?: device.findObject(By.text("Start"))
        assertNotNull("Start button missing", start)
        start!!.click()
        val running = device.wait(Until.hasObject(By.textContains("Mocking")), UI_TIMEOUT_MS)
        if (!running) {
            val blocked = device.hasObject(By.textContains("not the selected mock location app"))
            throw AssertionError(
                if (blocked) {
                    "PinMover started but was not the selected mock location app"
                } else {
                    "PinMover did not reach the running mock state"
                },
            )
        }
    }

    private fun stopPinMoverFromUi() {
        bringPinMoverToFront()
        waitForPinMoverControl("pinmover_stop")
        val stop = findPinMoverObject("pinmover_stop")
            ?: device.findObject(By.text("Stop"))
        assertNotNull("Stop button missing", stop)
        stop!!.click()
        assertTrue(
            "PinMover did not return to idle after stop",
            device.wait(Until.hasObject(By.textContains("Idle. Real location is unchanged.")), UI_TIMEOUT_MS),
        )
    }

    private fun stopPinMoverIfRunning() {
        try {
            bringPinMoverToFront()
            findPinMoverObject("pinmover_stop")?.click()
            device.wait(Until.hasObject(By.textContains("Idle. Real location is unchanged.")), 5_000)
        } catch (error: Exception) {
            Log.w(TAG, "Best-effort PinMover stop failed", error)
        }
    }

    private fun bringPinMoverToFront() {
        shell("am start -W -n $PINMOVER_PACKAGE/.MainActivity")
        device.wait(Until.hasObject(By.pkg(PINMOVER_PACKAGE)), UI_TIMEOUT_MS)
    }

    private fun setCoordinateField(tag: String, label: String, value: String) {
        hideKeyboard()
        waitForPinMoverControl(tag)
        val field = findPinMoverObject(tag)
            ?: device.findObject(By.text(label))
            ?: device.findObject(By.desc(label))
        assertNotNull("Missing field $tag", field)
        field!!.click()
        field.clear()
        field.text = value
        hideKeyboard()
    }

    private fun hideKeyboard() {
        shell("input keyevent 111")
        device.waitForIdle()
    }

    private fun waitForPinMoverControl(tag: String): Boolean {
        if (device.wait(Until.hasObject(By.res(PINMOVER_PACKAGE, tag)), 3_000) ||
            device.wait(Until.hasObject(By.res(tag)), 1_000)
        ) {
            return true
        }
        device.swipe(
            device.displayWidth / 2,
            (device.displayHeight * 0.75).toInt(),
            device.displayWidth / 2,
            (device.displayHeight * 0.25).toInt(),
            20,
        )
        return device.wait(Until.hasObject(By.res(PINMOVER_PACKAGE, tag)), 3_000) ||
            device.wait(Until.hasObject(By.res(tag)), 1_000) ||
            device.wait(Until.hasObject(By.pkg(PINMOVER_PACKAGE)), 1_000)
    }

    private fun findPinMoverObject(tag: String) =
        device.findObject(By.res(PINMOVER_PACKAGE, tag))
            ?: device.findObject(By.res(tag))

    private fun startGpsListener() {
        val manager = context.getSystemService(LocationManager::class.java)
        val listener = LocationListener { location ->
            gpsFixes.add(Location(location))
            Log.i(TAG, "GPS fix lat=${location.latitude} lon=${location.longitude} mock=${isMockFix(location)}")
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

    private fun waitForNonMockFix(timeoutMs: Long): Location? {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            gpsFixes.lastOrNull { fix ->
                !matches(fix, MOCK_LAT, MOCK_LON) && !isMockFix(fix)
            }?.let { return it }
            SystemClock.sleep(200)
        }
        return gpsFixes.lastOrNull { fix ->
            !matches(fix, MOCK_LAT, MOCK_LON) && !isMockFix(fix)
        }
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
        private const val PINMOVER_PACKAGE = "io.github.vkrv.pinmover"
        private const val MOCK_LAT = 48.8584
        private const val MOCK_LON = 2.2945
        private const val MOCK_LAT_TEXT = "48.8584"
        private const val MOCK_LON_TEXT = "2.2945"
        private const val COORD_EPSILON = 0.0002
        private const val TIMEOUT_MS = 25_000L
        private const val UI_TIMEOUT_MS = 15_000L
        private const val SCREEN_OFF_WAIT_MS = 8_000L
    }
}
