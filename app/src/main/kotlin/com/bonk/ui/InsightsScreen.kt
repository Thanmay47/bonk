package com.bonk.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bonk.BonkApp
import com.bonk.bonk
import com.bonk.data.Answer
import com.bonk.data.CheckIn
import com.bonk.data.Moment
import com.bonk.data.Question
import com.bonk.data.QuestionType
import com.bonk.data.Repo
import com.bonk.data.Session
import com.bonk.data.Usage
import com.bonk.data.formatDuration
import com.bonk.engine.DayPart
import com.bonk.engine.History
import com.bonk.engine.Insights
import com.bonk.engine.Reason
import com.bonk.engine.Risk
import com.bonk.engine.StepInPolicy
import com.bonk.engine.StepInResult
import java.time.format.TextStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

/** Everything this screen works out from the last 30 days, ready to draw. */
private class Findings(
    val reasons: List<Pair<Reason, Int>>,
    val apps: List<Pair<String, String>>,
    val risks: Map<Pair<String, DayPart>, Risk>,
    val stepIns: List<StepInResult>,
    val prompts: Int,
    val promptsThatLed: Int,
    /** Answers by who started the check-in, then by question. */
    val answers: Map<Boolean, List<Pair<Question, List<String>>>>,
)

private fun findings(
    app: BonkApp, history: History, sessions: List<Session>, checkIns: List<CheckIn>, answers: List<Answer>, questions: List<Question>,
): Findings {
    val apps = history.sessions.map { it.app }.distinct().map { it to app.apps.label(it) }.sortedBy { it.second }
    val policy = StepInPolicy()
    val prompts = checkIns.filter { it.moment == Moment.RANDOM && !it.manual }
    val manual = checkIns.associate { it.id to it.manual }
    val given = answers.filter { it.checkInId in manual && it.value != Repo.SKIPPED }.groupBy { manual[it.checkInId] == true }
    return Findings(
        reasons = sessions.mapNotNull { it.reason }.groupingBy { it }.eachCount().toList().sortedByDescending { it.second },
        apps = apps,
        risks = apps.flatMap { (id, _) -> DayPart.entries.map { part -> (id to part) to policy.risk(id, part, history) } }.toMap(),
        stepIns = Insights.stepInResults(history),
        prompts = prompts.size,
        promptsThatLed = Insights.promptsThatLedToScrolling(prompts.map { it.at }, sessions.map { it.startedAt }),
        answers = given.mapValues { (_, list) ->
            val byQuestion = list.groupBy({ it.questionId }, { it.value })
            questions.mapNotNull { question -> byQuestion[question.id]?.let { question to it } }
        },
    )
}

@Composable
private fun rememberFindings(): Findings? {
    val app = LocalContext.current.bonk
    val found by remember {
        val since = System.currentTimeMillis() - Repo.REMEMBER_MS
        val dao = app.dao
        combine(dao.sessions(since), dao.decisions(since), dao.checkIns(since), dao.answers(since), dao.questions()) { sessions, _, checkIns, answers, questions ->
            findings(app, app.repo.history(), sessions, checkIns, answers, questions)
        }.flowOn(Dispatchers.Default)
    }.collectAsStateWithLifecycle(null)
    return found
}

@Composable
fun InsightsScreen(usage: Usage?) {
    val findings = rememberFindings()
    var manual by rememberSaveable { mutableStateOf(false) }

    BonkScreen(title = "Insights") {
        block { TimeSection(usage) }
        val found = findings ?: return@BonkScreen

        block {
            Section("Why you open them", "What you said when bonk asked, over 30 days.") {
                Panel {
                    if (found.reasons.isEmpty()) Empty("bonk asks this when you start scrolling fast.")
                    found.reasons.forEach { (reason, count) -> RankedBar(reason.label, "$count", count / found.reasons.first().second.toFloat()) }
                }
            }
        }

        block {
            Section("When it goes wrong", "Sessions you didn't want, out of the ones you rated. This decides when bonk steps in.") {
                Panel {
                    if (found.apps.isEmpty()) Empty("Shows up after you answer a few questions about your sessions.")
                    else RiskGrid(found.apps) { id, part -> found.risks.getValue(id to part) }
                }
            }
        }

        block {
            Section("What works on you", "How often you left soon after. This decides how bonk steps in.") {
                Panel {
                    if (found.stepIns.isEmpty()) Empty("Shows up once bonk has stepped in a few times.")
                    found.stepIns.forEach { result ->
                        val share = result.left / result.total.toFloat()
                        RankedBar(result.kind.label, "${(share * 100).toInt()}%", share, "${result.kind.label}, worked ${result.left} of ${result.total} times")
                    }
                }
            }
        }

        if (found.prompts >= 5) block {
            Section("Are the questions helping?") {
                Panel {
                    Text("${found.promptsThatLed} of ${found.prompts} surprise questions were followed by opening a watched app within five minutes.", style = MaterialTheme.typography.bodyLarge)
                    if (found.promptsThatLed * 4 > found.prompts) {
                        Text("That's a lot. Fewer questions a day, or answering from the notification, may help.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        block {
            Section("Your answers", "Surprise questions show an ordinary moment. Ones you start yourself lean toward moments you noticed.") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!manual, { manual = false }, { Text("When bonk asked") })
                    FilterChip(manual, { manual = true }, { Text("When you checked in") })
                }
                Spacer(Modifier.height(4.dp))
                val shown = found.answers[manual].orEmpty()
                if (shown.isEmpty()) Panel { Empty("No answers yet.") }
                shown.forEachIndexed { index, (question, values) -> AnswerPanel(index, shown.size, question, values) }
            }
        }
    }
}

@Composable
private fun AnswerPanel(index: Int, count: Int, question: Question, values: List<String>) = Panel(index = index, count = count) {
    Text(question.text, style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(8.dp))
    when (question.type) {
        QuestionType.NOTE -> values.take(3).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2) }
        QuestionType.NUMBER -> {
            val numbers = remember(values) { values.mapNotNull { it.toDoubleOrNull() } }
            if (numbers.isNotEmpty()) Text("Average ${"%.1f".format(numbers.average())} from ${numbers.size} answers", style = MaterialTheme.typography.bodyLarge)
        }
        QuestionType.SCALE -> {
            val counts = remember(values) { values.groupingBy { it }.eachCount() }
            val top = counts.values.max()
            (5 downTo 1).forEach { step -> (counts["$step"] ?: 0).let { RankedBar("$step", "$it", it / top.toFloat()) } }
        }
        else -> {
            val ranked = remember(values) { Insights.ranked(values) }
            ranked.take(6).forEach { (value, number) -> RankedBar(value, "$number", number / ranked.first().second.toFloat()) }
        }
    }
}

@Composable
private fun TimeSection(usage: Usage?) = Section("Time in watched apps") {
    Panel {
        if (usage == null) return@Panel Empty("Turn on usage access in Settings to see this.")
        var selected by remember { mutableIntStateOf(usage.days.lastIndex) }
        val day = usage.days[selected]
        val name = if (day == usage.today) "Today" else day.day.dayOfWeek.getDisplayName(TextStyle.FULL, LocalConfiguration.current.locales[0])
        Text(name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(if (day.apps == null) "No data" else formatDuration(day.millis), style = MaterialTheme.typography.displaySmall)
        val opens = day.apps?.values?.sumOf { it.opens } ?: 0
        Text(if (opens == 1) "Opened once" else "Opened $opens times", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        DayColumns(usage.days, selected) { selected = it }
    }
}

@Composable
private fun Empty(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
