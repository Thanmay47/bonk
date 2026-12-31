package com.bonk.ui

import android.content.Intent
import android.net.Uri
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bonk.R
import com.bonk.bonk
import com.bonk.data.InstalledApp
import com.bonk.data.Settings
import com.bonk.engine.ShortVideoRule
import com.bonk.engine.StepIn
import com.bonk.engine.Style
import com.bonk.widget.Widgets
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(settings: Settings, access: Access, list: LazyListState, onMenu: () -> Unit) {
    val context = LocalContext.current
    val app = context.bonk
    var pickingApps by remember { mutableStateOf(false) }

    fun change(reschedule: Boolean = false, block: (Settings) -> Settings) {
        app.prefs.update(block)
        if (reschedule) app.scheduler.scheduleAll()
        app.scope.launch { Widgets.refresh(app) }
    }

    BonkScreen(
        title = "Settings",
        navigation = { IconButton(onClick = onMenu) { Glyph(R.drawable.ic_menu, "Settings menu") } },
        list = list,
    ) {
        // One block per SettingsPart, in the same order, so the menu can jump to them.
        block {
            Section(SettingsPart.STEPPING_IN.title) {
                GroupRow(
                    0, 2, title = "Step in", detail = "When off, bonk only keeps track",
                    checked = settings.stepInOn, onChecked = { on -> change { it.copy(stepInOn = on) } },
                    trailing = { Switch(settings.stepInOn, null) },
                )
                Panel(index = 1, count = 2) {
                    Text("How firm", style = MaterialTheme.typography.titleMedium)
                    Text(settings.style.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Choices(Style.entries, settings.style, { it.label }) { style -> change { it.copy(style = style) } }
                }
            }
        }
        block {
            Section(SettingsPart.MOVES.title, "From gentle to firm. It picks from the ones you leave on.") {
                StepIn.entries.forEachIndexed { index, kind ->
                    GroupRow(
                        index, StepIn.entries.size, title = kind.label, detail = kind.detail,
                        checked = kind in settings.allowed,
                        onChecked = { on -> change { it.copy(allowed = if (on) it.allowed + kind else it.allowed - kind) } },
                        trailing = { Switch(kind in settings.allowed, null) },
                    )
                }
            }
        }
        block {
            Section(SettingsPart.SHORT_VIDEOS.title, "In the installed apps, Block hides recognized short videos and closes their player. Decide lets bonk judge the moment.") {
                Panel(index = 0, count = 4) {
                    Text("Instagram Reels", style = MaterialTheme.typography.titleMedium)
                    Choices(ShortVideoRule.entries, settings.reels, { it.label }) { rule -> change { it.copy(reels = rule) } }
                }
                Panel(index = 1, count = 4) {
                    Text("YouTube Shorts", style = MaterialTheme.typography.titleMedium)
                    Choices(ShortVideoRule.entries, settings.shorts, { it.label }) { rule -> change { it.copy(shorts = rule) } }
                }
                GroupRow(
                    2, 4, title = "Hide sponsored Instagram posts (beta)",
                    detail = "Covers recognized ads in the installed app's feed",
                    checked = settings.instagramSponsored,
                    onChecked = { on -> change { it.copy(instagramSponsored = on) } },
                    trailing = { Switch(settings.instagramSponsored, null) },
                )
                GroupRow(
                    3, 4, title = "Hide sponsored YouTube cards",
                    detail = "Covers recognized cards and uses Skip ad when available",
                    checked = settings.youtubeSponsored,
                    onChecked = { on -> change { it.copy(youtubeSponsored = on) } },
                    trailing = { Switch(settings.youtubeSponsored, null) },
                )
            }
        }
        block {
            Section(SettingsPart.APPS.title) {
                GroupRow(
                    0, 1, onClick = { pickingApps = true }, title = "Watched apps",
                    detail = settings.watched.map(app.apps::label).sorted().joinToString(", ").ifEmpty { "None" },
                    trailing = { Glyph(R.drawable.ic_chevron_right, null) },
                )
            }
        }
        block {
            Section(SettingsPart.DAY.title) {
                Panel(index = 0, count = 3) {
                    var count by remember(settings.promptsPerDay) { mutableFloatStateOf(settings.promptsPerDay.toFloat()) }
                    val shown = count.roundToInt()
                    Text("Surprise questions", style = MaterialTheme.typography.titleMedium)
                    Text(if (shown == 0) "None" else if (shown == 1) "Once a day" else "$shown times a day", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(count, { count = it }, valueRange = 0f..8f, steps = 7, onValueChangeFinished = { change(reschedule = true) { it.copy(promptsPerDay = shown) } })
                }
                TimeRow(1, "Day starts", settings.wakeMinute) { minute -> change(reschedule = true) { it.copy(wakeMinute = minute) } }
                TimeRow(2, "Day ends", settings.sleepMinute) { minute -> change(reschedule = true) { it.copy(sleepMinute = minute) } }
            }
        }
        block {
            Section(SettingsPart.WIDGETS.title, "On your home screen, touch and hold an empty spot, then choose Widgets and find bonk.") {
                FilledTonalButton(
                    onClick = { context.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)) },
                    shapes = ButtonDefaults.shapes(),
                ) { Text("Go to home screen") }
                Widgets.all.forEachIndexed { index, widget ->
                    GroupRow(
                        index, Widgets.all.size, title = stringResource(widget.name), detail = stringResource(widget.description),
                    )
                }
            }
        }
        block { Section(SettingsPart.ACCESS.title) { AccessRows(access) } }
        block { DataSection() }
        block {
            Text(
                "Set in Google Sans, used under the SIL Open Font License.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }

    if (pickingApps) {
        var draft by remember { mutableStateOf(settings.watched) }
        AlertDialog(
            onDismissRequest = { pickingApps = false },
            title = { Text("Watched apps") },
            text = { WatchedApps(draft, scrolls = true) { draft = it } },
            confirmButton = {
                Button(onClick = { pickingApps = false; change { it.copy(watched = draft) } }, enabled = draft.isNotEmpty(), shapes = ButtonDefaults.shapes()) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { pickingApps = false }, shapes = ButtonDefaults.shapes()) { Text("Cancel") } },
        )
    }
}

@Composable
fun WatchedApps(watched: Set<String>, scrolls: Boolean = false, onChange: (Set<String>) -> Unit) {
    val app = LocalContext.current.bonk
    val installed by produceState<List<InstalledApp>?>(null) { value = withContext(Dispatchers.IO) { app.apps.launchable() } }
    val apps = installed ?: return
    val row: @Composable (Int) -> Unit = { index ->
        val item = apps[index]
        val on = item.id in watched
        GroupRow(
            index, apps.size, leading = { AppIcon(item.id) }, title = item.label, trailing = { Checkbox(on, null) },
            checked = on, onChecked = { onChange(if (it) watched + item.id else watched - item.id) },
        )
    }
    if (scrolls) {
        LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) { items(apps.size) { row(it) } }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) { apps.indices.forEach { row(it) } }
    }
}

