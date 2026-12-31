package app.sprout.habits.ui.today

import app.sprout.habits.data.Feature
import app.sprout.habits.support.LaunchPrompts
import app.sprout.habits.ui.datePattern
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.sprout.habits.R
import app.sprout.habits.Strings
import app.sprout.habits.data.Entry
import app.sprout.habits.data.Habit
import app.sprout.habits.data.HabitIcon
import app.sprout.habits.data.HabitRepository
import app.sprout.habits.data.Note
import app.sprout.habits.data.SettingsRepository
import app.sprout.habits.data.TrackType
import app.sprout.habits.domain.history
import app.sprout.habits.domain.DayOutcome
import app.sprout.habits.domain.DayPart
import app.sprout.habits.domain.dayPart
import app.sprout.habits.domain.pauseOn
import app.sprout.habits.domain.scoredDays
import app.sprout.habits.notify.HabitTimer
import app.sprout.habits.notify.RunningTimer
import app.sprout.habits.notify.millisFor
import kotlinx.coroutines.flow.flowOf
import app.sprout.habits.domain.measure
import app.sprout.habits.domain.score
import app.sprout.habits.domain.weekOf
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import app.sprout.habits.support.SupportPrompt
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@Immutable
data class WeekDayUi(
    val date: LocalDate,
    val letter: String,
    val dayOfMonth: Int,
    /** 0..1, or null for a future day. */
    val progress: Float?,
    val isSelected: Boolean,
)

@Immutable
data class HabitRowUi(
    val id: Long,
    val name: String,
    val icon: Int,
    val hue: Float,
    val outcome: DayOutcome,
    /** Fraction of the target reached, 0..1. */
    val progress: Float,
    val subtitle: String,
    val hasNote: Boolean,
    /** False when the day's score leaves it out: an any-days habit on a rest day, a limit still open. */
    val counted: Boolean = true,
    /** An any-days habit that needs every day left this week. */
    val mustDo: Boolean = false,
    /** An any-days habit whose week is done, not logged today: it waits at the bottom. */
    val weekDone: Boolean = false,
    val part: DayPart = DayPart.ANY_TIME,
    /** For a limit: how much of it is used, over 100 too. */
    val limitPercent: Int? = null,
    val fromHealth: Boolean = false,
    /** The timer while it runs for this habit. */
    val timer: RunningTimer? = null,
    val timerTarget: Long = 0,
    val timerGoal: String = "",
)

/** A run of cards on Today; [title] and [meta] are null when the day needs no headers. */
@Immutable
data class TodaySection(val key: String, val title: String?, val meta: String?, val habits: List<HabitRowUi>)

