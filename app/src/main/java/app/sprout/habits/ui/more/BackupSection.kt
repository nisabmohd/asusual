package app.sprout.habits.ui.more

import kotlinx.coroutines.delay
import app.sprout.habits.ui.components.confirm
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.provider.OpenableColumns
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import app.sprout.habits.data.backup.CsvImport
import app.sprout.habits.ui.components.LocalPendingUndo
import app.sprout.habits.ui.theme.IconSizeSmall
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.sprout.habits.R
import app.sprout.habits.ui.components.ButtonRole
import app.sprout.habits.ui.components.PromptSheet
import app.sprout.habits.data.ExportFormat
import app.sprout.habits.data.SettingsRepository
import app.sprout.habits.data.backup.BackupException
import app.sprout.habits.data.backup.BackupFile
import app.sprout.habits.data.backup.BackupManager
import app.sprout.habits.ui.components.ChoiceRow
import app.sprout.habits.ui.components.ChoiceSheet
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Export to file and Import from file, through the system file picker (no storage permission). */
class FileBackupActions(
    /** Opens the file picker to save a backup in [format]. */
    val export: (ExportFormat) -> Unit,
    /** Opens the file picker for a JSON backup (replaces the data) or a CSV (adds to it); both ask first. */
    val import: () -> Unit,
    /** Copies what to tell an AI so it turns old data into a CSV Asusual reads. */
    val copyInstructions: () -> Unit,
)

/** How long the check stays after copying the instructions. */
private const val COPIED_MS = 2_000L

/** The two import rows, the same in every build. */
internal fun importRows(files: FileBackupActions): Array<@Composable ColumnScope.() -> Unit> = arrayOf(
    { SettingsRow(stringResource(R.string.import_from_file), stringResource(R.string.import_desc), onClick = files.import) { Chevron() } },
    {
        // A check in place of the copy icon for a moment, so it is clear the tap worked.
        var copies by remember { mutableIntStateOf(0) }
        var copied by remember { mutableStateOf(false) }
        LaunchedEffect(copies) {
            if (copies == 0) return@LaunchedEffect
            copied = true
            delay(COPIED_MS)
            copied = false
        }
        val haptics = LocalHapticFeedback.current
        SettingsRow(stringResource(R.string.ai_instructions), stringResource(R.string.ai_instructions_desc), onClick = { haptics.confirm(); copies++; files.copyInstructions() }) {
            Icon(painterResource(if (copied) R.drawable.ic_check else R.drawable.ic_copy), contentDescription = null, modifier = Modifier.size(IconSizeSmall))
        }
    },
)

/** A file picked for import that can be added or restored, or that can't be read. */
private sealed interface Picked {
    class Json(val file: BackupFile) : Picked
    class Csv(val name: String, val plan: CsvImport) : Picked
    data object Unreadable : Picked
}

/**
 * The file backup flows of Backup & restore. Also shows the question after a file is picked for
 * import: "Replace current data?" for JSON, "Add 3 habits and 92 days?" for CSV; both offer Undo. A finished export is remembered for the foss build's "Last exported".
 */
