package app.sprout.habits.ui.screens

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.sprout.habits.data.EntryStatus
import app.sprout.habits.data.Note
import app.sprout.habits.ui.note.NoteForm
import app.sprout.habits.ui.note.WriteNoteViewModel
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Which habit Add note starts on: never one whose note for the day is already written, while another has none. */
@RunWith(AndroidJUnit4::class)
class NewNoteHabitTest : ScreenTest() {
    private fun addNote(): NoteForm = runBlocking {
        keep(WriteNoteViewModel(repository, 0, 0, day, SavedStateHandle())).form.first { it.loaded }
    }

    private fun write(habitId: Long) = runBlocking { repository.saveNote(Note(habitId = habitId, date = day, text = "Eggy")) }

    @Test fun theNextHabitWithoutANoteIsOffered() {
        val wake = habit("Wake up")
        val read = habit("Read")
        assertEquals(wake.id, addNote().habitId)
        write(wake.id)
        val next = addNote()
        assertEquals(read.id, next.habitId)
        assertEquals("", next.text)
        assertEquals(true, next.isNew)
    }

    @Test fun theHabitLoggedLastStillComesFirst() {
        habit("Wake up")
        val read = habit("Read")
        log(read, 0, EntryStatus.DONE, 0.0)
        assertEquals(read.id, addNote().habitId)
    }

    @Test fun aHabitNotDueTodayIsOfferedBeforeAWrittenNote() {
        val wake = habit("Wake up")
        val rest = habit("Long run") { it.copy(daysMask = 127 and (1 shl (LocalDate.now().dayOfWeek.value - 1)).inv()) }
        write(wake.id)
        assertEquals(rest.id, addNote().habitId)
    }

    @Test fun onlyWithEveryNoteWrittenDoesItOpenOne() {
        val wake = habit("Wake up")
        write(wake.id)
        val form = addNote()
        assertEquals(wake.id, form.habitId)
        assertEquals("Eggy", form.text)
    }
}
