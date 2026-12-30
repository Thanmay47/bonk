package com.bonk.widget

import android.content.Context
import android.os.Build
import androidx.annotation.StringRes
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.updateAll
import com.bonk.BonkApp
import com.bonk.R
import com.bonk.bonk
import com.bonk.data.Apps
import com.bonk.data.Ask
import com.bonk.data.CheckIn
import com.bonk.data.DayUse
import com.bonk.data.Look
import com.bonk.data.Moment
import com.bonk.data.Question
import com.bonk.data.QuestionType
import com.bonk.data.Usage
import com.bonk.data.startOfToday
import com.bonk.engine.AppUse
import com.bonk.engine.Insights
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class WidgetData(
    val usage: Usage?,
    val appNames: Map<String, String>,
    val ask: Ask?,
    val checkInsToday: Int,
    val checkInsPlanned: Int,
    val plan: String,
    val awake: Boolean,
    val setupDone: Boolean,
    val look: Look = Look.PHONE,
) {
    companion object {
        /** Shown in the widget picker. */
        fun sample(): WidgetData {
            val minutes = listOf(74L, 96, 58, 110, 81, 67, 42)
            val days = minutes.mapIndexed { index, total ->
                DayUse(
                    LocalDate.now().minusDays(6L - index),
                    mapOf(
                        Apps.INSTAGRAM to AppUse(total * 36_000, 9),
                        Apps.YOUTUBE to AppUse(total * 24_000, 4),
                    ),
                )
            }
            val question = Question(1, "How are you feeling?", QuestionType.CHOICE, Moment.RANDOM)
            return WidgetData(
                usage = Usage(days, 56 * 60_000L),
                appNames = mapOf(Apps.INSTAGRAM to "Instagram", Apps.YOUTUBE to "YouTube"),
                ask = Ask(CheckIn(1, 0, Moment.RANDOM), question, listOf("Low", "Okay", "Good"), 0, 3, null),
                checkInsToday = 2,
                checkInsPlanned = 4,
                plan = "Watching evening Instagram most closely",
                awake = true,
                setupDone = true,
            )
        }
    }
}

object Widgets {
    private val state = MutableStateFlow<WidgetData?>(null)

    /** Widgets read this while composing, because a live widget session never reloads its own data. */
    val data: StateFlow<WidgetData?> = state

    class Entry(
        @param:StringRes val name: Int,
        @param:StringRes val description: Int,
        val widget: GlanceAppWidget,
        val receiver: Class<out GlanceAppWidgetReceiver>,
    ) {
        suspend fun pin(context: Context) = GlanceAppWidgetManager(context).requestPinGlanceAppWidget(receiver)
    }

    val all: List<Entry> = listOf(
        Entry(R.string.widget_today, R.string.widget_today_description, TodayWidget(), TodayWidgetReceiver::class.java),
        Entry(R.string.widget_question, R.string.widget_question_description, QuestionWidget(), QuestionWidgetReceiver::class.java),
        Entry(R.string.widget_board, R.string.widget_board_description, BoardWidget(), BoardWidgetReceiver::class.java),
        Entry(R.string.widget_awake, R.string.widget_awake_description, AwakeWidget(), AwakeWidgetReceiver::class.java),
    )

    /** Gives the widget picker real previews. Older phones show the app icon instead. */
    suspend fun publishPreviews(context: Context) {
        if (Build.VERSION.SDK_INT < 35) return
        val manager = GlanceAppWidgetManager(context)
        val prefs = context.bonk.prefs
        for (entry in all) {
            if (entry.receiver.simpleName in prefs.previewsDone) continue
            // The system limits how often this may run. Whatever it turns down waits for the next start.
            val result = runCatching { manager.setWidgetPreviews(entry.receiver.kotlin) }.getOrNull()
            if (result == GlanceAppWidgetManager.SET_WIDGET_PREVIEWS_RESULT_SUCCESS) prefs.previewsDone += entry.receiver.simpleName
        }
    }

    suspend fun refresh(context: Context) {
        val manager = GlanceAppWidgetManager(context)
        val placed = all.map { it.widget }.filter { manager.getGlanceIds(it.javaClass).isNotEmpty() }
        if (placed.isEmpty()) return
        load(context.bonk)
        placed.forEach { it.updateAll(context) }
    }

    suspend fun load(app: BonkApp) {
        val settings = app.prefs.now
        val usage = app.usage.read(settings.watched)
        state.value = WidgetData(
            usage = usage,
            appNames = settings.watched.associateWith(app.apps::label),
            ask = app.repo.waitingAsk(),
            checkInsToday = app.dao.answeredCount(Moment.RANDOM, startOfToday()),
            checkInsPlanned = settings.promptsPerDay,
            plan = plan(app),
            awake = settings.awake,
            setupDone = settings.setupDone,
            look = settings.look,
        )
    }

    /** One line on what bonk is doing and why. The Today screen shows the same line. */
    suspend fun plan(app: BonkApp): String {
        val settings = app.prefs.now
        if (!settings.stepInOn) return "Only watching. Stepping in is off"
        if (settings.learning()) {
            val daysLeft = ((settings.learningUntil - System.currentTimeMillis()) / 86_400_000L + 1).toInt()
            return if (daysLeft == 1) "Learning your habits for one more day" else "Learning your habits for $daysLeft more days"
        }
        val spot = Insights.riskiest(app.repo.history()) ?: return "No risky times found yet"
        return "Watching ${spot.part.label.lowercase()} ${app.apps.label(spot.app)} most closely"
    }
}
