package app.sprout.habits.domain

import app.sprout.habits.data.Entry
import app.sprout.habits.data.EntryStatus
import app.sprout.habits.data.HABIT_HUES
import app.sprout.habits.data.Habit
import app.sprout.habits.data.HealthSource
import app.sprout.habits.data.Note
import app.sprout.habits.data.TrackType
import app.sprout.habits.data.backup.BackupException
import app.sprout.habits.data.backup.BackupFile
import app.sprout.habits.data.backup.BackupManager
import app.sprout.habits.data.backup.CsvImport
import app.sprout.habits.data.backup.EntryDto
import app.sprout.habits.data.backup.HabitDto
import app.sprout.habits.data.backup.NoteDto
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Files people really have: odd dates, quotes, marks and line ends, and backups edited or cut short. */
class ImportEdgeCasesTest {
    private val today = LocalDate.of(2026, 11, 20)
    private fun day(iso: String) = LocalDate.parse(iso).toEpochDay()

    private fun import(text: String, habits: List<Habit> = emptyList(), entries: List<Entry> = emptyList(), notes: List<Note> = emptyList()) =
        CsvImport.read(text, habits, entries, notes, HABIT_HUES, today, ZoneOffset.UTC)

    // ---- CSV ----

    @Test fun onlyRealDaysUpToTodayAreRead() {
        val dates = listOf("2026-02-30", "2026-11-21", "2027-01-01", "1969-12-31", "15/11/2026", "2026-1-5", "", "yesterday")
        val plan = import("date,habit,status\n" + dates.joinToString("\n") { "$it,Run,done" } + "\n2026-11-20,Run,done\n2026-11-19T07:30:00Z,Run,done")!!
        assertEquals(dates.size, plan.failed)
        assertEquals(listOf(day("2026-11-20"), day("2026-11-19")), plan.entries.map { it.date })
    }

    @Test fun aHeaderAloneIsNothing() {
        assertNull(import("date,habit,status"))
        assertNull(import("date,habit,status\n\n\n"))
        assertNull(import("\uFEFF"))
    }

    @Test fun aMarkInFrontOfAQuotedHeader() =
        assertEquals(1, import("\uFEFF\"date\",\"habit\",\"status\"\r\n\"2026-11-15\",\"Run\",\"done\"\r\n")!!.entries.size)

    @Test fun quotedCommasQuotesAndLineBreaks() {
        val plan = import("date,habit,status,note\n2026-11-15,\"Read, then \"\"sleep\"\"\",done,\"one,\ntwo\"\n2026-11-16,\"Read, then \"\"sleep\"\"\",skip,\"\"")!!
        assertEquals("Read, then \"sleep\"", plan.habits.single().name)
        assertEquals("one,\ntwo", plan.notes.single().text)
        assertEquals(2, plan.entries.size)
    }

    @Test fun oldMacLineEndsAndTabs() {
        assertEquals(2, import("date,habit,status\r2026-11-15,Run,done\r2026-11-16,Run,done")!!.entries.size)
        assertEquals("Run, slow", import("date\thabit\tstatus\n2026-11-15\tRun, slow\tdone")!!.habits.single().name)
    }

    @Test fun oneHabitHoweverItsNameIsWritten() {
        val plan = import("date,habit,status\n2026-11-15,Run,done\n2026-11-16, run ,done\n2026-11-17,RUN,done")!!
        assertEquals(listOf("Run"), plan.habits.map { it.name })
        assertEquals(3, plan.entries.size)
    }

    @Test fun rowsWithoutANameOrStatusAreCounted() {
        val plan = import("date,habit,status\n2026-11-15,,done\n2026-11-15,  ,done\n2026-11-15,Run,\n2026-11-15,Run,missed\n2026-11-15\n2026-11-16,Run,DONE\n,,\n")!!
        assertEquals(5, plan.failed)
        assertEquals(1, plan.entries.size)
    }

    @Test fun oddAmountsFallBackToTheTarget() {
        val plan = import("date,habit,status,amount,target,unit\n2026-11-14,Walk,done,\"8,240\",8000,steps\n2026-11-15,Walk,done,lots,8000,steps\n2026-11-16,Walk,done,-5,8000,steps\n2026-11-17,Walk,done,NaN,8000,steps\n2026-11-18,Walk,skip,300,8000,steps")!!
        assertEquals(listOf(8240.0, 8000.0, 8000.0, 8000.0, 0.0), plan.entries.map { it.amount })
        assertEquals(8000.0, plan.habits.single().target, 0.0)
    }

    @Test fun aTargetOfZeroIsNoTarget() {
        val habit = import("date,habit,status,amount,target,unit\n2026-11-15,Walk,done,0,0,km")!!.habits.single()
        assertEquals(1.0, habit.target, 0.0)
        assertEquals(TrackType.AMOUNT, habit.trackType)
    }

    @Test fun anExistingHabitKeepsItsOwnGoalAndKind() {
        val coffee = Habit(3, "Coffee", "local_cafe", 12, TrackType.AMOUNT, target = 2.0, unit = "cups", atMost = true, createdAt = 0)
        val plan = import("date,habit,status,amount,target,unit\n2026-11-15,Coffee,done,3,20,pages", listOf(coffee))!!
        assertTrue(plan.habits.isEmpty())
        assertEquals(3L to 3.0, plan.entries.single().let { it.habitId to it.amount })
    }

