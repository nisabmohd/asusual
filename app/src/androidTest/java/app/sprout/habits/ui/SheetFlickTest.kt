package app.sprout.habits.ui

import android.graphics.Rect
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.sprout.habits.ui.components.TimePickerSheet
import app.sprout.habits.ui.theme.AsusualTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Quick flicks on the time wheel never close its sheet (user, 2026-12-24). After each one Material's
 * sheet settles for 300 ms, and it used to take the next touch for itself. Compose's test rule runs
 * animations on its own clock and never shows that, so this uses a real activity and real touches.
 */
@RunWith(AndroidJUnit4::class)
class SheetFlickTest {
    private val automation = InstrumentationRegistry.getInstrumentation().uiAutomation

    @Volatile private var closed = false

    @Test fun quickFlicksOnTheWheelKeepTheSheetOpenAndATitlePullClosesIt() {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { AsusualTheme { TimePickerSheet("Reminder time", 9 * 60, onApply = {}, onDismiss = { closed = true }) } } }
            awaitNode { it.contentDescription?.toString() == "Hour" }
            SystemClock.sleep(1500) // the sheet has finished sliding up
            val wheel = Rect().also { bounds -> awaitNode { it.contentDescription?.toString() == "Hour" }.getBoundsInScreen(bounds) }
            val title = Rect().also { bounds -> awaitNode { it.text?.toString() == "Reminder time" }.getBoundsInScreen(bounds) }
            val x = wheel.exactCenterX()
            val top = wheel.top + wheel.height() * 0.3f
            val bottom = wheel.top + wheel.height() * 0.95f
            repeat(2) { round ->
                repeat(8) { flick(x, top, bottom) }
                repeat(3) { flick(x, bottom, top) }
                repeat(4) { flick(x, top, bottom + 500f) }
                SystemClock.sleep(900)
                assertFalse("closed in round ${round + 1}", closed)
            }
            val now = Rect().also { bounds -> awaitNode { it.text?.toString() == "Reminder time" }.getBoundsInScreen(bounds) }
            assertEquals("the sheet didn't go back to its place", title.top, now.top)
            flick(title.exactCenterX(), title.exactCenterY(), title.exactCenterY() + 900f)
            val end = SystemClock.uptimeMillis() + 5000
            while (!closed && SystemClock.uptimeMillis() < end) SystemClock.sleep(50)
            assertTrue("pulling the title didn't close it", closed)
        }
    }

    /** One finger from [from] to [to] in 120 ms, sent by the phone's own `input` command. */
    private fun flick(x: Float, from: Float, to: Float) {
        val command = "input swipe ${x.toInt()} ${from.toInt()} ${x.toInt()} ${to.toInt()} 120"
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command)).use { it.readBytes() }
    }

    private fun awaitNode(match: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo {
        fun find(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
            if (node == null || match(node)) return node
            for (i in 0 until node.childCount) find(node.getChild(i))?.let { return it }
            return null
        }
        var found: AccessibilityNodeInfo? = null
        val end = SystemClock.uptimeMillis() + 10_000
        while (found == null && SystemClock.uptimeMillis() < end) {
            found = find(automation.rootInActiveWindow)
            if (found == null) SystemClock.sleep(100)
        }
        assertNotNull("not on the screen", found)
        return found!!
    }
}
