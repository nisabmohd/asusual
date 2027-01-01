package app.sprout.habits.ui.screens

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.sprout.habits.data.Entry
import app.sprout.habits.data.EntryStatus
import app.sprout.habits.data.EntryStatus.DONE
import app.sprout.habits.data.EntryStatus.PARTIAL
import app.sprout.habits.data.EntryStatus.SKIP
import app.sprout.habits.data.Habit
import app.sprout.habits.data.Note
import app.sprout.habits.domain.Pause
import app.sprout.habits.domain.encodePauses
import app.sprout.habits.ui.edit.backLabel
import app.sprout.habits.ui.today.TodayScreen
import app.sprout.habits.ui.today.TodayViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Today: its groups, what counts in the score, limits, empty days, and every way to log and undo. */
@RunWith(AndroidJUnit4::class)
class TodayScreenTest : ScreenTest() {
    private var added = 0

    private fun open(waitFor: String) {
        val model = keep(TodayViewModel(repository, settings, strings, timer = timer))
        show { TodayScreen(model, onAddHabit = { added++ }, onOpenHabit = {}, onAddNote = {}) }
        waitForText(waitFor, substring = true)
    }

    private fun card(habit: Habit): SemanticsNodeInteraction {
        rule.onNode(hasScrollAction()).performScrollToNode(hasText(habit.name))
        return rule.onNodeWithText(habit.name)
    }

    private fun top(text: String) = rule.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y
    private fun assertOrder(vararg texts: String) = assertEquals(texts.toList(), texts.sortedBy(::top))
    private fun gone(text: String) = rule.onAllNodesWithText(text).assertCountEquals(0)
    private fun summary(vararg parts: String) = rule.onNodeWithText(parts.joinToString(" · ") { it.replace(' ', '\u00A0') }).assertExists()
    private fun waitForEntry(habit: Habit, status: EntryStatus?) = waitFor("${habit.name} $status") { entry(habit)?.status == status }
    private fun waitUntilGone(text: String) = waitFor("$text to go") { rule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty() }
    private fun inSheet(text: String) = rule.onNode(hasText(text) and hasAnyAncestor(isDialog()))

    private fun coffee() = habit("Coffee", 2.0, "cups") { it.copy(atMost = true) }

    // Empty days

    @Test fun noHabitsOffersToAddOne() {
        open("Nothing here yet")
        rule.onNodeWithText("Add habit").performClick()
        rule.runOnIdle { assertEquals(1, added) }
        rule.onAllNodesWithContentDescription("Add note").assertCountEquals(0)
    }

    @Test fun onlyArchivedHabitsIsLikeNone() {
        habit("Old") { it.copy(archived = true) }
        open("Nothing here yet")
    }

    @Test fun everythingPausedNamesTheFirstDayBack() {
        habit("Read") { it.copy(pauses = encodePauses(listOf(Pause(day, day + 9)))) }
        habit("Walk") { it.copy(pauses = encodePauses(listOf(Pause(day - 1, day + 4)))) }
        habit("Swim") { it.copy(pauses = encodePauses(listOf(Pause(day, null)))) }
        open("Everything is paused")
        rule.onNodeWithText("Enjoy the break. Your habits come back on ${backLabel(today.plusDays(4))}, or resume one from Habits.").assertExists()
        gone("Add habit")
    }

    @Test fun everythingPausedWithoutAnEnd() {
        habit("Read") { it.copy(pauses = encodePauses(listOf(Pause(day, null)))) }
        open("Everything is paused")
        rule.onNodeWithText("Enjoy the break. Resume a habit from Habits when you’re ready.").assertExists()
    }

    @Test fun aDayWithNothingDue() {
        habit("Read") { it.copy(daysMask = Habit.EVERY_DAY xor (1 shl (today.dayOfWeek.value - 1))) }
        habit("Walk") { it.copy(pauses = encodePauses(listOf(Pause(day, null)))) }
        open("Nothing scheduled for this day")
    }

    @Test fun aHabitIsBackOnTheDayItsPauseEnds() {
        habit("Read") { it.copy(pauses = encodePauses(listOf(Pause(day - 3, day)))) }
        open("Read")
        gone("Everything is paused")
    }

    // Groups and order

