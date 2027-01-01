package app.sprout.habits.ui.nav

import app.sprout.habits.ui.more.JournalSettingsScreen
import app.sprout.habits.ui.more.HabitOptionsScreen
import app.sprout.habits.ui.today.MakeItYoursSheet
import app.sprout.habits.data.Feature
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import app.sprout.habits.ui.today.FeaturesCard
import app.sprout.habits.ui.today.showsFeaturesCard
import app.sprout.habits.ui.more.HowToScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sprout.habits.ui.theme.AutoSizeStep
import app.sprout.habits.ui.theme.IconSize
import app.sprout.habits.ui.theme.NavLabelMinSize
import app.sprout.habits.ui.theme.AsusualType
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.BasicText
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavBackStackEntry
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.sprout.habits.ui.detail.HabitDetailScreen
import app.sprout.habits.ui.detail.HabitDetailViewModel
import app.sprout.habits.ui.edit.EditHabitScreen
import app.sprout.habits.ui.insights.InsightsScreen
import app.sprout.habits.ui.insights.InsightsViewModel
import app.sprout.habits.ui.note.WriteNoteScreen
import app.sprout.habits.ui.note.WriteNoteViewModel
import app.sprout.habits.ui.journal.JournalScreen
import app.sprout.habits.ui.journal.JournalViewModel
import app.sprout.habits.ui.habits.HabitsScreen
import app.sprout.habits.ui.habits.HabitsViewModel
import app.sprout.habits.ui.manage.ManageHabitsScreen
import app.sprout.habits.ui.manage.ManageHabitsViewModel
import app.sprout.habits.ui.edit.EditHabitViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.sprout.habits.AppContainer
import app.sprout.habits.data.Settings
import app.sprout.habits.ui.more.AboutScreen
import app.sprout.habits.ui.more.BackupRestoreScreen
import app.sprout.habits.ui.more.RemindersAlarmsScreen
import app.sprout.habits.ui.more.LicencesScreen
import app.sprout.habits.ui.more.MoreScreen
import app.sprout.habits.R
import kotlinx.coroutines.launch
import app.sprout.habits.ui.components.CappedFontScale
import app.sprout.habits.ui.today.TodayScreen
import app.sprout.habits.ui.today.TodayViewModel
import java.time.LocalDate
import kotlin.reflect.KClass

private enum class Tab(val route: Any, val routeClass: KClass<*>, @StringRes val label: Int, @DrawableRes val icon: Int, @DrawableRes val iconOn: Int) {
    TODAY(TodayRoute, TodayRoute::class, R.string.today, R.drawable.ic_nav_today, R.drawable.ic_nav_today_on),
    HABITS(HabitsRoute, HabitsRoute::class, R.string.nav_habits, R.drawable.ic_nav_habits, R.drawable.ic_nav_habits_on),
    JOURNAL(JournalRoute, JournalRoute::class, R.string.journal_title, R.drawable.ic_nav_journal, R.drawable.ic_nav_journal_on),
    INSIGHTS(InsightsRoute, InsightsRoute::class, R.string.nav_insights, R.drawable.ic_nav_insights, R.drawable.ic_nav_insights_on),
    MORE(MoreRoute, MoreRoute::class, R.string.tab_more, R.drawable.ic_nav_more, R.drawable.ic_nav_more_on),
}

