package com.bonk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NativeFeedRulesTest {
    @Test
    fun youtubeIdentifiesNativeAdAndShortActions() {
        assertEquals(HiddenContent.SPONSORED, NativeFeedRules.youtubeCard("Sponsored - Brand - 16 seconds - play video"))
        assertEquals(HiddenContent.SPONSORED, NativeFeedRules.youtubeCard("Sponsored - Landscape print\n$59.00\nPrint shop"))
        assertEquals(HiddenContent.SHORTS, NativeFeedRules.youtubeCard("A mountain landscape, 595 views - play Short"))
    }

    @Test
    fun ordinaryVideoTitlesContainingThoseWordsAreLeftAlone() {
        assertNull(NativeFeedRules.youtubeCard("I was sponsored - 12 minutes - play video"))
        assertNull(NativeFeedRules.youtubeCard("How to play Shorts on guitar - play video"))
        assertNull(NativeFeedRules.youtubeCard("Sponsored"))
        assertNull(NativeFeedRules.youtubeCard("Shorts"))
    }

    @Test
    fun instagramRequiresExactHeaderLabels() {
        assertEquals(HiddenContent.SPONSORED, NativeFeedRules.instagramHeader("Sponsored"))
        assertEquals(HiddenContent.REELS, NativeFeedRules.instagramHeader("Suggested reels"))
        assertNull(NativeFeedRules.instagramHeader("Sponsored by my cat"))
        assertNull(NativeFeedRules.instagramHeader("I don't like suggested reels"))
        assertNull(NativeFeedRules.instagramHeader("Video"))
    }
}
