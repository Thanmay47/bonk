package com.bonk

import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import com.bonk.data.Apps

internal data class HiddenRegion(val bounds: Rect, val content: HiddenContent)
internal data class HiddenFeed(val cards: List<HiddenRegion>, val shortVideoTab: HiddenRegion?)

/** Reads only the active window. Returns screen rectangles and discards the accessibility nodes. */
internal object NativeFeedScanner {
    fun scan(
        root: AccessibilityNodeInfo,
        packageName: String,
        shortVideos: Boolean,
        sponsored: Boolean,
        display: Rect,
    ): HiddenFeed? {
        if (!root.refresh()) return null
        val geometry = Geometry(root)
        // During an activity transition Android can report a translated window. Wait for it to land.
        if (!display.contains(geometry.viewport)) return null
        val youtube = packageName == Apps.YOUTUBE
        val cards = if (youtube) youtubeCards(root, geometry, shortVideos, sponsored)
            else instagramCards(root, geometry, shortVideos, sponsored)
        val tab = if (!shortVideos) null else if (youtube) youtubeTab(root, geometry) else instagramTab(root, geometry)
        return HiddenFeed(cards.distinct(), tab)
    }

    fun skipYouTubeAd(root: AccessibilityNodeInfo) {
        root.findAccessibilityNodeInfosByViewId("${Apps.YOUTUBE}:id/skip_ad_button")
            .firstOrNull { it.isVisibleToUser && it.isEnabled && it.isClickable }
            ?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun youtubeCards(
        root: AccessibilityNodeInfo,
        geometry: Geometry,
        shortVideos: Boolean,
        sponsored: Boolean,
    ): List<HiddenRegion> {
        // YouTube's composite cards don't reliably come back in accessibility text searches.
        val feed = youtubeFeeds.firstNotNullOfOrNull { id ->
            root.findAccessibilityNodeInfosByViewId("${Apps.YOUTUBE}:id/$id").firstOrNull { it.isVisibleToUser }
        } ?: return emptyList()
        if (!feed.refresh()) return emptyList()
        val clip = geometry.bounds(feed)
        if (!clip.intersect(geometry.viewport)) return emptyList()

        val cards = mutableListOf<HiddenRegion>()
        var budget = MAX_FEED_NODES
        fun visit(node: AccessibilityNodeInfo, depth: Int) {
            if (budget-- <= 0 || !node.isVisibleToUser) return
            val content = if (node.isClickable || node.className == "android.widget.Button") {
                NativeFeedRules.youtubeCard(node.contentDescription?.toString().orEmpty())
            } else null
            if (content != null) {
                if (content == HiddenContent.SHORTS && shortVideos || content == HiddenContent.SPONSORED && sponsored) {
                    geometry.region(node, clip, content)?.let(cards::add)
                }
                return
            }
            if (depth == MAX_DEPTH) return
            for (index in 0 until node.childCount) {
                if (budget <= 0) break
                node.getChild(index)?.let { visit(it, depth + 1) }
            }
        }
        visit(feed, 0)
        return cards
    }

    private fun instagramCards(
        root: AccessibilityNodeInfo,
        geometry: Geometry,
        shortVideos: Boolean,
        sponsored: Boolean,
    ): List<HiddenRegion> {
        val matches = buildSet {
            if (shortVideos) addAll(root.findAccessibilityNodeInfosByText("Suggested reel").take(MAX_MATCHES))
            if (sponsored) addAll(root.findAccessibilityNodeInfosByText("Sponsored").take(MAX_MATCHES))
        }
        return matches.mapNotNull { marker ->
            if (!marker.isVisibleToUser) return@mapNotNull null
            val kind = listOf(marker.text, marker.contentDescription).firstNotNullOfOrNull {
                NativeFeedRules.instagramHeader(it?.toString()?.trim().orEmpty())
            }
            if (kind == null || kind == HiddenContent.REELS && !shortVideos ||
                kind == HiddenContent.SPONSORED && !sponsored) return@mapNotNull null
            // Captions and comments can contain the same words. Require a post header and a bounded post row.
            val path = ancestors(marker).toList()
            val header = path.indexOfFirst { it.id in instagramHeaders }
            if (header < 0) return@mapNotNull null
            val post = path.drop(header + 1).firstOrNull { it.id == "row_feed_post" }
                ?: path.zipWithNext().drop(header + 1).firstOrNull { (_, parent) ->
                    parent.isScrollable && parent.id in instagramFeeds
                }?.first
                ?: return@mapNotNull null
            val viewport = geometry.viewport
            val box = geometry.region(post, viewport, kind) ?: return@mapNotNull null
            box.takeIf { it.bounds.width() >= viewport.width() * 0.7 && it.bounds.height() < viewport.height() * 0.9 }
        }
    }

    private fun youtubeTab(root: AccessibilityNodeInfo, geometry: Geometry): HiddenRegion? {
        val bar = root.findAccessibilityNodeInfosByViewId("${Apps.YOUTUBE}:id/pivot_bar")
            .firstOrNull { it.isVisibleToUser } ?: return null
        val tab = bar.findAccessibilityNodeInfosByText("Shorts").firstOrNull {
            it.isClickable && it.contentDescription?.toString().equals("Shorts", ignoreCase = true)
        } ?: return null
        return tabRegion(tab, geometry, HiddenContent.SHORTS)
    }

    private fun instagramTab(root: AccessibilityNodeInfo, geometry: Geometry): HiddenRegion? =
        root.findAccessibilityNodeInfosByViewId("${Apps.INSTAGRAM}:id/clips_tab")
            .firstNotNullOfOrNull { tabRegion(it, geometry, HiddenContent.REELS) }

    private fun tabRegion(node: AccessibilityNodeInfo, geometry: Geometry, content: HiddenContent): HiddenRegion? =
        geometry.region(node, geometry.viewport, content)?.takeIf {
            val window = geometry.viewport
            it.bounds.top >= window.centerY() && it.bounds.height() <= window.height() / 5 &&
                it.bounds.width() <= window.width() / 2
        }

    private class Geometry(root: AccessibilityNodeInfo) {
        val viewport = Rect().also(root::getBoundsInScreen)
        private val rootLocal = Rect().also { if (Build.VERSION.SDK_INT >= 34) root.getBoundsInWindow(it) }

        fun bounds(node: AccessibilityNodeInfo): Rect = Rect().also { rect ->
            if (Build.VERSION.SDK_INT >= 34) {
                node.getBoundsInWindow(rect)
                rect.offset(viewport.left - rootLocal.left, viewport.top - rootLocal.top)
            } else node.getBoundsInScreen(rect)
        }

        fun region(node: AccessibilityNodeInfo, clip: Rect, content: HiddenContent): HiddenRegion? {
            if (!node.isVisibleToUser) return null
            val bounds = bounds(node)
            return if (bounds.intersect(clip)) HiddenRegion(bounds, content) else null
        }
    }

    private fun ancestors(node: AccessibilityNodeInfo) =
        generateSequence(node) { it.parent }.take(MAX_DEPTH)

    private val AccessibilityNodeInfo.id: String? get() = viewIdResourceName?.substringAfter(":id/")

    private const val MAX_DEPTH = 12
    private const val MAX_FEED_NODES = 180
    private const val MAX_MATCHES = 16
    private val youtubeFeeds = listOf("results", "watch_list")
    private val instagramHeaders = setOf("row_feed_profile_header", "row_feed_header")
    private val instagramFeeds = setOf("recycler_view", "feed_recycler_view", "feed")
}
