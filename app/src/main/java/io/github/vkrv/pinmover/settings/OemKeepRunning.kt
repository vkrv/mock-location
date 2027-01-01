package io.github.vkrv.pinmover.settings

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import io.github.vkrv.pinmover.setup.SetupIntents

enum class OemFamily {
    Samsung,
    Xiaomi,
    Huawei,
    OnePlusOppoRealme,
    Vivo,
    Pixel,
    Other,
}

data class OemGuide(
    val family: OemFamily,
    val title: String,
    val steps: List<String>,
    val deepLinks: List<Intent>,
)

/**
 * Manufacturer-specific Keep running guidance. PinMover cannot change OEM
 * battery killers itself. Deep links are best-effort; missing activities
 * fall back to the system battery-optimization list.
 */
object OemKeepRunning {
    fun family(manufacturer: String = Build.MANUFACTURER.orEmpty()): OemFamily {
        val value = manufacturer.lowercase()
        return when {
            value.contains("samsung") -> OemFamily.Samsung
            value.contains("xiaomi") || value.contains("redmi") || value.contains("poco") -> OemFamily.Xiaomi
            value.contains("huawei") || value.contains("honor") -> OemFamily.Huawei
            value.contains("oneplus") || value.contains("oppo") || value.contains("realme") ->
                OemFamily.OnePlusOppoRealme
            value.contains("vivo") || value.contains("iqoo") -> OemFamily.Vivo
            value.contains("google") -> OemFamily.Pixel
            else -> OemFamily.Other
        }
    }

    fun guide(manufacturer: String = Build.MANUFACTURER.orEmpty()): OemGuide {
        val family = family(manufacturer)
        return OemGuide(
            family = family,
            title = title(family),
            steps = steps(family),
            deepLinks = deepLinks(family),
        )
    }

    fun openBatterySettings(context: Context): Boolean {
        val packageUri = Uri.fromParts("package", context.packageName, null)
        val candidates = buildList {
            add(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            add(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(packageUri),
            )
        }
        return candidates.any { SetupIntents.launch(context, it) }
    }

    fun openOemSettings(context: Context, guide: OemGuide = guide()): Boolean {
        val launched = guide.deepLinks.any { intent ->
            SetupIntents.launch(context, intent)
        }
        return launched || openBatterySettings(context)
    }

    private fun title(family: OemFamily): String = when (family) {
        OemFamily.Samsung -> "Samsung / One UI"
        OemFamily.Xiaomi -> "Xiaomi / HyperOS"
        OemFamily.Huawei -> "Huawei"
        OemFamily.OnePlusOppoRealme -> "OnePlus / Oppo / Realme"
        OemFamily.Vivo -> "Vivo"
        OemFamily.Pixel -> "Pixel"
        OemFamily.Other -> "This phone"
    }

    private fun steps(family: OemFamily): List<String> = when (family) {
        OemFamily.Samsung -> listOf(
            "Set PinMover battery use to Unrestricted.",
            "Remove PinMover from Sleeping apps and Deep sleeping apps.",
            "If sessions die after a few days, turn off Put unused apps to sleep.",
        )
        OemFamily.Xiaomi -> listOf(
            "Enable Autostart for PinMover.",
            "Set Battery saver to No restrictions.",
            "Lock PinMover in Recents so a swipe does not kill the session.",
        )
        OemFamily.Huawei -> listOf(
            "Manage app launch manually.",
            "Allow auto-launch, secondary launch, and run in background.",
        )
        OemFamily.OnePlusOppoRealme -> listOf(
            "Allow auto-launch and background activity.",
            "Don't optimize battery for PinMover.",
            "If sessions die overnight, disable sleep standby optimization.",
        )
        OemFamily.Vivo -> listOf(
            "Enable Autostart for PinMover.",
            "Allow high background power consumption.",
            "Lock PinMover in Recents.",
        )
        OemFamily.Pixel -> listOf(
            "Pixel is close to stock Android. Doze and App Standby still apply.",
            "If a screen-off session stops, allow unrestricted battery use for PinMover.",
        )
        OemFamily.Other -> listOf(
            "Some phones stop background sessions to save battery.",
            "Allow unrestricted battery use for PinMover if the mock stops when the screen is off.",
        )
    }

    private fun deepLinks(family: OemFamily): List<Intent> = when (family) {
        OemFamily.Samsung -> listOf(
            Intent().setComponent(
                ComponentName(
                    "com.samsung.android.lool",
                    "com.samsung.android.sm.battery.ui.BatteryActivity",
                ),
            ),
            Intent().setComponent(
                ComponentName(
                    "com.samsung.android.sm",
                    "com.samsung.android.sm.ui.battery.BatteryActivity",
                ),
            ),
        )
        OemFamily.Xiaomi -> listOf(
            Intent("miui.intent.action.OP_AUTO_START").addCategory(Intent.CATEGORY_DEFAULT),
            Intent().setComponent(
                ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity",
                ),
            ),
            Intent().setComponent(
                ComponentName(
                    "com.miui.powerkeeper",
                    "com.miui.powerkeeper.ui.HiddenAppsConfigActivity",
                ),
            ),
        )
        OemFamily.Huawei -> listOf(
            Intent().setComponent(
                ComponentName(
                    "com.huawei.systemmanager",
                    "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                ),
            ),
            Intent().setComponent(
                ComponentName(
                    "com.huawei.systemmanager",
                    "com.huawei.systemmanager.optimize.process.ProtectActivity",
                ),
            ),
        )
        OemFamily.OnePlusOppoRealme -> listOf(
            Intent().setComponent(
                ComponentName(
                    "com.oneplus.security",
                    "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity",
                ),
            ),
            Intent().setComponent(
                ComponentName(
                    "com.coloros.safecenter",
                    "com.coloros.safecenter.permission.startup.StartupAppListActivity",
                ),
            ),
            Intent().setComponent(
                ComponentName(
                    "com.oplus.battery",
                    "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity",
                ),
            ),
        )
        OemFamily.Vivo -> listOf(
            Intent().setComponent(
                ComponentName(
                    "com.iqoo.secure",
                    "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
                ),
            ),
            Intent().setComponent(
                ComponentName(
                    "com.vivo.permissionmanager",
                    "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
                ),
            ),
        )
        OemFamily.Pixel,
        OemFamily.Other,
        -> emptyList()
    }
}
