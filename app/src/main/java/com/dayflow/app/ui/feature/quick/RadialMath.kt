package com.dayflow.app.ui.feature.quick

import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Geometry of the quarter-circle plus menu, kept free of Compose so it can be unit-tested.
 *
 * Angles are mathematical degrees around the plus button: 90 = straight up, 180 = straight left.
 * Items sit on an arc from [START_DEG] to START_DEG + (VISIBLE-1) * STEP_DEG (100..180), five at a time.
 * The list is circular: dragging along the arc rotates it and the items wrap around.
 */
object RadialMath {
    const val START_DEG = 100f
    const val STEP_DEG = 20f
    const val VISIBLE = 5
    /** How many slots outside the arc an item takes to fade out completely. */
    const val FADE = 0.75f
    private const val STAGGER = 0.09f

    /** Slot of item [index] while the ring is rotated by [offset]: 0 = first arc position, wrapped to [-n/2, n/2). */
    fun slot(index: Int, offset: Float, n: Int): Float {
        val raw = index - offset
        return raw - n * floor((raw + n / 2f) / n)
    }

    fun angleDeg(slot: Float): Float = START_DEG + slot * STEP_DEG

    /** 1 on the arc, fading to 0 within [FADE] slots outside it. */
    fun visibility(slot: Float): Float {
        val outside = maxOf(-slot, slot - (VISIBLE - 1))
        return (1f - outside / FADE).coerceIn(0f, 1f)
    }

    /** Opening progress of one item: items nearest the first slot start first, each moving out from the plus button. */
    fun stagger(progress: Float, slot: Float): Float {
        val rank = slot.roundToInt().coerceIn(0, VISIBLE - 1)
        val span = 1f - STAGGER * (VISIBLE - 1)
        return ((progress - rank * STAGGER) / span).coerceIn(0f, 1f)
    }

    /** Angle of a touch point relative to the plus button centre (screen y points down). */
    fun pointerAngleDeg(dx: Float, dyDown: Float): Float = Math.toDegrees(atan2(0f - dyDown, dx).toDouble()).toFloat()   // 0f - y avoids -0.0 flipping the left side to -180

    /** Shortest signed angle change, so crossing the +-180 line does not jump. */
    fun angleDelta(previous: Float, now: Float): Float {
        var d = now - previous
        if (d > 180f) d -= 360f
        if (d < -180f) d += 360f
        return d
    }

    /** Rotation after a finger moved by [deltaDeg] along the arc: items follow the finger. */
    fun rotate(offset: Float, deltaDeg: Float): Float = offset - deltaDeg / STEP_DEG

    /** Nearest whole position, so items always rest exactly on the arc. */
    fun settle(offset: Float): Float = offset.roundToInt().toFloat()
}
