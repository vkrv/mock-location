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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs in a separate UID so revoking PinMover permissions cannot kill this test.
 */
@RunWith(AndroidJUnit4::class)
class SetupRevokeTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context: Context = instrumentation.targetContext

    @Before
    fun setUp() {
        assumeTrue(
            "PinMover must be installed as a separate package before this setup check",
            isPackageInstalled(PINMOVER_PACKAGE),
        )
        makeReady()
        launchPinMover()
        assertNotNull("Ready home should show Start", waitForRes("pinmover_start"))
        shell("am force-stop $PINMOVER_PACKAGE")
    }

    @After
    fun tearDown() {
        stopLeftoverSession()
        makeReady()
        device.pressHome()
    }

    @Test
    fun revokedLocationPermissionShowsRecoveryOnHome() {
        launchPinMover()
        assertNotNull("Ready home should show Start", waitForRes("pinmover_start"))

        shell("am force-stop $PINMOVER_PACKAGE")
        shell("pm revoke $PINMOVER_PACKAGE android.permission.ACCESS_COARSE_LOCATION")
        launchPinMover()

        assertNotNull(
            "Revoking location should show the readiness banner",
            waitForRes("pinmover_readiness_banner"),
        )
        assertTrue(
            dumpHasText("Approximate location is required before mocking can start."),
        )
        assertNotNull("Blocked home should offer Finish setup", waitForRes("pinmover_finish_setup"))
        assertNull("Start stays hidden while location permission is missing", device.findObject(By.res("pinmover_start")))
    }

    @Test
    fun grantingLocationAgainRestoresStart() {
        shell("pm revoke $PINMOVER_PACKAGE android.permission.ACCESS_COARSE_LOCATION")
        launchPinMover()
        assertNotNull(waitForRes("pinmover_finish_setup"))

        shell("pm grant $PINMOVER_PACKAGE android.permission.ACCESS_COARSE_LOCATION")
        shell("am force-stop $PINMOVER_PACKAGE")
        launchPinMover()
        assertNotNull("Start returns after location is granted again", waitForRes("pinmover_start"))
    }

    @Test
    fun revokedNotificationPermissionIsAWarningAndKeepsStart() {
        assumeTrue(
            "POST_NOTIFICATIONS is a runtime permission on API 33+",
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
        )
        launchPinMover()
        assertNotNull(waitForRes("pinmover_start"))

        shell("am force-stop $PINMOVER_PACKAGE")
        shell("pm revoke $PINMOVER_PACKAGE android.permission.POST_NOTIFICATIONS")
        launchPinMover()

        assertNotNull(
            "Notification denial should show a warning banner",
            waitForRes("pinmover_notification_banner"),
        )
        assertTrue(dumpHasText("Notifications are off. Stop still works from the app."))
        assertNotNull("Start stays available when only notifications are denied", waitForRes("pinmover_start"))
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
        dismissLocationOffWarningIfPresent()
        dismissPermissionDialogIfPresent()
        val appeared = device.wait(Until.hasObject(By.pkg(PINMOVER_PACKAGE)), UI_TIMEOUT_MS)
        assertTrue("PinMover did not come to the foreground", appeared)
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

    private fun dismissLocationOffWarningIfPresent() {
        val deadline = SystemClock.elapsedRealtime() + 2_000
        while (SystemClock.elapsedRealtime() < deadline) {
            if (device.hasObject(By.pkg("com.google.android.gms"))) {
                val dismiss = device.findObject(By.textContains("No thanks"))
                    ?: device.findObject(By.textContains("No, thanks"))
                    ?: device.findObject(By.text("Close"))
                    ?: device.findObject(By.text("OK"))
                if (dismiss != null) dismiss.click() else device.pressBack()
                return
            }
            SystemClock.sleep(150)
        }
    }

    private fun waitForRes(tag: String) =
        device.wait(Until.findObject(By.res(tag)), UI_TIMEOUT_MS)
            ?: device.wait(Until.findObject(By.res(PINMOVER_PACKAGE, tag)), UI_TIMEOUT_MS)

    private fun dumpHasText(text: String): Boolean {
        val dump = java.io.File(context.cacheDir, "pinmover-setup.xml")
        device.dumpWindowHierarchy(dump)
        return dump.readText().contains(text)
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
        private const val UI_TIMEOUT_MS = 15_000L
    }
}
