package app.sprout.habits.ui

import app.sprout.habits.domain.paused
import app.sprout.habits.domain.resumed
import app.sprout.habits.ui.edit.backLabel
import java.time.LocalDate
import androidx.compose.runtime.staticCompositionLocalOf
import app.sprout.habits.R
import app.sprout.habits.Strings
import app.sprout.habits.data.Habit
import app.sprout.habits.data.HabitRepository
import app.sprout.habits.data.Note
import app.sprout.habits.data.SettingsRepository
import app.sprout.habits.ui.components.PendingUndo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Changes that are asked about first (a `PromptSheet`) and then offer Undo in the snackbar
 * ("Read archived · Undo"), from whichever screen they're made. They run in the app's scope, so
 * they finish, and can be undone, after the screen that made them has closed. [notOn] names a
 * screen that is closing as it makes the change, so the message shows on the one underneath.
 */
class UndoableActions(
    private val repository: HabitRepository,
    private val settings: SettingsRepository,
    private val strings: Strings,
    private val pending: PendingUndo,
    private val scope: CoroutineScope,
) {
    fun setArchived(habit: Habit, archived: Boolean, notOn: String? = null) = scope.launch {
        repository.setArchived(habit.id, archived)
        pending.offer(strings(if (archived) R.string.habit_archived else R.string.habit_restored, habit.name), notOn) {
            repository.setArchived(habit.id, !archived)
        }
    }

    /** Pauses [habit] from today; [until] is the day it's back, null until it is resumed. */
    fun pause(habit: Habit, until: LocalDate?, notOn: String? = null) = scope.launch {
        val now = repository.getHabit(habit.id) ?: return@launch
        repository.setPauses(now.id, now.paused(LocalDate.now().toEpochDay(), until?.toEpochDay()).pauses)
        val message = if (until == null) strings(R.string.habit_paused, now.name) else strings(R.string.habit_paused_until, now.name, backLabel(until))
        pending.offer(message, notOn) { repository.setPauses(now.id, now.pauses) }
    }

    /** Back today; the days it was paused stay excused. */
    fun resume(habit: Habit, notOn: String? = null) = scope.launch {
        val now = repository.getHabit(habit.id) ?: return@launch
        repository.setPauses(now.id, now.resumed(LocalDate.now().toEpochDay()).pauses)
        pending.offer(strings(R.string.habit_resumed, now.name), notOn) { repository.setPauses(now.id, now.pauses) }
    }

    fun deleteHabit(habit: Habit, notOn: String? = null) = scope.launch {
        val removed = repository.deleteHabits(listOf(habit))
        pending.offer(strings(R.string.habit_deleted, habit.name), notOn) { repository.restore(removed) }
    }

    fun deleteNote(note: Note, notOn: String? = null) = scope.launch {
        repository.deleteNote(note.id)
        pending.offer(strings(R.string.note_deleted), notOn) { repository.restoreNote(note) }
    }

    fun clearSuggestionHistory() = scope.launch {
        val before = settings.settings.first().suggestionsClearedAt
        settings.clearSuggestionHistory()
        pending.offer(strings(R.string.suggestion_history_cleared)) { settings.setSuggestionsClearedAt(before) }
    }
}

val LocalUndoableActions = staticCompositionLocalOf<UndoableActions> { error("No UndoableActions") }
