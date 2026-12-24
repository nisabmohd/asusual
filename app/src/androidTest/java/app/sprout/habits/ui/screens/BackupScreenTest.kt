package app.sprout.habits.ui.screens

import android.content.ClipboardManager
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.app.ActivityOptionsCompat
import app.sprout.habits.data.Entry
import app.sprout.habits.data.EntryStatus
import app.sprout.habits.data.ExportFormat
import app.sprout.habits.data.Habit
import app.sprout.habits.data.HealthSource
import app.sprout.habits.data.Note
import app.sprout.habits.data.ReminderType
import app.sprout.habits.data.Settings
import app.sprout.habits.data.backup.BackupException
import app.sprout.habits.data.backup.BackupManager
import app.sprout.habits.data.backup.DriveBackup
import app.sprout.habits.domain.firstDay
import app.sprout.habits.ui.more.BackupRestoreScreen
import app.sprout.habits.ui.theme.ThemeMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.DayOfWeek
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

/** Backups in the build without Drive: export, and importing JSON (replaces) and CSV (adds), each with Undo. */
class BackupScreenTest : ScreenTest() {
    private lateinit var before: Settings
    private lateinit var backup: BackupManager
    private var replaced = 0
    private val folder by lazy { File(context.cacheDir, "backup-test").apply { mkdirs() } }

