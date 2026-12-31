package app.sprout.habits.ui.screens

import android.app.AlarmManager
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.sprout.habits.R
import app.sprout.habits.data.Habit
import app.sprout.habits.data.HealthConnect
import app.sprout.habits.data.HealthSource
import app.sprout.habits.data.ReminderType
import app.sprout.habits.data.TrackType
import app.sprout.habits.domain.Pause
import app.sprout.habits.domain.encodePauses
import app.sprout.habits.domain.parsePauses
import app.sprout.habits.domain.reminderTimes
import app.sprout.habits.ui.edit.EditHabitScreen
import app.sprout.habits.ui.edit.EditHabitViewModel
import app.sprout.habits.ui.edit.backLabel
import app.sprout.habits.ui.today.TodayViewModel
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** New habit and Edit habit: goals, days, limits, reminder times and the Pause row (2.0.0). */
@RunWith(AndroidJUnit4::class)
class EditHabitScreenTest : ScreenTest() {
    private var closed = 0

    @Before fun nineByDefault() = runBlocking { settings.setDefaultReminderMinutes(9 * 60); Unit }

    private var model by mutableStateOf<EditHabitViewModel?>(null)

    private fun open(habit: Habit? = null) {
        val first = model == null
        closed = 0
        model = keep(EditHabitViewModel(repository, settings, habit?.id ?: 0, actions))
        if (first) show { key(model) { EditHabitScreen(model!!, HealthConnect(context, repository), onClose = { closed++ }, onDeleted = {}) } }
        waitForText(if (habit == null) "New habit" else "Edit habit")
        habit?.let { waitForText(it.name) }
    }

    private fun saveButton() = rule.onNodeWithContentDescription("Save")

    /** Saves and reads the habit back, the new one when [before] is null. */
    private fun save(before: Habit? = null): Habit {
        saveButton().assertIsEnabled().performClick()
        waitFor("the screen to close") { closed == 1 }
        return if (before != null) stored(before) else runBlocking { repository.observeHabits().first().last() }
    }

    private fun field(label: String) = rule.onNode(hasSetTextAction() and hasText(label))
    private fun type(label: String, text: String) {
        field(label).performScrollTo().performTextClearance()
        field(label).performTextInput(text)
    }

    private fun tap(text: String) = rule.onNodeWithText(text).performScrollTo().performClick()
    private fun press(label: String) = rule.onNodeWithContentDescription(label).performScrollTo().performClick()
    private fun inSheet(text: String) = rule.onNode(hasText(text) and hasClickAction() and hasAnyAncestor(isDialog()))
    private fun time(minutes: Int) = TodayViewModel.formatTime(minutes)
    private fun chip(minutes: Int) = rule.onNode(SemanticsMatcher("chip ${time(minutes)}") { it.config.getOrNull(SemanticsActions.OnClick)?.label == "Change ${time(minutes)}" })
    private fun assertChips(vararg minutes: Int) {
        minutes.forEach { chip(it).assertExists() }
        rule.onAllNodes(hasContentDescription("Remove", substring = true)).assertCountEquals(minutes.size)
    }
    private fun reminderSwitch(shown: String) = rule.onNode(isToggleable() and hasAnyAncestor(hasText(shown)))
    private fun gone(text: String) = rule.onAllNodesWithText(text).assertCountEquals(0)

    private fun countAs(kind: String, now: String) {
        press("Count it as, $now")
        inSheet(kind).performClick()
        inSheet("Done").performClick()
        rule.waitForIdle()
    }

    /** The hours are the wheel's first column, so the first match is an hour, not minutes. */
    private fun pickHour(hour: String) {
        rule.onAllNodes(hasText(hour) and hasAnyAncestor(isDialog())).onFirst().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Set reminder").performClick()
        rule.waitForIdle()
    }

    private fun addTime() {
        tap("Add time")
        rule.onNodeWithText("Set reminder").performClick()
        rule.waitForIdle()
    }

    // Name and goal

    @Test fun aNameOfSpacesCantBeSavedAndSpacesAroundItGo() {
        open()
        saveButton().assertIsNotEnabled()
        type("Name", "   ")
        saveButton().assertIsNotEnabled()
        type("Name", "  Stretch ")
        assertEquals("Stretch", save().name)
    }

