package app.sprout.habits.domain

import app.sprout.habits.data.DriveFrequency
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupScheduleTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int = 0) = ZonedDateTime.of(y, m, d, h, min, 0, 0, zone)

    @Test fun dailyBeforeOneAmIsTonight() =
        assertEquals(at(2026, 10, 31, 1), nextBackupSlot(at(2026, 10, 31, 0, 30), DriveFrequency.DAILY))

    @Test fun dailyAtOrAfterOneAmIsTomorrow() {
        assertEquals(at(2026, 11, 1, 1), nextBackupSlot(at(2026, 10, 31, 1), DriveFrequency.DAILY))
        assertEquals(at(2026, 11, 1, 1), nextBackupSlot(at(2026, 10, 31, 21, 45), DriveFrequency.DAILY))
    }

    @Test fun weeklyIsSundayNight() {
        // Saturday 31 Oct → Monday 2 Nov, 1 AM.
        assertEquals(at(2026, 11, 2, 1), nextBackupSlot(at(2026, 10, 31, 14), DriveFrequency.WEEKLY))
        // Monday after 1 AM → the next Monday.
        assertEquals(at(2026, 11, 9, 1), nextBackupSlot(at(2026, 11, 2, 1, 5), DriveFrequency.WEEKLY))
        // Monday before 1 AM (still Sunday night) → tonight.
        assertEquals(at(2026, 11, 2, 1), nextBackupSlot(at(2026, 11, 2, 0, 10), DriveFrequency.WEEKLY))
    }

    @Test fun monthlyIsTheFirst() {
        assertEquals(at(2026, 11, 1, 1), nextBackupSlot(at(2026, 10, 31, 14), DriveFrequency.MONTHLY))
        assertEquals(at(2026, 12, 1, 1), nextBackupSlot(at(2026, 11, 1, 3), DriveFrequency.MONTHLY))
        // Across the year end.
        assertEquals(at(2027, 1, 1, 1), nextBackupSlot(at(2026, 12, 15, 9), DriveFrequency.MONTHLY))
    }

    private fun ms(t: ZonedDateTime) = t.toInstant().toEpochMilli()

    @Test fun planWaitsForTheSlotAfterTheLastBackup() {
        // Backed up at 1:30 AM; at 9 PM the next one is tomorrow 1 AM, on the charger.
        val plan = nextBackupPlan(at(2026, 12, 5, 21), DriveFrequency.DAILY, ms(at(2026, 12, 5, 1, 30)))
        assertEquals(BackupPlan(at(2026, 12, 6, 1), needsCharging = true), plan)
    }

    @Test fun overdueRunsNowStillOnTheCharger() {
        // The 1 AM slot passed (no charger overnight); an update at 8 AM must not push it to tonight.
        val now = at(2026, 12, 6, 8)
        assertEquals(BackupPlan(now, needsCharging = true), nextBackupPlan(now, DriveFrequency.DAILY, ms(at(2026, 12, 5, 1, 30))))
    }

    @Test fun aDayOverdueStopsWaitingForTheCharger() {
        // Daily, last backup five days ago (the bug, 2026-12-10).
        val now = at(2026, 12, 10, 14)
        assertEquals(BackupPlan(now, needsCharging = false), nextBackupPlan(now, DriveFrequency.DAILY, ms(at(2026, 12, 5, 1, 30))))
    }

    @Test fun weeklyNotDueBeforeMonday() {
        // Backed up Monday 2 Nov; on Friday the next is Monday 9 Nov.
        val plan = nextBackupPlan(at(2026, 11, 6, 12), DriveFrequency.WEEKLY, ms(at(2026, 11, 2, 1, 20)))
        assertEquals(at(2026, 11, 9, 1), plan.at)
    }

    @Test fun noBackupYetIsTheNextSlot() =
        assertEquals(BackupPlan(at(2026, 11, 1, 1), needsCharging = true), nextBackupPlan(at(2026, 10, 31, 14), DriveFrequency.DAILY, null))

    @Test fun lastBackupInTheFutureCountsFromNow() {
        // The clock was moved back: not "due", just the next slot.
        val now = at(2026, 12, 5, 14)
        assertEquals(at(2026, 12, 6, 1), nextBackupPlan(now, DriveFrequency.DAILY, ms(at(2026, 12, 7, 1, 30))).at)
    }

    @Test fun alwaysStrictlyLater() {
        val now = at(2026, 11, 1, 1)
        DriveFrequency.entries.forEach { f -> assert(nextBackupSlot(now, f).isAfter(now)) { "$f" } }
    }
}
