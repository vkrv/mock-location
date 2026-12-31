package io.github.vkrv.pinmover.overlay

import android.content.Context
import android.graphics.Rect
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider
import java.io.File

/**
 * Writes overlay semantics for design-QA. `uiautomator dump` only walks the
 * focused window, and the playback widget and joystick are FLAG_NOT_FOCUSABLE
 * overlays hosted from the foreground service.
 */
object OverlayDump {
    private const val FILE_NAME = "overlay-ui.xml"
    private val views = mutableListOf<View>()

    @Synchronized
    fun attach(view: View) {
        if (view !in views) views.add(view)
        scheduleWrite(view)
    }

    @Synchronized
    fun detach(view: View) {
        views.remove(view)
        write(view.context)
    }

    @Synchronized
    fun clear(context: Context) {
        views.clear()
        write(context)
    }

    private fun scheduleWrite(view: View) {
        val writer = Runnable { write(view.context) }
        view.post(writer)
        view.postDelayed(writer, 250)
        view.postDelayed(writer, 800)
        view.postDelayed(writer, 1_600)
        view.viewTreeObserver.addOnGlobalLayoutListener { write(view.context) }
    }

    @Synchronized
    fun write(context: Context) {
        val xml = runCatching { buildXml() }.getOrElse { error ->
            "<?xml version='1.0' encoding='UTF-8' standalone='yes' ?>" +
                "<hierarchy rotation=\"0\" error=\"${escape(error.toString())}\" />"
        }
        val app = context.applicationContext
        File(app.filesDir, FILE_NAME).writeText(xml)
        app.getExternalFilesDir(null)?.let { dir ->
            File(dir, FILE_NAME).writeText(xml)
        }
    }

    private fun buildXml(): String {
        val nodes = mutableListOf<DumpNode>()
        views.toList().forEach { view -> collect(view, nodes) }
        return buildString {
            append("<?xml version='1.0' encoding='UTF-8' standalone='yes' ?>")
            append("<hierarchy rotation=\"0\">")
            nodes.forEach { node ->
                append("<node resource-id=\"")
                append(escape(node.resourceId))
                append("\" content-desc=\"")
                append(escape(node.contentDesc))
                append("\" text=\"")
                append(escape(node.text))
                append("\" bounds=\"[")
                append(node.bounds.left)
                append(',')
                append(node.bounds.top)
                append("][")
                append(node.bounds.right)
                append(',')
                append(node.bounds.bottom)
                append("]\" />")
            }
            append("</hierarchy>")
        }
    }

    private fun collect(view: View, out: MutableList<DumpNode>) {
        val provider = view.accessibilityNodeProvider
        if (provider != null) {
            val root = provider.createAccessibilityNodeInfo(AccessibilityNodeProvider.HOST_VIEW_ID)
            if (root != null) {
                walk(root, out)
                return
            }
        }
        out += DumpNode(
            resourceId = "",
            contentDesc = view.contentDescription?.toString().orEmpty(),
            text = "",
            bounds = boundsOnScreen(view),
        )
    }

    @Suppress("DEPRECATION")
    private fun walk(info: AccessibilityNodeInfo, out: MutableList<DumpNode>) {
        val bounds = Rect()
        info.getBoundsInScreen(bounds)
        val testTag = info.extras?.getCharSequence("androidx.compose.ui.semantics.testTag")
            ?.toString()
            .orEmpty()
        out += DumpNode(
            resourceId = info.viewIdResourceName?.takeIf { it.isNotBlank() } ?: testTag,
            contentDesc = info.contentDescription?.toString().orEmpty(),
            text = info.text?.toString().orEmpty(),
            bounds = bounds,
        )
        for (index in 0 until info.childCount) {
            val child = info.getChild(index) ?: continue
            walk(child, out)
        }
    }

    private fun boundsOnScreen(view: View): Rect {
        val location = IntArray(2)
        view.getLocationOnScreen(location)
        return Rect(location[0], location[1], location[0] + view.width, location[1] + view.height)
    }

    private fun escape(value: String): String =
        value.replace("&", "&amp;")
            .replace("\"", "&quot;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")

    private data class DumpNode(
        val resourceId: String,
        val contentDesc: String,
        val text: String,
        val bounds: Rect,
    )
}
