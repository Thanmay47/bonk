package com.bonk.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import com.bonk.engine.AppUse
import com.bonk.engine.UsageEvent
import com.bonk.engine.UsageMath
import com.bonk.web.WebVisit
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** [apps] is null when the phone has no records for that day. */
data class DayUse(val day: LocalDate, val apps: Map<String, AppUse>?) {
    val millis: Long get() = apps?.values?.sumOf { it.millis } ?: 0
}

data class Usage(
    /** The last seven days, oldest first. Today is last. */
    val days: List<DayUse>,
    /** Typical time by this hour, from earlier days. Null until there is a day to compare with. */
    val usualByNow: Long?,
) {
    val today: DayUse get() = days.last()
}

class UsageReader(private val context: Context) {

    fun hasAccess(): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Null when usage access is off. */
    suspend fun read(watched: Set<String>): Usage? = withContext(Dispatchers.IO) {
        if (!hasAccess()) return@withContext null
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val today = LocalDate.now(zone)
        val sinceMidnight = LocalTime.now(zone).toNanoOfDay() / 1_000_000
        val dates = (6 downTo 0).map { today.minusDays(it.toLong()) }
        val start = dates.first().atStartOfDay(zone).toInstant().toEpochMilli()

        val log = log(watched, start, now)
        val firstEvent = log.first ?: now
        val spans = UsageMath.spans(log.events, now)

        val byNow = mutableListOf<Long>()
        val days = dates.map { date ->
            val from = date.atStartOfDay(zone).toInstant().toEpochMilli()
            val to = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            // The phone forgets old events, so a day that began before the first one kept is unknown, not zero.
            val known = date == today || firstEvent < from + 6 * 3_600_000L
            if (known && date != today) byNow += UsageMath.use(spans, from, from + sinceMidnight).values.sumOf { it.millis }
            DayUse(date, if (known) UsageMath.use(spans, from, minOf(to, now)) else null)
        }
        Usage(days, byNow.sorted().let { if (it.isEmpty()) null else it[it.size / 2] })
    }

    /** A week of what the watched apps did. [first] is when the phone's records begin, whichever app that was. */
    private class Log(val watched: Set<String>, val from: Long, val upTo: Long, val first: Long?, val events: List<UsageEvent>)

    private val lock = Mutex()
    private var last: Log? = null

    /**
     * A phone logs thousands of events a day and this runs every minute while bonk is open. So it keeps what it
     * read last time and only asks for what's new, plus a little overlap for events that were logged late.
     */
    private suspend fun log(watched: Set<String>, from: Long, now: Long): Log = lock.withLock {
        val known = last?.takeIf { it.watched == watched && it.from == from && it.upTo <= now }
        val since = known?.let { it.upTo - OVERLAP_MS } ?: from
        val (first, new) = events(watched, since, now)
        Log(watched, from, now, known?.first ?: first, known?.events.orEmpty().filter { it.at < since } + new).also { last = it }
    }

    private fun events(watched: Set<String>, from: Long, to: Long): Pair<Long?, List<UsageEvent>> {
        val raw = context.getSystemService(UsageStatsManager::class.java).queryEvents(from, to) ?: return null to emptyList()
        val event = UsageEvents.Event()
        var first: Long? = null
        val events = buildList {
            while (raw.getNextEvent(event)) {
                if (first == null) first = event.timeStamp
                val kind = when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> UsageEvent.Kind.SHOWN
                    UsageEvents.Event.ACTIVITY_PAUSED, ACTIVITY_STOPPED -> UsageEvent.Kind.HIDDEN
                    SCREEN_NON_INTERACTIVE, KEYGUARD_SHOWN, DEVICE_SHUTDOWN -> UsageEvent.Kind.ALL_HIDDEN
                    else -> continue
                }
                // Time in bonk's own web view belongs to the app whose site it shows.
                val app = WebVisit.appFor(event.className) ?: event.packageName.orEmpty()
                if (kind == UsageEvent.Kind.ALL_HIDDEN || app in watched) add(UsageEvent(app, event.className.orEmpty(), kind, event.timeStamp))
            }
        }
        return first to events
    }

    private companion object {
        const val OVERLAP_MS = 60_000L

        // Public constants in newer SDKs. Older phones simply never send the ones they don't know.
        const val ACTIVITY_STOPPED = 23
        const val SCREEN_NON_INTERACTIVE = 16
        const val KEYGUARD_SHOWN = 17
        const val DEVICE_SHUTDOWN = 26
    }
}
