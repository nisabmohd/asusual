package app.sprout.habits.ui.today

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.sprout.habits.R
import app.sprout.habits.data.HealthSource
import app.sprout.habits.data.Settings
import app.sprout.habits.data.backup.DriveBackup
import app.sprout.habits.data.HealthConnect
import app.sprout.habits.ui.alarm.AlarmSetupSheet
import app.sprout.habits.ui.alarm.rememberAlarmSetup
import app.sprout.habits.ui.components.AsusualButton
import app.sprout.habits.ui.components.AsusualSheet
import app.sprout.habits.ui.components.ButtonRole
import app.sprout.habits.ui.components.SheetActionGap
import app.sprout.habits.ui.components.SheetHeader
import app.sprout.habits.ui.components.SheetSidePadding
import app.sprout.habits.ui.components.SheetTitleInset
import app.sprout.habits.ui.components.TileRow
import app.sprout.habits.ui.components.TitleLineGap
import app.sprout.habits.ui.components.sheetBottomPadding
import app.sprout.habits.ui.edit.rememberHealthAsk
import app.sprout.habits.ui.more.rememberDriveConnect
import app.sprout.habits.ui.theme.AsusualType
import app.sprout.habits.ui.theme.BorderThick
import app.sprout.habits.ui.theme.CardContentGap
import app.sprout.habits.ui.theme.CardPadding
import app.sprout.habits.ui.theme.CardShape
import app.sprout.habits.ui.theme.ExtraIconOverlap
import app.sprout.habits.ui.theme.ExtraIconSize
import app.sprout.habits.ui.theme.IconSizeChip
import app.sprout.habits.ui.theme.IconSizeTiny
import app.sprout.habits.ui.theme.ItemGap
import app.sprout.habits.ui.theme.SmallButtonHeight
import app.sprout.habits.ui.theme.Space16
import app.sprout.habits.ui.theme.Space8
import app.sprout.habits.ui.theme.TouchTarget
import app.sprout.habits.ui.theme.inkOnContainerTile

/** What the extras card and sheet need; Drive and Health Connect are each left out where they don't exist. */
class Extras(
    val drive: DriveBackup,
    val health: HealthConnect,
    val driveConnected: Boolean,
    /** Google Drive was just connected: the first backup, with this token. */
    val onDriveConnected: (token: String) -> Unit,
    /** Answered, one way or the other: the card stays away for good. */
    val onHide: () -> Unit,
)

/** Today's card is for the first days only; everything on it is also in More. */
private const val EXTRAS_DAYS = 7L

internal fun showsExtras(settings: Settings, now: Long): Boolean =
    !settings.extrasCardHidden && settings.firstOpenAt != null && now - settings.firstOpenAt < EXTRAS_DAYS * 24 * 60 * 60 * 1000

/** "Back up, steps and alarms", naming only what this build and phone have. */
@Composable
private fun extrasTitle(extras: Extras) = stringResource(
    when {
        !extras.drive.enabled -> if (extras.health.available) R.string.extras_title_steps else R.string.extras_alarms
        !extras.health.available -> R.string.extras_title_backup
        else -> R.string.extras_title
    },
)

/**
 * One quiet offer under the score card in the first days (design 2026-12-24, 13): primaryContainer
 * like every info row, so it doesn't look like a habit. "Not now" hides it for good; so does
 * closing the sheet that "Set up" opens.
 */
@Composable
fun ExtrasCard(extras: Extras) {
    val colors = MaterialTheme.colorScheme
    val ink = colors.onPrimaryContainer
    var open by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().background(colors.primaryContainer, CardShape).padding(CardPadding)) {
        Row(horizontalArrangement = Arrangement.spacedBy(-ExtraIconOverlap)) {
            if (extras.drive.enabled) ExtraIcon(R.drawable.ic_cloud)
            if (extras.health.available) ExtraIcon(R.drawable.ic_sym_favorite)
            ExtraIcon(R.drawable.ic_sym_alarm)
        }
        Column(Modifier.padding(top = CardContentGap), verticalArrangement = Arrangement.spacedBy(TitleLineGap)) {
            Text(extrasTitle(extras), style = AsusualType.cardTitle, color = ink)
            Text(stringResource(R.string.extras_line), style = AsusualType.supporting, color = ink)
        }
        Row(Modifier.fillMaxWidth().padding(top = Space8), horizontalArrangement = Arrangement.End) {
            CardAction(stringResource(R.string.extras_not_now), Color.Transparent, ink, extras.onHide)
            CardAction(stringResource(R.string.extras_set_up), colors.surfaceContainerLowest, colors.inkOnContainerTile) { open = true }
        }
    }
    if (open) ExtrasSheet(extras, onDismiss = { open = false; extras.onHide() })
}

