package com.bonk.widget

import android.content.Context
import android.os.Build
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.unit.ColorProvider
import com.bonk.MainActivity
import com.bonk.R
import com.bonk.bonk
import com.bonk.data.Ask
import com.bonk.data.Look
import com.bonk.data.Moment
import com.bonk.data.QuestionType
import com.bonk.data.Usage
import com.bonk.data.formatDuration
import com.bonk.prompt.CheckIns
import com.bonk.ui.FallbackDark
import com.bonk.ui.FallbackLight
import com.bonk.ui.bonkColors
import java.time.format.TextStyle
import kotlin.math.abs

/** Exact sizes, so each widget lays itself out for the space it really has. */
abstract class BonkWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override val previewSizeMode = SizeMode.Responsive(setOf(DpSize(260.dp, 130.dp)))

    @Composable
    protected abstract fun Content(data: WidgetData)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Widgets.load(context.bonk)
        provideContent {
            val data by Widgets.data.collectAsState()
            data?.let { Themed(it.look) { Content(it) } }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) = provideContent {
        Themed(Look.PHONE) { Content(WidgetData.sample()) }
    }
}

/** Set when the user picked a look. Glance's own card color is a tint of the accent, which is never black. */
private val LocalCardColor = compositionLocalOf<ColorProvider?> { null }

@Composable
private fun Themed(look: Look, content: @Composable () -> Unit) {
    when {
        look != Look.PHONE -> {
            val colors = bonkColors(LocalContext.current, look, phoneIsDark = false)
            val card = ColorProvider(if (look == Look.AMOLED) colors.surface else colors.surfaceContainer)
            GlanceTheme(ColorProviders(colors)) { CompositionLocalProvider(LocalCardColor provides card, content = content) }
        }
        // The launcher works these out itself, so they follow the wallpaper without an update from bonk.
        Build.VERSION.SDK_INT >= 31 -> GlanceTheme(content = content)
        else -> GlanceTheme(ColorProviders(FallbackLight, FallbackDark), content)
    }
}

private val PAD = 16.dp

/** One launcher row is 70 to 100dp tall depending on the phone, and two are at least 140dp. */
private val ONE_ROW = 130.dp
private val ROW_PAD = 10.dp

// Time today

class TodayWidget : BonkWidget() {
    override val previewSizeMode = SizeMode.Responsive(setOf(DpSize(160.dp, 160.dp)))

    @Composable
    override fun Content(data: WidgetData) {
        val size = LocalSize.current
        val usage = data.usage
        when {
            usage == null -> Message("Turn on usage access", "to see your time here")
            size.height < ONE_ROW -> Card { TimePill(usage, size) }
            size.width < 200.dp -> TimeShape(usage, size)
            size.height < 230.dp -> Card { TimeAndChart(usage, DpSize(size.width - PAD * 2, size.height - PAD * 2)) }
            else -> Card {
                val inner = DpSize(size.width - PAD * 2, size.height - PAD * 2)
                val rows = ((inner.height - 150.dp) / 26.dp).toInt().coerceIn(1, maxOf(1, minOf(5, usage.today.apps?.size ?: 0)))
                TimeHeader(usage, inner.width)
                Spacer(GlanceModifier.height(12.dp))
                Chart(usage, DpSize(inner.width, inner.height - 88.dp - 26.dp * rows))
                Spacer(GlanceModifier.height(12.dp))
                AppRows(data, usage, inner.width, rows)
            }
        }
    }
}

@Composable
private fun TimePill(usage: Usage, size: DpSize) {
    val face = min(size.height - 20.dp, 44.dp)
    val chart = if (size.width >= 270.dp && size.height >= 64.dp) size.width * 0.42f else 0.dp
    val textWidth = size.width - face - PAD * 2 - 10.dp - chart
    Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        FaceImage(face, true, GlanceTheme.colors.primary, GlanceTheme.colors.onPrimary)
        Spacer(GlanceModifier.width(10.dp))
        Column {
            SansText(formatDuration(usage.today.millis), 22, GlanceTheme.colors.onSurface, textWidth, weight = 600)
            if (textWidth >= 80.dp && size.height >= 64.dp) SansText(comparison(usage), 12, GlanceTheme.colors.onSurfaceVariant, textWidth - 6.dp, maxLines = 2)
        }
        if (chart > 0.dp) {
            Spacer(GlanceModifier.defaultWeight())
            Chart(usage, DpSize(chart, size.height - ROW_PAD * 2))
        }
    }
}

