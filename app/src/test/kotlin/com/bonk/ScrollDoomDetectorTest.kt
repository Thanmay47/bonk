package com.bonk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrollDoomDetectorTest {
    @Test
    fun triggersWhenThresholdIsReachedWithinWindow() {
        val detector = ScrollDoomDetector(windowMs = 15_000L, threshold = 3)

        assertFalse(detector.recordScroll(1_000L))
        assertFalse(detector.recordScroll(2_000L))
        assertTrue(detector.recordScroll(3_000L))
    }

    @Test
    fun ignoresScrollsOutsideWindow() {
        val detector = ScrollDoomDetector(windowMs = 5_000L, threshold = 3)

        detector.recordScroll(1_000L)
        detector.recordScroll(2_000L)

        assertFalse(detector.recordScroll(7_001L))
        assertEquals(1, detector.currentScrollCount(7_001L))
    }

    @Test
    fun resetClearsHistory() {
        val detector = ScrollDoomDetector(windowMs = 15_000L, threshold = 2)

        assertFalse(detector.recordScroll(1_000L))
        detector.reset()

        assertFalse(detector.recordScroll(2_000L))
    }

    @Test
    fun aSwipeNowAndThenIsFine() {
        val detector = ScrollDoomDetector()

        for (start in 0L..60_000L step 5_000) {
            for (at in start..start + 1_000 step 20) assertFalse(detector.recordScroll(at))
        }
    }

    @Test
    fun swipesThatRunTogetherStillCount() {
        val detector = ScrollDoomDetector()

        assertTrue((0L..7_000L step 20).any { detector.recordScroll(it) })
    }
}
