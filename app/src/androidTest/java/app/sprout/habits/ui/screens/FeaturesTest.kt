package app.sprout.habits.ui.screens

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.sprout.habits.data.EntryStatus
import app.sprout.habits.data.Feature
import app.sprout.habits.data.Habit
import app.sprout.habits.data.HealthConnect
import app.sprout.habits.data.HealthSource
import app.sprout.habits.data.ReminderType
import app.sprout.habits.data.Settings
import app.sprout.habits.data.TrackType
import app.sprout.habits.data.backup.BackupManager
import app.sprout.habits.ui.edit.EditHabitScreen
import app.sprout.habits.ui.edit.EditHabitViewModel
import app.sprout.habits.ui.journal.JournalScreen
import app.sprout.habits.ui.journal.JournalViewModel
import app.sprout.habits.ui.more.HabitOptionsScreen
import app.sprout.habits.ui.more.RemindersAlarmsScreen
import app.sprout.habits.ui.today.FeaturesCard
import app.sprout.habits.ui.today.MakeItYoursSheet
import app.sprout.habits.ui.today.TodayScreen
import app.sprout.habits.ui.today.TodayViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The optional extras: their switches in More, Today's card and Make it yours, and what each one hides (design 2026-12-31, 25). */
@RunWith(AndroidJUnit4::class)
class FeaturesTest : ScreenTest() {
    private val saved: Settings get() = runBlocking { settings.settings.first() }
    private val opened = mutableListOf<String>()

    @Before fun asOnANewInstall() = turnOn()

    private fun limit(name: String) = habit(name, target = 2.0, unit = "cups") { it.copy(atMost = true) }
    private fun alarm(name: String) = habit(name) { it.copy(reminderMinutes = 420, reminderType = ReminderType.ALARM) }

    private fun openOptions(vararg habits: Habit, health: Boolean = true) {
        show {
            val s by settings.settings.collectAsState(saved)
            HabitOptionsScreen(s, habits.toList(), health, onWeekStart = {}, onChange = { feature, on -> scope.launch { settings.setFeature(feature, on) } }, onBack = { opened += "back" })
        }
        waitForText("Habit options")
    }

    private fun openSheet(vararg habits: Habit, health: Boolean = true) {
        show {
            val s by settings.settings.collectAsState(saved)
            MakeItYoursSheet(s.features, habits.toList(), health, onChange = { feature, on -> scope.launch { settings.setFeature(feature, on) } }, onDismiss = { opened += "done" })
        }
        waitForText("Make it yours")
    }

    private fun openReminders(vararg habits: Habit) {
        show {
            val s by settings.settings.collectAsState(saved)
            RemindersAlarmsScreen(s, settings, habits.toList()) {}
        }
        waitForText("Default reminder")
    }

    private fun switch(title: String) = rule.onNode(hasText(title) and isToggleable())
    private fun tap(title: String) = switch(title).performScrollTo().performClick()

    // ---- the switches ----

    private fun eachTurnsOnItsOwn(rows: Map<String, Feature>) {
        rows.keys.forEach { switch(it).assertIsOff() }
        val on = mutableSetOf<Feature>()
        rows.forEach { (title, feature) ->
            tap(title)
            on += feature
            waitFor("$title to be on") { saved.features == on }
            switch(title).assertIsOn()
        }
    }

    private val inOptions = mapOf("Time-of-day groups" to Feature.GROUPS, "Limits" to Feature.LIMITS, "Timer" to Feature.TIMER, "Health Connect" to Feature.HEALTH)

    @Test fun habitOptionsStartOffAndEachTurnsOnItsOwn() {
        openOptions()
        eachTurnsOnItsOwn(inOptions)
    }

    @Test fun makeItYoursHasAllSix() {
        openSheet()
        eachTurnsOnItsOwn(inOptions + mapOf("Alarms" to Feature.ALARMS, "Note prompt" to Feature.NOTE_PROMPT))
        rule.onNodeWithText("Done").performClick()
        waitFor("the sheet to close") { opened == listOf("done") }
    }

    @Test fun anExtraNothingUsesGoesOffAtOnce() {
        turnOn(*Feature.entries.toTypedArray())
        openSheet(habit("Read"))
        listOf("Time-of-day groups", "Note prompt", "Limits", "Timer", "Alarms", "Health Connect").forEach(::tap)
        waitFor("all to be off") { saved.features.isEmpty() }
    }

