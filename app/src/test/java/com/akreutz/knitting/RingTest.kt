package com.akreutz.knitting

import com.akreutz.knitting.ring.RingStroke
import com.akreutz.knitting.ring.RingStrokeTracker
import com.akreutz.knitting.ring.ringStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RingTest {
    private val width = 1080f
    private val height = 2340f

    /** A stroke between two points in pixels, as the app received them from a ZL-03 ring on a 1080 × 2340 phone. */
    private fun stroke(fromX: Float, fromY: Float, toX: Float, toY: Float) =
        ringStroke(toX - fromX, toY - fromY, width, height)

    @Test
    fun recordedStrokesOfTheZl03Ring() {
        assertEquals(RingStroke.SwipeDown, stroke(701f, 468f, 678f, 2104f))
        assertEquals(RingStroke.SwipeUp, stroke(701f, 1870f, 678f, 234f))
        assertEquals(RingStroke.SwipeRight, stroke(351f, 912f, 1052f, 912f))
        assertEquals(RingStroke.SwipeLeft, stroke(432f, 912f, 54f, 912f))
        assertEquals(RingStroke.Tap, stroke(701f, 1169f, 701f, 1169f))
    }

    @Test
    fun aSmallWobbleIsStillATap() {
        assertEquals(RingStroke.Tap, stroke(700f, 1169f, 750f, 1100f))
    }

    @Test
    fun theTrackerNeedsATouchDownFirst() {
        val tracker = RingStrokeTracker()
        assertNull(tracker.up(0f, 0f, width, height))
        tracker.down(701f, 1870f)
        assertEquals(RingStroke.SwipeUp, tracker.up(678f, 234f, width, height))
        assertNull(tracker.up(678f, 234f, width, height))
        tracker.down(701f, 1870f)
        tracker.cancel()
        assertNull(tracker.up(678f, 234f, width, height))
    }
}
