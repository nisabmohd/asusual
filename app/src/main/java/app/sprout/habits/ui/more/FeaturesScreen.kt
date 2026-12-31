package app.sprout.habits.ui.more

import android.icu.text.ListFormatter
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.sprout.habits.R
import app.sprout.habits.data.Feature
import app.sprout.habits.data.Habit
import app.sprout.habits.ui.components.PromptSheet
import app.sprout.habits.ui.theme.AsusualType
import app.sprout.habits.ui.theme.ItemGap
import app.sprout.habits.ui.theme.SectionHeaderInset
import app.sprout.habits.ui.theme.Space16
import app.sprout.habits.ui.theme.Space24
import app.sprout.habits.ui.theme.Space8
import java.util.Locale

/** A feature's question before it goes off while habits use it. */
private class TurnOff(@StringRes val title: Int, @PluralsRes val text: Int)

private fun turnOff(feature: Feature): TurnOff? = when (feature) {
    Feature.LIMITS -> TurnOff(R.string.features_off_limits, R.plurals.features_off_limits_text)
    Feature.ALARMS -> TurnOff(R.string.features_off_alarms, R.plurals.features_off_alarms_text)
    Feature.HEALTH -> TurnOff(R.string.features_off_health, R.plurals.features_off_health_text)
    Feature.GROUPS, Feature.NOTE_PROMPT, Feature.TIMER -> null
}

/**
 * More → Features (design 2026-12-31, 25): one switch for each part that isn't needed to just tick
 * things off. A switch counts at once and asks for no permission; that comes with the first use.
 * Turning one off that [habits] use asks first and names them. [driveLine] is null in builds
 * without Google Drive, [health] false where there is no Health Connect.
 */
@Composable
fun FeaturesScreen(
    on: Set<Feature>,
    habits: List<Habit>,
    health: Boolean,
    driveLine: String?,
    onChange: (Feature, Boolean) -> Unit,
    onOpenBackup: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var asking by rememberSaveable { mutableStateOf<Feature?>(null) }

    @Composable
    fun FeatureRow(feature: Feature, @StringRes title: Int, @StringRes line: Int) =
        SwitchRow(stringResource(title), stringResource(line), feature in on) { value ->
            if (!value && turnOff(feature) != null && habits.any(feature::usedBy)) asking = feature else onChange(feature, value)
        }

    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        TopBar(stringResource(R.string.features), onBack)
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                .padding(start = Space16, end = Space16, top = Space8, bottom = Space24).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(ItemGap),
        ) {
            Muted(stringResource(R.string.features_text))
            SectionLabel(stringResource(R.string.how_on_today))
            SettingsGroup(
                { FeatureRow(Feature.GROUPS, R.string.feature_groups, R.string.feature_groups_line) },
                { FeatureRow(Feature.NOTE_PROMPT, R.string.feature_note_prompt, R.string.feature_note_prompt_line) },
            )
            SectionLabel(stringResource(R.string.features_for_habits))
            SettingsGroup(
                { FeatureRow(Feature.LIMITS, R.string.feature_limits, R.string.feature_limits_line) },
                { FeatureRow(Feature.TIMER, R.string.timer, R.string.feature_timer_line) },
                { FeatureRow(Feature.ALARMS, R.string.alarms, R.string.feature_alarms_line) },
                if (health) { { FeatureRow(Feature.HEALTH, R.string.health_connect, R.string.feature_health_line) } } else null,
            )
            if (driveLine != null) {
                SectionLabel(stringResource(R.string.features_safe))
                SettingsCard { SettingsRow(stringResource(R.string.drive_connect_title), driveLine, onClick = onOpenBackup) { Chevron() } }
            }
            Muted(stringResource(R.string.features_footer))
        }
    }

    asking?.let { feature ->
        val sheet = turnOff(feature) ?: return@let
        val names = habits.filter(feature::usedBy).map { it.name }
        PromptSheet(
            title = stringResource(sheet.title),
            text = pluralStringResource(sheet.text, names.size, habitNames(names)),
            action = stringResource(R.string.turn_off),
            onAction = { asking = null; onChange(feature, false) },
            onDismiss = { asking = null },
        )
    }
}

@Composable
private fun Muted(text: String) =
    Text(text, style = AsusualType.supporting, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = SectionHeaderInset))

/** "Coffee", "Coffee and Phone time", or "Coffee, Phone time and 3 more". */
@Composable
private fun habitNames(names: List<String>): String =
    if (names.size <= 2) ListFormatter.getInstance(Locale.getDefault()).format(names)
    else (names.size - 2).let { pluralStringResource(R.plurals.names_and_more, it, names[0], names[1], it) }
