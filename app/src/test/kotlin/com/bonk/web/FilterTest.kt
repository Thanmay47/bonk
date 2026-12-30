package com.bonk.web

import com.bonk.data.Settings
import com.bonk.engine.ShortVideoRule
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FilterTest {
    private val rules = File("src/main/assets/web/rules.json").readText()

    @Test
    fun `ads always go and short videos follow the setting`() {
        assertEquals(listOf("ads"), Filter.groups(ShortVideoRule.ALLOW))
        assertEquals(listOf("ads", "shortsInFeeds"), Filter.groups(ShortVideoRule.DECIDE))
        assertEquals(listOf("ads", "shortsInFeeds", "shortsEverywhere"), Filter.groups(ShortVideoRule.BLOCK))
    }

    @Test
    fun `each site follows its own setting`() {
        val settings = Settings(reels = ShortVideoRule.BLOCK, shorts = ShortVideoRule.ALLOW)
        assertEquals(ShortVideoRule.BLOCK, Filter.rule(Site.INSTAGRAM, settings))
        assertEquals(ShortVideoRule.ALLOW, Filter.rule(Site.YOUTUBE, settings))
    }

    @Test
    fun `the rules file has every group, and only keys the filter knows`() {
        val known = setOf("clear", "drop", "dropWhen", "hide", "leave")
        Site.entries.forEach { site ->
            val rulesForSite = JSONObject(rules).getJSONObject(site.name.lowercase())
            Filter.groups(ShortVideoRule.BLOCK).forEach { group ->
                val keys = rulesForSite.getJSONObject(group).keys().asSequence().toSet()
                assertTrue("$site $group", keys.isNotEmpty() && known.containsAll(keys))
            }
        }
    }

    @Test
    fun `the script names the site and its groups`() {
        val script = Filter.script("ENGINE", "RULES", Site.YOUTUBE, listOf("ads", "shortsInFeeds"))
        assertTrue(script.contains("ENGINE"))
        assertTrue(script.contains("bonkFilter(RULES[\"youtube\"], [\"ads\", \"shortsInFeeds\"]);"))
    }

    @Test
    fun `players are told apart from pages that only list short videos`() {
        listOf("https://www.instagram.com/reels/", "https://www.instagram.com/reels/abc/", "https://www.instagram.com/reel/abc/?x=1", "https://www.instagram.com/nasa/reel/abc/")
            .forEach { assertTrue(it, Filter.isShortVideo(Site.INSTAGRAM, it)) }
        listOf("https://www.instagram.com/", "https://www.instagram.com/nasa/reels/", "https://www.instagram.com/reelsfan/", "https://www.instagram.com/p/abc/?next=/reels/")
            .forEach { assertFalse(it, Filter.isShortVideo(Site.INSTAGRAM, it)) }
        assertTrue(Filter.isShortVideo(Site.YOUTUBE, "https://m.youtube.com/shorts/abc"))
        assertFalse(Filter.isShortVideo(Site.YOUTUBE, "https://m.youtube.com/@nasa/shorts"))
        assertFalse(Filter.isShortVideo(Site.YOUTUBE, "https://m.youtube.com/watch?v=shorts"))
    }
}
