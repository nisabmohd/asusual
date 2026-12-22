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
            if (measured) strings(R.string.amount_slash_goal, groupedNumber(entry?.amount ?: 0.0), "${groupedNumber(habit.target)} ${habit.displayUnit()}".trim())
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

private fun isPartHours(habit: Habit, amount: Double) = habit.minutesPerUnit() == 60.0 && amount % 1.0 != 0.0

/** "10,000 steps", "45 min", and part hours in minutes: "8 h 12 min". */
internal fun amountText(habit: Habit, amount: Double, strings: Strings): String {
    if (isPartHours(habit, amount)) {
        val minutes = (amount * 60).roundToInt()
        if (minutes < 60) return strings(R.string.duration_min, minutes)
        if (minutes % 60 != 0) return strings(R.string.duration_h_min, formatNumber((minutes / 60).toDouble()), habit.displayUnit(), minutes % 60)
        return "${minutes / 60} ${habit.displayUnit()}"
    }
    return "${groupedNumber(amount)} ${habit.displayUnit()}".trim()
}

/** "Done at 6:52 AM" when it was logged on that same day; plain "Done" otherwise. */
private fun doneAt(entry: Entry?, strings: Strings): String {
    val at = entry?.loggedAt?.let { java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()) }
    if (at == null || at.toLocalDate().toEpochDay() != entry.date) return strings(R.string.outcome_done)
    return strings(R.string.done_at, TodayViewModel.formatTime(at.hour * 60 + at.minute))
}
