package com.bonk.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bonk.data.Look

/** The parts of the Settings screen, in the order they appear there. */
enum class SettingsPart(val title: String) {
    STEPPING_IN("Stepping in"),
    MOVES("What bonk may do"),
    SHORT_VIDEOS("Short videos"),
    APPS("Apps"),
    DAY("Your day"),
    WIDGETS("Widgets"),
    ACCESS("Access"),
    DATA("Your data"),
}

/** The menu behind the button at the top of Settings. */
@Composable
fun SettingsMenu(drawer: DrawerState, look: Look, onLook: (Look) -> Unit, onJump: (SettingsPart) -> Unit) {
    ModalDrawerSheet(drawer, drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            Heading("Appearance")
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Look.entries.forEachIndexed { index, item -> LookRow(index, item, item == look) { onLook(item) } }
            }
            Heading("Go to", Modifier.padding(top = 24.dp))
            SettingsPart.entries.forEach { part ->
                NavigationDrawerItem(label = { Text(part.title, style = MaterialTheme.typography.titleSmall) }, selected = false, onClick = { onJump(part) })
            }
        }
    }
}

@Composable
private fun Heading(text: String, modifier: Modifier = Modifier) = Text(
    text, modifier.padding(start = 4.dp, bottom = 8.dp).semantics { heading() },
    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
)

@Composable
private fun LookRow(index: Int, look: Look, selected: Boolean, onClick: () -> Unit) {
    Surface(
        selected, onClick, Modifier.semantics { role = Role.RadioButton }, shape = groupShape(index, Look.entries.size),
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Swatch(look)
            Column(Modifier.weight(1f)) {
                Text(look.label, style = MaterialTheme.typography.titleMedium)
                look.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            RadioButton(selected, null)
        }
    }
}

/** A dot in that look's background color, with its accent inside. */
@Composable
private fun Swatch(look: Look) {
    val context = LocalContext.current
    val phoneIsDark = isSystemInDarkTheme()
    val colors = remember(look, phoneIsDark) { bonkColors(context, look, phoneIsDark) }
    val edge = MaterialTheme.colorScheme.outline
    Canvas(Modifier.size(28.dp)) {
        drawCircle(colors.surface)
        drawCircle(edge, style = Stroke(1.dp.toPx()))
        drawCircle(colors.primary, radius = size.width * 0.22f)
    }
}
