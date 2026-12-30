package com.bonk.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.bonk.BonkApp
import com.bonk.bonk
import com.bonk.data.Ask
import com.bonk.data.DecisionLog
import com.bonk.data.Settings
import com.bonk.data.Usage
import com.bonk.data.formatDuration
import com.bonk.data.startOfToday
import com.bonk.engine.StepIn
import com.bonk.prompt.CheckIns
import com.bonk.web.CleanSites
import com.bonk.widget.Widgets
import com.bonk.widget.comparison
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TodayScreen(settings: Settings, access: Access, usage: Usage?, onCheckIn: () -> Unit, onOpen: (Long) -> Unit) {
    val app = LocalContext.current.bonk
    val scope = rememberCoroutineScope()
    val since = remember { startOfToday() }
    val decisions by remember { app.dao.decisions(since) }.collectAsStateWithLifecycle(emptyList())
    val checkIns by remember { app.dao.checkIns(since) }.collectAsStateWithLifecycle(emptyList())
    val answers by remember { app.dao.answers(since) }.collectAsStateWithLifecycle(emptyList())
    val ask by produceState<Ask?>(null, checkIns, answers) { value = app.repo.waitingAsk() }
    val plan by produceState("", settings, decisions, answers) { value = Widgets.plan(app) }

    val locale = LocalConfiguration.current.locales[0]
    val clock = remember(locale) { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale) }

    BonkScreen(
        title = "Today",
        actions = {
            ToggleButton(
                checked = settings.awake,
                onCheckedChange = { awake -> scope.launch { CheckIns.setAwake(app, awake)?.let { onOpen(it.id) } } },
                modifier = Modifier.padding(end = 12.dp),
            ) { Text(if (settings.awake) "Awake" else "Asleep") }
        },
    ) {
        if (access.missing > 0) {
            block { Section("Finish setting up") { AccessRows(access) } }
        }
        block { TimeHero(usage) }
        ask?.let { waiting -> block(key = "ask") { AskPanel(app, waiting, onOpen) } }
        block { PlanPanel(plan, settings, onCheckIn, app, askWaiting = ask != null) }
        usage?.today?.apps?.takeIf { it.isNotEmpty() }?.let { apps ->
            val sorted = apps.entries.sortedByDescending { it.value.millis }
            rows("Your apps", count = sorted.size) { index ->
                val (id, use) = sorted[index]
                GroupRow(
                    index, sorted.size,
                    leading = { AppIcon(id) },
                    title = app.apps.label(id),
                    detail = if (use.opens == 1) "Opened once" else "Opened ${use.opens} times",
                    trailing = { Text(formatDuration(use.millis), style = MaterialTheme.typography.titleMedium) },
                )
            }
        }
        block { CleanSites(settings) }
        val shown = decisions.take(12)
        rows("What bonk did", "Every time it stepped in or chose not to, and why.", maxOf(shown.size, 1)) { index ->
            val log = shown.getOrNull(index) ?: return@rows GroupRow(0, 1, title = "Nothing yet today")
            GroupRow(
                index, shown.size,
                title = headline(log, app),
                detail = log.why + outcome(log),
                trailing = { Text(clock.at(log.at), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) },
            )
        }
    }
}

/** Reloads when the screen comes back and once a minute while it stays open. */
@Composable
fun rememberUsage(watched: Set<String>, access: Boolean): Usage? {
    val app = LocalContext.current.bonk
    val owner = LocalLifecycleOwner.current
    var usage by remember { mutableStateOf<Usage?>(null) }
    LaunchedEffect(watched, access) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                usage = app.usage.read(watched)
                delay(60_000)
            }
        }
    }
    return usage
}

@Composable
private fun TimeHero(usage: Usage?) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(264.dp).background(MaterialTheme.colorScheme.primaryContainer, MaterialShapes.Cookie12Sided.toShape()),
            contentAlignment = Alignment.Center,
        ) {
            Column(Modifier.padding(horizontal = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val ink = MaterialTheme.colorScheme.onPrimaryContainer
                Text(if (usage == null) "No data" else formatDuration(usage.today.millis), style = if (usage == null) MaterialTheme.typography.displaySmall else MaterialTheme.typography.displayMedium, color = ink)
                Text(
                    if (usage == null) "Turn on usage access to see your time" else comparison(usage),
                    style = MaterialTheme.typography.bodyLarge, color = ink, textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** The waiting question, answerable right here when it only takes a tap. */
@Composable
private fun AskPanel(app: BonkApp, ask: Ask, onOpen: (Long) -> Unit) {
    val scope = rememberCoroutineScope()
    Panel(color = MaterialTheme.colorScheme.tertiaryContainer) {
        Text(ask.about ?: "Question ${ask.index + 1} of ${ask.total}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onTertiaryContainer)
        Text(ask.question.text, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (ask.options.isEmpty()) {
                Button(onClick = { onOpen(ask.checkIn.id) }, shapes = ButtonDefaults.shapes()) { Text("Write an answer") }
            }
            ask.options.take(5).forEach { option ->
                Button(
                    onClick = { scope.launch { CheckIns.answer(app, ask.checkIn.id, ask.question.id, option) } },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onTertiary),
                ) { Text(option) }
            }
        }
    }
}

@Composable
private fun PlanPanel(plan: String, settings: Settings, onCheckIn: () -> Unit, app: BonkApp, askWaiting: Boolean) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            BonkFace(size = 52.dp, awake = settings.awake)
            Text(plan, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        }
        val learning = settings.stepInOn && settings.learning()
        if (learning) {
            val total = Settings.LEARNING_DAYS * 86_400_000f
            val done = 1 - (settings.learningUntil - System.currentTimeMillis()) / total
            // The wave stands still. Moving it would redraw the screen nonstop for a week.
            LinearWavyProgressIndicator(progress = { done }, waveSpeed = 0.dp, modifier = Modifier.fillMaxWidth().padding(top = 16.dp))
        }
        if (learning || !askWaiting) {
            FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!askWaiting) FilledTonalButton(onClick = onCheckIn, shapes = ButtonDefaults.shapes()) { Text("Check in now") }
                if (learning) {
                    FilledTonalButton(onClick = { app.prefs.update { it.copy(learningUntil = 0) } }, shapes = ButtonDefaults.shapes()) { Text("Start stepping in now") }
                }
            }
        }
    }
}

private fun headline(log: DecisionLog, app: BonkApp): String {
    val name = app.apps.label(log.app)
    return when {
        log.byRule -> "Sent you back in $name"
        else -> when (log.kind) {
            null -> "Left $name alone"
            StepIn.PUSH_BACK -> "Pushed back in $name"
            StepIn.ASK -> "Asked about $name"
            StepIn.PAUSE -> "Paused $name"
            StepIn.CLOSE -> "Closed $name"
        }
    }
}

private fun outcome(log: DecisionLog): String = when (log.leftSoon) {
    true -> " You left."
    false -> " You stayed."
    null -> ""
}

private fun DateTimeFormatter.at(time: Long): String = format(Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()))