@Composable
fun AsusualNavHost(
    container: AppContainer,
    settings: Settings,
    link: AppLink?,
    onLinkHandled: () -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    fun openTab(tab: Tab) = navController.navigate(tab.route) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
    LaunchedEffect(link) {
        when (link) {
            null -> return@LaunchedEffect
            // A deleted habit (old widget, old notification, made-up link) opens nothing.
            is AppLink.Habit -> if (container.repository.getHabit(link.id) != null) {
                navController.navigate(HabitDetailRoute(link.id)) { launchSingleTop = true }
            }
            AppLink.NewNote -> navController.navigate(WriteNoteRoute(epochDay = LocalDate.now().toEpochDay())) { launchSingleTop = true }
            is AppLink.NoteFor -> if (container.repository.getHabit(link.habitId) != null) {
                navController.navigate(WriteNoteRoute(habitId = link.habitId, epochDay = link.day)) { launchSingleTop = true }
            }
            AppLink.NewHabit -> navController.navigate(EditHabitRoute()) { launchSingleTop = true }
            is AppLink.OpenTab -> Tab.entries.firstOrNull { it.name.equals(link.tab, ignoreCase = true) }?.let {
                // Pages over the tab go first, or the tab would come back with them on top. A note or
                // habit being written stays, so nothing typed is lost.
                while (navController.currentBackStackEntry?.let { entry -> !entry.isTab() && !entry.isForm() } == true && navController.popBackStack()) Unit
                openTab(it)
            }
        }
        onLinkHandled()
    }
    // These three belong to the activity, not to their page, so they can load while Today is on
    // screen: a tab opened for the first time then shows its content at once, not a moment later.
    val activity = LocalActivity.current as ComponentActivity
    val habitsVm = viewModel(activity) { HabitsViewModel(container.repository, container.settings, container.strings) }
    val journalVm = viewModel(activity) { JournalViewModel(container.repository, container.settings, container.strings) }
    val insightsVm = viewModel(activity) { InsightsViewModel(container.repository, container.settings, container.strings) }
    LaunchedEffect(Unit) {
        delay(PRELOAD_AFTER_MS)
        // One value each is enough: it stays until the tab is opened and listens itself.
        listOf(habitsVm.week, journalVm.state, insightsVm.state).forEach { state -> state.first { it != null } }
    }
    val currentTab = Tab.entries.firstOrNull { tab -> destination?.hierarchy?.any { it.hasRoute(tab.routeClass) } == true }

    // The bar overlays the content so it can slide away on full-screen pages without making the
    // screen underneath jump; tab screens reserve room for it themselves (TabFrame).
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    Box(Modifier.fillMaxSize()) {
        NavHost(
            navController,
            startDestination = TodayRoute,
            // Sideways, 3-button navigation and the camera cutout are at the sides: no screen goes under them.
            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            // Between tabs: the new one fades in quickly over the old one, which stays opaque under
            // it, so the page never blinks (the other way round on back). Into and out of a page opened from a tab: Material's
            // shared-axis motion, a short slide with a fade, reversed on back.
            enterTransition = { if (initialState.isTab() && targetState.isTab()) fadeIn(tween(TAB_MS, easing = LinearOutSlowInEasing)) else forwardIn() },
            exitTransition = { if (initialState.isTab() && targetState.isTab()) fadeOut(tween(1, delayMillis = TAB_MS)) else forwardOut() },
            popEnterTransition = { if (initialState.isTab() && targetState.isTab()) EnterTransition.None else backIn() },
            popExitTransition = { if (initialState.isTab() && targetState.isTab()) fadeOut(tween(TAB_MS)) else backOut() },
        ) {
            composable<TodayRoute> {
                TabFrame {
                val vm = viewModel { TodayViewModel(container.repository, container.settings, container.strings, container.notificationUndo, container.habitTimer) }
                var makingItYours by rememberSaveable { mutableStateOf(false) }
                fun hideCard() = container.appScope.launch { container.settings.hideFeaturesCard() }
                TodayScreen(
                    vm,
                    onAddHabit = { navController.navigate(EditHabitRoute()) },
                    onOpenHabit = { id -> navController.navigate(HabitDetailRoute(id)) },
                    onAddNote = { day -> navController.navigate(WriteNoteRoute(epochDay = day)) },
                    featuresCard = if (!showsFeaturesCard(settings, System.currentTimeMillis())) null else { {
                        FeaturesCard(onNotNow = { hideCard() }, onLook = { makingItYours = true })
                    } },
                )
                if (makingItYours) {
                    val habits by remember { container.repository.observeHabits() }.collectAsStateWithLifecycle(emptyList())
                    MakeItYoursSheet(
                        settings.features, habits, container.health.available,
                        onChange = { feature, on -> container.appScope.launch { container.settings.setFeature(feature, on) } },
                        onDismiss = { makingItYours = false; hideCard() },
                    )
                }
                }
            }
            composable<WriteNoteRoute> { entry ->
                val route = entry.toRoute<WriteNoteRoute>()
                val vm = viewModel {
                    WriteNoteViewModel(
                        container.repository, route.noteId, route.habitId, route.epochDay.takeIf { it >= 0 }, createSavedStateHandle(),
                        container.settings.settings.map { it.suggestionsClearedAt }.distinctUntilChanged(),
                        container.actions,
                    )
                }
                WriteNoteScreen(vm, settings.weekStart, settings.writingSuggestions, onClose = { navController.popBackStack() })
            }
            composable<EditHabitRoute> { entry ->
                val id = entry.toRoute<EditHabitRoute>().habitId
                val vm = viewModel { EditHabitViewModel(container.repository, container.settings, id, container.actions) }
                EditHabitScreen(
                    vm,
                    health = container.health,
                    onClose = {
                        navController.popBackStack()
                        // A habit just set to fill in from Health Connect gets its amount at once.
                        container.appScope.launch { container.health.sync() }
                    },
                    // The habit's detail page has nothing left to show, so it closes too.
                    onDeleted = {
                        if (!navController.popBackStack<HabitDetailRoute>(inclusive = true)) navController.popBackStack()
                    },
                )
            }
            composable<HabitsRoute> {
                TabFrame {
                HabitsScreen(
                    habitsVm,
                    onAddHabit = { navController.navigate(EditHabitRoute()) },
                    onManage = { navController.navigate(ManageHabitsRoute) },
                    onOpenHabit = { id -> navController.navigate(HabitDetailRoute(id)) },
                )
                }
            }
            composable<HabitDetailRoute> { entry ->
                val id = entry.toRoute<HabitDetailRoute>().habitId
                // Keyed: a link to another habit while one is open reuses this entry.
                val vm = viewModel(key = "habit-$id") { HabitDetailViewModel(container.repository, container.settings, container.strings, id) }
                HabitDetailScreen(
                    vm,
                    onBack = { navController.popBackStack() },
                    onEdit = { navController.navigate(EditHabitRoute(id)) },
                    onAddNote = { navController.navigate(WriteNoteRoute(habitId = id)) },
                    onOpenNote = { noteId -> navController.navigate(WriteNoteRoute(noteId = noteId)) },
                    onSeeAllNotes = { navController.navigate(JournalRoute) { launchSingleTop = true } },
                )
            }
            composable<ManageHabitsRoute> {
                val vm = viewModel { ManageHabitsViewModel(container.repository) }
                ManageHabitsScreen(
                    vm,
                    onEdit = { id -> navController.navigate(EditHabitRoute(id)) },
                    onClose = { navController.popBackStack() },
                )
            }
            composable<JournalRoute> {
                // "See all" on a habit opens every note, whatever the Journal tab is filtered by.
                val fromHabit = rememberSaveable { navController.previousBackStackEntry?.destination?.hasRoute<HabitDetailRoute>() == true }
                val vm = if (fromHabit) viewModel { JournalViewModel(container.repository, container.settings, container.strings) } else journalVm
                TabFrame {
                JournalScreen(
                    vm,
                    weekStart = settings.weekStart,
                    onAddNote = { navController.navigate(WriteNoteRoute()) },
                    onOpenNote = { id -> navController.navigate(WriteNoteRoute(noteId = id)) },
                    onWriteAbout = { id -> navController.navigate(WriteNoteRoute(habitId = id)) },
                )
                }
            }
            composable<InsightsRoute> {
                TabFrame {
                InsightsScreen(insightsVm, settings.weekStart, onOpenHabit = { id -> navController.navigate(HabitDetailRoute(id)) })
                }
            }
            composable<MoreRoute> {
                TabFrame {
                MoreScreen(
                    settings,
                    container.settings,
                    container.drive,
                    onOpenBackup = { navController.navigate(BackupRoute) },
                    onOpenHabitOptions = { navController.navigate(HabitOptionsRoute) },
                    onOpenAlarms = { navController.navigate(RemindersAlarmsRoute) },
                    onOpenJournal = { navController.navigate(JournalSettingsRoute) },
                    onOpenAbout = { navController.navigate(AboutRoute) },
                    onOpenHowTo = { navController.navigate(HowToRoute) },
                )
                }
            }
            composable<BackupRoute> {
                BackupRestoreScreen(settings, container.settings, container.backup, container.drive, onBack = { navController.popBackStack() })
            }
            composable<HabitOptionsRoute> {
                val habits by remember { container.repository.observeHabits() }.collectAsStateWithLifecycle(emptyList())
                HabitOptionsScreen(
                    settings,
                    habits,
                    health = container.health.available,
                    onWeekStart = { day -> container.appScope.launch { container.settings.setWeekStart(day) } },
                    onChange = { feature, on -> container.appScope.launch { container.settings.setFeature(feature, on) } },
                    onBack = { navController.popBackStack() },
                )
            }
            composable<JournalSettingsRoute> { JournalSettingsScreen(settings, container.settings, onBack = { navController.popBackStack() }) }
            composable<RemindersAlarmsRoute> {
                val habits by remember { container.repository.observeHabits() }.collectAsStateWithLifecycle(emptyList())
                RemindersAlarmsScreen(settings, container.settings, habits, onBack = { navController.popBackStack() })
            }
            composable<AboutRoute> {
                val habits by remember { container.repository.observeHabits() }.collectAsStateWithLifecycle(emptyList())
                AboutScreen(
                    container.updates, container.playUpdates, container.drive, container.health, settings.driveAccount, habits,
                    onOpenBackup = { navController.navigate(BackupRoute) },
                    onBack = { navController.popBackStack() },
                    onOpenLicences = { navController.navigate(LicencesRoute) },
                )
            }
            composable<HowToRoute> { HowToScreen(container.drive.enabled, container.health.available && Feature.HEALTH in settings.features, onBack = { navController.popBackStack() }) }
            composable<LicencesRoute> { LicencesScreen(onBack = { navController.popBackStack() }) }
        }
        AnimatedVisibility(
            visible = currentTab != null,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(250)) { it } + fadeIn(tween(250)),
            exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(200)),
        ) {
            // Keeps showing the last tab while the bar slides out.
            var lastTab by remember { mutableStateOf(Tab.TODAY) }
            if (currentTab != null) lastTab = currentTab
            // The bar answers the tap in the next frame, before the tab's screen is composed: waiting
            // for the screen made the icon change late (user, 2026-12-24).
            var tapped by remember { mutableStateOf<Tab?>(null) }
            val scope = rememberCoroutineScope()
            LaunchedEffect(currentTab, tapped) { if (tapped == currentTab) tapped = null }
            AsusualNavigationBar(tapped ?: lastTab) { tab ->
                tapped = tab
                scope.launch {
                    // Two frames: the first one draws the bar.
                    repeat(2) { withFrameNanos {} }
                    // Only the last of several quick taps.
                    if (tapped == tab || tapped == null) openTab(tab)
                }
            }
        }
    }
    }
}