    @Test fun limitsInUseAskFirstAndNameTheHabits() {
        turnOn(Feature.LIMITS)
        openOptions(limit("Coffee"), limit("Phone time"), habit("Read"))
        tap("Limits")
        waitForText("Turn off limits?")
        rule.onNodeWithText("Coffee and Phone time use a limit. They keep working, and Limit leaves New habit.").assertExists()
        rule.onNodeWithText("Cancel").performClick()
        rule.waitForIdle()
        assertEquals(setOf(Feature.LIMITS), saved.features)
        tap("Limits")
        waitForText("Turn off limits?")
        rule.onNodeWithText("Turn off").performClick()
        waitFor("limits to be off") { saved.features.isEmpty() }
    }

    @Test fun manyHabitsReadRight() {
        turnOn(Feature.LIMITS)
        openOptions(limit("Coffee"), limit("Phone time"), limit("Sugar"), limit("Snacks"), limit("TV"))
        tap("Limits")
        waitForText("Coffee, Phone time and 3 more use a limit. They keep working, and Limit leaves New habit.")
    }

    @Test fun theSheetAsksToo() {
        turnOn(Feature.LIMITS)
        openSheet(limit("Coffee"))
        tap("Limits")
        waitForText("Turn off limits?")
        rule.onNodeWithText("Turn off").performClick()
        waitFor("limits to be off") { saved.features.isEmpty() }
    }

    @Test fun phonesWithoutHealthConnectDontNameIt() {
        openOptions(health = false)
        rule.onAllNodesWithText("Health Connect").assertCountEquals(0)
    }

    @Test fun ringLikeAnAlarmAsksWhileAHabitRings() {
        openReminders(alarm("Wake up"))
        tap("Ring like an alarm")
        waitFor("alarms to be on") { saved.features == setOf(Feature.ALARMS) }
        tap("Ring like an alarm")
        waitForText("Wake up uses an alarm. It keeps ringing, and Alarm leaves New habit.")
        rule.onNodeWithText("Turn off").performClick()
        waitFor("alarms to be off") { saved.features.isEmpty() }
    }

    // ---- where the choice is kept ----

    /** An update: what habits already use is on, once. After that the choice is the person's. */
    @Test fun anUpdateTurnsOnOnlyWhatIsUsedAndOnlyOnce() = runBlocking {
        settings.startFeatures { error("there is a choice already") }
        assertEquals(emptySet<Feature>(), saved.features)
        assertEquals(setOf(Feature.LIMITS, Feature.ALARMS), Feature.usedIn(listOf(limit("Coffee"), alarm("Wake up"), habit("Read"))))
    }

    @Test fun aBackupBringsItsSwitches() = runBlocking {
        val backups = BackupManager(repository, settings)
        turnOn(Feature.TIMER, Feature.GROUPS)
        limit("Coffee")
        val file = backups.createBackup()
        turnOn(Feature.ALARMS)
        val before = backups.restore(file)
        assertEquals(setOf(Feature.TIMER, Feature.GROUPS), saved.features)
        backups.restore(before) // Undo
        assertEquals(setOf(Feature.ALARMS), saved.features)
        // From before there were switches: what its habits use is on, and nothing goes off.
        backups.restore(file.copy(settings = file.settings!!.copy(features = null)))
        assertEquals(setOf(Feature.ALARMS, Feature.LIMITS), saved.features)
    }

    // ---- Today's card ----

    private fun openToday() {
        val model = keep(TodayViewModel(repository, settings, strings, timer = timer))
        show {
            TodayScreen(model, onAddHabit = {}, onOpenHabit = {}, onAddNote = {}, featuresCard = {
                FeaturesCard(onNotNow = { opened += "not now" }, onLook = { opened += "look" })
            })
        }
    }

    @Test fun theCardOffersTheExtras() {
        habit("Read")
        openToday()
        waitForText("Want more?")
        rule.onNodeWithText("Timer, alarms, groups and more. Turn on only what helps.").assertExists()
        rule.onNodeWithText("Not now").performClick()
        rule.onNodeWithText("Have a look").performClick()
        assertEquals(listOf("not now", "look"), opened)
    }

    // ---- what is hidden while it is off ----

    @Test fun todayHasGroupsOnlyWhileTheyAreOn() {
        habit("Read") { it.copy(reminderMinutes = 8 * 60) }
        habit("Walk") { it.copy(reminderMinutes = 19 * 60) }
        openToday()
        waitForText("Walk")
        rule.onAllNodesWithText("Morning").assertCountEquals(0)
        turnOn(Feature.GROUPS)
        waitForText("Morning")
        waitForText("Evening")
        turnOn()
        waitFor("the headers to go") { rule.onAllNodesWithText("Morning").fetchSemanticsNodes().isEmpty() }
    }

