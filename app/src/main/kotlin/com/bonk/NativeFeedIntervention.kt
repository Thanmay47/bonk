package com.bonk

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.TextView
import com.bonk.data.Apps
import com.bonk.engine.ShortVideoRule
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Coalesces feed changes and keeps screen inspection off the service's main thread. */
internal class NativeFeedIntervention(
    private val service: BonkAccessibilityService,
    private val main: Handler,
    private val scope: CoroutineScope,
    private val looking: CoroutineDispatcher,
) {
    private data class Options(val shortVideos: Boolean, val sponsored: Boolean)

    private val windowManager = service.getSystemService(WindowManager::class.java)
    private val cards = CardCover(service)
    private var tab: TextView? = null
    private var appliedTab: HiddenRegion? = null
    private var activePackage: String? = null
    private var revision = 0
    private var checking = false
    private var pending = false
    private var dueAt = 0L
    private var lastCheckAt = 0L
    private var lastSkipCheckAt = 0L
    private var retries = 0
    private val check = Runnable { inspect() }

    fun changed(packageName: String, scrolled: Boolean = false) {
        if (options(packageName) == null) return
        if (activePackage != packageName) {
            clear()
            activePackage = packageName
            // Accessibility bounds include the activity's opening translation until it comes to rest.
            dueAt = SystemClock.uptimeMillis() + WINDOW_SETTLE_MS
        }
        if (scrolled) {
            // A fling moves both the cards and the underlying accessibility nodes. Drop the old positions.
            if (cards.isAttachedToWindow) cards.regions = emptyList()
            revision++
            dueAt = maxOf(dueAt, SystemClock.uptimeMillis() + SCROLL_SETTLE_MS)
        }
        pending = true
        schedule()
    }

    fun clear() {
        revision++
        activePackage = null
        pending = false
        dueAt = 0L
        lastCheckAt = 0L
        lastSkipCheckAt = 0L
        retries = 0
        main.removeCallbacks(check)
        show(null)
    }

    private fun options(packageName: String?): Options? {
        val settings = service.bonk.prefs.now
        if (packageName !in settings.watched || !settings.stepInOn) return null
        val selected = when (packageName) {
            Apps.YOUTUBE -> Options(settings.shorts == ShortVideoRule.BLOCK, settings.youtubeSponsored)
            Apps.INSTAGRAM -> Options(settings.reels == ShortVideoRule.BLOCK, settings.instagramSponsored)
            else -> return null
        }
        return selected.takeIf { it.shortVideos || it.sponsored }
    }

    private fun schedule() {
        if (!pending || checking) return
        main.removeCallbacks(check)
        main.postAtTime(check, maxOf(dueAt, lastCheckAt + CHECK_INTERVAL_MS))
    }

    private fun inspect() {
        val packageName = activePackage ?: return
        val options = options(packageName) ?: return clear()
        val frame = revision
        checking = true
        pending = false
        lastCheckAt = SystemClock.uptimeMillis()
        val checkSkip = packageName == Apps.YOUTUBE && options.sponsored &&
            lastCheckAt - lastSkipCheckAt >= SKIP_CHECK_INTERVAL_MS
        if (checkSkip) lastSkipCheckAt = lastCheckAt
        val display = displayBounds()
        scope.launch(looking) {
            val result = runCatching {
                service.rootInActiveWindow?.takeIf { it.packageName == packageName }?.let { root ->
                    val feed = NativeFeedScanner.scan(root, packageName, options.shortVideos, options.sponsored, display)
                    if (feed != null && checkSkip && options(packageName)?.sponsored == true) {
                        NativeFeedScanner.skipYouTubeAd(root)
                    }
                    feed
                }
            }.getOrNull()
            withContext(Dispatchers.Main) {
                checking = false
                if (frame == revision && options(packageName) == options) {
                    show(result)
                    if (result != null) retries = 0
                    else if (retries < MAX_WINDOW_RETRIES) {
                        retries++
                        pending = true
                    }
                }
                schedule()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun displayBounds(): Rect {
        if (Build.VERSION.SDK_INT >= 30) return windowManager.currentWindowMetrics.bounds
        val size = Point().also { windowManager.defaultDisplay.getRealSize(it) }
        return Rect(0, 0, size.x, size.y)
    }

    private fun show(feed: HiddenFeed?) {
        val regions = feed?.cards.orEmpty()
        cards.regions = regions
        if (regions.isNotEmpty() && !cards.isAttachedToWindow && cards.parent == null) {
            addCover(cards, params(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            ))
        } else if (feed == null && cards.parent != null) {
            windowManager.removeViewImmediate(cards)
        }
        val region = feed?.shortVideoTab
        if (region == appliedTab) return
        tab?.let(windowManager::removeViewImmediate)
        tab = null
        appliedTab = null
        if (region == null) return

        // This narrow window consumes taps on the tab. The feed cover lets gestures through.
        val cover = TextView(service).apply {
            text = if (region.content == HiddenContent.REELS) "Reels off" else "Shorts off"
            textSize = 11f
            setTextColor(Color.WHITE)
            setBackgroundColor(COVER_COLOR)
            gravity = Gravity.CENTER
            isClickable = true
            contentDescription = region.content.label
        }
        val bounds = region.bounds
        val layout = params(bounds.width(), bounds.height()).apply { x = bounds.left; y = bounds.top }
        if (addCover(cover, layout)) {
            tab = cover
            appliedTab = region
        }
    }

    private fun addCover(view: View, params: WindowManager.LayoutParams): Boolean = try {
        windowManager.addView(view, params)
        true
    } catch (_: WindowManager.BadTokenException) {
        // The service can be revoked while a screen inspection is in flight.
        false
    }

    private fun params(width: Int, height: Int, extraFlags: Int = 0) = WindowManager.LayoutParams(
        width, height, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or extraFlags,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.LEFT
        if (Build.VERSION.SDK_INT >= 30) {
            setFitInsetsTypes(0)
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        title = "bonk native filter"
    }

    private class CardCover(context: Context) : View(context) {
        private val origin = IntArray(2)
        private val background = Paint().apply { color = COVER_COLOR }
        private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14f, resources.displayMetrics)
        }

        init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

        var regions: List<HiddenRegion> = emptyList()
            set(value) {
                if (field == value) return
                field = value
                invalidate()
            }

        override fun onDraw(canvas: Canvas) {
            getLocationOnScreen(origin)
            canvas.save()
            rootWindowInsets?.let { insets ->
                if (Build.VERSION.SDK_INT >= 30) {
                    val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                    canvas.clipRect(bars.left, bars.top, width - bars.right, height - bars.bottom)
                } else {
                    clipSystemBars(canvas, insets)
                }
            }
            canvas.translate(-origin[0].toFloat(), -origin[1].toFloat())
            for ((bounds, content) in regions) {
                canvas.drawRect(bounds, background)
                if (bounds.height() < label.textSize * 2 || bounds.width() < label.measureText(content.label)) continue
                canvas.drawText(content.label, bounds.exactCenterX(),
                    bounds.exactCenterY() - (label.ascent() + label.descent()) / 2, label)
            }
            canvas.restore()
        }

        @Suppress("DEPRECATION")
        private fun clipSystemBars(canvas: Canvas, insets: WindowInsets) {
            canvas.clipRect(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                width - insets.systemWindowInsetRight, height - insets.systemWindowInsetBottom)
        }
    }

    private companion object {
        const val COVER_COLOR = 0xff242424.toInt()
        const val CHECK_INTERVAL_MS = 250L
        const val SKIP_CHECK_INTERVAL_MS = 700L
        const val SCROLL_SETTLE_MS = 120L
        const val WINDOW_SETTLE_MS = 350L
        const val MAX_WINDOW_RETRIES = 5
    }
}
