package app.sprout.habits.ui.screens

import android.os.Build
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.sprout.habits.data.HealthConnect
import app.sprout.habits.data.HealthSource
import app.sprout.habits.data.backup.BackupManager
import app.sprout.habits.data.backup.DriveBackup
import app.sprout.habits.ui.today.Extras
import app.sprout.habits.ui.today.TodayScreen
import app.sprout.habits.ui.today.TodayViewModel
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The first week's card on Today and its sheet; what they name depends on the build and the phone. */
@RunWith(AndroidJUnit4::class)
class ExtrasCardTest : ScreenTest() {
    private val health by lazy { HealthConnect(context, repository) }
    private val drive by lazy { DriveBackup(context, BackupManager(repository, settings), settings) }
    private var hidden = 0

    private fun open(driveConnected: Boolean = false) {
        habit("Read")
        val extras = Extras(drive, health, driveConnected, onDriveConnected = {}, onHide = { hidden++ })
        val model = keep(TodayViewModel(repository, settings, strings))
        show { TodayScreen(model, onAddHabit = {}, onOpenHabit = {}, onAddNote = {}, extras = extras) }
        waitForText("Read")
    }

    private fun setUp() {
        rule.onNodeWithText("Set up").performClick()
        waitForText("Turn on what helps. Nothing here is needed.")
    }

    private fun inSheet(text: String) = rule.onNode(hasText(text) and hasAnyAncestor(isDialog()))

    @Test fun itNamesOnlyWhatIsThere() {
        open()
        val title = when {
            drive.enabled && health.available -> "Back up, steps and alarms"
            drive.enabled -> "Back up and alarms"
            health.available -> "Steps and alarms"
            else -> "Alarms"
        }
        rule.onNodeWithText(title).assertExists()
        rule.onNodeWithText("All optional. Turn on what helps, whenever you like.").assertExists()
    }

    @Test fun notNowHidesItWithoutOpeningAnything() {
        open()
        rule.onNodeWithText("Not now").performClick()
        rule.runOnIdle { assertEquals(1, hidden) }
        rule.onAllNodesWithText("You can find these later in More.").assertCountEquals(0)
    }

    @Test fun closingTheSheetAnswersItToo() {
        open()
        setUp()
        rule.runOnIdle { assertEquals(0, hidden) }
        inSheet("Done").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(1, hidden) }
    }

    @Test fun theSheetHasARowForEach() {
        open()
        setUp()
        rule.onAllNodesWithText("Google Drive").assertCountEquals(if (drive.enabled) 1 else 0)
        rule.onAllNodesWithText("Health Connect").assertCountEquals(if (health.available) 1 else 0)
        rule.onNodeWithText("On time, even when locked").assertExists()
    }

    @Test fun connectedIsNoLongerAButton() {
        assumeTrue(Build.VERSION.SDK_INT >= 34 && health.available)
        grant(HealthConnect.permission(HealthSource.STEPS)!!)
        open(driveConnected = true)
        setUp()
        rule.onNodeWithContentDescription("Health Connect, Connected").assertHasNoClickAction()
        if (drive.enabled) rule.onNodeWithContentDescription("Google Drive, Connected").assertHasNoClickAction()
    }

    @Test fun alarmsOpensItsSetupOverTheSheetAndComesBack() {
        open()
        setUp()
        // On a phone where everything is allowed there is nothing to set up.
        assumeTrue(rule.onAllNodesWithContentDescription("Alarms, Set up").fetchSemanticsNodes().isNotEmpty())
        rule.onNodeWithContentDescription("Alarms, Set up").performClick()
        waitForText("Set up alarms")
        // Opened from here there is no reminder to turn into a notification.
        rule.onAllNodesWithText("Use a notification").assertCountEquals(0)
        inSheet("Not now").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("You can find these later in More.").assertExists()
        rule.runOnIdle { assertEquals(0, hidden) }
    }
}
