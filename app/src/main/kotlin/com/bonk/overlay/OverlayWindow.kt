package com.bonk.overlay

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.bonk.ui.BonkTheme

/** Shows Compose content above other apps. Only one thing is up at a time. */
class OverlayWindow(private val service: AccessibilityService) {
    private val windows = service.getSystemService(WindowManager::class.java)
    private val audio = service.getSystemService(AudioManager::class.java)

    /** Asks whatever is playing underneath to pause while the screen is covered. */
    private val quiet = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setOnAudioFocusChangeListener {}.build()
    private var shown: Pair<ComposeView, Owner>? = null

    val isShowing: Boolean get() = shown != null

    /** True for a notice that should stay up after the app it's about has closed. */
    var outlivesApp = false
        private set

    fun show(fullScreen: Boolean, outlivesApp: Boolean = false, content: @Composable () -> Unit) {
        hide()
        val owner = Owner().apply { start() }
        val view = ComposeView(service).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent { BonkTheme(content) }
        }
        val match = WindowManager.LayoutParams.MATCH_PARENT
        val params = WindowManager.LayoutParams(
            match,
            if (fullScreen) match else WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            // Not focusable, so the app underneath keeps its keyboard and the back button still works.
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                if (fullScreen) WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS else 0,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM
            if (fullScreen && Build.VERSION.SDK_INT >= 30) {
                fitInsetsTypes = 0
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        }
        if (fullScreen) audio.requestAudioFocus(quiet)
        windows.addView(view, params)
        shown = view to owner
        this.outlivesApp = outlivesApp
    }

    fun hide() {
        val (view, owner) = shown ?: return
        shown = null
        outlivesApp = false
        owner.stop()
        audio.abandonAudioFocusRequest(quiet)
        windows.removeView(view)
    }

    private class Owner : LifecycleOwner, SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val saved = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

        fun start() {
            saved.performRestore(null)
            registry.currentState = Lifecycle.State.RESUMED
        }

        fun stop() {
            registry.currentState = Lifecycle.State.DESTROYED
        }
    }
}
