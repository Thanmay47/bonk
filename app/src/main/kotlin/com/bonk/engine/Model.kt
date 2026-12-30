package com.bonk.engine

/** Why someone opened an app, in their own words. */
enum class Reason(val label: String, val unwanted: Boolean) {
    ON_PURPOSE("On purpose", false),
    HABIT("Habit", true),
    BORED("Bored", true),
    AVOIDING("Avoiding something", true),
}

enum class DayPart(val label: String) {
    MORNING("Morning"),
    AFTERNOON("Afternoon"),
    EVENING("Evening"),
    NIGHT("Night");

    companion object {
        fun of(hour: Int): DayPart = when (hour) {
            in 5..11 -> MORNING
            in 12..16 -> AFTERNOON
            in 17..21 -> EVENING
            else -> NIGHT
        }
    }
}

/** What bonk can do, ordered from least to most forceful. */
enum class StepIn(val label: String, val detail: String) {
    PUSH_BACK("Push back", "Dims the feed and scrolls it back up"),
    ASK("Ask why", "Asks what brought you here"),
    PAUSE("Pause", "Covers the app for a few breaths"),
    CLOSE("Close the app", "Sends you to the home screen after a pause didn't work"),
}

/** What made bonk consider stepping in. */
enum class Trigger { SCROLLING, SHORT_VIDEO, TIME_UP }

enum class Style(val label: String, val detail: String, val riskNeeded: Double, val costScale: Double) {
    GENTLE("Gentle", "Steps in only when it's fairly sure", 0.60, 1.4),
    BALANCED("Balanced", "Steps in when a session looks more bad than good", 0.45, 1.0),
    FIRM("Firm", "Steps in early and moves up faster", 0.30, 0.6),
}

enum class ShortVideoRule(val label: String) { ALLOW("Allow"), DECIDE("Decide"), BLOCK("Block") }
