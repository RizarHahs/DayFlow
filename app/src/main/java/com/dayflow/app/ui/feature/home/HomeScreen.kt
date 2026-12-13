package com.dayflow.app.ui.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayflow.app.domain.model.RoadmapEntry
import com.dayflow.app.ui.components.GlassIconButton
import com.dayflow.app.ui.components.formatMinute
import com.dayflow.app.ui.components.glass
import com.dayflow.app.ui.components.minuteOfDay
import com.dayflow.app.ui.components.pressable
import com.dayflow.app.ui.components.rememberNow
import com.dayflow.app.ui.theme.DaySection
import com.dayflow.app.ui.theme.Df
import com.dayflow.app.ui.theme.DfShapes
import com.dayflow.app.ui.theme.DfType
import com.dayflow.app.ui.theme.PriorityColors
import com.dayflow.app.ui.theme.sectionPalette
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What Home can open. Everything else is reached through the plus menu. Built once in the root. */
class DayActions(
    val openRoadmap: () -> Unit,
    val openAlarms: () -> Unit,
    val openSettings: () -> Unit,
    val openMessages: () -> Unit,
)

private val quotes = listOf(
    "Small actions. Consistent progress.",
    "Show up. The rest follows.",
    "Today is a good day to begin again.",
    "One honest step beats a perfect plan.",
    "Quiet consistency builds loud results.",
)

private fun greeting(hour: Int) = when {
    hour < 5 -> "GOOD NIGHT"
    hour < 12 -> "GOOD MORNING"
    hour < 17 -> "GOOD AFTERNOON"
    else -> "GOOD EVENING"
}

private val ClockStyle = DfType.numeral.copy(
    fontSize = 76.sp, lineHeight = 80.sp, fontWeight = FontWeight.Medium, letterSpacing = (-2).sp,
)

/**
 * Home is a gateway, not a dashboard: the time, today's date, what is happening now and what comes next.
 * Tasks, habits, ideas and statistics live in their own sections, reached with the plus button (bottom right).
 * [roadmap] is null until today's data has loaded.
 */
@Composable
fun HomeScreen(
    roadmap: List<RoadmapEntry>?,
    actions: DayActions,
    setupAttention: Boolean,
    menuOpen: Boolean,
    modifier: Modifier = Modifier,
    /** Optional card shown under the top icons (the update notice). Null = nothing is added. */
    banner: (@Composable () -> Unit)? = null,
) {
    val now by rememberNow()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    BoxWithConstraints(modifier.fillMaxSize()) {
        val h = maxHeight
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = statusTop + 12.dp, bottom = navBottom + 24.dp + 60.dp + 24.dp),
        ) {
            TopIcons(setupAttention, actions.openMessages, actions.openAlarms, actions.openSettings)
            if (banner != null) {
                Spacer(Modifier.height(12.dp))
                banner()
            }
            Spacer(Modifier.height(h * 0.07f))
            Reveal(0) { TimeBlock(now) }
            Spacer(Modifier.height(h * 0.05f))
            if (roadmap != null) {
                Reveal(1) { NowNextCard(roadmap, now.minuteOfDay(), actions.openRoadmap) }
            }
        }

        // A quiet nudge next to the plus button. It steps aside while the menu is open.
        AnimatedVisibility(
            visible = !menuOpen,
            enter = fadeIn(tween(300)),
            exit = fadeOut(tween(120)),
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 24.dp, bottom = navBottom + 24.dp + 21.dp),
        ) {
            Text("What will you explore today?", style = DfType.bodySmall, color = Df.colors.textTertiary)
        }
    }
}

/** Fades and lifts its content in once, a little later for each [index]. */
@Composable
private fun Reveal(index: Int, content: @Composable () -> Unit) {
    val state = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = state,
        enter = fadeIn(tween(520, delayMillis = index * 140)) +
            slideInVertically(tween(520, delayMillis = index * 140)) { it / 8 },
    ) { content() }
}

