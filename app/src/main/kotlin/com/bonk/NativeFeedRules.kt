package com.bonk

internal enum class HiddenContent(val label: String) {
    SHORTS("Shorts hidden"),
    REELS("Reels hidden"),
    SPONSORED("Sponsored content hidden"),
}

/** English labels exposed by the apps' native accessibility trees. Callers also check the screen structure. */
internal object NativeFeedRules {
    fun youtubeCard(description: String): HiddenContent? = when {
        description.startsWith("Sponsored - ", ignoreCase = true) &&
            (description.indexOf(" - ", startIndex = "Sponsored - ".length) >= 0 ||
                description.lineSequence().drop(1).firstOrNull()?.any(Char::isDigit) == true) -> HiddenContent.SPONSORED
        description.endsWith(" - play Short", ignoreCase = true) -> HiddenContent.SHORTS
        else -> null
    }

    fun instagramHeader(label: String): HiddenContent? = when {
        label.equals("Sponsored", ignoreCase = true) -> HiddenContent.SPONSORED
        label.equals("Suggested reel", ignoreCase = true) ||
            label.equals("Suggested reels", ignoreCase = true) -> HiddenContent.REELS
        else -> null
    }
}
