package com.bonk

import com.bonk.data.Apps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TargetResolverTest {
    @Test
    fun matchesSitesByHost() {
        assertEquals(Apps.INSTAGRAM, TargetResolver.appForAddress("https://www.instagram.com/reels/"))
        assertEquals(Apps.YOUTUBE, TargetResolver.appForAddress("m.youtube.com/watch?v=1"))
        assertEquals(Apps.TIKTOK, TargetResolver.appForAddress("tiktok.com"))
    }

    @Test
    fun ignoresLookalikesAndMentions() {
        assertNull(TargetResolver.appForAddress("notinstagram.com"))
        assertNull(TargetResolver.appForAddress("example.com/?next=instagram.com"))
        assertNull(TargetResolver.appForAddress("how to delete instagram.com account"))
        assertNull(TargetResolver.appForAddress(null))
    }
}
