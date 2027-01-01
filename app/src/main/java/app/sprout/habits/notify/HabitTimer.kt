package app.sprout.habits.notify

import java.time.LocalDate
import java.time.ZoneId
import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.core.content.edit
import app.sprout.habits.data.Entry
import app.sprout.habits.data.Habit
import app.sprout.habits.data.HabitRepository
import app.sprout.habits.data.SettingsRepository
import app.sprout.habits.domain.amountEntry
import app.sprout.habits.domain.minutesPerUnit
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** A timer that is running: it carries on from [baseMillis], the time already logged that day. */
data class RunningTimer(val habitId: Long, val day: Long, val baseMillis: Long, val startedAt: Long) {
    fun elapsed(now: Long): Long = baseMillis + (now - startedAt).coerceAtLeast(0)

    /** Midnight after [day]: the timer stops there, and its time belongs to the day it started. */
    fun endsAt(zone: ZoneId = ZoneId.systemDefault()): Long = LocalDate.ofEpochDay(day + 1).atStartOfDay(zone).toInstant().toEpochMilli()
}

/** "12:34", or "1:02:34" from an hour on. */
fun clockText(millis: Long): String {
    val s = millis / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

/** [millis] in a unit of [minutesPerUnit]: whole minutes, or hours to two decimals. */
fun timedAmount(millis: Long, minutesPerUnit: Double): Double {
    val minutes = (millis / 60_000.0).roundToInt().toDouble()
    return if (minutesPerUnit == 1.0) minutes else Math.round(minutes / minutesPerUnit * 100) / 100.0
}

/** An amount in the habit's unit as milliseconds. */
fun Habit.millisFor(amount: Double): Long = (amount * (minutesPerUnit() ?: 1.0) * 60_000).toLong()

/**
 * The timer for duration habits; one runs at a time. Only the start is stored, so it keeps the
 * right time with the app closed or the phone restarted, without a service. Its notification
 * counts by itself; the bar on it moves while the app's process is alive.
 */
class HabitTimer(
    private val context: Context,
    private val repository: HabitRepository,
    private val settings: SettingsRepository,
    private val undo: NotificationUndo,
) {
    private val prefs = context.getSharedPreferences("timer", Context.MODE_PRIVATE)
    private val _running = MutableStateFlow(read())
    val running: StateFlow<RunningTimer?> = _running

    /** Keeps the notification in step; also puts it back after the app or the phone restarted. */
    fun start(scope: CoroutineScope) {
        scope.launch {
            running.collectLatest { timer ->
                if (timer == null) TimerNotification.cancel(context) else coroutineScope {
                    // Done, skipped or changed anywhere else: that log stands and the timer is over.
                    launch {
                        repository.observeEntries(timer.habitId, timer.day, timer.day).collect { entries ->
                            val entry = entries.firstOrNull() ?: return@collect
                            if (!entry.fromHealth && (entry.loggedAt ?: 0) > timer.startedAt) stop()
                        }
                    }
                    var shown = false
                    while (true) {
                        // Also right after a start with a timer left over from another day.
                        if (System.currentTimeMillis() >= timer.endsAt()) {
                            // Not in here: stopping ends this block, and the log with it.
                            scope.launch { stopAndLog() }
                            break
                        }
                        val habit = repository.getHabit(timer.habitId)
                        if (habit == null || habit.archived) {
                            stop()
                            break
                        }
                        // Swiped away: it stays away, the timer runs on.
                        if (!shown || TimerNotification.isShowing(context)) TimerNotification.show(context, habit, timer)
                        shown = true
                        delay((timer.endsAt() - System.currentTimeMillis()).coerceIn(1, NOTIFICATION_STEP_MS))
                    }
                }
            }
        }
    }

    /** Starts at [baseMillis], what is already logged. Another habit's timer is logged first. */
    suspend fun start(habitId: Long, day: Long, baseMillis: Long) {
        if (_running.value?.let { it.habitId != habitId } == true) stopAndLog()
        set(RunningTimer(habitId, day, baseMillis, System.currentTimeMillis()))
    }

    /** Stops without logging; the sheet keeps the amount and its Save logs it. */
    fun stop(): RunningTimer? = _running.value.also { if (it != null) set(null) }

    /**
     * Stop on Today's card or the notification: logs the time, and Today offers Undo. Under half
     * a minute there is nothing to log.
     */
    suspend fun stopAndLog(): Entry? {
        val timer = stop() ?: return null
        val now = System.currentTimeMillis().coerceAtMost(timer.endsAt() - 1)
        val habit = repository.getHabit(timer.habitId) ?: return null
        val timed = timedAmount(timer.elapsed(now), habit.minutesPerUnit() ?: 1.0)
        // Like the amount sheet, no more than the goal; a limit keeps what went over it.
        val amount = if (habit.atMost) timed else timed.coerceAtMost(habit.target)
        if (amount <= 0.0) return null
        val previous = repository.getEntry(habit.id, timer.day)
        val next = habit.amountEntry(timer.day, amount, now)
        if (next.sameOutcomeAs(previous)) return null
        repository.setEntry(next)
        settings.addCheckIn()
        undo.record(context, habit, previous, next)
        return next
    }

    private fun set(timer: RunningTimer?) {
        prefs.edit {
            if (timer == null) {
                clear()
            } else {
                putLong("habitId", timer.habitId)
                putLong("day", timer.day)
                putLong("base", timer.baseMillis)
                putLong("startedAt", timer.startedAt)
            }
        }
        _running.value = timer
    }

    private fun read(): RunningTimer? = if (!prefs.contains("habitId")) null else RunningTimer(
        prefs.getLong("habitId", 0), prefs.getLong("day", 0), prefs.getLong("base", 0), prefs.getLong("startedAt", 0),
    )

    private companion object {
        const val NOTIFICATION_STEP_MS = 30_000L
    }
}

/** The app's timer for the amount sheet; null where a habit can't be timed (Get started, a ringing alarm). */
val LocalHabitTimer = staticCompositionLocalOf<HabitTimer?> { null }
