package app.sprout.habits.data

import android.content.Context
import android.content.ContextWrapper
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The database of 1.6 (version 5), written as Room wrote it, opened by this version. Room checks
 * every column and default against the entities as it opens, and fails if one is off.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val folder = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "migration-test")
    private var db: AsusualDatabase? = null

    /** Keeps the database out of the app's own. */
    private inner class Elsewhere(base: Context) : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this
        override fun getDatabasePath(name: String): File = File(folder, name)
        // Android 8 opens it through these instead.
        override fun openOrCreateDatabase(name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?) = openOrCreateDatabase(name, mode, factory, null)
        override fun openOrCreateDatabase(name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?, handler: DatabaseErrorHandler?): SQLiteDatabase =
            SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name).path, factory, handler)
    }

    private fun open() = AsusualDatabase.create(Elsewhere(InstrumentationRegistry.getInstrumentation().targetContext)).also { db = it }

    @Before fun writeVersion5() {
        folder.deleteRecursively()
        folder.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(File(folder, "sprout.db"), null).use { old ->
            VERSION_5.forEach(old::execSQL)
            old.execSQL(
                "INSERT INTO habit VALUES (1,'Read','menu_book',215,'AMOUNT',20.0,'pages','MINUTES',5.0,127,540,'ALARM',1,1,0,0,1000)," +
                    "(2,'Walk','walk',150,'CHECK',1.0,'','MINUTES',1.0,31,NULL,'NOTIFICATION',0,0,1,1,2000)",
            )
            old.execSQL("INSERT INTO entry VALUES (1,20000,'PARTIAL',8.0,5000),(1,20001,'SKIP',0.0,NULL),(2,20000,'DONE',1.0,6000)")
            old.execSQL("INSERT INTO note VALUES (7,1,20000,'Fell asleep',7000)")
            old.version = 5
        }
    }

    @After fun clean() {
        db?.close()
        folder.deleteRecursively()
    }

    @Test fun everythingFromVersion5IsKept() = runBlocking {
        val repository = HabitRepository(open())
        val (habits, entries, notes) = repository.snapshot()
        assertEquals(
            listOf(
                Habit(1, "Read", "menu_book", 215, TrackType.AMOUNT, 20.0, "pages", step = 5.0, reminderMinutes = 540, reminderType = ReminderType.ALARM, askForNote = true, createdAt = 1000),
                Habit(2, "Walk", "walk", 150, daysMask = 31, showOnWidget = false, sortOrder = 1, archived = true, createdAt = 2000),
            ),
            habits.sortedBy { it.id },
        )
        assertEquals(
            listOf(Entry(1, 20000, EntryStatus.PARTIAL, 8.0, 5000), Entry(1, 20001, EntryStatus.SKIP), Entry(2, 20000, EntryStatus.DONE, 1.0, 6000)),
            entries.sortedWith(compareBy({ it.habitId }, { it.date })),
        )
        assertEquals(listOf(Note(7, 1, 20000, "Fell asleep", 7000)), notes)
    }

    @Test fun theNewFieldsCanBeUsedAfterwards() = runBlocking {
        val repository = HabitRepository(open())
        val read = repository.getHabit(1)!!
        val changed = read.copy(timesPerWeek = 3, atMost = true, pauses = "20010-", extraReminders = "780", healthSource = HealthSource.STEPS)
        repository.saveHabit(changed)
        repository.setEntry(Entry(1, 20002, EntryStatus.DONE, 20.0, fromHealth = true))
        db!!.close()
        // And again from the file, now version 6.
        val again = HabitRepository(open())
        assertEquals(changed, again.getHabit(1))
        assertEquals(true, again.getEntry(1, 20002)!!.fromHealth)
        // Deleting still takes the days and notes along.
        again.deleteHabit(changed)
        assertNull(again.getEntry(1, 20000))
        assertEquals(emptyList<Note>(), again.observeNotes().first())
    }

    private companion object {
        /** `createSql` from schemas/…/5.json. */
        val VERSION_5 = listOf(
            "CREATE TABLE IF NOT EXISTS `habit` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `icon` TEXT NOT NULL, `colorHue` INTEGER NOT NULL, `trackType` TEXT NOT NULL, `target` REAL NOT NULL, `unit` TEXT NOT NULL, `durationUnit` TEXT NOT NULL DEFAULT 'MINUTES', `step` REAL NOT NULL DEFAULT 1, `daysMask` INTEGER NOT NULL, `reminderMinutes` INTEGER, `reminderType` TEXT NOT NULL DEFAULT 'NOTIFICATION', `askForNote` INTEGER NOT NULL, `showOnWidget` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, `archived` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `entry` (`habitId` INTEGER NOT NULL, `date` INTEGER NOT NULL, `status` TEXT NOT NULL, `amount` REAL NOT NULL, `loggedAt` INTEGER, PRIMARY KEY(`habitId`, `date`), FOREIGN KEY(`habitId`) REFERENCES `habit`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_entry_date` ON `entry` (`date`)",
            "CREATE TABLE IF NOT EXISTS `note` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `habitId` INTEGER NOT NULL, `date` INTEGER NOT NULL, `text` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, FOREIGN KEY(`habitId`) REFERENCES `habit`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_note_habitId` ON `note` (`habitId`)",
            "CREATE INDEX IF NOT EXISTS `index_note_date` ON `note` (`date`)",
            "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
            "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '1297bd092e769a033256dc10be6299fe')",
        )
    }
}