@Composable
private fun TimeShape(usage: Usage, size: DpSize) {
    val side = min(size.width, size.height)
    val text = side * 0.66f
    Box(
        GlanceModifier.fillMaxSize().appWidgetBackground().clickable(open()),
        contentAlignment = Alignment.Center,
    ) {
        ShapeImage(MaterialShapes.Cookie12Sided, side, GlanceTheme.colors.primaryContainer)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            SansText(formatDuration(usage.today.millis), if (side > 140.dp) 30 else 24, GlanceTheme.colors.onPrimaryContainer, text, weight = 600)
            Spacer(GlanceModifier.height(2.dp))
            SansText(comparison(usage), 12, GlanceTheme.colors.onPrimaryContainer, text, maxLines = 2, centered = true)
        }
    }
}

@Composable
private fun TimeAndChart(usage: Usage, inner: DpSize) {
    val left = min(inner.width * 0.42f, 150.dp)
    Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Column(GlanceModifier.width(left)) {
            SansText("Today", 13, GlanceTheme.colors.onSurfaceVariant, left, weight = 500)
            SansText(formatDuration(usage.today.millis), 28, GlanceTheme.colors.onSurface, left, weight = 600)
            Spacer(GlanceModifier.height(4.dp))
            SansText(comparison(usage), 12, GlanceTheme.colors.onSurfaceVariant, left - 8.dp, maxLines = 2)
        }
        Chart(usage, DpSize(inner.width - left, inner.height))
    }
}

@Composable
private fun TimeHeader(usage: Usage, width: Dp) {
    SansText(formatDuration(usage.today.millis), 32, GlanceTheme.colors.onSurface, width, weight = 600)
    SansText(comparison(usage), 13, GlanceTheme.colors.onSurfaceVariant, width)
}

@Composable
private fun Chart(usage: Usage, size: DpSize) {
    val locale = LocalContext.current.resources.configuration.locales[0]
    val bars = usage.days.map { day ->
        Bar(day.day.dayOfWeek.getDisplayName(TextStyle.NARROW, locale), day.apps?.let { day.millis }, day == usage.today)
    }
    val spoken = usage.days.joinToString(", ") { day ->
        day.day.dayOfWeek.getDisplayName(TextStyle.FULL, locale) + " " + if (day.apps == null) "no data" else formatDuration(day.millis)
    }
    BarsImage(bars, size, spoken, GlanceTheme.colors.primary, GlanceTheme.colors.secondaryContainer, GlanceTheme.colors.onSurfaceVariant)
}

@Composable
private fun AppRows(data: WidgetData, usage: Usage, width: Dp, rows: Int) {
    val apps = usage.today.apps.orEmpty().entries.sortedByDescending { it.value.millis }.take(rows)
    if (apps.isEmpty()) return SansText("None of your watched apps yet today", 13, GlanceTheme.colors.onSurfaceVariant, width)
    apps.forEach { (app, use) ->
        Row(GlanceModifier.fillMaxWidth().height(26.dp), verticalAlignment = Alignment.CenterVertically) {
            SansText(data.appNames[app] ?: app, 14, GlanceTheme.colors.onSurface, width * 0.45f, weight = 500)
            Spacer(GlanceModifier.defaultWeight())
            val opens = if (use.opens == 1) "1 open" else "${use.opens} opens"
            SansText("${formatDuration(use.millis)}, $opens", 13, GlanceTheme.colors.onSurfaceVariant, width * 0.5f)
        }
    }
}

