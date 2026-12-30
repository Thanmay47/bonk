package com.bonk.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bonk.data.DayUse
import com.bonk.data.formatDuration
import com.bonk.engine.DayPart
import com.bonk.engine.Risk
import java.time.format.TextStyle

/** Time per day. Tap a column to see that day. */
@Composable
fun DayColumns(days: List<DayUse>, selected: Int, onSelect: (Int) -> Unit) {
    val top = days.maxOf { it.millis }.coerceAtLeast(1)
    val locale = LocalConfiguration.current.locales[0]
    Row(Modifier.fillMaxWidth().height(172.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        days.forEachIndexed { index, day ->
            val name = day.day.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
            Column(
                Modifier.weight(1f).fillMaxHeight()
                    .clickable(remember { MutableInteractionSource() }, indication = null) { onSelect(index) }
                    .semantics {
                        contentDescription = "$name, " + if (day.apps == null) "no data" else formatDuration(day.millis)
                        this.selected = index == selected
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.BottomCenter) {
                    if (day.apps == null) {
                        Box(Modifier.padding(bottom = 2.dp).size(5.dp).background(MaterialTheme.colorScheme.outlineVariant, CircleShape))
                    } else {
                        Box(
                            Modifier.width(24.dp).fillMaxHeight((day.millis / top.toFloat()).coerceAtLeast(0.015f))
                                .background(
                                    if (index == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                                    RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
                                ),
                        )
                    }
                }
                Text(
                    day.day.dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (index == selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp).clearAndSetSemantics {},
                )
            }
        }
    }
}

/** A name, a bar and one number. */
@Composable
fun RankedBar(label: String, value: String, fraction: Float, spoken: String = "$label, $value") {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 36.dp).clearAndSetSemantics { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(112.dp), maxLines = 2)
        Box(Modifier.weight(1f).height(16.dp)) {
            if (fraction > 0) Box(
                Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0.01f, 1f))
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp)),
            )
        }
        Text(value, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End, modifier = Modifier.widthIn(min = 44.dp))
    }
}

/** How often each app and time of day turned out unwanted. Darker is worse, and every cell says its count. */
@Composable
fun RiskGrid(apps: List<Pair<String, String>>, risk: (app: String, part: DayPart) -> Risk) {
    val low = MaterialTheme.colorScheme.surfaceContainerHighest
    val high = MaterialTheme.colorScheme.primary
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.width(76.dp))
            DayPart.entries.forEach {
                Text(it.label, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
            }
        }
        apps.forEach { (app, name) ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(name, Modifier.width(76.dp).clearAndSetSemantics {}, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                DayPart.entries.forEach { part ->
                    val cell = risk(app, part)
                    val share = if (cell.rated == 0) 0f else cell.unwanted / cell.rated.toFloat()
                    Box(
                        Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (cell.rated == 0) MaterialTheme.colorScheme.surfaceContainerLow else lerp(low, high, share))
                            .clearAndSetSemantics {
                                contentDescription = "$name, ${part.label}: " +
                                    if (cell.rated == 0) "no answers yet" else "${cell.unwanted} of ${cell.rated} unwanted"
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (cell.rated > 0) {
                            Text(
                                "${cell.unwanted}/${cell.rated}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (share > 0.5f) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}
