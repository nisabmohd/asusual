package app.sprout.habits.ui.detail

import app.sprout.habits.ui.components.InfoRow
import app.sprout.habits.ui.components.editable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import app.sprout.habits.ui.theme.BorderThin
import app.sprout.habits.ui.theme.Space2
import app.sprout.habits.ui.theme.AutoSizeStep
import app.sprout.habits.ui.theme.BorderThick
import app.sprout.habits.ui.theme.CalendarDaySize
import app.sprout.habits.ui.theme.CardShape
import app.sprout.habits.ui.theme.DetailTileIconSize
import app.sprout.habits.ui.theme.DetailTileShape
import app.sprout.habits.ui.theme.DetailTileSize
import app.sprout.habits.ui.theme.FabListEndPadding
import app.sprout.habits.ui.theme.FabMargin
import app.sprout.habits.ui.theme.FabShape
import app.sprout.habits.ui.theme.IconSize
import app.sprout.habits.ui.theme.IconSizeSmall
import app.sprout.habits.ui.theme.ItemGap
import app.sprout.habits.ui.theme.ScreenPadding
import app.sprout.habits.ui.theme.SectionGap
import app.sprout.habits.ui.theme.SectionHeaderInset
import app.sprout.habits.ui.theme.SnackbarLift
import app.sprout.habits.ui.theme.SnackbarSideMargin
import app.sprout.habits.ui.theme.Space12
import app.sprout.habits.ui.theme.Space20
import app.sprout.habits.ui.theme.Space4
import app.sprout.habits.ui.theme.Space8
import app.sprout.habits.ui.theme.TileTextGap
import app.sprout.habits.ui.theme.TopBarHeight
import app.sprout.habits.ui.theme.TopBarTopPadding
import app.sprout.habits.ui.components.TitleLineGap
import app.sprout.habits.ui.LocalUndoableActions
import app.sprout.habits.ui.components.PendingUndoHost
import app.sprout.habits.ui.manage.ArchiveHabitSheet
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.key
import app.sprout.habits.ui.components.groupedShape
import app.sprout.habits.ui.components.GroupGap
import app.sprout.habits.ui.components.SectionGapBelow
import app.sprout.habits.ui.components.SectionGapAbove
import app.sprout.habits.ui.components.SectionHeader
import app.sprout.habits.ui.theme.AsusualType
import app.sprout.habits.ui.datePattern
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import app.sprout.habits.ui.components.NoteCard
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalScrollCaptureInProgress
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.material3.SnackbarHostState
import app.sprout.habits.ui.today.DayLogHost
import app.sprout.habits.ui.today.UndoSnackbarHost
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import app.sprout.habits.R
import app.sprout.habits.ui.components.HeaderIconButton
import app.sprout.habits.ui.components.MarkKind
import app.sprout.habits.ui.manage.DeleteHabitSheet
import app.sprout.habits.ui.theme.HabitColors
import app.sprout.habits.ui.theme.StatValueMinSize
import app.sprout.habits.ui.theme.habitColors

