package com.bonk.engine

data class UsageEvent(val app: String, val activity: String, val kind: Kind, val at: Long) {
    enum class Kind { SHOWN, HIDDEN, ALL_HIDDEN }
}

data class Span(val app: String, val start: Long, val end: Long)

data class AppUse(val millis: Long, val opens: Int)

object UsageMath {
    /** Quick returns within this gap count as the same visit. */
    private const val SAME_VISIT_MS = 30_000L

    /** Turns activity events into the stretches each app spent on screen, up to [until]. */
    fun spans(events: List<UsageEvent>, until: Long): List<Span> {
        val visible = mutableMapOf<String, MutableSet<String>>()
        val since = mutableMapOf<String, Long>()
        val out = mutableListOf<Span>()

        fun close(app: String, at: Long) {
            val start = since.remove(app) ?: return
            visible.remove(app)
            if (at > start) out += Span(app, start, at)
        }

        events.sortedBy { it.at }.forEach { event ->
            when (event.kind) {
                UsageEvent.Kind.SHOWN -> {
                    visible.getOrPut(event.app) { mutableSetOf() } += event.activity
                    since.getOrPut(event.app) { event.at }
                }
                UsageEvent.Kind.HIDDEN -> {
                    val shown = visible[event.app] ?: return@forEach
                    shown -= event.activity
                    if (shown.isEmpty()) close(event.app, event.at)
                }
                UsageEvent.Kind.ALL_HIDDEN -> since.keys.toList().forEach { close(it, event.at) }
            }
        }
        since.keys.toList().forEach { close(it, until) }
        return out.sortedBy { it.start }
    }

    /** Time and visits per app between [from] and [to]. */
    fun use(spans: List<Span>, from: Long, to: Long): Map<String, AppUse> =
        spans.filter { it.end > from && it.start < to }.groupBy { it.app }.mapValues { (_, list) ->
            var opens = 0
            var lastEnd = Long.MIN_VALUE / 2
            list.sortedBy { it.start }.forEach { span ->
                if (span.start - lastEnd > SAME_VISIT_MS) opens++
                lastEnd = maxOf(lastEnd, span.end)
            }
            AppUse(list.sumOf { minOf(it.end, to) - maxOf(it.start, from) }, opens)
        }
}
