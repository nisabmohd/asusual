package app.sprout.habits.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.sprout.habits.ui.components.AsusualSheet
import app.sprout.habits.ui.components.SheetHeader
import app.sprout.habits.ui.components.TimePickerSheet
import app.sprout.habits.ui.theme.AsusualTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What a drag inside a sheet does: the wheel and lists keep theirs, the title pulls the sheet down.
 * Quick flicks one after the other are in [SheetFlickTest]: they need the phone's real clock.
 */
@RunWith(AndroidJUnit4::class)
class SheetGestureTest {
    @get:Rule val rule = createComposeRule()

    private var closed = false

    private fun showPicker(minutes: Int = 9 * 60) {
        rule.setContent { AsusualTheme { TimePickerSheet("Reminder time", minutes, onApply = {}, onDismiss = { closed = true }) } }
        rule.waitForIdle()
    }

    @Test fun pullingTheWheelPastItsFirstRowNeverClosesTheSheet() {
        showPicker(minutes = 60)
        repeat(4) {
            rule.onNodeWithContentDescription("Hour").performTouchInput { swipe(Offset(centerX, height * 0.2f), Offset(centerX, height * 3f), 80) }
            rule.onNodeWithContentDescription("AM or PM").performTouchInput { swipe(Offset(centerX, height * 0.2f), Offset(centerX, height * 3f), 300) }
        }
        rule.waitForIdle()
        assertFalse(closed)
    }

    @Test fun theWheelStillScrollsOnAQuickSecondFlick() {
        showPicker(minutes = 11 * 60)
        fun hour() = rule.onNodeWithContentDescription("Hour").fetchSemanticsNode().config[SemanticsProperties.StateDescription].toInt()
        rule.mainClock.autoAdvance = false
        // Slow drags of about two rows, so none of them flings; the second starts while the sheet settles.
        fun drag() = rule.onNodeWithContentDescription("Hour").performTouchInput { swipe(Offset(centerX, height * 0.3f), Offset(centerX, height * 0.75f), 600) }
        drag()
        rule.mainClock.advanceTimeBy(100)
        val first = hour()
        drag()
        rule.mainClock.advanceTimeBy(1500)
        assertTrue("the wheel didn't move the second time ($first, then ${hour()})", hour() < first)
        assertFalse(closed)
    }

    @Test fun pullingTheTitleDownCloses() {
        showPicker()
        rule.onNodeWithText("Reminder time").performTouchInput { swipe(center, center + Offset(0f, 900f), 200) }
        rule.waitForIdle()
        assertTrue(closed)
    }

    @Test fun quickFlicksInAListNeverCloseTheSheet() {
        rule.setContent {
            AsusualTheme {
                AsusualSheet(onDismissRequest = { closed = true }) {
                    SheetHeader("List")
                    Column(Modifier.testTag("list").weight(1f, fill = false).verticalScroll(rememberScrollState(3000))) {
                        repeat(80) { Text("Row $it", Modifier.fillMaxWidth().height(56.dp)) }
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        for (gap in 0L..480L step 48L) {
            rule.onNodeWithTag("list").performTouchInput { swipe(Offset(centerX, height * 0.8f), Offset(centerX, height * 0.4f), 500) }
            rule.mainClock.advanceTimeBy(gap)
            rule.onNodeWithTag("list").performTouchInput { swipe(Offset(centerX, height * 0.3f), Offset(centerX, height * 0.6f), 250) }
            rule.mainClock.advanceTimeBy(1500)
            assertEquals("closed after $gap ms", false, closed)
        }
    }
}
