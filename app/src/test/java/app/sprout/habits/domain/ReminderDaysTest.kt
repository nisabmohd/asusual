package app.sprout.habits.domain

import app.sprout.habits.data.Habit
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Several times a day, pauses and any-days habits: which reminder comes next, and which days are due. */
class ReminderDaysTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val everyDay = Habit.EVERY_DAY
    private val sunday = LocalDate.of(2026, 9, 27)
    private val times = listOf(8 * 60, 12 * 60, 16 * 60, 20 * 60, 23 * 60)
    private val read = Habit(id = 1, name = "Read", icon = "menu_book", colorHue = 215, createdAt = 0)

    private fun at(date: LocalDate, hour: Int, minute: Int = 0) = ZonedDateTime.of(date, java.time.LocalTime.of(hour, minute), zone)
    private fun next(now: ZonedDateTime, times: List<Int> = this.times, mask: Int = everyDay, pauses: List<Pause> = emptyList()) =
        nextReminderTime(now, times, mask, 0, pauses)

    @Test fun eachOfFiveTimesComesInTurnThenTomorrow() {
        var now = at(sunday, 7)
        val rung = List(6) { next(now)!!.also { now = it } }
        assertEquals(times.map { at(sunday, it / 60) } + at(sunday.plusDays(1), 8), rung)
    }

    @Test fun theOrderTheyWereAddedInDoesNotMatter() = assertEquals(at(sunday, 12), next(at(sunday, 9), times.reversed()))

    @Test fun midnightAndTheLastMinuteOfTheDay() {
        val ends = listOf(0, 23 * 60 + 59)
        assertEquals(at(sunday, 23, 59), next(at(sunday, 0), ends))
        assertEquals(at(sunday.plusDays(1), 0), next(at(sunday, 23, 59), ends))
    }

    @Test fun aPauseSkipsToTheDayItEnds() {
        val until = sunday.plusDays(30)
        assertEquals(at(until, 8), next(at(sunday, 9), pauses = listOf(Pause(sunday.toEpochDay(), until.toEpochDay()))))
    }

    @Test fun pausesOneAfterTheOther() {
        val first = sunday.toEpochDay()
        assertEquals(at(sunday.plusDays(9), 8), next(at(sunday, 9), pauses = listOf(Pause(first + 3, first + 9), Pause(first, first + 3))))
    }

    @Test fun afterAPauseItStillWaitsForItsWeekday() {
        // Back on Wednesday 30 Sep, a habit for Mondays only: Monday 5 Oct.
        val pause = Pause(sunday.toEpochDay(), sunday.plusDays(3).toEpochDay())
        assertEquals(at(LocalDate.of(2026, 10, 5), 8), next(at(sunday, 9), mask = 1, pauses = listOf(pause)))
    }

    @Test fun aLaterPauseLeavesTodayAlone() {
        val tomorrow = sunday.toEpochDay() + 1
        assertEquals(at(sunday, 12), next(at(sunday, 9), pauses = listOf(Pause(tomorrow, null))))
        assertNull(next(at(sunday, 23, 30), pauses = listOf(Pause(tomorrow, null))))
    }

    @Test fun offMeansNoTimesEvenWithLaterOnesLeft() = assertEquals(emptyList<Int>(), read.copy(reminderMinutes = null, extraReminders = "600").reminderTimes())

    @Test fun unreadableTimesAreLeftOut() = assertEquals(listOf(480, 600), read.copy(reminderMinutes = 600, extraReminders = "x,,480,600").reminderTimes())

    @Test fun anyDaysHabitsAreDueEveryDayButNeverSkippedByThemselves() {
        val swim = read.copy(daysMask = 0, timesPerWeek = 3)
        assertTrue(swim.isDue(sunday))
        assertFalse(swim.emptyIsSkip(sunday))
        assertFalse(swim.paused(sunday.toEpochDay(), null).isDue(sunday))
    }

    @Test fun anEmptyDaySkipsOnlyWhenItWasDueAndNoLimit() {
        assertTrue(read.emptyIsSkip(sunday))
        assertFalse(read.copy(daysMask = 1).emptyIsSkip(sunday))
        assertFalse(read.copy(atMost = true).emptyIsSkip(sunday))
        assertFalse(read.paused(sunday.toEpochDay(), sunday.toEpochDay() + 1).emptyIsSkip(sunday))
        assertTrue(read.paused(sunday.toEpochDay(), sunday.toEpochDay() + 1).emptyIsSkip(sunday.plusDays(1)))
    }

    @Test fun pausingAgainReplacesTheRunningPauseAndKeepsItsDays() {
        val day = sunday.toEpochDay()
        val again = read.paused(day - 5, null).paused(day, day + 7)
        assertEquals(listOf(Pause(day - 5, day), Pause(day, day + 7)), parsePauses(again.pauses))
        // Paused and resumed on the same day leaves nothing behind.
        assertEquals("", read.paused(day, null).resumed(day).pauses)
    }
}
