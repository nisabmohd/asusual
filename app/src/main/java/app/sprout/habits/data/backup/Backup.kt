package app.sprout.habits.data.backup

import app.sprout.habits.data.Feature
import app.sprout.habits.data.HABIT_HUES
import app.sprout.habits.data.Entry
import app.sprout.habits.data.EntryStatus
import app.sprout.habits.data.Habit
import app.sprout.habits.data.ReminderType
import app.sprout.habits.data.HabitRepository
import app.sprout.habits.data.Note
import app.sprout.habits.data.SettingsRepository
import app.sprout.habits.ui.theme.ThemeSettings
import kotlinx.coroutines.flow.first
import app.sprout.habits.data.HealthSource
import app.sprout.habits.data.TrackType
import app.sprout.habits.domain.encodePauses
import app.sprout.habits.domain.parsePauses
import app.sprout.habits.domain.reminderTimes
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.encodeToStream

/**
 * The backup file. Kept separate from the Room entities so the file format stays stable when the
 * database changes; bump [FORMAT_VERSION] on incompatible changes.
 */
@Serializable
data class BackupFile(
    val app: String = APP_ID,
    val version: Int = FORMAT_VERSION,
    val exportedAt: Long,
    val habits: List<HabitDto>,
    val entries: List<EntryDto>,
    val notes: List<NoteDto>,
    /** Absent in backups made before preferences were included; restoring then keeps current ones. */
    val settings: SettingsDto? = null,
) {
    companion object {
        /** Kept from the app's first name, so Sprout, Weft and Asusual read each other's files. */
        const val APP_ID = "sprout"
        const val FORMAT_VERSION = 1
    }
}

@Serializable
data class HabitDto(
    val id: Long,
    val name: String,
    val icon: String,
    val colorHue: Int,
    val trackType: String,
    val target: Double,
    val unit: String = "",
    /** Only for legacy DURATION habits (before 1.1): MINUTES or HOURS. */
    val durationUnit: String = "MINUTES",
    /** Amount step; absent in backups made before 1.1. */
    val step: Double = 1.0,
    val daysMask: Int,
    val reminderMinutes: Int? = null,
    val askForNote: Boolean = false,
    val showOnWidget: Boolean = true,
    val sortOrder: Int = 0,
    val archived: Boolean = false,
    val createdAt: Long,
    /** "notification" or "alarm" (1.6.0); absent in older backups, which means notification. */
    val reminderType: String = "notification",
    /** 1.7.0; absent in older backups. */
    val extraReminders: List<Int> = emptyList(),
    val timesPerWeek: Int? = null,
    val atMost: Boolean = false,
    val pauses: String = "",
    val healthSource: String = "NONE",
)

@Serializable
data class EntryDto(
    val habitId: Long,
    /** ISO date, readable in the file ("2026-09-27"). */
    @SerialName("date") val date: String,
    val status: String,
    val amount: Double = 0.0,
    /** Epoch millis; absent in backups made before 0.3.0. */
    val loggedAt: Long? = null,
    val fromHealth: Boolean = false,
)

@Serializable
data class NoteDto(val id: Long, val habitId: Long, val date: String, val text: String, val updatedAt: Long)

/** Appearance and general preferences from the More tab. Names are enum names; unknown ones fall back. */
@Serializable
data class SettingsDto(
    val theme: String,
    val dynamicColor: Boolean,
    val accentHue: Float,
    val font: String,
    val textScale: Float,
    val weekStart: String,
    val defaultReminderMinutes: Int,
    /** 1.6.2; older backups leave the current choice. A sound picked from the phone may be missing on another phone: it then plays Asusual's. */
    val alarmSound: String? = null,
    val alarmVibrate: Boolean? = null,
    /** 2.0.0: the `Feature` keys that are on. Older backups turn on what their habits use. */
    val features: List<String>? = null,
)

class BackupException(
    val reason: Reason,
    message: String,
    cause: Throwable? = null,
    /** The value that couldn't be read, for [Reason.BAD_DATE]. */
    val detail: String = "",
) : Exception(message, cause) {
    /** Why the file was rejected; the UI shows its own translated text for each. */
    enum class Reason { DAMAGED, NOT_ASUSUAL, NEWER, BAD_DATE }
}

