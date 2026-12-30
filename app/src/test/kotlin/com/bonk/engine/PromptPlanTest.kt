package com.bonk.engine

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptPlanTest {
    private val day = LocalDate.of(2026, 3, 4)

    @Test
    fun staysInsideWakingHoursWithRoomBetween() {
        for (count in 1..8) for (offset in 0L..60L) {
            val times = PromptPlan(7, 8 * 60, 23 * 60, count).minutesFor(day.plusDays(offset))
            assertEquals(count, times.size)
            assertTrue(times.all { it in 8 * 60 until 23 * 60 })
            assertTrue(times.zipWithNext().all { (a, b) -> b - a >= 30 })
        }
    }

    @Test
    fun differsByDayButNotByCall() {
        val plan = PromptPlan(7, 8 * 60, 23 * 60, 4)
        assertEquals(plan.minutesFor(day), plan.minutesFor(day))
        assertNotEquals(plan.minutesFor(day), plan.minutesFor(day.plusDays(1)))
    }

    @Test
    fun handlesDaysThatEndAfterMidnight() {
        val times = PromptPlan(7, 10 * 60, 2 * 60, 4).minutesFor(day)
        assertTrue(times.all { it in 600 until 1560 })
        val lateNight = day.plusDays(1).atStartOfDay().plusMinutes(1)
        assertTrue(PromptPlan(7, 600, 120, 4).next(lateNight)!!.isAfter(lateNight))
    }

    @Test
    fun walksThroughEveryPromptInOrder() {
        val plan = PromptPlan(3, 8 * 60, 23 * 60, 4)
        var now = day.atStartOfDay()
        val seen = List(8) { plan.next(now)!!.also { now = it } }
        assertEquals(seen.sorted(), seen)
        assertEquals(day.plusDays(1), seen.last().toLocalDate())
    }

    @Test
    fun zeroMeansNoPrompts() = assertNull(PromptPlan(3, 480, 1380, 0).next(day.atStartOfDay()))
}
