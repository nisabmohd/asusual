package app.sprout.habits.domain

import app.sprout.habits.data.Entry
import app.sprout.habits.data.EntryStatus
import app.sprout.habits.data.EntryStatus.DONE
import app.sprout.habits.data.EntryStatus.PARTIAL
import app.sprout.habits.data.EntryStatus.SKIP
import app.sprout.habits.data.Habit
import app.sprout.habits.data.TrackType
import app.sprout.habits.notify.clockText
import app.sprout.habits.notify.timedAmount
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Days a week, limits, pauses, several reminders and the timer (design 2026-12-24). */
class FlexibleGoalsTest {
    // Monday 21 Sep 2026.
    private val mon = LocalDate.of(2026, 9, 21).toEpochDay()
    private val sun = mon + 6

    private fun entries(vararg logs: Pair<Long, EntryStatus>, target: Double = 1.0) =
        logs.associate { (day, status) -> day to Entry(1, day, status, if (status == DONE) target else 0.0) }

    private fun weekly(vararg logs: Pair<Long, EntryStatus>, times: Int = 3, firstDay: Long = mon - 28, pauses: List<Pause> = emptyList()) =
        HabitHistory(127, 1.0, entries(*logs), firstDay, timesPerWeek = times, pauses = pauses)

    private fun limit(vararg amounts: Pair<Long, Double>, firstDay: Long = mon, skips: Set<Long> = emptySet()) = HabitHistory(
        127, 2.0,
        amounts.associate { (day, a) -> day to Entry(1, day, if (a <= 2) DONE else PARTIAL, a) } + skips.associateWith { Entry(1, it, SKIP) },
        firstDay, atMost = true,
    )

    private val cups = Habit(id = 1, name = "Coffee", icon = "cup", colorHue = 38, trackType = TrackType.AMOUNT, target = 2.0, unit = "cups", atMost = true, createdAt = 0)
    private val workout = Habit(id = 2, name = "Workout", icon = "dumbbell", colorHue = 12, trackType = TrackType.AMOUNT, target = 45.0, unit = "min", createdAt = 0)

    // Days a week

    @Test fun freeDaysDoNotLowerTheScore() {
        val h = weekly(mon to DONE, mon + 2 to DONE, mon + 4 to DONE)
        assertEquals(1.0, h.score(mon, sun, today = sun + 1), 1e-9)
        // Midweek with time left: nothing is lost yet.
        assertEquals(1.0, weekly(mon to DONE).score(mon, sun, today = mon + 2), 1e-9)
    }

    @Test fun timesThatNoLongerFitCountAsZero() {
        assertEquals(1.0 / 3, weekly(mon to DONE).score(mon, sun, today = sun + 1), 1e-9)
        assertTrue(weekly(mon to DONE).scoredDays(mon, sun, sun + 1).filter { it.credit == 0.0 }.none { it.tied })
    }

    @Test fun extraDaysAreNotMoreThanFull() {
        val h = weekly(*(0L..4L).map { mon + it to DONE }.toTypedArray())
        assertEquals(1.0, h.score(mon, sun, today = sun + 1), 1e-9)
        assertEquals(2, h.week(mon, sun).extra)
    }

    @Test fun mustDoOnlyWhenEveryDayLeftIsNeeded() {
        val h = weekly(mon to DONE)
        assertFalse(h.week(mon, today = mon + 4).mustDo)
        assertTrue(h.week(mon, today = mon + 5).mustDo)
    }

    @Test fun weeklyStreakCountsWeeksAndTheRunningWeekNeverEndsIt() {
        val twoWeeks = arrayOf(mon - 14 to DONE, mon - 13 to DONE, mon - 12 to DONE, mon - 7 to DONE, mon - 6 to DONE, mon - 5 to DONE)
        assertEquals(2, weekly(*twoWeeks).currentStreak(mon + 1))
        assertEquals(3, weekly(*twoWeeks, mon to DONE, mon + 1 to DONE, mon + 2 to DONE).currentStreak(mon + 2))
        assertEquals(0, weekly(*twoWeeks).currentStreak(sun + 1))
        assertEquals(2, weekly(*twoWeeks).bestStreak(sun + 1))
    }

    @Test fun firstWeekAsksOnlyForTheDaysItHad() {
        val h = weekly(sun to DONE, firstDay = sun)
        assertEquals(1, h.week(sun, sun).goal)
        assertEquals(1, h.currentStreak(sun))
        assertEquals(1.0, h.score(mon, sun, sun + 1), 1e-9)
    }

    @Test fun weekFollowsTheWeekStart() {
        val h = HabitHistory(127, 1.0, emptyMap(), mon - 28, timesPerWeek = 3, weekStart = DayOfWeek.SUNDAY)
        assertEquals(mon - 1, h.weekFirst(mon))
        assertEquals(sun, h.weekFirst(sun))
    }

    // Limits

