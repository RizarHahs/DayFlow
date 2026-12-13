package com.dayflow.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Today
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dayflow.app.domain.model.ItemKind
import com.dayflow.app.domain.model.NewItem
import com.dayflow.app.domain.model.TaskKind
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.dayflow.app.ui.feature.insights.InsightsScreen
import com.dayflow.app.ui.feature.messages.MessageEditor
import com.dayflow.app.ui.feature.messages.MessagesScreen
import com.dayflow.app.ui.feature.review.ReviewScreen
import com.dayflow.app.ui.feature.alarm.AlarmEditor
import com.dayflow.app.ui.feature.alarm.AlarmsScreen
import com.dayflow.app.ui.feature.settings.SettingsScreen
import com.dayflow.app.ui.feature.update.UpdateCard
import com.dayflow.app.ui.feature.update.UpdateHandlers
import com.dayflow.app.ui.feature.update.UpdateScreen
import com.dayflow.app.ui.feature.update.UpdateViewModel
import androidx.compose.ui.platform.LocalContext
import com.dayflow.app.ui.feature.timer.TimerMiniBar
import com.dayflow.app.ui.feature.timer.TimerScreen
import com.dayflow.app.ui.feature.timer.TimerViewModel
import com.dayflow.app.ui.feature.editor.HabitEditor
import com.dayflow.app.ui.feature.editor.IdeaEditor
import com.dayflow.app.ui.feature.editor.RoadmapEditor
import com.dayflow.app.ui.feature.editor.TaskEditor
import com.dayflow.app.ui.feature.home.DayActions
import com.dayflow.app.ui.feature.home.HomeScreen
import com.dayflow.app.ui.feature.ideas.IdeasScreen
import com.dayflow.app.ui.feature.quick.MenuFab
import com.dayflow.app.ui.feature.quick.RadialItemSpec
import com.dayflow.app.ui.feature.quick.RadialMenu
import com.dayflow.app.ui.feature.quick.QuickAddSheet
import com.dayflow.app.ui.feature.quick.QuickKind
import com.dayflow.app.ui.feature.roadmap.RoadmapScreen
import com.dayflow.app.ui.feature.tasks.Lane
import com.dayflow.app.ui.feature.tasks.TasksScreen
import com.dayflow.app.ui.components.ambientBackground
import com.dayflow.app.ui.nav.DayflowBottomBar
import com.dayflow.app.ui.nav.Routes
import com.dayflow.app.ui.nav.Tab
import com.dayflow.app.ui.theme.Df
import com.dayflow.app.ui.theme.sectionPalette