fun comparison(usage: Usage): String {
    val usual = usage.usualByNow ?: return "in watched apps"
    val gap = usage.today.millis - usual
    return when {
        abs(gap) < 2 * 60_000 -> "about usual by now"
        gap < 0 -> "${formatDuration(-gap)} less than usual"
        else -> "${formatDuration(gap)} more than usual"
    }
}

// Check-in

class QuestionWidget : BonkWidget() {
    @Composable
    override fun Content(data: WidgetData) {
        val size = LocalSize.current
        val ask = data.ask
        when {
            size.height < ONE_ROW -> Card(if (ask != null) openAsk(ask) else checkInNow(data)) {
                if (ask != null && ask.options.isNotEmpty() && size.width >= 200.dp && size.height >= 84.dp) QuestionRow(ask, size) else QuestionPill(data, size)
            }
            size.width < 200.dp -> QuestionShape(data, size)
            else -> Card(if (ask != null) openAsk(ask) else open()) {
                QuestionBody(data, DpSize(size.width - PAD * 2, size.height - PAD * 2))
            }
        }
    }
}

@Composable
private fun QuestionPill(data: WidgetData, size: DpSize) {
    val face = min(size.height - 20.dp, 44.dp)
    val width = size.width - face - PAD * 2 - 10.dp
    Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        FaceImage(face, data.awake, GlanceTheme.colors.primary, GlanceTheme.colors.onPrimary)
        Spacer(GlanceModifier.width(10.dp))
        SansText(data.ask?.question?.text ?: idleAction(data), 14, GlanceTheme.colors.onSurface, width, weight = 600, maxLines = if (size.height > 76.dp) 3 else 2)
    }
}

/** One row tall, but still answerable. */
@Composable
private fun QuestionRow(ask: Ask, size: DpSize) {
    val width = size.width - PAD * 2
    Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        SansText(ask.about?.let { "$it. ${ask.question.text}" } ?: ask.question.text, 15, GlanceTheme.colors.onSurface, width, weight = 600)
        Spacer(GlanceModifier.height(6.dp))
        Answers(ask, width, lines = 1)
    }
}

@Composable
private fun QuestionShape(data: WidgetData, size: DpSize) {
    val side = min(size.width, size.height)
    val ask = data.ask
    val fill = if (ask != null) GlanceTheme.colors.tertiaryContainer else GlanceTheme.colors.secondaryContainer
    val ink = if (ask != null) GlanceTheme.colors.onTertiaryContainer else GlanceTheme.colors.onSecondaryContainer
    Box(
        GlanceModifier.fillMaxSize().appWidgetBackground().clickable(if (ask != null) openAsk(ask) else checkInNow(data)),
        contentAlignment = Alignment.Center,
    ) {
        ShapeImage(MaterialShapes.Cookie7Sided, side, fill)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            SansText(ask?.question?.text ?: idleAction(data), 16, ink, side * 0.68f, weight = 600, maxLines = 3, centered = true)
            Spacer(GlanceModifier.height(4.dp))
            SansText(if (ask != null) "Tap to answer" else progress(data), 12, ink, side * 0.6f)
        }
    }
}

/** The question with answers you can tap, as many as fit. */
@Composable
private fun QuestionBody(data: WidgetData, inner: DpSize) {
    val ask = data.ask
    Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        if (ask == null) {
            SansText(if (data.awake) "Nothing to answer right now" else "bonk is asleep", 18, GlanceTheme.colors.onSurface, inner.width, weight = 600)
            Spacer(GlanceModifier.height(2.dp))
            SansText(progress(data), 13, GlanceTheme.colors.onSurfaceVariant, inner.width)
            Spacer(GlanceModifier.height(12.dp))
            Chip(idleAction(data), checkInNow(data), inner.width)
            return@Column
        }
        SansText(ask.about ?: "Question ${ask.index + 1} of ${ask.total}", 12, GlanceTheme.colors.onSurfaceVariant, inner.width, weight = 500)
        Spacer(GlanceModifier.height(2.dp))
        SansText(ask.question.text, 18, GlanceTheme.colors.onSurface, inner.width, weight = 600, maxLines = if (inner.height > 130.dp) 2 else 1)
        Spacer(GlanceModifier.height(12.dp))
        if (ask.options.isEmpty()) {
            Chip("Write an answer", openAsk(ask), inner.width)
        } else {
            val lines = ((inner.height - 56.dp) / 48.dp).toInt().coerceIn(1, 3)
            Answers(ask, inner.width, lines)
        }
    }
}