@Immutable
data class TodayUiState(
    val loading: Boolean = true,
    val selectedDate: LocalDate = LocalDate.now(),
    val isToday: Boolean = true,
    val dateLabel: String = "",
    val week: List<WeekDayUi> = emptyList(),
    val scorePercent: Int = 0,
    val doneCount: Int = 0,
    val partialCount: Int = 0,
    val openCount: Int = 0,
    val habits: List<HabitRowUi> = emptyList(),
    /** The same habits under their headers. */
    val sections: List<TodaySection> = emptyList(),
    val hasHabits: Boolean = true,
    val allPaused: Boolean = false,
    /** When every habit is paused: the first day one is back ("Sun 4 Oct"), or null if none has an end. */
    val backOn: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModel(
    private val repository: HabitRepository,
    private val settings: SettingsRepository,
    private val strings: Strings,
    private val notificationUndo: app.sprout.habits.notify.NotificationUndo? = null,
    private val timer: HabitTimer? = null,
) : ViewModel() {
    private val today = MutableStateFlow(LocalDate.now())
    private val selected = MutableStateFlow(today.value)

    /** The first day of the week, and whether Today is grouped by the time of day (More → Habit options). */
    private val shown = settings.settings.map { it.weekStart to (Feature.GROUPS in it.features) }.distinctUntilChanged()

    val state: StateFlow<TodayUiState> =
        combine(today, selected, shown, ::Triple)
            .flatMapLatest { (t, s, shown) ->
                val (weekStart, grouped) = shown
                val week = weekOf(s, weekStart)
                val from = week.first().toEpochDay()
                val to = week.last().toEpochDay()
                combine(
                    repository.observeHabits(),
                    repository.observeEntries(from, to),
                    repository.observeNotes(from, to),
                    timer?.running ?: flowOf(null),
                ) { habits, entries, notes, running -> buildState(t, s, week, grouped, habits, entries, notes, running) }
            }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    private val _supportPrompt = MutableStateFlow(false)

    /** True while the "Enjoying Asusual?" dialog should show. */
    val supportPrompt: StateFlow<Boolean> = _supportPrompt

    /** Quick actions, the log sheet and Undo; shared with Habits and the habit detail. */
    val logger = DayLogger(repository, settings, viewModelScope, strings)
    private var promptCheckedThisSession = false

    init {
        // A habit logged from a notification button gets Today's Undo bar when Today next shows.
        notificationUndo?.let { undo ->
            viewModelScope.launch {
                undo.pending.collect { waiting -> if (waiting) undo.take()?.let(logger::offer) }
            }
        }
    }

    /** Called when Today resumes; shows the support prompt at most once per app session. */
    fun maybeShowSupportPrompt() {
        if (promptCheckedThisSession || logger.skipped) return
        promptCheckedThisSession = true
        viewModelScope.launch {
            if (SupportPrompt.shouldShow(settings.settings.first(), System.currentTimeMillis()) && LaunchPrompts.claim()) _supportPrompt.value = true
        }
    }

    fun supportPromptClosed(dismissed: Boolean) {
        _supportPrompt.value = false
        viewModelScope.launch { settings.supportPromptShown(dismissed) }
    }

    /** A limit isn't done by a tap or a swipe: its amount sheet opens instead. */
    fun markDone(habitId: Long) {
        if (row(habitId)?.limitPercent != null) openLogSheet(habitId) else logger.markDone(habitId, selected.value)
    }

    private fun row(habitId: Long) = state.value.habits.firstOrNull { it.id == habitId }

    /** The stop icon on a card whose timer runs: logs the time and offers Undo. */
    fun stopTimer() {
        viewModelScope.launch { timer?.stopAndLog() }
    }

    fun markSkipped(habitId: Long) = logger.markSkipped(habitId, selected.value)

    /** Clears the selected day back to not logged (the opposite swipe on a done or skipped card). */
    fun resetDay(habitId: Long) = logger.reset(habitId, selected.value)

    /** The circle on the card: DONE becomes not logged; anything else becomes DONE. */
    fun toggleDone(habitId: Long) {
        val done = row(habitId)?.outcome == DayOutcome.DONE
        if (done && row(habitId)?.limitPercent == null) logger.reset(habitId, selected.value, R.string.log_marked_not_done) else markDone(habitId)
    }

    fun openLogSheet(habitId: Long) = logger.open(habitId, selected.value)

    fun select(date: LocalDate) {
        if (!date.isAfter(today.value)) selected.value = date
    }

    /** Called when the screen resumes, so the app rolls over to a new day after midnight. */
    fun refreshToday() {
        val now = LocalDate.now()
        if (now != today.value) {
            if (selected.value == today.value) selected.value = now
            today.value = now
        }
    }

    private fun buildState(
        today: LocalDate,
        selected: LocalDate,
        week: List<LocalDate>,
        grouped: Boolean,
        habits: List<Habit>,
        entries: List<Entry>,
        notes: List<Note>,
        timer: RunningTimer?,
    ): TodayUiState {
        val byHabit = entries.groupBy { it.habitId }.mapValues { (_, list) -> list.associateBy { it.date } }
        val noted = notes.mapTo(HashSet()) { it.habitId to it.date }
        val todayDay = today.toEpochDay()
        val histories = habits.associate { it.id to it.history(byHabit[it.id].orEmpty(), week.first().dayOfWeek) }

        val weekUi = week.map { date ->
            val day = date.toEpochDay()
            val progress = if (date.isAfter(today)) null else score(histories.values.flatMap { it.scoredDays(day, day, todayDay) }.map { it.credit }).toFloat()
            WeekDayUi(
                date = date,
                letter = date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                dayOfMonth = date.dayOfMonth,
                progress = progress,
                isSelected = date == selected,
            )
        }

        val day = selected.toEpochDay()
        val due = habits.filter { histories.getValue(it.id).isScheduled(day) }
        val credits = mutableListOf<Double?>()
        val rows = due.map { habit ->
            val history = histories.getValue(habit.id)
            val entry = history.entries[day]
            val outcome = history.outcome(day, todayDay)
            val goal = if (history.weekly) history.week(day, todayDay) else null
            val logged = outcome == DayOutcome.DONE || outcome == DayOutcome.PARTIAL
            // Today's score leaves out a rest day (an any-days habit that isn't needed today), and a
            // limit until its day is over: a coffee more must not raise the score.
            val counted = when {
                goal != null -> logged || (outcome == DayOutcome.OPEN && goal.mustDo)
                habit.atMost -> outcome != DayOutcome.OPEN
                else -> true
            }
            if (counted) credits += history.credit(day, todayDay)
            val hasNote = (habit.id to day) in noted
            val share = if (habit.target > 0) (entry?.amount ?: 0.0) / habit.target else 0.0
            val running = timer?.takeIf { it.habitId == habit.id && it.day == day }
            HabitRowUi(
                id = habit.id,
                name = habit.name,
                icon = HabitIcon.fromKey(habit.icon).drawable,
                hue = habit.colorHue.toFloat(),
                outcome = outcome,
                progress = if (habit.atMost) share.coerceIn(0.0, 1.0).toFloat() else (history.credit(day, todayDay) ?: 0.0).toFloat(),
                subtitle = todayLine(habit, entry, outcome, goal, strings).let { if (hasNote) strings(R.string.note_added, it) else it },
                hasNote = hasNote,
                counted = counted,
                mustDo = goal?.mustDo == true && outcome == DayOutcome.OPEN,
                weekDone = goal?.reached == true && !logged,
                part = habit.dayPart(),
                limitPercent = if (habit.atMost) (share * 100).roundToInt() else null,
                fromHealth = entry?.fromHealth == true,
                timer = running,
                timerTarget = if (running != null) habit.millisFor(habit.target) else 0,
                timerGoal = if (running != null) habit.measure(habit.target) else "",
            )
        }
        val counted = rows.filter { it.counted }
        val sections = sections(rows, grouped)

        return TodayUiState(
            loading = false,
            selectedDate = selected,
            isToday = selected == today,
            dateLabel = selected.format(DATE_FORMAT),
            week = weekUi,
            scorePercent = (score(credits) * 100).roundToInt(),
            doneCount = counted.count { it.outcome == DayOutcome.DONE },
            partialCount = counted.count { it.outcome == DayOutcome.PARTIAL },
            openCount = counted.count { it.outcome == DayOutcome.OPEN },
            habits = sections.flatMap { it.habits },
            sections = sections,
            hasHabits = habits.isNotEmpty(),
            allPaused = habits.isNotEmpty() && habits.all { it.pauseOn(day) != null },
            backOn = habits.mapNotNull { it.pauseOn(day)?.until }.minOrNull()?.let { LocalDate.ofEpochDay(it).format(BACK_FORMAT) },
        )
    }

    /**
     * The order of the cards: not done (must-do habits first), then started, done and skipped, each
     * in the user's own order (design 2026-12-24, 15). [grouped] puts them under Morning / Afternoon /
     * Evening / Any time when the day falls into at least two of those. Any-days habits done for the
     * week come last, under their own header.
     */
    private fun sections(rows: List<HabitRowUi>, grouped: Boolean): List<TodaySection> {
        val (later, now) = rows.partition { it.weekDone }
        fun ordered(list: List<HabitRowUi>) = list.sortedBy {
            when {
                it.mustDo && it.timer == null -> 0
                it.outcome == DayOutcome.DONE -> 3
                it.outcome == DayOutcome.SKIP -> 4
                it.outcome == DayOutcome.PARTIAL || it.timer != null || (it.limitPercent ?: 0) > 0 -> 2
                else -> 1
            }
        }
        val parts = now.groupBy { it.part }
        return buildList {
            if (!grouped || parts.size < 2) {
                if (now.isNotEmpty()) add(TodaySection("all", null, null, ordered(now)))
            } else {
                DayPart.entries.forEach { part ->
                    val list = parts[part] ?: return@forEach
                    val done = list.all { it.outcome == DayOutcome.DONE }
                    add(TodaySection(part.name, strings(titleOf(part)), if (done) strings(R.string.week_ratio, list.size, list.size) else null, ordered(list)))
                }
            }
            if (later.isNotEmpty()) add(TodaySection("week", strings(R.string.done_for_this_week), null, later))
        }
    }

    private fun titleOf(part: DayPart) = when (part) {
        DayPart.MORNING -> R.string.part_morning
        DayPart.AFTERNOON -> R.string.part_afternoon
        DayPart.EVENING -> R.string.part_evening
        DayPart.ANY_TIME -> R.string.part_any_time
    }

    companion object {
        // Built on each use so a change of language shows up.
        private val TIME get() = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
        private val BACK_FORMAT get() = datePattern("EEE d MMM")
        private val DATE_FORMAT get() = datePattern("EEEE, d MMMM")

        fun formatNumber(value: Double): String = app.sprout.habits.domain.formatNumber(value)

        /** "15 / 20 pages", "30 / 45 min", "1.5 / 2 h". */
        fun amountOf(habit: Habit, amount: Double, strings: Strings): String =
            strings(R.string.amount_slash_goal, formatNumber(amount), goalOf(habit, strings))

        /** "20 pages", "45 min", or the reminder time for a check habit. */
        fun goalOf(habit: Habit, strings: Strings): String = when (habit.trackType) {
            TrackType.AMOUNT -> habit.measure(habit.target)
            TrackType.CHECK -> habit.reminderMinutes?.let { strings(R.string.reminder_at, formatTime(it)) } ?: strings(R.string.once_a_day)
        }

        fun formatTime(minutes: Int): String =
            java.time.LocalTime.of(minutes / 60, minutes % 60).format(TIME)
    }
}
