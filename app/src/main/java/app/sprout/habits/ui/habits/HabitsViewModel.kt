package app.sprout.habits.ui.habits

import app.sprout.habits.ui.englishDates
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
import app.sprout.habits.data.SettingsRepository
import app.sprout.habits.data.TrackType
import app.sprout.habits.domain.bestStreak
import app.sprout.habits.domain.currentStreak
import app.sprout.habits.domain.history
import app.sprout.habits.domain.measure
import app.sprout.habits.domain.score
import app.sprout.habits.domain.weekOf
import app.sprout.habits.ui.components.DayMark
import app.sprout.habits.ui.components.MarkKind
import app.sprout.habits.ui.today.DayLogger
import app.sprout.habits.domain.scoredDays
import app.sprout.habits.ui.components.mark
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

enum class HabitsMode { WEEK, OVERALL }

@Immutable
data class HabitWeekUi(
    val id: Long,
    val name: String,
    val icon: Int,
    val hue: Float,
    /** "5 of 7 days": this week's Done or Partial days out of its scheduled ones. */
    val tally: String,
    val marks: List<DayMark>,
)

@Immutable
data class WeekUi(
    val label: String,
    val percent: Int,
    val dayLabels: List<String>,
    /** Full names for TalkBack and the edit label ("Friday 25 September"). */
    val dayNames: List<String>,
    val dates: List<LocalDate>,
    /** Index of today in the week, or -1 when today is in another week. */
    val todayIndex: Int,
    val canGoForward: Boolean,
    val habits: List<HabitWeekUi>,
    /** An earlier week with days before a habit's start, which can still be logged. */
    val canLogBeforeStart: Boolean = false,
)

@Immutable
data class HabitOverallUi(
    val id: Long,
    val name: String,
    val icon: Int,
    val hue: Float,
    val currentStreak: Int,
    val bestStreak: Int,
    /** The streaks count weeks (an any-days habit). */
    val weekly: Boolean,
    /** Column-major: [OVERALL_WEEKS] columns of 7 days. */
    val cells: List<DayMark>,
)

@Immutable
data class OverallUi(
    /** Month label and the column it starts at. */
    val months: List<Pair<String, Int>>,
    val habits: List<HabitOverallUi>,
)

const val OVERALL_WEEKS = 26

