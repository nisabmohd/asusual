package app.sprout.habits

import android.content.Context
import app.sprout.habits.data.HabitRepository
import app.sprout.habits.data.SettingsRepository
import app.sprout.habits.data.backup.BackupManager
import app.sprout.habits.data.backup.DriveBackup
import app.sprout.habits.data.update.PlayUpdates
import app.sprout.habits.data.update.UpdateManager
import app.sprout.habits.notify.ReminderNotifier
import app.sprout.habits.notify.ReminderScheduler
import app.sprout.habits.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import app.sprout.habits.data.AsusualDatabase

/** Holds the app's long-lived objects. The only dependency "graph" in the app. */
class AppContainer(private val context: Context) {
    private val database by lazy { AsusualDatabase.create(context) }
    val repository by lazy { HabitRepository(database) }
    val settings by lazy { SettingsRepository(context) }
    val reminders by lazy { ReminderScheduler(context, repository) }
    val reminderNotifier by lazy { ReminderNotifier(context, repository) { alarmRinger.queue.value.isNotEmpty() } }
    val alarmRinger by lazy { app.sprout.habits.notify.AlarmRinger(context, repository, settings) }
    val notificationUndo by lazy { app.sprout.habits.notify.NotificationUndo(context) }
    val habitTimer by lazy { app.sprout.habits.notify.HabitTimer(context, repository, settings, notificationUndo) }
    val health by lazy { app.sprout.habits.data.HealthConnect(context, repository) }
    val widgets by lazy { WidgetUpdater(context, repository, settings) }
    val backup by lazy { BackupManager(repository, settings, onReplace = { habitTimer.stop() }) }
    val drive by lazy { DriveBackup(context, backup, settings) }
    val strings: Strings = ResourceStrings(context)
    val updates by lazy { UpdateManager(context, settings) }
    val playUpdates by lazy { PlayUpdates(context, settings) }

    /** Lives as long as the process, for work that isn't tied to a screen. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** The "… · Undo" message waiting for the next screen, and the changes that offer it. */
    val pendingUndo by lazy { app.sprout.habits.ui.components.PendingUndo(appScope) }
    val actions by lazy { app.sprout.habits.ui.UndoableActions(repository, settings, strings, pendingUndo, appScope) }
}
