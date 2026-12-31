package app.sprout.habits

import android.app.Activity
import android.os.Bundle
import app.sprout.habits.data.Feature
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Debug builds only: fills an empty app with [SampleData] and passes Get started, for screenshots.
 * `adb shell am start -W -n app.sprout.habits/.SampleDataActivity`
 * `--ez card true` leaves Today's "Want more?" card; otherwise it is hidden.
 * `--es features all` (or keys of [Feature], "timer,alarms") turns those on in More → Features.
 */
class SampleDataActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as AsusualApp).container
        val card = intent.getBooleanExtra("card", false)
        val features = intent.getStringExtra("features").orEmpty().let { if (it == "all") Feature.entries.toSet() else Feature.of(it.split(",")) }
        runBlocking {
            if (container.repository.observeAllHabits().first().isEmpty()) SampleData.seed(container.repository, container.strings)
            container.settings.setOnboarded()
            if (!card) container.settings.hideFeaturesCard()
            Feature.entries.forEach { container.settings.setFeature(it, it in features) }
        }
        finish()
    }
}
