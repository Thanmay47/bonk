package com.bonk.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SiteTest {
    private val youtube = Site.YOUTUBE
    private val instagram = Site.INSTAGRAM

    @Test
    fun `each site keeps its own pages`() {
        listOf("https://m.youtube.com/watch?v=a|b", "https://youtu.be/abc", "https://WWW.YouTube.com", "https://consent.youtube.com/m?continue=x")
            .forEach { assertEquals(it, Destination.Here, youtube.destination(it)) }
        listOf("https://www.instagram.com/nasa/", "https://instagram.com/p/abc/")
            .forEach { assertEquals(it, Destination.Here, instagram.destination(it)) }
    }

    @Test
    fun `lookalike addresses go to the browser`() {
        listOf(
            "https://youtube.com.evil.example/",
            "https://notyoutube.com/",
            "https://youtube.com@evil.example/",
            "https://evil.example/?u=https://m.youtube.com/",
            "https://evil.example\\@m.youtube.com/",
            "https://evil.example#.m.youtube.com/",
            "http://m.youtube.com/",
        ).forEach { assertEquals(it, Destination.Browser(it), youtube.destination(it)) }
    }

    @Test
    fun `nothing but the web is opened`() {
        listOf("intent://m.youtube.com/#Intent;end", "vnd.youtube:abc", "file:///data/data/com.bonk/x", "content://x/y", "javascript:alert(1)", "", "youtube.com")
            .forEach { assertEquals(it, Destination.Nowhere, youtube.destination(it)) }
    }

    @Test
    fun `wrapped links are unwrapped`() {
        assertEquals(Destination.Browser("https://example.com/a?b=c"), instagram.destination("https://l.instagram.com/?u=https%3A%2F%2Fexample.com%2Fa%3Fb%3Dc&e=1"))
        assertEquals(Destination.Browser("https://example.com/"), youtube.destination("https://www.youtube.com/redirect?event=x&q=https%3A%2F%2Fexample.com%2F"))
        assertEquals(Destination.Here, youtube.destination("https://www.youtube.com/redirect?q=https%3A%2F%2Fm.youtube.com%2F"))
    }

    @Test
    fun `a link to the other site opens in bonk`() {
        val url = "https://www.youtube.com/watch?v=abc"
        assertEquals(Destination.Other(youtube, url), instagram.destination(url))
    }

    @Test
    fun `only the sign-in part of facebook opens here`() {
        assertEquals(Destination.Here, instagram.destination("https://www.facebook.com/v19.0/dialog/oauth?client_id=1"))
        assertEquals(Destination.Here, instagram.destination("https://m.facebook.com/login.php"))
        assertEquals(Destination.Browser("https://www.facebook.com/"), instagram.destination("https://www.facebook.com/"))
    }

    @Test
    fun `google sign-in is set apart`() {
        assertEquals(Destination.GoogleSignIn, youtube.destination("https://accounts.google.com/ServiceLogin"))
        assertEquals(Destination.GoogleSignIn, youtube.destination("https://accounts.google.co.in/accounts/SetSID"))
        val other = "https://accounts.google.evil.example/"
        assertEquals(Destination.Browser(other), youtube.destination(other))
    }

    @Test
    fun `media loads and ad servers don't`() {
        listOf("https://i.ytimg.com/vi/a.jpg", "https://rr3---sn-abc.googlevideo.com/videoplayback", "blob:https://m.youtube.com/1", "https://www.google.com/recaptcha/api.js")
            .forEach { assertTrue(it, youtube.mayLoad(it)) }
        listOf("https://googleads.g.doubleclick.net/pagead/id", "https://static.doubleclick.net/instream/ad_status.js", "https://www.google.com/pagead/lvz", "http://i.ytimg.com/a.jpg", "https://evilytimg.com/")
            .forEach { assertFalse(it, youtube.mayLoad(it)) }
        assertTrue(instagram.mayLoad("https://scontent-lax3-1.cdninstagram.com/v/a.jpg"))
        assertFalse(instagram.mayLoad("https://i.ytimg.com/vi/a.jpg"))
    }

    @Test
    fun `home pages and script origins are on the list`() {
        Site.entries.forEach { site ->
            assertEquals(Destination.Here, site.destination(site.home))
            assertTrue(site.home.removeSuffix("/") in site.origins)
        }
    }

    @Test
    fun `time counts for the right app`() {
        assertEquals("com.instagram.android", WebVisit.appFor("com.bonk.web.InstagramActivity"))
        assertEquals("com.google.android.youtube", WebVisit.appFor("com.bonk.web.YouTubeActivity"))
        assertEquals(null, WebVisit.appFor("com.bonk.MainActivity"))
        assertEquals(null, WebVisit.appFor(null))
    }

    @Test
    fun `leaving one site doesn't end a visit to the other`() {
        WebVisit.show(WebVisit(instagram.app))
        WebVisit.show(WebVisit(youtube.app))
        WebVisit.leave(instagram.app)
        assertEquals(WebVisit(youtube.app), WebVisit.current.value)
        WebVisit.leave(youtube.app)
        assertEquals(null, WebVisit.current.value)
    }
}
