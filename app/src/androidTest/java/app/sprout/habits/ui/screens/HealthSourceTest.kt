package app.sprout.habits.ui.screens

import android.os.Build
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.sprout.habits.data.HealthConnect
import app.sprout.habits.data.HealthSource
import app.sprout.habits.ui.edit.EditHabitScreen
import app.sprout.habits.ui.edit.EditHabitViewModel
import app.sprout.habits.ui.edit.HealthRow
import app.sprout.habits.ui.edit.HealthSheet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** "Fill in from Health Connect" on Android 14 and later: steps are allowed here, exercise isn't. */
@RunWith(AndroidJUnit4::class)
class HealthSourceTest : ScreenTest() {
    private val health by lazy { HealthConnect(context, repository) }
    private val changes = mutableListOf<HealthSource>()
    private var opened = 0
    private var closed = 0

    @Before fun allowSteps() {
        assumeTrue(Build.VERSION.SDK_INT >= 34 && health.available)
        grant(HealthConnect.permission(HealthSource.STEPS)!!)
    }

    private fun row(source: HealthSource) = show { HealthRow(source, health, onOpen = { opened++ }, onChange = { changes += it }) }
    private fun sheet(source: HealthSource) = show { HealthSheet(source, health, onPick = { changes += it }, onDismiss = { closed++ }) }

    @Test fun offTurnsOnThroughTheSheet() {
        row(HealthSource.NONE)
        rule.onNodeWithText("Off").assertExists()
        rule.onNode(isToggleable()).assertIsOff().performClick()
        rule.runOnIdle {
            assertEquals(1, opened)
            assertEquals(emptyList<HealthSource>(), changes)
        }
    }

    @Test fun onSaysWhatItReadsAndTurnsOffAtOnce() {
        row(HealthSource.STEPS)
        rule.onNodeWithText("Steps · reads only").assertExists()
        rule.onNode(isToggleable()).assertIsOn().performClick()
        rule.runOnIdle {
            assertEquals(0, opened)
            assertEquals(listOf(HealthSource.NONE), changes)
        }
    }

    @Test fun notAllowedAsksInsteadOfShowingASwitch() {
        assumeFalse(health.isAllowed(HealthSource.EXERCISE))
        row(HealthSource.EXERCISE)
        rule.onNodeWithText("Allow exercise in Health Connect").assertExists()
        rule.onNodeWithContentDescription("Allow exercise in Health Connect").assertExists()
        rule.onAllNodes(isToggleable()).assertCountEquals(0)
    }

    @Test fun theSheetStartsOnSteps() {
        sheet(HealthSource.NONE)
        rule.onNodeWithText("Steps").assertIsSelected()
        rule.onNodeWithText("Done").performClick()
        rule.runOnIdle { assertEquals(listOf(HealthSource.STEPS) to 1, changes.toList() to closed) }
    }

    @Test fun theSheetCanTurnItOff() {
        sheet(HealthSource.STEPS)
        rule.onNodeWithText("Off").performScrollTo().performClick().assertIsSelected()
        rule.onNodeWithText("Done").performClick()
        rule.runOnIdle { assertEquals(listOf(HealthSource.NONE), changes) }
    }

    @Test fun onlyMeasuredHabitsHaveIt() {
        val model = keep(EditHabitViewModel(repository, settings, 0, actions))
        show { EditHabitScreen(model, health, onClose = {}, onDeleted = {}) }
        waitForText("New habit")
        rule.onAllNodesWithText("Fill in from Health Connect").assertCountEquals(0)
        rule.onNodeWithText("Measure").performScrollTo().performClick()
        rule.onNode(hasText("Fill in from Health Connect") and hasClickAction()).performScrollTo().performClick()
        rule.onNodeWithText("Asusual only reads what you pick here.").assertExists()
        rule.onNodeWithText("Done").performClick()
        rule.onNodeWithText("Steps · reads only").assertExists()
        rule.onNodeWithText("What you log by hand always wins.").assertExists()
    }

    @Test fun nothingToAskForWhenOff() {
        assertEquals(null, HealthConnect.permission(HealthSource.NONE))
        assertEquals(true, health.isAllowed(HealthSource.NONE))
        assertFalse(HealthSource.entries.filter { it != HealthSource.NONE }.any { HealthConnect.permission(it) == null })
    }
}
