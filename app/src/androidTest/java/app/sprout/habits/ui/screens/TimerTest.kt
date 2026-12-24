package app.sprout.habits.ui.screens

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.sprout.habits.data.Entry
import app.sprout.habits.data.EntryStatus.DONE
import app.sprout.habits.data.EntryStatus.PARTIAL
import app.sprout.habits.data.EntryStatus.SKIP
import app.sprout.habits.data.Habit
import app.sprout.habits.notify.HabitTimer
import app.sprout.habits.notify.NotificationUndo
import app.sprout.habits.ui.today.TodayScreen
import app.sprout.habits.ui.today.TodayViewModel
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The timer for habits in minutes or hours: what it logs, what ends it, and how Today and the sheet show it. */
@RunWith(AndroidJUnit4::class)
class TimerTest : ScreenTest() {
    private fun minutes(n: Double) = (n * 60_000).toLong()
    private fun begin(habit: Habit, base: Double, on: Long = day) = runBlocking { timer.start(habit.id, on, minutes(base)) }
    private fun stopAndLog(): Entry? = runBlocking { timer.stopAndLog() }
    private fun workout(change: (Habit) -> Habit = { it }) = habit("Workout", 45.0, "min") { change(it.copy(step = 5.0)) }

    /** The app opened again: a timer left by an earlier process, started at [startedAt]. */
    private fun reopened(habit: Habit, on: Long, startedAt: Long, base: Double = 0.0): HabitTimer {
        context.getSharedPreferences("timer", Context.MODE_PRIVATE).edit()
            .putLong("habitId", habit.id).putLong("day", on).putLong("base", minutes(base)).putLong("startedAt", startedAt).commit()
        return HabitTimer(context, repository, settings, NotificationUndo(context)).also { timer = it }
    }

    private fun open(waitFor: String) {
        val model = keep(TodayViewModel(repository, settings, strings, timer = timer))
        show { TodayScreen(model, onAddHabit = {}, onOpenHabit = {}, onAddNote = {}) }
        waitForText(waitFor, substring = true)
    }

    private fun openSheet() {
        rule.onNodeWithText("Workout").performTouchInput { longClick() }
        waitForText("Goal 45 min · today")
    }

    private fun save() = rule.onNode(hasText("Save") and hasAnyAncestor(isDialog())).performScrollTo().performClick()

    // What it logs

    @Test fun stoppingLogsWholeMinutesOnTopOfWhatWasThere() {
        val workout = workout()
        begin(workout, 12.0)
        assertEquals(PARTIAL to 12.0, stopAndLog()!!.let { it.status to it.amount })
        assertEquals(12.0, entry(workout)!!.amount, 0.0)
        assertNull(timer.running.value)
    }

    @Test fun underHalfAMinuteLogsNothing() {
        val workout = workout()
        begin(workout, 0.4)
        assertNull(stopAndLog())
        assertNull(entry(workout))
        begin(workout, 0.5)
        assertEquals(1.0, stopAndLog()!!.amount, 0.0)
    }

    @Test fun theGoalIsTheMostItLogs() {
        begin(workout(), 61.0)
        assertEquals(DONE to 45.0, stopAndLog()!!.let { it.status to it.amount })
    }

    @Test fun aLimitKeepsWhatWentOver() {
        val screen = habit("Screen time", 2.0, "h") { it.copy(atMost = true) }
        begin(screen, 150.0)
        assertEquals(PARTIAL to 2.5, stopAndLog()!!.let { it.status to it.amount })
        begin(screen, 90.0)
        assertEquals(DONE to 1.5, stopAndLog()!!.let { it.status to it.amount })
    }

    @Test fun hoursAreLoggedToTwoDecimals() {
        begin(habit("Sleep", 8.0, "hours"), 100.0)
        assertEquals(1.67, stopAndLog()!!.amount, 0.0)
    }

