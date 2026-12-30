package com.bonk.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StepInPolicyTest {
    private val policy = StepInPolicy()
    private val settings = PolicySettings()

    private fun moment(
        app: String = "insta",
        part: DayPart = DayPart.EVENING,
        trigger: Trigger = Trigger.SCROLLING,
        minutesIn: Double = 3.0,
        reason: Reason? = null,
        timeGranted: Boolean = false,
        ignored: Set<StepIn> = emptySet(),
        mayAsk: Boolean = true,
        learning: Boolean = false,
    ) = Moment(app, "Instagram", part, trigger, minutesIn, reason, timeGranted, ignored, mayAsk, learning)

    private fun rated(unwanted: Int, fine: Int, app: String = "insta", part: DayPart = DayPart.EVENING) =
        List(unwanted) { RatedSession(app, part, true) } + List(fine) { RatedSession(app, part, false) }

    @Test
    fun learningOnlyAsksOrWatches() {
        assertEquals(StepIn.ASK, policy.decide(moment(learning = true), History(), settings).kind)
        assertNull(policy.decide(moment(learning = true, mayAsk = false), History(rated(20, 0)), settings).kind)
    }

    @Test
    fun holdsOffWhileTheTimeYouAskedForIsRunning() {
        val history = History(rated(20, 0))
        assertNull(policy.decide(moment(timeGranted = true, reason = Reason.ON_PURPOSE), history, settings).kind)
    }

    @Test
    fun pausesWhenTheTimeRunsOut() {
        assertEquals(StepIn.PAUSE, policy.decide(moment(trigger = Trigger.TIME_UP), History(rated(0, 20)), settings).kind)
    }

    @Test
    fun leavesGoodTimesAloneAndStepsInAtBadOnes() {
        val history = History(rated(1, 9, part = DayPart.MORNING) + rated(9, 1, part = DayPart.NIGHT))
        assertNull(policy.decide(moment(part = DayPart.MORNING), history, settings).kind)
        assertNotEquals(null, policy.decide(moment(part = DayPart.NIGHT), history, settings).kind)
    }

    @Test
    fun oneAnswerDoesNotSwingTheEstimate() {
        assertEquals(0.6, policy.risk("insta", DayPart.EVENING, History(rated(1, 0))).value, 0.13)
    }

    @Test
    fun movesUpWhenAGentlerStepIsIgnored() {
        val order = mutableListOf<StepIn>()
        val ignored = mutableSetOf<StepIn>()
        repeat(6) {
            val kind = policy.decide(moment(ignored = ignored.toSet()), History(), settings).kind!!
            order += kind
            ignored += kind
        }
        assertEquals(order.sorted(), order)
        assertEquals(StepIn.CLOSE, order.last())
        assertTrue(StepIn.CLOSE !in order.take(1))
    }

    @Test
    fun neverClosesTheAppFirst() {
        Style.entries.forEach { style ->
            val kind = policy.decide(
                moment(reason = Reason.HABIT, minutesIn = 60.0, trigger = Trigger.SHORT_VIDEO),
                History(rated(30, 0)),
                PolicySettings(style),
            ).kind
            assertNotEquals(StepIn.CLOSE, kind)
        }
    }

    @Test
    fun learnsWhichStepWorks() {
        fun tried(kind: StepIn, left: Int, stayed: Int) =
            List(left) { PastStepIn("insta", DayPart.EVENING, kind, true) } +
                List(stayed) { PastStepIn("insta", DayPart.EVENING, kind, false) }

        val pushWorks = History(rated(8, 2), tried(StepIn.PUSH_BACK, 9, 1) + tried(StepIn.PAUSE, 1, 9) + tried(StepIn.ASK, 0, 10))
        val pauseWorks = History(rated(8, 2), tried(StepIn.PUSH_BACK, 0, 10) + tried(StepIn.PAUSE, 9, 1) + tried(StepIn.ASK, 0, 10))
        assertEquals(StepIn.PUSH_BACK, policy.decide(moment(), pushWorks, settings).kind)
        assertEquals(StepIn.PAUSE, policy.decide(moment(), pauseWorks, settings).kind)
    }

    @Test
    fun neverUsesAStepYouTurnedOff() {
        val only = PolicySettings(allowed = setOf(StepIn.PUSH_BACK))
        assertEquals(StepIn.PUSH_BACK, policy.decide(moment(), History(rated(9, 0)), only).kind)
        assertNull(policy.decide(moment(ignored = setOf(StepIn.PUSH_BACK)), History(rated(9, 0)), only).kind)
        assertNull(policy.decide(moment(trigger = Trigger.TIME_UP), History(), PolicySettings(allowed = setOf(StepIn.ASK))).kind)
    }

    @Test
    fun doesNotAskTwice() {
        assertNotEquals(StepIn.ASK, policy.decide(moment(reason = Reason.HABIT), History(), settings).kind)
        assertNotEquals(StepIn.ASK, policy.decide(moment(mayAsk = false), History(), settings).kind)
    }

    @Test
    fun firmStepsInWhereGentleHolds() {
        val history = History(rated(4, 6))
        assertNull(policy.decide(moment(), history, PolicySettings(Style.GENTLE)).kind)
        assertNotEquals(null, policy.decide(moment(), history, PolicySettings(Style.FIRM)).kind)
    }
}
