package com.dayflow.app

import com.dayflow.app.ui.feature.tasks.LaneDialMath
import com.dayflow.app.ui.feature.tasks.LaneStats
import com.dayflow.app.ui.feature.tasks.LaneText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tasks lane dial: arc geometry, tap targets, follow-the-pager weights and the texts it shows. */
class LaneLogicTest {
    private val n = 4

    @Test
    fun laneZeroStartsAtTwelveOClockAndArcsDoNotTouch() {
        assertEquals(-80f, LaneDialMath.arcStart(0, n), 0.001f)           // -90 + gap/2
        assertEquals(70f, LaneDialMath.arcSweep(n), 0.001f)               // 90 - 20 gap
        assertEquals(10f, LaneDialMath.arcStart(1, n), 0.001f)
        for (i in 0 until n) {
            val end = LaneDialMath.arcStart(i, n) + LaneDialMath.arcSweep(n)
            val nextStart = LaneDialMath.arcStart(i, n) + 90f
            assertEquals("gap between arc $i and the next", LaneDialMath.GAP_DEG, nextStart - end, 0.001f)
        }
        assertEquals(-45f, LaneDialMath.midAngle(0, n), 0.001f)           // upper right
        assertEquals(45f, LaneDialMath.midAngle(1, n), 0.001f)            // lower right
        assertEquals(135f, LaneDialMath.midAngle(2, n), 0.001f)           // lower left
        assertEquals(225f, LaneDialMath.midAngle(3, n), 0.001f)           // upper left
    }

    @Test
    fun tapsMapToTheQuadrantUnderTheFinger() {
        val hub = 16f
        assertEquals(0, LaneDialMath.laneAt(30f, -30f, n, hub))   // upper right
        assertEquals(1, LaneDialMath.laneAt(30f, 30f, n, hub))    // lower right
        assertEquals(2, LaneDialMath.laneAt(-30f, 30f, n, hub))   // lower left
        assertEquals(3, LaneDialMath.laneAt(-30f, -30f, n, hub))  // upper left
        assertEquals(0, LaneDialMath.laneAt(1f, -30f, n, hub))    // just right of straight up
        assertEquals(3, LaneDialMath.laneAt(-1f, -30f, n, hub))   // just left of straight up
        assertEquals(1, LaneDialMath.laneAt(30f, 0f, n, hub))     // exactly 3 o'clock belongs to the lower-right lane
        assertNull("the hub means next lane", LaneDialMath.laneAt(5f, 5f, n, hub))
        assertNull(LaneDialMath.laneAt(0f, 0f, n, hub))
    }

    @Test
    fun selectionWeightFollowsTheSwipe() {
        assertEquals(1f, LaneDialMath.weight(2, 2f), 0.0001f)
        assertEquals(0.5f, LaneDialMath.weight(2, 2.5f), 0.0001f)
        assertEquals(0.5f, LaneDialMath.weight(3, 2.5f), 0.0001f)
        assertEquals(0f, LaneDialMath.weight(0, 2.5f), 0.0001f)
        assertEquals(0f, LaneDialMath.weight(3, 1f), 0.0001f)
    }

    @Test
    fun nextLaneWrapsAround() {
        assertEquals(1, LaneDialMath.next(0, n))
        assertEquals(0, LaneDialMath.next(3, n))
    }

    @Test
    fun hubAndSummaryTexts() {
        assertEquals("\u2013", LaneText.hub(LaneStats(0, 0)))
        assertEquals("3/5", LaneText.hub(LaneStats(3, 5)))
        assertEquals("Build your routine", LaneText.summary(LaneStats(0, 0), false, "Build your routine", " today"))
        assertEquals("3 of 5 done today", LaneText.summary(LaneStats(3, 5), false, "x", " today"))
        assertEquals("All 5 done today", LaneText.summary(LaneStats(5, 5), false, "x", " today"))
        assertEquals("2 of 4 done", LaneText.summary(LaneStats(2, 4), false, "x", ""))
        assertEquals("Optional \u00B7 1 of 3 done", LaneText.summary(LaneStats(1, 3), true, "x", ""))
        assertEquals("Optional, no pressure", LaneText.summary(LaneStats(0, 0), true, "Optional, no pressure", ""))
        assertEquals(0f, LaneStats(0, 0).fraction, 0f)
        assertEquals(0.6f, LaneStats(3, 5).fraction, 0.0001f)
        assertEquals(1f, LaneStats(7, 5).fraction, 0f)
    }
}
