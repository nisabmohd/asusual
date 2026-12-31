package app.sprout.habits.ui.more

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.sprout.habits.R
import app.sprout.habits.data.Feature
import app.sprout.habits.data.Habit
import app.sprout.habits.data.Settings
import app.sprout.habits.ui.components.ChoiceRow
import app.sprout.habits.ui.components.ChoiceSheet
import app.sprout.habits.ui.theme.AsusualType
import app.sprout.habits.ui.theme.ItemGap
import app.sprout.habits.ui.theme.SectionHeaderInset
import app.sprout.habits.ui.theme.Space16
import app.sprout.habits.ui.theme.Space24
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/**
 * More → Habit options (design 2026-12-31, 25): the first day of the week, and the extras that
 * belong to habits, all off on a new install. A switch counts at once and asks for no permission;
 * that comes with the first use. [health] is false where there is no Health Connect.
 */
@Composable
fun HabitOptionsScreen(
    settings: Settings,
    habits: List<Habit>,
    health: Boolean,
    onWeekStart: (DayOfWeek) -> Unit,
    onChange: (Feature, Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var pickingWeekStart by remember { mutableStateOf(false) }
    val change = askBeforeTurningOff(habits, onChange)

    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        TopBar(stringResource(R.string.habit_options), onBack)
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                .padding(start = Space16, end = Space16, top = Space16, bottom = Space24).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(ItemGap),
        ) {
            SectionLabel(stringResource(R.string.week), first = true)
            SettingsCard {
                SettingsRow(stringResource(R.string.week_starts_on), onClick = { pickingWeekStart = true }) {
                    TrailingValue(settings.weekStart.getDisplayName(TextStyle.FULL, Locale.getDefault()))
                    Chevron()
                }
            }

            SectionLabel(stringResource(R.string.extras))
            SettingsGroup(
                { SwitchRow(stringResource(R.string.feature_groups), stringResource(R.string.feature_groups_line), Feature.GROUPS in settings.features) { change(Feature.GROUPS, it) } },
                { SwitchRow(stringResource(R.string.feature_limits), stringResource(R.string.feature_limits_line), Feature.LIMITS in settings.features) { change(Feature.LIMITS, it) } },
                { SwitchRow(stringResource(R.string.timer), stringResource(R.string.feature_timer_line), Feature.TIMER in settings.features) { change(Feature.TIMER, it) } },
                if (health) {
                    { SwitchRow(stringResource(R.string.health_connect), stringResource(R.string.feature_health_line), Feature.HEALTH in settings.features) { change(Feature.HEALTH, it) } }
                } else null,
            )
            Text(
                stringResource(R.string.features_footer),
                style = AsusualType.supporting,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = SectionHeaderInset),
            )
        }
    }

    if (pickingWeekStart) {
        ChoiceSheet(title = stringResource(R.string.week_starts_on), onDismiss = { pickingWeekStart = false }) {
            listOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY, DayOfWeek.SATURDAY).forEach { day ->
                ChoiceRow(day.getDisplayName(TextStyle.FULL, Locale.getDefault()), null, settings.weekStart == day) {
                    onWeekStart(day)
                    pickingWeekStart = false
                }
            }
        }
    }
}