@Composable
fun DayflowRoot(
    deepLink: String? = null,
    onDeepLinkHandled: () -> Unit = {},
    vm: DayViewModel = hiltViewModel(),
    timerVm: TimerViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val timer by timerVm.current.collectAsStateWithLifecycle()
    val attention by vm.setupAttention.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshSetup() }
    val updateVm: UpdateViewModel = hiltViewModel()
    val updateState by updateVm.state.collectAsStateWithLifecycle()
    val appContext = LocalContext.current
    LaunchedEffect(Unit) { updateVm.onAppStart() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { updateVm.onResume() }
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val onTab = route == null || Tab.entries.any { it.route == route }
    val currentTab = Tab.fromRoute(route)

    var fabExpanded by rememberSaveable { mutableStateOf(false) }
    var sheetKind by rememberSaveable { mutableStateOf<QuickKind?>(null) }
    var requestedLane by rememberSaveable { mutableStateOf<Lane?>(null) }

    fun goTab(tab: Tab) {
        fabExpanded = false
        if (tab.route != route) {
            nav.navigate(tab.route) {
                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    // Not remembered on purpose: closures must see the current route.
    val actions = run {
        DayActions(
            openRoadmap = { goTab(Tab.ROADMAP) },
            openAlarms = { nav.navigate(Routes.ALARMS) },
            openSettings = { nav.navigate(Routes.SETTINGS) },
            openMessages = { nav.navigate(Routes.MESSAGES) },
        )
    }

    // Floating bar (68dp) + gaps + FAB (60dp) + breathing room, plus the system gesture area.
    val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 176.dp
    val close: () -> Unit = { nav.popBackStack() }

    // Home has no bottom bar: it is a gateway, and the plus menu is its way into the sections.
    val barVisible = onTab && currentTab != Tab.HOME
    val fabBottom by animateDpAsState(if (barVisible) 12.dp + 68.dp + 12.dp else 24.dp, tween(260), label = "fabBottom")
    val timerBottom by animateDpAsState(if (barVisible) 12.dp + 68.dp + 10.dp else 24.dp, tween(260), label = "timerBottom")
    val dark = Df.colors.isDark

    // The plus menu: the sections you are not in, the day review, every creation shortcut, and the timer/alarm/message tools.
    val menuItems = buildList {
        Tab.entries.filter { it != Tab.HOME && it != currentTab }.forEach { tab ->
            add(RadialItemSpec(tab.label, tab.icon) { goTab(tab) })
        }
        add(RadialItemSpec("Day review", Icons.Rounded.Today) { fabExpanded = false; nav.navigate(Routes.review(vm.todayNow())) })
        listOf(QuickKind.IDEA, QuickKind.HABIT, QuickKind.IMPORTANT, QuickKind.NORMAL, QuickKind.EXTRA).forEach { kind ->
            val p = sectionPalette(kind.section, dark)
            add(RadialItemSpec(kind.label, kind.icon, p.accent, p.onAccent) { fabExpanded = false; sheetKind = kind })
        }
        add(RadialItemSpec("Timer", Icons.Rounded.Timer) { fabExpanded = false; nav.navigate(Routes.TIMER) })
        add(RadialItemSpec("Alarm", Icons.Rounded.Alarm) { fabExpanded = false; nav.navigate(Routes.alarm(0)) })
        add(RadialItemSpec("WhatsApp message", Icons.Rounded.Chat) { fabExpanded = false; nav.navigate(Routes.message(0)) })
    }
    // On the Ideas tab one tap captures an idea straight away (unchanged behaviour).
    val directKind = if (currentTab == Tab.IDEAS) QuickKind.IDEA else null

    BackHandler(enabled = fabExpanded) { fabExpanded = false }

    Box(
        Modifier
            .fillMaxSize()
            .ambientBackground()
    ) {
        NavHost(
            navController = nav,
            startDestination = Tab.HOME.route,
            enterTransition = { fadeIn(tween(220)) },
            exitTransition = { fadeOut(tween(160)) },
        ) {
            composable(Tab.HOME.route) {
                HomeScreen(
                    roadmap = state?.roadmap,
                    actions = actions,
                    setupAttention = attention,
                    menuOpen = fabExpanded,
                    banner = if (updateState.bannerVisible) {
                        {
                            UpdateCard(
                                state = updateState,
                                handlers = UpdateHandlers(
                                    update = updateVm::update, cancel = updateVm::cancel, later = updateVm::later,
                                    dismissFailure = updateVm::dismissFailure,
                                    openInstallSettings = { runCatching { appContext.startActivity(updateVm.installSettingsIntent()) } },
                                    openNotes = { nav.navigate(Routes.UPDATE) },
                                ),
                            )
                        }
                    } else null,
                )
            }
            composable(Tab.ROADMAP.route) {
                RoadmapScreen(
                    bottomPadding = bottomPadding,
                    onAdd = { nav.navigate(Routes.slot(0)) },
                    onEdit = { id -> nav.navigate(Routes.slot(id)) },
                )
            }
            composable(Tab.TASKS.route) {
                TasksScreen(
                    requestedLane = requestedLane,
                    onLaneShown = { requestedLane = null },
                    bottomPadding = bottomPadding,
                    onEditTask = { id, kind -> nav.navigate(Routes.task(id, kind)) },
                    onNewTask = { kind -> nav.navigate(Routes.task(0, kind)) },
                    onEditHabit = { id -> nav.navigate(Routes.habit(id)) },
                    onNewHabit = { nav.navigate(Routes.habit(0)) },
                )
            }
            composable(Tab.IDEAS.route) {
                IdeasScreen(bottomPadding = bottomPadding, onOpenIdea = { id -> nav.navigate(Routes.idea(id)) })
            }
            composable(Tab.INSIGHTS.route) {
                InsightsScreen(bottomPadding = bottomPadding, onOpenDay = { day -> nav.navigate(Routes.review(day)) })
            }

            val idArg = navArgument("id") { type = NavType.LongType }
            composable(Routes.HABIT, arguments = listOf(idArg)) { HabitEditor(onClose = close) }
            composable(
                Routes.TASK,
                arguments = listOf(idArg, navArgument("kind") { type = NavType.StringType }),
            ) { TaskEditor(onClose = close) }
            composable(Routes.IDEA, arguments = listOf(idArg)) { IdeaEditor(onClose = close) }
            composable(Routes.SLOT, arguments = listOf(idArg)) { RoadmapEditor(onClose = close) }
            composable(Routes.ALARM, arguments = listOf(idArg)) { AlarmEditor(onClose = close) }
            composable(Routes.ALARMS) {
                AlarmsScreen(
                    onBack = close,
                    onAdd = { nav.navigate(Routes.alarm(0)) },
                    onEdit = { id -> nav.navigate(Routes.alarm(id)) },
                    onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                )
            }
            composable(Routes.REVIEW, arguments = listOf(navArgument("day") { type = NavType.IntType })) { ReviewScreen(onBack = close) }
            composable(Routes.MESSAGES) {
                MessagesScreen(
                    onBack = close,
                    onNew = { nav.navigate(Routes.message(0)) },
                    onEdit = { id -> nav.navigate(Routes.message(id)) },
                )
            }
            composable(Routes.MESSAGE, arguments = listOf(idArg)) { MessageEditor(onClose = close) }
            composable(Routes.TIMER) { TimerScreen(timerVm, onBack = close) }
            composable(Routes.SETTINGS) { SettingsScreen(onBack = close, onOpenUpdate = { nav.navigate(Routes.UPDATE) }) }
            composable(Routes.UPDATE) { UpdateScreen(onBack = close) }
        }

        // Notification taps (e.g. the daily review reminder). Only known, well-formed routes are accepted.
        LaunchedEffect(deepLink) {
            val link = deepLink ?: return@LaunchedEffect
            if (Regex("review/-?\\d+|messages").matches(link)) nav.navigate(link) { launchSingleTop = true }
            onDeepLinkHandled()
        }

        if (onTab) {
            AnimatedVisibility(
                visible = barVisible,
                enter = fadeIn(tween(200)) + slideInVertically(tween(260)) { it / 2 },
                exit = fadeOut(tween(140)) + slideOutVertically(tween(200)) { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            ) {
                DayflowBottomBar(current = currentTab, onSelect = ::goTab)
            }

            timer?.let { t ->
                TimerMiniBar(
                    session = t, bootCount = timerVm.bootCount,
                    onOpen = { fabExpanded = false; nav.navigate(Routes.TIMER) },
                    onPause = timerVm::pause, onResume = timerVm::resume, onDismiss = timerVm::dismiss,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 88.dp, bottom = timerBottom),
                )
            }

            RadialMenu(
                expanded = fabExpanded,
                items = menuItems,
                fabBottom = fabBottom,
                onClose = { fabExpanded = false },
            )

            MenuFab(
                expanded = fabExpanded,
                onClick = {
                    if (directKind != null && !fabExpanded) sheetKind = directKind else fabExpanded = !fabExpanded
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 16.dp, bottom = fabBottom),
            )
        }
    }

    sheetKind?.let { kind ->
        QuickAddSheet(kind = kind, onDismiss = { sheetKind = null }, onSubmit = { vm.add(it) })
    }
}