    @Test fun theSameTimeAgainIsNoNewLog() {
        val workout = workout()
        log(workout, 0, PARTIAL, 12.0)
        val before = entry(workout)
        begin(workout, 12.0)
        assertNull(stopAndLog())
        assertEquals(before, entry(workout))
    }

    @Test fun stoppingWithNothingRunningIsFine() = assertNull(stopAndLog())

    @Test fun anotherHabitsTimerIsLoggedFirst() {
        val workout = workout()
        val read = habit("Read", 30.0, "min")
        begin(workout, 20.0)
        begin(read, 0.0)
        assertEquals(20.0, entry(workout)!!.amount, 0.0)
        assertEquals(read.id, timer.running.value?.habitId)
        assertNull(entry(read))
    }

    @Test fun theSameHabitStartedAgainLogsNothing() {
        val workout = workout()
        begin(workout, 20.0)
        begin(workout, 25.0)
        assertNull(entry(workout))
        assertEquals(minutes(25.0), timer.running.value?.baseMillis)
    }

    // What ends it

    @Test fun itRunsOnWithTheAppClosed() {
        val workout = workout()
        val startedAt = System.currentTimeMillis() - minutes(10.0)
        // Within ten minutes of midnight the start is on the day before; it still counts from there.
        val on = java.time.Instant.ofEpochMilli(startedAt).atZone(ZoneId.systemDefault()).toLocalDate()
        val timer = reopened(workout, on.toEpochDay(), startedAt, base = 5.0)
        assertEquals(startedAt, timer.running.value?.startedAt)
        if (on == LocalDate.now()) assertEquals(15.0, stopAndLog()!!.amount, 0.0)
    }

    @Test fun atMidnightItLogsToTheDayItStarted() {
        val workout = workout()
        val midnight = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        reopened(workout, day - 1, midnight - minutes(20.0)).start(scope)
        waitFor("yesterday's log") { entry(workout, 1) != null }
        assertEquals(PARTIAL to 20.0, entry(workout, 1)!!.let { it.status to it.amount })
        assertTrue(entry(workout, 1)!!.loggedAt!! < midnight)
        assertNull(entry(workout))
        assertNull(timer.running.value)
    }

    @Test fun aLogElsewhereEndsItAndStands() {
        val workout = workout()
        begin(workout, 20.0)
        timer.start(scope)
        runBlocking { repository.setEntry(Entry(workout.id, day, SKIP, 0.0, System.currentTimeMillis() + 1)) }
        waitFor("the timer to end") { timer.running.value == null }
        assertEquals(SKIP, entry(workout)?.status)
    }

    @Test fun anOlderLogHealthConnectAndOtherHabitsLeaveItRunning() {
        val workout = workout()
        val read = habit("Read")
        log(workout, 0, PARTIAL, 5.0)
        begin(workout, 5.0)
        timer.start(scope)
        runBlocking {
            repository.setHealthEntry(Entry(workout.id, day, PARTIAL, 9.0, System.currentTimeMillis() + 1, fromHealth = true))
            repository.setEntry(Entry(read.id, day, DONE, 1.0, System.currentTimeMillis() + 1))
            repository.setEntry(Entry(workout.id, day - 1, DONE, 45.0, System.currentTimeMillis() + 1))
        }
        open("Timer · ")
        assertEquals(workout.id, timer.running.value?.habitId)
    }

    @Test fun aTimerOfADeletedOrArchivedHabitEnds() {
        val workout = workout()
        begin(workout, 20.0)
        runBlocking { repository.deleteHabit(workout) }
        timer.start(scope)
        waitFor("the timer to end") { timer.running.value == null }
        begin(habit("Old", 45.0, "min") { it.copy(archived = true) }, 20.0)
        waitFor("the timer to end") { timer.running.value == null }
    }

    @Test fun stoppingADeletedHabitsTimerLogsNothing() {
        val workout = workout()
        begin(workout, 20.0)
        runBlocking { repository.deleteHabit(workout) }
        assertNull(stopAndLog())
    }

