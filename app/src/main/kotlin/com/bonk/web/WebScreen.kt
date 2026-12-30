package com.bonk.web

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.bonk.R
import com.bonk.ui.BonkFace
import com.bonk.ui.Glyph

@Composable
fun WebScreen(page: WebPage, onClose: () -> Unit) {
    PickFiles(page)
    BackHandler(enabled = page.canGoBack || page.fullScreen != null, onBack = page::back)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(page.site.label, style = MaterialTheme.typography.titleMedium) },
                navigationIcon = { IconButton(onClick = onClose) { Glyph(R.drawable.ic_close, "Close ${page.site.label}") } },
                actions = { IconButton(onClick = page::reload) { Glyph(R.drawable.ic_refresh, "Reload") } },
                // The site has a header of its own, so this one stays small.
                expandedHeight = 48.dp,
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            val problem = page.problem
            page.view?.let { view ->
                val paper = MaterialTheme.colorScheme.surface.toArgb()
                key(view) { AndroidView(factory = { view }, Modifier.fillMaxSize(), update = { it.setBackgroundColor(paper) }) }
            }
            when {
                problem != null -> ProblemPanel(problem, onRetry = page::reload)
                !page.shown -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
                    LoadingIndicator(Modifier.semantics { contentDescription = "Loading ${page.site.label}" })
                }
                page.progress < 100 -> LinearProgressIndicator(progress = { page.progress / 100f }, modifier = Modifier.fillMaxWidth())
            }
        }
    }

    if (page.signInAsked != null) SignInDialog(page)
    page.fullScreen?.let { video -> FullScreen(video, page.wide) }
}

@Composable
private fun ProblemPanel(problem: Problem, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).padding(32.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BonkFace(size = 96.dp, awake = false)
        Text(problem.title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            problem.detail, Modifier.widthIn(max = 360.dp),
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        Button(onClick = onRetry, shapes = ButtonDefaults.shapes()) { Text("Try again") }
    }
}

@Composable
private fun SignInDialog(page: WebPage) = AlertDialog(
    onDismissRequest = { page.signInAsked = null },
    title = { Text("Google may refuse this") },
    text = { Text("Google doesn't support signing in inside other apps, so it may turn you away. Searching and watching work without an account.") },
    confirmButton = { Button(onClick = { page.signInAsked = null }, shapes = ButtonDefaults.shapes()) { Text("Stay signed out") } },
    dismissButton = { TextButton(onClick = page::signIn, shapes = ButtonDefaults.shapes()) { Text("Try anyway") } },
)

/** Puts the site's video player over everything and hides the system bars until it is closed. */
@Composable
private fun FullScreen(video: View, wide: Boolean) {
    val activity = LocalActivity.current ?: return
    val window = activity.window
    DisposableEffect(wide) {
        if (wide) activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose { activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
    DisposableEffect(video) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            bars.show(WindowInsetsCompat.Type.systemBars())
            (video.parent as? ViewGroup)?.removeView(video)
        }
    }
    AndroidView(factory = { video }, Modifier.fillMaxSize().background(Color.Black))
}

@Composable
private fun PickFiles(page: WebPage) {
    var waiting by remember { mutableStateOf<((List<Uri>) -> Unit)?>(null) }
    val picker = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
        val data = result.data.takeIf { result.resultCode == Activity.RESULT_OK }
        val clip = data?.clipData
        val files = if (clip != null) List(clip.itemCount) { clip.getItemAt(it).uri } else listOfNotNull(data?.data)
        // Another app picks these, so only take files it shared, not paths into bonk's own storage.
        waiting?.invoke(files.filter { it.scheme == "content" })
        waiting = null
    }
    SideEffect {
        page.pickFiles = { types, many, done ->
            waiting = done
            val intent = Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType(types.singleOrNull() ?: "*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, many)
            if (types.size > 1) intent.putExtra(Intent.EXTRA_MIME_TYPES, types.toTypedArray())
            runCatching { picker.launch(intent) }.onFailure { waiting = null; done(emptyList()) }
        }
    }
}