/** Tab screens: opaque, below the status bar and above the navigation bar. */
@Composable
private fun TabFrame(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(bottom = NAV_BAR_HEIGHT),
    ) { content() }
}

/** Material 3 navigation bar height, not counting the system navigation inset. */
private val NAV_BAR_HEIGHT = 80.dp

private fun NavBackStackEntry.isForm() = destination.hasRoute(WriteNoteRoute::class) || destination.hasRoute(EditHabitRoute::class)

private fun NavBackStackEntry.isTab() = Tab.entries.any { tab -> destination.hierarchy.any { it.hasRoute(tab.routeClass) } }

private const val MOTION_MS = 300
private const val TAB_MS = 120

/** Lets Today draw and settle before the other tabs load. */
private const val PRELOAD_AFTER_MS = 500L

/** Material's emphasized decelerate: most of the way at once, then a soft landing. */
private val Emphasized = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

private fun forwardIn() = slideInHorizontally(tween(MOTION_MS, easing = Emphasized)) { it / 8 } + fadeIn(tween(MOTION_MS / 2))
private fun forwardOut() = slideOutHorizontally(tween(MOTION_MS, easing = Emphasized)) { -it / 8 } + fadeOut(tween(MOTION_MS / 2))
private fun backIn() = slideInHorizontally(tween(MOTION_MS, easing = Emphasized)) { -it / 8 } + fadeIn(tween(MOTION_MS / 2))
private fun backOut() = slideOutHorizontally(tween(MOTION_MS, easing = Emphasized)) { it / 8 } + fadeOut(tween(MOTION_MS / 2))