    /** The tile opens the sheet; a tap counts at once, and an icon from All icons comes back to it. */
    @Test fun theTileOpensIconAndColour() {
        open()
        type("Name", "Save up")
        press("Icon and colour")
        waitForText("Icon and colour")
        rule.onNodeWithContentDescription("Run").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Run").assertIsSelected()
        rule.onNodeWithContentDescription("Teal").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Teal").assertIsSelected()
        rule.onNodeWithContentDescription("Money").assertDoesNotExist()
        rule.onNodeWithText("All icons").performScrollTo().performClick()
        waitForText("Choose icon")
        rule.onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).performTextInput("money")
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Money").performClick()
        rule.onNodeWithText("Use this icon").performClick()
        waitFor("the picker to close") { rule.onAllNodesWithText("Choose icon").fetchSemanticsNodes().isEmpty() }
        rule.onNodeWithContentDescription("Money").assertIsSelected()
        rule.onNodeWithText("Done").performClick()
        rule.waitForIdle()
        val saved = save()
        assertEquals("savings" to 192, saved.icon to saved.colorHue)
    }

    @Test fun aGoalNeedsANumberAboveZero() {
        open()
        type("Name", "Walk")
        tap("Measure")
        saveButton().assertIsNotEnabled()
        listOf("0", "0,0", ".", "1.2.3").forEach { type("Target", it); saveButton().assertIsNotEnabled() }
        type("Target", "1,5")
        type("Unit", "km ")
        type("Step", "0")
        saveButton().assertIsNotEnabled()
        type("Step", "0,25")
        val habit = save()
        assertEquals(listOf(1.5, 0.25), listOf(habit.target, habit.step))
        assertEquals("km", habit.unit)
        assertFalse(habit.atMost)
    }

    @Test fun lettersInTheGoalAreIgnoredAndAnEmptyStepIsOne() {
        open()
        type("Name", "Walk")
        tap("Measure")
        type("Target", "-2a0")
        field("Step").performScrollTo().performTextClearance()
        val habit = save()
        assertEquals(20.0, habit.target, 0.0)
        assertEquals(1.0, habit.step, 0.0)
    }

    // Any days

    @Test fun anyDaysGoesFromOneToSix() {
        open()
        type("Name", "Swim")
        tap("Any days")
        rule.onNodeWithContentDescription("3 days a week").assertExists()
        repeat(2) { press("Fewer days") }
        rule.onNodeWithContentDescription("1 day a week").assertExists()
        rule.onNodeWithContentDescription("Fewer days").assertIsNotEnabled()
        repeat(5) { press("More days") }
        rule.onNodeWithContentDescription("6 days a week").assertExists()
        rule.onNodeWithContentDescription("More days").assertIsNotEnabled()
        assertEquals(6, save().timesPerWeek)
    }

    @Test fun anyDaysNamesTheWeekAsItIsSet() {
        open()
        tap("Any days")
        val first = today.minusDays(3).dayOfWeek
        fun name(d: java.time.DayOfWeek) = d.getDisplayName(TextStyle.FULL, Locale.getDefault())
        rule.onNodeWithText("Any 3 days you like, ${name(first)} to ${name(first.plus(6))}.").performScrollTo().assertExists()
        repeat(2) { press("Fewer days") }
        rule.onNodeWithText("Any 1 day you like, ${name(first)} to ${name(first.plus(6))}.").assertExists()
    }

    @Test fun withoutAWeekdayOnlyAnyDaysCanBeSaved() {
        open()
        type("Name", "Swim")
        java.time.DayOfWeek.entries.forEach { press(it.getDisplayName(TextStyle.FULL, Locale.getDefault())) }
        rule.onNodeWithText("Pick at least one day").assertExists()
        saveButton().assertIsNotEnabled()
        tap("Any days")
        gone("Pick at least one day")
        assertEquals(3, save().timesPerWeek)
    }

    @Test fun backToPickDaysKeepsTheWeekdaysAndDropsTheGoal() {
        val swim = habit("Swim") { it.copy(timesPerWeek = 2, daysMask = 0b001_1111) }
        open(swim)
        rule.onNodeWithText("Any days").performScrollTo().assertIsSelected()
        rule.onNodeWithContentDescription("2 days a week").assertExists()
        tap("Pick days")
        rule.onNodeWithText("Weekdays").assertExists()
        val saved = save(swim)
        assertNull(saved.timesPerWeek)
        assertEquals(0b001_1111, saved.daysMask)
    }

    // Limits

    @Test fun aLimitHasNoAnyDays() {
        open()
        type("Name", "Coffee")
        tap("Any days")
        tap("Measure")
        type("Target", "2")
        countAs("Limit", now = "Target")
        gone("Any days")
        rule.onNodeWithText("Every day").assertExists()
        // The hint is the limit's, unless this phone offers Health Connect's row under it.
        rule.onNodeWithText("The ring fills towards the limit. At or under it is done.").assertExists()
        val habit = save()
        assertTrue(habit.atMost)
        assertNull(habit.timesPerWeek)
    }

    @Test fun backToTargetBringsAnyDaysBack() {
        open()
        type("Name", "Read")
        tap("Any days")
        tap("Measure")
        type("Target", "20")
        countAs("Limit", now = "Target")
        countAs("Target", now = "Limit")
        rule.onNodeWithText("Any days").performScrollTo().assertIsSelected()
        val habit = save()
        assertFalse(habit.atMost)
        assertEquals(3, habit.timesPerWeek)
    }

    @Test fun countItAsShowsWhatIsPickedAndWhatItMeans() {
        val coffee = habit("Coffee", 2.0, "cups") { it.copy(atMost = true) }
        open(coffee)
        press("Count it as, Limit")
        inSheet("Limit").assertIsSelected()
        inSheet("Target").assertIsNotSelected()
        rule.onNodeWithText("At most this much, like 2 cups").assertExists()
        inSheet("Done").performClick()
        assertTrue(save(coffee).atMost)
    }

    @Test fun aLimitTurnedIntoACheckOffIsNoLongerALimit() {
        val coffee = habit("Coffee", 2.0, "cups") { it.copy(atMost = true, healthSource = HealthSource.STEPS) }
        open(coffee)
        tap("Check off")
        rule.onNodeWithText("Any days").performScrollTo().assertExists()
        val saved = save(coffee)
        assertEquals(TrackType.CHECK, saved.trackType)
        assertFalse(saved.atMost)
        assertEquals(HealthSource.NONE, saved.healthSource)
        assertEquals("" to 1.0, saved.unit to saved.target)
    }

    @Test fun aLimitWithoutAWeekdayCantBeSaved() {
        val swim = habit("Coffee", 2.0, "cups") { it.copy(timesPerWeek = 3, daysMask = 0) }
        open(swim)
        saveButton().assertIsEnabled()
        countAs("Limit", now = "Target")
        rule.onNodeWithText("Pick at least one day").assertExists()
        saveButton().assertIsNotEnabled()
    }

    // Reminders

    @Test fun upToFiveTimesAndTheLastStaysInTheDay() {
        open()
        type("Name", "Drink water")
        gone("Add time")
        reminderSwitch("Off · tap to set a time").performScrollTo().performClick()
        rule.waitForIdle()
        repeat(4) { addTime() }
        assertChips(9 * 60, 13 * 60, 17 * 60, 21 * 60, 23 * 60)
        gone("Add time")
        rule.onNodeWithText("Tap a time to change it. Later ones skip if it’s done.").assertExists()
        assertEquals(listOf(9, 13, 17, 21, 23).map { it * 60 }, save().reminderTimes())
    }

    @Test fun aNewTimeNeverRepeatsOneThatIsThere() {
        val water = habit("Water") { it.copy(reminderMinutes = 19 * 60, extraReminders = "${23 * 60}") }
        open(water)
        addTime() // 11 PM is taken, so the hour before it
        assertChips(19 * 60, 22 * 60, 23 * 60)
        assertEquals(listOf(19 * 60, 22 * 60, 23 * 60), save(water).reminderTimes())
    }

    @Test fun aTimeCanBeRemovedAndThenAddedAgain() {
        val water = habit("Water") { it.copy(reminderMinutes = 480, extraReminders = "600,720,840,960") }
        open(water)
        gone("Add time")
        press("Remove ${time(720)}")
        gone(time(720))
        rule.onNodeWithText("Add time").assertExists()
        press("Remove ${time(960)}")
        assertEquals(listOf(480, 600, 840), save(water).reminderTimes())
    }

    @Test fun changingAChipChangesThatTimeOnly() {
        val water = habit("Water") { it.copy(reminderMinutes = 480, extraReminders = "840") }
        open(water)
        chip(840).performScrollTo().performClick()
        pickHour("3")
        assertChips(480, 900)
        assertEquals(listOf(480, 900), save(water).reminderTimes())
    }

    @Test fun theFirstTimeIsAChipFromTheStart() {
        open()
        type("Name", "Read")
        assertChips()
        reminderSwitch("Off · tap to set a time").performScrollTo().performClick()
        // On the card and as its chip.
        rule.onAllNodesWithText(time(540)).assertCountEquals(2)
        assertChips(540)
    }

    @Test fun theFirstChipMovedPastTheNextIsNoLongerFirst() {
        val water = habit("Water") { it.copy(reminderMinutes = 480, extraReminders = "540") }
        open(water)
        chip(480).performScrollTo().performClick()
        pickHour("10")
        assertChips(540, 600)
        rule.onAllNodesWithText(time(540)).assertCountEquals(2) // the card shows it now
        val saved = save(water)
        assertEquals(540 to "600", saved.reminderMinutes to saved.extraReminders)
    }

    @Test fun aChipSetToAnotherChipsTimeBecomesOne() {
        val water = habit("Water") { it.copy(reminderMinutes = 480, extraReminders = "600") }
        open(water)
        chip(480).performScrollTo().performClick()
        pickHour("10")
        assertChips(600)
        assertEquals(listOf(600), save(water).reminderTimes())
    }

    @Test fun removingTheFirstMakesTheNextTheMainOne() {
        val water = habit("Water") { it.copy(reminderMinutes = 480, extraReminders = "600,840") }
        open(water)
        press("Remove ${time(480)}")
        gone(time(480))
        assertChips(600, 840)
        rule.onAllNodesWithText(time(600)).assertCountEquals(2)
        val saved = save(water)
        assertEquals(600 to "840", saved.reminderMinutes to saved.extraReminders)
        open(saved)
        assertChips(600, 840)
        gone(time(480))
    }

    @Test fun removingTheOnlyTimeTurnsTheReminderOffAndKeepsIt() {
        val water = habit("Water") { it.copy(reminderMinutes = 480) }
        open(water)
        press("Remove ${time(480)}")
        assertChips()
        gone("Add time")
        reminderSwitch("Off · tap to set a time").assertIsOff().performClick()
        assertChips(480)
        press("Remove ${time(480)}")
        val saved = save(water)
        assertNull(saved.reminderMinutes)
        open(saved)
        rule.onNodeWithText("Off · tap to set a time").performScrollTo().assertExists()
        assertChips()
    }

    @Test fun fiveTimesComeBackAndTheFirstCanGo() {
        val water = habit("Water") { it.copy(reminderMinutes = 480, extraReminders = "600,720,840,960") }
        open(water)
        assertChips(480, 600, 720, 840, 960)
        gone("Add time")
        press("Remove ${time(480)}")
        rule.onNodeWithText("Add time").assertExists()
        val saved = save(water)
        open(saved)
        assertChips(600, 720, 840, 960)
        rule.onNodeWithText("Add time").performScrollTo().assertExists()
    }

    @Test fun offForgetsTheTimesOnlyOnceSaved() {
        val water = habit("Water") { it.copy(reminderMinutes = 480, extraReminders = "840") }
        open(water)
        reminderSwitch(time(480)).performScrollTo().assertIsOn().performClick()
        gone(time(840))
        rule.onNodeWithText("Off · tap to set a time").assertExists()
        reminderSwitch("Off · tap to set a time").performClick()
        assertChips(480, 840)
        reminderSwitch(time(480)).performClick()
        val saved = save(water)
        assertNull(saved.reminderMinutes)
        assertEquals("", saved.extraReminders)
    }

    @Test fun settingATimeTurnsTheReminderOn() {
        open()
        type("Name", "Read")
        reminderSwitch("Off · tap to set a time").performScrollTo().assertIsOff()
        tap("Off · tap to set a time")
        rule.onNodeWithText("Set reminder").performClick()
        rule.onNodeWithText("Notification · every day").assertExists()
        assertEquals(9 * 60, save().reminderMinutes)
    }

    @Test fun anAnyDaysReminderSaysWhenItStops() {
        val swim = habit("Swim") { it.copy(timesPerWeek = 3, reminderMinutes = 480) }
        open(swim)
        rule.onNodeWithText("Notification · until you’ve done 3").performScrollTo().assertExists()
        tap("Pick days")
        rule.onNodeWithText("Notification · every day").assertExists()
    }

    @Test fun anAlarmThatCantRingOffersANotificationInstead() {
        assumeTrue(Build.VERSION.SDK_INT >= 31 && !context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms())
        val wake = habit("Wake up") { it.copy(reminderMinutes = 480) }
        open(wake)
        tap("Notification · every day")
        rule.onNodeWithText("Alarm").performClick()
        waitForText("Set up alarms")
        rule.onNodeWithText("Use a notification").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Notification").assertIsSelected()
        rule.onNodeWithText("Set reminder").performClick()
        assertEquals(ReminderType.NOTIFICATION, save(wake).reminderType)
    }

    // What is saved comes back

    @Test fun everythingSavedShowsAgain() {
        val swim = habit("Swim laps", 1.5, "km") {
            it.copy(step = 0.25, timesPerWeek = 4, reminderMinutes = 1080, extraReminders = "420", askForNote = true, showOnWidget = false)
        }
        open(swim)
        listOf("Name" to "Swim laps", "Target" to "1.5", "Unit" to "km", "Step" to "0.25").forEach { (label, value) -> rule.onNode(hasSetTextAction() and hasText(label) and hasText(value)).assertExists() }
        rule.onNodeWithContentDescription("4 days a week").assertExists()
        rule.onNodeWithText("Notification · until you’ve done 4").assertExists()
        assertChips(420, 1080)
        rule.onNodeWithText("Ask for a note when I skip").performScrollTo().assertIsOn()
        rule.onNodeWithText("Show on home screen widget").assertIsOff()
        val saved = save(swim)
        assertEquals(swim.copy(reminderMinutes = 420, extraReminders = "1080"), saved)
    }

    @Test fun closingWithoutSaveChangesNothing() {
        val read = habit("Read", 20.0, "pages")
        open(read)
        type("Target", "50")
        rule.onNodeWithContentDescription("Close").performClick()
        rule.runOnIdle { assertEquals(1, closed) }
        assertEquals(read, stored(read))
    }

    // Pause

    @Test fun aNewHabitHasNoPauseAndNeitherHasAnArchivedOne() {
        open()
        gone("Pause")
        gone("Archive")
    }

    @Test fun anArchivedHabitCanBeRestoredButNotPaused() {
        val old = habit("Old") { it.copy(archived = true) }
        open(old)
        gone("Pause")
        tap("Restore")
        waitFor { !stored(old).archived }
    }

    @Test fun pausingFromTheSheetAndUndo() {
        val read = habit("Read")
        open(read)
        tap("Pause")
        rule.onNodeWithText("Pause Read").assertExists()
        inSheet("Pause").performClick()
        waitFor { stored(read).pauses.isNotEmpty() }
        assertEquals(listOf(Pause(day, day + 7)), parsePauses(stored(read).pauses))
        waitFor("the Undo message") { pending.item.value != null }
        assertEquals("Read paused until ${backLabel(today.plusDays(7))}", pending.item.value?.message)
        assertEquals(1, closed)
        pending.undo(pending.item.value!!)
        waitFor { stored(read).pauses.isEmpty() }
    }

    @Test fun aPausedHabitResumesFromItsRow() {
        val read = habit("Read") { it.copy(pauses = encodePauses(listOf(Pause(day - 2, day + 5)))) }
        open(read)
        rule.onNodeWithText("Paused until ${backLabel(today.plusDays(5))}").performScrollTo().assertExists()
        tap("Resume")
        waitFor { parsePauses(stored(read).pauses) == listOf(Pause(day - 2, day)) }
        waitFor("the Undo message") { pending.item.value?.message == "Read resumed" }
        pending.undo(pending.item.value!!)
        waitFor { parsePauses(stored(read).pauses) == listOf(Pause(day - 2, day + 5)) }
    }

    @Test fun aPauseWithoutAnEndSaysPaused() {
        val read = habit("Read") { it.copy(pauses = encodePauses(listOf(Pause(day, null)))) }
        open(read)
        rule.onNodeWithText("Paused").performScrollTo().assertExists()
        rule.onNodeWithText("Resume").assertExists()
    }

    @Test fun savingKeepsThePause() {
        val read = habit("Read") { it.copy(pauses = encodePauses(listOf(Pause(day, day + 3)))) }
        open(read)
        type("Name", "Read more")
        val saved = save(read)
        assertEquals("Read more", saved.name)
        assertEquals(read.pauses, saved.pauses)
    }
}
