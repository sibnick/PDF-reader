package com.nootek.pdf_reader.ui.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

internal data class OverlayWindowBounds(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int
)

internal class FullscreenBoundsTracker {
    private var savedBounds: OverlayWindowBounds? = null
    var isFullscreen: Boolean = false
        private set

    fun enterFullscreen(currentBounds: OverlayWindowBounds): OverlayWindowBounds {
        if (!isFullscreen) {
            savedBounds = currentBounds
            isFullscreen = true
        }
        return OverlayWindowBounds(
            x = 0,
            y = 0,
            width = WindowManager.LayoutParams.MATCH_PARENT,
            height = WindowManager.LayoutParams.MATCH_PARENT
        )
    }

    fun exitFullscreen(): OverlayWindowBounds? {
        if (!isFullscreen) return null
        isFullscreen = false
        val restored = savedBounds
        savedBounds = null
        return restored
    }

    fun reset() {
        savedBounds = null
        isFullscreen = false
    }
}

class OverlayController(private val context: Context) : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var overlayView: View? = null
    private val fullscreenBoundsTracker = FullscreenBoundsTracker()

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val viewModelStore = ViewModelStore()
    override val lifecycle: Lifecycle = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry = savedStateRegistryController.savedStateRegistry

    init {
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    fun showOverlay(content: @Composable () -> Unit) {
        if (overlayView != null) return

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 100
            y = 100
        }

        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(this@OverlayController)
            setViewTreeViewModelStoreOwner(this@OverlayController)
            setViewTreeSavedStateRegistryOwner(this@OverlayController)
            setContent(content)
        }

        overlayView = composeView
        windowManager.addView(overlayView, params)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun hideOverlay() {
        overlayView?.let {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            windowManager.removeView(it)
            overlayView = null
        }
        fullscreenBoundsTracker.reset()
    }

    fun updateLayoutParams(update: (WindowManager.LayoutParams) -> Unit) {
        overlayView?.let { view ->
            val params = view.layoutParams as WindowManager.LayoutParams
            update(params)
            windowManager.updateViewLayout(view, params)
        }
    }

    fun setFullscreen(fullscreen: Boolean) {
        updateLayoutParams { params ->
            val targetBounds = if (fullscreen) {
                fullscreenBoundsTracker.enterFullscreen(
                    OverlayWindowBounds(
                        x = params.x,
                        y = params.y,
                        width = params.width,
                        height = params.height
                    )
                )
            } else {
                fullscreenBoundsTracker.exitFullscreen()
            }
            targetBounds?.let { bounds ->
                params.x = bounds.x
                params.y = bounds.y
                params.width = bounds.width
                params.height = bounds.height
            }
        }
    }

    fun setFocusable(focusable: Boolean) {
        updateLayoutParams { params ->
            if (focusable) {
                params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
            } else {
                params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            }
        }
    }

    fun onDestroy() {
        hideOverlay()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        viewModelStore.clear()
    }
}
