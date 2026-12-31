package app.sprout.habits.ui.more

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.sprout.habits.R
import app.sprout.habits.ui.components.SectionGapAbove
import app.sprout.habits.ui.components.SectionGapBelow
import app.sprout.habits.ui.components.SectionHeader
import app.sprout.habits.ui.components.TileRow
import app.sprout.habits.ui.theme.Space16
import app.sprout.habits.ui.theme.Space24

private class Tip(@DrawableRes val icon: Int, val title: String, val line: String)

/**
 * More → How to use Asusual: what each gesture does and where things are (design 2026-12-24, 13).
 * The rows are only read, so they don't look or act like buttons. [drive] is false
 * in builds without it, [health] while Health Connect is off in Features or not on the phone.
 */
@Composable
fun HowToScreen(drive: Boolean, health: Boolean, onBack: () -> Unit) {
    val backups = stringResource(R.string.path_two, stringResource(R.string.tab_more), stringResource(R.string.backups))
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
        TopBar(stringResource(R.string.how_to), onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Space16)) {
            Spacer(Modifier.height(Space16))
            TipGroup(
                stringResource(R.string.how_on_today),
                Tip(R.drawable.ic_arrow_right, stringResource(R.string.welcome_try_right), stringResource(R.string.outcome_done)),
                Tip(R.drawable.ic_arrow_back, stringResource(R.string.welcome_try_left), stringResource(R.string.welcome_try_left_desc)),
                Tip(R.drawable.ic_sym_task_alt, stringResource(R.string.welcome_try_tap), stringResource(R.string.how_tap_desc)),
                Tip(R.drawable.ic_cursor, stringResource(R.string.welcome_try_hold), stringResource(R.string.how_hold_desc)),
                Tip(R.drawable.ic_habit_pen, stringResource(R.string.welcome_try_note), stringResource(R.string.how_note_desc)),
            )
            Spacer(Modifier.height(SectionGapAbove))
            TipGroup(
                stringResource(R.string.tab_habits),
                Tip(R.drawable.ic_calendar, stringResource(R.string.how_past), stringResource(R.string.how_past_desc, stringResource(R.string.path_two, stringResource(R.string.tab_habits), stringResource(R.string.week)))),
                Tip(R.drawable.ic_bell_filled, stringResource(R.string.how_reminders), stringResource(R.string.how_reminders_desc, stringResource(R.string.add_time))),
                Tip(R.drawable.ic_pause, stringResource(R.string.how_break), stringResource(R.string.how_break_desc, stringResource(R.string.path_two, stringResource(R.string.edit_habit), stringResource(R.string.pause)))),
            )
            Spacer(Modifier.height(SectionGapAbove))
            TipGroup(
                stringResource(R.string.how_your_data),
                Tip(if (drive) R.drawable.ic_cloud else R.drawable.ic_smartphone, stringResource(R.string.how_back_up), stringResource(if (drive) R.string.how_back_up_desc else R.string.how_back_up_file_desc, backups)),
                if (health) Tip(R.drawable.ic_sym_favorite, stringResource(R.string.health_connect), stringResource(R.string.how_health_desc)) else null,
                Tip(R.drawable.ic_features, stringResource(R.string.how_features, stringResource(R.string.features)), stringResource(R.string.how_features_desc)),
            )
            Spacer(Modifier.height(Space24))
        }
    }
}

@Composable
private fun TipGroup(title: String, vararg tips: Tip?) {
    SectionHeader(title, Modifier.padding(bottom = SectionGapBelow))
    SettingsGroup(*tips.filterNotNull().map<Tip, @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit> { tip -> { TileRow(tip.icon, tip.title, tip.line) } }.toTypedArray())
}
