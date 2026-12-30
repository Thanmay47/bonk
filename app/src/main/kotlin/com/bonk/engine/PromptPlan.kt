package com.bonk.engine

import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.random.Random

/**
 * Picks unpredictable check-in times. The waking day is cut into equal blocks with one random time in each,
 * so prompts are spread out but can't be anticipated. The same day and seed always give the same plan, which
 * means nothing has to be stored and a reboot can't change it.
 */
class PromptPlan(private val seed: Long, private val wakeMinute: Int, private val sleepMinute: Int, private val count: Int) {

    /** Minutes after midnight of [day]. Can pass 1440 when the waking day ends after midnight. */
    fun minutesFor(day: LocalDate): List<Int> {
        if (count <= 0) return emptyList()
        val length = Math.floorMod(sleepMinute - wakeMinute, DAY).let { if (it == 0) DAY else it }
        val block = length / count
        val gap = minOf(MIN_GAP, block / 3)
        val random = Random(seed * 31 + day.toEpochDay())
        return List(count) { index -> wakeMinute + index * block + random.nextInt((block - gap).coerceAtLeast(1)) }
    }

    fun next(now: LocalDateTime): LocalDateTime? {
        val today = now.toLocalDate()
        return listOf(today.minusDays(1), today, today.plusDays(1))
            .flatMap { day -> minutesFor(day).map { day.atStartOfDay().plusMinutes(it.toLong()) } }
            .firstOrNull { it.isAfter(now) }
    }

    private companion object {
        const val DAY = 24 * 60
        const val MIN_GAP = 45
    }
}
