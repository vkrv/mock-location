package io.github.vkrv.pinmover

import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import io.github.vkrv.pinmover.setup.SetupPreferences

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
        enableDeveloperOptions()
        enableLocation()
        allowMockApp()
        grantLocationPermission()
        grantNotificationPermission()
        SetupPreferences(context).markFlowFinished()
    }

    fun restoreDefaults() {
        enableDeveloperOptions()
        enableLocation()
        allowMockApp()
        grantLocationPermission()
        grantNotificationPermission()
    }
}