@Composable
fun rememberFileBackup(backup: BackupManager, repository: SettingsRepository, onMessage: (String) -> Unit): FileBackupActions {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val undo = LocalPendingUndo.current
    // Saveable, and read again: the question stays when the phone is turned.
    var file by rememberSaveable { mutableStateOf<Uri?>(null) }
    var picked by remember { mutableStateOf<Picked?>(null) }

    fun write(uri: Uri?, block: suspend (java.io.OutputStream) -> Unit, done: String) {
        uri ?: return
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { block(it) }
                }
            }
            if (result.isSuccess) repository.setExported()
            onMessage(if (result.isSuccess) done else context.getString(R.string.save_failed))
        }
    }

    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        write(uri, { backup.exportJson(it) }, context.getString(R.string.backup_saved))
    }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        write(uri, { backup.exportCsv(it) }, context.getString(R.string.csv_saved))
    }
    fun close() {
        file = null
        picked = null
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) file = uri }
    LaunchedEffect(file) {
        val uri = file ?: return@LaunchedEffect
        val problem = try {
            picked = withContext(Dispatchers.IO) {
                val bytes = context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                // By what is in it: file names and types from other apps can't be trusted.
                if (bytes.firstOrNull { it > ' '.code } == '{'.code.toByte()) {
                    Picked.Json(BackupManager.parse(bytes.inputStream()))
                } else {
                    backup.readCsv(bytes.decodeToString())?.let { Picked.Csv(context.fileName(uri), it) } ?: Picked.Unreadable
                }
            }
            if ((picked as? Picked.Csv)?.plan?.isEmpty == true) context.getString(R.string.csv_nothing_new) else null
        } catch (e: BackupException) {
            context.backupError(e)
        } catch (_: java.io.IOException) {
            context.getString(R.string.read_failed)
        } catch (_: SecurityException) {
            // Android no longer lets us read it, after the app was closed in between.
            context.getString(R.string.read_failed)
        }
        if (problem != null) {
            close()
            onMessage(problem)
        }
    }

    fun copyInstructions() {
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(
            ClipData.newPlainText(context.getString(R.string.ai_instructions), context.getString(R.string.ai_instructions_text)),
        )
        onMessage(context.getString(R.string.ai_instructions_copied))
    }

    when (val choice = picked) {
        null -> Unit
        is Picked.Json -> PromptSheet(
            title = stringResource(R.string.replace_data_title),
            text = stringResource(
                R.string.replace_data_text,
                pluralStringResource(R.plurals.habit_count, choice.file.habits.size, choice.file.habits.size),
                pluralStringResource(R.plurals.logged_day_count, choice.file.entries.size, choice.file.entries.size),
                pluralStringResource(R.plurals.note_count, choice.file.notes.size, choice.file.notes.size),
            ),
            action = stringResource(R.string.replace),
            onAction = {
                close()
                undo.launch {
                    try {
                        val before = backup.restore(choice.file)
                        undo.offer(context.getString(R.string.backup_restored)) { backup.restore(before) }
                    } catch (e: BackupException) {
                        onMessage(context.backupError(e))
                    } catch (_: android.database.sqlite.SQLiteException) {
                        onMessage(context.getString(R.string.restore_failed))
                    }
                }
            },
            onDismiss = { close() },
            actionRole = ButtonRole.Destructive,
        )
        is Picked.Csv -> {
            val plan = choice.plan
            val what = importedCounts(plan)
            PromptSheet(
                title = stringResource(R.string.csv_add_title, what),
                text = stringResource(R.string.csv_add_text, choice.name),
                warning = if (plan.failed > 0) pluralStringResource(R.plurals.csv_rows_failed, plan.failed, plan.failed) else null,
                action = stringResource(R.string.action_add),
                onAction = {
                    close()
                    undo.launch {
                        try {
                            val takeOut = backup.add(plan)
                            undo.offer(context.getString(R.string.csv_added, what)) { takeOut() }
                        } catch (_: android.database.sqlite.SQLiteException) {
                            onMessage(context.getString(R.string.read_failed))
                        }
                    }
                },
                onDismiss = { close() },
            )
        }
        Picked.Unreadable -> PromptSheet(
            title = stringResource(R.string.csv_unreadable_title),
            text = stringResource(R.string.csv_unreadable_text),
            action = stringResource(R.string.action_ok),
            onAction = { close() },
            onDismiss = { close() },
            secondary = stringResource(R.string.ai_instructions_short),
            onSecondary = { close(); copyInstructions() },
        )
    }

    return remember(exportJson, exportCsv, import) {
        FileBackupActions(
            export = { format ->
                when (format) {
                    ExportFormat.JSON -> exportJson.launch("asusual-backup-${LocalDate.now()}.json")
                    ExportFormat.CSV -> exportCsv.launch("asusual-${LocalDate.now()}.csv")
                }
            },
            import = { import.launch(IMPORT_TYPES) },
            copyInstructions = ::copyInstructions,
        )
    }
}

/** JSON and CSV, under every type file managers give them. */
private val IMPORT_TYPES = arrayOf("application/json", "text/csv", "text/comma-separated-values", "application/csv", "application/vnd.ms-excel", "application/octet-stream", "text/plain")

/** "3 habits and 92 days", or "92 days" when it only fills in habits already there. */
@Composable
private fun importedCounts(plan: CsvImport): String {
    val days = pluralStringResource(R.plurals.csv_day_count, plan.entries.size, plan.entries.size)
    if (plan.habits.isEmpty()) return days
    return stringResource(R.string.csv_counts, pluralStringResource(R.plurals.habit_count, plan.habits.size, plan.habits.size), days)
}

/** The picked file's name, for "From old-habits.csv." */
private fun Context.fileName(uri: Uri): String =
    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
        ?: uri.lastPathSegment.orEmpty().substringAfterLast('/')

/** File format: a JSON backup (can be imported again) or CSV (for spreadsheets). */
@Composable
fun ExportFormatSheet(selected: ExportFormat?, onPick: (ExportFormat) -> Unit, onDismiss: () -> Unit) {
    ChoiceSheet(title = stringResource(R.string.export_format), onDismiss = onDismiss) {
        ExportFormat.entries.forEach { format ->
            ChoiceRow(stringResource(formatName(format)), stringResource(formatDesc(format)), selected == format) { onPick(format) }
        }
    }
}

fun formatName(format: ExportFormat) = when (format) {
    ExportFormat.JSON -> R.string.json
    ExportFormat.CSV -> R.string.csv
}

private fun formatDesc(format: ExportFormat) = when (format) {
    ExportFormat.JSON -> R.string.export_json_desc
    ExportFormat.CSV -> R.string.export_csv_desc
}

internal fun android.content.Context.backupError(e: BackupException): String = when (e.reason) {
    BackupException.Reason.DAMAGED -> getString(R.string.backup_error_damaged)
    BackupException.Reason.NOT_ASUSUAL -> getString(R.string.backup_error_not_asusual)
    BackupException.Reason.NEWER -> getString(R.string.backup_error_newer)
    BackupException.Reason.BAD_DATE -> getString(R.string.backup_error_date, e.detail)
}
