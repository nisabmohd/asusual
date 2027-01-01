package app.sprout.habits.domain

import app.sprout.habits.data.Habit

/** The part of the day a habit belongs to on Today, from its first reminder. */
enum class DayPart { MORNING, AFTERNOON, EVENING, ANY_TIME }

fun Habit.dayPart(): DayPart = when (val minutes = reminderTimes().firstOrNull()) {
    null -> DayPart.ANY_TIME
    in 0 until 12 * 60 -> DayPart.MORNING
    in 12 * 60 until 17 * 60 -> DayPart.AFTERNOON
    else -> DayPart.EVENING
}
