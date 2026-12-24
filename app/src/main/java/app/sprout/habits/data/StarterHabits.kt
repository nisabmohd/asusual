package app.sprout.habits.data

import app.sprout.habits.R
import app.sprout.habits.Strings

/**
 * The everyday habits Get started shows: five to pick from, and Vitamins for its preview. Names come
 * from strings.xml, in the app language.
 */
object StarterHabits {
    fun wake(strings: Strings) = Habit(name = strings(R.string.starter_wake), icon = "alarm", colorHue = 38)
    fun read(strings: Strings) = Habit(name = strings(R.string.starter_read), icon = "menu_book", colorHue = 215, trackType = TrackType.AMOUNT, target = 20.0, unit = strings(R.string.starter_unit_pages))
    fun water(strings: Strings) = Habit(name = strings(R.string.starter_water), icon = "water_drop", colorHue = 192, trackType = TrackType.AMOUNT, target = 8.0, unit = strings(R.string.starter_unit_glasses))
    fun workout(strings: Strings) = Habit(name = strings(R.string.starter_workout), icon = "fitness_center", colorHue = 12, trackType = TrackType.AMOUNT, target = 45.0, unit = "min", step = 5.0)
    fun journal(strings: Strings) = Habit(name = strings(R.string.starter_journal), icon = "edit_note", colorHue = 330)
    fun vitamins(strings: Strings) = Habit(name = strings(R.string.starter_vitamins), icon = "medication", colorHue = 95)

    /** Step 1's suggestions, check-off and measured. */
    fun all(strings: Strings): List<Habit> = listOf(wake(strings), read(strings), water(strings), workout(strings), journal(strings))
}
