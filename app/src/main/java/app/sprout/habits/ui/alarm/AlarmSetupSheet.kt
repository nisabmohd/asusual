package app.sprout.habits.ui.alarm

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import app.sprout.habits.ui.components.ButtonPair
import app.sprout.habits.ui.theme.Space16
import app.sprout.habits.ui.theme.Space4
import app.sprout.habits.ui.theme.IconSizeSmall
import app.sprout.habits.ui.theme.RowMinHeight
import app.sprout.habits.ui.theme.Space12
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.sprout.habits.R
import app.sprout.habits.notify.AlarmNeed
import app.sprout.habits.notify.AlarmSetup
import app.sprout.habits.notify.Notifications
import app.sprout.habits.notify.SystemPages
import app.sprout.habits.ui.components.ButtonRole
import app.sprout.habits.ui.components.ChoiceSheet
import app.sprout.habits.ui.components.SheetActionGap
import app.sprout.habits.ui.components.SheetSidePadding
import app.sprout.habits.ui.components.SheetTitleInset
import app.sprout.habits.ui.components.AsusualButton
import app.sprout.habits.ui.components.sheetBottomPadding
import app.sprout.habits.ui.components.toggle
import app.sprout.habits.ui.components.TitleLineGap
import app.sprout.habits.ui.theme.AsusualType

/**
 * What alarms need on this phone, re-read whenever the app comes back to the front (the user may
 * have just allowed something in Android's settings).
 */
@Immutable
class AlarmSetupState(
    /** The rows this phone shows, most important first. */
    val needs: List<AlarmNeed>,
    /** Of [needs], the ones not allowed: "N things to allow", the Reminder card warning. */
    val missing: List<AlarmNeed>,
    /** The optional Show over other apps; never counted in [missing]. */
    val showOverApps: Boolean,
    /** Notifications are on but don't pop up as banners (some phones set new apps that way). */
    val bannersOff: Boolean,
    val open: (AlarmNeed) -> Unit,
    val openShowOverApps: () -> Unit,
    val openPhoneSettings: () -> Unit,
    val openBattery: () -> Unit,
) {
    val allSet: Boolean get() = missing.isEmpty()
}

@Composable
fun rememberAlarmSetup(): AlarmSetupState {
    val context = LocalContext.current
    var needs by remember { mutableStateOf(AlarmSetup.needs(context)) }
    var missing by remember { mutableStateOf(AlarmSetup.missing(context)) }
    var overApps by remember { mutableStateOf(AlarmSetup.canShowOverApps(context)) }
    var bannersOff by remember { mutableStateOf(Notifications.canPost(context) && !Notifications.canPopUp(context)) }
    fun refresh() {
        needs = AlarmSetup.needs(context)
        missing = AlarmSetup.missing(context)
        overApps = AlarmSetup.canShowOverApps(context)
        bannersOff = Notifications.canPost(context) && !Notifications.canPopUp(context)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh() }
    var askedAt by remember { mutableLongStateOf(0L) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refresh()
        // Android answers "no" at once, without asking, once the user said no twice: go to settings.
        if (!granted && SystemClock.elapsedRealtime() - askedAt < 500) Notifications.openSettings(context)
    }
    return AlarmSetupState(
        needs = needs,
        missing = missing,
        showOverApps = overApps,
        bannersOff = bannersOff,
        open = { need ->
            val askable = need == AlarmNeed.NOTIFICATIONS && Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (askable) {
                askedAt = SystemClock.elapsedRealtime()
                ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                AlarmSetup.open(context, need)
            }
        },
        openShowOverApps = { AlarmSetup.openShowOverApps(context) },
        openPhoneSettings = { AlarmSetup.openAppDetails(context) },
        openBattery = { SystemPages.battery(context) },
    )
}

@Composable
fun alarmNeedTitle(need: AlarmNeed): String = stringResource(
    when (need) {
        AlarmNeed.NOTIFICATIONS -> R.string.alarm_need_notifications
        AlarmNeed.EXACT_ALARMS -> R.string.alarm_need_exact
        AlarmNeed.FULL_SCREEN -> R.string.alarm_need_full_screen
    },
)

/** Row padding in a sheet: full width, the text at the title inset, like `ChoiceRow`. */
private val SheetRowPadding = PaddingValues(horizontal = SheetTitleInset, vertical = 6.dp)

/** Row padding inside a grouped card (Reminders & alarms), like `SettingsRow`. */
val CardRowPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)

/**
 * A permission row: one line saying what the person gets, and the app's switch showing whether
 * Android allows it. Tapping it (switch included) opens that settings page; the switch follows the
 * real state when the user comes back, as an app can't turn a permission off itself.
 */
@Composable
fun SetupSwitchRow(title: String, text: String?, allowed: Boolean, padding: PaddingValues, onOpen: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = RowMinHeight)
            .toggleable(value = allowed, role = Role.Switch) { haptics.toggle(it); onOpen() }
            .padding(padding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowText(title, text, Modifier.weight(1f))
        Switch(checked = allowed, onCheckedChange = null)
    }
}

