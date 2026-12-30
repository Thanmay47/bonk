package com.bonk.web

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** [shortVideo] is true while a Reels or Shorts player is open and bonk was asked to judge those. */
data class WebVisit(val app: String, val shortVideo: Boolean = false) {

    /**
     * Time on a site in bonk's own web view counts as time in the app, so it can't be used as a way around bonk.
     * The accessibility service follows [current] for sessions and step-ins. Screen time comes from Android's
     * usage events, which name the activity, so each site has its own.
     */
    companion object {
        private val state = MutableStateFlow<WebVisit?>(null)
        val current: StateFlow<WebVisit?> = state

        fun show(visit: WebVisit) {
            state.value = visit
        }

        /** Opening one site from the other shows the new one before the old one has gone. */
        fun leave(app: String) {
            if (state.value?.app == app) state.value = null
        }

        /** The app an activity stands for, or null if it isn't one of bonk's web views. */
        fun appFor(activity: String?): String? = when (activity) {
            InstagramActivity::class.java.name -> Site.INSTAGRAM.app
            YouTubeActivity::class.java.name -> Site.YOUTUBE.app
            else -> null
        }
    }
}
