package app.sprout.habits.ui.today

import androidx.compose.ui.layout.LastBaseline
import androidx.compose.runtime.SideEffect
import app.sprout.habits.ui.components.EmptyState
import app.sprout.habits.ui.components.SectionHeader
import app.sprout.habits.ui.components.SectionGapAbove
import app.sprout.habits.ui.theme.CardContentGap
import app.sprout.habits.ui.theme.CardPadding
import app.sprout.habits.ui.theme.CardShape
import app.sprout.habits.ui.theme.FabMargin
import app.sprout.habits.ui.theme.FabShape
import app.sprout.habits.ui.theme.IconSize
import app.sprout.habits.ui.theme.SectionGap
import app.sprout.habits.ui.theme.SnackbarLift
import app.sprout.habits.ui.theme.SnackbarSideMargin
import app.sprout.habits.ui.theme.Space12
import app.sprout.habits.ui.theme.Space4
import app.sprout.habits.ui.theme.Space8
import app.sprout.habits.ui.theme.CardGap
import app.sprout.habits.ui.theme.FabListEndPadding
import app.sprout.habits.ui.theme.ScreenPadding
import app.sprout.habits.ui.theme.TabHeaderPadding
import app.sprout.habits.ui.components.PendingUndoHost
import androidx.compose.runtime.setValue
import app.sprout.habits.ui.theme.AsusualType
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalScrollCaptureInProgress
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sprout.habits.BuildConfig
import androidx.compose.runtime.getValue
import app.sprout.habits.R
import app.sprout.habits.ui.components.BarSegment
import app.sprout.habits.ui.components.SegmentBar
import app.sprout.habits.ui.components.HeaderIconButton
import app.sprout.habits.ui.components.TabHeader
import app.sprout.habits.support.SupportPromptSheet
import app.sprout.habits.ui.openUrl
import app.sprout.habits.data.update.PlayReview
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import app.sprout.habits.domain.DayOutcome
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun TodayScreen(
    viewModel: TodayViewModel,
    onAddHabit: () -> Unit,
    onOpenHabit: (Long) -> Unit,
    /** Habit to preselect (0 = none) and the epoch day shown. */
    onAddNote: (epochDay: Long) -> Unit,
    /** The first days' "Want more?" card; null once it was answered. */
    featuresCard: (@Composable () -> Unit)? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshToday()
        viewModel.maybeShowSupportPrompt()
    }
    val showSupport by viewModel.supportPrompt.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val reviewScope = rememberCoroutineScope()
    if (showSupport) {
        SupportPromptSheet(
            showRate = BuildConfig.PLAY_LISTED,
            showSponsor = !BuildConfig.PLAY_STORE,
            // Google Play's rating card over the app; the store listing if Play can't show it.
            onRate = {
                viewModel.supportPromptClosed(dismissed = false)
                reviewScope.launch {
                    val activity = context.findActivity()
                    if (activity == null || !PlayReview.launch(activity)) openUrl(context, BuildConfig.PLAY_STORE_URL)
                }
            },
            onStar = { openUrl(context, BuildConfig.REPO_URL); viewModel.supportPromptClosed(dismissed = false) },
            onSponsor = { openUrl(context, BuildConfig.SPONSOR_URL); viewModel.supportPromptClosed(dismissed = false) },
            onLater = { viewModel.supportPromptClosed(dismissed = true) },
        )
    }
    DayLogHost(viewModel.logger, snackbar)
    PendingUndoHost(snackbar)
    Box(Modifier.fillMaxSize()) {
        TodayContent(
            state,
            onSelectDay = viewModel::select,
            onAddHabit = onAddHabit,
            onDone = viewModel::markDone,
            onSkip = viewModel::markSkipped,
            onUndo = viewModel::resetDay,
            onToggle = viewModel::toggleDone,
            onLongPress = viewModel::openLogSheet,
            onOpen = onOpenHabit,
            onStopTimer = viewModel::stopTimer,
            featuresCard = featuresCard,
        )
        val addNote = stringResource(R.string.add_note)
        // Lift the button above the Undo snackbar while it shows, so the two never overlap.
        val fabLift by animateDpAsState(if (snackbar.currentSnackbarData != null) SnackbarLift else 0.dp, label = "fabLift")
        // Hidden during a long screenshot, or it would be stamped into every captured frame.
        if (state.habits.isNotEmpty() && !LocalScrollCaptureInProgress.current) {
            ExtendedFloatingActionButton(
                // New note picks the habit, the same way as the Journal's Add note.
                onClick = { onAddNote(state.selectedDate.toEpochDay()) },
                icon = { Icon(painterResource(R.drawable.ic_habit_pen), contentDescription = null, modifier = Modifier.size(IconSize)) },
                text = { Text(stringResource(R.string.add_note), style = AsusualType.label) },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = FabShape,
                modifier = Modifier.align(Alignment.BottomEnd).padding(FabMargin).padding(bottom = fabLift).semantics { contentDescription = addNote },
            )
        }
        UndoSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(horizontal = SnackbarSideMargin))
    }
}

