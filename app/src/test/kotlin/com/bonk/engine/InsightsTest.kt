package com.bonk.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InsightsTest {
    private fun rated(part: DayPart, unwanted: Int, fine: Int) =
        List(unwanted) { RatedSession("x", part, true) } + List(fine) { RatedSession("x", part, false) }

    @Test
    fun findsTheWorstTimeOnlyWithEnoughAnswers() {
        assertNull(Insights.riskiest(History(rated(DayPart.NIGHT, 2, 0))))
        assertNull(Insights.riskiest(History(rated(DayPart.NIGHT, 1, 5))))
        val spot = Insights.riskiest(History(rated(DayPart.NIGHT, 4, 1) + rated(DayPart.MORNING, 2, 2)))
        assertEquals(DayPart.NIGHT, spot?.part)
    }

    @Test
    fun ranksEachPickInAnAnswer() {
        assertEquals(listOf("Alone" to 2, "Family" to 1), Insights.ranked(listOf("Alone\nFamily", "Alone", "")))
    }

    @Test
    fun countsAPromptOnce() {
        val minute = 60_000L
        assertEquals(1, Insights.promptsThatLedToScrolling(listOf(0, 60 * minute), listOf(minute, 2 * minute, 70 * minute)))
    }
}