@Composable
private fun TimeBlock(now: LocalDateTime) {
    val quote = quotes[now.dayOfYear % quotes.size]
    val clock = formatMinute(now.minuteOfDay())
    // "3:45 PM" -> big "3:45" and a small "PM"; 24-hour times have no suffix.
    val split = clock.lastIndexOf(' ')
    val big = if (split > 0) clock.substring(0, split) else clock
    val small = if (split > 0) clock.substring(split) else ""
    Column {
        Text(greeting(now.hour), style = DfType.label, color = Df.colors.textSecondary)
        Spacer(Modifier.height(4.dp))
        Text(
            buildAnnotatedString {
                append(big)
                if (small.isNotEmpty()) withStyle(SpanStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold)) { append(small) }
            },
            style = ClockStyle,
            color = Df.colors.textPrimary,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            now.format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault())),
            style = DfType.title, color = Df.colors.textSecondary,
        )
        Spacer(Modifier.height(10.dp))
        Text("\u201C$quote\u201D", style = DfType.bodySmall, color = Df.colors.textTertiary)
    }
}

/** "in 51m" / "in 1h 05m". */
private fun untilText(minutes: Int): String =
    if (minutes < 60) "in ${minutes}m" else String.format(Locale.getDefault(), "in %dh %02dm", minutes / 60, minutes % 60)

@Composable
private fun NowNextCard(roadmap: List<RoadmapEntry>, minute: Int, onOpen: () -> Unit) {
    val sorted = roadmap.sortedBy { it.startMinute }
    val current = sorted.firstOrNull { minute >= it.startMinute && minute < it.endMinute }
    val next = sorted.firstOrNull { it.startMinute > minute }
    val accent = sectionPalette(DaySection.FOUNDATION, Df.colors.isDark).accent

    Column(
        Modifier
            .fillMaxWidth()
            .pressable(pressedScale = 0.985f, haptic = null, onClick = onOpen)
            .glass(DfShapes.glass, tint = accent, raised = true)
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("NOW", style = DfType.label, color = accent, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.ChevronRight, contentDescription = "Open roadmap", tint = Df.colors.textTertiary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(6.dp))
        if (current != null) {
            Text(current.title, style = DfType.title.copy(fontSize = 24.sp, lineHeight = 30.sp), color = Df.colors.textPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                "${formatMinute(current.startMinute)} \u2013 ${formatMinute(current.endMinute)} \u00B7 ${current.endMinute - minute} min left",
                style = DfType.mono, color = Df.colors.textSecondary,
            )
            Spacer(Modifier.height(12.dp))
            val span = (current.endMinute - current.startMinute).coerceAtLeast(1)
            ElapsedBar(((minute - current.startMinute).toFloat() / span).coerceIn(0f, 1f), accent)
        } else {
            Text("Free time", style = DfType.title.copy(fontSize = 24.sp, lineHeight = 30.sp), color = Df.colors.textPrimary)
            Spacer(Modifier.height(4.dp))
            Text("Nothing scheduled right now", style = DfType.mono, color = Df.colors.textSecondary)
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Df.colors.hairline))
        Spacer(Modifier.height(14.dp))
        Text("NEXT", style = DfType.label, color = Df.colors.textTertiary)
        Spacer(Modifier.height(4.dp))
        if (next != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(next.title, style = DfType.bodyMedium, color = Df.colors.textPrimary, maxLines = 1, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(12.dp))
                Text("${formatMinute(next.startMinute)} \u00B7 ${untilText(next.startMinute - minute)}", style = DfType.mono, color = Df.colors.textSecondary)
            }
        } else {
            Text(
                if (sorted.isEmpty()) "Nothing planned today" else "Nothing more today",
                style = DfType.bodyMedium, color = Df.colors.textPrimary,
            )
        }
    }
}

@Composable
private fun ElapsedBar(fraction: Float, color: androidx.compose.ui.graphics.Color) {
    Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)).background(Df.colors.hairline)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceAtLeast(0.02f)).clip(RoundedCornerShape(50)).background(color))
    }
}

@Composable
private fun TopIcons(attention: Boolean, onMessages: () -> Unit, onAlarms: () -> Unit, onSettings: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassIconButton(onMessages) {
            Icon(Icons.Rounded.Chat, "Scheduled messages", tint = Df.colors.textPrimary, modifier = Modifier.size(22.dp))
        }
        GlassIconButton(onAlarms) {
            Icon(Icons.Rounded.Alarm, "Alarms", tint = Df.colors.textPrimary, modifier = Modifier.size(22.dp))
        }
        GlassIconButton(onSettings) {
            Icon(Icons.Rounded.Settings, "Settings", tint = Df.colors.textPrimary, modifier = Modifier.size(22.dp))
            if (attention) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(top = 9.dp, end = 9.dp).size(9.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape).background(PriorityColors.High)
                )
            }
        }
    }
}
