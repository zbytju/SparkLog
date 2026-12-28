package com.sparklog.app

import com.sparklog.app.ui.components.BottomSheetScrollGate
import org.junit.Assert.assertEquals
import org.junit.Test

class BottomSheetScrollGateTest {

    @Test
    fun blocksDownwardDismissWhenGestureStartsScrolledEvenAfterReachingTop() {
        var offset = 320
        val gate = BottomSheetScrollGate { offset }

        // User starts pulling down while scrolled down
        gate.onGestureStart()
        // Content scrolls to top during the same drag
        offset = 0
        // Leftover downward drag after hitting top must be consumed (not passed to sheet)
        assertEquals(48f, gate.consumePostScrollDownward(48f), 0.001f)
        // Finger lifts and flings downward — leftover fling velocity must also be consumed
        gate.onGestureEnd()
        assertEquals(1200f, gate.consumePostFlingDownward(1200f), 0.001f)
    }

    @Test
    fun allowsDownwardDismissWhenAlreadyAtTopBeforeNewGesture() {
        var offset = 0
        val gate = BottomSheetScrollGate { offset }

        // New gesture starts when already at the very top
        gate.onGestureStart()
        // Downward drag passes through cleanly (0 consumed by gate)
        assertEquals(0f, gate.consumePostScrollDownward(64f), 0.001f)
        gate.onGestureEnd()
        assertEquals(0f, gate.consumePostFlingDownward(900f), 0.001f)
    }

    @Test
    fun latchesOffIfUserStartsAtTopScrollsDownThenReversesInSameGesture() {
        var offset = 0
        val gate = BottomSheetScrollGate { offset }

        // Starts at top
        gate.onGestureStart()
        // User scrolls down into the form
        offset = 180
        gate.onScrollObserved()
        // Without lifting finger, user drags back up to top (offset returns to 0)
        offset = 0
        // Must stop cleanly at top instead of accidentally dismissing in the same gesture
        assertEquals(35f, gate.consumePostScrollDownward(35f), 0.001f)
        gate.onGestureEnd()
        assertEquals(600f, gate.consumePostFlingDownward(600f), 0.001f)

        // Next fresh gesture at top now allows smooth downward dismiss
        gate.onGestureStart()
        assertEquals(0f, gate.consumePostScrollDownward(50f), 0.001f)
    }
}