@Composable
private fun TodayContent(
    state: TodayUiState,
    onSelectDay: (LocalDate) -> Unit,
    onAddHabit: () -> Unit,
    onDone: (Long) -> Unit,
    onSkip: (Long) -> Unit,
    onUndo: (Long) -> Unit,
    onToggle: (Long) -> Unit,
    onLongPress: (Long) -> Unit,
    onOpen: (Long) -> Unit,
    onStopTimer: () -> Unit,
    featuresCard: (@Composable () -> Unit)?,
) {
    // The header stays put while the list scrolls under it, so its buttons are always in reach.
    Column(Modifier.fillMaxSize()) {
    Box(Modifier.padding(TabHeaderPadding)) {
 Header(state, onAddHabit) 
    }
    if (!state.loading && state.habits.isEmpty()) {
        NothingToday(state, onAddHabit, Modifier.weight(1f))
        return@Column
    }
    val listState = rememberLazyListState()
    // A logged card moves down to the done ones. The list would follow it if it was the first one
    // on screen, so it is told to stay where it is.
    val order = remember(state.sections) { state.sections.flatMap { section -> section.habits.map { it.id } } }
    val shownOrder = remember { mutableListOf<Long>() }
    if (shownOrder != order) {
        val moved = shownOrder.isNotEmpty() && shownOrder.toSet() == order.toSet()
        SideEffect {
            shownOrder.clear()
            shownOrder.addAll(order)
            if (moved) listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
    }
    LazyColumn(
        Modifier.weight(1f).fillMaxWidth(),
        state = listState,
        contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = FabListEndPadding),
        verticalArrangement = Arrangement.spacedBy(CardGap),
    ) {
        // Nothing until the first data is in, or the app opens on a "0% of today" card that
        // is replaced a moment later.
        if (state.loading) return@LazyColumn
        // Nothing to score on a day with only rest days and open limits.
        if (state.habits.any { it.counted }) item(key = "score") { ScoreCard(state) }
        if (featuresCard != null) item(key = "features") {
            // The score card already leaves 16 dp under itself; the habits get the same.
            Box(Modifier.padding(bottom = SectionGap - CardGap)) { featuresCard() }
        }
        state.sections.forEachIndexed { index, section ->
        if (section.title != null) item(key = "section-${section.key}") {
            // The list already leaves 8 dp, and 16 dp under the score card.
            SectionHeader(section.title, Modifier.padding(top = SectionGapAbove - if (index == 0) SectionGap else CardGap), meta = section.meta)
        }
        items(section.habits, key = { it.id }) { habit ->
            SwipeableHabitCard(
                habit,
                onStopTimer = onStopTimer,
                onDone = { onDone(habit.id) },
                onSkip = { onSkip(habit.id) },
                onUndo = { onUndo(habit.id) },
                onToggle = { onToggle(habit.id) },
                onLongPress = { onLongPress(habit.id) },
                onClick = { onOpen(habit.id) },
                modifier = Modifier.animateItem(),
            )
        }
        }
    }
    }
}

