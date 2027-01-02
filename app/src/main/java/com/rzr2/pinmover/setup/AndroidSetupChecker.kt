package com.rzr2.pinmover.setup

import android.Manifest
import android.app.Activity
import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.Process
import android.os.UserManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.rzr2.pinmover.domain.SetupFacts

class AndroidSetupChecker(
    private val context: Context,
    private val preferences: SetupPreferences = SetupPreferences(context),
) {
    fun snapshot(activity: Activity? = context as? Activity): SetupFacts {
        val locationGranted = hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
        val locationRationale = activity?.shouldShowRequestPermissionRationale(
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == true
        val locationPermanentlyDenied = !locationGranted &&
            preferences.locationPermissionRequested &&
            !locationRationale

        return SetupFacts(
            developerOptionsEnabled = isDeveloperOptionsEnabled(),
            developerOptionsReachable = areDeveloperOptionsReachable(),
            mockLocationAppSelected = isMockLocationAppSelected(),
            mockLocationMarkerDeclared = declaresMockLocationMarker(),
            coarseLocationGranted = locationGranted,
            coarseLocationPermanentlyDenied = locationPermanentlyDenied,
            deviceLocationEnabled = isDeviceLocationEnabled(),
            notificationsGranted = areNotificationsGranted(),
            notificationsRequired = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
        )
    }

    fun isDeveloperOptionsEnabled(): Boolean =
        Settings.Global.getInt(
            context.contentResolver,
            Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
            0,
        ) == 1

    fun areDeveloperOptionsReachable(): Boolean {
        val userManager = context.getSystemService(UserManager::class.java) ?: return true
        if (userManager.hasUserRestriction(UserManager.DISALLOW_DEBUGGING_FEATURES)) {
            return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && userManager.isManagedProfile) {
            return false
        }
        if (!userManager.isSystemUser) {
            return false
        }
        return true
    }

    fun isMockLocationAppSelected(): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_MOCK_LOCATION,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_MOCK_LOCATION,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun declaresMockLocationMarker(): Boolean =
        try {
            val info = context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.GET_PERMISSIONS,
            )
            info.requestedPermissions?.contains("android.permission.ACCESS_MOCK_LOCATION") == true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }

    fun isDeviceLocationEnabled(): Boolean {
        val locationManager = context.getSystemService(LocationManager::class.java) ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            locationManager.isLocationEnabled
        } else {
            // API 26–27 have no LocationManager.isLocationEnabled. LOCATION_MODE
            // is the platform switch; providers can stay marked enabled after it
            // is turned off, which would otherwise leave Start unblocked.
            @Suppress("DEPRECATION")
            val mode = Settings.Secure.getInt(
                context.contentResolver,
                Settings.Secure.LOCATION_MODE,
                Settings.Secure.LOCATION_MODE_OFF,
            )
            mode != Settings.Secure.LOCATION_MODE_OFF &&
                (
                    locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                        locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
                    )
        }
    }

    fun areNotificationsGranted(): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPermission(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
