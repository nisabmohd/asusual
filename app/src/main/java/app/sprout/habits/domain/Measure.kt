package app.sprout.habits.domain

import app.sprout.habits.data.Entry
import app.sprout.habits.data.EntryStatus
import app.sprout.habits.data.Habit
import app.sprout.habits.data.TrackType
import java.text.NumberFormat

/*
 * How a habit's amounts read. AMOUNT habits store and show amounts in their own unit, so a
 * sleep habit with unit "h" stores 7.5 and reads "7.5 h".
 */

/** The habit's own unit for AMOUNT, or "" for CHECK. */
fun Habit.displayUnit(): String = if (trackType == TrackType.AMOUNT) unit else ""

/** The amount sheet's step: the habit's step for AMOUNT (1 if unset), else 1. */
fun Habit.step(): Double = if (trackType == TrackType.AMOUNT && step > 0) step else 1.0

/** "20 pages", "45 min", "1.5 h", or just "20" when there's no unit. */
fun Habit.measure(value: Double): String = "${formatNumber(value)} ${displayUnit()}".trim()

/** "15", "1.5", "1.25": up to two decimals, without trailing zeros. */
fun formatNumber(value: Double): String {
    val rounded = Math.round(value * 100) / 100.0
    return if (rounded == rounded.toLong().toDouble()) rounded.toLong().toString()
    else rounded.toBigDecimal().stripTrailingZeros().toPlainString()
}

/** [formatNumber] with the language's thousands separators, for reading only: "8,240", "7.5". */
fun groupedNumber(value: Double): String =
    if (value < 1000) formatNumber(value) else NumberFormat.getNumberInstance().apply { maximumFractionDigits = 2 }.format(value)

/** Minutes in one of a duration habit's units ("min" 1, "h" 60), or null when the unit isn't a time. */
fun Habit.minutesPerUnit(): Double? = if (trackType == TrackType.AMOUNT) minutesPerUnit(unit) else null

/** The unit is free text, so this knows the usual spellings in the app's languages. */
fun minutesPerUnit(unit: String): Double? = when (unit.trim().trimEnd('.').lowercase()) {
    "min", "mins", "minute", "minutes", "m", "minuto", "minutos", "minuten", "मिनट", "分", "分間" -> 1.0
    "h", "hr", "hrs", "hour", "hours", "hora", "horas", "std", "stunde", "stunden", "heure", "heures", "घंटा", "घंटे", "時間" -> 60.0
    else -> null
}

/**
 * The entry for logging [amount] of a measured habit on [day]: DONE once it reaches the goal. For
 * a limit it is DONE while at or under it, and PARTIAL (over the limit, so not kept) above it.
 */
fun Habit.amountEntry(day: Long, amount: Double, loggedAt: Long, fromHealth: Boolean = false): Entry {
    val done = if (atMost) amount <= target else amount >= target
    return Entry(id, day, if (done) EntryStatus.DONE else EntryStatus.PARTIAL, amount, loggedAt, fromHealth)
}

/** The entry for "mark done": the whole goal, or for a limit whatever was logged so far (0 if nothing). */
fun Habit.doneEntry(day: Long, previous: Entry?, loggedAt: Long? = null): Entry =
    Entry(id, day, EntryStatus.DONE, if (atMost) (previous?.amount ?: 0.0).coerceAtMost(target) else target, loggedAt)
