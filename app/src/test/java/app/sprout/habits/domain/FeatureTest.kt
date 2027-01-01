package app.sprout.habits.domain

import app.sprout.habits.data.Feature
import app.sprout.habits.data.Habit
import app.sprout.habits.data.HealthSource
import app.sprout.habits.data.ReminderType
import app.sprout.habits.data.TrackType
import org.junit.Assert.assertEquals
import org.junit.Test

class FeatureTest {
    private val plain = Habit(name = "Read", icon = "menu_book", colorHue = 215)

    @Test fun aPlainHabitUsesNothing() = assertEquals(emptySet<Feature>(), Feature.usedIn(listOf(plain)))

    @Test fun habitsUseLimitsAlarmsAndHealthConnect() {
        val limit = plain.copy(trackType = TrackType.AMOUNT, target = 2.0, atMost = true)
        val alarm = plain.copy(reminderMinutes = 420, reminderType = ReminderType.ALARM)
        assertEquals(setOf(Feature.LIMITS), Feature.usedIn(listOf(plain, limit)))
        assertEquals(setOf(Feature.ALARMS), Feature.usedIn(listOf(alarm)))
        assertEquals(setOf(Feature.HEALTH), Feature.usedIn(listOf(plain.copy(healthSource = HealthSource.STEPS))))
        // The type stays on the habit while its reminder is off; nothing rings then.
        assertEquals(emptySet<Feature>(), Feature.usedIn(listOf(alarm.copy(reminderMinutes = null))))
    }

    /** They are in settings and backups: a change would turn people's features off. */
    @Test fun theStoredKeysStay() {
        assertEquals(listOf("groups", "notePrompt", "limits", "timer", "alarms", "healthConnect"), Feature.entries.map { it.key })
        assertEquals(setOf(Feature.TIMER), Feature.of(listOf("timer", "from a newer version")))
    }
}
