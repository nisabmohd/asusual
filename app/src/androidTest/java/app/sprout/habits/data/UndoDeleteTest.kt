package app.sprout.habits.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.sprout.habits.data.backup.CsvImport
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Deleting a habit and Undo putting them back exactly. */
@RunWith(AndroidJUnit4::class)
class UndoDeleteTest {
    private lateinit var db: AsusualDatabase
    private lateinit var repository: HabitRepository

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, AsusualDatabase::class.java)
            .allowMainThreadQueries().build()
        repository = HabitRepository(db)
    }

    @After fun tearDown() = db.close()

    @Test fun undoBringsBackTheHabitWithItsDaysAndNotes() = runBlocking {
        val read = repository.getHabit(repository.saveHabit(Habit(name = "Read", icon = "book", colorHue = 215)))!!
        val walk = repository.getHabit(repository.saveHabit(Habit(name = "Walk", icon = "walk", colorHue = 150)))!!
        repository.setEntry(Entry(read.id, 100, EntryStatus.DONE, loggedAt = 5))
        repository.setEntry(Entry(read.id, 101, EntryStatus.PARTIAL, 0.5, loggedAt = 6))
        repository.setEntry(Entry(walk.id, 100, EntryStatus.SKIP, loggedAt = 7))
        val noteId = repository.saveNote(Note(habitId = read.id, date = 101, text = "Half a chapter"))
        val note = repository.getNote(noteId)!!

        val removed = repository.deleteHabits(listOf(read))
        assertNull(repository.getHabit(read.id))
        assertNull(repository.getNote(noteId))
        assertEquals(listOf("Walk"), repository.observeHabits().first().map { it.name })

        repository.restore(removed)
        assertEquals(read, repository.getHabit(read.id))
        assertEquals(Entry(read.id, 100, EntryStatus.DONE, loggedAt = 5), repository.getEntry(read.id, 100))
        assertEquals(Entry(read.id, 101, EntryStatus.PARTIAL, 0.5, loggedAt = 6), repository.getEntry(read.id, 101))
        assertEquals(note, repository.getNote(noteId))
        // The other habit was never touched.
        assertEquals(Entry(walk.id, 100, EntryStatus.SKIP, loggedAt = 7), repository.getEntry(walk.id, 100))
    }

    @Test fun deletingSeveralAtOnceRestoresThemAllInTheirOrder() = runBlocking {
        val ids = listOf("Wake", "Read", "Water").map { repository.saveHabit(Habit(name = it, icon = "leaf", colorHue = 150)) }
        val habits = ids.map { repository.getHabit(it)!! }
        val removed = repository.deleteHabits(habits.take(2))
        assertEquals(listOf("Water"), repository.observeHabits().first().map { it.name })
        repository.restore(removed)
        assertEquals(listOf("Wake", "Read", "Water"), repository.observeHabits().first().map { it.name })
    }

    @Test fun archiveAndItsUndo() = runBlocking {
        val id = repository.saveHabit(Habit(name = "Read", icon = "book", colorHue = 215))
        repository.setArchived(id, true)
        assertTrue(repository.observeHabits().first().isEmpty())
        repository.setArchived(id, false)
        assertEquals(listOf("Read"), repository.observeHabits().first().map { it.name })
    }

    @Test fun aCsvAddsAroundADayLoggedMeanwhileAndUndoTakesOutOnlyItsOwn() = runBlocking {
        val read = repository.saveHabit(Habit(name = "Read", icon = "book", colorHue = 215, createdAt = 0))
        val plan = CsvImport.read(
            "date,habit,status,note\n2026-11-01,Read,done,from the file\n2026-11-02,Read,done,\n2026-11-01,Run,done,",
            listOf(repository.getHabit(read)!!), emptyList(), emptyList(), HABIT_HUES, today = java.time.LocalDate.of(2026, 11, 20),
        )!!
        val day = java.time.LocalDate.of(2026, 11, 1).toEpochDay()
        val mine = Entry(read, day, EntryStatus.SKIP, loggedAt = 5)
        repository.setEntry(mine)

        val undo = repository.addImport(plan)
        assertEquals(mine, repository.getEntry(read, day))
        assertNull(repository.getNote(read, day))
        assertEquals(EntryStatus.DONE, repository.getEntry(read, day + 1)?.status)
        assertEquals(listOf("Read", "Run"), repository.observeHabits().first().map { it.name })

        undo()
        assertEquals(mine, repository.getEntry(read, day))
        assertNull(repository.getEntry(read, day + 1))
        assertEquals(listOf("Read"), repository.observeHabits().first().map { it.name })
    }
}
