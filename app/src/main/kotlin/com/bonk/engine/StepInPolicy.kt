package com.bonk.engine

import kotlin.math.max
import kotlin.math.min

/** A past session the user told us about. */
data class RatedSession(val app: String, val part: DayPart, val unwanted: Boolean)

/** A past step-in and whether the user left the app soon after. */
data class PastStepIn(val app: String, val part: DayPart, val kind: StepIn, val left: Boolean)

data class History(
    val sessions: List<RatedSession> = emptyList(),
    val stepIns: List<PastStepIn> = emptyList(),
)

data class Moment(
    val app: String,
    val appLabel: String,
    val part: DayPart,
    val trigger: Trigger,
    val minutesIn: Double,
    /** What the user said about this session, if they were asked. */
    val reason: Reason? = null,
    /** True while the time the user asked for is still running. */
    val timeGranted: Boolean = false,
    /** Step-ins already ignored in this session. */
    val ignored: Set<StepIn> = emptySet(),
    /** False when bonk has already asked something in the last hour. */
    val mayAsk: Boolean = true,
    val learning: Boolean = false,
)

data class PolicySettings(
    val style: Style = Style.BALANCED,
    val allowed: Set<StepIn> = StepIn.entries.toSet(),
)

/** [kind] is null when bonk holds off. */
data class Decision(val kind: StepIn?, val risk: Double, val why: String)

data class Risk(val value: Double, val unwanted: Int, val rated: Int)

/**
 * Decides when to step in and how.
 *
 * When: estimate the chance this session is one the user will regret, from what they have said about
 * similar sessions, what they said about this one, and how long it has run.
 *
 * How: for each step-in still available, weigh how often it has worked for this person against how
 * intrusive it is, and take the best. Small samples lean on broader ones (this app at this time of day,
 * then this app, then everything) so one answer can't swing the result.
 */
class StepInPolicy {

    fun decide(moment: Moment, history: History, settings: PolicySettings): Decision {
        val learned = risk(moment.app, moment.part, history)
        val risk = riskNow(learned.value, moment)

        if (moment.timeGranted) {
            return Decision(null, risk, "You opened it on purpose and still have time left.")
        }

        if (moment.learning) {
            val ask = StepIn.ASK in settings.allowed && moment.mayAsk && moment.reason == null
            return if (ask) {
                Decision(StepIn.ASK, risk, "Still learning, so bonk only asked why.")
            } else {
                Decision(null, risk, "Still learning, so bonk only watched.")
            }
        }

        val available = available(moment, settings)

        if (moment.trigger == Trigger.TIME_UP) {
            val kind = listOf(StepIn.PAUSE, StepIn.PUSH_BACK, StepIn.CLOSE).firstOrNull { it in settings.allowed }
            return Decision(kind, risk, "The time you asked for ran out.")
        }

        if (risk < settings.style.riskNeeded) {
            return Decision(null, risk, holdReason(moment, learned))
        }

        if (available.isEmpty()) {
            return Decision(null, risk, "Nothing left to try that you've allowed.")
        }

        // entries are ordered by force and maxBy keeps the first of equals, so ties go to the gentler option.
        val kind = available.maxBy { value(it, risk, moment, history, settings.style) }
        return Decision(kind, risk, stepReason(moment, learned, kind, history))
    }

    /** Learned chance that a session in [app] during [part] is unwanted, before anything is known about today. */
    fun risk(app: String, part: DayPart, history: History): Risk {
        // The three groups don't overlap, so each answer counts once.
        val (inApp, elsewhere) = history.sessions.partition { it.app == app }
        val (here, otherTimes) = inApp.partition { it.part == part }
        val overall = blend(elsewhere.count { it.unwanted }, elsewhere.size, 0.5)
        val forApp = blend(otherTimes.count { it.unwanted }, otherTimes.size, overall)
        val unwanted = here.count { it.unwanted }
        return Risk(blend(unwanted, here.size, forApp), unwanted, here.size)
    }

