package app.sprout.habits.ui.journal

import app.sprout.habits.ui.components.InfoRow
import app.sprout.habits.ui.components.TileRow
import app.sprout.habits.ui.components.SheetTitleInset
import app.sprout.habits.ui.components.SheetSidePadding
import app.sprout.habits.ui.components.SheetActionGap
import app.sprout.habits.ui.theme.CardGap
import app.sprout.habits.ui.theme.IconSizeSmall
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.Role
import app.sprout.habits.ui.components.EmptyState
import app.sprout.habits.ui.theme.FabMargin
import app.sprout.habits.ui.theme.FabShape
import app.sprout.habits.ui.theme.IconSize
import app.sprout.habits.ui.theme.SnackbarLift
import app.sprout.habits.ui.theme.SnackbarSideMargin
import app.sprout.habits.ui.theme.Space8
import app.sprout.habits.ui.theme.FabListEndPadding
import app.sprout.habits.ui.theme.HeaderChipsGap
import app.sprout.habits.ui.theme.ScreenPadding
import app.sprout.habits.ui.theme.TabHeaderPadding
import app.sprout.habits.ui.components.PendingUndoHost
import app.sprout.habits.ui.components.PromptSheet
import app.sprout.habits.ui.components.GroupGap
import app.sprout.habits.ui.components.SectionGapBelow
import app.sprout.habits.ui.components.SectionGapAbove
import app.sprout.habits.ui.components.SectionHeader
import app.sprout.habits.ui.theme.AsusualType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.sprout.habits.ui.components.NoteCard
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import app.sprout.habits.ui.components.CustomRangeChip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalScrollCaptureInProgress
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import app.sprout.habits.R
import app.sprout.habits.ui.components.sheetBottomPadding
import app.sprout.habits.ui.components.ActionGroup
import app.sprout.habits.ui.components.ActionRow
import app.sprout.habits.ui.components.SheetHeader
import app.sprout.habits.ui.components.TabHeader
import app.sprout.habits.ui.today.UndoSnackbarHost
import app.sprout.habits.ui.components.AsusualSheet
import app.sprout.habits.ui.components.NoteCardUi
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import android.content.Intent
import app.sprout.habits.ui.components.DateRangeSheet
import app.sprout.habits.ui.components.HabitFilterChip
import app.sprout.habits.ui.components.FilterChipRow
import app.sprout.habits.ui.components.groupedShape
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.res.pluralStringResource
import app.sprout.habits.ui.components.HabitFilterSheet
import app.sprout.habits.ui.theme.habitColors
import app.sprout.habits.ui.components.ButtonRole
import app.sprout.habits.ui.components.AsusualButton
import app.sprout.habits.ui.components.HeaderIconButton

