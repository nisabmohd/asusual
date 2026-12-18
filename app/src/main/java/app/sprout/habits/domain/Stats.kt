package app.sprout.habits.domain

import app.sprout.habits.data.Entry
import app.sprout.habits.data.EntryStatus
import app.sprout.habits.data.Habit
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * The inputs every per-habit statistic needs. Days are epoch days.
 *
 * Three kinds of habit follow their own rules:
 * - **Weekdays** ([timesPerWeek] null): judged by the day; an empty past day is a skip.
 * - **Any days** ([timesPerWeek] 1 to 6): judged by the week; an empty day is free, and only the
 *   times that no longer fit in the week count against the score. Its streak counts weeks.
 * - **Limit** ([atMost]): a day is kept when it ends at or under [target], also with nothing logged.
 *
 * @param entries the habit's entries keyed by day; for an any-days habit, whole weeks of them.
 * @param firstDay the first day that counts (the day the habit was created).
 */
class HabitHistory(
    val daysMask: Int,
    val target: Double,
    val entries: Map<Long, Entry>,
    val firstDay: Long,
    val timesPerWeek: Int? = null,
    val atMost: Boolean = false,
    val pauses: List<Pause> = emptyList(),
    val weekStart: DayOfWeek = DayOfWeek.MONDAY,
) {
    /** Streaks count weeks instead of days. */
    val weekly: Boolean get() = timesPerWeek != null

    /** In a pause. A day that was kept anyway (done before pausing) still counts. */
    fun isPaused(day: Long): Boolean = pauses.any { day in it } && !logged(day)

    /** A day the habit can be logged on: its weekdays, or every day for an any-days habit. */
    fun isScheduled(day: Long): Boolean =
        day >= firstDay && (weekly || isScheduled(daysMask, LocalDate.ofEpochDay(day))) && !isPaused(day)

    fun outcome(day: Long, today: Long): DayOutcome {
        val entry = entries[day]
        if (!atMost) return outcomeOf(entry, day, today)
        return when {
            entry?.status == EntryStatus.SKIP -> DayOutcome.SKIP
            // A limit is only kept once the day is over.
            day >= today -> DayOutcome.OPEN
            entry == null || entry.amount <= target -> DayOutcome.DONE
            else -> DayOutcome.SKIP
        }
    }

    /** What a scheduled day adds to the score, see [dayCredit]. */
    fun credit(day: Long, today: Long): Double? {
        if (!atMost) return dayCredit(entries[day], target, day, today)
        return when (outcome(day, today)) {
            DayOutcome.DONE -> 1.0
            DayOutcome.PARTIAL, DayOutcome.OPEN -> 0.0
            DayOutcome.SKIP -> if (entries[day]?.status == EntryStatus.SKIP) null else 0.0
        }
    }

    /** True when the day counts toward a streak: DONE or PARTIAL. */
    fun isKept(day: Long, today: Long): Boolean =
        outcome(day, today).let { it == DayOutcome.DONE || it == DayOutcome.PARTIAL }

    /** True for a past day of an any-days habit with nothing logged: neither done nor skipped. */
    fun isFree(day: Long, today: Long): Boolean = weekly && day < today && entries[day] == null

    private fun logged(day: Long): Boolean =
        entries[day]?.let { it.status == EntryStatus.DONE || it.status == EntryStatus.PARTIAL } ?: false

    /** The week holding [day], as its first day. */
    fun weekFirst(day: Long): Long =
        day - Math.floorMod(LocalDate.ofEpochDay(day).dayOfWeek.value - weekStart.value, 7)

    /** How an any-days habit's week stands on [today]; only for habits with [timesPerWeek]. */
    fun week(day: Long, today: Long): WeekGoal {
        val first = weekFirst(day)
        val days = (first..first + 6).filter { isScheduled(it) }
        // A week the habit started or was paused in never asks for more days than it had.
        val goal = minOf(timesPerWeek ?: 0, days.size)
        val kept = days.count { it <= today && isKept(it, today) }
        val left = days.count { it > today || (it == today && entries[it] == null) }
        return WeekGoal(kept, goal, left)
    }
}

/**
 * An any-days habit's week.
 *
 * @param kept the days done or partly done so far.
 * @param goal the days asked for this week.
 * @param left the days it can still be done on, today included while it isn't logged.
 */
data class WeekGoal(val kept: Int, val goal: Int, val left: Int) {
    val reached: Boolean get() = kept >= goal
    val toGo: Int get() = (goal - kept).coerceAtLeast(0)

    /** Every day left is needed. */
    val mustDo: Boolean get() = !reached && left > 0 && toGo >= left
    val extra: Int get() = (kept - goal).coerceAtLeast(0)
}

/**
 * One counted day. [tied] is false for a time an any-days habit missed: it belongs to the week,
 * not to the day it is counted on, so weekday statistics leave it out.
 */
data class ScoredDay(val day: Long, val credit: Double?, val tied: Boolean = true)

