package com.dayflow.app.ui.feature.quick

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dayflow.app.ui.components.glass
import com.dayflow.app.ui.components.pressable
import com.dayflow.app.ui.theme.Df
import com.dayflow.app.ui.theme.DfType
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** One entry of the plus menu. [fill] = null gives a neutral glass circle, otherwise a filled circle in that colour. */
class RadialItemSpec(
    val label: String,
    val icon: ImageVector,
    val fill: Color? = null,
    val onFill: Color = Color.Unspecified,
    val onClick: () -> Unit,
)

private val FabSize = 60.dp
private val FabEnd = 16.dp
private val ItemSize = 48.dp
private val MaxRadius = 158.dp

/** The plus button. While the menu is open it turns red and the plus rotates into a close cross. */
@Composable
fun MenuFab(expanded: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val top by animateColorAsState(if (expanded) Color(0xFFF87171) else Color(0xFF34D399), tween(220), label = "fabTop")
    val bottom by animateColorAsState(if (expanded) Color(0xFFDC2626) else Color(0xFF10B981), tween(220), label = "fabBottom")
    val tint by animateColorAsState(if (expanded) Color.White else Color(0xFF03261C), tween(220), label = "fabTint")
    val rotation by animateFloatAsState(if (expanded) 45f else 0f, tween(260), label = "fabRotate")
    Box(
        modifier
            .size(FabSize)
            .shadow(12.dp, CircleShape, spotColor = bottom)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(top, bottom)))
            .semantics { stateDescription = if (expanded) "Menu open" else "Menu closed" }
            .pressable(pressedScale = 0.93f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Rounded.Add,
            contentDescription = if (expanded) "Close menu" else "Open menu",
            tint = tint,
            modifier = Modifier.size(28.dp).graphicsLayer { rotationZ = rotation },
        )
    }
}

/**
 * Quarter-circle menu around the plus button (bottom-right). Five items sit on the arc; the rest wait on the
 * circular list, reachable by dragging along the arc. Items fan out of the button with a short stagger.
 * [fabBottom] must equal the plus button's bottom padding (above the navigation-bar inset).
 */
@Composable
fun RadialMenu(
    expanded: Boolean,
    items: List<RadialItemSpec>,
    fabBottom: Dp,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress by animateFloatAsState(if (expanded) 1f else 0f, tween(if (expanded) 420 else 240), label = "radial")
    val rot = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    // Every opening starts at the first items.
    LaunchedEffect(expanded) { if (expanded) rot.snapTo(0f) }
    if (progress <= 0.001f || items.isEmpty()) return

    val density = LocalDensity.current
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val scrim = if (Df.colors.isDark) Color(0xB80E0F12) else Color(0xC2F1F2F6)
    val trackColor = Df.colors.hairline
    val n = items.size

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val cx = with(density) { (maxWidth - FabEnd - FabSize / 2).toPx() }
        val cy = with(density) { (maxHeight - navInset - fabBottom - FabSize / 2).toPx() }
        val radius = with(density) {
            minOf(
                MaxRadius.toPx(),
                cx - (ItemSize / 2 + 8.dp).toPx(),
                cy - (topInset + ItemSize / 2 + 8.dp).toPx(),
            ).coerceAtLeast(96.dp.toPx())
        }

        // One full-screen container: it draws the scrim and guide, owns the tap/drag gestures, and the items are
        // its children, so a drag that starts on an item still rotates the ring (a tap on an item stays a tap).
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(scrim, alpha = progress)
                    // Faint guide along the arc the items travel on.
                    drawArc(
                        color = trackColor.copy(alpha = trackColor.alpha * progress),
                        startAngle = 175f, sweepAngle = 90f, useCenter = false,
                        topLeft = Offset(cx - radius, cy - radius), size = Size(2 * radius, 2 * radius),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                }
                .pointerInput(Unit) { detectTapGestures { onClose() } }
                .pointerInput(cx, cy) {
                    var last = 0f
                    fun settle() {
                        scope.launch { rot.animateTo(RadialMath.settle(rot.value), spring(stiffness = Spring.StiffnessMediumLow)) }
                    }
                    detectDragGestures(
                        onDragStart = { p ->
                            last = RadialMath.pointerAngleDeg(p.x - cx, p.y - cy)
                            scope.launch { rot.stop() }
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val now = RadialMath.pointerAngleDeg(change.position.x - cx, change.position.y - cy)
                            val delta = RadialMath.angleDelta(last, now)
                            last = now
                            scope.launch { rot.snapTo(RadialMath.rotate(rot.value, delta)) }
                        },
                        onDragEnd = { settle() },
                        onDragCancel = { settle() },
                    )
                }
                .semantics {
                    // Screen-reader users cannot drag along the arc.
                    customActions = listOf(
                        CustomAccessibilityAction("Show next menu items") { scope.launch { rot.animateTo(rot.value + 3f) }; true },
                        CustomAccessibilityAction("Show previous menu items") { scope.launch { rot.animateTo(rot.value - 3f) }; true },
                    )
                },
        ) {
            val offset = rot.value
            items.forEachIndexed { i, spec ->
                val slot = RadialMath.slot(i, offset, n)
                val visibility = RadialMath.visibility(slot)
                val opening = RadialMath.stagger(progress, slot)
                if (visibility <= 0.01f || opening <= 0f) return@forEachIndexed
                val eased = FastOutSlowInEasing.transform(opening)
                val rad = Math.toRadians(RadialMath.angleDeg(slot).toDouble())
                val targetX = cx + radius * cos(rad).toFloat()
                val targetY = cy - radius * sin(rad).toFloat()
                key(i) {
                    RadialMenuItem(
                        spec = spec,
                        x = cx + (targetX - cx) * eased,
                        y = cy + (targetY - cy) * eased,
                        alpha = visibility * opening,
                        scale = 0.6f + 0.4f * eased,
                        interactive = visibility > 0.6f && progress > 0.85f,
                    )
                }
            }
        }
    }
}

@Composable
private fun RadialMenuItem(spec: RadialItemSpec, x: Float, y: Float, alpha: Float, scale: Float, interactive: Boolean) {
    Row(
        Modifier
            // Place the row so the icon circle is centred on (x, y) and the label extends to its left.
            .layout { measurable, c ->
                val placeable = measurable.measure(Constraints())
                layout(c.maxWidth, c.maxHeight) {
                    placeable.place(
                        (x + ItemSize.toPx() / 2f - placeable.width).roundToInt(),
                        (y - placeable.height / 2f).roundToInt(),
                    )
                }
            }
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(1f, 0.5f)
            }
            .then(
                if (interactive) Modifier.pressable(pressedScale = 0.95f, role = Role.Button, onClick = spec.onClick)
                else Modifier.clearAndSetSemantics { }
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            spec.label,
            style = DfType.bodyMedium,
            color = Df.colors.textPrimary,
            modifier = Modifier.glass(RoundedCornerShape(50), chrome = true).padding(horizontal = 14.dp, vertical = 9.dp),
        )
        Spacer(Modifier.width(10.dp))
        val circle = if (spec.fill != null) Modifier.clip(CircleShape).background(spec.fill) else Modifier.glass(CircleShape, chrome = true)
        Box(Modifier.size(ItemSize).then(circle), contentAlignment = Alignment.Center) {
            Icon(
                spec.icon, contentDescription = null,
                tint = if (spec.fill != null) spec.onFill else Df.colors.textPrimary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
