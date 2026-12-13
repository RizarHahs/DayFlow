package com.dayflow.app.ui.feature.tasks

import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.layout.PaddingValues
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import com.dayflow.app.ui.components.EmptyState
import com.dayflow.app.ui.components.glass
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dayflow.app.domain.model.TaskItem
import com.dayflow.app.domain.model.TaskKind
import com.dayflow.app.ui.components.MenuAction
import com.dayflow.app.ui.components.ReorderableColumn
import com.dayflow.app.ui.components.pressable
import com.dayflow.app.ui.feature.home.InlineAdd
import com.dayflow.app.ui.theme.*

@Composable
fun TasksScreen(
    requestedLane: Lane?,
    onLaneShown: () -> Unit,
    bottomPadding: Dp,
    onEditTask: (Long, TaskKind) -> Unit,
    onNewTask: (TaskKind) -> Unit,
    onEditHabit: (Long) -> Unit,
    onNewHabit: () -> Unit,
    modifier: Modifier = Modifier,
    vm: TasksViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val lanes = Lane.entries
    val pager = rememberPagerState { lanes.size }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val dark = Df.colors.isDark
    val s = ui

    LaunchedEffect(requestedLane) {
        if (requestedLane != null) { pager.animateScrollToPage(requestedLane.ordinal); onLaneShown() }
    }
    // A soft tick whenever a lane settles, whether it was reached by swiping or through the dial.
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.drop(1).collect { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    }

    // Nearest lane to the (fractional) pager position; only changes at the halfway point of a swipe.
    val selected by remember { derivedStateOf { (pager.currentPage + pager.currentPageOffsetFraction).roundToInt().coerceIn(0, lanes.size - 1) } }
    val stats = lanes.map { l -> s?.let { statsOf(l, it) } ?: LaneStats(0, 0) }
    val summaries = lanes.mapIndexed { i, l -> LaneText.summary(stats[i], l.optional, l.emptySummary, l.doneSuffix) }
    val dialItems = lanes.mapIndexed { i, l -> LaneDialItem(l.icon, sectionPalette(l.section, dark).accent, l.label, stats[i].fraction) }
    val accent by animateColorAsState(sectionPalette(lanes[selected].section, dark).accent, tween(250), label = "tasksAccent")
    fun goTo(index: Int) {
        scope.launch { pager.animateScrollToPage(index, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) }
    }

    Column(modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("TASKS", style = DfType.label, color = Df.colors.textTertiary)
                Spacer(Modifier.height(2.dp))
                Crossfade(targetState = selected, animationSpec = tween(220), label = "laneTitle") { index ->
                    Column {
                        Text(
                            lanes[index].label, style = DfType.display, color = Df.colors.textPrimary,
                            modifier = Modifier.semantics { heading() },
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(summaries[index], style = DfType.bodyMedium, color = accent)
                    }
                }
            }
            LaneDial(
                items = dialItems,
                position = { pager.currentPage + pager.currentPageOffsetFraction },
                hub = LaneText.hub(stats[selected]),
                description = "Switch lane. Showing ${lanes[selected].label}. ${summaries[selected]}.",
                onSelect = ::goTo,
                onNext = { goTo(LaneDialMath.next(selected, lanes.size)) },
            )
        }

        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            beyondViewportPageCount = 0,
            key = { lanes[it].name },
        ) { page ->
            val lane = lanes[page]
            SectionTheme(lane.section) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            // Neighbouring lanes dim and shrink a touch while you swipe.
                            val away = abs(pager.currentPage + pager.currentPageOffsetFraction - page).coerceIn(0f, 1f)
                            alpha = 1f - 0.4f * away
                            val scale = 1f - 0.04f * away
                            scaleX = scale
                            scaleY = scale
                        },
                ) {
                    if (s != null) {
                        LaneList(lane, s, vm, bottomPadding, onEditTask, onNewTask, onEditHabit, onNewHabit)
                    }
                }
            }
        }
    }
}

private fun statsOf(lane: Lane, s: TasksUi): LaneStats = when (val kind = lane.taskKind) {
    null -> s.habits.filter { it.dueToday }.let { due -> LaneStats(due.count { it.done }, due.size) }
    else -> s.lane(kind).let { tasks -> LaneStats(tasks.count { it.done }, tasks.size) }
}

@Composable
private fun LaneList(
    lane: Lane,
    s: TasksUi,
    vm: TasksViewModel,
    bottomPadding: Dp,
    onEditTask: (Long, TaskKind) -> Unit,
    onNewTask: (TaskKind) -> Unit,
    onEditHabit: (Long) -> Unit,
    onNewHabit: () -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (lane) {
            Lane.FOUNDATION -> foundationLane(s, vm, onEditHabit, onNewHabit)
            Lane.IMPORTANT -> importantLane(s, vm, onEditTask, onNewTask)
            Lane.NORMAL -> normalLane(s, vm, onEditTask, onNewTask)
            Lane.EXTRA -> extraLane(s, vm, onEditTask, onNewTask)
        }
    }
}