@Composable
private fun <T> Choices(options: List<T>, selected: T, label: (T) -> String, onPick: (T) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        options.forEachIndexed { index, option ->
            ToggleButton(
                checked = option == selected,
                onCheckedChange = { onPick(option) },
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = ToggleButtonDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            ) { Text(label(option), maxLines = 1) }
        }
    }
}

@Composable
private fun TimeRow(index: Int, title: String, minute: Int, onPick: (Int) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).format(LocalTime.of(minute / 60, minute % 60))
    GroupRow(index, 3, onClick = { picking = true }, title = title, trailing = { Text(time, style = MaterialTheme.typography.titleMedium) })
    if (picking) {
        val state = rememberTimePickerState(minute / 60, minute % 60, DateFormat.is24HourFormat(LocalContext.current))
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text(title) },
            text = { TimePicker(state) },
            confirmButton = { Button(onClick = { picking = false; onPick(state.hour * 60 + state.minute) }, shapes = ButtonDefaults.shapes()) { Text("Save") } },
            dismissButton = { TextButton(onClick = { picking = false }, shapes = ButtonDefaults.shapes()) { Text("Cancel") } },
        )
    }
}

@Composable
private fun DataSection() {
    val context = LocalContext.current
    val app = context.bonk
    val scope = rememberCoroutineScope()
    var confirming by remember { mutableStateOf(false) }

    fun save(uri: Uri?, content: suspend () -> String) {
        if (uri == null) return
        scope.launch {
            val saved = runCatching {
                withContext(Dispatchers.IO) {
                    checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(content().toByteArray()) }
                }
            }.isSuccess
            Toast.makeText(context, if (saved) "Saved" else "Couldn't save the file", Toast.LENGTH_SHORT).show()
        }
    }

    val saveJson = rememberLauncherForActivityResult(CreateDocument("application/json")) { save(it, app.export::json) }
    val saveCsv = rememberLauncherForActivityResult(CreateDocument("text/csv")) { save(it, app.export::csv) }

    Section(SettingsPart.DATA.title, "It lives on this phone only.") {
        GroupRow(0, 3, onClick = { saveJson.launch("bonk.json") }, title = "Export everything", detail = "Answers, sessions and decisions, as JSON")
        GroupRow(1, 3, onClick = { saveCsv.launch("bonk-answers.csv") }, title = "Export answers", detail = "One row per answer, as CSV")
        GroupRow(2, 3, onClick = { confirming = true }, title = "Delete history", detail = "Answers, sessions and decisions. Keeps your questions and settings")
    }

    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text("Delete history?") },
            text = { Text("bonk forgets every answer, session and decision, and has to learn your habits again. This can't be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirming = false
                        app.scope.launch {
                            app.dao.deleteHistory()
                            app.notifier.show(null)
                            Widgets.refresh(app)
                        }
                    },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.onError),
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirming = false }, shapes = ButtonDefaults.shapes()) { Text("Cancel") } },
        )
    }
}