/** A row that opens a page outside Asusual: no switch, a muted ↗. */
@Composable
fun SetupLinkRow(title: String, text: String?, padding: PaddingValues, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = RowMinHeight).clickable(onClick = onOpen).padding(padding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowText(title, text, Modifier.weight(1f))
        Icon(
            painterResource(R.drawable.ic_open_external),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(IconSizeSmall),
        )
    }
}

@Composable
private fun RowText(title: String, text: String?, modifier: Modifier) {
    Column(modifier.padding(end = Space12), verticalArrangement = Arrangement.spacedBy(TitleLineGap)) {
        Text(title, style = AsusualType.cardTitle, color = MaterialTheme.colorScheme.onSurface)
        text?.let { Text(it, style = AsusualType.supporting, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** What a row is for, under its title ([short] in the sheet). Notifications that don't pop up ask for banners instead. */
@Composable
private fun alarmNeedLine(need: AlarmNeed, state: AlarmSetupState, short: Boolean): String = stringResource(
    when (need) {
        AlarmNeed.NOTIFICATIONS -> when {
            state.bannersOff && need !in state.missing -> R.string.alarm_need_notifications_banners_off
            short -> R.string.alarm_need_notifications_short
            else -> R.string.alarm_need_notifications_desc
        }
        AlarmNeed.EXACT_ALARMS -> if (short) R.string.alarm_need_exact_short else R.string.alarm_need_exact_desc
        AlarmNeed.FULL_SCREEN -> if (short) R.string.alarm_need_full_screen_short else R.string.alarm_need_full_screen_desc
    },
)

/** The permission rows of [state], each its own composable so a screen can group them. Without [alarms], only notifications. */
fun permissionRows(
    state: AlarmSetupState,
    padding: PaddingValues,
    short: Boolean = false,
    alarms: Boolean = true,
    open: (AlarmNeed) -> Unit = state.open,
): List<@Composable () -> Unit> =
    state.needs.filter { alarms || it == AlarmNeed.NOTIFICATIONS }.map { need ->
        @Composable { SetupSwitchRow(alarmNeedTitle(need), alarmNeedLine(need, state, short), need !in state.missing, padding) { open(need) } }
    }

/**
 * "On this phone": what some phone makers add on top of Android, the same rows on every phone. Show
 * over other apps is a switch (Android reports it; optional, never counted); Lock screen & pop-ups
 * and Battery open Asusual's page in settings, as Android can't tell if they're on.
 */
fun phoneRows(state: AlarmSetupState, padding: PaddingValues, short: Boolean = false): List<@Composable () -> Unit> = listOf(
    @Composable { SetupSwitchRow(stringResource(R.string.alarm_overlay), stringResource(R.string.alarm_overlay_desc), state.showOverApps, padding, state.openShowOverApps) },
    @Composable { SetupLinkRow(stringResource(R.string.alarm_lock_screen), stringResource(R.string.alarm_lock_screen_desc), padding, state.openPhoneSettings) },
    @Composable { SetupLinkRow(stringResource(R.string.alarm_battery), stringResource(if (short) R.string.alarm_battery_short else R.string.alarm_battery_desc), padding, state.openBattery) },
)

/**
 * Set up alarms (design 2026-12-24, 11): the switches, On this phone, then **Use a notification |
 * Allow** while something an alarm needs is off, or only **Done**. Allow goes through what is
 * missing, one after the other, as long as each is allowed. [onUseNotification] null (not opened
 * from a reminder): Not now in its place.
 */
@Composable
fun AlarmSetupSheet(onDismiss: () -> Unit, onUseNotification: (() -> Unit)? = null) {
    val state = rememberAlarmSetup()
    var asking by rememberSaveable { mutableStateOf<AlarmNeed?>(null) }
    fun allow(need: AlarmNeed?) {
        asking = need
        if (need != null) state.open(need)
    }
    // Back with the last one allowed: on to the next. Not allowed: stop there, nobody is nagged.
    LaunchedEffect(state.missing) {
        if (asking != null && asking !in state.missing) allow(state.missing.firstOrNull())
    }
    ChoiceSheet(
        title = stringResource(R.string.set_up_alarms),
        subtitle = stringResource(R.string.alarm_setup_text),
        onDismiss = onDismiss,
        footer = {
            val place = Modifier.fillMaxWidth().padding(horizontal = SheetSidePadding).padding(top = SheetActionGap).sheetBottomPadding()
            if (!state.allSet) {
                ButtonPair(
                    stringResource(if (onUseNotification != null) R.string.alarm_use_notification else R.string.not_now),
                    onUseNotification ?: onDismiss,
                    stringResource(R.string.allow),
                    { allow(state.missing.first()) },
                    place,
                )
            } else {
                AsusualButton(stringResource(R.string.action_done), ButtonRole.Primary, onClick = onDismiss, modifier = place)
            }
        },
    ) {
        // A row's own switch is for that row only: it ends a walk through all of them.
        permissionRows(state, SheetRowPadding, short = true) { need -> asking = null; state.open(need) }.forEach { it() }
        Row(Modifier.fillMaxWidth().padding(horizontal = SheetTitleInset).padding(top = Space16, bottom = Space4), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.on_this_phone), style = AsusualType.label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f).padding(end = Space12))
            Text(stringResource(R.string.on_this_phone_meta), style = AsusualType.supporting, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        phoneRows(state, SheetRowPadding, short = true).forEach { it() }
    }
}
