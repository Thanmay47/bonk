package com.bonk

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class BonkAccessibilityService : AccessibilityService() {
    private val detector = ScrollDoomDetector()
    private val tormentOverlay by lazy { TormentOverlay(this) }
    private val mainHandler = Handler(Looper.getMainLooper())
    private var currentContext: TargetContext = TargetContext.NotTracked
    private var lastResistanceAtMs = 0L
    private var lastBrowserResolveAtMs = 0L
    private var lastScrollAtMs = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                currentContext = resolveTargetContext(event.packageName?.toString())
                detector.reset()
                if (currentContext is TargetContext.NotTracked) {
                    tormentOverlay.hide()
                }
            }

            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                refreshBrowserContextIfNeeded(event.packageName?.toString())
                if (currentContext !is TargetContext.Tracked) return

                val nowMs = System.currentTimeMillis()
                lastScrollAtMs = nowMs
                if (detector.recordScroll(nowMs)) {
                    activateScrollResistance(nowMs)
                }
            }
        }
    }

    override fun onInterrupt() {
        detector.reset()
        currentContext = TargetContext.NotTracked
        tormentOverlay.hide()
    }

    override fun onDestroy() {
        tormentOverlay.hide()
        super.onDestroy()
    }

    private fun resolveTargetContext(packageName: String?): TargetContext {
        if (packageName == null) return TargetContext.NotTracked
        return when (packageName) {
            PACKAGE_TIKTOK,
            PACKAGE_INSTAGRAM,
            PACKAGE_YOUTUBE,
            -> TargetContext.Tracked(packageName)

            in BROWSER_PACKAGES -> resolveBrowserContext(packageName)
            else -> TargetContext.NotTracked
        }
    }

    private fun resolveBrowserContext(packageName: String): TargetContext {
        val url = rootInActiveWindow?.let(::extractUrl)
        return if (url != null && TARGET_DOMAINS.any { domain -> url.contains(domain, ignoreCase = true) }) {
            TargetContext.Tracked(packageName)
        } else {
            TargetContext.NotTracked
        }
    }

    private fun refreshBrowserContextIfNeeded(packageName: String?) {
        if (packageName == null || !BROWSER_PACKAGES.contains(packageName)) return

        val nowMs = System.currentTimeMillis()
        if (nowMs - lastBrowserResolveAtMs < BROWSER_RESOLVE_COOLDOWN_MS) return

        lastBrowserResolveAtMs = nowMs
        val refreshedContext = resolveBrowserContext(packageName)
        if (refreshedContext != currentContext) {
            currentContext = refreshedContext
            detector.reset()
            if (currentContext is TargetContext.NotTracked) {
                tormentOverlay.hide()
            }
        }
    }

    private fun extractUrl(root: AccessibilityNodeInfo): String? {
        CHROME_URL_BAR_IDS.forEach { id ->
            root.findAccessibilityNodeInfosByViewId(id).firstOrNull()?.text?.toString()?.let { return it }
        }
        return findDomainText(root)
    }

    private fun findDomainText(node: AccessibilityNodeInfo): String? {
        node.text?.toString()?.takeIf { text -> TARGET_DOMAINS.any { text.contains(it, ignoreCase = true) } }?.let { return it }

        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            val match = findDomainText(child)
            child.recycle()
            if (match != null) return match
        }

        return null
    }

    private fun activateScrollResistance(nowMs: Long) {
        tormentOverlay.show()
        scheduleIdleDeactivate()

        if (nowMs - lastResistanceAtMs < RESISTANCE_COOLDOWN_MS) return
        lastResistanceAtMs = nowMs

        val scrollableNode = rootInActiveWindow?.let(::findScrollableNode)
        if (scrollableNode?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) == true) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            dispatchUpwardDrag()
        }
    }

    private fun findScrollableNode(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isScrollable) return node

        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            findScrollableNode(child)?.let { return it }
            child.recycle()
        }

        return null
    }

    private fun dispatchUpwardDrag() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return

        val metrics = resources.displayMetrics
        val centerX = metrics.widthPixels / 2f
        val startY = metrics.heightPixels * 0.42f
        val endY = metrics.heightPixels * 0.62f
        val path = Path().apply {
            moveTo(centerX, startY)
            lineTo(centerX, endY)
        }

        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 180L))
            .build()

        dispatchGesture(gesture, null, null)
    }

    private fun scheduleIdleDeactivate() {
        mainHandler.removeCallbacksAndMessages(IDLE_DEACTIVATE_TOKEN)
        mainHandler.postAtTime(
            {
                val idleMs = System.currentTimeMillis() - lastScrollAtMs
                if (idleMs >= IDLE_DEACTIVATE_MS) {
                    detector.reset()
                    tormentOverlay.hide()
                }
            },
            IDLE_DEACTIVATE_TOKEN,
            SystemClock.uptimeMillis() + IDLE_DEACTIVATE_MS,
        )
    }

    private sealed interface TargetContext {
        data object NotTracked : TargetContext
        data class Tracked(val packageName: String) : TargetContext
    }

    companion object {
        private const val PACKAGE_TIKTOK = "com.zhiliaoapp.musically"
        private const val PACKAGE_INSTAGRAM = "com.instagram.android"
        private const val PACKAGE_YOUTUBE = "com.google.android.youtube"
        private const val RESISTANCE_COOLDOWN_MS = 1_500L
        private const val BROWSER_RESOLVE_COOLDOWN_MS = 5_000L
        private const val IDLE_DEACTIVATE_MS = 30_000L
        private val IDLE_DEACTIVATE_TOKEN = Any()

        private val BROWSER_PACKAGES = setOf(
            "com.android.chrome",
            "org.mozilla.firefox",
            "com.opera.browser",
            "com.brave.browser",
            "com.microsoft.emmx",
        )

        private val TARGET_DOMAINS = listOf(
            "instagram.com",
            "tiktok.com",
            "youtube.com",
            "m.youtube.com",
            "youtu.be",
        )

        private val CHROME_URL_BAR_IDS = listOf(
            "com.android.chrome:id/url_bar",
            "com.brave.browser:id/url_bar",
            "com.microsoft.emmx:id/url_bar",
        )
    }
}