    @Test fun groupsByTheFirstReminder() {
        habit("Stretch")
        habit("Journal") { it.copy(reminderMinutes = 17 * 60) }
        habit("Walk") { it.copy(reminderMinutes = 12 * 60) }
        habit("Wake up") { it.copy(reminderMinutes = 20 * 60, extraReminders = "${11 * 60 + 59}") }
        open("Morning")
        assertOrder("Morning", "Wake up", "Afternoon", "Walk", "Evening", "Journal", "Any time", "Stretch")
    }

    @Test fun oneGroupHasNoHeader() {
        habit("Wake up") { it.copy(reminderMinutes = 420) }
        habit("Read") { it.copy(reminderMinutes = 480) }
        open("Read")
        gone("Morning")
    }

    @Test fun aGroupSaysWhenAllOfItIsDone() {
        val wake = habit("Wake up") { it.copy(reminderMinutes = 420) }
        val read = habit("Read") { it.copy(reminderMinutes = 480) }
        val stretch = habit("Stretch")
        log(wake, 0)
        log(stretch, 0, SKIP)
        open("Morning")
        gone("2 of 2")
        card(read).performTouchInput { swipeRight() }
        waitForText("2 of 2")
        // Skipped isn't done.
        gone("1 of 1")
    }

    @Test fun notDoneFirstThenStartedDoneAndSkipped() {
        val skipped = habit("Skipped one")
        val done = habit("Done one")
        val started = habit("Started one", 8.0, "glasses")
        habit("Open one")
        habit("Needed one") { it.copy(timesPerWeek = 4) }
        log(skipped, 0, SKIP)
        log(done, 0)
        log(started, 0, PARTIAL, 3.0)
        open("Open one")
        assertOrder("Needed one", "Open one", "Started one", "Done one", "Skipped one")
        rule.onNodeWithText("4 to go, 4 days left").assertExists()
        rule.onNodeWithText("3 / 8 glasses").assertExists()
    }

    // Days a week

    @Test fun aRestDayIsLeftOutOfTheScore() {
        val read = habit("Read")
        habit("Swim") { it.copy(timesPerWeek = 3) }
        log(read, 0)
        open("Swim")
        rule.onNodeWithText("100%").assertExists()
        summary("1 done")
        rule.onNodeWithText("0 of 3 this week").assertExists()
    }

    @Test fun onlyRestDaysHaveNoScore() {
        habit("Swim") { it.copy(timesPerWeek = 3) }
        open("Swim")
        gone("of today")
    }

    @Test fun aDayThatIsNeededCounts() {
        val read = habit("Read")
        habit("Swim") { it.copy(timesPerWeek = 4) }
        log(read, 0)
        open("Swim")
        rule.onNodeWithText("50%").assertExists()
        summary("1 done", "1 left")
    }

    @Test fun aReachedWeekWaitsAtTheBottomAndCanStillBeDone() {
        val swim = habit("Swim") { it.copy(timesPerWeek = 2) }
        habit("Read")
        log(swim, 1)
        log(swim, 2)
        open("Done for this week")
        assertOrder("Read", "Done for this week", "Swim")
        rule.onNodeWithText("2 of 2 this week").assertExists()
        gone("Any time")
        card(swim).performTouchInput { swipeRight() }
        waitForEntry(swim, DONE)
        waitUntilGone("Done for this week")
        waitForText("3 of 2 this week", substring = true)
    }

    @Test fun reachingTheGoalTodayKeepsTheCardWhereItIsAndUndoTakesItBack() {
        val swim = habit("Swim") { it.copy(timesPerWeek = 2) }
        log(swim, 1)
        open("1 of 2 this week")
        card(swim).performTouchInput { swipeRight() }
        waitForText("2 of 2 this week", substring = true)
        gone("Done for this week")
        rule.onNodeWithText("Undo").performClick()
        waitForEntry(swim, null)
        waitForText("1 of 2 this week")
    }

    @Test fun aSkippedRestDayIsNotScored() {
        val swim = habit("Swim") { it.copy(timesPerWeek = 3) }
        open("Swim")
        card(swim).performTouchInput { swipeLeft() }
        waitForText("Skipped")
        gone("of today")
    }

    // Limits

