package app.sprout.habits.ui

import androidx.compose.ui.graphics.Color
import app.sprout.habits.data.Settings
import app.sprout.habits.notify.RunningTimer
import app.sprout.habits.ui.theme.ThemeSettings
import app.sprout.habits.ui.theme.currentAccent
import app.sprout.habits.ui.theme.inkOnContainerTile
import app.sprout.habits.ui.theme.seedColorScheme
import app.sprout.habits.ui.today.showsFeaturesCard
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Saved accents, the timer's midnight and the first days' card (2.0.0). */
class ThemeAndTimerTest {
    @Test fun aNewInstallIsGreenAndSavedAccentsStay() {
        assertEquals(155f, ThemeSettings().accentHue, 0f)
        listOf(155f, 192f, 215f, 275f, 345f, 12f).forEach { assertEquals(it, currentAccent(it), 0f) }
    }

    @Test fun accentsThatAreGoneTurnIntoTheNearestSwatch() {
        assertEquals(12f, currentAccent(38f), 0f)
        assertEquals(345f, currentAccent(330f), 0f)
        assertEquals(345f, currentAccent(150f), 0f)
    }

    @Test fun inkOnATileInAContainerCardCanAlwaysBeRead() {
        // The app's own accents keep the container's ink, light and dark.
        listOf(155f, 192f, 215f, 275f, 345f, 12f).forEach { hue ->
            listOf(false, true).forEach { dark -> seedColorScheme(hue, dark).let { assertEquals(it.onPrimaryContainer, it.inkOnContainerTile) } }
        }
        // A phone's dynamic dark colours: a bright container with near-black ink over dark cards.
        val phone = seedColorScheme(215f, dark = true).copy(primaryContainer = Color(0xFF7591CF), onPrimaryContainer = Color(0xFF00102B))
        assertEquals(phone.onSurface, phone.inkOnContainerTile)
    }

    @Test fun theTimerEndsAtTheMidnightAfterItsDay() {
        val day = LocalDate.of(2026, 12, 24)
        val started = day.atTime(23, 30).toInstant(ZoneOffset.UTC).toEpochMilli()
        val timer = RunningTimer(1, day.toEpochDay(), baseMillis = 0, startedAt = started)
        assertEquals(30 * 60_000L, timer.elapsed(timer.endsAt(ZoneOffset.UTC)))
    }

    @Test fun theFeaturesCardIsForTheFirstWeekUntilAnswered() {
        val days = 24 * 60 * 60 * 1000L
        val fresh = Settings(firstOpenAt = 0)
        assertTrue(showsFeaturesCard(fresh, 6 * days))
        assertFalse(showsFeaturesCard(fresh, 7 * days))
        assertFalse(showsFeaturesCard(fresh.copy(featuresCardHidden = true), 0))
        assertFalse(showsFeaturesCard(Settings(firstOpenAt = null), 0))
    }
}
