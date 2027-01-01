---
name: habit-editing
description: Creating, editing, reordering, archiving and deleting habits, and how to verify them. Use when changing the habit editor or Manage habits.
---

# Habit editing

**Code**
- `ui/edit/EditHabitScreen.kt`, `EditHabitViewModel.kt` (route `EditHabitRoute(habitId)`, 0 = new). Saves keep fields the form doesn't show.
- `ui/manage/ManageHabitsScreen.kt`: drag to reorder (with Move up/down accessibility actions), archive/restore, delete with confirmation (`DeleteHabitSheet`, a `PromptSheet`). Edit habit ends with the Archive | Delete `ButtonPair`; its Reminder card opens the Reminder sheet (see the reminders skill).
- Data: `data/Entities.kt` (`Habit`, `daysMask` Monday = bit 0), `HabitRepository.saveHabit/reorderHabits/setArchived/deleteHabit` (delete cascades to entries and notes).

**Verify:** `python3 tools/verify/smoke.py new_habit`. Manually: edit a habit, change nothing, save, and confirm its days are unchanged (pull the DB: `adb exec-out run-as app.sprout.habits cat databases/sprout.db > /tmp/s.db` plus the `-wal`/`-shm` files, then `sqlite3`).

**Pitfalls**
- Day toggles are 44 dp circles inside 48 dp touch boxes; the day name is the TalkBack label, the single letter is hidden.
- Turning a reminder on asks for the notification permission.
- **Icon and colour (`ui/edit/IconColorSheet.kt`, 2026-12-31):** the habit's tile opens it; twelve icons (`HabitIcon.SUGGESTED`, the current one first when it isn't among them), All icons (`IconPickerSheet`) and the eight colours. A tap changes the form at once.
- Several reminder times: the form's `times` are always sorted; the first is `reminderMinutes`, the rest `extraReminders` ("780,1080"). Every time is a chip, the first one included; removing the only one turns the reminder off.
- At most hides Any days: `HabitForm.weekly` is false for a limit even if `anyDays` was left on.
- Pause and Resume act at once and close the editor; they don't save other edits in the form.

- **An extra that is off** (More → Habit options, Reminders & alarms) hides Limits (▾ and Count it as), Health Connect and the Alarm type; the form keeps their values, so saving never drops them (`FeaturesTest.editingKeepsWhatIsHidden`).