    @Test fun aLimitOpensItsSheetByTapSwipeAndHold() {
        val coffee = coffee()
        open("Nothing yet · at most 2 cups")
        gone("of today")
        val opened = "At most 2 cups · today"
        listOf<() -> Unit>(
            { rule.onNodeWithContentDescription("Log amount").performClick() },
            { card(coffee).performTouchInput { swipeRight() } },
            { card(coffee).performTouchInput { longClick() } },
        ).forEach { gesture ->
            gesture()
            waitForText(opened)
            rule.onNodeWithText("cups · 2 left").assertExists()
            gone("Partial")
            inSheet("Cancel").performScrollTo().performClick()
            waitUntilGone(opened)
        }
        assertEquals(null, entry(coffee))
    }

    @Test fun aLimitCanBeGoneOverAndBroughtBack() {
        val coffee = coffee()
        open("Coffee")
        rule.onNodeWithContentDescription("Log amount").performClick()
        waitForText("At most 2 cups · today")
        repeat(3) { rule.onNodeWithContentDescription("More").performClick() }
        rule.onNodeWithText("cups · 1 over").assertExists()
        inSheet("Save").performScrollTo().performClick()
        waitForText("3 cups · at most 2 cups")
        waitForText("Coffee · 3 cups")
        rule.onNode(hasContentDescription("150%"), useUnmergedTree = true).assertExists()
        assertEquals(PARTIAL to 3.0, entry(coffee)!!.let { it.status to it.amount })
        // Still not a score: the day isn't over.
        gone("of today")
        // Done brings it back to the limit.
        card(coffee).performTouchInput { longClick() }
        waitForText("cups · 1 over")
        inSheet("Done").performClick()
        rule.onNodeWithText("cups · 0 left").assertExists()
        inSheet("Save").performScrollTo().performClick()
        waitForText("2 of at most 2 cups")
        waitForEntry(coffee, DONE)
    }