@Composable
fun JournalScreen(
    viewModel: JournalViewModel,
    weekStart: java.time.DayOfWeek,
    onAddNote: (() -> Unit)?,
    onOpenNote: ((Long) -> Unit)?,
    /** New note about today for one habit. */
    onWriteAbout: (Long) -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var choosing by remember { mutableStateOf(false) }
    var writingAbout by remember { mutableStateOf(false) }
    var pickingRange by remember { mutableStateOf(false) }
    var actionsFor by remember { mutableStateOf<NoteCardUi?>(null) }
    var deleting by remember { mutableStateOf<NoteCardUi?>(null) }
    val snackbar = remember { SnackbarHostState() }
    PendingUndoHost(snackbar)
    val deletedText = stringResource(R.string.note_deleted)
    val undo = stringResource(R.string.action_undo)
    LaunchedEffect(viewModel) {
        viewModel.deleted.collectLatest { note ->
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(deletedText, actionLabel = undo, duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) viewModel.restoreNote(note)
        }
    }
    val colors = MaterialTheme.colorScheme
    val res = LocalContext.current.resources
    val addNote = stringResource(R.string.add_note)
    Box(Modifier.fillMaxSize()) {
        // The header stays put while the list scrolls under it, so its buttons are always in reach.
        Column(Modifier.fillMaxSize()) {
        Box(Modifier.padding(TabHeaderPadding)) {
                // Every filter lives in a sheet; the chips under the title show what is applied.
                Column {
                    TabHeader(stringResource(R.string.journal_title)) {
                        state?.let { ui ->
                            HeaderIconButton(R.drawable.ic_calendar, stringResource(R.string.filter_by_date), active = ui.from != null) { pickingRange = true }
                            if (ui.options.isNotEmpty()) {
                                HeaderIconButton(R.drawable.ic_filter, stringResource(R.string.filter_by_habit), active = ui.filter.isNotEmpty()) { choosing = true }
                            }
                        }
                    }
                    // No preset ranges: the row only shows the filters that are on, each with its ✕.
                    val ui = state
                    if (ui != null && (ui.from != null || ui.filter.isNotEmpty())) {
                        FilterChipRow(Modifier.padding(top = HeaderChipsGap)) {
                            if (ui.from != null) {
                                CustomRangeChip(
                                    label = ui.dateLabel,
                                    openLabel = stringResource(R.string.filter_by_date),
                                    clearLabel = stringResource(R.string.clear_date_filter),
                                    onOpen = { pickingRange = true },
                                    onClear = viewModel::clearRange,
                                )
                            }
                            if (ui.filter.isNotEmpty()) {
                                val picked = ui.options.filter { it.habitId in ui.filter }
                                HabitFilterChip(
                                    selected = picked,
                                    // Names while there is room for them; a count next to a picked range.
                                    label = if (ui.from == null) picked.joinToString(", ") { it.name } else pluralStringResource(R.plurals.habit_count, picked.size, picked.size),
                                    removeLabel = stringResource(R.string.remove_habit_filter),
                                    onOpen = { choosing = true },
                                    onClear = { viewModel.setFilter(emptySet()) },
                                )
                            }
                        }
                    }
                }
            
        }
        val shown = state
        if (shown != null && shown.days.isEmpty()) {
            // Nothing to list: centred in the space between the chips and Add note (journal-empty.png).
            Box(Modifier.weight(1f).fillMaxWidth().padding(bottom = FabListEndPadding), contentAlignment = Alignment.Center) {
                if (shown.hasNotes) {
                    val picked = shown.options.filter { it.habitId in shown.filter }
                    val one = picked.singleOrNull()
                    EmptyState(
                        icon = one?.icon ?: R.drawable.ic_nav_journal,
                        hue = one?.hue,
                        title = when {
                            shown.from != null && picked.isNotEmpty() -> stringResource(R.string.journal_empty_filters)
                            shown.from != null -> stringResource(R.string.journal_empty_range, shown.dateLabel)
                            one != null -> stringResource(R.string.journal_empty_one_habit, one.name)
                            else -> pluralStringResource(R.plurals.journal_empty_n_habits, picked.size, picked.size)
                        },
                        text = if (one != null && shown.from == null) stringResource(R.string.journal_empty_one_habit_text, one.name)
                            else stringResource(R.string.journal_empty_earlier),
                        action = stringResource(R.string.journal_show_all),
                        actionRole = ButtonRole.Secondary,
                        onAction = viewModel::showAllNotes,
                    )
                } else {
                    EmptyState(R.drawable.ic_nav_journal, stringResource(R.string.journal_empty), stringResource(R.string.journal_empty_hint))
                }
            }
        } else LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = FabListEndPadding),
            verticalArrangement = Arrangement.spacedBy(GroupGap),
        ) {
            val list = state?.days
            list.orEmpty().forEachIndexed { index, day ->
                item(key = "d${day.day}") {
                    // The day on the left, how many notes it has on the right. The list's own 2 dp
                    // gaps are taken off, so the header has the usual space above and below.
                    SectionHeader(
                        day.label,
                        Modifier.padding(top = if (index == 0) 0.dp else SectionGapAbove - GroupGap, bottom = SectionGapBelow - GroupGap),
                        meta = if (day.notes.isEmpty()) null else pluralStringResource(R.plurals.note_count, day.notes.size, day.notes.size),
                    )
                }
                // Today's habits without a note (design 2026-12-24, 14), 8 dp above the notes.
                val asking = state?.writeAbout.orEmpty()
                if (index == 0 && asking.isNotEmpty()) item(key = "prompt") {
                    InfoRow(
                        R.drawable.ic_habit_pen,
                        stringResource(R.string.journal_prompt_title),
                        stringResource(R.string.journal_prompt_line, asking.size),
                        Modifier.padding(bottom = CardGap - GroupGap),
                        button = stringResource(R.string.journal_prompt_write),
                        onButton = { asking.singleOrNull()?.let { onWriteAbout(it.habitId) } ?: run { writingAbout = true } },
                    )
                }
                // One group per day: 2 dp between its notes, big corners only on the outside.
                itemsIndexed(day.notes, key = { _, note -> note.id }) { i, note ->
                    NoteCard(note, onOpenNote, shape = groupedShape(i, day.notes.size), onLongPress = { actionsFor = it })
                }
            }
        }
        }
        // Hidden during a long screenshot, or it would be stamped into every captured frame.
        if (onAddNote != null && !LocalScrollCaptureInProgress.current) {
            ExtendedFloatingActionButton(
                onClick = onAddNote,
                icon = { Icon(painterResource(R.drawable.ic_habit_pen), contentDescription = null, modifier = Modifier.size(IconSize)) },
                text = { Text(stringResource(R.string.add_note), style = AsusualType.label) },
                containerColor = colors.primaryContainer,
                contentColor = colors.onPrimaryContainer,
                shape = FabShape,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(FabMargin)
                    // Moves up while the Undo snackbar shows, like on Today.
                    .padding(bottom = if (snackbar.currentSnackbarData != null) SnackbarLift else 0.dp)
                    .semantics { contentDescription = addNote },
            )
        }
        UndoSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(horizontal = SnackbarSideMargin))
    }
    val ui = state
    if (pickingRange && ui != null) {
        DateRangeSheet(
            from = ui.from,
            to = ui.to,
            weekStart = weekStart,
            shortcutLabel = stringResource(R.string.all_dates),
            onApply = { a, b -> viewModel.setRange(a, b); pickingRange = false },
            onShortcut = { viewModel.clearRange(); pickingRange = false },
            onDismiss = { pickingRange = false },
        )
    }
    if (writingAbout && ui != null) {
        WriteAboutSheet(
            ui.writeAbout,
            onPick = { id -> writingAbout = false; onWriteAbout(id) },
            onNotToday = { writingAbout = false; viewModel.hidePrompt() },
            onDismiss = { writingAbout = false },
        )
    }
    actionsFor?.let { note ->
        NoteActionsSheet(
            note,
            onEdit = onOpenNote?.let { open -> { actionsFor = null; open(note.id) } },
            onDelete = { actionsFor = null; deleting = note },
            onDismiss = { actionsFor = null },
        )
    }
    deleting?.let { note ->
        // Asked first like Edit note's Delete; the snackbar then offers Undo.
        PromptSheet(
            title = stringResource(R.string.delete_note_title),
            action = stringResource(R.string.action_delete),
            onAction = { deleting = null; viewModel.deleteNote(note.id) },
            onDismiss = { deleting = null },
            actionRole = ButtonRole.Destructive,
        )
    }
    if (choosing && ui != null) {
        HabitFilterSheet(
            options = ui.options,
            selected = ui.filter,
            helper = stringResource(R.string.filter_helper_journal),
            applyLabel = { n -> if (n == 0) res.getString(R.string.journal_show_all) else res.getQuantityString(R.plurals.journal_show_for_habits, n, n) },
            onApply = { ids -> viewModel.setFilter(ids); choosing = false },
            onDismiss = { choosing = false },
        )
    }
}

