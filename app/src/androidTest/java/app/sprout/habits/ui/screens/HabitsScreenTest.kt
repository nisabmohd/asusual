package app.sprout.habits.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.sprout.habits.data.EntryStatus
import app.sprout.habits.data.Habit
import app.sprout.habits.domain.firstDay
import app.sprout.habits.domain.paused
import app.sprout.habits.ui.datePattern
import app.sprout.habits.ui.habits.HabitsScreen
import app.sprout.habits.ui.habits.HabitsViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Habits → Week and Overall. Today is the fourth day of the week, see [ScreenTest]. */
class HabitsScreenTest : ScreenTest() {
    private lateinit var model: HabitsViewModel
    private val opened = mutableListOf<Long>()
    private var adding = 0

    private fun open() {
        model = keep(HabitsViewModel(repository, settings, strings))
        runBlocking { model.week.first { it != null } }
        show { HabitsScreen(model, onAddHabit = { adding++ }, onManage = {}, onOpenHabit = { opened += it }) }
    }

    /** The habit's day mark, [daysAgo] negative for the days to come. */
    private fun markText(habit: Habit, daysAgo: Long, state: String) =
        "${habit.name}, ${today.minusDays(daysAgo).format(datePattern("EEEE d MMMM"))}: $state"

    private fun waitForMark(habit: Habit, daysAgo: Long, state: String) = waitForText(markText(habit, daysAgo, state))

    private fun mark(habit: Habit, daysAgo: Long, state: String) =
        rule.onNodeWithContentDescription(markText(habit, daysAgo, state), useUnmergedTree = true)

    private fun marks(habit: Habit, vararg states: Pair<Long, String>) {
        waitForMark(habit, states.first().first, states.first().second)
        states.forEach { (daysAgo, state) -> mark(habit, daysAgo, state).assertExists() }
    }

    private fun since(daysAgo: Long) = "Since ${today.minusDays(daysAgo).format(datePattern("d MMM"))}"

    @Test fun nothingYetOffersTheFirstHabit() {
        open()
        waitForText("No habits yet")
        rule.onNodeWithText("Week").assertDoesNotExist()
        rule.onNodeWithText("Add habit").performClick()
        rule.runOnIdle { assertEquals(1, adding) }
    }

    @Test fun onlyArchivedHabitsIsAlsoNothingYet() {
        habit("Read") { it.copy(archived = true) }
        open()
        waitForText("No habits yet")
    }

    @Test fun aWeekShowsEveryOutcome() {
        val read = habit("Read", target = 20.0, unit = "pages")
        log(read, 3)
        log(read, 2, EntryStatus.PARTIAL, 15.0)
        log(read, 1, EntryStatus.SKIP)
        open()
        marks(read, 3L to "done", 2L to "partial, 75%", 1L to "skipped", 0L to "not logged yet", -1L to "upcoming", -3L to "upcoming")
        rule.onNodeWithText("2 of 7 days").assertIsDisplayed()
    }

    @Test fun anEmptyPastDayLowersTheWeek() {
        val read = habit("Read")
        listOf(3L, 1L, 0L).forEach { log(read, it) }
        open()
        waitForText("75% complete this week")
        mark(read, 2, "skipped").assertExists()
    }

    @Test fun anyDaysHabitHasFreeDaysAndKeepsAFullScore() {
        val gym = habit("Gym") { it.copy(timesPerWeek = 3) }
        log(gym, 3)
        open()
        marks(gym, 3L to "done", 2L to "free day", 1L to "free day", 0L to "not logged yet", -1L to "free day")
        rule.onNodeWithText("1 of 3 days").assertIsDisplayed()
        rule.onNodeWithText("100% complete this week").assertIsDisplayed()
    }

    @Test fun moreDaysThanTheGoalAreExtra() {
        val gym = habit("Gym") { it.copy(timesPerWeek = 2) }
        (0L..3L).forEach { log(gym, it) }
        open()
        waitForText("2 of 2 days · 2 extra")
        rule.onNodeWithText("100% complete this week").assertIsDisplayed()
    }

