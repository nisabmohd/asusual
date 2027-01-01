package app.sprout.habits.domain

import app.sprout.habits.data.Habit
import java.time.LocalDate

/**
 * A break from a habit (holiday, illness): the days from [from] up to, not including, [until]
 * (epoch days). [until] is the day the habit is back; null while it waits for Resume.
 */
data class Pause(val from: Long, val until: Long?) {
    operator fun contains(day: Long): Boolean = day >= from && (until == null || day < until)
}

/** Pauses as `habit.pauses` keeps them: "20723-20730,20800-". Anything unreadable is dropped. */
fun parsePauses(text: String): List<Pause> = text.split(',').mapNotNull { part ->
    val from = part.substringBefore('-').toLongOrNull() ?: return@mapNotNull null
    if ('-' !in part) return@mapNotNull null
    val end = part.substringAfter('-')
    val until = if (end.isEmpty()) null else end.toLongOrNull() ?: return@mapNotNull null
    if (until != null && until <= from) null else Pause(from, until)
}

fun encodePauses(pauses: List<Pause>): String = pauses.joinToString(",") { "${it.from}-${it.until ?: ""}" }

/** The pause [day] falls in, or null. */
fun Habit.pauseOn(day: Long): Pause? = parsePauses(pauses).firstOrNull { day in it }

/** Paused from [from] until [until] (null: until resumed). A pause already running is replaced. */
fun Habit.paused(from: Long, until: Long?): Habit = resumed(from).let { it.copy(pauses = encodePauses(parsePauses(it.pauses) + Pause(from, until))) }

/** Back on [day]: the pause it falls in ends there, and the days before it stay excused. */
fun Habit.resumed(day: Long): Habit = copy(
    pauses = encodePauses(
        parsePauses(pauses).mapNotNull { p ->
            when {
                day !in p -> p
                p.from == day -> null
                else -> p.copy(until = day)
            }
        },
    ),
)

/**
 * True when the habit can be logged as due on [date]: one of its weekdays, or any day for an
 * any-days habit, and not in a pause. The day it was created is not looked at.
 */
fun Habit.isDue(date: LocalDate): Boolean =
    pauseOn(date.toEpochDay()) == null && (timesPerWeek != null || isScheduled(daysMask, date))

/** True when leaving [date] empty counts as a skip: not for any-days habits (a free day) or limits (kept). */
fun Habit.emptyIsSkip(date: LocalDate): Boolean = timesPerWeek == null && !atMost && isDue(date)

/** Every reminder time, earliest first, or empty when the reminder is off. */
fun Habit.reminderTimes(): List<Int> {
    val first = reminderMinutes ?: return emptyList()
    return (listOf(first) + extraReminders.split(',').mapNotNull { it.toIntOrNull() }).distinct().sorted()
}
