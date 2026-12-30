package com.bonk

/**
 * Spots scrolling that hardly stops. One swipe sends dozens of events and quick swipes run together, so instead of
 * counting swipes this counts moments of movement, at most one every [countEveryMs]. The defaults mean the feed was
 * moving for about six of the last fifteen seconds.
 */
class ScrollDoomDetector(
    private val windowMs: Long = 15_000L,
    private val threshold: Int = 8,
    private val countEveryMs: Long = 700L,
) {
    private val scrollTimestamps = ArrayDeque<Long>()

    fun recordScroll(nowMs: Long): Boolean {
        if (nowMs - (scrollTimestamps.lastOrNull() ?: -countEveryMs) >= countEveryMs) scrollTimestamps.addLast(nowMs)
        prune(nowMs)
        return scrollTimestamps.size >= threshold
    }

    fun reset() {
        scrollTimestamps.clear()
    }

    fun currentScrollCount(nowMs: Long): Int {
        prune(nowMs)
        return scrollTimestamps.size
    }

    private fun prune(nowMs: Long) {
        while (scrollTimestamps.isNotEmpty() && nowMs - scrollTimestamps.first() > windowMs) {
            scrollTimestamps.removeFirst()
        }
    }
}