@OptIn(ExperimentalCoroutinesApi::class)
class HabitsViewModel(
    private val repository: HabitRepository,
    settings: SettingsRepository,
    private val strings: Strings,
) : ViewModel() {
    /** Tapping a past day mark opens the log sheet for that day. */
    val logger = DayLogger(repository, settings, viewModelScope, strings)

    val mode = MutableStateFlow(HabitsMode.WEEK)
    private val weekOffset = MutableStateFlow(0)
    private val today = MutableStateFlow(LocalDate.now())
    private val weekStart = settings.settings.map { it.weekStart }.distinctUntilChanged()

    val week: StateFlow<WeekUi?> =
        combine(today, weekOffset, weekStart) { t, offset, ws -> Triple(t, weekOf(t.plusWeeks(offset.toLong()), ws), offset) }
            .flatMapLatest { (t, days, offset) ->
                combine(
                    repository.observeHabits(),
                    repository.observeEntries(days.first().toEpochDay(), days.last().toEpochDay()),
                ) { habits, entries -> buildWeek(t, days, offset, habits, entries) }
            }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val overall: StateFlow<OverallUi?> =
        combine(today, weekStart) { t, ws -> t to ws }
            .flatMapLatest { (t, ws) ->
                val lastWeek = weekOf(t, ws)
                val first = lastWeek.first().minusWeeks((OVERALL_WEEKS - 1).toLong())
                combine(
                    repository.observeHabits(),
                    repository.observeEntries(first.toEpochDay(), lastWeek.last().toEpochDay()),
                ) { habits, entries -> buildOverall(t, first, habits, entries) }
            }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setMode(value: HabitsMode) {
        mode.value = value
    }

    fun previousWeek() = weekOffset.value--
    fun nextWeek() {
        if (weekOffset.value < 0) weekOffset.value++
    }

    fun refreshToday() {
        today.value = LocalDate.now()
    }

    private fun buildWeek(today: LocalDate, days: List<LocalDate>, offset: Int, habits: List<Habit>, entries: List<Entry>): WeekUi {
        val byHabit = entries.groupBy { it.habitId }.mapValues { (_, list) -> list.associateBy { it.date } }
        val todayDay = today.toEpochDay()
        val credits = mutableListOf<Double?>()
        val rows = habits.map { habit ->
            val history = habit.history(byHabit[habit.id].orEmpty(), days.first().dayOfWeek)
            val marks = days.map { history.mark(it.toEpochDay(), todayDay) }
            credits += history.scoredDays(days.first().toEpochDay(), days.last().toEpochDay(), todayDay).map { it.credit }
            // The week's tally on the right, "5 of 7 days" (Done or Partial out of the week's scheduled
            // days), not the goal again (user, 2026-12-10: "Every day" / "20 pages" said nothing).
            val scheduledDays = marks.count { it.kind != MarkKind.NOT_SCHEDULED && it.kind != MarkKind.PAUSED }
            val kept = marks.count { it.kind == MarkKind.DONE || it.kind == MarkKind.PARTIAL }
            HabitWeekUi(habit.id, habit.name, HabitIcon.fromKey(habit.icon).drawable, habit.colorHue.toFloat(), when {
                // A week with days before the habit's start says when it started.
                marks.any { it.kind == MarkKind.BEFORE_START } -> strings(R.string.since_date, LocalDate.ofEpochDay(history.firstDay).format(datePattern("d MMM")))
                history.weekly -> history.week(days.first().toEpochDay(), todayDay).let { w ->
                    val tally = strings.plural(R.plurals.days_kept, w.goal, minOf(w.kept, w.goal), w.goal)
                    if (w.extra > 0) strings(R.string.week_extra, tally, w.extra) else tally
                }
                else -> strings.plural(R.plurals.days_kept, scheduledDays, kept, scheduledDays)
            }, marks)
        }
        return WeekUi(
            label = rangeLabel(days.first(), days.last()),
            percent = (score(credits) * 100).roundToInt(),
            dayLabels = days.map { it.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()) },
            dayNames = days.map { it.format(datePattern("EEEE d MMMM")) },
            dates = days,
            todayIndex = days.indexOf(today),
            canGoForward = offset < 0,
            habits = rows,
            // This week keeps its score: every new habit starts partway through a week.
            canLogBeforeStart = offset < 0 && rows.any { row -> row.marks.any { it.kind == MarkKind.BEFORE_START } },
        )
    }

    private fun buildOverall(today: LocalDate, first: LocalDate, habits: List<Habit>, entries: List<Entry>): OverallUi {
        val byHabit = entries.groupBy { it.habitId }.mapValues { (_, list) -> list.associateBy { it.date } }
        val todayDay = today.toEpochDay()
        val firstDay = first.toEpochDay()
        val lastDay = firstDay + OVERALL_WEEKS * 7 - 1
        val rows = habits.map { habit ->
            val history = habit.history(byHabit[habit.id].orEmpty(), first.dayOfWeek)
            // Days before the habit existed are faint placeholders, never skips.
            val cells = (firstDay..lastDay).map { day -> if (day > todayDay) DayMark(MarkKind.FUTURE) else history.mark(day, todayDay) }
            HabitOverallUi(
                id = habit.id,
                name = habit.name,
                icon = HabitIcon.fromKey(habit.icon).drawable,
                hue = habit.colorHue.toFloat(),
                currentStreak = history.currentStreak(todayDay),
                bestStreak = history.bestStreak(todayDay),
                weekly = history.weekly,
                cells = cells,
            )
        }
        // A label at each column where a new month starts; the first (partial) month's label is
        // dropped when the next one starts within 3 columns, so labels never overlap.
        val months = (0 until OVERALL_WEEKS)
            .map { col -> first.plusWeeks(col.toLong()) }
            .withIndex()
            .filter { (col, date) -> col == 0 || date.monthValue != first.plusWeeks(col - 1L).monthValue }
            .map { (col, date) -> date.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()) to col }
            .let { if (it.size > 1 && it[1].second - it[0].second < 3) it.drop(1) else it }
        return OverallUi(months, rows)
    }

    companion object {
        fun goalLabel(habit: Habit, strings: Strings): String = when (habit.trackType) {
            TrackType.AMOUNT -> habit.measure(habit.target).let { if (habit.atMost) strings(R.string.limit_goal, it) else it }
            TrackType.CHECK -> daysLabel(habit, strings)
        }

        /** "3 days a week" for an any-days habit, else its weekdays. */
        fun daysLabel(habit: Habit, strings: Strings): String =
            habit.timesPerWeek?.let { strings.plural(R.plurals.days_a_week, it, it) } ?: daysLabel(habit.daysMask, strings)

        fun daysLabel(mask: Int, strings: Strings): String = when (mask) {
            0b111_1111 -> strings(R.string.every_day)
            0b001_1111 -> strings(R.string.weekdays)
            0b110_0000 -> strings(R.string.weekends)
            // A few days read best by name ("Mon, Wed, Fri"); more than three get too long.
            else -> DayOfWeek.entries.filter { mask and (1 shl (it.value - 1)) != 0 }.let { days ->
                if (days.size <= 3) days.joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
                else strings.plural(R.plurals.days_a_week, days.size, days.size)
            }
        }

        /** "21 – 27 Sep", or "26 Oct – 1 Nov" across two months. The Week widget uses it too. */
        fun rangeLabel(from: LocalDate, to: LocalDate): String = if (from.month == to.month && englishDates()) {
            "${from.dayOfMonth} – ${to.format(datePattern("d MMM"))}"
        } else {
            "${from.format(datePattern("d MMM"))} – ${to.format(datePattern("d MMM"))}"
        }
    }
}
