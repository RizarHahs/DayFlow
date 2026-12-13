package com.dayflow.app.ui.feature.tasks

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayflow.app.ui.theme.Df
import com.dayflow.app.ui.theme.DfType
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** One lane on the dial. [progress] (0..1) fills its arc. */
class LaneDialItem(val icon: ImageVector, val accent: Color, val label: String, val progress: Float)

private val DialSize = 96.dp

/**
 * Compact circular lane selector: one arc per lane (filled with that lane's progress), each lane's icon inside
 * the ring, and the selected lane's done/total in the hub. It follows the pager continuously while swiping.
 * Tap an arc to go to that lane, tap the hub for the next lane.
 *
 * [position] is the pager's fractional position (page + offset); it is read while drawing, so a swipe does not
 * recompose the dial.
 */
@Composable
fun LaneDial(
    items: List<LaneDialItem>,
    position: () -> Float,
    hub: String,
    description: String,
    onSelect: (Int) -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val n = items.size
    val haptic = LocalHapticFeedback.current
    val track = Df.colors.hairline
    val readPosition by rememberUpdatedState(position)
    val select by rememberUpdatedState(onSelect)
    val advance by rememberUpdatedState(onNext)
    val selected by remember(n) { derivedStateOf { readPosition().roundToInt().coerceIn(0, n - 1) } }
    val progress = items.map { animateFloatAsState(it.progress, tween(700), label = "laneProgress") }

    Box(
        modifier
            .size(DialSize)
            .pointerInput(n) {
                detectTapGestures { tap ->
                    val lane = LaneDialMath.laneAt(tap.x - size.width / 2f, tap.y - size.height / 2f, n, 16.dp.toPx())
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (lane == null) advance() else select(lane)
                }
            }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = description
                onClick(label = "Show next lane") { advance(); true }
                customActions = items.mapIndexed { i, item ->
                    CustomAccessibilityAction("Show ${item.label}") { select(i); true }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f - 8.dp.toPx()
            val topLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(radius * 2f, radius * 2f)
            val sweep = LaneDialMath.arcSweep(n)
            val pos = readPosition()
            items.forEachIndexed { i, item ->
                val w = LaneDialMath.weight(i, pos)
                val start = LaneDialMath.arcStart(i, n)
                val style = Stroke(width = (4f + 3f * w).dp.toPx(), cap = StrokeCap.Round)
                drawArc(track, start, sweep, false, topLeft, arcSize, style = style)
                drawArc(item.accent.copy(alpha = 0.14f + 0.16f * w), start, sweep, false, topLeft, arcSize, style = style)
                val p = progress[i].value
                if (p > 0.001f) {
                    drawArc(item.accent.copy(alpha = 0.6f + 0.4f * w), start, sweep * p, false, topLeft, arcSize, style = style)
                }
            }
        }
        items.forEachIndexed { i, item ->
            val tint by animateColorAsState(
                if (selected == i) item.accent else Df.colors.textTertiary, tween(200), label = "dialIcon",
            )
            val mid = Math.toRadians(LaneDialMath.midAngle(i, n).toDouble())
            Icon(
                item.icon, contentDescription = null, tint = tint,
                modifier = Modifier
                    .offset(x = 25.dp * cos(mid).toFloat(), y = 25.dp * sin(mid).toFloat())
                    .size(18.dp)
                    .graphicsLayer {
                        val s = 1f + 0.22f * LaneDialMath.weight(i, readPosition())
                        scaleX = s
                        scaleY = s
                    },
            )
        }
        Crossfade(targetState = hub, animationSpec = tween(180), label = "dialHub") { text ->
            Text(text, style = DfType.mono.copy(fontSize = 11.sp), color = Df.colors.textPrimary)
        }
    }
}
