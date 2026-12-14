package app.sprout.habits.domain

import app.sprout.habits.data.DriveFrequency
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

/** Scheduled Drive backups start after this local time, overnight. */
private val NIGHT: LocalTime = LocalTime.of(1, 0)

/**
 * The next scheduled Drive backup strictly after [now]: 1 AM tonight or tomorrow (Daily), the
 * coming Monday 1 AM, i.e. Sunday night (Weekly), or 1 AM on the 1st (Monthly). Off has no slot;
 * it is treated as Daily so callers needn't special-case it (they cancel instead).
 */
/** When the next scheduled Drive backup may run, and what it waits for. */
data class BackupPlan(
    /** The earliest time it may run; at or before now when a backup is due already. */
    val at: ZonedDateTime,
    /**
     * Wait for the charger too. Dropped once a backup is a day past due, so a phone that isn't
     * charging on Wi-Fi at night still gets backed up (user, 2026-12-10: Daily, last backup 5 days ago).
     */
    val needsCharging: Boolean,
)

/** Past its slot by this much, a backup stops waiting for the charger. */
private const val CATCH_UP_HOURS = 24L

/**
 * The next scheduled backup, counted from the last one ([lastBackupAt], epoch millis): the first
 * slot after it. When that slot has passed (the phone wasn't charging on Wi-Fi that night, or a
 * reboot, an update or a clock change rescheduled it), it is due now instead of being pushed to the
 * next night again. With no backup yet it is the next slot.
 */
fun nextBackupPlan(now: ZonedDateTime, frequency: DriveFrequency, lastBackupAt: Long?): BackupPlan {
    if (lastBackupAt == null) return BackupPlan(nextBackupSlot(now, frequency), needsCharging = true)
    val last = java.time.Instant.ofEpochMilli(lastBackupAt).atZone(now.zone)
    // A last backup "in the future" (the clock was moved back): count from now.
    val due = nextBackupSlot(if (last.isAfter(now)) now else last, frequency)
    if (due.isAfter(now)) return BackupPlan(due, needsCharging = true)
    return BackupPlan(now, needsCharging = now.isBefore(due.plusHours(CATCH_UP_HOURS)))
}

fun nextBackupSlot(now: ZonedDateTime, frequency: DriveFrequency): ZonedDateTime {
    val today: LocalDate = now.toLocalDate()
    fun at(day: LocalDate): ZonedDateTime = day.atTime(NIGHT).atZone(now.zone)
    return when (frequency) {
        DriveFrequency.DAILY, DriveFrequency.OFF -> at(today).takeIf { it.isAfter(now) } ?: at(today.plusDays(1))
        DriveFrequency.WEEKLY -> at(today.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY))).takeIf { it.isAfter(now) }
            ?: at(today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)))
        DriveFrequency.MONTHLY -> at(today.withDayOfMonth(1)).takeIf { it.isAfter(now) } ?: at(today.withDayOfMonth(1).plusMonths(1))
    }
}
