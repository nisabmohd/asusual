package app.sprout.habits.ui.screens

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import app.sprout.habits.data.EntryStatus
import app.sprout.habits.domain.paused
import app.sprout.habits.ui.insights.InsightsScreen
import app.sprout.habits.ui.insights.InsightsUi
import app.sprout.habits.ui.insights.InsightsViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Insights with the habits of 2.0.0. "This week" is the four days up to today, see [ScreenTest]. */
class InsightsScreenTest : ScreenTest() {
    private lateinit var model: InsightsViewModel
    private val opened = mutableListOf<Long>()

    private fun open() {
        model = keep(InsightsViewModel(repository, settings, strings))
        runBlocking { model.state.first { it != null } }
        show { InsightsScreen(model, today.minusDays(3).dayOfWeek) { opened += it } }
        waitForText("Insights")
    }

    private fun ui(what: String, condition: (InsightsUi) -> Boolean): InsightsUi {
        waitFor(what) { model.state.value?.let(condition) == true }
        return model.state.value!!
    }

    private fun scrollTo(text: String) {
        rule.onNode(hasScrollToNodeAction() and !hasText("This week")).performScrollToNode(hasText(text) or hasContentDescription(text))
    }

    // ---- Nothing yet ----

    @Test fun nothingLoggedHasNoRangeChip() {
        habit("Read")
        open()
        waitForText("Not enough to show yet")
        rule.onNodeWithText("Log a few days and your patterns appear here.").assertIsDisplayed()
        rule.onNodeWithText("This week").assertDoesNotExist()
        rule.onNodeWithText("average").assertDoesNotExist()
    }

    @Test fun theFirstLogBringsTheScreen() {
        val read = habit("Read", daysAgo = 0)
        open()
        waitForText("Not enough to show yet")
        log(read, 0)
        waitForText("average")
        rule.onAllNodesWithText("This week")[0].assertIsDisplayed()
        assertEquals(100, model.state.value!!.scorePercent)
    }

    @Test fun withEveryHabitArchivedThereIsNothingToShow() {
        log(habit("Read") { it.copy(archived = true) }, 0)
        open()
        waitForText("Not enough to show yet")
        rule.onNodeWithText("average").assertDoesNotExist()
    }

    @Test fun aRangeWithoutDaysDoesNotBreak() {
        log(habit("Read", daysAgo = 1), 0)
        open()
        rule.runOnIdle { model.setRange(today.minusDays(40), today.minusDays(35)) }
        val ui = ui("the range") { !it.thisWeek }
        assertEquals(0, ui.scorePercent)
        assertNull(ui.primeDay)
        rule.onNodeWithText("average").assertIsDisplayed()
    }

    // ---- Any days ----

    @Test fun anAnyDaysWeekIsFullWhileTheTimesStillFit() {
        val gym = habit("Gym") { it.copy(timesPerWeek = 3) }
        log(gym, 3)
        log(gym, 2)
        open()
        val ui = ui("the score") { it.hasAnything }
        assertEquals(100, ui.scorePercent)
        assertEquals(2 to 2, ui.rates.single().let { it.doneDays to it.scheduledDays })
        scrollTo("2 of 2 days")
    }

    @Test fun timesMissedInAWeekLowerItAndNoWeekday() {
        val gym = habit("Gym") { it.copy(timesPerWeek = 3) }
        log(gym, 10)
        log(gym, 9)
        open()
        rule.runOnIdle { model.setRange(today.minusDays(10), today.minusDays(4)) }
        val ui = ui("last week") { !it.thisWeek }
        assertEquals(67, ui.scorePercent)
        assertEquals("2 of 3", ui.rates.single().let { "${it.doneDays} of ${it.scheduledDays}" })
        assertEquals(100, ui.primePercent)
    }

    @Test fun extraDaysAreNotMoreThanFull() {
        val gym = habit("Gym") { it.copy(timesPerWeek = 2) }
        (0L..3L).forEach { log(gym, it) }
        open()
        val ui = ui("the score") { it.hasAnything }
        assertEquals(100, ui.scorePercent)
        assertEquals(2, ui.doneCount)
    }

    @Test fun byStreakCountsWeeksForAnAnyDaysHabit() {
        val gym = habit("Gym", daysAgo = 31) { it.copy(timesPerWeek = 2) }
        listOf(17L, 16L, 10L, 9L, 1L).forEach { log(gym, it) }
        val read = habit("Read")
        listOf(3L, 2L, 1L, 0L).forEach { log(read, it) }
        open()
        waitForText("average")
        scrollTo("Sort by streak")
        rule.onNodeWithContentDescription("Sort by streak").performClick()
        waitForText("Best 2 weeks")
        rule.onNodeWithText("Best 4 days").assertExists()
        // The rings: weeks from before this week, days inside it.
        val rates = model.state.value!!.rates.associateBy { it.name }
        assertEquals(2, rates.getValue("Gym").streak)
        assertEquals(4, rates.getValue("Read").streak)
        rule.onNodeWithContentDescription("2-week streak", useUnmergedTree = true).assertExists()
        rule.onNodeWithContentDescription("4-day streak", useUnmergedTree = true).assertExists()
    }

