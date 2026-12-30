package com.bonk.ui

import android.content.res.Configuration
import android.graphics.Color.TRANSPARENT
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.bonk.bonk

/**
 * The status bar icons follow bonk's own light or dark setting, not just the phone's. Android runs this check
 * again by itself when the phone's setting changes, so it looks the setting up each time.
 */
fun ComponentActivity.matchBars() {
    val style = SystemBarStyle.auto(TRANSPARENT, TRANSPARENT) { resources ->
        val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        bonk.prefs.now.look.isDark(phoneIsDark = night == Configuration.UI_MODE_NIGHT_YES)
    }
    enableEdgeToEdge(style, style)
}

/** Keeps them matching when the setting changes while the screen is open. */
@Composable
fun MatchBars() {
    val activity = LocalActivity.current as? ComponentActivity
    val dark = rememberLook().isDark(isSystemInDarkTheme())
    LaunchedEffect(dark) { activity?.matchBars() }
}
