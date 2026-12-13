package com.dayflow.app.ui.feature.tasks

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Geometry of the circular lane selector, free of Compose so it can be unit-tested.
 * Angles are canvas degrees: 0 = 3 o'clock, growing clockwise. Lane 0 starts at 12 o'clock.
 */
object LaneDialMath {
    /** Visible gap between two neighbouring arcs. */
    const val GAP_DEG = 20f

    private fun slice(count: Int) = 360f / count

    fun arcStart(index: Int, count: Int): Float = -90f + index * slice(count) + GAP_DEG / 2
    fun arcSweep(count: Int): Float = slice(count) - GAP_DEG
    /** Middle of lane [index]'s slice: where its icon sits. */
    fun midAngle(index: Int, count: Int): Float = -90f + (index + 0.5f) * slice(count)

    /** Lane under a tap at ([dx], [dy]) from the dial centre, or null in the hub (which means "next lane"). */
    fun laneAt(dx: Float, dy: Float, count: Int, hubRadius: Float): Int? {
        if (hypot(dx, dy) < hubRadius) return null
        val deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        val fromTop = ((deg + 90f) % 360f + 360f) % 360f
        return (fromTop / slice(count)).toInt().coerceIn(0, count - 1)
    }

    /** How strongly lane [index] is selected while the pager sits at fractional [position]: 1 on it, 0 a page away. */
    fun weight(index: Int, position: Float): Float = (1f - abs(position - index)).coerceIn(0f, 1f)

    fun next(index: Int, count: Int): Int = (index + 1) % count
}

/** Done / total of one lane today. */
data class LaneStats(val done: Int, val total: Int) {
    val fraction: Float get() = if (total <= 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f)
}

/** The short texts the header and the dial hub show. */
object LaneText {
    /** Dial centre: "3/5", or a dash when there is nothing yet. */
    fun hub(stats: LaneStats): String = if (stats.total <= 0) "\u2013" else "${stats.done}/${stats.total}"

    fun summary(stats: LaneStats, optional: Boolean, emptySummary: String, doneSuffix: String): String {
        if (stats.total <= 0) return emptySummary
        val progress = if (stats.done >= stats.total) "All ${stats.total} done" else "${stats.done} of ${stats.total} done"
        return if (optional) "Optional \u00B7 $progress" else progress + doneSuffix
    }
}
