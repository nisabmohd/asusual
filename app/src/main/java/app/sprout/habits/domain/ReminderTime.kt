package app.sprout.habits.domain

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * The next time a reminder at any of [times] (minutes after midnight) should fire, strictly after
 * [now], on a day in [daysMask] that is not before [firstDay] (epoch day) and not in one of
 * [pauses]. Null when no day is scheduled, or while a pause has no end.
 * Uses the zone of [now], so DST changes and time-zone moves are handled by the caller
 * rescheduling on TIME_SET / TIMEZONE_CHANGED.
 */
fun nextReminderTime(now: ZonedDateTime, times: List<Int>, daysMask: Int, firstDay: Long, pauses: List<Pause> = emptyList()): ZonedDateTime? {
    if (daysMask and 0b111_1111 == 0 || times.isEmpty()) return null
    val sorted = times.sorted()
    var date = maxOf(now.toLocalDate(), LocalDate.ofEpochDay(firstDay))
    // Eight days reach every weekday again; a pause moves the start on to the day it ends.
    var tries = 8
    while (tries > 0) {
        val pause = pauses.firstOrNull { date.toEpochDay() in it }
        if (pause != null) {
            date = LocalDate.ofEpochDay(pause.until ?: return null)
            tries = 8
            continue
        }
        if (isScheduled(daysMask, date)) {
            for (minutes in sorted) {
                val at = ZonedDateTime.of(date, LocalTime.of(minutes / 60, minutes % 60), now.zone)
                if (at.isAfter(now)) return at
            }
        }
        date = date.plusDays(1)
        tries--
    }
    return null
}

fun nextReminderTime(now: ZonedDateTime, minutes: Int, daysMask: Int, firstDay: Long): ZonedDateTime? =
    nextReminderTime(now, listOf(minutes), daysMask, firstDay)

fun nextReminderTime(nowMillis: Long, zone: ZoneId, times: List<Int>, daysMask: Int, firstDay: Long, pauses: List<Pause> = emptyList()): Long? =
    nextReminderTime(java.time.Instant.ofEpochMilli(nowMillis).atZone(zone), times, daysMask, firstDay, pauses)
        ?.toInstant()?.toEpochMilli()
