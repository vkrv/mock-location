package com.rzr2.pinmover

import android.location.Location
import android.location.LocationManager
import android.os.Build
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
    private val GPS_LOCATION_PATTERNS = listOf(
        Regex("""Location\[gps\s+(-?\d+(?:\.\d+)?),(-?\d+(?:\.\d+)?)([^\]]*)\]"""),
        Regex("""\{gps,\s*([^,]*),\s*(-?\d+(?:\.\d+)?),(-?\d+(?:\.\d+)?)([^}]*)\}"""),
    )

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
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            shell("settings put secure location_providers_allowed +gps")
            shell("settings put secure location_providers_allowed +network")
        }
        shell("settings put secure location_mode 3")
        shell("cmd location set-location-enabled true")
    }

    fun disableLocation() {
        shell("cmd location set-location-enabled false")
        shell("settings put secure location_mode 0")
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            shell("settings put secure location_providers_allowed -gps")
            shell("settings put secure location_providers_allowed -network")
        }
        val checker = com.rzr2.pinmover.setup.AndroidSetupChecker(context)
        val deadline = SystemClock.elapsedRealtime() + 5_000
        while (SystemClock.elapsedRealtime() < deadline) {
            if (!checker.isDeviceLocationEnabled()) {
                return
            }
            SystemClock.sleep(150)
        }
        throw AssertionError("Device location stayed on after disableLocation")
    }

    fun isPinMoverFocused(): Boolean {
        val dump = shell("dumpsys window")
        return dump.lineSequence().any { line ->
            (line.contains("mCurrentFocus") || line.contains("mFocusedApp")) &&
                line.contains(context.packageName)
        }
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
     * app UID only receives coarsened GPS. Read the platform GPS provider as
     * shell and keep the original exact-coordinate and mock-flag checks.
     */
    fun waitForMockGps(latitude: Double, longitude: Double, timeoutMs: Long): Location? {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            val match = latestGpsFix()
            if (match != null &&
                kotlin.math.abs(match.latitude - latitude) < 0.0002 &&
                kotlin.math.abs(match.longitude - longitude) < 0.0002
            ) {
                return match
            }
            SystemClock.sleep(200)
        }
        return null
    }

    private fun latestGpsFix(): Location? {
        val dump = shell("dumpsys location")
        parseGpsLocationArray(dump)?.let { return it }
        return parseGpsBraceLocation(dump)
    }

    private fun parseGpsLocationArray(dump: String): Location? {
        val match = GPS_LOCATION_PATTERNS[0].findAll(dump).lastOrNull() ?: return null
        return gpsFix(
            latitude = match.groupValues[1].toDouble(),
            longitude = match.groupValues[2].toDouble(),
            mock = match.groupValues[3].contains("mock"),
        )
    }

    private fun parseGpsBraceLocation(dump: String): Location? {
        val match = GPS_LOCATION_PATTERNS[1].findAll(dump).lastOrNull() ?: return null
        return gpsFix(
            latitude = match.groupValues[2].toDouble(),
            longitude = match.groupValues[3].toDouble(),
            mock = match.groupValues[1].contains("mock") || match.groupValues[4].contains("mock"),
        )
    }

    private fun gpsFix(latitude: Double, longitude: Double, mock: Boolean): Location {
        val location = Location(LocationManager.GPS_PROVIDER).apply {
            this.latitude = latitude
            this.longitude = longitude
        }
        if (mock) {
            markMock(location)
        }
        return location
    }

    private fun markMock(location: Location) {
        val marked = runCatching {
            Location::class.java.getMethod("setMock", Boolean::class.javaPrimitiveType)
                .invoke(location, true)
        }.isSuccess
        if (!marked) {
            @Suppress("DEPRECATION")
            runCatching {
                Location::class.java.getMethod(
                    "setIsFromMockProvider",
                    Boolean::class.javaPrimitiveType,
                ).invoke(location, true)
            }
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
        SessionRestorer.awaitProcessStart()
        MockLocationService.stop(context)
        val deadline = SystemClock.elapsedRealtime() + 15_000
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
            val dialogText = device.findObject(By.textContains("No thanks"))
                ?: device.findObject(By.textContains("No, thanks"))
                ?: device.findObject(By.textContains("Turn on location"))
                ?: device.findObject(By.textContains("Location is off"))
            val gmsDialog = device.hasObject(By.pkg("com.google.android.gms")) && dialogText != null
            if (gmsDialog || (dialogText != null && !isPinMoverFocused())) {
                val dismiss = device.findObject(By.textContains("No thanks"))
                    ?: device.findObject(By.textContains("No, thanks"))
                    ?: device.findObject(By.text("Close"))
                    ?: device.findObject(By.text("Cancel"))
                if (dismiss != null) {
                    dismiss.click()
                }
                device.wait(Until.hasObject(By.pkg(context.packageName)), 5_000)
                return
            }
            if (isPinMoverFocused() || device.hasObject(By.pkg(context.packageName))) {
                return
            }
            SystemClock.sleep(150)
        }
    }
}