@Composable
private fun Answers(ask: Ask, width: Dp, lines: Int) {
    val context = LocalContext.current
    val rows = mutableListOf(mutableListOf<String>())
    var used = 0.dp
    for (option in ask.options) {
        val need = chipWidth(context, option)
        if (used + need > width && rows.last().isNotEmpty()) {
            if (rows.size == lines) break
            rows += mutableListOf<String>()
            used = 0.dp
        }
        rows.last() += option
        used += need + 8.dp
    }
    rows.forEachIndexed { index, options ->
        if (index > 0) Spacer(GlanceModifier.height(8.dp))
        Row {
            options.forEachIndexed { position, option ->
                if (position > 0) Spacer(GlanceModifier.width(8.dp))
                Chip(option, answer(ask, option), width, label = spoken(ask, option))
            }
        }
    }
}

private fun spoken(ask: Ask, option: String) = if (ask.question.type == QuestionType.SCALE) "$option out of 5" else option

private fun idleAction(data: WidgetData) = if (data.awake) "Check in now" else "I'm awake"

private fun progress(data: WidgetData) =
    if (data.checkInsPlanned == 0) "${data.checkInsToday} check-ins today" else "${data.checkInsToday} of ${data.checkInsPlanned} check-ins today"

// Everything

class BoardWidget : BonkWidget() {
    override val previewSizeMode = SizeMode.Responsive(setOf(DpSize(300.dp, 320.dp)))

    @Composable
    override fun Content(data: WidgetData) {
        val size = LocalSize.current
        val inner = DpSize(size.width - PAD * 2, size.height - PAD * 2)
        val usage = data.usage
        val questionHeight = 124.dp
        val spare = inner.height - questionHeight
        Card(open()) {
            if (usage == null) {
                SansText("Turn on usage access to see your time", 15, GlanceTheme.colors.onSurface, inner.width, weight = 600, maxLines = 2)
            } else if (spare > 120.dp) {
                TimeHeader(usage, inner.width)
                Spacer(GlanceModifier.height(8.dp))
                val rows = ((spare - 170.dp) / 26.dp).toInt().coerceIn(0, minOf(3, usage.today.apps?.size ?: 0))
                Chart(usage, DpSize(inner.width, spare - 102.dp - 26.dp * rows))
                if (rows > 0) AppRows(data, usage, inner.width, rows)
                Spacer(GlanceModifier.height(6.dp))
                SansText(data.plan, 13, GlanceTheme.colors.onSurfaceVariant, inner.width)
            } else {
                TimeHeader(usage, inner.width)
            }
            Spacer(GlanceModifier.defaultWeight())
            Box(
                GlanceModifier.fillMaxWidth().height(questionHeight)
                    .background(ImageProvider(R.drawable.widget_panel), colorFilter = ColorFilter.tint(GlanceTheme.colors.surfaceVariant))
                    .clickable(data.ask?.let { openAsk(it) } ?: checkInNow(data))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) { QuestionBody(data, DpSize(inner.width - 28.dp, questionHeight - 20.dp)) }
        }
    }
}

// Awake switch

class AwakeWidget : BonkWidget() {
    override val previewSizeMode = SizeMode.Responsive(setOf(DpSize(150.dp, 70.dp)))

