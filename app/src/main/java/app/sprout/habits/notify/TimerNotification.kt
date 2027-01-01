package app.sprout.habits.notify

import app.sprout.habits.data.HabitIcon
import app.sprout.habits.widget.WidgetBitmaps
import app.sprout.habits.ui.components.HabitTileSize
import app.sprout.habits.ui.components.HabitTileIconSize
import app.sprout.habits.ui.components.HabitTileCorner
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Build
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.sprout.habits.MainActivity
import app.sprout.habits.R
import app.sprout.habits.data.Habit
import app.sprout.habits.domain.measure
import app.sprout.habits.ui.theme.habitColors

/** The one quiet notification of a running timer: "Asusual · Workout", 12:34, "of 45 min", a bar and Stop. */
object TimerNotification {
    private const val ID = 0x30000000

    fun isShowing(context: Context): Boolean =
        context.getSystemService(NotificationManager::class.java).activeNotifications.any { it.id == ID }

    @SuppressLint("MissingPermission") // checked by canPost()
    fun show(context: Context, habit: Habit, timer: RunningTimer) {
        if (!Notifications.canPost(context)) return
        val elapsed = timer.elapsed(System.currentTimeMillis())
        val target = habit.millisFor(habit.target)
        val views = RemoteViews(context.packageName, R.layout.notification_timer).apply {
            setChronometer(R.id.time, SystemClock.elapsedRealtime() - elapsed, null, true)
            setTextViewText(R.id.line, context.getString(R.string.timer_of, habit.measure(habit.target)))
            setProgressBar(R.id.bar, 1000, if (target > 0) (elapsed * 1000 / target).coerceIn(0, 1000).toInt() else 0, false)
            // In the habit's colour, like the alarm card (Android 12+: night-aware colours).
            if (Build.VERSION.SDK_INT >= 31) {
                val hue = habit.colorHue.toFloat()
                setColorStateList(
                    R.id.bar, "setProgressTintList",
                    ColorStateList.valueOf(habitColors(hue, dark = false).solid.toArgb()), ColorStateList.valueOf(habitColors(hue, dark = true).solid.toArgb()),
                )
            }
        }
        val open = PendingIntent.getActivity(
            context,
            ID,
            Intent(context, MainActivity::class.java)
                .setAction(MainActivity.ACTION_OPEN_HABIT)
                .putExtra(MainActivity.EXTRA_HABIT_ID, habit.id)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = ReminderActions.pendingAction(context, ReminderActions.ACTION_STOP_TIMER, habit.id)
        val notification = NotificationCompat.Builder(context, Notifications.CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_notification)
            .setSubText(habit.name)
            .setContentTitle(habit.name)
            .setContentText(context.getString(R.string.timer_of, habit.measure(habit.target)))
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(views)
            .setCustomBigContentView(views)
            .setLargeIcon(
                WidgetBitmaps(context).tile(
                    HabitIcon.fromKey(habit.icon).drawable, habit.colorHue.toFloat(), HabitTileSize.value, HabitTileIconSize.value, HabitTileCorner.value,
                ),
            )
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setShowWhen(false)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(NotificationCompat.Action.Builder(0, context.getString(R.string.timer_stop), stop).build())
            .build()
        NotificationManagerCompat.from(context).notify(ID, notification)
    }

    fun cancel(context: Context) = NotificationManagerCompat.from(context).cancel(ID)
}
