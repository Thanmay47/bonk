package com.bonk.web

import android.content.Context
import com.bonk.data.Settings
import com.bonk.engine.ShortVideoRule

/**
 * Builds the script that takes ads and short videos out of a page. What to remove is in assets/web/rules.json,
 * and how is in assets/web/filter.js. The script never talks to the app.
 */
object Filter {
    fun rule(site: Site, settings: Settings): ShortVideoRule = if (site == Site.YOUTUBE) settings.shorts else settings.reels

    /** Names of the rule groups in rules.json that apply. */
    fun groups(rule: ShortVideoRule): List<String> = when (rule) {
        ShortVideoRule.ALLOW -> listOf("ads")
        // bonk can't judge a moment before a page is built, so it takes out what gets pushed at you and leaves
        // what you go looking for. StepInPolicy still judges the player if you open one.
        ShortVideoRule.DECIDE -> listOf("ads", "shortsInFeeds")
        ShortVideoRule.BLOCK -> listOf("ads", "shortsInFeeds", "shortsEverywhere")
    }

    fun script(context: Context, site: Site, rule: ShortVideoRule): String =
        script(read(context, "filter.js"), read(context, "rules.json"), site, groups(rule))

    fun script(engine: String, rules: String, site: Site, groups: List<String>): String =
        "(() => {\n$engine\nbonkFilter($rules[\"${site.name.lowercase()}\"], [${groups.joinToString { "\"$it\"" }}]);\n})();"

    /** Whether an address is a Reels or Shorts player. A profile's grid of Reels isn't one. */
    fun isShortVideo(site: Site, url: String): Boolean {
        val path = url.substringAfter("://").substringAfter('/', "").substringBefore('?').substringBefore('#').trim('/').split('/')
        return when (site) {
            Site.YOUTUBE -> path[0] == "shorts"
            Site.INSTAGRAM -> path[0] == "reels" || "reel" in path
        }
    }

    private fun read(context: Context, name: String) = context.assets.open("web/$name").bufferedReader().use { it.readText() }
}
