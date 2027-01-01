package app.sprout.habits.ui.screens

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import app.sprout.habits.data.EntryStatus
import app.sprout.habits.data.Habit
import app.sprout.habits.data.Note
import app.sprout.habits.domain.paused
import app.sprout.habits.ui.insights.InsightsViewModel
import app.sprout.habits.ui.journal.JournalScreen
import app.sprout.habits.ui.journal.JournalViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Test

/** The Journal: "How did today go?", its filters and its empty states. */
class JournalScreenTest : ScreenTest(StandardTestDispatcher()) {
    private lateinit var model: JournalViewModel
    private val writing = mutableListOf<Long>()

    private fun open() {
        model = keep(JournalViewModel(repository, settings, strings))
        runBlocking { model.state.first { it != null } }
        show { JournalScreen(model, today.minusDays(3).dayOfWeek, onAddNote = {}, onOpenNote = {}, onWriteAbout = { writing += it }) }
    }

    private fun note(habit: Habit, daysAgo: Long, text: String) = runBlocking {
        repository.saveNote(Note(habitId = habit.id, date = day - daysAgo, text = text))
    }

    private fun assertNoPrompt() {
        rule.waitForIdle()
        rule.onNodeWithText(PROMPT).assertDoesNotExist()
    }

    // ---- The prompt ----

    @Test fun oneHabitOpensItsNote() {
        val read = habit("Read")
        log(read, 0)
        open()
        waitForText(PROMPT)
        rule.onNodeWithText("Today").assertIsDisplayed()
        rule.onNodeWithText("1 marked, no note yet").assertIsDisplayed()
        rule.onNodeWithText("Write").performClick()
        rule.runOnIdle { assertEquals(listOf(read.id), writing) }
    }

    @Test fun severalHabitsAskWhichOne() {
        val read = habit("Read", target = 20.0, unit = "pages")
        val walk = habit("Walk")
        habit("Untouched")
        log(read, 0, EntryStatus.PARTIAL, 8.0)
        log(walk, 0, EntryStatus.SKIP)
        open()
        waitForText("2 marked, no note yet")
        rule.onNodeWithText("Write").performClick()
        waitForText("Write about")
        rule.onNodeWithText("8 / 20 pages").assertIsDisplayed()
        rule.onNodeWithText("Skipped").assertIsDisplayed()
        rule.onNodeWithText("Untouched").assertDoesNotExist()
        rule.onNodeWithText("Walk").performClick()
        rule.runOnIdle { assertEquals(listOf(walk.id), writing) }
        waitFor("the sheet to close") { rule.onAllNodesWithText("Write about").fetchSemanticsNodes().isEmpty() }
    }

    @Test fun notTodayPutsItAwayUntilTomorrow() {
        log(habit("Read"), 0)
        log(habit("Walk"), 0)
        open()
        waitForText(PROMPT)
        rule.onNodeWithText("Write").performClick()
        waitForText("Not today")
        rule.onNodeWithText("Not today").performClick()
        waitForText("No notes yet")
        assertNoPrompt()
        assertEquals(day, runBlocking { settings.settings.first().journalPromptHiddenOn })
        assertEquals(emptyList<Long>(), writing)
        // The day after, that was yesterday.
        runBlocking { settings.hideJournalPrompt(day - 1) }
        waitForText(PROMPT)
    }

    @Test fun nothingMarkedTodayAsksNothing() {
        log(habit("Read"), 1)
        open()
        waitForText("No notes yet")
        rule.onNodeWithText("Add a note from any habit, or tap Add note.").assertIsDisplayed()
        rule.onNodeWithText("Show all notes").assertDoesNotExist()
        assertNoPrompt()
    }

    @Test fun habitsWithANoteAreLeftOut() {
        val read = habit("Read")
        val walk = habit("Walk")
        log(read, 0)
        log(walk, 0)
        note(read, 0, "Two chapters")
        open()
        waitForText("1 marked, no note yet")
        // One Today header for the prompt and the note.
        rule.onAllNodesWithText("Today").assertCountEquals(1)
        rule.onNode(hasContentDescription("Two chapters", substring = true)).assertIsDisplayed()
        rule.onNodeWithText("Write").performClick()
        rule.runOnIdle { assertEquals(listOf(walk.id), writing) }
        note(walk, 0, "Round the lake")
        waitForText("Round the lake", substring = true)
        assertNoPrompt()
    }

    @Test fun aNoteFromAnotherDayDoesNotCount() {
        val read = habit("Read")
        log(read, 0)
        note(read, 1, "Yesterday's chapter")
        open()
        waitForText(PROMPT)
        rule.onNodeWithText("Yesterday").assertIsDisplayed()
    }

