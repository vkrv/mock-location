package io.github.vkrv.pinmover.overlay

import android.content.Context
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import io.github.vkrv.pinmover.BuildConfig
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import java.io.File
import kotlin.math.roundToInt

/**
 * Writes overlay semantics for design-QA. `uiautomator dump` only walks the
 * focused window, and the playback widget and joystick are FLAG_NOT_FOCUSABLE
 * overlays hosted from the foreground service.
 */
object OverlayDump {
    private const val FILE_NAME = "overlay-ui.xml"
    private const val COMPOSE_VIEW_CLASS = "androidx.compose.ui.platform.AndroidComposeView"
    private val views = mutableListOf<View>()
    private val main = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            val view = synchronized(this@OverlayDump) { views.firstOrNull() } ?: return
            write(view.context)
            if (synchronized(this@OverlayDump) { views.isNotEmpty() }) {
                main.postDelayed(this, 400)
            }
        }
    }

    private fun enabled(): Boolean = BuildConfig.ENABLE_DEBUG_HOOKS

    @Synchronized
    fun attach(view: View) {
        if (!enabled()) return
        if (view !in views) views.add(view)
        scheduleWrite(view)
        main.removeCallbacks(ticker)
        main.post(ticker)
    }

    @Synchronized
    fun detach(view: View) {
        if (!enabled()) return
        views.remove(view)
        write(view.context)
        if (views.isEmpty()) main.removeCallbacks(ticker)
    }

    @Synchronized
    fun clear(context: Context) {
        if (!enabled()) return
        views.clear()
        main.removeCallbacks(ticker)
        write(context)
    }

    private fun scheduleWrite(view: View) {
        val writer = Runnable { write(view.context) }
        view.post(writer)
        view.postDelayed(writer, 250)
        view.postDelayed(writer, 800)
        view.viewTreeObserver.addOnGlobalLayoutListener { write(view.context) }
    }

    @Synchronized
    fun write(context: Context) {
        if (!enabled()) return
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
        val composeView = findComposeView(view)
        val owner = composeView?.let(::semanticsOwner)
        if (composeView != null && owner != null) {
            runCatching { composeView.javaClass.getMethod("updateSemanticsForTest").invoke(composeView) }
                .getOrNull()
            val origin = IntArray(2)
            composeView.getLocationOnScreen(origin)
            walk(owner.unmergedRootSemanticsNode, origin[0], origin[1], out)
            return
        }
        out += DumpNode(
            resourceId = "",
            contentDesc = view.contentDescription?.toString().orEmpty(),
            text = "",
            bounds = boundsOnScreen(view),
        )
    }

    private fun walk(node: SemanticsNode, originX: Int, originY: Int, out: MutableList<DumpNode>) {
        val bounds = node.boundsInWindow
        out += DumpNode(
            resourceId = node.config.getOrNull(SemanticsProperties.TestTag).orEmpty(),
            contentDesc = node.config.getOrNull(SemanticsProperties.ContentDescription)
                ?.joinToString()
                .orEmpty(),
            text = node.config.getOrNull(SemanticsProperties.Text)
                ?.joinToString { it.text }
                .orEmpty(),
            bounds = Rect(
                originX + bounds.left.roundToInt(),
                originY + bounds.top.roundToInt(),
                originX + bounds.right.roundToInt(),
                originY + bounds.bottom.roundToInt(),
            ),
        )
        node.children.forEach { child -> walk(child, originX, originY, out) }
    }

    private fun findComposeView(view: View): View? {
        if (view.javaClass.name == COMPOSE_VIEW_CLASS) return view
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                findComposeView(view.getChildAt(index))?.let { return it }
            }
        }
        return null
    }

    private fun semanticsOwner(view: View): SemanticsOwner? =
        runCatching {
            view.javaClass.getMethod("getSemanticsOwner").invoke(view) as? SemanticsOwner
        }.getOrNull()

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
