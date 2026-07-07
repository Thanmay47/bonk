package com.bonk

class ScrollDoomDetector(
    private val windowMs: Long = 15_000L,
    private val threshold: Int = 6,
) {
    private val scrollTimestamps = ArrayDeque<Long>()

    fun recordScroll(nowMs: Long): Boolean {
        scrollTimestamps.addLast(nowMs)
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