    /** Ticking a card moves it down with the groups off too (user, 2026-12-31). */
    @Test fun aDoneCardGoesDownWithoutGroups() {
        val read = habit("Read") { it.copy(reminderMinutes = 8 * 60) }
        habit("Walk") { it.copy(reminderMinutes = 19 * 60) }
        openToday()
        waitForText("Walk")
        fun top(text: String) = rule.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y
        assertTrue(top("Read") < top("Walk"))
        log(read, 0)
        waitFor("Read to go under Walk") { top("Read") > top("Walk") }
    }

    @Test fun theJournalAsksOnlyWhileThePromptIsOn() {
        log(habit("Read"), 0)
        val model = keep(JournalViewModel(repository, settings, strings))
        show { JournalScreen(model, today.dayOfWeek, onAddNote = {}, onOpenNote = {}, onWriteAbout = {}) }
        waitForText("No notes yet")
        rule.onAllNodesWithText("How did today go?").assertCountEquals(0)
        turnOn(Feature.NOTE_PROMPT)
        waitForText("How did today go?")
    }

    private fun edit(habit: Habit? = null) {
        val model = keep(EditHabitViewModel(repository, settings, habit?.id ?: 0, actions))
        show { EditHabitScreen(model, HealthConnect(context, repository), onClose = { opened += "closed" }, onDeleted = {}) }
        waitForText(if (habit == null) "New habit" else "Edit habit")
    }

    @Test fun newHabitIsPlain() {
        edit()
        rule.onNodeWithText("Measure").performScrollTo().performClick()
        rule.onNodeWithText("Target").assertExists()
        rule.onAllNodesWithContentDescription("Count it as, Target").assertCountEquals(0)
        rule.onAllNodesWithText("Fill in from Health Connect").assertCountEquals(0)
        rule.onNodeWithText("Tap the reminder to change its time.").performScrollTo().assertExists()
        rule.onNodeWithText("9:00", substring = true).performScrollTo().performClick()
        waitForText("Set reminder")
        rule.onAllNodesWithText("Rings full screen", substring = true).assertCountEquals(0)
        rule.onAllNodesWithText("Alarm").assertCountEquals(0)
    }

    /** Off only hides: saving a habit that uses a feature must not take it away. */
    @Test fun editingKeepsWhatIsHidden() {
        val coffee = habit("Coffee", target = 2.0, unit = "cups") {
            it.copy(atMost = true, reminderMinutes = 420, reminderType = ReminderType.ALARM, healthSource = HealthSource.STEPS)
        }
        edit(coffee)
        waitForText("Limit")
        rule.onAllNodesWithContentDescription("Count it as, Limit").assertCountEquals(0)
        rule.onNodeWithText("Alarm · every day").performScrollTo().performClick()
        waitForText("Set reminder")
        rule.onNodeWithText("Set reminder").performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Save").performClick()
        waitFor("the screen to close") { opened == listOf("closed") }
        val after = stored(coffee)
        assertTrue(after.atMost)
        assertEquals(ReminderType.ALARM, after.reminderType)
        assertEquals(HealthSource.STEPS, after.healthSource)
    }

    private fun holdWorkout(): Habit {
        val workout = habit("Workout", target = 45.0, unit = "min") { it.copy(trackType = TrackType.AMOUNT, step = 5.0) }
        val model = keep(TodayViewModel(repository, settings, strings, timer = timer))
        show { TodayScreen(model, onAddHabit = {}, onOpenHabit = {}, onAddNote = {}) }
        waitForText("Workout")
        rule.runOnIdle { model.openLogSheet(workout.id) }
        waitForText("Save")
        return workout
    }

    @Test fun theAmountSheetHasNoTimer() {
        holdWorkout()
        rule.onAllNodesWithText("Timer").assertCountEquals(0)
    }

    /** Turned off while one runs: that one can still be stopped, and its time is kept. */
    @Test fun aRunningTimerCanStillBeStopped() {
        val workout = holdWorkout()
        runBlocking { timer.start(workout.id, day, 10 * 60_000L) }
        waitForText("Stop")
        rule.onNodeWithContentDescription("Stop").performClick()
        rule.waitForIdle()
        rule.onAllNodesWithText("Resume").assertCountEquals(0)
        rule.onNodeWithText("Save").performScrollTo().performClick()
        waitFor("the time to be logged") { entry(workout)?.let { it.status == EntryStatus.PARTIAL && it.amount == 10.0 } == true }
    }

    @Test fun remindersWithoutAlarmsHasOnlyWhatNotificationsNeed() {
        openReminders()
        listOf("Ring like an alarm", "Send notifications", "Notification sound").forEach { rule.onNodeWithText(it).performScrollTo().assertExists() }
        listOf("Ring alarms on time", "Show alarms full screen", "On this phone", "Alarm sound", "Vibrate").forEach { rule.onAllNodesWithText(it).assertCountEquals(0) }
        turnOn(Feature.ALARMS)
        waitForText("Alarm sound")
    }
}
