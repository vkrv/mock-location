package com.rzr2.pinmover

import android.Manifest
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.rzr2.pinmover.engine.MockEngineStatus
import com.rzr2.pinmover.engine.MockEngineStore
import com.rzr2.pinmover.engine.MockSessionStore
import com.rzr2.pinmover.engine.SessionRestorer
import com.rzr2.pinmover.map.MapPreferences
import com.rzr2.pinmover.service.MockLocationService
import com.rzr2.pinmover.setup.SetupPreferences
import kotlinx.coroutines.runBlocking

object DeviceSetup {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    fun shell(command: String): String {
        val pfd = instrumentation.uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(pfd).bufferedReader().use { it.readText() }
    }

    fun clearSetupPreferences() {
        SetupPreferences(context).clear()
    }

    fun enableDeveloperOptions() {
        shell("settings put global development_settings_enabled 1")
    }

    fun disableDeveloperOptions() {
        shell("settings put global development_settings_enabled 0")
    }

    fun enableLocation() {
        shell("settings put secure location_mode 3")
        shell("cmd location set-location-enabled true")
    }

    fun disableLocation() {
        shell("cmd location set-location-enabled false")
        shell("settings put secure location_mode 0")
    }

    fun allowMockApp() {
        shell("appops set ${context.packageName} android:mock_location allow")
    }

    fun denyMockApp() {
        shell("appops set ${context.packageName} android:mock_location deny")
    }

    fun grantLocationPermission() {
        shell("pm grant ${context.packageName} android.permission.ACCESS_COARSE_LOCATION")
    }

    /**
     * PinMover no longer declares ACCESS_FINE_LOCATION, so the in-process
     * test cannot request GPS with the app UID. Adopt a shell identity only
     * while observing the mock GPS provider. Assertions stay on exact GPS.
     */
    fun waitForMockGps(latitude: Double, longitude: Double, timeoutMs: Long): Location? {
        val uiAutomation = instrumentation.uiAutomation
        uiAutomation.adoptShellPermissionIdentity(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )
        try {
            val manager = context.getSystemService(LocationManager::class.java)
            val fixes = mutableListOf<Location>()
            val listener = LocationListener { location -> fixes.add(Location(location)) }
            manager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                200L,
                0f,
                listener,
                Looper.getMainLooper(),
            )
            val deadline = SystemClock.elapsedRealtime() + timeoutMs
            var match: Location? = null
            while (SystemClock.elapsedRealtime() < deadline) {
                match = fixes.lastOrNull {
                    kotlin.math.abs(it.latitude - latitude) < 0.0002 &&
                        kotlin.math.abs(it.longitude - longitude) < 0.0002
                }
                if (match != null) break
                SystemClock.sleep(200)
            }
            manager.removeUpdates(listener)
            return match
        } finally {
            uiAutomation.dropShellPermissionIdentity()
        }
    }

    fun revokeLocationPermission() {
        shell("pm revoke ${context.packageName} android.permission.ACCESS_COARSE_LOCATION")
    }

    fun grantNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            shell("pm grant ${context.packageName} android.permission.POST_NOTIFICATIONS")
        }
    }

    fun revokeNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            shell("pm revoke ${context.packageName} android.permission.POST_NOTIFICATIONS")
        }
    }

    fun makeReady() {
        stopMockSession()
        enableDeveloperOptions()
        enableLocation()
        allowMockApp()
        grantLocationPermission()
        grantNotificationPermission()
        SessionRestorer.awaitProcessStart()
        SetupPreferences(context).markFlowFinished()
        MapPreferences(context).clear()
        MockSessionStore(context).clear()
        val places = PinMoverApplication.repository(context)
        val routes = PinMoverApplication.routes(context)
        runBlocking {
            places.clearAll()
            routes.clearAll()
        }
    }

    fun restoreDefaults() {
        stopMockSession()
        enableDeveloperOptions()
        enableLocation()
        allowMockApp()
        grantLocationPermission()
        grantNotificationPermission()
    }

    fun stopMockSession() {
        MockLocationService.stop(context)
        val deadline = SystemClock.elapsedRealtime() + 5_000
        while (SystemClock.elapsedRealtime() < deadline) {
            val status = MockEngineStore.current()
            if (status is MockEngineStatus.Idle ||
                status is MockEngineStatus.Failed ||
                status is MockEngineStatus.BlockedNotMockApp
            ) {
                return
            }
            SystemClock.sleep(100)
        }
    }

    /**
     * API 36 Google APIs shows Play services' LocationOffWarningActivity when
     * PinMover opens with device location off. Dismiss it so Compose can see
     * the blocked-home banner.
     */
    fun dismissLocationOffWarningIfPresent() {
        val device = UiDevice.getInstance(instrumentation)
        val deadline = SystemClock.elapsedRealtime() + 2_500
        while (SystemClock.elapsedRealtime() < deadline) {
            val gmsDialog = device.hasObject(By.pkg("com.google.android.gms"))
            if (gmsDialog) {
                val dismiss = device.findObject(By.textContains("No thanks"))
                    ?: device.findObject(By.textContains("No, thanks"))
                    ?: device.findObject(By.text("Close"))
                    ?: device.findObject(By.text("OK"))
                    ?: device.findObject(By.text("Cancel"))
                if (dismiss != null) {
                    dismiss.click()
                } else {
                    device.pressBack()
                }
                device.wait(Until.hasObject(By.pkg(context.packageName)), 5_000)
                return
            }
            if (device.hasObject(By.pkg(context.packageName)) &&
                SystemClock.elapsedRealtime() > deadline - 1_200
            ) {
                return
            }
            SystemClock.sleep(150)
        }
    }
}
