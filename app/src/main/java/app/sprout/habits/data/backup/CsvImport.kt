package app.sprout.habits.data.backup

import app.sprout.habits.data.Entry
import app.sprout.habits.data.EntryStatus
import app.sprout.habits.data.Habit
import app.sprout.habits.data.HabitIcon
import app.sprout.habits.data.Note
import app.sprout.habits.data.TrackType
import app.sprout.habits.domain.firstDay
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException

/**
 * What importing a CSV would add (design 2026-12-24, 16). Unlike a JSON backup it never replaces
 * anything: a day already logged keeps its outcome and its note.
 */
class CsvImport(
    /** Habits the app doesn't have yet, by name; their ids are negative until they are saved. */
    val habits: List<Habit>,
    val entries: List<Entry>,
    val notes: List<Note>,
    /** Existing habits that start earlier now: id to the new `createdAt`. */
    val starts: Map<Long, Long>,
    /** Rows with a date, habit or status that can't be read. */
    val failed: Int,
) {
    val isEmpty: Boolean get() = habits.isEmpty() && entries.isEmpty()

    companion object {
        private const val DATE = "date"
        private const val HABIT = "habit"
        private const val STATUS = "status"
        private val REQUIRED = listOf(DATE, HABIT, STATUS)

        /**
         * Reads [text] against what the app has. Columns go by name, in any order; anything before
         * the header line (an AI's "```csv") is passed over. Null when nothing in it can be read.
         */
        fun read(
            text: String,
            existing: List<Habit>,
            logged: List<Entry>,
            noted: List<Note>,
            hues: List<Int>,
            today: LocalDate = LocalDate.now(),
            zone: ZoneId = ZoneId.systemDefault(),
        ): CsvImport? {
            // Without the mark Windows programs put first: a quote after it wouldn't open a quoted field.
            val rows = rows(text.removePrefix("\uFEFF"))
            val headerAt = rows.indexOfFirst { row -> row.map(::key).containsAll(REQUIRED) }
            if (headerAt < 0) return null
            val header = rows[headerAt].map(::key)
            fun List<String>.at(column: String): String = header.indexOf(column).let { if (it < 0) "" else getOrNull(it)?.trim().orEmpty() }

            // Of two habits with one name, the one in use and not the archived one.
            val byName = existing.sortedByDescending { it.archived }.associateByTo(HashMap()) { key(it.name) }
            // A new habit's unit and target may only be on some of its rows (a skip often has none).
            val units = HashMap<String, String>()
            val targets = HashMap<String, Double>()
            for (row in rows.drop(headerAt + 1)) {
                val name = key(row.at(HABIT))
                row.at("unit").takeIf { it.isNotEmpty() }?.let { units.putIfAbsent(name, it) }
                number(row.at("target"))?.takeIf { it > 0 }?.let { targets.putIfAbsent(name, it) }
            }
            val taken = logged.mapTo(HashSet()) { it.habitId to it.date }
            val withNote = noted.mapTo(HashSet()) { it.habitId to it.date }
            val added = LinkedHashMap<String, Habit>()
            val entries = mutableListOf<Entry>()
            val notes = mutableListOf<Note>()
            val earliest = HashMap<Long, Long>()
            var readable = 0
            var failed = 0
            for (row in rows.drop(headerAt + 1)) {
                if (row.all { it.isBlank() } || row.first().trim().startsWith("```")) continue
                val name = row.at(HABIT)
                val day = day(row.at(DATE), today)
                val status = status(row.at(STATUS))
                if (name.isEmpty() || day == null || status == null) {
                    failed++
                    continue
                }
                readable++
                val amount = number(row.at("amount"))
                val habit = byName[key(name)] ?: added.getOrPut(key(name)) {
                    newHabit(name, targets[key(name)], units[key(name)].orEmpty(), id = -(added.size + 1L), hue = hues[(existing.size + added.size) % hues.size])
                }
                if (!taken.add(habit.id to day)) continue
                entries += Entry(
                    habitId = habit.id,
                    date = day,
                    status = status,
                    amount = when (status) {
                        EntryStatus.DONE -> amount ?: habit.target
                        EntryStatus.PARTIAL -> amount ?: (habit.target / 2)
                        EntryStatus.SKIP -> 0.0
                    },
                )
                earliest.merge(habit.id, day, ::minOf)
                val note = row.at("note")
                if (note.isNotEmpty() && (habit.id to day) !in withNote) notes += Note(habitId = habit.id, date = day, text = note, updatedAt = noon(day, zone))
            }
            if (readable == 0) return null
            val habits = added.values.map { it.copy(createdAt = startOf(earliest.getValue(it.id), zone)) }
            val starts = existing.filter { h -> earliest[h.id]?.let { it < h.firstDay() } == true }.associate { it.id to startOf(earliest.getValue(it.id), zone) }
            return CsvImport(habits, entries, notes, starts, failed)
        }

        private fun newHabit(name: String, target: Double?, unit: String, id: Long, hue: Int): Habit {
            val measured = unit.isNotEmpty() || (target != null && target > 1)
            return Habit(
                id = id,
                name = name,
                icon = HabitIcon.TODO.key,
                colorHue = hue,
                trackType = if (measured) TrackType.AMOUNT else TrackType.CHECK,
                target = if (measured) target ?: 1.0 else 1.0,
                unit = if (measured) unit else "",
                step = when (if (measured) unit.lowercase() else "") { "min" -> 5.0; "h" -> 0.25; else -> 1.0 },
            )
        }

        private fun key(value: String) = value.trim().trim('\uFEFF').lowercase()

        /** ISO days up to today; a time after the date is ignored. */
        private fun day(value: String, today: LocalDate): Long? = try {
            LocalDate.parse(value.take(10)).takeUnless { it.isAfter(today) || it.year < 1970 }?.toEpochDay()
        } catch (_: DateTimeParseException) {
            null
        }

        private fun status(value: String): EntryStatus? = when (key(value)) {
            "done" -> EntryStatus.DONE
            "partial" -> EntryStatus.PARTIAL
            "skip", "skipped" -> EntryStatus.SKIP
            else -> null
        }

        private val THOUSANDS = Regex("[1-9]\\d{0,2}(,\\d{3})+(\\.\\d+)?")

        /** "8,240" steps or "1,5" hours, as people and spreadsheets write them. */
        private fun number(value: String): Double? =
            (if (THOUSANDS.matches(value)) value.replace(",", "") else value.replace(',', '.')).toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }

        private fun startOf(day: Long, zone: ZoneId) = LocalDate.ofEpochDay(day).atStartOfDay(zone).toInstant().toEpochMilli()

        private fun noon(day: Long, zone: ZoneId) = LocalDate.ofEpochDay(day).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

        /** The fields of every line: quoted fields may hold separators, line breaks and doubled quotes. */
        internal fun rows(text: String): List<List<String>> {
            val separator = text.lineSequence().firstOrNull { line -> REQUIRED.all { it in line.lowercase() } }
                ?.let { line -> listOf(',', ';', '\t').maxByOrNull { c -> line.count { it == c } } } ?: ','
            val rows = mutableListOf<List<String>>()
            var row = mutableListOf<String>()
            val field = StringBuilder()
            var quoted = false
            var i = 0
            fun endField() { row.add(field.toString()); field.clear() }
            fun endRow() { endField(); rows.add(row); row = mutableListOf() }
            while (i < text.length) {
                val c = text[i]
                when {
                    quoted && c == '"' && text.getOrNull(i + 1) == '"' -> { field.append('"'); i++ }
                    quoted && c == '"' -> quoted = false
                    quoted -> field.append(c)
                    c == '"' && field.isBlank() -> { field.clear(); quoted = true }
                    c == separator -> endField()
                    c == '\n' -> endRow()
                    c == '\r' -> if (text.getOrNull(i + 1) != '\n') endRow()
                    else -> field.append(c)
                }
                i++
            }
            if (field.isNotEmpty() || row.isNotEmpty()) endRow()
            return rows
        }
    }
}
