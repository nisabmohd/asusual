package app.sprout.habits.ui.screens

import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.sprout.habits.data.Habit
import app.sprout.habits.data.HealthConnect
import app.sprout.habits.data.HealthSource
import app.sprout.habits.data.Settings
import app.sprout.habits.data.backup.BackupManager
import app.sprout.habits.data.backup.DriveBackup
import app.sprout.habits.data.update.PlayUpdates
import app.sprout.habits.data.update.UpdateManager
import app.sprout.habits.ui.more.AboutScreen
import app.sprout.habits.ui.more.HowToScreen
import app.sprout.habits.ui.more.MoreScreen
import app.sprout.habits.ui.more.RemindersAlarmsScreen
import java.time.DayOfWeek
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import app.sprout.habits.ui.more.HabitOptionsScreen
import app.sprout.habits.ui.more.JournalSettingsScreen
import app.sprout.habits.data.Feature
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/** More, How to use, About's Connected apps, and Reminders & alarms. */
class MoreScreensTest : ScreenTest() {
    private lateinit var before: Settings
    private val opened = mutableListOf<String>()
    private val drive by lazy { DriveBackup(context, BackupManager(repository, settings), settings) }

    private val now: Settings get() = runBlocking { settings.settings.first() }

    /** The settings are the app's own and outlive a test. */
    @Before fun startPlain() {
        before = now
        runBlocking {
            settings.setDynamicColor(false)
            settings.setAccentHue(155f)
        }
    }

    @After fun putBack() = runBlocking {
        settings.restore(before)
        settings.setWritingSuggestions(before.writingSuggestions)
        settings.setSuggestionsClearedAt(before.suggestionsClearedAt)
        Unit
    }

    private fun openMore() {
        show {
            val s by settings.settings.collectAsState(now)
            MoreScreen(s, settings, drive, { opened += "backups" }, { opened += "habit options" }, { opened += "alarms" }, { opened += "journal" }, { opened += "about" }, { opened += "how to" })
        }
        waitForText("More")
    }

    private fun tap(text: String) {
        rule.onNodeWithText(text).performScrollTo().performClick()
        rule.waitForIdle()
    }

    // ---- More ----

    /** More is a lazy list: its rows exist once they are scrolled to. */
    private fun row(text: String) = listRow(text)

    private fun pick(text: String) {
        row(text).performClick()
        rule.waitForIdle()
    }

    private fun waitForPicked(name: String) = waitFor("$name to be picked") {
        rule.onAllNodes(hasText(name) and isSelected()).fetchSemanticsNodes().size == 1
    }

    @Test fun everyRowOpensItsScreen() {
        openMore()
        listOf("Backups", "Habit options", "Reminders & alarms", "Journal", "How to use Asusual", "About Asusual").forEach(::pick)
        assertEquals(listOf("backups", "habit options", "alarms", "journal", "how to", "about"), opened)
        // How to use is the row above About.
        row("About Asusual")
        fun top(text: String) = rule.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y
        assertTrue(top("How to use Asusual") < top("About Asusual"))
    }

    @Test fun everyAccentCanBePicked() {
        openMore()
        row("Green").assertIsSelected()
        mapOf("Teal" to 192f, "Blue" to 215f, "Purple" to 275f, "Rose" to 345f, "Rust" to 12f, "Green" to 155f).forEach { (name, hue) ->
            pick(name)
            waitFor(name) { now.theme.accentHue == hue }
            waitForPicked(name)
        }
        rule.onNodeWithText("Rust").assertIsNotSelected()
    }

    @Test fun accentsSavedByOlderVersionsShowTheirSwatch() {
        // Amber, Plum and the old Green.
        runBlocking { settings.setAccentHue(38f) }
        openMore()
        row("Rust").assertIsSelected()
        runBlocking { settings.setAccentHue(330f) }
        waitForPicked("Rose")
        runBlocking { settings.setAccentHue(150f) }
        rule.onNodeWithText("Rose").assertIsSelected()
        rule.onNodeWithText("Green").assertIsNotSelected()
    }

    @Test fun theSwatchesGoWithDynamicColor() {
        assumeTrue(Build.VERSION.SDK_INT >= 31)
        openMore()
        pick("Dynamic color")
        waitFor("dynamic color") { now.theme.dynamicColor }
        rule.onNodeWithText("Teal").assertDoesNotExist()
        pick("Dynamic color")
        waitForText("Teal")
    }

