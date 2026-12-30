package com.bonk.web

import com.bonk.data.Apps

/** Where a link should go. */
sealed interface Destination {
    /** Stays in bonk's web view. */
    data object Here : Destination

    /** The other site bonk can open. */
    data class Other(val site: Site, val url: String) : Destination

    data class Browser(val url: String) : Destination

    /** Google's sign-in page, which may refuse to work inside another app. */
    data object GoogleSignIn : Destination

    /** Links that would open the real app, and anything that isn't the web. */
    data object Nowhere : Destination
}

/**
 * The two sites bonk opens itself. Pages are limited to [pages] plus the few sign-in and consent pages in [paths].
 * Images, video and scripts can also come from [files]. Everything else, ad servers included, is never contacted.
 */
enum class Site(
    val app: String,
    val label: String,
    val home: String,
    private val pages: Set<String>,
    private val paths: Map<String, List<String>>,
    private val files: Set<String>,
) {
    INSTAGRAM(
        app = Apps.INSTAGRAM,
        label = "Instagram",
        home = "https://www.instagram.com/",
        pages = setOf("instagram.com", "www.instagram.com", "m.instagram.com", "accountscenter.instagram.com", "help.instagram.com"),
        paths = FACEBOOK_LOGIN + ("www.google.com" to listOf("/recaptcha/")),
        files = setOf("instagram.com", "cdninstagram.com", "fbcdn.net", "facebook.com", "facebook.net", "fbsbx.com") + CAPTCHA,
    ),
    YOUTUBE(
        app = Apps.YOUTUBE,
        label = "YouTube",
        home = "https://m.youtube.com/",
        pages = setOf("youtube.com", "m.youtube.com", "www.youtube.com", "youtu.be", "consent.youtube.com", "accounts.youtube.com"),
        paths = mapOf("consent.google.com" to listOf("/"), "www.google.com" to listOf("/sorry/", "/recaptcha/", "/js/")),
        files = setOf("youtube.com", "ytimg.com", "ggpht.com", "googlevideo.com", "googleapis.com", "googleusercontent.com", "accounts.google.com", "consent.google.com") + CAPTCHA,
    );

    /** Origins the filter runs in. */
    val origins: Set<String> get() = pages.map { "https://$it" }.toSet()

    fun destination(url: String): Destination {
        val address = Address.of(url) ?: return Destination.Nowhere
        if (address.scheme != "https" && address.scheme != "http") return Destination.Nowhere
        address.wrappedLink()?.let { return destination(it) }
        if (address.scheme == "https") {
            if (hasPage(address)) return Destination.Here
            if (address.host == GOOGLE_SIGN_IN || GOOGLE_COUNTRY_SIGN_IN.matches(address.host)) return if (this == YOUTUBE) Destination.GoogleSignIn else Destination.Browser(url)
            entries.find { it.hasPage(address) }?.let { return Destination.Other(it, url) }
        }
        return Destination.Browser(url)
    }

    /** Whether a page here may load this file. */
    fun mayLoad(url: String): Boolean {
        val address = Address.of(url) ?: return false
        return when (address.scheme) {
            "data", "blob" -> true
            "https" -> hasPage(address) || files.any { address.host == it || address.host.endsWith(".$it") }
            else -> false
        }
    }

    private fun hasPage(address: Address): Boolean =
        address.host in pages || paths[address.host].orEmpty().any { address.path.startsWith(it) }
}

private const val GOOGLE_SIGN_IN = "accounts.google.com"

/** Signing in passes through the user's country, such as accounts.google.co.in. */
private val GOOGLE_COUNTRY_SIGN_IN = Regex("accounts\\.google\\.(com?\\.)?[a-z]{2}")

/** Signing in to Instagram can go through Facebook. Only those pages open here, not Facebook itself. */
private val FACEBOOK_LOGIN = listOf("www.facebook.com", "m.facebook.com", "facebook.com").associateWith {
    listOf("/login", "/dialog/", "/oauth/", "/checkpoint/", "/two_step_verification/", "/recover/", "/auth_platform/")
}

/** Both sites may use Google's captcha to check for bots. */
private val CAPTCHA = setOf("gstatic.com", "recaptcha.net")

/** Just enough of a web address to compare hosts safely. java.net.URI rejects addresses that browsers accept. */
private data class Address(val scheme: String, val host: String, val path: String, val query: String) {

    /** Both sites wrap outgoing links in a redirect page that logs the click. */
    fun wrappedLink(): String? {
        val name = when {
            host == "l.instagram.com" -> "u"
            host.endsWith("youtube.com") && path == "/redirect" -> "q"
            else -> return null
        }
        val value = query.split('&').firstOrNull { it.startsWith("$name=") }?.substringAfter('=') ?: return null
        return runCatching { java.net.URLDecoder.decode(value, "UTF-8") }.getOrNull()?.takeIf { it.startsWith("http") }
    }

    companion object {
        fun of(url: String): Address? {
            val scheme = url.substringBefore(':', "").lowercase().ifEmpty { return null }
            if (!url.startsWith("://", scheme.length)) return Address(scheme, "", "", "")
            val rest = url.substring(scheme.length + 3)
            val end = rest.indexOfAny(charArrayOf('/', '?', '#', '\\')).let { if (it < 0) rest.length else it }
            val host = rest.substring(0, end).substringAfterLast('@').substringBefore(':').trimEnd('.').lowercase()
            val tail = rest.substring(end).substringBefore('#')
            // Drops the version in front of Facebook's sign-in address, as in /v19.0/dialog/oauth.
            val path = tail.substringBefore('?').ifEmpty { "/" }.replace(Regex("^/v\\d+\\.\\d+/"), "/")
            return Address(scheme, host, path, tail.substringAfter('?', ""))
        }
    }
}