    @Test fun aLimitIsDoneWhenEmptyAndNotWhenOver() {
        val coffee = habit("Coffee", target = 2.0, unit = "cups") { it.copy(atMost = true) }
        log(coffee, 2, amount = 2.0)
        log(coffee, 1, EntryStatus.PARTIAL, 5.0)
        log(coffee, 0, amount = 1.0)
        open()
        // Today's isn't decided until the day is over.
        marks(coffee, 3L to "done", 2L to "done", 1L to "skipped", 0L to "not logged yet")
        rule.onNodeWithText("67% complete this week").assertIsDisplayed()
    }

    @Test fun pausedDaysLeaveTheTallyAndTheScore() {
        val read = habit("Read") { it.paused(day - 2, null) }
        log(read, 3)
        open()
        marks(read, 3L to "done", 2L to "paused", 0L to "paused", -3L to "paused")
        rule.onNodeWithText("1 of 1 day").assertIsDisplayed()
        rule.onNodeWithText("100% complete this week").assertIsDisplayed()
    }

    @Test fun aPauseThatEndsLeavesTheDaysAfterIt() {
        val read = habit("Read") { it.paused(day - 1, day + 2) }
        open()
        marks(read, 2L to "skipped", 1L to "paused", -1L to "paused", -2L to "upcoming")
    }

    @Test fun aDayBeforeTheStartMovesTheStartBackAndUndoPutsItBack() {
        val read = habit("Read", daysAgo = 1)
        open()
        marks(read, 3L to "before the start", 2L to "before the start", 1L to "skipped")
        // This week keeps its score, also with days before the start in it.
        waitForText("complete this week", substring = true)
        rule.onNodeWithText(since(1)).assertIsDisplayed()

        mark(read, 3, "before the start").performClick()
        waitForText("Save")
        rule.onNodeWithText("Save").performClick()
        waitForMark(read, 3, "done")
        assertEquals(day - 3, stored(read).firstDay())
        // The day in between is part of the habit now.
        mark(read, 2, "skipped").assertExists()

        waitForText("Read marked done", substring = true)
        rule.onNodeWithText("Undo").performClick()
        waitForMark(read, 3, "before the start")
        assertNull(entry(read, 3))
        waitFor("the old start") { stored(read).createdAt == read.createdAt }
    }

    @Test fun anEarlierWeekAsksForTheDaysBeforeTheStart() {
        val read = habit("Read", daysAgo = 5)
        open()
        waitForText("Read")
        rule.onNodeWithContentDescription("Previous week").performClick()
        waitForText("Tap a day before the start to log it")
        marks(read, 10L to "before the start", 6L to "before the start", 5L to "skipped")
        rule.onNodeWithText(since(5)).assertIsDisplayed()

        mark(read, 10, "before the start").performClick()
        waitForText("Save")
        rule.onNodeWithText("Skip").performClick()
        rule.onNodeWithText("Save").performClick()
        waitForMark(read, 10, "skipped")
        assertEquals(day - 10, stored(read).firstDay())
        // Nothing before the start is left in that week, so its score is back.
        waitForText("complete that week", substring = true)
        rule.onNodeWithText("Undo").performClick()
        waitForText("Tap a day before the start to log it")
        waitFor("the old start") { stored(read).createdAt == read.createdAt }
    }

    @Test fun closingTheSheetOfADayBeforeTheStartChangesNothing() {
        val read = habit("Read", daysAgo = 1)
        open()
        waitForMark(read, 3, "before the start")
        mark(read, 3, "before the start").performClick()
        waitForText("Cancel")
        rule.onNodeWithText("Cancel").performClick()
        waitFor("the sheet to close") { model.logger.sheet.value == null }
        assertEquals(read.createdAt, stored(read).createdAt)
        mark(read, 3, "before the start").assertExists()
    }

    @Test fun anAnyDaysHabitTakesDaysBeforeItsStartToo() {
        val gym = habit("Gym", daysAgo = 0) { it.copy(timesPerWeek = 3) }
        open()
        waitForMark(gym, 2, "before the start")
        mark(gym, 2, "before the start").performClick()
        waitForText("Save")
        rule.onNodeWithText("Save").performClick()
        waitForMark(gym, 2, "done")
        mark(gym, 1, "free day").assertExists()
        mark(gym, 3, "before the start").assertExists()
    }