    @Test fun limitIsKeptWhenUnderOrEmptyOnceTheDayIsOver() {
        val h = limit(mon to 2.0, mon + 2 to 3.0)
        assertEquals(DayOutcome.DONE, h.outcome(mon, mon + 3))
        assertEquals(DayOutcome.DONE, h.outcome(mon + 1, mon + 3))
        assertEquals(DayOutcome.SKIP, h.outcome(mon + 2, mon + 3))
        assertEquals(DayOutcome.OPEN, h.outcome(mon + 3, mon + 3))
        assertEquals(2.0 / 3, h.score(mon, mon + 3, mon + 3), 1e-9)
    }

    @Test fun goingOverALimitEndsItsStreak() {
        assertEquals(3, limit(mon to 1.0).currentStreak(mon + 3))
        assertEquals(0, limit(mon + 2 to 3.0).currentStreak(mon + 3))
        assertEquals(2, limit(mon + 2 to 3.0).bestStreak(mon + 3))
    }

    @Test fun skippedLimitDayIsLeftOut() = assertEquals(1.0, limit(skips = setOf(mon)).score(mon, mon + 1, mon + 2), 1e-9)

    @Test fun limitAmountsAreKeptAsLogged() {
        assertEquals(DONE, cups.amountEntry(mon, 2.0, 0).status)
        cups.amountEntry(mon, 3.0, 0).let { assertEquals(PARTIAL to 3.0, it.status to it.amount) }
        assertEquals(0.0, cups.doneEntry(mon, null).amount, 0.0)
    }

    // Pauses

    @Test fun pausedDaysNeitherScoreNorEndTheStreak() {
        val h = HabitHistory(127, 1.0, entries(mon to DONE, mon + 1 to DONE, mon + 5 to DONE), mon, pauses = listOf(Pause(mon + 2, mon + 5)))
        assertEquals(3, h.currentStreak(mon + 5))
        assertEquals(1.0, h.score(mon, mon + 5, mon + 5), 1e-9)
    }

    @Test fun aWholePausedWeekKeepsAWeeklyStreak() {
        val h = weekly(mon - 7 to DONE, mon - 6 to DONE, mon - 5 to DONE, pauses = listOf(Pause(mon, sun + 1)), firstDay = mon - 7)
        assertEquals(1, h.currentStreak(sun + 1))
    }

    @Test fun pauseThenResume() {
        val paused = workout.paused(mon, mon + 7)
        assertEquals(Pause(mon, mon + 7), paused.pauseOn(mon + 6))
        assertNull(paused.pauseOn(mon + 7))
        // The days before Resume stay excused; resumed the same day leaves nothing behind.
        assertEquals(listOf(Pause(mon, mon + 3)), parsePauses(paused.resumed(mon + 3).pauses))
        assertEquals("", paused.resumed(mon).pauses)
        assertEquals(listOf(Pause(mon, mon + 2), Pause(mon + 2, null)), parsePauses(paused.paused(mon + 2, null).pauses))
    }

    @Test fun unreadablePausesAreDropped() = assertEquals(listOf(Pause(5, 9), Pause(20, null)), parsePauses("5-9,x-3,7,9-2,20-,"))

    // Several reminders

    @Test fun reminderTimesAreSortedAndUnique() {
        assertEquals(listOf(480, 780, 1080), workout.copy(reminderMinutes = 780, extraReminders = "1080,480,780,x").reminderTimes())
        assertEquals(emptyList<Int>(), workout.copy(extraReminders = "480").reminderTimes())
    }

    @Test fun nextReminderIsTheNextTimeOutsideAPause() {
        val now = ZonedDateTime.of(2026, 9, 21, 12, 0, 0, 0, ZoneId.of("Europe/Berlin"))
        val times = listOf(480, 780, 1080)
        assertEquals(now.withHour(13), nextReminderTime(now, times, 127, 0))
        assertEquals(now.plusDays(1).withHour(8), nextReminderTime(now.withHour(20), times, 127, 0))
        assertEquals(now.plusDays(3).withHour(8), nextReminderTime(now, times, 127, 0, listOf(Pause(mon, mon + 3))))
        assertNull(nextReminderTime(now, times, 127, 0, listOf(Pause(mon, null))))
    }

    @Test fun habitsAreGroupedByTheirFirstReminder() {
        assertEquals(DayPart.ANY_TIME, workout.dayPart())
        assertEquals(DayPart.MORNING, workout.copy(reminderMinutes = 1200, extraReminders = "420").dayPart())
        assertEquals(DayPart.AFTERNOON, workout.copy(reminderMinutes = 720).dayPart())
        assertEquals(DayPart.EVENING, workout.copy(reminderMinutes = 1020).dayPart())
    }

    // Timer

    @Test fun timerReadsAsClockAndAmount() {
        assertEquals("0:00", clockText(0))
        assertEquals("12:34", clockText(754_000))
        assertEquals("1:02:03", clockText(3_723_000))
        assertEquals(13.0, timedAmount(754_000, 1.0), 0.0)
        assertEquals(1.5, timedAmount(90 * 60_000, 60.0), 0.0)
        assertEquals(0.0, timedAmount(20_000, 1.0), 0.0)
    }

    @Test fun onlyTimesCanBeTimed() {
        assertEquals(1.0, workout.minutesPerUnit()!!, 0.0)
        assertEquals(60.0, minutesPerUnit(" Hours ")!!, 0.0)
        assertNull(cups.minutesPerUnit())
    }
}