@Composable
fun HabitDetailScreen(
    viewModel: HabitDetailViewModel,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onAddNote: (() -> Unit)?,
    onOpenNote: ((Long) -> Unit)?,
    onSeeAllNotes: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val ui = state ?: return
    val colors = MaterialTheme.colorScheme
    val hc = habitColors(ui.habit.colorHue.toFloat())
    var deleting by remember { mutableStateOf(false) }
    var archiving by remember { mutableStateOf(false) }
    val actions = LocalUndoableActions.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    DayLogHost(viewModel.logger, snackbar)
    PendingUndoHost(snackbar, name = DETAIL)

    Box(Modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = FabListEndPadding),
            verticalArrangement = Arrangement.spacedBy(SectionGap),
        ) {
            item(key = "bar") {
                Row(Modifier.fillMaxWidth().height(TopBarHeight).padding(top = TopBarTopPadding), verticalAlignment = Alignment.CenterVertically) {
                    HeaderIconButton(R.drawable.ic_arrow_back, stringResource(R.string.action_back), onClick = onBack)
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(ItemGap)) {
                        HeaderIconButton(R.drawable.ic_share, stringResource(R.string.share_habit, ui.habit.name)) { scope.launch { shareStreak(context, ui) } }
                        HeaderIconButton(R.drawable.ic_pen, stringResource(R.string.edit_habit), onClick = onEdit)
                        HeaderIconButton(
                            if (ui.habit.archived) R.drawable.ic_unarchive else R.drawable.ic_archive,
                            stringResource(if (ui.habit.archived) R.string.restore else R.string.archive),
                        ) {
                            // Archiving asks first and goes back; restoring just happens. Both offer Undo.
                            if (ui.habit.archived) actions.setArchived(ui.habit, false) else archiving = true
                        }
                        HeaderIconButton(R.drawable.ic_delete, stringResource(R.string.action_delete), danger = true) { deleting = true }
                    }
                }
            }
            item(key = "header") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(DetailTileSize).background(hc.soft, DetailTileShape), contentAlignment = Alignment.Center) {
                        Icon(painterResource(ui.icon), contentDescription = null, tint = hc.ink, modifier = Modifier.size(DetailTileIconSize))
                    }
                    Column(Modifier.weight(1f).padding(horizontal = TileTextGap), verticalArrangement = Arrangement.spacedBy(TitleLineGap)) {
                        Text(ui.habit.name, style = AsusualType.screenTitle, color = colors.onBackground)
                        Text(ui.subtitle, style = AsusualType.supporting, color = colors.onSurfaceVariant)
                    }
                }
            }
            if (ui.pausedUntil != null) item(key = "paused") {
                InfoRow(
                    R.drawable.ic_pause,
                    ui.pausedUntil,
                    stringResource(R.string.paused_desc),
                    button = stringResource(R.string.resume),
                    onButton = { actions.resume(ui.habit) },
                )
            }
            item(key = "stats") {
                // One height for all three, so a label that needs two lines doesn't make its card stand out.
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(ItemGap)) {
                    if (ui.week != null) {
                        StatTile(stringResource(R.string.week_ratio, ui.week.kept, ui.week.goal), stringResource(R.string.this_week_lower), hc, Modifier.weight(1f))
                    } else {
                        StatTile(days(ui.monthDone), ui.monthDoneLabel, hc, Modifier.weight(1f))
                    }
                    StatTile(if (ui.weekly) pluralStringResource(R.plurals.week_count, ui.bestStreak, ui.bestStreak) else days(ui.bestStreak), stringResource(R.string.best_streak), hc, Modifier.weight(1f))
                    StatTile("${ui.noteCount}", pluralStringResource(R.plurals.notes_count_label, ui.noteCount), hc, Modifier.weight(1f))
                }
            }
            item(key = "calendar") { MonthCalendar(ui, hc, viewModel::previousMonth, viewModel::nextMonth, viewModel::editDay) }
            // The notes as one group, like a day in the Journal: header, then rows 2 dp apart.
            item(key = "notes") {
                Column(Modifier.padding(top = SectionGapAbove - SectionGap), verticalArrangement = Arrangement.spacedBy(SectionGapBelow)) {
                    SectionHeader(stringResource(R.string.notes_title)) {
                        if (ui.noteCount > 0) {
                            // The button keeps its 48 dp touch area but overhangs the header, so the
                            // header is as tall as its text and the group sits the usual 8 dp under it.
                            Box(Modifier.height(Space20), contentAlignment = Alignment.CenterEnd) {
                                TextButton(onClick = onSeeAllNotes, modifier = Modifier.wrapContentHeight(unbounded = true)) {
                                    Text(stringResource(R.string.see_all), style = AsusualType.label)
                                }
                            }
                        }
                    }
                    if (ui.notes.isEmpty()) {
                        Text(stringResource(R.string.no_notes_yet), style = AsusualType.supporting, color = colors.onSurfaceVariant, modifier = Modifier.padding(start = SectionHeaderInset))
                    } else {
                        val shown = ui.notes.take(5)
                        Column(verticalArrangement = Arrangement.spacedBy(GroupGap)) {
                            shown.forEachIndexed { i, note ->
                                key(note.card.id) {
                                    NoteCard(note.card, onOpenNote, showHabit = false, dateLabel = note.dateLabel, shape = groupedShape(i, shown.size))
                                }
                            }
                        }
                    }
                }
            }
        }
        // Hidden during a long screenshot, or it would be stamped into every captured frame.
        // Lift the button above the Undo snackbar while it shows, so the two never overlap.
        val addNote = stringResource(R.string.add_note)
        val fabLift by animateDpAsState(if (snackbar.currentSnackbarData != null) SnackbarLift else 0.dp, label = "fabLift")
        if (onAddNote != null && !LocalScrollCaptureInProgress.current) {
            ExtendedFloatingActionButton(
                onClick = onAddNote,
                icon = { Icon(painterResource(R.drawable.ic_habit_pen), contentDescription = null, modifier = Modifier.size(IconSize)) },
                text = { Text(stringResource(R.string.add_note), style = AsusualType.label) },
                containerColor = colors.primaryContainer,
                contentColor = colors.onPrimaryContainer,
                shape = FabShape,
                modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(FabMargin).padding(bottom = fabLift).semantics { contentDescription = addNote },
            )
        }
        UndoSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = SnackbarSideMargin))
    }

    if (deleting) {
        DeleteHabitSheet(ui.habit.name, onDelete = { deleting = false; actions.deleteHabit(ui.habit, notOn = DETAIL); onBack() }, onDismiss = { deleting = false })
    }
    if (archiving) {
        ArchiveHabitSheet(ui.habit.name, onArchive = { archiving = false; actions.setArchived(ui.habit, true, notOn = DETAIL); onBack() }, onDismiss = { archiving = false })
    }
}

