package app.sprout.habits.ui.edit

import app.sprout.habits.data.HABIT_HUES
import app.sprout.habits.data.HealthSource
import app.sprout.habits.domain.Pause
import app.sprout.habits.domain.pauseOn
import app.sprout.habits.domain.reminderTimes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.sprout.habits.data.Habit
import app.sprout.habits.data.HabitIcon
import app.sprout.habits.data.HabitRepository
import app.sprout.habits.data.SettingsRepository
import app.sprout.habits.data.ReminderType
import app.sprout.habits.data.TrackType
import java.time.DayOfWeek
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class HabitForm(
    val loaded: Boolean = false,
    val isNew: Boolean = true,
    val name: String = "",
    val icon: HabitIcon = HabitIcon.MEDITATE,
    val hue: Int = HABIT_HUES.first(),
    val trackType: TrackType = TrackType.CHECK,
    /** Text of the target field, kept as typed. */
    val target: String = "",
    val unit: String = "",
    /** Text of the step field, kept as typed: how much − / + and the slider move when logging. */
    val step: String = "1",
    /** Measure: the target is a limit ("At most"). */
    val atMost: Boolean = false,
    val healthSource: HealthSource = HealthSource.NONE,
    val daysMask: Int = Habit.EVERY_DAY,
    /** "Any days": [timesPerWeek] days of each week instead of the weekdays in [daysMask]. */
    val anyDays: Boolean = false,
    val timesPerWeek: Int = 3,
    val reminderOn: Boolean = false,
    val reminderMinutes: Int = 9 * 60,
    /** The later reminder times, earliest first; [reminderMinutes] is the first one. */
    val extraTimes: List<Int> = emptyList(),
    val reminderType: ReminderType = ReminderType.NOTIFICATION,
    val askForNote: Boolean = false,
    val showOnWidget: Boolean = true,
    val weekStart: DayOfWeek = DayOfWeek.MONDAY,
) {
    val targetValue: Double? get() = target.replace(',', '.').toDoubleOrNull()

    /** The typed step, or 1 when the field is empty. */
    val stepValue: Double? get() = if (step.isBlank()) 1.0 else step.replace(',', '.').toDoubleOrNull()

    /** Any days is on; a limit is kept every day, so it has no such choice. */
    val weekly: Boolean get() = anyDays && !limit
    val limit: Boolean get() = atMost && trackType == TrackType.AMOUNT

    val times: List<Int> get() = listOf(reminderMinutes) + extraTimes

    /** The same form with these reminder times, in order and without doubles. */
    fun withTimes(times: List<Int>): HabitForm = times.distinct().sorted().let { copy(reminderMinutes = it.first(), extraTimes = it.drop(1)) }

    val canSave: Boolean
        get() = name.isNotBlank() && (daysMask != 0 || weekly) &&
            (trackType == TrackType.CHECK || ((targetValue ?: 0.0) > 0.0 && (stepValue ?: 0.0) > 0.0))
}

