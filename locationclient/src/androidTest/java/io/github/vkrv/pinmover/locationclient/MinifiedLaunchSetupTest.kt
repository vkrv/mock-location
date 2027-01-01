package io.github.vkrv.pinmover.locationclient

import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Separate-UID launch and setup proof against whatever PinMover APK is
 * installed. CI installs the minified qa variant so R8 breakage shows up
 * without instrumenting PinMover itself.
 */
@RunWith(AndroidJUnit4::class)
class MinifiedLaunchSetupTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)

    @Before
    fun requirePinMover() {
        assumeTrue(
            "PinMover must be installed as a separate package before this client test",
            instrumentation.context.packageManager.getLaunchIntentForPackage(PINMOVER_PACKAGE) != null ||
                shell("pm path $PINMOVER_PACKAGE").contains("package:"),
        )
    }

    @Test
    fun launchShowsSetupThenMapHome() {
        shell("am force-stop $PINMOVER_PACKAGE")
        shell("pm clear $PINMOVER_PACKAGE")
        shell("settings put global development_settings_enabled 1")
        shell("settings put secure location_mode 3")
        shell("cmd location set-location-enabled true")
        shell("appops set $PINMOVER_PACKAGE android:mock_location deny")
        shell("am start -W -n $PINMOVER_PACKAGE/.MainActivity")

        waitForDump("pinmover_setup_welcome", "PinMover sets a mock location")
        tapResource("pinmover_setup_continue")
        waitForDump("Select PinMover as the mock location app", "pinmover_setup_primary")

        shell("appops set $PINMOVER_PACKAGE android:mock_location allow")
        shell("pm grant $PINMOVER_PACKAGE android.permission.ACCESS_COARSE_LOCATION")
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            shell("pm grant $PINMOVER_PACKAGE android.permission.POST_NOTIFICATIONS")
        }
        // Setup facts refresh on resume. Force-stop so the mock-app step does not
        // still offer Open developer options after the app-op is already allowed.
        shell("am force-stop $PINMOVER_PACKAGE")
        shell("am start -W -n $PINMOVER_PACKAGE/.MainActivity")
        completeSetupIfNeeded()
        val home = dumpHierarchy()
        assertTrue(
            "Minified PinMover did not reach map home after setup",
            home.contains("pinmover_search") || home.contains("pinmover_start"),
        )
    }

    private fun completeSetupIfNeeded() {
        val deadline = SystemClock.elapsedRealtime() + UI_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            val xml = dumpHierarchy()
            if (xml.contains("pinmover_search") || xml.contains("pinmover_start")) return
            if (!xml.contains("package=\"$PINMOVER_PACKAGE\"")) {
                device.pressBack()
                shell("am start -W -n $PINMOVER_PACKAGE/.MainActivity")
                SystemClock.sleep(400)
                continue
            }
            when {
                xml.contains("pinmover_setup_go_to_map") -> tapResource("pinmover_setup_go_to_map")
                xml.contains("pinmover_setup_continue") -> tapResource("pinmover_setup_continue")
                xml.contains("pinmover_setup_secondary") &&
                    xml.contains("Select PinMover as the mock location app") ->
                    tapResource("pinmover_setup_secondary")
                xml.contains("pinmover_setup_primary") -> tapResource("pinmover_setup_primary")
                xml.contains("pinmover_finish_setup") -> tapResource("pinmover_finish_setup")
                else -> SystemClock.sleep(300)
            }
        }
        val xml = dumpHierarchy()
        assertTrue(
            "PinMover did not reach the map home after setup",
            xml.contains("pinmover_search") || xml.contains("pinmover_start"),
        )
    }

    private fun waitForDump(vararg needles: String) {
        val deadline = SystemClock.elapsedRealtime() + UI_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            val xml = dumpHierarchy()
            if (needles.any { xml.contains(it) }) return
            SystemClock.sleep(300)
        }
        throw AssertionError("None of ${needles.toList()} appeared in the UI dump")
    }

    private fun tapResource(tag: String) {
        val node = device.findObject(androidx.test.uiautomator.By.res(tag))
            ?: device.findObject(androidx.test.uiautomator.By.res(PINMOVER_PACKAGE, tag))
        if (node != null) {
            node.click()
            SystemClock.sleep(400)
            return
        }
        val xml = dumpHierarchy()
        val match = Regex("""resource-id="[^"]*$tag"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"""")
            .find(xml)
            ?: Regex("""bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"[^>]*resource-id="[^"]*$tag"""")
                .find(xml)
        requireNotNull(match) { "Could not tap $tag" }
        val (left, top, right, bottom) = match.destructured
        device.click((left.toInt() + right.toInt()) / 2, (top.toInt() + bottom.toInt()) / 2)
        SystemClock.sleep(400)
    }

    private fun dumpHierarchy(): String {
        val file = java.io.File(instrumentation.targetContext.cacheDir, "uidump.xml")
        device.dumpWindowHierarchy(file)
        return file.readText()
    }

    private fun shell(command: String): String {
        val pfd = instrumentation.uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(pfd).bufferedReader().use { it.readText() }
    }

    companion object {
        private const val PINMOVER_PACKAGE = "io.github.vkrv.pinmover"
        private const val UI_TIMEOUT_MS = 25_000L
    }
}