    @Composable
    override fun Content(data: WidgetData) {
        val size = LocalSize.current
        val toggle = if (data.setupDone) actionRunCallback<ToggleAwake>() else open()
        val label = if (data.awake) "Awake. Tap when you go to sleep" else "Asleep. Tap when you wake up"
        val color = if (data.awake) GlanceTheme.colors.primary else GlanceTheme.colors.secondaryContainer
        val ink = if (data.awake) GlanceTheme.colors.onPrimary else GlanceTheme.colors.onSecondaryContainer
        if (size.width < 120.dp) {
            Box(
                GlanceModifier.fillMaxSize().appWidgetBackground().clickable(toggle).semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) { FaceImage(min(size.width, size.height), data.awake, color, ink) }
        } else {
            Card(toggle, label) {
                val face = min(size.height - 20.dp, 56.dp)
                Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    FaceImage(face, data.awake, color, ink)
                    Spacer(GlanceModifier.width(12.dp))
                    Column {
                        val width = size.width - face - PAD * 2 - 12.dp
                        SansText(if (data.awake) "Awake" else "Asleep", 18, GlanceTheme.colors.onSurface, width, weight = 600, spoken = false)
                        if (size.width > 170.dp) {
                            SansText(if (data.awake) "Tap at bedtime" else "Tap when you wake", 12, GlanceTheme.colors.onSurfaceVariant, width, spoken = false)
                        }
                    }
                }
            }
        }
    }
}

// Shared pieces

@Composable
private fun Card(onClick: Action = open(), label: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val base = GlanceModifier.fillMaxSize().appWidgetBackground()
        .background(ImageProvider(R.drawable.widget_card), colorFilter = ColorFilter.tint(LocalCardColor.current ?: GlanceTheme.colors.widgetBackground))
        .clickable(onClick)
        .padding(horizontal = PAD, vertical = if (LocalSize.current.height < ONE_ROW) ROW_PAD else PAD)
    Column(if (label != null) base.semantics { contentDescription = label } else base) { content() }
}

@Composable
private fun Message(title: String, detail: String) = Card {
    val width = LocalSize.current.width - PAD * 2
    Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        SansText(title, 15, GlanceTheme.colors.onSurface, width, weight = 600, maxLines = 2)
        if (LocalSize.current.height > 70.dp) SansText(detail, 13, GlanceTheme.colors.onSurfaceVariant, width, maxLines = 2)
    }
}

private fun chipWidth(context: Context, text: String): Dp = textWidth(context, text, 14, 600) + 32.dp

@Composable
private fun Chip(text: String, onClick: Action, maxWidth: Dp, label: String = text) {
    val color: ColorProvider = GlanceTheme.colors.primary
    Box(
        GlanceModifier.height(40.dp)
            .background(ImageProvider(R.drawable.widget_pill), colorFilter = ColorFilter.tint(color))
            .clickable(onClick)
            .semantics { contentDescription = label }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { SansText(text, 14, GlanceTheme.colors.onPrimary, maxWidth - 32.dp, weight = 600, spoken = false) }
}

// Actions

@Composable
private fun open(): Action = actionStartActivity(MainActivity.intent(LocalContext.current))

@Composable
private fun openAsk(ask: Ask): Action = actionStartActivity(MainActivity.checkInIntent(LocalContext.current, ask.checkIn.id))

@Composable
private fun checkInNow(data: WidgetData): Action =
    if (data.awake) actionStartActivity(MainActivity.newCheckInIntent(LocalContext.current)) else actionRunCallback<ToggleAwake>()

private val CHECK_IN = ActionParameters.Key<Long>("checkIn")
private val QUESTION = ActionParameters.Key<Long>("question")
private val VALUE = ActionParameters.Key<String>("value")

private fun answer(ask: Ask, value: String): Action = actionRunCallback<AnswerAction>(
    actionParametersOf(CHECK_IN to ask.checkIn.id, QUESTION to ask.question.id, VALUE to value),
)

class AnswerAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        CheckIns.answer(context.bonk, parameters[CHECK_IN] ?: return, parameters[QUESTION] ?: return, parameters[VALUE] ?: return)
    }
}

class ToggleAwake : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        CheckIns.setAwake(context.bonk, !context.bonk.prefs.now.awake)
        Widgets.refresh(context)
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = TodayWidget() }
class QuestionWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = QuestionWidget() }
class BoardWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = BoardWidget() }
class AwakeWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = AwakeWidget() }