    /** Backup & restore, Appearance, General, Help: every group has a header (docs/DESIGN-RULES.md 27). */
    @Test fun moreHasFourGroups() {
        openMore()
        listOf("Backup & restore", "Appearance", "General", "Help").forEach { row(it).assertIsDisplayed() }
        // What moved to its own page isn't here too.
        listOf("Week starts on", "Writing suggestions", "Features").forEach { rule.onNodeWithText(it).assertDoesNotExist() }
    }

    // ---- Habit options ----

    @Test fun theWeekStartIsPickedFromASheet() {
        show {
            val s by settings.settings.collectAsState(now)
            HabitOptionsScreen(s, emptyList(), true, onWeekStart = { runBlocking { settings.setWeekStart(it) } }, onChange = { _, _ -> }, onBack = {})
        }
        waitForText("Habit options")
        tap("Week starts on")
        waitForText("Saturday")
        rule.onNode(hasText("Saturday") and isSelectable()).performClick()
        waitFor("Saturday") { now.weekStart == DayOfWeek.SATURDAY }
    }

    // ---- Journal ----

    private fun openJournalSettings() {
        show {
            val s by settings.settings.collectAsState(now)
            JournalSettingsScreen(s, settings) { opened += "back" }
        }
        waitForText("Prompts")
    }

    @Test fun clearingSuggestionsAsksFirstAndOffersUndo() {
        runBlocking { settings.setSuggestionsClearedAt(5) }
        openJournalSettings()
        tap("Clear suggestion history")
        waitForText("Clear suggestion history?")
        rule.onNodeWithText("Clear").performClick()
        waitForText("Suggestion history cleared")
        assertTrue(now.suggestionsClearedAt > 5)
        rule.onNodeWithText("Undo").performClick()
        waitFor("the old history") { now.suggestionsClearedAt == 5L }
    }

    @Test fun theJournalSwitchesAreKept() {
        runBlocking { settings.setWritingSuggestions(true) }
        turnOn()
        openJournalSettings()
        tap("Note prompt")
        waitFor("the note prompt") { now.features == setOf(Feature.NOTE_PROMPT) }
        tap("Writing suggestions")
        waitFor("suggestions to be off") { !now.writingSuggestions }
    }

    // ---- How to use ----

    private fun openHowTo(drive: Boolean, health: Boolean) {
        show { HowToScreen(drive, health) { opened += "back" } }
        waitForText("How to use")
        listOf(
            "Swipe right", "Swipe left", "Tap the circle", "Press and hold", "Add a note",
            "Tap any day in Habits › Week", "Add time under the habit’s reminder", "Edit habit › Pause. Your streak stays safe.",
        ).forEach { rule.onNodeWithText(it).performScrollTo().assertIsDisplayed() }
    }

    @Test fun howToWithDriveAndHealthConnect() {
        openHowTo(drive = true, health = true)
        rule.onNodeWithText("More › Backups, to Google Drive").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Turn it on in a Measure habit").performScrollTo().assertIsDisplayed()
    }

    @Test fun howToWithDriveOnly() {
        openHowTo(drive = true, health = false)
        rule.onNodeWithText("More › Backups, to Google Drive").assertExists()
        rule.onNodeWithText("Health Connect").assertDoesNotExist()
    }

    @Test fun howToWithHealthConnectOnly() {
        openHowTo(drive = false, health = true)
        rule.onNodeWithText("More › Backups, to a file").assertExists()
        rule.onNodeWithText("Health Connect").assertExists()
        rule.onNode(hasText("Google Drive", substring = true)).assertDoesNotExist()
    }

    @Test fun howToWithNeither() {
        openHowTo(drive = false, health = false)
        rule.onNodeWithText("More › Backups, to a file").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Health Connect").assertDoesNotExist()
        rule.onNodeWithContentDescription("Back").performClick()
        assertEquals(listOf("back"), opened)
    }

    // ---- About → Connected apps ----

    /** A phone that allowed only [allowed] of Health Connect, or doesn't have it. */
    private class Phone(base: Context, private val allowed: Set<String> = emptySet(), private val healthConnect: Boolean = true) : ContextWrapper(base) {
        override fun checkSelfPermission(permission: String) =
            if (permission in allowed) PackageManager.PERMISSION_GRANTED else PackageManager.PERMISSION_DENIED

        override fun getSystemService(name: String): Any? = if (name == "healthconnect" && !healthConnect) null else super.getSystemService(name)
    }

    private fun openAbout(phone: Context, vararg habits: Habit) {
        val health = HealthConnect(phone, repository)
        show {
            AboutScreen(
                UpdateManager(context, settings), PlayUpdates(context, settings), drive, health,
                driveAccount = null, habits = habits.toList(), onOpenBackup = {}, onBack = {}, onOpenLicences = { opened += "licences" },
            )
        }
        waitForText("Free and open source")
    }

