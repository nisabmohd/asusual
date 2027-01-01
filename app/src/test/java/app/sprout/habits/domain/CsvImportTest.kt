package app.sprout.habits.domain

import app.sprout.habits.data.Entry
import app.sprout.habits.data.EntryStatus
import app.sprout.habits.data.HABIT_HUES
import app.sprout.habits.data.Habit
import app.sprout.habits.data.Note
import app.sprout.habits.data.TrackType
import app.sprout.habits.data.backup.BackupManager
import app.sprout.habits.data.backup.CsvImport
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Import from file with a CSV: it adds, and never changes a day that is already logged. */
class CsvImportTest {
    private val today = LocalDate.of(2026, 11, 20)
    private fun day(iso: String) = LocalDate.parse(iso).toEpochDay()
    private fun millis(iso: String) = LocalDate.parse(iso).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private val read = Habit(1, "Read", "menu_book", 215, TrackType.AMOUNT, target = 20.0, unit = "pages", createdAt = millis("2026-11-10"))

    private fun import(text: String, habits: List<Habit> = emptyList(), entries: List<Entry> = emptyList(), notes: List<Note> = emptyList()) =
        CsvImport.read(text, habits, entries, notes, HABIT_HUES, today, ZoneOffset.UTC)

    @Test fun columnsGoByNameInAnyOrder() {
        val plan = import("Status,Mood,Habit,Date\ndone,good,Run,2026-11-15\nskipped,,Run,2026-11-16")!!
        assertEquals(listOf("Run"), plan.habits.map { it.name })
        assertEquals(TrackType.CHECK, plan.habits[0].trackType)
        assertEquals(listOf(EntryStatus.DONE, EntryStatus.SKIP), plan.entries.map { it.status })
        assertEquals(millis("2026-11-15"), plan.habits[0].createdAt)
        assertEquals(0, plan.failed)
    }

    @Test fun measuredHabitsTakeTargetUnitAndAmount() {
        val plan = import("date,habit,status,amount,target,unit,note\n2026-11-15,Steps,partial,\"8,240\",10000,steps,\"Long, wet \"\"walk\"\"\"")!!
        assertEquals(TrackType.AMOUNT, plan.habits[0].trackType)
        assertEquals(10000.0, plan.habits[0].target, 0.0)
        assertEquals(8240.0, plan.entries[0].amount, 0.0)
        assertEquals("Long, wet \"walk\"", plan.notes[0].text)
    }

    @Test fun unitAndTargetMayComeOnALaterRow() {
        val plan = import("date,habit,status,amount,target,unit\n2026-11-01,Run,skip,,,\n2026-11-02,Run,partial,5,20,km")!!
        assertEquals(TrackType.AMOUNT, plan.habits.single().trackType)
        assertEquals(20.0, plan.habits.single().target, 0.0)
        assertEquals("km", plan.habits.single().unit)
    }

    @Test fun anArchivedNamesakeGetsNothing() {
        val old = read.copy(id = 2, archived = true, sortOrder = 9)
        assertEquals(1L, import("date,habit,status\n2026-11-15,Read,done", listOf(read, old))!!.entries.single().habitId)
    }

    @Test fun loggedDaysAndTheirNotesStay() {
        val plan = import(
            "date,habit,status,note\n2026-11-12,read,done,new\n2026-11-13,READ,done,later\n2026-11-14,Read,done,third",
            listOf(read),
            listOf(Entry(1, day("2026-11-12"), EntryStatus.SKIP)),
            listOf(Note(1, 1, day("2026-11-13"), "mine")),
        )!!
        assertTrue(plan.habits.isEmpty())
        assertEquals(listOf(day("2026-11-13"), day("2026-11-14")), plan.entries.map { it.date })
        assertEquals(listOf("third"), plan.notes.map { it.text })
        assertTrue(plan.starts.isEmpty())
    }

    @Test fun anEarlierDayMovesTheStartBack() =
        assertEquals(mapOf(1L to millis("2026-10-01")), import("date,habit,status\n2026-10-01,Read,done", listOf(read))!!.starts)

    @Test fun badRowsAreCountedAndTheRestIsRead() {
        val plan = import("date,habit,status\n15/11/2026,Run,done\n2026-11-15,Run,maybe\n2026-11-15,,done\n2027-01-01,Run,done\n\n2026-11-15,Run,done")!!
        assertEquals(4, plan.failed)
        assertEquals(1, plan.entries.size)
    }

    @Test fun theSameDayTwiceCountsOnce() =
        assertEquals(1, import("date,habit,status\n2026-11-15,Run,done\n2026-11-15,run,skip")!!.entries.size)

    @Test fun nothingReadable() {
        assertNull(import(""))
        assertNull(import("hello, there"))
        assertNull(import("date,habit,status\nx,y,z"))
    }

    @Test fun anAnswerFromAnAiAndASpreadsheetsSemicolons() {
        assertEquals(1, import("Here is your file:\n```csv\ndate,habit,status\n2026-11-15,Run,done\n```")!!.entries.size)
        val plan = import("\uFEFFdate;habit;status;amount;unit\r\n2026-11-15;Sleep;done;7,5;h\r\n")!!
        assertEquals(7.5, plan.entries[0].amount, 0.0)
        assertEquals(0.25, plan.habits[0].step, 0.0)
    }

    @Test fun readsOurOwnExport() {
        val entries = listOf(Entry(1, day("2026-11-12"), EntryStatus.PARTIAL, 8.0), Entry(1, day("2026-11-13"), EntryStatus.DONE, 20.0))
        val csv = BackupManager.csv(listOf(read), entries, listOf(Note(1, 1, day("2026-11-12"), "Fell asleep,\nagain")))
        val plan = import(csv)!!
        assertEquals(0, plan.failed)
        assertEquals("Read" to 20.0, plan.habits[0].name to plan.habits[0].target)
        assertEquals(entries.map { Triple(it.date, it.status, it.amount) }, plan.entries.map { Triple(it.date, it.status, it.amount) })
        assertEquals("Fell asleep,\nagain", plan.notes[0].text)
        assertTrue(import(csv, listOf(read), entries)!!.isEmpty)
    }
}
