package com.bonk.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionTrackerTest {
    private val tracker = SessionTracker(graceMs = 30)

    @Test
    fun aQuickReturnKeepsTheSameSession() {
        val started = tracker.onForeground("x", 0) as SessionTracker.Change.Started
        assertTrue(tracker.onForeground(null, 10) is SessionTracker.Change.Left)
        assertNull(tracker.endIfGone(20))
        assertSame(started.session, (tracker.onForeground("x", 30) as SessionTracker.Change.Returned).session)
    }

    @Test
    fun aLongAbsenceEndsItAtTheMomentYouLeft() {
        tracker.onForeground("x", 0)
        tracker.onForeground(null, 10)
        assertEquals(10L, tracker.endIfGone(50)?.lastSeenAt)
        assertNull(tracker.current)
    }

    @Test
    fun switchingBetweenWatchedAppsStartsAFreshSession() {
        tracker.onForeground("x", 0)
        tracker.current!!.ignored += StepIn.PAUSE
        val change = tracker.onForeground("y", 10) as SessionTracker.Change.Started
        assertEquals("x", change.ended?.app)
        assertEquals(10L, change.ended?.lastSeenAt)
        assertTrue(tracker.current!!.ignored.isEmpty())
    }
}