@Composable
private fun ExtraIcon(@DrawableRes icon: Int) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(ExtraIconSize).background(colors.primaryContainer, CircleShape).padding(BorderThick).background(colors.surfaceContainerLowest, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = colors.inkOnContainerTile, modifier = Modifier.size(IconSizeChip))
    }
}

/** A 40 dp pill in a 48 dp touch area. */
@Composable
private fun CardAction(label: String, container: Color, ink: Color, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = TouchTarget).clip(CircleShape).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.height(SmallButtonHeight).background(container, CircleShape).padding(horizontal = Space16), contentAlignment = Alignment.Center) {
            Text(label, style = AsusualType.label, color = ink, maxLines = 1)
        }
    }
}

/** A row of the sheet: its text at the title's inset, like `ChoiceRow`. */
private val ExtraRowPadding = PaddingValues(horizontal = SheetTitleInset, vertical = Space8)

/** What can be turned on, each with one button; nothing here is needed. */
@Composable
private fun ExtrasSheet(extras: Extras, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    // Something went wrong connecting (offline, refused): said here, as the sheet covers a snackbar.
    var problem by remember { mutableStateOf<String?>(null) }
    var driveOn by rememberSaveable { mutableStateOf(false) }
    val drive = rememberDriveConnect(extras.drive, onConnected = { driveOn = true; extras.onDriveConnected(it) }, onMessage = { problem = it })
    val ask = rememberHealthAsk(extras.health)
    // Read again when coming back from Android's question.
    var resumes by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumes++ }
    val healthOn = remember(resumes) { HealthSource.entries.any { it != HealthSource.NONE && extras.health.isAllowed(it) } }
    val alarms = rememberAlarmSetup()
    var settingUpAlarms by rememberSaveable { mutableStateOf(false) }
    AsusualSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).sheetBottomPadding()) {
            SheetHeader(extrasTitle(extras), stringResource(R.string.extras_sheet_text))
            if (extras.drive.enabled) {
                val name = stringResource(R.string.google_drive)
                TileRow(R.drawable.ic_cloud, name, stringResource(R.string.welcome_apps_drive), padding = ExtraRowPadding) {
                    ConnectPill(name, stringResource(R.string.action_connect), driveOn || extras.driveConnected, stringResource(R.string.connected), drive.busy) { problem = null; drive.connect() }
                }
            }
            if (extras.health.available) {
                val name = stringResource(R.string.health_connect)
                TileRow(R.drawable.ic_sym_favorite, name, stringResource(R.string.welcome_apps_health), padding = ExtraRowPadding) {
                    ConnectPill(name, stringResource(R.string.action_connect), healthOn, stringResource(R.string.connected)) { ask(listOf(HealthSource.STEPS, HealthSource.SLEEP)) }
                }
            }
            val name = stringResource(R.string.extras_alarms)
            TileRow(R.drawable.ic_sym_alarm, name, stringResource(R.string.extras_alarms_line), padding = ExtraRowPadding) {
                ConnectPill(name, stringResource(R.string.extras_set_up), alarms.allSet, stringResource(R.string.extras_all_set)) { settingUpAlarms = true }
            }
            Text(
                problem ?: stringResource(R.string.extras_later),
                style = AsusualType.supporting,
                color = if (problem != null) colors.error else colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = SheetTitleInset, vertical = Space8),
            )
            AsusualButton(stringResource(R.string.action_done), ButtonRole.Primary, onDismiss, Modifier.fillMaxWidth().padding(horizontal = SheetSidePadding).padding(top = SheetActionGap))
        }
    }
    if (settingUpAlarms) AlarmSetupSheet(onDismiss = { settingUpAlarms = false })
}

/** [label] as a 40 dp pill; once it is [on], [onLabel] with a check, and no longer a button. */
@Composable
private fun ConnectPill(app: String, label: String, on: Boolean, onLabel: String, busy: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shown = if (on) onLabel else label
    Box(
        Modifier
            .then(if (on) Modifier else Modifier.clip(CircleShape).clickable(enabled = !busy, role = Role.Button, onClick = onClick))
            .heightIn(min = TouchTarget)
            .semantics(mergeDescendants = true) { contentDescription = "$app, $shown" },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.height(SmallButtonHeight).background(colors.secondaryContainer, CircleShape).padding(horizontal = Space16),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ItemGap),
        ) {
            if (on) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = colors.onSecondaryContainer, modifier = Modifier.size(IconSizeTiny))
            if (busy) CircularProgressIndicator(Modifier.size(IconSizeTiny), strokeWidth = BorderThick, color = colors.onSecondaryContainer)
            Text(shown, style = AsusualType.label, color = colors.onSecondaryContainer, maxLines = 1)
        }
    }
}
