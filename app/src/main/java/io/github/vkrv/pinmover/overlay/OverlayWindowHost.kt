package io.github.vkrv.pinmover.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.vkrv.pinmover.R

/**
 * One TYPE_APPLICATION_OVERLAY window. Hosted from the mock foreground
 * service so it survives leaving PinMover and rotating the screen.
 */
class OverlayWindowHost(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val themedContext = ContextThemeWrapper(appContext, R.style.Theme_PinMover)
    private val windowManager = appContext.getSystemService(WindowManager::class.java)
    private var composeView: ComposeView? = null
    private var owner: OverlayComposeOwner? = null
    private var params: WindowManager.LayoutParams? = null

    val isShowing: Boolean
        get() = composeView != null

    fun show(
        position: OverlayPosition,
        content: @Composable () -> Unit,
    ) {
        if (composeView != null) {
            // Keep the existing composition so a 1 Hz service tick does not
            // cancel an in-progress joystick drag or hold-to-scan gesture.
            return
        }
        val lifecycleOwner = OverlayComposeOwner().also {
            it.start()
            owner = it
        }
        val view = ComposeView(themedContext).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            setContent(content)
        }
        val layout = overlayParams(position)
        windowManager.addView(view, layout)
        composeView = view
        params = layout
        OverlayDump.attach(view)
    }

    fun updateContent(content: @Composable () -> Unit) {
        composeView?.setContent(content)
    }

    fun moveTo(position: OverlayPosition) {
        val view = composeView ?: return
        val layout = params ?: return
        layout.x = position.x
        layout.y = position.y
        windowManager.updateViewLayout(view, layout)
    }

    fun currentPosition(): OverlayPosition? {
        val layout = params ?: return null
        return OverlayPosition(layout.x, layout.y, OverlayEdge.End.name)
    }

    fun hide() {
        val view = composeView ?: return
        OverlayDump.detach(view)
        runCatching { windowManager.removeView(view) }
        composeView = null
        params = null
        owner?.destroy()
        owner = null
    }

    private fun overlayParams(position: OverlayPosition): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = position.x
            y = position.y
        }
    }
}

object OverlaySnap {
    fun snapToEdge(
        x: Int,
        y: Int,
        viewWidth: Int,
        viewHeight: Int,
        screenWidth: Int,
        screenHeight: Int,
        margin: Int,
    ): OverlayPosition {
        val maxX = (screenWidth - viewWidth - margin).coerceAtLeast(margin)
        val maxY = (screenHeight - viewHeight - margin).coerceAtLeast(margin)
        val clampedY = y.coerceIn(margin, maxY)
        val center = x + viewWidth / 2
        val edge = if (center < screenWidth / 2) OverlayEdge.Start else OverlayEdge.End
        val snappedX = if (edge == OverlayEdge.Start) margin else maxX
        return OverlayPosition(snappedX, clampedY, edge.name)
    }

    fun clamp(
        position: OverlayPosition,
        viewWidth: Int,
        viewHeight: Int,
        screenWidth: Int,
        screenHeight: Int,
        margin: Int,
    ): OverlayPosition = snapToEdge(
        x = position.x,
        y = position.y,
        viewWidth = viewWidth,
        viewHeight = viewHeight,
        screenWidth = screenWidth,
        screenHeight = screenHeight,
        margin = margin,
    )
}
