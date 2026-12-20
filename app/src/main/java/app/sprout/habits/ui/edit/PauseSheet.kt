package app.sprout.habits.ui.edit

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import app.sprout.habits.R
import app.sprout.habits.ui.components.ButtonPair
import app.sprout.habits.ui.components.ChoiceLinkRow
import app.sprout.habits.ui.components.ChoiceRow
import app.sprout.habits.ui.components.ChoiceSheet
import app.sprout.habits.ui.components.DatePickerSheet
import app.sprout.habits.ui.components.SheetActionGap
import app.sprout.habits.ui.components.SheetSidePadding
import app.sprout.habits.ui.components.sheetBottomPadding
import app.sprout.habits.ui.components.tick
import app.sprout.habits.ui.datePattern
import java.time.DayOfWeek
import java.time.LocalDate

/** The day a pause ends, as the app writes it everywhere: "Sun 4 Oct". */
fun backLabel(date: LocalDate): String = date.format(datePattern("EEE d MMM"))

/**
 * Pause (design 2026-12-24, 03): how long, each with the day the habit is back, then Cancel | Pause.
 * [onPause] gets that day, or null for "Until I resume".
 */
@Composable
fun PauseSheet(name: String, weekStart: DayOfWeek, onPause: (LocalDate?) -> Unit, onDismiss: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val today = remember { LocalDate.now() }
    val lengths = listOf(R.string.pause_3_days to 3L, R.string.pause_week to 7L, R.string.pause_2_weeks to 14L)
    // An index into lengths, UNTIL_RESUMED, or PICKED for the calendar's date.
    var choice by rememberSaveable { mutableIntStateOf(1) }
    var picked by rememberSaveable { mutableStateOf<Long?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }

    ChoiceSheet(
        title = stringResource(R.string.pause_title, name),
        subtitle = stringResource(R.string.pause_text),
        onDismiss = onDismiss,
        footer = {
            ButtonPair(
                secondaryLabel = stringResource(R.string.action_cancel),
                onSecondary = onDismiss,
                primaryLabel = stringResource(R.string.pause),
                onPrimary = {
                    onPause(
                        when (choice) {
                            UNTIL_RESUMED -> null
                            PICKED -> LocalDate.ofEpochDay(picked!!)
                            else -> today.plusDays(lengths[choice].second)
                        },
                    )
                },
                modifier = Modifier.padding(horizontal = SheetSidePadding).padding(top = SheetActionGap).sheetBottomPadding(),
            )
        },
    ) {
        lengths.forEachIndexed { i, (label, days) ->
            ChoiceRow(stringResource(label), stringResource(R.string.back_on, backLabel(today.plusDays(days))), selected = choice == i) { haptics.tick(); choice = i }
        }
        ChoiceRow(stringResource(R.string.pause_until_resume), stringResource(R.string.pause_until_resume_desc), selected = choice == UNTIL_RESUMED) {
            haptics.tick()
            choice = UNTIL_RESUMED
        }
        val date = picked
        ChoiceLinkRow(
            stringResource(R.string.pause_pick_date),
            if (date == null) stringResource(R.string.pause_pick_date_desc) else stringResource(R.string.back_on, backLabel(LocalDate.ofEpochDay(date))),
            icon = R.drawable.ic_chevron_right,
            selected = choice == PICKED,
        ) { picking = true }
    }
    if (picking) {
        DatePickerSheet(
            date = picked?.let(LocalDate::ofEpochDay) ?: today.plusDays(7),
            weekStart = weekStart,
            onApply = { picked = it.toEpochDay(); choice = PICKED; picking = false },
            onDismiss = { picking = false },
            title = stringResource(R.string.pause_pick_date),
            after = today,
        )
    }
}

private const val UNTIL_RESUMED = 3
private const val PICKED = 4
