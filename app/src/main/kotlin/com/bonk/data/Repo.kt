package com.bonk.data

import com.bonk.engine.DayPart
import com.bonk.engine.History
import com.bonk.engine.PastStepIn
import com.bonk.engine.RatedSession
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The next unanswered question in a check-in. */
data class Ask(
    val checkIn: CheckIn,
    val question: Question,
    /** Answers to offer, best first. Empty when the answer has to be typed. */
    val options: List<String>,
    val index: Int,
    val total: Int,
    /** Extra words for questions about a session, such as "14 min on Instagram". */
    val about: String?,
)

class Repo(private val dao: BonkDao, private val apps: Apps) {
    private val seeding = Mutex()

    suspend fun seedQuestions() = seeding.withLock {
        if (dao.questionCount() == 0) dao.insertQuestions(DEFAULT_QUESTIONS)
    }

    // Check-ins

    /** Starts a check-in, replacing any that is still waiting. Null when it has no questions to ask. */
    suspend fun startCheckIn(moment: Moment, manual: Boolean = false, sessionId: Long? = null): CheckIn? {
        seedQuestions()
        if (dao.questionsFor(moment).isEmpty()) return null
        val now = System.currentTimeMillis()
        val checkIn = CheckIn(at = now, moment = moment, manual = manual, sessionId = sessionId)
        val id = dao.insertCheckIn(checkIn)
        dao.closeOthers(except = id, at = now)
        return checkIn.copy(id = id)
    }

    suspend fun waitingAsk(): Ask? =
        dao.openCheckIn(System.currentTimeMillis() - CHECK_IN_LASTS_MS)?.let { ask(it) }

    suspend fun ask(checkInId: Long): Ask? = dao.checkIn(checkInId)?.takeIf { it.closedAt == null }?.let { ask(it) }

    private suspend fun ask(checkIn: CheckIn): Ask? {
        val questions = dao.questionsFor(checkIn.moment)
        val answered = dao.answersTo(checkIn.id).map { it.questionId }.toSet()
        val index = questions.indexOfFirst { it.id !in answered }
        if (index < 0) return null
        val question = questions[index]
        return Ask(checkIn, question, options(question), index, questions.size, checkIn.sessionId?.let { about(it) })
    }

    /** Saves an answer and returns the next question, or null when the check-in is done. */
    suspend fun answer(checkInId: Long, questionId: Long, value: String): Ask? {
        val checkIn = dao.checkIn(checkInId)?.takeIf { it.closedAt == null } ?: return null
        val question = dao.questionsFor(checkIn.moment).find { it.id == questionId } ?: return ask(checkIn)
        // A second tap on an old notification or widget must not add a second answer.
        if (dao.answersTo(checkInId).none { it.questionId == questionId }) {
            dao.insertAnswer(Answer(checkInId = checkInId, questionId = questionId, question = question.text, value = value, at = System.currentTimeMillis()))
            if (question.role == Question.ROLE_WORTH_IT && checkIn.sessionId != null && value != SKIPPED) {
                dao.setWorthIt(checkIn.sessionId, value == YES)
            }
        }
        return ask(checkIn) ?: run {
            dao.closeCheckIn(checkInId, System.currentTimeMillis())
            null
        }
    }

    suspend fun dismiss(checkInId: Long) {
        if (dao.answersTo(checkInId).isEmpty() && dao.checkIn(checkInId)?.manual == true) dao.deleteCheckIn(checkInId)
        else dao.closeCheckIn(checkInId, System.currentTimeMillis())
    }

    private suspend fun options(question: Question): List<String> = when (question.type) {
        QuestionType.CHOICE -> question.optionList
        QuestionType.YES_NO -> listOf(YES, NO)
        QuestionType.SCALE -> (1..5).map { it.toString() }
        QuestionType.SEVERAL -> {
            val used = dao.recentValues(question.id).flatMap { it.lines() }.filter { it.isNotBlank() && it != SKIPPED }
                .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
            (used + question.optionList).distinct()
        }
        QuestionType.NUMBER, QuestionType.NOTE -> emptyList()
    }

    private suspend fun about(sessionId: Long): String? {
        val session = dao.session(sessionId) ?: return null
        val end = session.endedAt ?: return apps.label(session.app)
        return "${formatDuration(end - session.startedAt)} on ${apps.label(session.app)}"
    }

    // What the policy learns from

    suspend fun history(): History = withContext(Dispatchers.Default) {
        val since = System.currentTimeMillis() - REMEMBER_MS
        History(
            sessions = dao.ratedSessions(since).mapNotNull { session ->
                val unwanted = session.worthIt?.not() ?: session.reason?.unwanted ?: return@mapNotNull null
                RatedSession(session.app, partOf(session.startedAt), unwanted)
            },
            stepIns = dao.finishedStepIns(since).mapNotNull { log ->
                PastStepIn(log.app, partOf(log.at), log.kind ?: return@mapNotNull null, log.leftSoon ?: return@mapNotNull null)
            },
        )
    }

    /** What the user said this morning they wanted the day to go to. */
    suspend fun todaysIntent(): String? =
        dao.latestAnswer(Question.ROLE_INTENT, startOfToday())?.takeIf { it.isNotBlank() && it != SKIPPED }

    companion object {
        const val YES = "Yes"
        const val NO = "No"
        const val SKIPPED = ""
        const val CHECK_IN_LASTS_MS = 90 * 60_000L

        /** Habits change, so older sessions stop counting. */
        const val REMEMBER_MS = 30L * 24 * 3_600_000

        val DEFAULT_QUESTIONS = listOf(
            Question(text = "How are you feeling?", type = QuestionType.CHOICE, moment = Moment.RANDOM, options = "Low\nOkay\nGood", position = 0, role = Question.ROLE_MOOD),
            Question(text = "What are you doing?", type = QuestionType.SEVERAL, moment = Moment.RANDOM, options = "Working\nResting\nEating\nTraveling\nChores", position = 1),
            Question(text = "Who are you with?", type = QuestionType.SEVERAL, moment = Moment.RANDOM, options = "Alone\nFriends\nFamily\nCoworkers", position = 2),
            Question(text = "Was that worth it?", type = QuestionType.YES_NO, moment = Moment.AFTER, position = 0, role = Question.ROLE_WORTH_IT),
            Question(text = "What do you want today to go to?", type = QuestionType.NOTE, moment = Moment.WAKE, position = 0, role = Question.ROLE_INTENT),
            Question(text = "How did you sleep?", type = QuestionType.SCALE, moment = Moment.WAKE, position = 1),
            Question(text = "Happy with your phone use today?", type = QuestionType.YES_NO, moment = Moment.SLEEP, position = 0),
            Question(text = "What was the best part of today?", type = QuestionType.NOTE, moment = Moment.SLEEP, position = 1),
        )
    }
}

fun partOf(at: Long): DayPart = DayPart.of(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).hour)

fun startOfToday(): Long = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun formatDuration(millis: Long): String {
    val minutes = millis / 60_000
    return when {
        minutes < 1 -> if (millis >= 1_000) "<1m" else "0m"
        minutes < 60 -> "${minutes}m"
        minutes % 60 == 0L -> "${minutes / 60}h"
        else -> "${minutes / 60}h ${minutes % 60}m"
    }
}
