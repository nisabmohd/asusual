package app.sprout.habits.data

import app.sprout.habits.data.backup.CsvImport
import androidx.room.withTransaction
import app.sprout.habits.domain.firstDay
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow

/** The single entry point to habits, entries and notes. */
class HabitRepository(private val db: AsusualDatabase) {
    private val habits = db.habitDao()
    private val entries = db.entryDao()
    private val notes = db.noteDao()

    // Habits

    fun observeHabits(): Flow<List<Habit>> = habits.observeActive()
    fun observeArchivedHabits(): Flow<List<Habit>> = habits.observeArchived()

    /** Active and archived habits. */
    fun observeAllHabits(): Flow<List<Habit>> = habits.observeAll()
    fun observeHabit(id: Long): Flow<Habit?> = habits.observe(id)
    suspend fun getHabit(id: Long): Habit? = habits.get(id)

    /** Inserts a new habit at the end of the list, or updates an existing one. Returns its id. */
    suspend fun saveHabit(habit: Habit): Long =
        if (habit.id == 0L) {
            db.withTransaction { habits.insert(habit.copy(sortOrder = habits.nextSortOrder())) }
        } else {
            habits.update(habit)
            habit.id
        }

    /** Persists a new order; [orderedIds] is the full list of habit ids top to bottom. */
    suspend fun reorderHabits(orderedIds: List<Long>) = db.withTransaction {
        orderedIds.forEachIndexed { index, id -> habits.setSortOrder(id, index) }
    }

    suspend fun setArchived(id: Long, archived: Boolean) = habits.setArchived(id, archived)

    /** Deletes the habit together with its entries and notes (cascade). */
    suspend fun deleteHabit(habit: Habit) = habits.delete(habit)

    /** What [deleteHabits] removed, so Undo can put it back exactly (same ids). */
    class Removed(val habits: List<Habit>, val entries: List<Entry>, val notes: List<Note>)

    /** Deletes [list] with their entries and notes, and returns them for [restore]. */
    suspend fun deleteHabits(list: List<Habit>): Removed = db.withTransaction {
        val ids = list.map { it.id }.toSet()
        val removed = Removed(list, entries.getAll().filter { it.habitId in ids }, notes.getAll().filter { it.habitId in ids })
        list.forEach { habits.delete(it) }
        removed
    }

    /** Undo for [deleteHabits]. */
    suspend fun restore(removed: Removed) = db.withTransaction {
        habits.insertAll(removed.habits)
        entries.insertAll(removed.entries)
        notes.insertAll(removed.notes)
    }

    // Entries

    fun observeEntries(fromDay: Long, toDay: Long): Flow<List<Entry>> = entries.observeRange(fromDay, toDay)
    fun observeEntries(habitId: Long, fromDay: Long, toDay: Long): Flow<List<Entry>> =
        entries.observeRange(habitId, fromDay, toDay)
    fun observeAllEntries(habitId: Long): Flow<List<Entry>> = entries.observeAll(habitId)
    suspend fun getEntry(habitId: Long, day: Long): Entry? = entries.get(habitId, day)

    /** Filled in from Health Connect. */
    suspend fun setHealthEntry(entry: Entry) = entries.upsert(entry)
    suspend fun setEntry(entry: Entry) = entries.upsert(entry)

    /**
     * Logging a day before the habit started moves its start back to that day (a user coming from
     * another app fills in earlier days). Returns the start it had, for Undo, or null if it
     * already covers [day].
     */
    suspend fun startBy(habit: Habit, day: Long): Long? {
        if (day >= habit.firstDay()) return null
        setCreatedAt(habit.id, LocalDate.ofEpochDay(day).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())
        return habit.createdAt
    }

    suspend fun setCreatedAt(id: Long, createdAt: Long) = habits.setCreatedAt(id, createdAt)

    /** Pauses, see `domain/Pause.kt`. */
    suspend fun setPauses(id: Long, pauses: String) = habits.setPauses(id, pauses)

    /** Clears the day back to "not logged". */
    suspend fun clearEntry(habitId: Long, day: Long) = entries.delete(habitId, day)

    // Notes

    fun observeNotes(): Flow<List<Note>> = notes.observeAll()
    fun observeNotes(habitId: Long): Flow<List<Note>> = notes.observeForHabit(habitId)
    fun observeNotes(fromDay: Long, toDay: Long): Flow<List<Note>> = notes.observeRange(fromDay, toDay)
    suspend fun getNote(id: Long): Note? = notes.get(id)
    suspend fun getNote(habitId: Long, day: Long): Note? = notes.getFor(habitId, day)
    suspend fun saveNote(note: Note): Long {
        val id = notes.upsert(note.copy(updatedAt = System.currentTimeMillis()))
        // Upsert returns -1 when it updated an existing row.
        return if (id == -1L) note.id else id
    }
    suspend fun deleteNote(id: Long) = notes.delete(id)

    /** Puts a deleted note back exactly as it was (same id and time), for Undo. */
    suspend fun restoreNote(note: Note) { notes.upsert(note) }

    // Backup

    suspend fun snapshot(): Triple<List<Habit>, List<Entry>, List<Note>> = db.withTransaction {
        Triple(habits.getAll(), entries.getAll(), notes.getAll())
    }

    /** Adds what a CSV holds in one transaction; the result takes exactly that out again, for Undo. */
    suspend fun addImport(plan: CsvImport): suspend () -> Unit = db.withTransaction {
        val before = habits.getAll()
        val first = habits.nextSortOrder()
        val ids = plan.habits.mapIndexed { i, habit -> habit.id to habits.insert(habit.copy(id = 0, sortOrder = first + i)) }.toMap()
        fun id(planned: Long) = ids[planned] ?: planned
        // Logged or written since the file was read (a reminder, Health Connect): that stays.
        val logged = entries.getAll().mapTo(HashSet()) { it.habitId to it.date }
        val noted = notes.getAll().mapTo(HashSet()) { it.habitId to it.date }
        val newEntries = plan.entries.map { it.copy(habitId = id(it.habitId)) }.filter { (it.habitId to it.date) !in logged }
        val newNotes = plan.notes.map { it.copy(habitId = id(it.habitId)) }.filter { (it.habitId to it.date).let { day -> day !in logged && day !in noted } }
        entries.insertAll(newEntries)
        val noteIds = newNotes.map { notes.upsert(it) }
        plan.starts.forEach { (habit, createdAt) -> habits.setCreatedAt(habit, createdAt) }
        suspend {
            db.withTransaction {
                noteIds.forEach { notes.delete(it) }
                newEntries.forEach { entries.delete(it.habitId, it.date) }
                before.filter { it.id in plan.starts }.forEach { habits.setCreatedAt(it.id, it.createdAt) }
                // With whatever was logged on them since: the habits came with the import.
                ids.values.forEach { id -> habits.get(id)?.let { habits.delete(it) } }
            }
        }
    }

    /** Replaces all data in one transaction; on failure nothing changes. */
    suspend fun replaceAll(newHabits: List<Habit>, newEntries: List<Entry>, newNotes: List<Note>) = db.withTransaction {
        habits.deleteAll()
        habits.insertAll(newHabits)
        entries.insertAll(newEntries)
        notes.insertAll(newNotes)
    }
}