// ---- shared bits ----

@Composable
private fun SectionHint(text: String) {
    Text(text.uppercase(), style = DfType.label, color = Df.colors.textTertiary, modifier = Modifier.padding(top = 8.dp, start = 4.dp))
}

@Composable
private fun EmptyLine(text: String) {
    Text(text, style = DfType.body, color = Df.colors.textSecondary, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp))
}

@Composable
private fun AddButton(label: String, onClick: () -> Unit) {
    val p = Df.section
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .pressable(onClick = onClick)
            .glass(RoundedCornerShape(16.dp), tint = p.accent)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Rounded.Add, null, tint = p.accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = DfType.bodyMedium, color = p.accent)
    }
}

// ---- lanes ----

private fun LazyListScope.foundationLane(
    s: TasksUi, vm: TasksViewModel, onEdit: (Long) -> Unit, onNew: () -> Unit,
) {
    if (s.habits.isEmpty()) item {
        EmptyState(Icons.Rounded.LocalFireDepartment, "No habits yet", "Add the first one you never want to skip.", Modifier.padding(vertical = 20.dp))
    }
    item {
        ReorderableColumn(
            items = s.habits, idOf = { it.id },
            onReorder = { vm.reorderHabits(it.map { h -> h.id }) },
        ) { habit, handle, _ ->
            Box(Modifier.padding(bottom = 10.dp)) {
                HabitRow(
                    habit = habit,
                    onToggle = { vm.toggleHabit(habit.id) },
                    onOpen = { onEdit(habit.id) },
                    handle = handle,
                    menu = listOf(
                        MenuAction("Edit") { onEdit(habit.id) },
                    ) + (if (habit.timerSeconds != null) listOf(MenuAction("Start timer (${habit.timerSeconds / 60} min)") { vm.startHabitTimer(habit) }) else emptyList()) + listOf(
                        MenuAction("Remove from routine", destructive = true) { vm.archiveHabit(habit.id) },
                    ),
                )
            }
        }
    }
    item { AddButton("New habit", onNew) }
}

private fun LazyListScope.importantLane(
    s: TasksUi, vm: TasksViewModel, onEdit: (Long, TaskKind) -> Unit, onNew: (TaskKind) -> Unit,
) {
    val all = s.lane(TaskKind.IMPORTANT)
    val decide = all.filter { it.overdue && it.rolloverPolicy == com.dayflow.app.domain.model.RolloverPolicy.ASK }
    val rest = (all - decide.toSet()).sortedWith(compareBy<TaskItem> { it.done }.thenBy { it.startMinute ?: Int.MAX_VALUE })
    val upcoming = s.upcoming(TaskKind.IMPORTANT)

    if (decide.isNotEmpty()) {
        item { SectionHint("Needs a decision") }
        items(decide.size) { i ->
            val t = decide[i]
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TaskRow(t, s.today, { vm.toggleTask(t.id) }, { onEdit(t.id, t.kind) }, taskMenu(t, vm, onEdit))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DecisionButton("Move to today", Modifier.weight(1f)) { vm.moveToToday(t.id) }
                    DecisionButton("Let it go", Modifier.weight(1f)) { vm.drop(t.id) }
                }
            }
        }
    }
    item { SectionHint("Today") }
    if (rest.isEmpty()) item {
        if (decide.isEmpty()) {
            EmptyState(Icons.Rounded.Flag, "Nothing critical today", "Add the one thing that deserves serious attention.", Modifier.padding(vertical = 20.dp))
        } else {
            EmptyLine("Nothing else critical today.")
        }
    }
    items(rest.size) { i ->
        val t = rest[i]
        TaskRow(t, s.today, { vm.toggleTask(t.id) }, { onEdit(t.id, t.kind) }, taskMenu(t, vm, onEdit))
    }
    if (upcoming.isNotEmpty()) {
        item { SectionHint("Upcoming") }
        items(upcoming.size) { i ->
            val t = upcoming[i]
            TaskRow(t, s.today, { vm.toggleTask(t.id) }, { onEdit(t.id, t.kind) }, taskMenu(t, vm, onEdit), showDate = true)
        }
    }
    item { AddButton("New important task") { onNew(TaskKind.IMPORTANT) } }
}

