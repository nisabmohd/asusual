package app.sprout.habits.ui

import app.sprout.habits.TestStrings
import app.sprout.habits.data.Entry
import app.sprout.habits.data.EntryStatus
import app.sprout.habits.data.Habit
import app.sprout.habits.data.TrackType
import app.sprout.habits.domain.DayOutcome
import app.sprout.habits.domain.WeekGoal
import app.sprout.habits.ui.today.LogSheetUi
import app.sprout.habits.ui.today.clockLine
import app.sprout.habits.ui.today.sheetLine
import app.sprout.habits.ui.today.todayLine
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Every case of the design's table of Today's lines (2026-12-24, 15), but the running timer's. */
class TodayLineTest {
    private val before = Locale.getDefault()
    private val today = LocalDate.of(2026, 9, 27)
    private val check = Habit(id = 1, name = "Vitamins", icon = "star", colorHue = 95)

    @Before fun english() = Locale.setDefault(Locale.US)
    @After fun restore() = Locale.setDefault(before)

    private fun measured(target: Double, unit: String, atMost: Boolean = false) =
        check.copy(trackType = TrackType.AMOUNT, target = target, unit = unit, atMost = atMost)

    private fun entry(status: EntryStatus, amount: Double = 1.0, hour: Int = 6, minute: Int = 52, health: Boolean = false) =
        Entry(1, today.toEpochDay(), status, amount, today.atTime(LocalTime.of(hour, minute)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), health)

    private fun line(habit: Habit, outcome: DayOutcome = DayOutcome.OPEN, entry: Entry? = null, goal: WeekGoal? = null) =
        // Java writes the space in "6:52 AM" as a narrow one on newer versions.
        todayLine(habit, entry, outcome, goal, TestStrings).replace('\u202f', ' ')

    @Test
    fun `not done yet`() {
        assertEquals("Once a day", line(check))
        assertEquals("Reminder at 1:00 PM", line(check.copy(reminderMinutes = 13 * 60)))
        assertEquals("20 pages", line(measured(20.0, "pages")))
        assertEquals("10,000 steps", line(measured(10_000.0, "steps")))
    }

    @Test
    fun `days a week`() {
        assertEquals("1 of 2 this week", line(check, goal = WeekGoal(1, 2, 4)))
        assertEquals("Goal 45 min · 0 of 3 this week", line(measured(45.0, "min"), goal = WeekGoal(0, 3, 5)))
        assertEquals("2 to go, 2 days left", line(measured(45.0, "min"), goal = WeekGoal(1, 3, 2)))
        assertEquals("3 of 3 this week", line(check, goal = WeekGoal(3, 3, 1)))
        assertEquals("Done at 7:10 AM · 2 of 3 this week", line(check, DayOutcome.DONE, entry(EntryStatus.DONE, hour = 7, minute = 10), WeekGoal(2, 3, 2)))
    }

    @Test
    fun `logged`() {
        assertEquals("5 / 8 glasses", line(measured(8.0, "glasses"), DayOutcome.PARTIAL, entry(EntryStatus.PARTIAL, 5.0)))
        assertEquals("Done at 6:52 AM", line(measured(8.0, "glasses"), DayOutcome.DONE, entry(EntryStatus.DONE, 8.0)))
        assertEquals("Skipped", line(check, DayOutcome.SKIP, entry(EntryStatus.SKIP, 0.0)))
    }

    @Test
    fun `filled in by Health Connect`() {
        assertEquals("8,240 / 10,000 steps", line(measured(10_000.0, "steps"), DayOutcome.PARTIAL, entry(EntryStatus.PARTIAL, 8240.0, health = true)))
        assertEquals("8 h 12 min", line(measured(8.0, "h"), DayOutcome.DONE, entry(EntryStatus.DONE, 8.2, health = true)))
    }

    @Test
    fun `limits`() {
        assertEquals("Nothing yet · at most 1", line(measured(1.0, "", atMost = true)))
        assertEquals("1 of at most 2 cups", line(measured(2.0, "cups", atMost = true), entry = entry(EntryStatus.DONE, 1.0)))
        assertEquals("2 h 30 min · at most 2 h", line(measured(2.0, "h", atMost = true), entry = entry(EntryStatus.PARTIAL, 2.5)))
        assertEquals("30 min of at most 2 h", line(measured(2.0, "h", atMost = true), entry = entry(EntryStatus.DONE, 0.5)))
    }

    @Test
    fun `a partly done habit in hours`() {
        fun partial(amount: Double, target: Double, unit: String) = line(measured(target, unit), DayOutcome.PARTIAL, entry(EntryStatus.PARTIAL, amount))
        assertEquals("7 min / 1 hour", partial(0.12, 1.0, "hour"))
        assertEquals("30 min / 1 h 30 min", partial(0.5, 1.5, "h"))
        assertEquals("1 h / 1 h 30 min", partial(1.0, 1.5, "h"))
        assertEquals("1 / 2 h", partial(1.0, 2.0, "h"))
        assertEquals("10 / 45 min", partial(10.0, 45.0, "min"))
    }

    private fun sheet(unit: String, target: Double, perUnit: Double?, atMost: Boolean = false) = LogSheetUi(
        1, today.toEpochDay(), "Study", 0, 215f, TrackType.AMOUNT, target, unit, 0.25, true, "Today", "",
        EntryStatus.PARTIAL, 0.0, null, "", hasEntry = true, atMost = atMost, minutesPerUnit = perUnit,
    )

    @Test
    fun `the amount sheet says part hours in minutes`() {
        val hour = sheet("hour", 1.0, 60.0)
        assertEquals("7 min · 12%", sheetLine(hour, 0.12, false, TestStrings))
        assertEquals("7 min · 12% · running", sheetLine(hour, 0.12, true, TestStrings))
        assertEquals("33 min · 55% · paused", sheetLine(hour, 0.55, false, TestStrings, paused = true))
        assertEquals("of 1 hour · running", clockLine(hour, 0.54, TestStrings))
        assertEquals("of 1 hour · goal reached", clockLine(hour, 1.0, TestStrings))
        assertEquals("of 1 h 30 min · running", clockLine(sheet("h", 1.5, 60.0), 1.0, TestStrings))
        assertEquals("of 1 h · running", clockLine(sheet("h", 1.0, 60.0, atMost = true), 1.2, TestStrings))
        assertEquals("hour · 0%", sheetLine(hour, 0.0, false, TestStrings))
        assertEquals("hour · goal reached", sheetLine(hour, 1.0, true, TestStrings))
        assertEquals("1 h 30 min · 75%", sheetLine(sheet("h", 2.0, 60.0), 1.5, false, TestStrings))
        assertEquals("7 min · 53 min left", sheetLine(sheet("h", 1.0, 60.0, atMost = true), 0.12, false, TestStrings))
        assertEquals("2 h 30 min · 30 min over", sheetLine(sheet("h", 2.0, 60.0, atMost = true), 2.5, false, TestStrings))
        assertEquals("pages · 75%", sheetLine(sheet("pages", 20.0, null), 15.0, false, TestStrings))
        assertEquals("min · 27%", sheetLine(sheet("min", 45.0, 1.0), 12.0, false, TestStrings))
    }
}
