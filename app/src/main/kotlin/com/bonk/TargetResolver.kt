package com.bonk

import android.view.accessibility.AccessibilityNodeInfo
import com.bonk.data.Apps

/** Works out which watched app is on screen. A watched app's website in a browser counts as the app. */
object TargetResolver {
    fun isBrowser(packageName: String): Boolean = packageName in BROWSERS

    fun resolve(packageName: String, watched: Set<String>, root: () -> AccessibilityNodeInfo?): String? = when {
        packageName in watched -> packageName
        isBrowser(packageName) -> root()?.let { appForAddress(address(it, packageName)) }?.takeIf { it in watched }
        else -> null
    }

    /** Matches the host only, so a search for "instagram.com" isn't mistaken for a visit. */
    fun appForAddress(address: String?): String? {
        val host = address?.trim()?.lowercase()?.substringAfter("://")?.substringBefore('/')?.substringBefore('?') ?: return null
        return SITES.entries.find { (site, _) -> host == site || host.endsWith(".$site") }?.value
    }

    private fun address(root: AccessibilityNodeInfo, packageName: String): String? {
        val ids = URL_BAR_IDS.map { "$packageName:id/$it" }
        return ids.firstNotNullOfOrNull { id ->
            root.findAccessibilityNodeInfosByViewId(id).firstOrNull()?.text?.toString()
        }
    }

    private val BROWSERS = setOf(
        "com.android.chrome",
        "org.mozilla.firefox",
        "com.opera.browser",
        "com.brave.browser",
        "com.microsoft.emmx",
    )

    private val URL_BAR_IDS = listOf("url_bar", "mozac_browser_toolbar_url_view", "url_field")

    private val SITES = mapOf(
        "instagram.com" to Apps.INSTAGRAM,
        "tiktok.com" to Apps.TIKTOK,
        "youtube.com" to Apps.YOUTUBE,
        "youtu.be" to Apps.YOUTUBE,
    )
}