/** Converts between the database and a [BackupFile], and reads and writes JSON and CSV. */
class BackupManager(
    private val repository: HabitRepository,
    private val settings: SettingsRepository,
    /** Before other data takes its place: a running timer belongs to a habit that may be gone. */
    private val onReplace: () -> Unit = {},
) {

    suspend fun createBackup(now: Long = System.currentTimeMillis()): BackupFile {
        val (habits, entries, notes) = repository.snapshot()
        return BackupFile(
            exportedAt = now,
            habits = habits.map {
                HabitDto(
                    it.id, it.name, it.icon, it.colorHue, it.trackType.name, it.target, it.unit, it.durationUnit.name, it.step, it.daysMask,
                    it.reminderMinutes, it.askForNote, it.showOnWidget, it.sortOrder, it.archived, it.createdAt,
                    it.reminderType.name.lowercase(), it.reminderTimes().drop(1), it.timesPerWeek, it.atMost, it.pauses, it.healthSource.name,
                )
            },
            entries = entries.map { EntryDto(it.habitId, LocalDate.ofEpochDay(it.date).toString(), it.status.name, it.amount, it.loggedAt, it.fromHealth) },
            notes = notes.map { NoteDto(it.id, it.habitId, LocalDate.ofEpochDay(it.date).toString(), it.text, it.updatedAt) },
            settings = settings.settings.first().let {
                SettingsDto(
                    theme = it.theme.mode.name,
                    dynamicColor = it.theme.dynamicColor,
                    accentHue = it.theme.accentHue,
                    font = it.theme.font.name,
                    textScale = it.theme.textScale,
                    weekStart = it.weekStart.name,
                    defaultReminderMinutes = it.defaultReminderMinutes,
                    alarmSound = it.alarmSound,
                    alarmVibrate = it.alarmVibrate,
                    features = it.features.map { feature -> feature.key },
                )
            },
        )
    }

    @OptIn(ExperimentalSerializationApi::class)
    suspend fun exportJson(out: OutputStream) = json.encodeToStream(createBackup(), out)

    fun encode(backup: BackupFile): String = json.encodeToString(BackupFile.serializer(), backup)

    /**
     * Replaces everything in the database with [backup]. Validates first; on error nothing changes.
     * Returns what was there before, for Undo.
     */
    suspend fun restore(backup: BackupFile): BackupFile {
        val (habits, entries, notes) = toDatabase(backup)
        val before = createBackup()
        onReplace()
        repository.replaceAll(habits, entries, notes)
        backup.settings?.let { dto ->
            val current = settings.settings.first()
            settings.restore(
                current.copy(
                    theme = ThemeSettings(
                        mode = enumOr(dto.theme, current.theme.mode),
                        dynamicColor = dto.dynamicColor,
                        accentHue = dto.accentHue,
                        font = enumOr(dto.font, current.theme.font),
                        textScale = dto.textScale.coerceIn(0.85f, 1.3f),
                    ),
                    weekStart = enumOr(dto.weekStart, current.weekStart),
                    defaultReminderMinutes = dto.defaultReminderMinutes.coerceIn(0, 24 * 60 - 1),
                    alarmSound = dto.alarmSound?.takeIf { it.isNotBlank() } ?: current.alarmSound,
                    alarmVibrate = dto.alarmVibrate ?: current.alarmVibrate,
                    features = dto.features?.let { Feature.of(it) } ?: (current.features + Feature.usedIn(habits)),
                ),
            )
        }
        return before
    }

    /** What the CSV in [text] would add to the data as it is now, or null if none of it can be read. */
    suspend fun readCsv(text: String): CsvImport? {
        val (habits, entries, notes) = repository.snapshot()
        return CsvImport.read(text, habits, entries, notes, HABIT_HUES)
    }

    /** Adds [plan]; the result undoes it. */
    suspend fun add(plan: CsvImport): suspend () -> Unit = repository.addImport(plan)

    /** One row per logged day, with its note if there is one. Dates are ISO; opens in any spreadsheet. */
    suspend fun exportCsv(out: OutputStream) {
        val (habits, entries, notes) = repository.snapshot()
        out.bufferedWriter().use { w -> w.write(csv(habits, entries, notes)) }
    }

    companion object {
        private val json = Json {
            prettyPrint = true
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        /** The rows [backup] restores. Throws [BackupException] when habit ids repeat. */
        fun toDatabase(backup: BackupFile): Triple<List<Habit>, List<Entry>, List<Note>> {
            // Backups from before 1.1 can hold DURATION habits, stored in minutes. They become AMOUNT
            // habits in "min" or "h", like database migration 3→4 does; hours divide amounts by 60.
            val legacyHours = backup.habits.filter { it.trackType == "DURATION" && it.durationUnit == "HOURS" }.mapTo(HashSet()) { it.id }
            val habits = backup.habits.map {
                val duration = it.trackType == "DURATION"
                val hours = it.id in legacyHours
                Habit(
                    id = it.id, name = it.name, icon = it.icon, colorHue = it.colorHue,
                    trackType = if (duration) TrackType.AMOUNT else enumOr(it.trackType, TrackType.CHECK),
                    target = if (hours) it.target / 60 else it.target,
                    unit = when {
                        hours -> "h"
                        duration -> "min"
                        else -> it.unit
                    },
                    step = when {
                        hours -> 0.25
                        duration -> 5.0
                        else -> it.step.takeIf { s -> s > 0 } ?: 1.0
                    },
                    daysMask = it.daysMask and 0b111_1111, reminderMinutes = it.reminderMinutes?.takeIf { m -> m in 0 until 24 * 60 },
                    askForNote = it.askForNote, showOnWidget = it.showOnWidget, sortOrder = it.sortOrder,
                    archived = it.archived, createdAt = it.createdAt,
                    reminderType = if (it.reminderType.equals("alarm", ignoreCase = true)) ReminderType.ALARM else ReminderType.NOTIFICATION,
                    extraReminders = it.extraReminders.filter { m -> m in 0 until 24 * 60 }.joinToString(","),
                    timesPerWeek = it.timesPerWeek?.coerceIn(1, 6),
                    atMost = it.atMost,
                    // Read and written back, so a damaged value is dropped instead of kept.
                    pauses = encodePauses(parsePauses(it.pauses)),
                    healthSource = enumOr(it.healthSource, HealthSource.NONE),
                )
            }
            val ids = habits.mapTo(HashSet()) { it.id }
            if (ids.size != habits.size) throw BackupException(BackupException.Reason.DAMAGED, "This backup is damaged and can't be imported.")
            val entries = backup.entries
                .filter { it.habitId in ids }
                .map { Entry(it.habitId, parseDate(it.date), enumOr(it.status, EntryStatus.DONE), if (it.habitId in legacyHours) it.amount / 60 else it.amount, it.loggedAt, it.fromHealth) }
                .distinctBy { it.habitId to it.date }
            val notes = backup.notes
                .filter { it.habitId in ids }
                .map { Note(it.id, it.habitId, parseDate(it.date), it.text, it.updatedAt) }
                .distinctBy { it.id }
            return Triple(habits, entries, notes)
        }

        /** Reads and checks a backup file without touching the database. */
        fun parse(input: InputStream): BackupFile {
            val backup = try {
                // Windows editors put a mark in front of the text, which isn't JSON.
                json.decodeFromString(BackupFile.serializer(), input.readBytes().decodeToString().removePrefix("\uFEFF"))
            } catch (e: SerializationException) {
                throw BackupException(BackupException.Reason.NOT_ASUSUAL, "This isn't an Asusual backup file.", e)
            } catch (e: IllegalArgumentException) {
                throw BackupException(BackupException.Reason.NOT_ASUSUAL, "This isn't an Asusual backup file.", e)
            }
            if (backup.app != BackupFile.APP_ID) throw BackupException(BackupException.Reason.NOT_ASUSUAL, "This isn't an Asusual backup file.")
            if (backup.version > BackupFile.FORMAT_VERSION) {
                throw BackupException(BackupException.Reason.NEWER, "This backup was made by a newer version of Asusual. Update the app, then try again.")
            }
            return backup
        }

        fun csv(habits: List<Habit>, entries: List<Entry>, notes: List<Note>): String {
            val byId = habits.associateBy { it.id }
            val noteFor = notes.groupBy { it.habitId to it.date }.mapValues { (_, n) -> n.joinToString(" / ") { it.text } }
            val rows = entries.sortedWith(compareBy({ it.date }, { byId[it.habitId]?.sortOrder ?: 0 }))
            return buildString {
                appendLine("date,habit,status,amount,target,unit,note")
                for (e in rows) {
                    val h = byId[e.habitId] ?: continue
                    appendLine(
                        listOf(
                            LocalDate.ofEpochDay(e.date).toString(), h.name, e.status.name.lowercase(),
                            number(e.amount), number(h.target), h.unit, noteFor[h.id to e.date].orEmpty(),
                        ).joinToString(",") { field(it) },
                    )
                }
            }
        }

        /** Quotes a CSV field when it holds a comma, quote or line break. */
        fun field(value: String): String =
            if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + value.replace("\"", "\"\"") + "\"" else value

        private fun number(v: Double) = if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()

        private fun parseDate(s: String): Long = try {
            LocalDate.parse(s).toEpochDay()
        } catch (e: java.time.format.DateTimeParseException) {
            throw BackupException(BackupException.Reason.BAD_DATE, "The backup has a date that can't be read: $s", e, detail = s)
        }

        private inline fun <reified E : Enum<E>> enumOr(name: String, default: E): E =
            enumValues<E>().firstOrNull { it.name == name } ?: default
    }
}
