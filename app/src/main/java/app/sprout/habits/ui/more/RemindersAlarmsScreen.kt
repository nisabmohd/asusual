package app.sprout.habits.ui.more

import app.sprout.habits.data.Feature
import app.sprout.habits.ui.theme.ItemGap
import app.sprout.habits.ui.theme.Space16
import app.sprout.habits.ui.theme.Space24
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.sprout.habits.R
import app.sprout.habits.data.Settings
import app.sprout.habits.data.SettingsRepository
import app.sprout.habits.notify.AlarmNeed
import app.sprout.habits.notify.Notifications
import app.sprout.habits.ui.alarm.AlarmSetupState
import app.sprout.habits.ui.alarm.CardRowPadding
import app.sprout.habits.ui.alarm.phoneRows
import app.sprout.habits.ui.alarm.SetupLinkRow
import app.sprout.habits.ui.alarm.permissionRows
import app.sprout.habits.ui.alarm.rememberAlarmSetup
import app.sprout.habits.ui.components.TimePickerSheet
import app.sprout.habits.ui.today.TodayViewModel
import kotlinx.coroutines.launch

/**
 * More → Reminders & alarms (more-reminders-alarms-screen.png), built like Backup & restore:
 * Reminders (Default reminder), Allow Asusual to (the switches with the real state), On this phone
 * (what some phone makers add) and Sound (Alarm sound, Vibrate, Notification sound ↗).
 * No status card: the switches show the state. With Alarms off in Features it is "Reminders", with
 * only what notifications need.
 */
@Composable
fun RemindersAlarmsScreen(settings: Settings, repository: SettingsRepository, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val state = rememberAlarmSetup()
    val alarms = Feature.ALARMS in settings.features
    var pickingSound by remember { mutableStateOf(false) }
    var pickingReminder by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        TopBar(stringResource(if (alarms) R.string.reminders_alarms else R.string.reminders_section), onBack)
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                .padding(start = Space16, end = Space16, top = Space16, bottom = Space24).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(ItemGap),
        ) {
            SectionLabel(stringResource(R.string.reminders_section), first = true)
            SettingsCard {
                SettingsRow(stringResource(R.string.default_reminder), stringResource(R.string.default_reminder_desc), onClick = { pickingReminder = true }) {
                    TrailingValue(TodayViewModel.formatTime(settings.defaultReminderMinutes))
                    Chevron()
                }
            }

            SectionLabel(stringResource(R.string.allow_asusual_to))
            SettingsGroup(*permissionRows(state, CardRowPadding, alarms = alarms).asCardRows())

            if (alarms) {
                SectionLabel(stringResource(R.string.on_this_phone), meta = stringResource(R.string.on_this_phone_meta))
                SettingsGroup(*phoneRows(state, CardRowPadding).asCardRows())
            }

            SectionLabel(stringResource(R.string.alarms_sound_section))
            SettingsGroup(
                if (alarms) {
                    {
                        SettingsRow(stringResource(R.string.alarm_sound), onClick = { pickingSound = true }) {
                            TrailingValue(alarmSoundName(settings.alarmSound))
                            Chevron()
                        }
                    }
                } else null,
                if (alarms) {
                    {
                        SwitchRow(stringResource(R.string.alarm_vibrate), stringResource(R.string.alarm_vibrate_desc), settings.alarmVibrate) { on ->
                            scope.launch { repository.setAlarmVibrate(on) }
                        }
                    }
                } else null,
                { SetupLinkRow(stringResource(R.string.notification_sound), stringResource(R.string.notification_sound_desc), CardRowPadding) { Notifications.openSettings(context) } },
            )
        }
    }

    if (pickingReminder) {
        TimePickerSheet(
            title = stringResource(R.string.default_reminder),
            initialMinutes = settings.defaultReminderMinutes,
            onApply = { minutes -> scope.launch { repository.setDefaultReminderMinutes(minutes) }; pickingReminder = false },
            onDismiss = { pickingReminder = false },
            line = stringResource(R.string.default_reminder_desc),
        )
    }
    if (pickingSound) {
        AlarmSoundSheet(
            current = settings.alarmSound,
            onPick = { sound -> scope.launch { repository.setAlarmSound(sound) } },
            onDismiss = { pickingSound = false },
        )
    }
}

private fun List<@Composable () -> Unit>.asCardRows(): Array<@Composable ColumnScope.() -> Unit> =
    map { row ->
        val card: @Composable ColumnScope.() -> Unit = { row() }
        card
    }.toTypedArray()

/**
 * The More row's line: "Notifications and alarms allowed", or what's wrong in plain words (shown
 * in the error colour), the most important first, the same order as the Reminder card warning.
 */
@Composable
fun remindersLine(state: AlarmSetupState, alarms: Boolean): String = stringResource(
    when (reminderProblem(state, alarms)) {
        null -> if (alarms) R.string.reminders_all_allowed else R.string.reminders_allowed
        AlarmNeed.NOTIFICATIONS -> R.string.reminders_off_notifications
        AlarmNeed.EXACT_ALARMS -> R.string.reminders_off_exact
        AlarmNeed.FULL_SCREEN -> R.string.reminders_off_full_screen
    },
)

/** The first thing not allowed. Without [alarms] only notifications count. */
fun reminderProblem(state: AlarmSetupState, alarms: Boolean): AlarmNeed? = state.missing.firstOrNull { alarms || it == AlarmNeed.NOTIFICATIONS }