    /** How often [kind] gets this person to leave, in situations like this one. */
    fun leaveRate(kind: StepIn, app: String, part: DayPart, history: History): Double {
        val (here, elsewhere) = history.stepIns.filter { it.kind == kind }.partition { it.app == app && it.part == part }
        val overall = blend(elsewhere.count { it.left }, elsewhere.size, PRIOR_LEAVE_RATE.getValue(kind))
        return blend(here.count { it.left }, here.size, overall)
    }

    private fun riskNow(learned: Double, moment: Moment): Double {
        var risk = learned
        when {
            moment.reason == null -> Unit
            moment.reason.unwanted -> risk = max(risk, 0.5) + 0.25
            else -> risk *= 0.4
        }
        if (moment.trigger == Trigger.SHORT_VIDEO) risk += 0.10
        // A session earns up to 0.2 extra over its first half hour.
        risk += 0.2 * min(moment.minutesIn / 30.0, 1.0)
        return risk.coerceIn(0.0, 1.0)
    }

    private fun available(moment: Moment, settings: PolicySettings): List<StepIn> {
        val strongestIgnored = moment.ignored.maxOrNull()
        val base = StepIn.entries.filter { kind ->
            kind in settings.allowed &&
                (kind != StepIn.ASK || (moment.mayAsk && moment.reason == null)) &&
                (strongestIgnored == null || kind > strongestIgnored || strongestIgnored == StepIn.CLOSE && kind == StepIn.CLOSE)
        }
        // Closing the app is a last resort: only when everything gentler is used up.
        val gentler = base - StepIn.CLOSE
        return gentler.ifEmpty { base.filter { moment.ignored.isNotEmpty() || settings.allowed == setOf(StepIn.CLOSE) } }
    }

    private fun value(kind: StepIn, risk: Double, moment: Moment, history: History, style: Style): Double =
        risk * leaveRate(kind, moment.app, moment.part, history) - COST.getValue(kind) * style.costScale

    private fun holdReason(moment: Moment, learned: Risk): String = when {
        moment.reason == Reason.ON_PURPOSE -> "You said you opened it on purpose."
        learned.rated >= ENOUGH -> "${moment.part.label} ${moment.appLabel} usually goes fine for you."
        else -> "Not enough signs of trouble yet."
    }

    private fun stepReason(moment: Moment, learned: Risk, kind: StepIn, history: History): String {
        val whenPart = when {
            moment.reason?.unwanted == true -> "You said this was ${moment.reason.label.lowercase()}."
            learned.rated >= ENOUGH ->
                "You didn't want ${learned.unwanted} of your last ${learned.rated} ${moment.part.label.lowercase()} sessions in ${moment.appLabel}."
            moment.trigger == Trigger.SHORT_VIDEO -> "You opened short videos."
            else -> "You were scrolling fast."
        }
        val tried = history.stepIns.filter { it.kind == kind }
        val howPart = when {
            moment.ignored.isNotEmpty() -> " A gentler step didn't work this time."
            tried.size >= ENOUGH -> " This has worked ${tried.count { it.left }} of ${tried.size} times."
            else -> ""
        }
        return whenPart + howPart
    }

    private fun blend(hits: Int, total: Int, prior: Double): Double = (hits + WEIGHT * prior) / (total + WEIGHT)

    companion object {
        /** How many answers it takes for the data to count as much as the broader estimate. */
        private const val WEIGHT = 4.0
        private const val ENOUGH = 3

        /** Starting guesses, replaced by the user's own results as they come in. */
        private val PRIOR_LEAVE_RATE = mapOf(
            StepIn.PUSH_BACK to 0.20,
            StepIn.ASK to 0.30,
            StepIn.PAUSE to 0.45,
            StepIn.CLOSE to 0.90,
        )
        private val COST = mapOf(
            StepIn.PUSH_BACK to 0.04,
            StepIn.ASK to 0.08,
            StepIn.PAUSE to 0.18,
            StepIn.CLOSE to 0.45,
        )
    }
}
