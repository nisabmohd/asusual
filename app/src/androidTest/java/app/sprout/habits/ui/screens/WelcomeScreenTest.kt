package app.sprout.habits.ui.screens

import android.content.Context
import android.content.ContextWrapper
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import app.sprout.habits.AppContainer
import app.sprout.habits.data.TrackType
import app.sprout.habits.domain.firstDay
import app.sprout.habits.ui.WelcomeScreen
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Get started from the first screen to Today, on a database of its own. */
class WelcomeScreenTest : ScreenTest() {
    private lateinit var container: AppContainer
    @Volatile private var done = 0

    /** Keeps its database out of the app's own. */
    private class Fresh(base: Context) : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this
        override fun getDatabasePath(name: String): File = File(File(cacheDir, FOLDER).apply { mkdirs() }, name)
        // Android 8 opens it through these instead.
        override fun openOrCreateDatabase(name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?) = openOrCreateDatabase(name, mode, factory, null)
        override fun openOrCreateDatabase(name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?, handler: DatabaseErrorHandler?): SQLiteDatabase =
            SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name).path, factory, handler)
    }

    @Before fun open() {
        File(context.cacheDir, FOLDER).deleteRecursively()
        container = AppContainer(Fresh(context))
        show { WelcomeScreen(container) { done++ } }
        waitForText("Get started")
    }

    @After fun clean() { File(context.cacheDir, FOLDER).deleteRecursively() }

    private fun saved() = runBlocking { container.repository.observeHabits().first() }
    private fun finished() = waitFor("Today") { done > 0 }

    private fun start() {
        rule.onNodeWithText("Get started").performClick()
        waitForText("Step 1 of 2")
    }

    private fun next() {
        rule.onNodeWithText("Continue").assertIsEnabled().performClick()
        waitForText("Step 2 of 2")
    }

    private fun addOwn(name: String) {
        rule.onNodeWithText("Add your own habit").performScrollTo().performClick()
        waitForText("Your own habit")
        rule.onNode(hasSetTextAction()).performTextInput(name)
        rule.onNodeWithText("Add this habit").performClick()
        waitFor("the sheet to close") { rule.onAllNodesWithText("Your own habit").fetchSemanticsNodes().isEmpty() }
    }

    @Test fun skipOnTheFirstStepStartsWithNothing() {
        start()
        rule.onNodeWithText("Read").performScrollTo().performClick()
        rule.onNodeWithText("Skip").performClick()
        finished()
        assertEquals(emptyList<String>(), saved().map { it.name })
        assertEquals(1, done)
    }

    @Test fun skipOnTheSecondStepKeepsWhatWasPicked() {
        start()
        rule.onNodeWithText("Drink water").performScrollTo().performClick()
        rule.onNodeWithText("Read").performScrollTo().performClick()
        next()
        rule.onNodeWithText("Skip").performClick()
        finished()
        // In the order of the list, not of the taps.
        assertEquals(listOf("Read", "Drink water"), saved().map { it.name })
        assertEquals(listOf(TrackType.AMOUNT, TrackType.AMOUNT), saved().map { it.trackType })
        assertEquals(day, saved().first().firstDay())
    }

    @Test fun nothingPickedCannotContinue() {
        start()
        rule.onNodeWithText("Continue").assertIsNotEnabled()
        rule.onNodeWithText("Read").performScrollTo().performClick()
        rule.onNodeWithText("Continue").assertIsEnabled()
        rule.onNodeWithText("Read").performClick()
        rule.onNodeWithText("Continue").assertIsNotEnabled()
        // An own habit that is taken off again doesn't count either.
        addOwn("Stretch")
        rule.onNodeWithText("Continue").assertIsEnabled()
        rule.onNodeWithText("Stretch").performScrollTo().performClick()
        rule.onNodeWithText("Continue").assertIsNotEnabled()
    }

    @Test fun ownHabitsAreSavedAfterThePickedOnes() {
        start()
        addOwn("  Stretch ")
        addOwn("Call Mum")
        rule.onNodeWithText("Read").performScrollTo().performClick()
        next()
        // The card practises with one that can be measured.
        rule.onNodeWithText("20 pages").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Go to Today").performClick()
        finished()
        assertEquals(listOf("Read", "Stretch", "Call Mum"), saved().map { it.name })
        assertEquals(TrackType.CHECK, saved().last().trackType)
    }

    @Test fun blankNamesCannotBeAdded() {
        start()
        rule.onNodeWithText("Add your own habit").performScrollTo().performClick()
        waitForText("Add this habit")
        rule.onNodeWithText("Add this habit").assertIsNotEnabled()
        rule.onNode(hasSetTextAction()).performTextInput("   ")
        rule.onNodeWithText("Add this habit").assertIsNotEnabled()
    }

    @Test fun theSameNameTwiceIsOneHabitAndTurnsItOnAgain() {
        start()
        addOwn("Stretch")
        rule.onNodeWithText("Stretch").performScrollTo().assertIsOn().performClick()
        rule.onNodeWithText("Stretch").assertIsOff()
        addOwn("Stretch ")
        rule.onAllNodesWithText("Stretch").assertCountEquals(1)
        rule.onNodeWithText("Stretch").performScrollTo().assertIsOn()
        next()
        rule.onNodeWithText("Skip").performClick()
        finished()
        assertEquals(listOf("Stretch"), saved().map { it.name })
    }

    @Test fun aNameAlreadyInTheListTicksThatOne() {
        start()
        addOwn("read")
        rule.onNodeWithText("Read").performScrollTo().assertIsOn()
        addOwn("Stretch")
        addOwn("STRETCH")
        next()
        rule.onNodeWithText("Skip").performClick()
        finished()
        assertEquals(listOf("Read", "Stretch"), saved().map { it.name })
    }

    @Test fun backKeepsThePicks() {
        start()
        rule.onNodeWithText("Workout").performScrollTo().performClick()
        next()
        rule.onNodeWithContentDescription("Back").performClick()
        waitForText("Step 1 of 2")
        rule.onNodeWithText("Workout").performScrollTo().assertIsOn()
        rule.onNodeWithContentDescription("Back").performClick()
        waitForText("Get started")
        // The first screen has nothing to skip.
        waitFor("the steps to go") { rule.onAllNodesWithText("Skip").fetchSemanticsNodes().isEmpty() }
        start()
        rule.onNodeWithText("Workout").performScrollTo().assertIsOn()
        assertEquals(0, saved().size)
    }

    private companion object {
        const val FOLDER = "welcome-test"
    }
}
