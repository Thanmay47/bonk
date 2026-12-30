package com.bonk.engine

import com.bonk.engine.UsageEvent.Kind.ALL_HIDDEN
import com.bonk.engine.UsageEvent.Kind.HIDDEN
import com.bonk.engine.UsageEvent.Kind.SHOWN
import org.junit.Assert.assertEquals
import org.junit.Test

class UsageMathTest {
    private fun e(app: String, kind: UsageEvent.Kind, at: Long, activity: String = "a") = UsageEvent(app, activity, kind, at)

    @Test
    fun movingBetweenScreensInOneAppIsOneSpan() {
        val spans = UsageMath.spans(
            listOf(e("x", SHOWN, 0, "a"), e("x", SHOWN, 10, "b"), e("x", HIDDEN, 11, "a"), e("x", HIDDEN, 50, "b")), 100,
        )
        assertEquals(listOf(Span("x", 0, 50)), spans)
    }

    @Test
    fun screenOffEndsEverythingAndOpenSpansRunToNow() {
        val spans = UsageMath.spans(listOf(e("x", SHOWN, 0), e("", ALL_HIDDEN, 40), e("y", SHOWN, 60)), 100)
        assertEquals(listOf(Span("x", 0, 40), Span("y", 60, 100)), spans)
    }

    @Test
    fun clipsToTheRangeAndMergesQuickReturns() {
        val spans = listOf(Span("x", 0, 100_000), Span("x", 110_000, 200_000), Span("x", 400_000, 500_000))
        assertEquals(AppUse(50_000 + 90_000 + 50_000, 2), UsageMath.use(spans, 50_000, 450_000)["x"])
    }
}
