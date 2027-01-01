package app.sprout.habits.ui.screens

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.sprout.habits.ui.datePattern
import app.sprout.habits.ui.edit.PauseSheet
import app.sprout.habits.ui.edit.backLabel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** How long a pause is: three lengths, no end, or a day from the calendar. */
@RunWith(AndroidJUnit4::class)
class PauseSheetTest : ScreenTest() {
    /** Empty until Pause is tapped; null in it means "Until I resume". */
    private val picked = mutableListOf<LocalDate?>()
    private var dismissed = 0

    private fun open() {
        show { PauseSheet("Read", today.dayOfWeek, onPause = { picked += it }, onDismiss = { dismissed++ }) }
        rule.waitForIdle()
    }

    private fun pause() = rule.onNode(hasText("Pause") and hasClickAction()).performClick()
    private fun back(days: Long) = "Back on ${backLabel(today.plusDays(days))}"
    private fun dayOf(date: LocalDate) = rule.onNodeWithContentDescription(date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)))

    private fun check(row: String?, expected: LocalDate?) {
        open()
        row?.let { rule.onNodeWithText(it).performScrollTo().performClick().assertIsSelected() }
        pause()
        rule.runOnIdle { assertEquals(listOf(expected), picked) }
    }

    @Test fun aWeekUnlessChanged() = check(null, today.plusDays(7))
    @Test fun threeDays() = check("For 3 days", today.plusDays(3))
    @Test fun twoWeeks() = check("For 2 weeks", today.plusDays(14))
    @Test fun untilResumed() = check("Until I resume", null)

    @Test fun eachLengthSaysWhenItIsBack() {
        open()
        listOf(3L, 7L, 14L).forEach { rule.onNodeWithText(back(it)).assertExists() }
    }

    @Test fun aDayFromTheCalendar() {
        open()
        rule.onNodeWithText("Pick a date").performScrollTo().performClick()
        val date = today.plusDays(1)
        // The calendar opens on the month a week from now.
        if (date.month != today.plusDays(7).month) rule.onNodeWithContentDescription("Previous month").performClick()
        dayOf(date).performScrollTo().performClick()
        rule.onNodeWithText("Use ${date.format(datePattern("d MMM"))}").performScrollTo().performClick()
        waitForText(back(1))
        pause()
        rule.runOnIdle { assertEquals(listOf<LocalDate?>(date), picked) }
    }

    @Test fun todayAndEarlierCantBePicked() {
        open()
        rule.onNodeWithText("Pick a date").performScrollTo().performClick()
        if (today.month != today.plusDays(7).month) rule.onNodeWithContentDescription("Previous month").performClick()
        dayOf(today).assertIsNotEnabled()
        if (today.dayOfMonth > 1) dayOf(today.minusDays(1)).assertIsNotEnabled()
    }

    @Test fun nextMonthCanBeReached() {
        open()
        rule.onNodeWithText("Pick a date").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Next month").performClick()
        val date = today.plusDays(7).plusMonths(1).withDayOfMonth(15)
        dayOf(date).performScrollTo().performClick()
        rule.onNodeWithText("Use ${date.format(datePattern("d MMM"))}").performScrollTo().performClick()
        waitForText("Back on ${backLabel(date)}")
        pause()
        rule.runOnIdle { assertEquals(listOf<LocalDate?>(date), picked) }
    }

    @Test fun cancelPausesNothing() {
        open()
        rule.onNodeWithText("Until I resume").performScrollTo().performClick()
        rule.onNodeWithText("Cancel").performClick()
        rule.runOnIdle {
            assertEquals(1, dismissed)
            assertEquals(emptyList<LocalDate?>(), picked)
        }
    }
}