    // On Today

    @Test fun theCardCountsAndItsStopLogs() {
        val workout = workout()
        habit("Read")
        begin(workout, 12.0)
        open("Timer · 12:0")
        rule.onNodeWithText("of 45 min", substring = true).assertExists()
        rule.onNodeWithContentDescription("Stop the timer for Workout").performClick()
        waitFor { entry(workout)?.amount == 12.0 }
        waitForText("12 / 45 min")
        assertNull(timer.running.value)
    }

    @Test fun swipingTheCardDoneEndsTheTimer() {
        val workout = workout()
        begin(workout, 12.0)
        timer.start(scope)
        open("Timer · ")
        rule.onNodeWithText("Workout").performTouchInput { swipeRight() }
        waitFor { entry(workout)?.status == DONE }
        waitFor("the timer to end") { timer.running.value == null }
        assertEquals(45.0, entry(workout)!!.amount, 0.0)
    }

    // In the sheet

    @Test fun startStopResumeAndSave() {
        val workout = workout()
        log(workout, 0, PARTIAL, 10.0)
        open("10 / 45 min")
        openSheet()
        rule.onNode(hasText("Timer") and hasAnyAncestor(isDialog())).performClick()
        waitFor { timer.running.value?.baseMillis == minutes(10.0) }
        waitForText("min · 22% · running")
        rule.onNodeWithContentDescription("More").assertIsNotEnabled()
        rule.onNodeWithContentDescription("Stop").performClick()
        rule.waitForIdle()
        assertNull(timer.running.value)
        rule.onNodeWithText("Resume").performClick()
        waitFor { timer.running.value != null }
        // From the exact time it stopped at, not the rounded amount.
        assertTrue(timer.running.value!!.baseMillis >= minutes(10.0))
        save()
        waitFor { timer.running.value == null }
        assertEquals(PARTIAL to 10.0, entry(workout)!!.let { it.status to it.amount })
    }

    @Test fun aChangedAmountStartsTheTimerFromThere() {
        workout()
        open("45 min")
        openSheet()
        repeat(2) { rule.onNodeWithContentDescription("More").performClick() }
        rule.onNode(hasText("Timer") and hasAnyAncestor(isDialog())).performClick()
        waitFor { timer.running.value?.baseMillis == minutes(10.0) }
    }

    @Test fun pastTheGoalTheSheetSaysSo() {
        val workout = workout()
        begin(workout, 50.0)
        open("Workout")
        openSheet()
        rule.onNodeWithText("min · goal reached").assertExists()
        save()
        waitFor { entry(workout)?.status == DONE }
        assertEquals(45.0, entry(workout)!!.amount, 0.0)
    }

    @Test fun skipInTheSheetStopsItAndLogsTheSkip() {
        val workout = workout()
        begin(workout, 20.0)
        open("Workout")
        openSheet()
        rule.onNode(hasText("Skip") and hasAnyAncestor(isDialog())).performClick()
        rule.waitForIdle()
        assertNull(timer.running.value)
        save()
        waitFor { entry(workout)?.status == SKIP }
    }

    @Test fun cancelLeavesItRunning() {
        val workout = workout()
        begin(workout, 20.0)
        open("Workout")
        openSheet()
        rule.onNode(hasText("Cancel") and hasAnyAncestor(isDialog())).performScrollTo().performClick()
        rule.waitForIdle()
        assertNotNull(timer.running.value)
        assertNull(entry(workout))
    }

    @Test fun onlyMinutesAndHoursHaveATimer() {
        habit("Read", 20.0, "pages")
        open("Read")
        rule.onNodeWithText("Read").performTouchInput { longClick() }
        waitForText("Goal 20 pages · today")
        rule.onAllNodesWithText("Timer").assertCountEquals(0)
    }
}