private fun LazyListScope.normalLane(
    s: TasksUi, vm: TasksViewModel, onEdit: (Long, TaskKind) -> Unit, onNew: (TaskKind) -> Unit,
) {
    val all = s.lane(TaskKind.NORMAL)
    val open = all.filter { !it.done }
    val done = all.filter { it.done }
    val upcoming = s.upcoming(TaskKind.NORMAL)

    item { InlineAdd(onAdd = vm::addNormal) }
    if (all.isEmpty()) item {
        EmptyState(Icons.Rounded.TaskAlt, "No targets yet", "Type one above and press Enter.", Modifier.padding(vertical = 20.dp))
    }
    if (open.isNotEmpty()) {
        item {
            ReorderableColumn(
                items = open, idOf = { it.id },
                onReorder = { vm.reorderTasks(it.map { t -> t.id }) },
            ) { t, handle, _ ->
                Box(Modifier.padding(bottom = 10.dp)) {
                    TaskRow(t, s.today, { vm.toggleTask(t.id) }, { onEdit(t.id, t.kind) }, taskMenu(t, vm, onEdit), handle = handle)
                }
            }
        }
    }
    if (done.isNotEmpty()) {
        item { SectionHint("Completed") }
        items(done.size) { i ->
            val t = done[i]
            TaskRow(t, s.today, { vm.toggleTask(t.id) }, { onEdit(t.id, t.kind) }, taskMenu(t, vm, onEdit))
        }
    }
    if (upcoming.isNotEmpty()) {
        item { SectionHint("Upcoming") }
        items(upcoming.size) { i ->
            val t = upcoming[i]
            TaskRow(t, s.today, { vm.toggleTask(t.id) }, { onEdit(t.id, t.kind) }, taskMenu(t, vm, onEdit), showDate = true)
        }
    }
    item { AddButton("New target with details") { onNew(TaskKind.NORMAL) } }
}

private fun LazyListScope.extraLane(
    s: TasksUi, vm: TasksViewModel, onEdit: (Long, TaskKind) -> Unit, onNew: (TaskKind) -> Unit,
) {
    val all = s.lane(TaskKind.EXTRA)
    val open = all.filter { !it.done }
    val done = all.filter { it.done }
    val upcoming = s.upcoming(TaskKind.EXTRA)

    item { Text("Optional. Never counts against your day.", style = DfType.bodyMedium, color = Df.colors.textSecondary, modifier = Modifier.padding(start = 4.dp)) }
    if (all.isEmpty()) item {
        EmptyState(Icons.Rounded.AutoAwesome, "Nothing here yet", "Add something exciting to try.", Modifier.padding(vertical = 20.dp))
    }
    items(open.size) { i ->
        val t = open[i]
        TaskRow(t, s.today, { vm.toggleTask(t.id) }, { onEdit(t.id, t.kind) }, taskMenu(t, vm, onEdit))
    }
    if (done.isNotEmpty()) {
        item { SectionHint("Achieved · ${done.size}") }
        items(done.size) { i ->
            val t = done[i]
            TaskRow(t, s.today, { vm.toggleTask(t.id) }, { onEdit(t.id, t.kind) }, taskMenu(t, vm, onEdit))
        }
    }
    if (upcoming.isNotEmpty()) {
        item { SectionHint("Moved to later") }
        items(upcoming.size) { i ->
            val t = upcoming[i]
            TaskRow(t, s.today, { vm.toggleTask(t.id) }, { onEdit(t.id, t.kind) }, taskMenu(t, vm, onEdit), showDate = true)
        }
    }
    item { AddButton("New extra target") { onNew(TaskKind.EXTRA) } }
}

@Composable
private fun DecisionButton(label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(50))
            .background(Df.section.soft)
            .pressable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = DfType.bodySmall, color = Df.section.accent) }
}

/** Row actions depend on the lane: promote/demote, move, make habit, drop. */
private fun taskMenu(t: TaskItem, vm: TasksViewModel, onEdit: (Long, TaskKind) -> Unit): List<MenuAction> = buildList {
    add(MenuAction("Edit") { onEdit(t.id, t.kind) })
    val timerMin = t.timerSeconds?.div(60) ?: t.estimateMin
    if (!t.done && timerMin != null) add(MenuAction("Start timer ($timerMin min)") { vm.startTaskTimer(t) })
    if (!t.done) add(MenuAction("Move to tomorrow") { vm.moveToTomorrow(t.id) })
    if (t.overdue) add(MenuAction("Move to today") { vm.moveToToday(t.id) })
    when (t.kind) {
        TaskKind.EXTRA -> {
            add(MenuAction("Promote to Important") { vm.promote(t.id, TaskKind.IMPORTANT) })
            add(MenuAction("Promote to Target") { vm.promote(t.id, TaskKind.NORMAL) })
        }
        TaskKind.NORMAL -> {
            add(MenuAction("Promote to Important") { vm.promote(t.id, TaskKind.IMPORTANT) })
            add(MenuAction("Make it a daily habit") { vm.toHabit(t.id) })
        }
        TaskKind.IMPORTANT -> add(MenuAction("Move to Targets") { vm.promote(t.id, TaskKind.NORMAL) })
    }
    add(MenuAction("Drop it", destructive = true) { vm.drop(t.id) })
}
