package com.bonk.web

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.Lifecycle
import com.bonk.bonk
import com.bonk.engine.ShortVideoRule
import com.bonk.ui.BonkTheme
import com.bonk.ui.matchBars

/** Shows one site with its ads taken out. See [WebVisit] for why each site has its own activity. */
abstract class WebActivity(private val site: Site) : ComponentActivity() {
    private lateinit var page: WebPage

    override fun onCreate(savedInstanceState: Bundle?) {
        matchBars()
        super.onCreate(savedInstanceState)
        val start = savedInstanceState?.getString(ADDRESS) ?: intent.getStringExtra(ADDRESS)
        page = WebPage(this, site, Filter.rule(site, bonk.prefs.now), onMoved = { if (lifecycle.currentState == Lifecycle.State.RESUMED) report() })
        page.open(start?.takeIf { site.destination(it) == Destination.Here } ?: site.home)
        setContent { BonkTheme { WebScreen(page, onClose = ::finish) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(ADDRESS)?.takeIf { site.destination(it) == Destination.Here }?.let(page::open)
    }

    override fun onStart() {
        super.onStart()
        // The filter is set when a page loads, so a changed Reels or Shorts setting needs a fresh one.
        if (page.shortVideos != Filter.rule(site, bonk.prefs.now)) recreate() else page.wake()
    }

    override fun onResume() {
        super.onResume()
        report()
    }

    override fun onPause() {
        WebVisit.leave(site.app)
        super.onPause()
    }

    override fun onStop() {
        page.sleep()
        super.onStop()
    }

    override fun onDestroy() {
        page.close()
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(ADDRESS, page.address)
    }

    private fun report() {
        val judged = page.shortVideos == ShortVideoRule.DECIDE && Filter.isShortVideo(site, page.address)
        WebVisit.show(WebVisit(site.app, judged))
    }

    companion object {
        private const val ADDRESS = "address"

        fun open(context: Context, site: Site, address: String? = null) {
            val activity = if (site == Site.YOUTUBE) YouTubeActivity::class.java else InstagramActivity::class.java
            context.startActivity(Intent(context, activity).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra(ADDRESS, address))
        }
    }
}

class InstagramActivity : WebActivity(Site.INSTAGRAM)

class YouTubeActivity : WebActivity(Site.YOUTUBE)
