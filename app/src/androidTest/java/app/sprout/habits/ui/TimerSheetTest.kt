package app.sprout.habits.ui

import org.junit.Assert.assertTrue
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.sprout.habits.R
import app.sprout.habits.data.AsusualDatabase
import app.sprout.habits.data.EntryStatus
import app.sprout.habits.data.HabitRepository
import app.sprout.habits.data.SettingsRepository
import app.sprout.habits.data.TrackType
import app.sprout.habits.data.Feature
import app.sprout.habits.notify.HabitTimer
import app.sprout.habits.ui.LocalFeatures
import app.sprout.habits.notify.LocalHabitTimer
import app.sprout.habits.notify.NotificationUndo
import app.sprout.habits.ui.theme.AsusualTheme
import app.sprout.habits.ui.today.LogSheet
import app.sprout.habits.ui.today.LogSheetUi
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The amount sheet while a timer runs: it logs its own habit's time, and only that. */
@RunWith(AndroidJUnit4::class)
class TimerSheetTest {
    @get:Rule val rule = createComposeRule()

    private lateinit var db: AsusualDatabase
    private lateinit var timer: HabitTimer
    private val today = LocalDate.now().toEpochDay()
    private var saved: Pair<EntryStatus, Double>? = null
    private var undone = false

    @Before fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AsusualDatabase::class.java).build()
        timer = HabitTimer(context, HabitRepository(db), SettingsRepository(context), NotificationUndo(context))
        timer.stop()
    }

    @After fun tearDown() {
        timer.stop()
        db.close()
    }

    private fun open(habitId: Long) = rule.setContent {
        AsusualTheme {
            CompositionLocalProvider(LocalHabitTimer provides timer, LocalFeatures provides setOf(Feature.TIMER)) {
                LogSheet(
                    LogSheetUi(
                        habitId, today, "Workout", R.drawable.ic_sym_menu_book, 12f, TrackType.AMOUNT, 45.0, "min", 5.0, true, "Today",
                        "Goal 45 min · today", EntryStatus.PARTIAL, 10.0, null, "", hasEntry = true, minutesPerUnit = 1.0,
                    ),
                    onSave = { status, amount, _ -> saved = status to amount }, onUndo = { undone = true }, onDismiss = {},
                )
            }
        }
    }

    private fun save() = rule.onNodeWithText("Save").performScrollTo().performClick()

    /** Both beside the name broke "Goal 1 hour · today" into three lines (user, 2026-12-25; design 24 · C). */
    @Test fun undoStaysInTheHeaderAndTheTimerGoesUnderTheNumber() {
        open(habitId = 1)
        val goal = rule.onNodeWithText("Goal 45 min · today").getUnclippedBoundsInRoot()
        val line = rule.onNodeWithText("min · 22%").getUnclippedBoundsInRoot()
        val pill = rule.onNodeWithText("Timer").getUnclippedBoundsInRoot()
        val undo = rule.onNodeWithText("Undo", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("$undo beside $goal", undo.left >= goal.right && undo.top < goal.bottom)
        assertTrue("$pill under $line", pill.top >= line.bottom)
    }

    @Test fun theNumberIsTheClockWhileItRuns() {
        runBlocking { timer.start(1, today, 40 * 60_000L) }
        open(habitId = 1)
        rule.onNodeWithText("40:0", substring = true).assertExists()
        rule.onNodeWithText("of 45 min · running").assertExists()
        rule.onNodeWithContentDescription("More").assertDoesNotExist()
        rule.onNodeWithContentDescription("Stop").performScrollTo().performClick()
        rule.onNodeWithText("min · 89% · paused").assertExists()
        rule.onNodeWithText("Resume").assertExists()
        // Changed by hand, it isn't where the timer stopped any more.
        rule.onNodeWithContentDescription("Less").performScrollTo().performClick()
        rule.onNodeWithText("min · 78%").assertExists()
    }

    @Test fun undoStopsTheTimerToo() {
        runBlocking { timer.start(1, today, 40 * 60_000L) }
        open(habitId = 1)
        rule.onNodeWithText("Undo", useUnmergedTree = true).performClick()
        rule.runOnIdle {
            assertTrue(undone)
            assertNull(timer.running.value)
        }
    }

    @Test fun savingOneHabitLeavesAnothersTimerRunning() {
        runBlocking { timer.start(1, today, 30 * 60_000L) }
        open(habitId = 2)
        save()
        rule.runOnIdle {
            assertEquals(EntryStatus.PARTIAL to 10.0, saved)
            assertEquals(1L, timer.running.value?.habitId)
        }
    }

    @Test fun savingStopsItsOwnTimerAndLogsTheTime() {
        runBlocking { timer.start(1, today, 40 * 60_000L) }
        open(habitId = 1)
        save()
        rule.runOnIdle {
            assertEquals(EntryStatus.PARTIAL to 40.0, saved)
            assertNull(timer.running.value)
        }
    }

    @Test fun aTimerStoppedElsewhereKeepsItsTimeInTheSheet() {
        runBlocking { timer.start(1, today, 40 * 60_000L) }
        open(habitId = 1)
        rule.waitForIdle()
        timer.stop()
        rule.waitForIdle()
        save()
        rule.runOnIdle { assertEquals(EntryStatus.PARTIAL to 40.0, saved) }
    }
}