/** Today's habits without a note, each opening New note; Not today puts the prompt away until tomorrow. */
@Composable
private fun WriteAboutSheet(habits: List<WriteAboutUi>, onPick: (Long) -> Unit, onNotToday: () -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    AsusualSheet(onDismissRequest = onDismiss) {
        SheetHeader(stringResource(R.string.journal_write_about), stringResource(R.string.journal_write_about_sub))
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            habits.forEach { habit ->
                val hc = habitColors(habit.hue)
                TileRow(
                    habit.icon, habit.name, habit.line,
                    Modifier.clickable(role = Role.Button) { onPick(habit.habitId) },
                    tile = hc.soft, ink = hc.ink,
                    padding = PaddingValues(horizontal = SheetTitleInset, vertical = Space8),
                ) {
                    Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(IconSizeSmall))
                }
            }
        }
        AsusualButton(
            stringResource(R.string.journal_not_today),
            ButtonRole.Secondary,
            onClick = onNotToday,
            modifier = Modifier.fillMaxWidth().padding(horizontal = SheetSidePadding).padding(top = SheetActionGap).sheetBottomPadding(),
        )
    }
}

/** Long-press on a note: its habit and text on top, then Edit, Share and Delete. */
@Composable
private fun NoteActionsSheet(note: NoteCardUi, onEdit: (() -> Unit)?, onDelete: () -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val shareTitle = stringResource(R.string.action_share)
    // Grouped action rows (`note-actions-sheet.png`): the habit and the note on top, Delete last in red.
    AsusualSheet(onDismissRequest = onDismiss) {
        SheetHeader(note.habitName, note.text)
        val count = if (onEdit != null) 3 else 2
        var i = 0
        ActionGroup(Modifier.sheetBottomPadding()) {
            if (onEdit != null) ActionRow(R.drawable.ic_pen, stringResource(R.string.edit_note), i++, count, onEdit)
            ActionRow(R.drawable.ic_share, shareTitle, i++, count, {
                onDismiss()
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "${note.habitName}\n${note.text}")
                context.startActivity(Intent.createChooser(send, shareTitle))
            })
            ActionRow(R.drawable.ic_delete, stringResource(R.string.delete_note), i++, count, onDelete, destructive = true)
        }
    }
}
