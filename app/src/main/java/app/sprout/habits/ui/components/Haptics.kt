package app.sprout.habits.ui.components

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/*
 * The app's haptics, so the same kind of action always feels the same:
 * - toggle: something turns on or off (a switch, a day circle, a checkbox, tapping a habit's circle).
 * - tick: one choice in a row is picked (chips, segmented buttons, swatches), or − / + steps once.
 * - stepTick: each step a slider passes, lighter than tick because it repeats quickly.
 * - threshold: a swipe has gone far enough to count; letting go now logs it (once, going out).
 * - confirm: a change is saved (swipe released past the threshold, Save in a sheet).
 * Long-press keeps HapticFeedbackType.LongPress.
 *
 * Only the effects every phone has had since Android 8 (a click, a tick, the text handle's light tick,
 * 8.1). Compose passes a type straight to the phone with no fallback, and the ones named after these
 * actions (ToggleOn, SegmentTick, GestureThresholdActivate: Android 14; Confirm: 11) do nothing on
 * older versions and are up to the phone's maker on newer ones.
 */

fun HapticFeedback.toggle(on: Boolean) =
    performHapticFeedback(if (on) HapticFeedbackType.VirtualKey else HapticFeedbackType.ContextClick)

fun HapticFeedback.tick() = performHapticFeedback(HapticFeedbackType.ContextClick)

fun HapticFeedback.stepTick() = performHapticFeedback(HapticFeedbackType.TextHandleMove)

fun HapticFeedback.threshold() = performHapticFeedback(HapticFeedbackType.ContextClick)

fun HapticFeedback.confirm() = performHapticFeedback(HapticFeedbackType.VirtualKey)
