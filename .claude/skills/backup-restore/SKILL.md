---
name: backup-restore
description: JSON export/import (habits, entries, notes and preferences) and CSV export and import through the system file picker. Use when changing the backup format, import or export.
---

# Backup and restore

**Code:** `data/backup/Backup.kt` — `BackupFile` (versioned DTOs, separate from Room entities; `settings` is optional so older files still import), `BackupManager.parse` (validation, clear errors), `restore` (one transaction, then preferences), `csv`. UI: `ui/more/BackupSection.kt` (`CreateDocument` / `OpenDocument`, no storage permission). Unit tests: `BackupFormatTest`, `ImportEdgeCasesTest`; the import and export flows with a stand-in for the file picker: `BackupScreenTest`; Room 5 to 6: `MigrationTest`.

**Verify:** More → Backups → Export to file (foss: Export now) → JSON → Save; read it with `adb exec-out cat /sdcard/Download/<file>`; change data or settings; Backups → Import from file → Replace; confirm everything is back. A non-backup JSON must show "This isn't an Asusual backup file." and change nothing.

**Pitfalls:** Windows editors put a byte order mark in front of a file; `BackupManager.parse` and `CsvImport.read` take it off first. Bump `FORMAT_VERSION` only for incompatible changes; add new fields with defaults. Check under R8 with a release build (kotlinx.serialization).

## Google Drive (play and github, 1.5.0)
Everything is in `docs/DRIVE-BACKUP.md`: the UI (`ui/more/BackupRestoreScreen.kt`, `DriveSection.kt`; file flows in `BackupSection.kt`), the data format (gzipped JSON in `drive.appdata`, newest 10 kept), the JobScheduler schedule (`DriveBackupJob`, `domain/BackupSchedule.kt`), every edge case handled, and how to test. Code in `src/drive`, stand-in in `src/noDrive` (foss). Debug builds fake the connected state with `DriveStateActivity`. Smoke: `python3 tools/verify/smoke.py drive`.
- `SettingsDto.features` carries the extras that are on (`data/Feature.kt`); when a backup has none, what its habits use is turned on (`Feature.usedIn`).

## CSV import and Undo (2.0.0)
`data/backup/CsvImport.kt` reads a CSV against what the app has (columns by name, `CsvImportTest`), `HabitRepository.addImport` writes it in one transaction and returns what takes it out again. JSON or CSV is decided by the file's first character, not its name. `BackupManager.restore` returns the data from before; both imports and a Drive restore offer it through `LocalPendingUndo`, shown by `PendingUndoHost` in `BackupRestoreScreen`. The copy icon is a check for 2 seconds after copying (`COPIED_MS`). The AI prompt is `ai_instructions_text` (not translated: it names the English columns).
