package com.bonk.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bonk.bonk
import com.bonk.data.Settings

private const val STEPS = 3

@Composable
fun SetupScreen() {
    val app = LocalContext.current.bonk
    val settings by app.prefs.settings.collectAsStateWithLifecycle()
    val access = rememberAccess()
    var step by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(enabled = step > 0) { step-- }

    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxSize().padding(24.dp)) {
            LinearWavyProgressIndicator(progress = { (step + 1f) / STEPS }, modifier = Modifier.fillMaxWidth())
            AnimatedContent(step, Modifier.weight(1f), label = "setup") { shown ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    when (shown) {
                        0 -> Welcome()
                        1 -> {
                            Title("Which apps pull you in?", "bonk only watches the ones you pick.")
                            WatchedApps(settings.watched) { watched -> app.prefs.update { it.copy(watched = watched) } }
                        }
                        else -> {
                            Title("Three things to turn on", "bonk needs accessibility to notice scrolling and step in. The other two are optional.")
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) { AccessRows(access) }
                        }
                    }
                }
            }
            Button(
                onClick = {
                    if (step < STEPS - 1) step++ else {
                        app.prefs.update {
                            it.copy(setupDone = true, learningUntil = System.currentTimeMillis() + Settings.LEARNING_DAYS * 86_400_000L)
                        }
                        app.scheduler.scheduleAll()
                    }
                },
                enabled = step != 1 || settings.watched.isNotEmpty(),
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.padding(top = 16.dp).fillMaxWidth().heightIn(min = 56.dp),
            ) {
                Text(
                    when {
                        step < STEPS - 1 -> "Next"
                        access.missing == 0 -> "Start"
                        else -> "Start anyway"
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun Title(title: String, detail: String) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(title, style = MaterialTheme.typography.displaySmall)
    Text(detail, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Welcome() {
    BonkFace(size = 112.dp)
    Title(
        "bonk learns when scrolling goes wrong for you",
        "It steps in at those times and leaves you alone the rest of the time.",
    )
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        GroupRow(0, 3, title = "For the first week it watches", detail = "It asks why you opened an app, and doesn't get in the way.")
        GroupRow(1, 3, title = "Then it picks its moments", detail = "It starts with something small, like a question, and does more of what works on you.")
        GroupRow(2, 3, title = "What it learns stays on your phone", detail = "bonk only goes online to show Instagram or YouTube when you open them in it.")
    }
}
