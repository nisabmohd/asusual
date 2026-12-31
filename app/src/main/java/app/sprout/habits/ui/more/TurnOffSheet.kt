package app.sprout.habits.ui.more

import android.icu.text.ListFormatter
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.sprout.habits.R
import app.sprout.habits.data.Feature
import app.sprout.habits.data.Habit
import app.sprout.habits.ui.components.PromptSheet
import java.util.Locale

/** An extra's question before it goes off while habits use it. */
private class TurnOff(@StringRes val title: Int, @PluralsRes val text: Int)

private fun turnOff(feature: Feature): TurnOff? = when (feature) {
    Feature.LIMITS -> TurnOff(R.string.features_off_limits, R.plurals.features_off_limits_text)
    Feature.ALARMS -> TurnOff(R.string.features_off_alarms, R.plurals.features_off_alarms_text)
    Feature.HEALTH -> TurnOff(R.string.features_off_health, R.plurals.features_off_health_text)
    Feature.GROUPS, Feature.NOTE_PROMPT, Feature.TIMER -> null
}

/**
 * What every switch of an extra calls, wherever it is: turning one off that [habits] use shows a
 * sheet that names them first; anything else goes straight to [onChange].
 */
@Composable
fun askBeforeTurningOff(habits: List<Habit>, onChange: (Feature, Boolean) -> Unit): (Feature, Boolean) -> Unit {
    var asking by rememberSaveable { mutableStateOf<Feature?>(null) }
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
    return { feature, on ->
        if (!on && turnOff(feature) != null && habits.any(feature::usedBy)) asking = feature else onChange(feature, on)
    }
}

/** "Coffee", "Coffee and Phone time", or "Coffee, Phone time and 3 more". */
@Composable
private fun habitNames(names: List<String>): String =
    if (names.size <= 2) ListFormatter.getInstance(Locale.getDefault()).format(names)
    else (names.size - 2).let { pluralStringResource(R.plurals.names_and_more, it, names[0], names[1], it) }