    @Test fun aLimitWaitsForTheDayToEndUnlessSkipped() {
        val coffee = habit("Coffee", target = 2.0, unit = "cups") { it.copy(atMost = true) }
        log(coffee, 0, amount = 1.0)
        open()
        waitForText("No notes yet")
        assertNoPrompt()
        log(coffee, 0, EntryStatus.SKIP)
        waitForText(PROMPT)
    }

    @Test fun archivedHabitsAreNotAskedAbout() {
        log(habit("Read") { it.copy(archived = true) }, 0)
        open()
        waitForText("No notes yet")
        assertNoPrompt()
    }

    @Test fun aHabitDoneThenPausedIsStillAskedAbout() {
        log(habit("Read") { it.paused(day, null) }, 0)
        open()
        waitForText("1 marked, no note yet")
    }

    @Test fun filtersPutThePromptAway() {
        val read = habit("Read")
        log(read, 0)
        note(read, 1, "Yesterday's chapter")
        open()
        waitForText(PROMPT)
        rule.runOnIdle { model.setFilter(setOf(read.id)) }
        waitForText("Remove habit filter")
        assertNoPrompt()
        rule.onNodeWithContentDescription("Remove habit filter").performClick()
        waitForText(PROMPT)
        rule.runOnIdle { model.setRange(today.minusDays(1), today) }
        waitForText("Clear date filter")
        assertNoPrompt()
        rule.onNodeWithContentDescription("Clear date filter").performClick()
        waitForText(PROMPT)
    }

    // ---- Nothing to show ----

    @Test fun eachFilterNamesWhatIsMissing() {
        val read = habit("Read")
        val walk = habit("Walk")
        val yoga = habit("Yoga")
        note(read, 9, "An old chapter")
        open()
        waitForText("An old chapter", substring = true)

        rule.runOnIdle { model.setFilter(setOf(walk.id)) }
        waitForText("No Walk notes yet")
        rule.onNodeWithText("Notes you add when you log Walk will show up here.").assertIsDisplayed()

        rule.runOnIdle { model.setFilter(setOf(walk.id, yoga.id)) }
        waitForText("No notes for 2 habits")
        rule.onNodeWithText("Your notes from earlier are still here.").assertIsDisplayed()

        rule.runOnIdle { model.setRange(today.minusDays(2), today) }
        waitForText("No notes for these filters")

        rule.runOnIdle { model.setFilter(emptySet()) }
        waitForText("No notes from ${InsightsViewModel.chipRangeLabel(today.minusDays(2), today, today)}")

        rule.onNodeWithText("Show all notes").performClick()
        waitForText("An old chapter", substring = true)
        rule.onNodeWithContentDescription("Clear date filter").assertDoesNotExist()
    }

    @Test fun theFilterSheetPicksHabits() {
        val read = habit("Read")
        habit("Walk")
        note(read, 1, "A chapter")
        open()
        waitForText("A chapter", substring = true)
        rule.onNodeWithContentDescription("Filter by habit").performClick()
        waitForText("Tap habits to show only their notes.")
        rule.onNodeWithText("Walk").performClick()
        rule.onNodeWithText("Show notes for 1 habit").performClick()
        waitForText("No Walk notes yet")
    }

    // ---- Notes ----

    @Test fun aLimitsNoteShowsItsAmount() {
        val coffee = habit("Coffee", target = 2.0, unit = "cups") { it.copy(atMost = true) }
        log(coffee, 1, EntryStatus.PARTIAL, 3.0)
        note(coffee, 1, "A long meeting")
        open()
        waitForText("Coffee, 3 cups, ", substring = true)
    }

    @Test fun anAnyDaysNoteOnAFreeDayIsNotASkip() {
        val gym = habit("Gym") { it.copy(timesPerWeek = 3) }
        note(gym, 1, "Resting")
        open()
        waitForText("Gym, Not logged yet, ", substring = true)
    }

    @Test fun deletingANoteAsksFirstAndOffersUndo() {
        note(habit("Read"), 1, "A chapter")
        open()
        waitForText("A chapter", substring = true)
        rule.onNode(hasContentDescription("A chapter", substring = true)).performTouchInput { longClick() }
        waitForText("Delete note")
        rule.onNodeWithText("Delete note").performClick()
        waitForText("Delete")
        rule.onAllNodesWithText("Delete").onLast().performClick()
        waitForText("No notes yet")
        rule.onNodeWithText("Undo").performClick()
        waitForText("A chapter", substring = true)
    }

    private companion object {
        const val PROMPT = "How did today go?"
    }
}