    private fun hasHealthConnect() = assumeTrue(HealthConnect(context, repository).available)

    @Test fun aPhoneWithNothingToConnectHasNoSection() {
        openAbout(Phone(context, healthConnect = false))
        rule.onNodeWithText("Connected apps").assertDoesNotExist()
        tap("Open-source licences")
        assertEquals(listOf("licences"), opened)
    }

    @Test fun healthConnectNotConnected() {
        hasHealthConnect()
        // A habit that asks for steps doesn't make it connected.
        openAbout(Phone(context), habit("Walk", target = 8000.0, unit = "steps") { it.copy(healthSource = HealthSource.STEPS) })
        rule.onNodeWithText("Connected apps").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Not connected").assertExists()
        // This build has no Drive.
        rule.onNodeWithText("Google Drive").assertDoesNotExist()
    }

    @Test fun healthConnectConnectedButUnused() {
        hasHealthConnect()
        openAbout(Phone(context, setOf(STEPS)), habit("Read"))
        rule.onNodeWithText("Connected, no habit uses it yet").performScrollTo().assertIsDisplayed()
    }

    @Test fun healthConnectNamesWhatItReads() {
        hasHealthConnect()
        openAbout(
            Phone(context, setOf(STEPS, SLEEP)),
            habit("Walk", target = 8000.0, unit = "steps") { it.copy(healthSource = HealthSource.STEPS) },
            habit("Sleep", target = 8.0, unit = "h") { it.copy(healthSource = HealthSource.SLEEP) },
            // Not allowed, so it isn't read.
            habit("Run", target = 30.0, unit = "min") { it.copy(healthSource = HealthSource.EXERCISE) },
        )
        rule.onNodeWithText("Reads steps, sleep for 2 habits").performScrollTo().assertIsDisplayed()
    }

    @Test fun healthConnectReadingForOneHabit() {
        hasHealthConnect()
        openAbout(Phone(context, setOf(STEPS)), habit("Walk", target = 8000.0, unit = "steps") { it.copy(healthSource = HealthSource.STEPS) })
        rule.onNodeWithText("Reads steps for 1 habit").performScrollTo().assertIsDisplayed()
    }

    // ---- Reminders & alarms ----

    private fun openReminders() {
        show {
            val s by settings.settings.collectAsState(now)
            RemindersAlarmsScreen(s, settings, emptyList()) { opened += "back" }
        }
        waitForText("Reminders & alarms")
    }

    @Test fun remindersAndAlarmsHasEveryGroup() {
        openReminders()
        listOf("Default reminder", "Send notifications", "Show over other apps", "Lock screen & pop-ups", "Battery", "Alarm sound", "Vibrate", "Notification sound")
            .forEach { rule.onNodeWithText(it).performScrollTo().assertIsDisplayed() }
        // Granted before each test.
        if (Build.VERSION.SDK_INT >= 33) rule.onNodeWithText("Send notifications").assertIsOn()
        if (Build.VERSION.SDK_INT < 31) rule.onNodeWithText("Ring alarms on time").assertDoesNotExist()
        if (Build.VERSION.SDK_INT < 34) rule.onNodeWithText("Show alarms full screen").assertDoesNotExist()
    }

    @Test fun theDefaultReminderKeepsTheTimePicked() {
        runBlocking { settings.setDefaultReminderMinutes(7 * 60 + 35) }
        openReminders()
        tap("Default reminder")
        waitForText("Set time")
        rule.onNodeWithText("Set time").performClick()
        waitFor("the sheet to close") { rule.onAllNodesWithText("Set time").fetchSemanticsNodes().isEmpty() }
        assertEquals(7 * 60 + 35, now.defaultReminderMinutes)
    }

    @Test fun vibrateAndTheAlarmSoundAreKept() {
        runBlocking {
            settings.setAlarmVibrate(true)
            settings.setAlarmSound("weft")
        }
        openReminders()
        rule.onNodeWithText("Vibrate").performScrollTo().assertIsOn()
        tap("Vibrate")
        waitFor("vibrate off") { !now.alarmVibrate }
        rule.onNodeWithText("Vibrate").assertIsOff()

        tap("Alarm sound")
        waitForText("Asusual · Soft")
        rule.onNodeWithText("Asusual · Soft").performClick()
        waitFor("the soft sound") { now.alarmSound == "weft_soft" }
    }

    private companion object {
        const val STEPS = "android.permission.health.READ_STEPS"
        const val SLEEP = "android.permission.health.READ_SLEEP"
    }
}