    @Test fun daysToComeAndOtherWeekdaysDoNotOpenTheSheet() {
        // Only on yesterday's weekday.
        val read = habit("Read") { it.copy(daysMask = 1 shl (today.minusDays(1).dayOfWeek.value - 1)) }
        val walk = habit("Walk")
        open()
        marks(read, 2L to "not scheduled", 0L to "not scheduled", -1L to "not scheduled")
        rule.onNodeWithText("0 of 1 day").assertIsDisplayed()
        mark(walk, -1, "upcoming").performClick()
        mark(read, 2, "not scheduled").performClick()
        // The tap goes to the card, which opens the habit.
        rule.runOnIdle {
            assertNull(model.logger.sheet.value)
            assertEquals(listOf(walk.id, read.id), opened)
        }
    }

    @Test fun weeksGoBackAndNeverPastThisOne() {
        val read = habit("Read")
        (4L..10L).forEach { log(read, it) }
        open()
        waitForText(HabitsViewModel.rangeLabel(today.minusDays(3), today.plusDays(3)))
        rule.onNodeWithContentDescription("Next week").assertIsNotEnabled()
        rule.onNodeWithContentDescription("Previous week").performClick()
        waitForText("100% complete that week")
        rule.onNodeWithText(HabitsViewModel.rangeLabel(today.minusDays(10), today.minusDays(4))).assertIsDisplayed()
        rule.onNodeWithText("7 of 7 days").assertIsDisplayed()
        rule.onNodeWithContentDescription("Next week").assertIsEnabled().performClick()
        waitForText("0% complete this week")
        rule.onNodeWithContentDescription("Next week").assertIsNotEnabled()
    }

    @Test fun overallCountsDaysAndHasNoFreeInItsLegend() {
        val read = habit("Read", daysAgo = 20)
        listOf(9L, 8L, 7L, 2L, 1L).forEach { log(read, it) }
        open()
        waitForText("Overall")
        rule.onNodeWithText("Overall").performClick()
        waitForText("Read: 2-day streak, best 3, last 26 weeks")
        rule.onNodeWithText("Best streak · 3 days").assertIsDisplayed()
        rule.onNodeWithText("2-day streak").assertIsDisplayed()
        rule.onNodeWithText("Last 26 weeks").assertIsDisplayed()
        listOf("Done", "Partial", "Skipped").forEach { rule.onNodeWithText(it).assertIsDisplayed() }
        rule.onNodeWithText("Free").assertDoesNotExist()
    }

    @Test fun overallCountsWeeksForAnAnyDaysHabit() {
        val gym = habit("Gym", daysAgo = 31) { it.copy(timesPerWeek = 2) }
        // Three weeks kept, then the running one, which asks for one more and ends nothing.
        listOf(24L, 23L, 17L, 16L, 10L, 9L, 1L).forEach { log(gym, it) }
        open()
        waitForText("Overall")
        rule.onNodeWithText("Overall").performClick()
        waitForText("Gym: 3-week streak, best 3, last 26 weeks")
        rule.onNodeWithText("Best streak · 3 weeks").assertIsDisplayed()
        rule.onNodeWithText("Free").assertIsDisplayed()
        log(gym, 0)
        waitForText("4-week streak")
    }

    @Test fun aPauseKeepsTheStreakInOverall() {
        val read = habit("Read") { it.paused(day - 5, day - 2) }
        listOf(7L, 6L, 2L, 1L).forEach { log(read, it) }
        open()
        waitForText("Overall")
        rule.onNodeWithText("Overall").performClick()
        waitForText("4-day streak")
    }

    @Test fun aNewWeekStartMovesTheWeek() {
        habit("Read")
        open()
        waitForText(HabitsViewModel.rangeLabel(today.minusDays(3), today.plusDays(3)))
        runBlocking { settings.setWeekStart(today.dayOfWeek) }
        waitForText(HabitsViewModel.rangeLabel(today, today.plusDays(6)))
    }
}
