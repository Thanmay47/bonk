package com.bonk

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import com.bonk.data.Apps
import java.util.concurrent.ConcurrentHashMap

/**
 * Recognises the full-screen Reels and Shorts players by their view IDs. These IDs are the apps' own and can
 * change in any update, so a miss just means bonk falls back to watching for fast scrolling.
 */
object ShortVideoDetector {
    fun covers(app: String): Boolean = app in PLAYER_IDS

    /** Each ID means another search of the app's whole screen, so once one has worked, only that one is tried. */
    private val working = ConcurrentHashMap<String, String>()

    /** [thorough] tries every ID again, in case an update to the app changed which one it uses. */
    fun isPlaying(app: String, root: AccessibilityNodeInfo, thorough: Boolean): Boolean {
        val window = Rect().also(root::getBoundsInScreen)
        val ids = working[app]?.takeUnless { thorough }?.let(::listOf) ?: PLAYER_IDS[app].orEmpty()
        val found = ids.firstOrNull { id ->
            root.findAccessibilityNodeInfosByViewId("$app:id/$id").any { node ->
                // Apps keep hidden players around, and show small ones inside feeds.
                val bounds = Rect().also(node::getBoundsInScreen)
                node.isVisibleToUser && bounds.height() > window.height() * 0.6 && bounds.width() > window.width() * 0.8
            }
        } ?: return false
        working[app] = found
        return true
    }

    private val PLAYER_IDS = mapOf(
        // reel_viewer_root is left out on purpose: in Instagram that is the Stories player.
        Apps.INSTAGRAM to listOf("clips_viewer_view_pager"),
        Apps.YOUTUBE to listOf("reel_recycler", "reel_watch_player", "reel_player_page_container", "reel_watch_fragment_root"),
    )
}