/**
 * The days in [from, to] that count toward the score, both inclusive, with their credit.
 *
 * Weekday habits: every scheduled day up to [today]. Any-days habits: the days that were logged
 * (never more than the week's goal; the best ones), plus a 0 for each time that no longer fits
 * in its week, so a rest day never lowers the score. Those zeros sit on the week's last empty days.
 */
fun HabitHistory.scoredDays(from: Long, to: Long, today: Long): List<ScoredDay> {
    val start = maxOf(from, firstDay)
    val end = minOf(to, today)
    if (start > end) return emptyList()
    if (!weekly) return (start..end)
        // A limit is only known once its day is over.
        .filter { isScheduled(it) && !(atMost && it == today && outcome(it, today) == DayOutcome.OPEN) }
        .map { ScoredDay(it, credit(it, today)) }
    val result = mutableListOf<ScoredDay>()
    var first = weekFirst(start)
    while (first <= end) {
        val goal = week(first, today)
        val days = (first..first + 6).filter { isScheduled(it) }
        val kept = days.filter { it <= today && isKept(it, today) }.map { ScoredDay(it, credit(it, today)) }
        // Extra days are left out of the score, so a busy week is 100% and no more.
        result += kept.sortedWith(compareByDescending<ScoredDay> { it.credit ?: 0.0 }.thenBy { it.day }).take(goal.goal)
        // On a must-do day that isn't logged, today itself is one of the times counted as 0.
        val lost = (goal.toGo - days.count { it > today }).coerceAtLeast(0)
        result += days.filter { it <= today && !isKept(it, today) }.takeLast(lost).map { ScoredDay(it, 0.0, tied = false) }
        first += 7
    }
    return result.filter { it.day in start..end }.sortedBy { it.day }
}

/**
 * Score over the days [from, to], both inclusive: (DONE + PARTIAL amount/target) ÷ counted days,
 * logged skips excluded. Days after [today] are not counted; see [scoredDays].
 */
fun HabitHistory.score(from: Long, to: Long, today: Long): Double = score(scoredDays(from, to, today).map { it.credit })

/**
 * Consecutive scheduled days, ending today, that are DONE or PARTIAL. A SKIP (including a past
 * scheduled day with no entry) ends the streak; non-scheduled and paused days are ignored. Today
 * not yet logged does not break it — the streak then counts back from the last scheduled day
 * before today. It counts no further back than [from] (Insights keeps the streak inside its range).
 *
 * Any-days habits count weeks that reached their goal; the running week adds one once it does and
 * never ends the streak.
 */
fun HabitHistory.currentStreak(today: Long, from: Long = firstDay): Int {
    val start = maxOf(firstDay, from)
    if (weekly) {
        var streak = 0
        var first = weekFirst(today)
        while (first + 6 >= start) {
            val week = week(first, today)
            when {
                week.goal == 0 -> Unit
                week.reached -> streak++
                first + 6 >= today -> Unit
                else -> return streak
            }
            first -= 7
        }
        return streak
    }
    var day = today
    var streak = 0
    if (isScheduled(day) && outcome(day, today) == DayOutcome.OPEN) day--
    while (day >= start) {
        if (isScheduled(day)) {
            if (!isKept(day, today)) break
            streak++
        }
        day--
    }
    return streak
}

/** The longest run of kept scheduled days (or weeks, for any-days habits) between [firstDay] and [today]. */
fun HabitHistory.bestStreak(today: Long): Int {
    var best = 0
    var run = 0
    if (weekly) {
        var first = weekFirst(firstDay)
        while (first <= today) {
            val week = week(first, today)
            when {
                week.goal == 0 -> Unit
                week.reached -> best = maxOf(best, ++run)
                first + 6 < today -> run = 0
            }
            first += 7
        }
        return best
    }
    for (day in firstDay..today) {
        if (!isScheduled(day)) continue
        if (isKept(day, today)) {
            run++
            if (run > best) best = run
        } else if (day != today) {
            // An open today neither extends nor breaks the run.
            run = 0
        }
    }
    return best
}

/** Totals of each outcome over [from, to] for scheduled days up to [today]. */
data class OutcomeCounts(val done: Int, val partial: Int, val skipped: Int)

fun HabitHistory.counts(from: Long, to: Long, today: Long): OutcomeCounts {
    var done = 0
    var partial = 0
    var skipped = 0
    for (day in maxOf(from, firstDay)..minOf(to, today)) {
        if (!isScheduled(day) || isFree(day, today)) continue
        when (outcome(day, today)) {
            DayOutcome.DONE -> done++
            DayOutcome.PARTIAL -> partial++
            DayOutcome.SKIP -> skipped++
            DayOutcome.OPEN -> Unit
        }
    }
    return OutcomeCounts(done, partial, skipped)
}

/** The epoch day the habit was created, in the device's time zone. Earlier days never count. */
fun Habit.firstDay(): Long =
    java.time.Instant.ofEpochMilli(createdAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()

fun Habit.history(entries: Map<Long, Entry>, weekStart: DayOfWeek = DayOfWeek.MONDAY) =
    HabitHistory(daysMask, target, entries, firstDay(), timesPerWeek, atMost, parsePauses(pauses), weekStart)
