package app.sprout.habits.ui.today

import app.sprout.habits.R
import app.sprout.habits.Strings
import app.sprout.habits.data.Entry
import app.sprout.habits.data.Habit
import app.sprout.habits.data.TrackType
import app.sprout.habits.domain.DayOutcome
import app.sprout.habits.domain.WeekGoal
import app.sprout.habits.domain.displayUnit
import app.sprout.habits.domain.formatNumber
import app.sprout.habits.domain.groupedNumber
import app.sprout.habits.domain.minutesPerUnit
import kotlin.math.roundToInt

/*
 * The line under a habit's name for one day, every case of the design's table (2026-12-24, 15).
 * Today's cards and the Journal's "Write about" sheet both use it. The running timer's line is the
 * card's own, as it counts.
 */
internal fun todayLine(habit: Habit, entry: Entry?, outcome: DayOutcome, goal: WeekGoal?, strings: Strings): String {
    if (habit.atMost && outcome != DayOutcome.SKIP) return limitLine(habit, entry, strings)
    val measured = habit.trackType == TrackType.AMOUNT
    val week = goal?.let { strings(R.string.week_progress, it.kept, it.goal) }
    return when (outcome) {
        DayOutcome.DONE ->
            if (entry?.fromHealth == true) amountText(habit, entry.amount, strings)
            else doneAt(entry, strings).let { if (week != null) strings(R.string.line_pair, it, week) else it }
        DayOutcome.PARTIAL ->
            if (measured) partialText(habit, entry?.amount ?: 0.0, strings)
            else strings(R.string.outcome_partial)
        DayOutcome.SKIP -> strings(R.string.outcome_skipped)
        DayOutcome.OPEN -> when {
            goal?.mustDo == true -> strings.plural(R.plurals.week_must_do, goal.left, goal.toGo, goal.left)
            goal?.reached == true -> week!!
            week != null -> if (measured) strings(R.string.line_pair, strings(R.string.alarm_goal, amountText(habit, habit.target, strings)), week) else week
            measured -> amountText(habit, habit.target, strings)
            else -> TodayViewModel.goalOf(habit, strings)
        }
    }
}

/** "15 / 20 pages"; with part hours on either side, both are said in full: "7 min / 1 hour", "1 h / 1 h 30 min". */
private fun partialText(habit: Habit, amount: Double, strings: Strings): String {
    val parts = isPartHours(habit, amount) || isPartHours(habit, habit.target)
    return strings(R.string.amount_slash_goal, if (parts) amountText(habit, amount, strings) else groupedNumber(amount), amountText(habit, habit.target, strings))
}

/** A limit: "Nothing yet · at most 1", "1 of at most 2 cups", over it "2 h 30 min · at most 2 h". */
private fun limitLine(habit: Habit, entry: Entry?, strings: Strings): String {
    val limit = amountText(habit, habit.target, strings)
    val amount = entry?.amount ?: 0.0
    return when {
        amount <= 0.0 -> strings(R.string.limit_nothing, limit)
        amount <= habit.target -> strings(R.string.limit_progress, if (isPartHours(habit, amount)) amountText(habit, amount, strings) else groupedNumber(amount), limit)
        else -> strings(R.string.limit_over, amountText(habit, amount, strings), limit)
    }
}

private fun isPartHours(habit: Habit, amount: Double) = isPartHours(amount, habit.minutesPerUnit())
private fun isPartHours(amount: Double, minutesPerUnit: Double?) = minutesPerUnit == 60.0 && amount % 1.0 != 0.0

/** "10,000 steps", "45 min", and part hours in minutes: "8 h 12 min". */
internal fun amountText(habit: Habit, amount: Double, strings: Strings): String =
    partHoursText(amount, habit.displayUnit(), habit.minutesPerUnit(), strings) ?: "${groupedNumber(amount)} ${habit.displayUnit()}".trim()

/** "7 min", "8 h 12 min"; null for whole hours and every other unit. */
private fun partHoursText(amount: Double, unit: String, minutesPerUnit: Double?, strings: Strings): String? {
    if (!isPartHours(amount, minutesPerUnit)) return null
    val minutes = (amount * 60).roundToInt()
    return when {
        minutes < 60 -> strings(R.string.duration_min, minutes)
        minutes % 60 != 0 -> strings(R.string.duration_h_min, formatNumber((minutes / 60).toDouble()), unit, minutes % 60)
        else -> "${minutes / 60} $unit"
    }
}

/**
 * Under the amount sheet's number: "pages · 75%", "min · 27% · running", "min · goal reached"; for a
 * limit "cups · 1 left" or "cups · 1 over". Part hours are said in minutes, "0.12 / 1" is hard to
 * picture: "7 min · 12%", "7 min · 53 min left".
 */
internal fun sheetLine(sheet: LogSheetUi, amount: Double, running: Boolean, strings: Strings, paused: Boolean = false): String {
    val pct = if (sheet.target > 0) (amount / sheet.target * 100).roundToInt() else 0
    fun said(value: Double) = partHoursText(value, sheet.unit, sheet.minutesPerUnit, strings)
    return buildList {
        (said(amount) ?: sheet.unit).takeIf { it.isNotEmpty() }?.let(::add)
        when {
            sheet.atMost && amount > sheet.target -> add(strings(R.string.limit_over_by, (amount - sheet.target).let { said(it) ?: formatNumber(it) }))
            sheet.atMost -> add(strings(R.string.limit_left, (sheet.target - amount).let { said(it) ?: formatNumber(it) }))
            running && amount >= sheet.target -> add(strings(R.string.timer_goal_reached))
            else -> add(strings(R.string.percent, pct))
        }
        if (running && (sheet.atMost || amount < sheet.target)) add(strings(R.string.timer_running))
        if (paused) add(strings(R.string.timer_paused))
    }.joinToString(" · ")
}

/** Under the running clock ("32:34"): "of 1 hour · running", then "of 1 hour · goal reached". */
internal fun clockLine(sheet: LogSheetUi, amount: Double, strings: Strings): String {
    val goal = partHoursText(sheet.target, sheet.unit, sheet.minutesPerUnit, strings) ?: "${groupedNumber(sheet.target)} ${sheet.unit}".trim()
    return strings(R.string.line_pair, strings(R.string.timer_of, goal), strings(if (!sheet.atMost && amount >= sheet.target) R.string.timer_goal_reached else R.string.timer_running))
}

/** "Done at 6:52 AM" when it was logged on that same day; plain "Done" otherwise. */
private fun doneAt(entry: Entry?, strings: Strings): String {
    val at = entry?.loggedAt?.let { java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()) }
    if (at == null || at.toLocalDate().toEpochDay() != entry.date) return strings(R.string.outcome_done)
    return strings(R.string.done_at, TodayViewModel.formatTime(at.hour * 60 + at.minute))
}
