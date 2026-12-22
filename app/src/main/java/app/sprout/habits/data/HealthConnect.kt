package app.sprout.habits.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.health.connect.AggregateRecordsRequest
import android.health.connect.AggregateRecordsResponse
import android.health.connect.HealthConnectException
import android.health.connect.HealthConnectManager
import android.health.connect.LocalTimeRangeFilter
import android.health.connect.datatypes.AggregationType
import android.health.connect.datatypes.ExerciseSessionRecord
import android.health.connect.datatypes.SleepSessionRecord
import android.health.connect.datatypes.StepsRecord
import android.os.Build
import android.os.OutcomeReceiver
import androidx.annotation.RequiresApi
import app.sprout.habits.domain.amountEntry
import app.sprout.habits.domain.firstDay
import app.sprout.habits.domain.minutesPerUnit
import app.sprout.habits.domain.pauseOn
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.coroutines.resume
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Fills measured habits in from Health Connect. It only ever reads, only what a habit was set to,
 * and only while the app is open. It uses the part of Health Connect built into Android 14 and
 * later, so it needs no library; on older phones the row isn't shown.
 */
class HealthConnect(private val context: Context, private val repository: HabitRepository) {
    val available: Boolean
        get() = Build.VERSION.SDK_INT >= 34 && runCatching { context.getSystemService(HealthConnectManager::class.java) != null }.getOrDefault(false)

    fun isAllowed(source: HealthSource): Boolean {
        val permission = permission(source) ?: return true
        return context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    }

    /** Reads today and yesterday (a watch may sync late) for every habit that asks for it. */
    suspend fun sync() {
        if (!available) return
        val today = LocalDate.now()
        val habits = repository.observeHabits().first().filter { it.healthSource != HealthSource.NONE && isAllowed(it.healthSource) }
        for (habit in habits) {
            for (date in listOf(today.minusDays(1), today)) {
                val day = date.toEpochDay()
                if (day < habit.firstDay() || habit.pauseOn(day) != null) continue
                // What was logged by hand always wins.
                val previous = repository.getEntry(habit.id, day)
                if (previous != null && !previous.fromHealth) continue
                val amount = read(habit, date) ?: continue
                if (amount <= 0.0 || amount == previous?.amount) continue
                // Logged by hand while this was reading: that one stays.
                if (repository.getEntry(habit.id, day) != previous) continue
                repository.setHealthEntry(habit.amountEntry(day, amount, System.currentTimeMillis(), fromHealth = true))
            }
        }
    }

    /** The day's amount in the habit's unit, or null when there is nothing. */
    @SuppressLint("NewApi") // sync() checks [available]
    private suspend fun read(habit: Habit, date: LocalDate): Double? {
        val start = date.atStartOfDay()
        return when (habit.healthSource) {
            HealthSource.STEPS -> total(StepsRecord.STEPS_COUNT_TOTAL, start, start.plusDays(1))?.toDouble()
            // Last night belongs to the day it ended on.
            HealthSource.SLEEP -> total(SleepSessionRecord.SLEEP_DURATION_TOTAL, start.minusHours(6), start.plusHours(18))?.let { time(it, habit, 60.0) }
            HealthSource.EXERCISE -> total(ExerciseSessionRecord.EXERCISE_DURATION_TOTAL, start, start.plusDays(1))?.let { time(it, habit, 1.0) }
            HealthSource.NONE -> null
        }
    }

    private fun time(millis: Long, habit: Habit, usual: Double): Double =
        Math.round(millis / 60_000.0 / (habit.minutesPerUnit() ?: usual) * 100) / 100.0

    @RequiresApi(34)
    private suspend fun total(type: AggregationType<Long>, from: LocalDateTime, to: LocalDateTime): Long? = suspendCancellableCoroutine { result ->
        val request = AggregateRecordsRequest.Builder<Long>(LocalTimeRangeFilter.Builder().setStartTime(from).setEndTime(to).build())
            .addAggregationType(type)
            .build()
        val receiver = object : OutcomeReceiver<AggregateRecordsResponse<Long>, HealthConnectException> {
            override fun onResult(response: AggregateRecordsResponse<Long>) = result.resume(response.get(type))
            // No access after all, or Health Connect is busy: try again the next time the app opens.
            override fun onError(error: HealthConnectException) = result.resume(null)
        }
        try {
            context.getSystemService(HealthConnectManager::class.java).aggregate(request, context.mainExecutor, receiver)
        } catch (_: RuntimeException) {
            if (result.isActive) result.resume(null)
        }
    }

    companion object {
        /** The one permission [source] needs. */
        fun permission(source: HealthSource): String? = when (source) {
            HealthSource.STEPS -> "android.permission.health.READ_STEPS"
            HealthSource.SLEEP -> "android.permission.health.READ_SLEEP"
            HealthSource.EXERCISE -> "android.permission.health.READ_EXERCISE"
            HealthSource.NONE -> null
        }
    }
}
