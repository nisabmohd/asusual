package app.sprout.habits

import app.sprout.habits.data.Entry
import app.sprout.habits.data.EntryStatus
import app.sprout.habits.data.Habit
import app.sprout.habits.data.HabitRepository
import app.sprout.habits.data.Note
import app.sprout.habits.data.StarterHabits
import app.sprout.habits.data.TrackType
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

/**
 * Debug builds only: the habits from the designs, with two weeks of history and notes, so
 * screenshots have something to show. The app itself starts empty (design 2026-12-24).
 */
object SampleData {
    /** Order matters: [seed] refers to them by position. */
    fun habits(strings: Strings): List<Habit> = listOf(
        StarterHabits.wake(strings),
        StarterHabits.read(strings),
        StarterHabits.water(strings),
        Habit(name = "No sugar", icon = "no_sugar", colorHue = 275, askForNote = true),
        StarterHabits.workout(strings),
        StarterHabits.vitamins(strings),
        Habit(name = "Walk outside", icon = "directions_walk", colorHue = 150, daysMask = 0b0011111),
        StarterHabits.journal(strings),
    )

    suspend fun seed(repository: HabitRepository, strings: Strings): List<Long> {
        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()
        val createdAt = today.minusDays(60).atStartOfDay(zone).toInstant().toEpochMilli()
        val habits = habits(strings).mapIndexed { i, h ->
            // Wake up and Evening journal remind at 7:00 and 21:30.
            val reminder = when (i) { 0 -> 7 * 60; 7 -> 21 * 60 + 30; else -> null }
            h.copy(createdAt = createdAt, sortOrder = i, reminderMinutes = reminder)
        }
        val ids = habits.map { repository.saveHabit(it) }
        val (wake, read, water, sugar, workout) = ids
        val journal = ids[7]
        val walk = ids[6]

        val random = Random(7)
        for (back in 1..14L) {
            val day = today.minusDays(back).toEpochDay()
            habits.forEachIndexed { i, h ->
                val roll = random.nextInt(10)
                val entry = when {
                    roll < 6 -> Entry(ids[i], day, EntryStatus.DONE, h.target)
                    roll < 8 && h.trackType != TrackType.CHECK -> Entry(ids[i], day, EntryStatus.PARTIAL, h.target / 2)
                    roll < 9 -> Entry(ids[i], day, EntryStatus.SKIP)
                    else -> null
                }
                entry?.let { repository.setEntry(it) }
            }
        }

        fun at(back: Long, hour: Int, minute: Int) = today.minusDays(back).atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
        suspend fun day(back: Long, habit: Long, status: EntryStatus, amount: Double, note: String? = null, time: Long = at(back, 21, 10)) {
            val d = today.minusDays(back).toEpochDay()
            repository.setEntry(Entry(habit, d, status, amount, loggedAt = time))
            // saveNote stamps the current time; notes from earlier days keep a time from that day.
            note?.let { repository.restoreNote(Note(habitId = habit, date = d, text = it, updatedAt = time)) }
        }

        // Today: one done (at 6:52, so the card reads "Done at 6:52 AM"), two partial, one skipped with a note.
        day(0, wake, EntryStatus.DONE, 1.0, time = at(0, 6, 52))
        day(0, read, EntryStatus.PARTIAL, 15.0, time = at(0, 8, 5))
        day(0, water, EntryStatus.PARTIAL, 5.0, time = at(0, 13, 30))
        day(0, sugar, EntryStatus.SKIP, 0.0, note = "Office birthday cake. Had a small slice and stopped there.", time = at(0, 9, 12))
        // Earlier notes, so the Journal has a few days to scroll through.
        day(1, read, EntryStatus.PARTIAL, 8.0, note = "Only 8 pages, fell asleep. Start before 10 PM.", time = at(1, 23, 40))
        day(1, workout, EntryStatus.DONE, 45.0, note = "Legs day. Felt strong, added 5 kg on squats.", time = at(1, 19, 5))
        day(2, journal, EntryStatus.DONE, 1.0, note = "Wrote a full page about the week. Calmer than I expected.", time = at(2, 21, 45))
        day(3, sugar, EntryStatus.SKIP, 0.0, note = "Long day, grabbed chocolate on the way home. I hadn't eaten lunch.", time = at(3, 22, 5))
        // Walk outside is weekdays only, so its note goes on the most recent weekday at least 4 days back.
        val walkBack = (4L..7L).first { today.minusDays(it).dayOfWeek.value <= 5 }
        day(walkBack, walk, EntryStatus.DONE, 1.0, note = "Long walk by the lake after work. Phone stayed in my pocket.", time = at(walkBack, 18, 20))
        day(6, water, EntryStatus.PARTIAL, 6.0, note = "Busy day, forgot the bottle at home.", time = at(6, 20, 15))
        return ids
    }
}
