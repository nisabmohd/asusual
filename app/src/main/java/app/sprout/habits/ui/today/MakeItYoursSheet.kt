package app.sprout.habits.ui.today

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.sprout.habits.R
import app.sprout.habits.data.Feature
import app.sprout.habits.data.Habit
import app.sprout.habits.ui.alarm.SetupSwitchRow
import app.sprout.habits.ui.alarm.SheetRowPadding
import app.sprout.habits.ui.components.AsusualButton
import app.sprout.habits.ui.components.ButtonRole
import app.sprout.habits.ui.components.ChoiceSheet
import app.sprout.habits.ui.components.SheetActionGap
import app.sprout.habits.ui.components.SheetSidePadding
import app.sprout.habits.ui.components.sheetBottomPadding
import app.sprout.habits.ui.more.askBeforeTurningOff

/**
 * "Make it yours", from Today's "Want more?" card (design 2026-12-31, 25): the same six switches
 * as in More, together once as a shortcut. [health] is false where there is no Health Connect.
 */
@Composable
fun MakeItYoursSheet(on: Set<Feature>, habits: List<Habit>, health: Boolean, onChange: (Feature, Boolean) -> Unit, onDismiss: () -> Unit) {
    val change = askBeforeTurningOff(habits, onChange)

    @Composable
    fun ExtraRow(feature: Feature, @StringRes title: Int, @StringRes line: Int) =
        SetupSwitchRow(stringResource(title), stringResource(line), feature in on, SheetRowPadding) { change(feature, feature !in on) }

    ChoiceSheet(
        title = stringResource(R.string.make_it_yours),
        subtitle = stringResource(R.string.make_it_yours_text),
        onDismiss = onDismiss,
        footer = {
            AsusualButton(
                stringResource(R.string.action_done),
                ButtonRole.Primary,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().padding(horizontal = SheetSidePadding).padding(top = SheetActionGap).sheetBottomPadding(),
            )
        },
    ) {
        ExtraRow(Feature.GROUPS, R.string.feature_groups, R.string.feature_groups_line)
        ExtraRow(Feature.LIMITS, R.string.feature_limits, R.string.make_limits_line)
        ExtraRow(Feature.TIMER, R.string.timer, R.string.make_timer_line)
        ExtraRow(Feature.ALARMS, R.string.alarms, R.string.feature_alarms_line)
        if (health) ExtraRow(Feature.HEALTH, R.string.health_connect, R.string.feature_health_line)
        ExtraRow(Feature.NOTE_PROMPT, R.string.feature_note_prompt, R.string.make_note_line)
    }
}