    // ---- Limits, pauses ----

    @Test fun aLimitCountsEmptyDaysAndLeavesTodayOut() {
        val coffee = habit("Coffee", target = 2.0, unit = "cups") { it.copy(atMost = true) }
        log(coffee, 3, amount = 1.0)
        log(coffee, 1, EntryStatus.PARTIAL, 5.0)
        log(coffee, 0, amount = 1.0)
        open()
        val ui = ui("the score") { it.hasAnything }
        assertEquals(67, ui.scorePercent)
        assertEquals(2 to 0, ui.doneCount to ui.partialCount)
        scrollTo("2 of 3 days")
    }

    @Test fun pausedDaysAreNotCounted() {
        val read = habit("Read") { it.paused(day - 2, null) }
        log(read, 3)
        open()
        val ui = ui("the score") { it.hasAnything }
        assertEquals(100, ui.scorePercent)
        assertEquals(1, ui.rates.single().scheduledDays)
    }

    @Test fun aHabitPausedForTheWholeRangeIsNotTheLowest() {
        val read = habit("Read")
        (0L..3L).forEach { log(read, it) }
        val walk = habit("Walk")
        (0L..3L).forEach { log(walk, it) }
        habit("Yoga") { it.paused(day - 20, null) }
        open()
        val ui = ui("the score") { it.rates.size == 3 }
        assertEquals(100, ui.scorePercent)
        assertFalse(ui.focusName == "Yoga")
    }

    // ---- Filters and ranges ----

    @Test fun aHabitFilterCountsOnlyThatHabit() {
        val read = habit("Read", daysAgo = 3)
        (0L..3L).forEach { log(read, it) }
        val walk = habit("Walk", daysAgo = 3)
        log(walk, 3)
        open()
        ui("both") { it.scorePercent in 1..99 }
        rule.onNodeWithContentDescription("Filter by habit").performClick()
        waitForText("Tap habits to show only their scores.")
        // The chip in the sheet comes after the habit's row behind it.
        rule.onAllNodesWithText("Read").onLast().performClick()
        rule.onNodeWithText("Show 1 habit").performClick()
        val ui = ui("one") { it.filter.isNotEmpty() }
        assertEquals(100, ui.scorePercent)
        assertEquals(listOf("Read"), ui.rates.map { it.name })
        // The filter still offers every habit.
        assertEquals(2, ui.options.size)
        waitForText("Remove habit filter")
        rule.onNodeWithContentDescription("Remove habit filter").performClick()
        ui("both again") { it.rates.size == 2 }
    }

    @Test fun moreThanTwoWeeksIsOneBarAWeek() {
        val read = habit("Read")
        (0L..20L).forEach { log(read, it) }
        open()
        rule.runOnIdle { model.setRange(today.minusDays(13), today) }
        val two = ui("two weeks") { !it.thisWeek }
        assertFalse(two.byWeek)
        assertEquals(7, two.columns.size)
        assertEquals(14, two.doneCount)
        rule.runOnIdle { model.setRange(today.minusDays(14), today) }
        val more = ui("fifteen days") { it.byWeek }
        assertEquals(15, more.doneCount)
        assertEquals(15, more.columns.sumOf { it.done })
        // Day 14 ago is in the week from 17 days ago: three weeks.
        assertEquals(3, more.columns.size)
        scrollTo("Habits per week")
        rule.onNodeWithText("Weekly rhythm").assertDoesNotExist()
        rule.onNodeWithContentDescription("Clear date filter").performClick()
        ui("this week") { it.thisWeek }
    }

    @Test fun aLongRangeKeepsAnyDaysHabitsAtFull() {
        val gym = habit("Gym", daysAgo = 31) { it.copy(timesPerWeek = 1) }
        listOf(30L, 22L, 15L, 8L, 1L).forEach { log(gym, it) }
        open()
        rule.runOnIdle { model.setRange(today.minusDays(31), today) }
        val ui = ui("the range") { it.byWeek }
        assertEquals(100, ui.scorePercent)
        assertTrue(ui.columns.all { it.total == 1 })
    }

    @Test fun aRowOpensItsHabit() {
        val read = habit("Read")
        (0L..3L).forEach { log(read, it) }
        open()
        waitForText("average")
        scrollTo("4 of 4 days")
        rule.onNodeWithText("4 of 4 days").performClick()
        rule.runOnIdle { assertEquals(listOf(read.id), opened) }
        rule.onAllNodesWithText("4 of 4 days").assertCountEquals(1)
    }
}
