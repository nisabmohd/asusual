package app.sprout.habits

import android.app.Activity
import android.os.Bundle
import kotlinx.coroutines.runBlocking

/**
 * Debug builds only: fills an empty app with [SampleData] and passes Get started, for screenshots.
 * `adb shell am start -W -n app.sprout.habits/.SampleDataActivity`
 * `--ez extras true` leaves Today's "Back up, steps and alarms" card; otherwise it is hidden.
 */
class SampleDataActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as AsusualApp).container
        val extras = intent.getBooleanExtra("extras", false)
        runBlocking {
            SampleData.seed(container.repository, container.strings)
            container.settings.setOnboarded()
            if (!extras) container.settings.hideExtrasCard()
        }
        finish()
    }
}
