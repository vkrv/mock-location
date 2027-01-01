package io.github.vkrv.pinmover.setupcheck

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Mid-session permission revoke from a separate UID. `pm revoke` kills
 * PinMover, so these checks cannot run inside the app process.
 */
@RunWith(AndroidJUnit4::class)
class ReliabilityRevokeTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context: Context = instrumentation.targetContext

    @Before
    fun setUp() {
        assumeTrue(isPackageInstalled(PINMOVER_PACKAGE))
        makeReady()
        launchPinMover()
        assertNotNull(waitForRes("pinmover_start"))
    }

    @After
    fun tearDown() {
        stopLeftoverSession()
        makeReady()
        device.pressHome()
    }

    @Test
    fun locationPermissionRevokedMidSessionStopsWithoutCrashLoop() {
        startMockFromUi()
        shell("pm revoke $PINMOVER_PACKAGE android.permission.ACCESS_COARSE_LOCATION")
        SystemClock.sleep(1_500)
        launchPinMover()
        launchPinMover()
        assertTrue(
            "Relaunch after location revoke must not crash-loop",
            device.hasObject(By.pkg(PINMOVER_PACKAGE)),
        )
        assertNotNull(
            "Location revoke should show recovery UI",
            waitForRes("pinmover_readiness_banner") ?: waitForRes("pinmover_finish_setup"),
        )
        assertTrue(
            dumpHasText("Approximate location is required before mocking can start.") ||
                dumpHasText("Finish setup"),
        )
        assertTrue(
            "Location revoke must stop the live session",
            !device.hasObject(By.res("pinmover_stop")) &&
                !dumpHasText("Mock location on"),
        )
    }

    @Test
    fun notificationPermissionDeniedStillStartsAndStopsFromTheApp() {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        shell("pm revoke $PINMOVER_PACKAGE android.permission.POST_NOTIFICATIONS")
        launchPinMover()
        assertNotNull(waitForRes("pinmover_notification_banner"))
        startMockFromUi()
        assertNotNull("Stop stays in the app when notifications are denied", waitForRes("pinmover_stop"))
        device.findObject(By.res("pinmover_stop"))?.click()
            ?: device.findObject(By.res(PINMOVER_PACKAGE, "pinmover_stop"))?.click()
        if (!idleAfterStop()) {
            // Stop already restored location; API 37 dumps can keep the running sheet.
            launchPinMover()
        }
        val start = waitForRes("pinmover_start")
        if (start == null) {
            val dump = java.io.File(context.cacheDir, "pinmover-start-missing.xml")
            device.dumpWindowHierarchy(dump)
            android.util.Log.e("ReliabilityRevokeTest", dump.readText())
        }
        assertTrue(
            "Stop stays in the app when notifications are denied",
            start != null ||
                dumpHasRes("pinmover_start") ||
                dumpHasText("Start mock location") ||
                dumpHasText("Idle. Real location is unchanged."),
        )
    }

    private fun idleAfterStop(): Boolean {
        val deadline = SystemClock.elapsedRealtime() + 8_000
        while (SystemClock.elapsedRealtime() < deadline) {
            if (dumpHasRes("pinmover_start") ||
                dumpHasText("Start mock location") ||
                dumpHasText("Idle. Real location is unchanged.")
            ) {
                return true
            }
            SystemClock.sleep(300)
        }
        return false
    }

    private fun startMockFromUi() {
        waitForRes("pinmover_enter_coordinates")?.click()
        waitForRes("pinmover_latitude")?.text = "48.8584"
        waitForRes("pinmover_longitude")?.text = "2.2945"
        waitForRes("pinmover_confirm_coordinates")?.click()
        waitForRes("pinmover_start")?.click()
        val deadline = SystemClock.elapsedRealtime() + 15_000
        while (SystemClock.elapsedRealtime() < deadline) {
            if (dumpHasText("Mock location on") || device.hasObject(By.res("pinmover_stop"))) return
            SystemClock.sleep(300)
        }
        throw AssertionError("Mock session did not start")
    }

    private fun makeReady() {
        shell("settings put global development_settings_enabled 1")
        shell("settings put secure location_mode 3")
        shell("cmd location set-location-enabled true")
        shell("appops set $PINMOVER_PACKAGE android:mock_location allow")
        shell("pm grant $PINMOVER_PACKAGE android.permission.ACCESS_COARSE_LOCATION")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            shell("pm grant $PINMOVER_PACKAGE android.permission.POST_NOTIFICATIONS")
        }
    }

    private fun launchPinMover() {
        device.pressHome()
        shell("am start -W -n $PINMOVER_PACKAGE/.MainActivity")
        dismissPermissionDialogIfPresent()
        device.wait(Until.hasObject(By.pkg(PINMOVER_PACKAGE)), 15_000)
        SystemClock.sleep(500)
    }

    private fun dismissPermissionDialogIfPresent() {
        if (device.hasObject(By.pkg("com.google.android.permissioncontroller"))) {
            device.pressBack()
            SystemClock.sleep(300)
        }
    }

    private fun stopLeftoverSession() {
        dismissPermissionDialogIfPresent()
        makeReady()
        launchPinMover()
        val stop = device.findObject(By.res("pinmover_stop"))
            ?: device.findObject(By.res(PINMOVER_PACKAGE, "pinmover_stop"))
        if (stop != null) {
            stop.click()
            waitForRes("pinmover_start")
        }
        shell("am force-stop $PINMOVER_PACKAGE")
    }

    private fun waitForRes(tag: String) =
        device.wait(Until.findObject(By.res(tag)), 15_000)
            ?: device.wait(Until.findObject(By.res(PINMOVER_PACKAGE, tag)), 5_000)
            ?: run {
                // API 36/37 UiAutomator can miss a Compose tag that the hierarchy dump still has.
                if (dumpHasRes(tag)) {
                    device.findObject(By.res(tag))
                        ?: device.findObject(By.res(PINMOVER_PACKAGE, tag))
                } else {
                    null
                }
            }

    private fun dumpHasText(text: String): Boolean {
        val dump = java.io.File(context.cacheDir, "pinmover-reliability-setup.xml")
        device.dumpWindowHierarchy(dump)
        return dump.readText().contains(text)
    }

    private fun dumpHasRes(tag: String): Boolean {
        val dump = java.io.File(context.cacheDir, "pinmover-reliability-setup.xml")
        device.dumpWindowHierarchy(dump)
        val xml = dump.readText()
        return xml.contains("resource-id=\"$tag\"") || xml.contains("resource-id=\"$PINMOVER_PACKAGE:id/$tag\"")
    }

    private fun isPackageInstalled(packageName: String): Boolean =
        try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }

    private fun shell(command: String): String {
        val pfd = instrumentation.uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(pfd).bufferedReader().use { it.readText() }
    }

    companion object {
        private const val PINMOVER_PACKAGE = "io.github.vkrv.pinmover"
    }
}