    /** Answers the system file picker with [file]; null is Back. */
    private var file: File? = null
    private val picker = object : ActivityResultRegistry() {
        override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
            @Suppress("UNCHECKED_CAST")
            dispatchResult(requestCode, file?.let(Uri::fromFile) as O)
        }
    }

    private val now: Settings get() = runBlocking { settings.settings.first() }

    @Before fun remember() {
        before = now
        backup = BackupManager(repository, settings, onReplace = { replaced++ })
        runBlocking { settings.setExportFormat(ExportFormat.JSON) }
    }

    @After fun putBack() = runBlocking {
        settings.restore(before)
        settings.setExportFormat(before.exportFormat)
        folder.deleteRecursively()
        Unit
    }

    private fun open() {
        val owner = object : ActivityResultRegistryOwner { override val activityResultRegistry = picker }
        show {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                val s by settings.settings.collectAsState(now)
                BackupRestoreScreen(s, settings, backup, DriveBackup(context, backup, settings), onBack = {})
            }
        }
        waitForText("Export now")
    }

    private fun import(name: String, bytes: ByteArray) {
        file = File(folder, name).apply { writeBytes(bytes) }
        rule.onNodeWithText("Import from file").performScrollTo().performClick()
    }

    private fun import(name: String, text: String) = import(name, text.toByteArray())

    private fun names() = runBlocking { repository.observeHabits().first().map { it.name } }
    private fun iso(daysAgo: Long) = today.minusDays(daysAgo).toString()

    /** A habit with everything 2.0.0 added. */
    private fun coffee() = habit("Coffee, black", target = 2.5, unit = "cups", daysAgo = 90) {
        it.copy(
            step = 0.5, atMost = true, reminderMinutes = 8 * 60, extraReminders = "780,1080", reminderType = ReminderType.ALARM,
            pauses = "${day - 40}-${day - 30},$day-", healthSource = HealthSource.NONE, askForNote = true, showOnWidget = false,
        )
    }

    private fun fill() {
        val coffee = coffee()
        log(coffee, 1, EntryStatus.PARTIAL, 3.0)
        val gym = habit("Gym") { it.copy(timesPerWeek = 3, archived = true) }
        log(gym, 2)
        val walk = habit("Walk", target = 8000.0, unit = "steps") { it.copy(healthSource = HealthSource.STEPS, daysMask = 0b11111) }
        runBlocking {
            repository.setEntry(Entry(walk.id, day - 1, EntryStatus.DONE, 8240.0, loggedAt = 7, fromHealth = true))
            repository.saveNote(Note(habitId = coffee.id, date = day - 1, text = "\"Three\", too many\nagain ☕"))
        }
    }

    // ---- Through BackupManager ----

    @Test fun everyFieldAndSettingSurvivesExportAndImport() = runBlocking {
        fill()
        settings.restore(
            before.copy(
                theme = before.theme.copy(mode = ThemeMode.DARK, accentHue = 275f, textScale = 1.15f), weekStart = DayOfWeek.SATURDAY,
                defaultReminderMinutes = 605, alarmSound = "weft_soft", alarmVibrate = false,
            ),
        )
        val saved = now
        val data = repository.snapshot()
        val out = ByteArrayOutputStream().also { backup.exportJson(it) }

        repository.replaceAll(emptyList(), emptyList(), emptyList())
        settings.restore(before)
        backup.restore(BackupManager.parse(out.toByteArray().inputStream()))
        assertEquals(data, repository.snapshot())
        assertEquals(saved, now)
        assertEquals(1, replaced)
    }

    @Test fun undoAfterARestoreBringsEverythingBack() = runBlocking {
        val small = ByteArrayOutputStream().also { backup.exportJson(it) }.toByteArray()
        fill()
        settings.setAccentHue(192f)
        val data = repository.snapshot()
        val old = backup.restore(BackupManager.parse(small.inputStream()))
        assertTrue(repository.snapshot().first.isEmpty())
        backup.restore(old)
        assertEquals(data, repository.snapshot())
        assertEquals(192f, now.theme.accentHue)
    }

    @Test fun anAccentFromAnOldBackupTurnsIntoItsSwatch() = runBlocking {
        settings.setAccentHue(38f)
        val file = backup.createBackup()
        backup.restore(file.copy(settings = file.settings!!.copy(accentHue = 38f)))
        assertEquals(12f, now.theme.accentHue)
        backup.restore(file.copy(settings = file.settings.copy(accentHue = 330f)))
        assertEquals(345f, now.theme.accentHue)
    }

    @Test fun aBadDateChangesNothing() = runBlocking {
        fill()
        val data = repository.snapshot()
        val file = backup.createBackup()
        try {
            backup.restore(file.copy(entries = file.entries.map { it.copy(date = "2026-02-30") }))
            fail("restored a date that doesn't exist")
        } catch (e: BackupException) {
            assertEquals(BackupException.Reason.BAD_DATE, e.reason)
            assertEquals("2026-02-30", e.detail)
        }
        assertEquals(data, repository.snapshot())
        // A running timer goes only when the data does.
        assertEquals(0, replaced)
    }

    @Test fun ourCsvBringsTheDaysAndNotesBack() = runBlocking {
        val read = habit("Read, daily", target = 20.0, unit = "pages")
        log(read, 2, EntryStatus.PARTIAL, 7.5)
        log(read, 1, EntryStatus.SKIP)
        repository.saveNote(Note(habitId = read.id, date = day - 2, text = "He said \"stop\", so\nI did"))
        val csv = ByteArrayOutputStream().also { backup.exportCsv(it) }.toByteArray().decodeToString()
        assertTrue(backup.readCsv(csv)!!.isEmpty)

        repository.replaceAll(emptyList(), emptyList(), emptyList())
        backup.add(backup.readCsv(csv)!!)
        val (habits, entries, notes) = repository.snapshot()
        assertEquals(Triple("Read, daily", 20.0, "pages"), habits.single().let { Triple(it.name, it.target, it.unit) })
        assertEquals(listOf(7.5 to EntryStatus.PARTIAL, 0.0 to EntryStatus.SKIP), entries.sortedBy { it.date }.map { it.amount to it.status })
        assertEquals("He said \"stop\", so\nI did", notes.single().text)
        assertEquals(day - 2, habits.single().firstDay())
    }

    @Test fun aCsvGoesToTheRightHabitWhateverItsKind() = runBlocking {
        val coffee = coffee()
        val gym = habit("Gym", daysAgo = 5) { it.copy(timesPerWeek = 3) }
        val undo = backup.add(backup.readCsv("date,habit,status,amount\n${iso(3)},COFFEE, BLACK,done,1\n${iso(3)},\"coffee, black\",done,1\n${iso(9)},gym ,done,")!!)
        assertEquals(1.0, entry(coffee, 3)!!.amount, 0.0)
        assertEquals(EntryStatus.DONE, entry(gym, 9)!!.status)
        assertEquals(day - 9, stored(gym).firstDay())
        // The habits themselves stay as they were.
        assertEquals(coffee, stored(coffee))
        undo()
        assertNull(entry(coffee, 3))
        assertNull(entry(gym, 9))
        assertEquals(gym, stored(gym))
    }

    @Test fun twentyThousandRowsAreAddedAndTakenOut() = runBlocking {
        val csv = buildString {
            append("date,habit,status,note\n")
            repeat(20) { h -> repeat(1000) { append("${iso(it.toLong())},Habit $h,done,\n") } }
        }
        val undo = backup.add(backup.readCsv(csv)!!)
        assertEquals(20 to 20_000, repository.snapshot().let { it.first.size to it.second.size })
        undo()
        assertEquals(0 to 0, repository.snapshot().let { it.first.size to it.second.size })
    }

    // ---- On the screen ----

    @Test fun aCsvAsksFirstAddsAndIsUndone() {
        val read = habit("Read", daysAgo = 1)
        log(read, 1)
        open()
        import("old-habits.csv", "date,habit,status,note\n${iso(1)},Read,skip,mine stays\n${iso(3)},Read,done,\n${iso(2)},Run,done,\"Slow, but done\"\nsoon,Run,done,\n")
        waitForText("Add 1 habit and 2 days?")
        rule.onNodeWithText("From old-habits.csv.", substring = true).assertIsDisplayed()
        rule.onNodeWithText("1 row couldn’t be read").assertIsDisplayed()
        assertEquals(listOf("Read"), names())

        rule.onNodeWithText("Add").performClick()
        waitForText("Added 1 habit and 2 days")
        assertEquals(listOf("Read", "Run"), names())
        assertEquals(EntryStatus.DONE, entry(read, 1)!!.status)
        assertEquals(day - 3, stored(read).firstDay())

        rule.onNodeWithText("Undo").performClick()
        waitFor("Run to go") { names() == listOf("Read") }
        waitFor("the old start") { stored(read).createdAt == read.createdAt }
        assertNull(entry(read, 3))
    }

    @Test fun cancelAddsNothing() {
        open()
        import("a.csv", "date,habit,status\n${iso(1)},Run,done\n")
        waitForText("Add 1 habit and 1 day?")
        rule.onNodeWithText("Cancel").performClick()
        waitFor("the sheet to close") { rule.onAllNodesWithText("Cancel").fetchSemanticsNodes().isEmpty() }
        assertEquals(emptyList<String>(), names())
        // The same file can be picked again.
        import("a.csv", "date,habit,status\n${iso(1)},Run,done\n")
        waitForText("Add 1 habit and 1 day?")
    }

    @Test fun aCsvThatIsAlreadyHereSaysSo() {
        log(habit("Read"), 1)
        open()
        import("a.csv", "date,habit,status\n${iso(1)},read,done\n")
        waitForText("Everything in this file is already here")
    }

    @Test fun anEmptyFileCannotBeRead() {
        open()
        import("empty.csv", "")
        waitForText("Couldn’t read this file")
        rule.onNodeWithText("OK").performClick()
        waitFor("the sheet to close") { rule.onAllNodesWithText("OK").fetchSemanticsNodes().isEmpty() }
        import("picture.csv", ByteArray(5_000) { (it * 7).toByte() })
        waitForText("Couldn’t read this file")
        rule.onNodeWithText("Copy instructions").performClick()
        waitForText("Copied. What you paste goes to that AI’s company.")
    }

    @Test fun theInstructionsAreCopied() {
        open()
        rule.onNodeWithText("Copy instructions for AI").performScrollTo().performClick()
        waitForText("Copied. What you paste goes to that AI’s company.")
        rule.runOnIdle {
            val clip = context.getSystemService(ClipboardManager::class.java).primaryClip
            // Only readable while the test's window has focus.
            if (clip != null) assertTrue(clip.getItemAt(0).text.contains("date,habit,status,amount,target,unit,note"))
        }
    }

    @Test fun aJsonReplacesAndUndoBringsTheOldDataBack() {
        fill()
        val json = runBlocking { ByteArrayOutputStream().also { backup.exportJson(it) }.toByteArray() }
        runBlocking { repository.replaceAll(emptyList(), emptyList(), emptyList()) }
        val mine = habit("Mine")
        log(mine, 0)
        open()
        // By its content, whatever it is called.
        import("backup.txt", json)
        waitForText("Replace your data?")
        rule.onNodeWithText("This backup has 3 habits, 3 logged days and 1 note.", substring = true).assertIsDisplayed()
        assertEquals(listOf("Mine"), names())
        rule.onNodeWithText("Replace").performClick()
        waitForText("Backup restored")
        assertEquals(listOf("Coffee, black", "Walk"), names())
        rule.onNodeWithText("Undo").performClick()
        waitFor("the old data") { names() == listOf("Mine") }
        assertEquals(EntryStatus.DONE, entry(mine)!!.status)
    }

    @Test fun aJsonSavedByAWindowsEditorIsRead() {
        habit("Read")
        val json = runBlocking { ByteArrayOutputStream().also { backup.exportJson(it) }.toByteArray() }
        open()
        // Notepad puts a byte order mark in front.
        import("backup.json", byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + json)
        waitForText("Replace your data?")
    }

    private fun refused(message: String, change: (String) -> String) {
        habit("Mine")
        val json = runBlocking { backup.encode(backup.createBackup()) }
        open()
        import("backup.json", change(json))
        waitForText(message)
        rule.onNodeWithText("Replace your data?").assertDoesNotExist()
        assertEquals(listOf("Mine"), names())
    }

    @Test fun jsonOfAnotherAppIsRefused() = refused("This isn't an Asusual backup file.") { "{\"todos\": []}" }

    @Test fun aBackupCutShortIsRefused() = refused("This isn't an Asusual backup file.") { it.take(it.length / 2) }

    @Test fun aBackupFromANewerVersionIsRefused() =
        refused("This backup was made by a newer version of Asusual. Update the app, then try again.") { it.replace("\"version\": 1", "\"version\": 99") }

    @Test fun aJsonWithABadDateSaysWhich() {
        val read = habit("Read")
        log(read, 1)
        val json = runBlocking { backup.encode(backup.createBackup()) }.replace(iso(1), "2026-13-01")
        open()
        import("bad.json", json)
        waitForText("Replace your data?")
        rule.onNodeWithText("Replace").performClick()
        waitForText("The backup has a date that can't be read: 2026-13-01")
        assertEquals(EntryStatus.DONE, entry(read, 1)!!.status)
    }

    @Test fun backingOutOfThePickerDoesNothing() {
        open()
        file = null
        rule.onNodeWithText("Import from file").performScrollTo().performClick()
        rule.onNodeWithText("Export now").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Couldn’t read this file").assertDoesNotExist()
        rule.onNodeWithText("Backup saved").assertDoesNotExist()
    }

    @Test fun exportWritesTheChosenFormat() {
        log(habit("Read"), 1)
        open()
        file = File(folder, "out")
        rule.onNodeWithText("Export now").performScrollTo().performClick()
        waitForText("Backup saved")
        assertEquals(1, BackupManager.parse(file!!.inputStream()).habits.size)
        waitForText("Last exported today", substring = true)

        rule.onNodeWithText("File format").performScrollTo().performClick()
        waitForText("Opens in any spreadsheet")
        rule.onNode(hasText("Opens in any spreadsheet") and isSelectable()).performClick()
        waitFor("CSV") { now.exportFormat == ExportFormat.CSV }
        waitFor("the sheet to close") { rule.onAllNodesWithText("Opens in any spreadsheet").fetchSemanticsNodes().isEmpty() }
        waitFor("the first message to go") { rule.onAllNodesWithText("Backup saved").fetchSemanticsNodes().isEmpty() }
        rule.onNodeWithText("Export now").performScrollTo().performClick()
        waitForText("CSV saved")
        assertEquals("date,habit,status,amount,target,unit,note\n${iso(1)},Read,done,1,1,,\n", file!!.readText())
    }
}
