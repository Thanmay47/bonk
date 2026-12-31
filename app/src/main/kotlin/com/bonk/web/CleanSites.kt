package com.bonk.web

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.bonk.R
import com.bonk.bonk
import com.bonk.data.Settings
import com.bonk.engine.ShortVideoRule
import com.bonk.ui.AppIcon
import com.bonk.ui.Glyph
import com.bonk.ui.GroupRow
import com.bonk.ui.Section

/** Opens Instagram and YouTube without their ads. */
@Composable
fun CleanSites(settings: Settings) {
    val context = LocalContext.current
    Section("Filtered websites", "These open inside bonk. Time here still counts.") {
        Site.entries.forEachIndexed { index, site ->
            val shorts = if (site == Site.YOUTUBE) "Shorts" else "Reels"
            GroupRow(
                index, Site.entries.size,
                onClick = { WebActivity.open(context, site) },
                leading = { AppIcon(site.app) },
                title = context.bonk.apps.label(site.app),
                detail = when (Filter.rule(site, settings)) {
                    ShortVideoRule.ALLOW -> "Filters recognized sponsored posts"
                    ShortVideoRule.DECIDE -> "Filters recognized sponsored posts and $shorts in feeds"
                    ShortVideoRule.BLOCK -> "Filters recognized sponsored posts and $shorts"
                },
                trailing = { Glyph(R.drawable.ic_chevron_right, null) },
            )
        }
    }
}
