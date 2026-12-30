package com.bonk.engine

/**
 * Follows one visit to a watched app. Leaving for a moment, say to read a notification, doesn't end the visit.
 * State here is per visit, so it resets when a new one starts.
 */
class SessionTracker(private val graceMs: Long = 30_000L) {
    class Session(val app: String, val startedAt: Long) {
        var id: Long = 0
        var reason: Reason? = null
        var grantedUntil: Long = 0
        var wasGranted = false
        val ignored = mutableSetOf<StepIn>()

        /** Reasons already logged for not stepping in. */
        val heldFor = mutableSetOf<String>()
        var lastSeenAt: Long = startedAt

        fun minutesIn(now: Long): Double = (now - startedAt) / 60_000.0
    }

    var current: Session? = null
        private set
    private var away = false

    val inApp: Boolean get() = current != null && !away

    sealed interface Change {
        data object None : Change
        data class Started(val session: Session, val ended: Session?) : Change
        data class Left(val session: Session) : Change
        data class Returned(val session: Session) : Change
    }

    /** [app] is null when the user is somewhere bonk doesn't watch. */
    fun onForeground(app: String?, now: Long): Change {
        val session = current
        if (app == null) {
            if (session == null || away) return Change.None
            away = true
            session.lastSeenAt = now
            return Change.Left(session)
        }
        if (session != null && session.app == app) {
            if (!away) return Change.None
            if (now - session.lastSeenAt <= graceMs) {
                away = false
                return Change.Returned(session)
            }
        }
        if (session != null && !away) session.lastSeenAt = now
        val started = Session(app, now)
        current = started
        away = false
        return Change.Started(started, session)
    }

    /** Ends the visit if the user has been away longer than the grace period. */
    fun endIfGone(now: Long): Session? {
        val session = current ?: return null
        if (!away || now - session.lastSeenAt < graceMs) return null
        current = null
        away = false
        return session
    }
}
