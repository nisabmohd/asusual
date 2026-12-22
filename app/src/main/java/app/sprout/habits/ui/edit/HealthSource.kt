package app.sprout.habits.ui.edit

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.sprout.habits.R
import app.sprout.habits.data.HealthConnect
import app.sprout.habits.data.HealthSource
import app.sprout.habits.notify.SystemPages
import app.sprout.habits.ui.components.AsusualButton
import app.sprout.habits.ui.components.ButtonRole
import app.sprout.habits.ui.components.ChoiceRow
import app.sprout.habits.ui.components.ChoiceSheet
import app.sprout.habits.ui.components.HabitTile
import app.sprout.habits.ui.components.SheetActionGap
import app.sprout.habits.ui.components.SheetSidePadding
import app.sprout.habits.ui.components.TitleLineGap
import app.sprout.habits.ui.components.sheetBottomPadding
import app.sprout.habits.ui.components.tick
import app.sprout.habits.ui.components.toggle
import app.sprout.habits.ui.theme.AsusualType
import app.sprout.habits.ui.theme.CardShape
import app.sprout.habits.ui.theme.IconSizeSmall
import app.sprout.habits.ui.theme.RowPadding
import app.sprout.habits.ui.theme.TileTextGap

/** Asks Android for what [HealthSource]s need, or opens Health Connect's page for Asusual once it no longer asks. */
@Composable
internal fun rememberHealthAsk(health: HealthConnect): (List<HealthSource>) -> Unit {
    val context = LocalContext.current
    var askedAt by remember { mutableLongStateOf(0L) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        // After two refusals Android answers "no" at once, without asking.
        if (result.values.none { it } && System.currentTimeMillis() - askedAt < 500) SystemPages.health(context)
    }
    return { sources ->
        val permissions = sources.filter { !health.isAllowed(it) }.mapNotNull { HealthConnect.permission(it) }
        if (permissions.isNotEmpty()) {
            askedAt = System.currentTimeMillis()
            launcher.launch(permissions.toTypedArray())
        }
    }
}

@Composable
private fun sourceName(source: HealthSource) = stringResource(
    when (source) {
        HealthSource.STEPS -> R.string.health_steps
        HealthSource.SLEEP -> R.string.health_sleep
        HealthSource.EXERCISE -> R.string.health_exercise
        HealthSource.NONE -> R.string.health_off
    },
)

/**
 * New habit's "Fill in from Health Connect" (design 2026-12-24, 09): what it reads and a switch, or,
 * while Android hasn't allowed that, "Allow steps in Health Connect" and ↗. Tapping it opens the sheet.
 */
@Composable
fun HealthRow(source: HealthSource, health: HealthConnect, onOpen: () -> Unit, onChange: (HealthSource) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val ask = rememberHealthAsk(health)
    // Read again when coming back from Android's question or Health Connect.
    var resumes by remember { mutableLongStateOf(0L) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumes++ }
    val allowed = remember(source, resumes) { health.isAllowed(source) }
    Row(
        Modifier.fillMaxWidth().clip(CardShape).background(colors.surfaceContainerLowest).clickable(role = Role.Button, onClick = onOpen).padding(RowPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TileTextGap),
    ) {
        HabitTile(R.drawable.ic_sym_favorite, colors.surfaceContainerHigh, colors.onSurface)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TitleLineGap)) {
            Text(stringResource(R.string.health_fill), style = AsusualType.cardTitle, color = colors.onSurface)
            Text(
                when {
                    source == HealthSource.NONE -> stringResource(R.string.health_off)
                    allowed -> stringResource(R.string.health_reads_only, sourceName(source))
                    else -> allowLine(source)
                },
                style = AsusualType.supporting,
                color = if (allowed) colors.onSurfaceVariant else colors.error,
            )
        }
        if (allowed) {
            Switch(
                checked = source != HealthSource.NONE,
                onCheckedChange = { on ->
                    haptics.toggle(on)
                    // Which one is a choice, so turning it on opens the sheet.
                    if (on) onOpen() else onChange(HealthSource.NONE)
                },
            )
        } else {
            IconButton(onClick = { ask(listOf(source)) }) {
                Icon(painterResource(R.drawable.ic_open_external), contentDescription = allowLine(source), tint = colors.onSurface, modifier = Modifier.size(IconSizeSmall))
            }
        }
    }
}

@Composable
private fun allowLine(source: HealthSource) = stringResource(
    when (source) {
        HealthSource.SLEEP -> R.string.health_allow_sleep
        HealthSource.EXERCISE -> R.string.health_allow_exercise
        else -> R.string.health_allow_steps
    },
)

/** What to read: Steps, Sleep, Exercise or Off. Done asks Android for the one that was picked. */
@Composable
fun HealthSheet(source: HealthSource, health: HealthConnect, onPick: (HealthSource) -> Unit, onDismiss: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val ask = rememberHealthAsk(health)
    // Opened from the switch, the sheet starts on Steps.
    var picked by remember { mutableStateOf(if (source == HealthSource.NONE) HealthSource.STEPS else source) }
    ChoiceSheet(
        title = stringResource(R.string.health_fill),
        subtitle = stringResource(R.string.health_sub),
        onDismiss = onDismiss,
        footer = {
            AsusualButton(
                stringResource(R.string.action_done),
                ButtonRole.Primary,
                onClick = { onPick(picked); ask(listOf(picked)); onDismiss() },
                modifier = Modifier.fillMaxWidth().padding(horizontal = SheetSidePadding).padding(top = SheetActionGap).sheetBottomPadding(),
            )
        },
    ) {
        listOf(
            HealthSource.STEPS to R.string.health_steps_desc,
            HealthSource.SLEEP to R.string.health_sleep_desc,
            HealthSource.EXERCISE to R.string.health_exercise_desc,
            HealthSource.NONE to R.string.health_off_desc,
        ).forEach { (value, line) ->
            ChoiceRow(sourceName(value), stringResource(line), selected = picked == value) { haptics.tick(); picked = value }
        }
    }
}