    @Test fun manyNewHabitsKeepApart() {
        val plan = import("date,habit,status\n" + (1..40).joinToString("\n") { "2026-11-15,Habit $it,done" })!!
        assertEquals(40, plan.habits.map { it.id }.toSet().size)
        assertTrue(plan.habits.all { it.colorHue in HABIT_HUES })
        assertEquals(plan.habits.map { it.id }, plan.entries.map { it.habitId })
    }

    @Test(timeout = 10_000) fun aHugeFileIsReadInTime() {
        val text = buildString {
            append("date,habit,status,note\n")
            repeat(100) { h -> repeat(2000) { append(today.minusDays(it.toLong())).append(",Habit ").append(h).append(",done,\"a, b\"\n") } }
        }
        val plan = import(text)!!
        assertEquals(100 to 200_000, plan.habits.size to plan.entries.size)
        assertEquals(0, plan.failed)
    }

    @Test fun aQuoteThatNeverClosesDoesNotLoseWhatCameBefore() {
        val plan = import("date,habit,status,note\n2026-11-15,Run,done,\n2026-11-16,Run,done,\"never closed\n2026-11-17,Run,done,")!!
        assertEquals(day("2026-11-15"), plan.entries.first().date)
    }

    // ---- JSON ----

    private val habit = HabitDto(id = 1, name = "Read", icon = "menu_book", colorHue = 215, trackType = "CHECK", target = 1.0, daysMask = 127, createdAt = 0)
    private fun file(vararg habits: HabitDto, entries: List<EntryDto> = emptyList(), notes: List<NoteDto> = emptyList()) =
        BackupFile(exportedAt = 0, habits = habits.toList(), entries = entries, notes = notes)

    private fun reason(block: () -> Unit) = assertThrows(BackupException::class.java) { block() }.reason

    @Test fun emptyAndCutFilesAreNoBackups() {
        listOf("", "{", "{}", "[]", "null", "{\"app\":\"sprout\",\"version\":1", "{\"app\":\"loop\",\"exportedAt\":0,\"habits\":[],\"entries\":[],\"notes\":[]}").forEach {
            assertEquals(it, BackupException.Reason.NOT_ASUSUAL, reason { BackupManager.parse(it.byteInputStream()) })
        }
    }

    @Test fun aBackupWithoutHabitsIsFine() =
        assertTrue(BackupManager.toDatabase(BackupManager.parse("{\"app\":\"sprout\",\"exportedAt\":0,\"habits\":[],\"entries\":[],\"notes\":[]}".byteInputStream())).first.isEmpty())

    /** Notepad and some file apps put a byte order mark in front. */
    @Test fun aMarkInFrontOfABackup() =
        assertEquals("sprout", BackupManager.parse("\uFEFF{\"app\":\"sprout\",\"exportedAt\":0,\"habits\":[],\"entries\":[],\"notes\":[]}".byteInputStream()).app)

    @Test fun valuesOutOfRangeAreBroughtBack() {
        val (habits, _, _) = BackupManager.toDatabase(
            file(
                habit.copy(timesPerWeek = 9, extraReminders = listOf(-1, 600, 5000), reminderMinutes = 1440, daysMask = 0xFFF, step = 0.0, healthSource = "HEARTBEAT", pauses = "5-9,oops,20-"),
                habit.copy(id = 2, timesPerWeek = 0, trackType = "SOMETHING"),
            ),
        )
        val first = habits[0]
        assertEquals(6, first.timesPerWeek)
        assertEquals("600", first.extraReminders)
        assertNull(first.reminderMinutes)
        assertEquals(127, first.daysMask)
        assertEquals(1.0, first.step, 0.0)
        assertEquals(HealthSource.NONE, first.healthSource)
        assertEquals("5-9,20-", first.pauses)
        assertEquals(1, habits[1].timesPerWeek)
        assertEquals(TrackType.CHECK, habits[1].trackType)
    }

    @Test fun twoHabitsWithOneIdIsDamaged() =
        assertEquals(BackupException.Reason.DAMAGED, reason { BackupManager.toDatabase(file(habit, habit)) })

    @Test fun daysAndNotesOfNoHabitAreLeftOut() {
        val entry = EntryDto(1, "2026-11-15", "DONE", 1.0)
        val (_, entries, notes) = BackupManager.toDatabase(
            file(habit, entries = listOf(entry, entry.copy(status = "SKIP"), entry.copy(habitId = 5)), notes = listOf(NoteDto(1, 1, "2026-11-15", "a", 0), NoteDto(2, 5, "2026-11-15", "b", 0))),
        )
        assertEquals(listOf(EntryStatus.DONE), entries.map { it.status })
        assertEquals(listOf("a"), notes.map { it.text })
    }

    @Test fun aNotesBadDateIsNamed() {
        val e = assertThrows(BackupException::class.java) { BackupManager.toDatabase(file(habit, notes = listOf(NoteDto(1, 1, "15 Nov", "a", 0)))) }
        assertEquals(BackupException.Reason.BAD_DATE to "15 Nov", e.reason to e.detail)
    }
}