class EditHabitViewModel(
    private val repository: HabitRepository,
    private val settings: SettingsRepository,
    private val habitId: Long,
    /** Archive and Delete with an Undo message; null in tests: they happen directly. */
    private val actions: app.sprout.habits.ui.UndoableActions? = null,
) : ViewModel() {
    private val _form = MutableStateFlow(HabitForm())
    val form: StateFlow<HabitForm> = _form

    private val _saved = Channel<Unit>(Channel.CONFLATED)

    /** Emits once the habit has been saved, so the screen can close. */
    val saved = _saved.receiveAsFlow()

    private val _deleted = Channel<Unit>(Channel.CONFLATED)

    /** Emits once the habit has been deleted, so the screens showing it can close. */
    val deleted = _deleted.receiveAsFlow()

    /** The habit as stored, kept so saving preserves fields the form doesn't show. */
    private var original: Habit? = null

    init {
        viewModelScope.launch {
            val s = settings.settings.first()
            val habit = if (habitId != 0L) repository.getHabit(habitId) else null
            original = habit
            _form.value = if (habit == null) {
                HabitForm(loaded = true, reminderMinutes = s.defaultReminderMinutes, weekStart = s.weekStart)
            } else {
                HabitForm(
                    loaded = true,
                    isNew = false,
                    name = habit.name,
                    icon = HabitIcon.fromKey(habit.icon),
                    hue = habit.colorHue,
                    trackType = habit.trackType,
                    target = if (habit.trackType == TrackType.CHECK) "" else formatTarget(habit.target),
                    unit = habit.unit,
                    step = formatTarget(habit.step),
                    atMost = habit.atMost,
                    healthSource = habit.healthSource,
                    daysMask = habit.daysMask,
                    anyDays = habit.timesPerWeek != null,
                    timesPerWeek = habit.timesPerWeek ?: 3,
                    reminderOn = habit.reminderMinutes != null,
                    reminderMinutes = habit.reminderTimes().firstOrNull() ?: s.defaultReminderMinutes,
                    extraTimes = habit.reminderTimes().drop(1),
                    reminderType = habit.reminderType,
                    askForNote = habit.askForNote,
                    showOnWidget = habit.showOnWidget,
                    weekStart = s.weekStart,
                )
            }
        }
    }

    fun edit(change: (HabitForm) -> HabitForm) = _form.update(change)

    fun toggleDay(day: DayOfWeek) = _form.update { it.copy(daysMask = it.daysMask xor (1 shl (day.value - 1))) }

    fun save() {
        val f = _form.value
        if (!f.canSave) return
        val base = original ?: Habit(name = "", icon = "", colorHue = 0)
        val habit = base.copy(
            name = f.name.trim(),
            icon = f.icon.key,
            colorHue = f.hue,
            trackType = f.trackType,
            target = if (f.trackType == TrackType.CHECK) 1.0 else f.targetValue!!,
            unit = if (f.trackType == TrackType.AMOUNT) f.unit.trim() else "",
            step = if (f.trackType == TrackType.AMOUNT) f.stepValue!! else 1.0,
            atMost = f.limit,
            healthSource = if (f.trackType == TrackType.AMOUNT) f.healthSource else HealthSource.NONE,
            daysMask = f.daysMask,
            timesPerWeek = if (f.weekly) f.timesPerWeek else null,
            reminderMinutes = if (f.reminderOn) f.reminderMinutes else null,
            extraReminders = if (f.reminderOn) f.extraTimes.joinToString(",") else "",
            reminderType = f.reminderType,
            askForNote = f.askForNote,
            showOnWidget = f.showOnWidget,
        )
        viewModelScope.launch {
            repository.saveHabit(habit)
            _saved.send(Unit)
        }
    }

    fun archive() {
        val habit = original ?: return
        viewModelScope.launch {
            if (actions != null) actions.setArchived(habit, !habit.archived) else repository.setArchived(habit.id, !habit.archived)
            _saved.send(Unit)
        }
    }

    /** Pauses from today; [until] is the day it is back, null until resumed. The screen closes, Undo shows under it. */
    fun pause(until: java.time.LocalDate?) {
        actions?.pause(original ?: return, until)
        _saved.trySend(Unit)
    }

    fun resume() {
        actions?.resume(original ?: return)
        _saved.trySend(Unit)
    }

    /** The running pause, or null; the Pause row then resumes instead. */
    val currentPause: Pause? get() = original?.pauseOn(java.time.LocalDate.now().toEpochDay())

    fun delete() {
        val habit = original ?: return
        viewModelScope.launch {
            // Its detail page closes too, so the Undo shows on the screen under it.
            if (actions != null) actions.deleteHabit(habit, notOn = "detail") else repository.deleteHabit(habit)
            _deleted.send(Unit)
        }
    }

    val isArchived: Boolean get() = original?.archived == true

    private fun formatTarget(value: Double) = app.sprout.habits.domain.formatNumber(value)
}
