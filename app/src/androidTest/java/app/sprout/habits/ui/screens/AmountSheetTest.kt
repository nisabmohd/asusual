package app.sprout.habits.ui.screens

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.sprout.habits.R
import app.sprout.habits.data.EntryStatus
import app.sprout.habits.data.EntryStatus.DONE
import app.sprout.habits.data.EntryStatus.PARTIAL
import app.sprout.habits.data.EntryStatus.SKIP
import app.sprout.habits.data.TrackType
import app.sprout.habits.ui.today.LogSheet
import app.sprout.habits.ui.today.LogSheetUi
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The amount sheet on its own: what each control does to the outcome and the amount Save hands over. */
@RunWith(AndroidJUnit4::class)
class AmountSheetTest : ScreenTest() {
    private var saved: Triple<EntryStatus, Double, String>? = null
    private var undone = 0

    private val pages = LogSheetUi(
        1, day, "Read", R.drawable.ic_sym_menu_book, 215f, TrackType.AMOUNT, 20.0, "pages", 5.0, true, "Today",
        "Goal 20 pages · today", PARTIAL, 10.0, null, "", hasEntry = true,
    )

    private fun open(sheet: LogSheetUi) {
        show { LogSheet(sheet, onSave = { status, amount, note -> saved = Triple(status, amount, note) }, onUndo = { undone++ }, onDismiss = {}) }
        rule.waitForIdle()
    }

    private fun tap(text: String) = rule.onNodeWithText(text).performScrollTo().performClick()
    private fun more() = rule.onNodeWithContentDescription("More").performClick()
    private fun less() = rule.onNodeWithContentDescription("Less").performClick()

    /** By its action, not a touch: the keyboard may still be moving the sheet. */
    private fun saveWhileTyping() = rule.onNodeWithText("Save").performSemanticsAction(SemanticsActions.OnClick)

    private fun assertSaves(status: EntryStatus, amount: Double) {
        tap("Save")
        rule.runOnIdle { assertEquals(status to amount, saved?.let { it.first to it.second }) }
    }

    @Test fun moreAndLessMoveByTheStepAndStopAtBothEnds() {
        open(pages)
        rule.onNodeWithText("pages · 50%").assertExists()
        repeat(3) { less() }
        rule.onNodeWithText("pages · 0%").assertExists()
        rule.onNodeWithText("Partial").assertIsSelected()
        repeat(6) { more() }
        rule.onNodeWithText("pages · 100%").assertExists()
        rule.onNodeWithText("Done").assertIsSelected()
        less()
        rule.onNodeWithText("Partial").assertIsSelected()
        assertSaves(PARTIAL, 15.0)
    }

    @Test fun doneFillsTheGoalAndPartialGoesOneStepBack() {
        open(pages)
        tap("Done")
        rule.onNodeWithText("pages · 100%").assertExists()
        tap("Partial")
        rule.onNodeWithText("pages · 75%").assertExists()
        assertSaves(PARTIAL, 15.0)
    }

    @Test fun aStepBiggerThanTheGoalGoesStraightToIt() {
        open(pages.copy(target = 3.0, amount = 0.0))
        more()
        assertSaves(DONE, 3.0)
    }

    @Test fun skipHidesTheAmount() {
        open(pages)
        tap("Skip")
        rule.onAllNodesWithContentDescription("More").assertCountEquals(0)
        rule.onNodeWithText("What got in the way?").assertExists()
        tap("Save")
        rule.runOnIdle { assertEquals(SKIP, saved?.first) }
    }

    @Test fun theSliderSetsTheAmount() {
        open(pages)
        rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)).performSemanticsAction(SemanticsActions.SetProgress) { it(15f) }
        rule.onNodeWithText("pages · 75%").assertExists()
        assertSaves(PARTIAL, 15.0)
    }

    @Test fun aCheckOffHasNoAmount() {
        open(pages.copy(trackType = TrackType.CHECK, target = 1.0, unit = "", step = 1.0, status = DONE, amount = 1.0, subtitle = "Once a day · today"))
        rule.onAllNodesWithContentDescription("More").assertCountEquals(0)
        assertSaves(DONE, 1.0)
    }

    @Test fun aLimitIsDoneOrSkipAndNeitherOnceOver() {
        open(pages.copy(unit = "cups", target = 2.0, step = 1.0, amount = 2.0, status = DONE, atMost = true, subtitle = "At most 2 cups · today"))
        rule.onAllNodesWithText("Partial").assertCountEquals(0)
        rule.onNodeWithText("cups · 0 left").assertExists()
        rule.onNodeWithText("Done").assertIsSelected()
        more()
        rule.onNodeWithText("cups · 1 over").assertExists()
        rule.onNodeWithText("Done").assertIsNotSelected()
        rule.onNodeWithText("Skip").assertIsNotSelected()
        less()
        rule.onNodeWithText("Done").assertIsSelected()
        more()
        tap("Done")
        assertSaves(DONE, 2.0)
    }

    @Test fun aLimitNeverGoesBelowNothing() {
        open(pages.copy(unit = "cups", target = 2.0, step = 1.0, amount = 1.0, status = DONE, atMost = true))
        repeat(3) { less() }
        rule.onNodeWithText("cups · 2 left").assertExists()
        assertSaves(DONE, 0.0)
    }

    @Test fun onlyTodayCanBeTimed() {
        val minutes = pages.copy(unit = "min", minutesPerUnit = 1.0)
        open(minutes.copy(day = day - 1, isToday = false, dayLabel = "Yesterday"))
        rule.onAllNodesWithText("Timer").assertCountEquals(0)
        rule.onNodeWithText("min · 50%").assertExists()
    }

    @Test fun theNoteIsSavedAndCanBeEmptied() {
        open(pages.copy(noteId = 4, noteText = "Only a bit"))
        rule.onNodeWithText("Only a bit").assertExists()
        rule.onNode(hasSetTextAction()).performScrollTo().performTextClearance()
        saveWhileTyping()
        rule.runOnIdle { assertEquals("", saved?.third) }
        rule.onNode(hasSetTextAction()).performScrollTo().performTextInput("All of it")
        saveWhileTyping()
        rule.runOnIdle { assertEquals("All of it", saved?.third) }
    }

    @Test fun undoIsThereOnlyWithALog() {
        open(pages)
        rule.onNodeWithContentDescription("Clear today's entry for Read").performClick()
        rule.runOnIdle { assertEquals(1, undone) }
    }

    @Test fun nothingLoggedHasNoUndo() {
        open(pages.copy(hasEntry = false, amount = 0.0))
        rule.onAllNodesWithText("Undo").assertCountEquals(0)
    }
}