@Composable
private fun days(n: Int) = pluralStringResource(R.plurals.day_count, n, n)

@Composable
private fun StatTile(value: String, label: String, hc: HabitColors, modifier: Modifier) {
    Column(
        modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, CardShape)
            .padding(Space12),
        // The labels sit on the bottom edge, so they stay level when one value has shrunk.
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // On a narrow phone "11 days" shrinks to fit instead of losing "days".
        val style = AsusualType.titleNumber
        BasicText(
            value,
            maxLines = 1,
            style = style.copy(color = hc.ink),
            autoSize = TextAutoSize.StepBased(minFontSize = StatValueMinSize, maxFontSize = style.fontSize, stepSize = AutoSizeStep),
        )
        Text(label, style = AsusualType.supporting, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, modifier = Modifier.padding(top = TitleLineGap))
    }
}

@Composable
private fun MonthCalendar(ui: HabitDetailUi, hc: HabitColors, onPrevious: () -> Unit, onNext: () -> Unit, onEditDay: (java.time.LocalDate) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.surfaceContainerLowest, CardShape)
            .padding(start = Space12, end = Space12, top = Space8, bottom = Space12),
        verticalArrangement = Arrangement.spacedBy(Space4),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = Space8), verticalAlignment = Alignment.CenterVertically) {
            Text(ui.monthLabel, style = AsusualType.cardTitle, color = colors.onSurface, modifier = Modifier.weight(1f))
            IconButton(onClick = onPrevious) {
                Icon(painterResource(R.drawable.ic_chevron_left), contentDescription = stringResource(R.string.previous_month), modifier = Modifier.size(IconSizeSmall))
            }
            IconButton(onClick = onNext, enabled = ui.canGoForward) {
                Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = stringResource(R.string.next_month), modifier = Modifier.size(IconSizeSmall))
            }
        }
        val cells: List<CalendarDayUi?> = List(ui.leadingBlanks) { null } + ui.days
        (listOf<List<CalendarDayUi?>?>(null) + cells.chunked(7)).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                if (week == null) {
                    ui.weekdayLabels.forEach { label ->
                        Text(
                            label,
                            style = AsusualType.tiny,
                            color = colors.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    for (i in 0 until 7) {
                        val day = week.getOrNull(i)
                        // Any scheduled day up to today can be edited; future and unscheduled days can't.
                        val editable = day != null && day.mark.editable(day.isFuture)
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(CircleShape)
                                .then(if (editable) Modifier.clickable(onClickLabel = stringResource(R.string.edit_this_day)) { onEditDay(day!!.date) } else Modifier),
                            contentAlignment = Alignment.Center,
                        ) {
                            day?.let { CalendarDay(it, hc, editable) { onEditDay(it.date) } }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDay(day: CalendarDayUi, hc: HabitColors, editable: Boolean, onEdit: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val (bg, fg) = when (day.mark.kind) {
        MarkKind.DONE -> hc.solid to hc.on
        MarkKind.PARTIAL -> hc.mid to hc.ink
        MarkKind.SKIP -> colors.outlineVariant to colors.onSurfaceVariant
        MarkKind.OPEN_TODAY -> colors.surfaceContainerLowest to colors.onSurface
        MarkKind.FUTURE -> colors.surfaceContainerLowest to colors.onSurfaceVariant
        MarkKind.NOT_SCHEDULED, MarkKind.BEFORE_START -> colors.surfaceContainerLowest to colors.outline
        MarkKind.PAUSED -> colors.surfaceContainerLowest to colors.onSurfaceVariant
        MarkKind.FREE -> colors.surfaceContainerLowest to if (day.isFuture) colors.onSurfaceVariant else colors.onSurface
    }
    val outline = colors.outline
    val description = when (day.mark.kind) {
        MarkKind.DONE -> stringResource(R.string.mark_done_lower)
        MarkKind.PARTIAL -> stringResource(R.string.mark_partial_plain)
        MarkKind.SKIP -> stringResource(R.string.mark_skipped_lower)
        MarkKind.OPEN_TODAY -> stringResource(R.string.mark_open_lower)
        MarkKind.FUTURE -> stringResource(R.string.mark_future_lower)
        MarkKind.NOT_SCHEDULED -> stringResource(R.string.mark_not_scheduled_lower)
        MarkKind.FREE -> stringResource(if (day.isFuture) R.string.mark_future_lower else R.string.mark_free_lower)
        MarkKind.PAUSED -> stringResource(R.string.mark_paused_lower)
        MarkKind.BEFORE_START -> stringResource(R.string.mark_before_start_lower)
    }
    val fullDescription = stringResource(R.string.date_description, day.date.format(datePattern("EEEE d MMMM")), description)
    val editLabel = stringResource(R.string.edit_this_day)
    Box(
        Modifier
            .size(CalendarDaySize)
            .clip(CircleShape)
            .background(bg)
            .drawBehind {
                when (day.mark.kind) {
                    MarkKind.PAUSED -> {
                        val w = BorderThin.toPx()
                        // Inside today's ring when the pause starts today.
                        drawCircle(outline, size.minDimension / 2 - w * 3, style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(w * 3, w * 2.5f))))
                    }
                    // A free day of an any-days habit: a small dot under the number.
                    MarkKind.FREE -> if (!day.isFuture) drawCircle(outline, Space2.toPx(), Offset(size.width / 2, size.height - Space4.toPx()))
                    else -> Unit
                }
            }
            .then(if (day.isToday) Modifier.border(BorderThick, colors.primary, CircleShape) else Modifier)
            .clearAndSetSemantics {
                contentDescription = fullDescription
                if (editable) onClick(editLabel) { onEdit(); true }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text("${day.day}", style = AsusualType.label, color = fg)
    }
}

/** This screen's [PendingUndoHost] name: a change that closes it shows its Undo on the screen underneath. */
private const val DETAIL = "detail"
