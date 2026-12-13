package com.dayflow.app

import com.dayflow.app.ui.feature.quick.RadialMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plus-menu geometry: which items are on the arc, wrap-around, fading, drag direction and snapping. */
class RadialMathTest {
    private val n = 13

    @Test
    fun firstFiveItemsSitOnTheArcAtRest() {
        for (i in 0 until RadialMath.VISIBLE) {
            assertEquals(i.toFloat(), RadialMath.slot(i, 0f, n), 0.0001f)
            assertEquals(1f, RadialMath.visibility(RadialMath.slot(i, 0f, n)), 0.0001f)
        }
        assertEquals(100f, RadialMath.angleDeg(0f), 0.001f)
        assertEquals(180f, RadialMath.angleDeg(4f), 0.001f)
        for (i in RadialMath.VISIBLE until n) {
            assertEquals("item $i is off the arc", 0f, RadialMath.visibility(RadialMath.slot(i, 0f, n)), 0.0001f)
        }
    }

    @Test
    fun ringWrapsAroundInBothDirections() {
        // Rotate so item 12 (the last) becomes the first slot: it appears at slot 0 and item 0 moves to slot 1.
        assertEquals(0f, RadialMath.slot(12, 12f, n), 0.0001f)
        assertEquals(1f, RadialMath.slot(0, 12f, n), 0.0001f)
        // A full turn changes nothing.
        for (i in 0 until n) assertEquals(RadialMath.slot(i, 0f, n), RadialMath.slot(i, n.toFloat(), n), 0.0001f)
        // Negative offsets wrap too: offset -1 puts the last item just before the first slot (slot -1... hidden), item 0 at slot 1.
        assertEquals(1f, RadialMath.slot(0, -1f, n), 0.0001f)
        assertEquals(-1f, RadialMath.slot(12, -0f, n) , 0.0001f)
    }

    @Test
    fun everyItemIsReachableByRotating() {
        for (target in 0 until n) {
            val onArc = (0 until n).count { RadialMath.visibility(RadialMath.slot(it, target.toFloat(), n)) >= 1f }
            assertEquals("exactly five items on the arc at offset $target", 5, onArc)
            assertEquals("item $target is first on the arc", 0f, RadialMath.slot(target, target.toFloat(), n), 0.0001f)
        }
    }

    @Test
    fun itemsFadeAtTheEdges() {
        assertEquals(1f, RadialMath.visibility(0f), 0.0001f)
        assertEquals(1f, RadialMath.visibility(4f), 0.0001f)
        assertEquals(0.5f, RadialMath.visibility(-0.375f), 0.0001f)
        assertEquals(0.5f, RadialMath.visibility(4.375f), 0.0001f)
        assertEquals(0f, RadialMath.visibility(-0.75f), 0.0001f)
        assertEquals(0f, RadialMath.visibility(5f), 0.0001f)
    }

    @Test
    fun dragFollowsTheFinger() {
        // Finger moves counter-clockwise (angle grows): an item under it moves to a larger angle, i.e. a larger slot.
        val before = RadialMath.slot(2, 0f, n)
        val after = RadialMath.slot(2, RadialMath.rotate(0f, +20f), n)
        assertTrue(after > before)
        assertEquals(before + 1f, after, 0.0001f)
        assertEquals(RadialMath.pointerAngleDeg(-1f, 0f), 180f, 0.001f)   // left of the button
        assertEquals(RadialMath.pointerAngleDeg(0f, -1f), 90f, 0.001f)    // above the button (y grows downward)
        assertEquals(20f, RadialMath.angleDelta(170f, -170f), 0.001f)     // crossing the 180 line
        assertEquals(-20f, RadialMath.angleDelta(-170f, 170f), 0.001f)
    }

    @Test
    fun settlesOnWholePositions() {
        assertEquals(3f, RadialMath.settle(2.6f), 0f)
        assertEquals(2f, RadialMath.settle(2.4f), 0f)
        assertEquals(-1f, RadialMath.settle(-0.8f), 0f)
    }

    @Test
    fun openingIsStaggeredFromTheNearestItem() {
        assertEquals(0f, RadialMath.stagger(0f, 0f), 0f)
        assertEquals(1f, RadialMath.stagger(1f, 4f), 0f)
        assertTrue("first item moves before the last", RadialMath.stagger(0.3f, 0f) > RadialMath.stagger(0.3f, 4f))
        for (s in 0..4) assertEquals(1f, RadialMath.stagger(1f, s.toFloat()), 0f)
    }
}