@Composable
private fun AsusualNavigationBar(current: Tab, onSelect: (Tab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    // Five labels have to fit in one row; past 1.3x they would wrap mid-word.
    CappedFontScale {
    NavigationBar(containerColor = colors.surfaceContainer) {
        // The bar runs to the screen's edges, but its tabs keep in from them: without this the
        // first and last pills sat about 6 dp from the edge, against the 16 dp of every screen.
        Spacer(Modifier.width(NAV_BAR_INSET))
        Tab.entries.forEach { tab ->
            val selected = tab == current
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(tab) },
                icon = {
                    // Both are loaded from the start, so the filled one is there in the tap's own frame.
                    val on = painterResource(tab.iconOn)
                    val off = painterResource(tab.icon)
                    Icon(if (selected) on else off, contentDescription = null, Modifier.size(IconSize))
                },
                label = {
                    // Long translations ("Gewohnheiten", "Statistiques") shrink to fit instead of being cut off.
                    val style = if (selected) AsusualType.captionStrong else AsusualType.caption
                    BasicText(
                        stringResource(tab.label),
                        maxLines = 1,
                        style = style.copy(color = LocalContentColor.current),
                        autoSize = TextAutoSize.StepBased(minFontSize = NavLabelMinSize, maxFontSize = style.fontSize, stepSize = AutoSizeStep),
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = colors.onPrimaryContainer,
                    selectedTextColor = colors.onSurface,
                    indicatorColor = colors.primaryContainer,
                    unselectedIconColor = colors.onSurfaceVariant,
                    unselectedTextColor = colors.onSurface,
                ),
            )
        }
        Spacer(Modifier.width(NAV_BAR_INSET))
    }
    }
}

/** Space at each end of the nav bar, so the end pills sit about 16 dp from the screen edge. */
private val NAV_BAR_INSET = 8.dp
