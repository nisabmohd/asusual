package app.sprout.habits.ui

import org.junit.Assert.assertTrue
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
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
import app.sprout.habits.notify.HabitTimer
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
            CompositionLocalProvider(LocalHabitTimer provides timer) {
                LogSheet(
                    LogSheetUi(
                        habitId, today, "Workout", R.drawable.ic_sym_menu_book, 12f, TrackType.AMOUNT, 45.0, "min", 5.0, true, "Today",
                        "Goal 45 min · today", EntryStatus.PARTIAL, 10.0, null, "", hasEntry = true, minutesPerUnit = 1.0,
                    ),
                    onSave = { status, amount, _ -> saved = status to amount }, onUndo = {}, onDismiss = {},
                )
            }
        }
    }

    private fun save() = rule.onNodeWithText("Save").performScrollTo().performClick()

    /** Side by side with the name they broke "Goal 1 hour · today" into three lines (user, 2026-12-25). */
    @Test fun timerAndUndoTogetherGoUnderTheGoal() {
        open(habitId = 1)
        val goal = rule.onNodeWithText("Goal 45 min · today").getUnclippedBoundsInRoot()
        val pill = rule.onNodeWithText("Timer").getUnclippedBoundsInRoot()
        val undo = rule.onNodeWithText("Undo", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("$pill under $goal", pill.top >= goal.bottom)
        assertTrue("$undo beside $pill", undo.left > pill.right && undo.top < pill.bottom)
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