    @Test fun underALimitTalkBackHasNoMarkDone() {
        val coffee = coffee()
        log(coffee, 0, DONE, 1.0)
        open("1 of at most 2 cups")
        val actions = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions)).fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(listOf("Skip", "Log amount"), actions.map { it.label })
    }

    @Test fun aSkippedLimitAndTheSwipeBack() {
        val coffee = coffee()
        open("Coffee")
        card(coffee).performTouchInput { swipeLeft() }
        waitForEntry(coffee, SKIP)
        waitForText("Skipped")
        card(coffee).performTouchInput { swipeRight() }
        waitForEntry(coffee, null)
        waitForText("Nothing yet · at most 2 cups")
    }

    @Test fun halfAnHourOfALimitInHours() {
        val screen = habit("Screen time", 2.0, "h") { it.copy(atMost = true) }
        log(screen, 0, DONE, 0.5)
        open("30 min of at most 2 h")
    }

    // Logging and undoing

    @Test fun swipesLogAndTheOppositeOnesUndo() {
        val read = habit("Read", 20.0, "pages")
        open("Read")
        card(read).performTouchInput { swipeRight() }
        waitForEntry(read, DONE)
        assertEquals(20.0, entry(read)!!.amount, 0.0)
        waitForText("Done at", substring = true)
        card(read).performTouchInput { swipeLeft() }
        waitForEntry(read, null)
        waitForText("20 pages")
        card(read).performTouchInput { swipeLeft() }
        waitForEntry(read, SKIP)
        waitForText("Skipped")
        card(read).performTouchInput { swipeRight() }
        waitForEntry(read, null)
    }

    @Test fun undoPutsBackWhatWasThere() {
        val read = habit("Read", 20.0, "pages")
        log(read, 0, PARTIAL, 5.0)
        val before = entry(read)
        open("5 / 20 pages")
        rule.onNodeWithContentDescription("Mark Read done").performClick()
        waitForText("Read marked done")
        rule.onNodeWithText("Undo").performClick()
        waitFor { entry(read) == before }
        waitForText("5 / 20 pages")
    }

    @Test fun theCircleTogglesDone() {
        val read = habit("Read")
        open("Read")
        rule.onNodeWithContentDescription("Mark Read done").performClick()
        waitForEntry(read, DONE)
        waitForText("Mark Read not done")
        rule.onNodeWithContentDescription("Mark Read not done").performClick()
        waitForEntry(read, null)
        waitForText("Read marked not done")
    }

    @Test fun aShortSwipeLogsNothing() {
        val read = habit("Read")
        open("Read")
        card(read).performTouchInput { swipeRight(startX = 0f, endX = width * 0.3f, durationMillis = 60) }
        rule.waitForIdle()
        assertEquals(null, entry(read))
    }

    @Test fun holdingLogsAPartAndANote() {
        val read = habit("Read", 20.0, "pages")
        open("Read")
        card(read).performTouchInput { longClick() }
        waitForText("Goal 20 pages · today")
        rule.onAllNodesWithContentDescription("Clear today's entry for Read").assertCountEquals(0)
        repeat(3) { rule.onNodeWithContentDescription("More").performClick() }
        rule.onNodeWithText("pages · 15%").assertExists()
        rule.onNode(hasSetTextAction()).performScrollTo().performTextInput("Tired")
        // By its action, not a touch: the keyboard may still be moving the sheet.
        inSheet("Save").performSemanticsAction(SemanticsActions.OnClick)
        waitForText("3 / 20 pages · note added")
        assertEquals("Tired", runBlocking { repository.getNote(read.id, day) }?.text)
    }

    @Test fun reachingTheGoalInTheSheetIsDoneAndItsUndoClearsTheDay() {
        val read = habit("Read", 2.0, "pages")
        open("Read")
        card(read).performTouchInput { longClick() }
        waitForText("Goal 2 pages · today")
        repeat(4) { rule.onNodeWithContentDescription("More").performClick() } // stops at the goal
        rule.onNodeWithText("pages · 100%").assertExists()
        inSheet("Save").performScrollTo().performClick()
        waitForEntry(read, DONE)
        assertEquals(2.0, entry(read)!!.amount, 0.0)
        card(read).performTouchInput { longClick() }
        waitForText("Clear today's entry for Read")
        rule.onNodeWithContentDescription("Clear today's entry for Read").performClick()
        waitForEntry(read, null)
        waitForText("Read cleared")
    }

    @Test fun skippingAHabitThatAsksOpensTheNote() {
        val read = habit("Read") { it.copy(askForNote = true) }
        open("Read")
        // Frame by frame: the clock must not run ahead of the sheet's window, as it can't on a phone.
        rule.mainClock.autoAdvance = false
        card(read).performTouchInput { swipeLeft() }
        waitFor("the note") {
            rule.mainClock.advanceTimeByFrame()
            rule.onAllNodes(hasText("What got in the way?") and isFocused()).fetchSemanticsNodes().isNotEmpty()
        }
        rule.mainClock.autoAdvance = true
        inSheet("Cancel").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(SKIP, entry(read)?.status)
    }

    @Test fun filledInByHealthConnectShowsItsHeartUntilLoggedByHand() {
        val walk = habit("Walk", 10_000.0, "steps")
        runBlocking { repository.setHealthEntry(Entry(walk.id, day, PARTIAL, 8240.0, System.currentTimeMillis(), fromHealth = true)) }
        open("/ 10,000 steps")
        val heart = hasContentDescription("From Health Connect")
        rule.onNode(heart, useUnmergedTree = true).assertExists()
        card(walk).performTouchInput { swipeRight() }
        waitForEntry(walk, DONE)
        waitFor { rule.onAllNodes(heart, useUnmergedTree = true).fetchSemanticsNodes().isEmpty() }
        // Undo gives it back to Health Connect, which goes on filling it in.
        rule.onNodeWithText("Undo").performClick()
        waitFor { entry(walk)?.fromHealth == true }
    }

    @Test fun aNoteAloneShowsOnTheCard() {
        val read = habit("Read")
        runBlocking { repository.saveNote(Note(habitId = read.id, date = day, text = "Later")) }
        open("Once a day · note added")
    }

    @Test fun theSummaryCountsEveryOutcome() {
        val (a, b, c) = listOf(habit("A"), habit("B", 4.0, "x"), habit("C"))
        habit("D")
        log(a, 0)
        log(b, 0, PARTIAL, 2.0)
        log(c, 0, SKIP)
        open("of today")
        // 1.5 of 3: the skip is left out. The other 50% is B's ring.
        assertTrue(rule.onAllNodesWithText("50%").fetchSemanticsNodes().any { SemanticsProperties.Text in it.config })
        summary("1 done", "1 partial", "1 left")
        rule.onNodeWithText("of today").assertIsDisplayed()
    }
}