@Composable
private fun Header(state: TodayUiState, onAddHabit: () -> Unit) {
    TabHeader(
        title = if (state.isToday) stringResource(R.string.today) else state.selectedDate.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()),
        subtitle = state.dateLabel,
    ) {
        HeaderIconButton(R.drawable.ic_plus, stringResource(R.string.new_habit), onClick = onAddHabit)
    }
}

@Composable
private fun ScoreCard(state: TodayUiState) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            // With the list's 8 dp, 16 dp from the score card to the habits (a section without a header).
            .padding(bottom = SectionGap - CardGap)
            .background(colors.surfaceContainerLowest, CardShape)
            .padding(CardPadding),
        verticalArrangement = Arrangement.spacedBy(CardContentGap),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(stringResource(R.string.percent, state.scorePercent), style = AsusualType.score, color = colors.onSurface, modifier = Modifier.alignBy(LastBaseline))
            Spacer(Modifier.width(Space8))
            Text(
                stringResource(if (state.isToday) R.string.of_today else R.string.of_the_day),
                style = AsusualType.supporting,
                color = colors.onSurfaceVariant,
                modifier = Modifier.alignBy(LastBaseline),
            )
            Spacer(Modifier.width(Space12))
            // Takes the rest of the row and wraps at large text sizes.
            Text(
                summary(state),
                style = AsusualType.supporting,
                color = colors.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                modifier = Modifier.weight(1f).alignBy(LastBaseline),
            )
        }
        val summary = summary(state)
        Segments(state.habits.filter { it.counted }, Modifier.semantics { contentDescription = summary })
    }
}

/** "1 done · 2 partial · 3 left"; each count stays on one line with its word when text wraps. */
@Composable
private fun summary(state: TodayUiState): String = buildList {
    add(pluralStringResource(R.plurals.count_done, state.doneCount, state.doneCount))
    if (state.partialCount > 0) add(pluralStringResource(R.plurals.count_partial, state.partialCount, state.partialCount))
    if (state.openCount > 0) add(pluralStringResource(R.plurals.count_left, state.openCount, state.openCount))
}.joinToString(" · ")

/** One bar per habit: solid when done, part-filled when partial, faint when skipped. */
@Composable
private fun Segments(habits: List<HabitRowUi>, modifier: Modifier = Modifier) {
    SegmentBar(
        habits.map {
            val fill = when (it.outcome) {
                DayOutcome.DONE -> 1f
                DayOutcome.PARTIAL -> it.progress
                else -> 0f
            }
            BarSegment(it.hue, fill, skipped = it.outcome == DayOutcome.SKIP)
        },
        modifier,
    )
}

/** No habits at all, every habit paused, or a day with nothing due. */
@Composable
private fun NothingToday(state: TodayUiState, onAddHabit: () -> Unit, modifier: Modifier) = when {
    !state.hasHabits -> EmptyState(
        R.drawable.ic_nav_habits,
        stringResource(R.string.today_none_title),
        stringResource(R.string.today_none_text),
        modifier,
        action = stringResource(R.string.add_habit),
        onAction = onAddHabit,
    )
    state.allPaused -> EmptyState(
        R.drawable.ic_pause,
        stringResource(R.string.everything_paused),
        state.backOn?.let { stringResource(R.string.everything_paused_until, it) } ?: stringResource(R.string.everything_paused_open),
        modifier,
    )
    else -> EmptyState(R.drawable.ic_nav_today, stringResource(R.string.today_empty), stringResource(R.string.today_empty_hint), modifier)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
