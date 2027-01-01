# Features

What Asusual does today, and where each part lives in the code. Paths are under `app/src/main/java/app/sprout/habits/`.

## Today

The home screen shows the date, a score card for today, and every habit scheduled for today.

A habit card has four looks: open (an empty circle), done (filled with the habit's color and a check), partial (filled as far as the amount goes, with a ring showing the percentage) and skipped (dimmed). Swipe right to mark it done, swipe left to skip it (a swipe has to drag the card past half its width, so scrolling never logs a habit), tap the circle to toggle done, and press and hold to log an amount, pick an outcome and add a note. Each change can be undone from the snackbar. Swiping the opposite way also undoes: swipe left on a done habit or right on a skipped one to clear it. The press-and-hold sheet has an Undo button when the day already has an entry. A done check-off card shows when it was logged ("Done at 6:52 AM"). Skipping a habit that asks for a note opens the sheet with the cursor in the note field.

When the day's habits fall into at least two parts of the day (by their first reminder: Morning, Afternoon, Evening, Any time), Today groups them under those headers, with "3 of 3" once a group is finished. A habit kept on any days of the week moves to "Done for this week" when it reaches its goal. Paused habits aren't listed.

Habits measured in minutes or hours have a **timer** in the press-and-hold sheet. It counts on from what is logged, keeps going with the app closed (one quiet notification with Stop) until midnight, when it saves to the day it started and fills in the amount; Stop on the card or the notification logs it, with Undo. One timer runs at a time.

Code: `ui/today/`, scoring in `domain/Scoring.kt`, groups in `domain/DayPart.kt`, the timer in `notify/HabitTimer.kt` and `notify/TimerNotification.kt`.

Every tab starts with the same header (`ui/components/TabHeader.kt`): the title, the date or date range under it, and 48 dp round buttons on the right. Other screens use the same round buttons (`HeaderIconButton`) for back, close, edit, archive and delete.

## Get started

The first run (`ui/WelcomeScreen.kt`) is one page that shows what Asusual looks like in use, then two steps with dots on top and Skip at the top right. Step 1 picks habits: five suggestions (Wake up at 7, Read, Drink water, Workout, Evening journal; `data/StarterHabits.kt`), or your own from the last row, which opens a sheet with the Name field (a name that is already in the list ticks that one). Step 2 is a practice card (the real Today card and amount sheet, nothing saved) that ticks off swipe right, swipe left, tap the circle, press and hold, Undo and add a note; the note then shows as a Journal note card. Nothing is saved until the end. With nothing picked, Today opens on its empty state.

There are no sample habits since 2.0.0; installs from before keep theirs as ordinary habits. For the first week Today has one card under the score, **Want more?**, with Not now and Have a look (`ui/today/FeaturesCard.kt`). Have a look opens **Make it yours** (`ui/today/MakeItYoursSheet.kt`), the six extras as switches. Not now, or closing that sheet, puts the card away for good.

Debug builds have the designs' habits with two weeks of history for screenshots: `adb shell am start -n app.sprout.habits/.SampleDataActivity` on an empty app (`--es features all` turns on every extra).

## Extras

A new install has only what every habit needs. The rest are switches on the page they belong to: time-of-day groups, limits, the timer and Health Connect (where the phone has it) in **More → Habit options** (`ui/more/HabitOptionsScreen.kt`, with the first day of the week), alarms in **Reminders & alarms**, and the note prompt in **More → Journal** (`ui/more/JournalSettingsScreen.kt`, with the writing suggestions).

Turning one off only hides its controls. A habit that already has a limit, an alarm or Health Connect keeps it, also when it is edited; if habits use it, a sheet names them and asks first. A timer that is running can still be stopped. With alarms off, Reminders & alarms has only what notifications need.

An update from an earlier version turns on what the habits already use, once. The switches are in the JSON backup; a backup from before turns on what its habits use.

Code: `data/Feature.kt` (the stored keys never change), `SettingsRepository.setFeature` / `startFeatures`, `LocalFeatures` in the UI.

## Habits

Habits are created and edited on one screen: name, icon and colour (a tap on the tile opens a sheet with 12 icons, all 77 in a searchable one, and 8 colours), how it's tracked (Check off, or Measure: a target in any unit, like 20 pages, 8000 steps, 45 min or 7 h), the days it's scheduled, a reminder, whether to ask for a note after a skip, and whether it appears on widgets. Manage habits lets you drag to reorder, archive, restore and delete. Archive and Delete ask first, then the Undo bar puts the habit back (a deleted one with its days and notes).

Measure habits have a step: how far − / + and the slider move when logging (1 page, 500 steps, 0.25 h). Before 1.1 there was a separate Duration type; the database migration and backup import turn those habits into Measure habits in "min" (step 5) or "h" (step 0.25).

**Days a week.** Instead of fixed weekdays a habit can ask for 1 to 6 days a week, on any days. An empty day is free, not a skip; the score and the streak ("4-week streak") go by the week.

**Limits.** A measured habit can count towards a target or stay under a limit ("At most 2 cups"): tap the Target label to choose. A day at or under the limit is Done once it's over, also with nothing logged; going over ends the streak.

**Pause.** Edit habit → Pause stops a habit for a few days, until a date or until you resume it: no reminders, and the paused days don't count for the score or the streak.

**Health Connect** (Android 14 and later). A measured habit can fill itself in with steps, sleep or exercise minutes. Asusual only reads the kind you pick, when the app opens, and never replaces what you logged by hand.

The Habits tab has a Week view (seven day marks per habit, with arrows to earlier weeks; tap any past day to edit it in the same sheet as Today, or a day before the habit was added to start it earlier) and an Overall view (a 26-week heatmap per habit with its current and best streak). Tapping a habit opens its detail screen (round back, edit, archive and delete buttons in the header) with the days done this month, best streak, note count, a month calendar (tap a past day to edit it) and its notes.

The share button on a habit's page makes a picture of its streak and the last eight weeks and opens Android's share sheet; notes are never on it.

Code: `ui/edit/`, `ui/manage/`, `ui/habits/`, `ui/detail/` (`ShareStreak.kt`), statistics in `domain/Stats.kt`, pauses in `domain/Pause.kt`, `data/HealthConnect.kt`.

## Journal and notes

A note belongs to one habit and one day. The Journal tab lists notes newest first, grouped by day; each note shows the habit, that day's outcome and the time it was written ("written Thu, 11:28 PM" when that was a later day), and the text. It opens on all notes. The two buttons at the top open bottom sheets to pick dates or one or more habits; while one is on, it shows as a chip under the title, and its ✕ clears it. When nothing matches, the Journal says which filter is hiding the notes and offers "Show all notes". A button whose filter is on is tinted and gets a small dot. When you write a new note for a habit and day that already have one, that note opens so you add to it. Add note starts on the habit logged last that day that has no note yet, else the first one due without a note, else any without one; only when every habit has its note does it open a written one. Notes can be added from Today, the Journal, a habit's detail screen or the press-and-hold sheet, and edited or deleted later. While you write, New note offers suggestions, worked out on the phone from a fixed list of starter phrases and your own notes (nothing is sent anywhere): before typing, "Quick start" phrases for the day's outcome (with the openers you use most) and "Your recent notes" for the habit; while typing, the rest of a sentence you wrote before in muted text after the cursor, "Finish with" endings and "Similar notes". The placeholder asks a question that fits the day ("What got in the way?" after a skip). More → Journal turns suggestions off or clears what they learned; the notes stay. Press and hold a note card in the Journal for a sheet with Edit note, Share and Delete note; deleting shows an Undo snackbar.

Code: `ui/journal/`, `ui/note/`.

## Insights

A summary for a range of dates: this week by default (a selected "This week" chip under the title), or any range from the calendar button (it takes the chip's place, with ✕ to go back to this week), for all habits or the ones you pick. It shows the average score with a bar per habit and the done and partial counts; a Patterns card with the weekday that goes best and the habit that dropped most against the range before; a bar per weekday (one per week for ranges over two weeks); and a row per habit with its days kept and a score ring, sorted by score or by streak (the ring then shows the streak within the chosen dates). Tapping a bar shows its numbers, and tapping a habit opens it. Until a habit that isn't archived has been logged, it says there is nothing to show yet. A past day with no entry counts as 0 in the score; only a day marked Skip is left out.

Code: `ui/insights/`.

## Reminders

Each habit can have up to five reminder times on its scheduled days, all as a **notification** or an **alarm** (1.6.0). While the reminder is on, each time is a chip under it, the first one included: tap one to change it, ✕ to remove it (✕ on the only one turns the reminder off). Later times stay quiet once the habit is Done or Skip that day, and all of them while it is paused or its week is done. Tapping New habit's Reminder card opens one sheet: the time (the one time wheel, the same as Burrow's: hour, minute in 5s, AM/PM over a pill band; `ui/components/TimePickerSheet.kt`), then Notification ("A quiet nudge in your notifications") or Alarm ("Rings full screen until you act"), then Set reminder.

A notification shows what's left for today and has buttons: Done and Dismiss; a measured habit also gets +step (e.g. "+5 pages", and the line updates to what's left). Logging from a notification counts like logging in the app, and Today offers Undo the next time it opens. An alarm rings with the alarm sound until answered, over the lock screen: slide to mark done, Log amount (a measured habit: the amount sheet, right there) or Skip today (a check-off habit), Snooze 10 min, or Dismiss; Open Asusual unlocks and opens the habit; the power button silences it, and a volume button stops the sound but keeps the screen. Alarms at the same time ring as one, one habit after another ("1 of 2"). Logging the habit anywhere, even part of it, stops its alarm. Unanswered, it stops after 10 minutes and leaves a "missed at" notification. While the phone is in use, or when Android 14+ doesn't allow full-screen alarms, it rings as a notification with the same three buttons; when the screen is off or locked it fills the screen. Music pauses while it rings and plays again after. A habit already Done or Skip today gets no reminder and no alarm; a Partial one still does. Reminders are exact when "Alarms & reminders" is allowed, otherwise within 10 minutes.

**Setting up alarms (1.6.2).** Picking Alarm when Android hasn't allowed everything opens **Set up alarms**: Send notifications, Ring alarms on time and Show alarms full screen, each with a switch that shows whether it's on (tap to open that settings page; it updates when you come back), then "Use a notification" or Allow, which goes through what is missing, and Done once all is on. Under **On this phone** there is also an optional **Show over other apps** switch (when it's on, Asusual opens the ringing screen itself if Android didn't, when the phone is off or locked) and "Lock screen & pop-ups" / "Battery" rows that open Asusual's page in the phone's settings; More → Reminders & alarms has the same rows. That screen also has the default reminder time, **Alarm sound** (Asusual, Asusual · Soft, the phone's alarm sound, or any sound picked from the phone; tap one to hear it) and **Vibrate**. Both are in backups. **Notification sound** opens Android's page for it. At 9 PM, habits that were skipped and ask for a note get a prompt with Add note (opens New note for that day) and Done.

Code: `notify/`, `ui/alarm/`, timing in `domain/ReminderTime.kt`.

## Widgets

Four home-screen widgets: This week (every habit with its week), Today (a progress ring and the next habits, with a circle to mark each done), Today strip (a slim bar per habit), and Streak (one habit's current streak and last seven days). They follow the phone's colors (wallpaper colors on Android 12+) and its light or dark mode, whatever the app's own theme is set to. They update after every change made in the app or on a widget, and show a light placeholder while loading instead of a blank box.

| Today | This week | Today strip | Streak |
| --- | --- | --- | --- |
| ![](screenshots/14-widget-today.png) | ![](screenshots/15-widget-week.png) | ![](screenshots/16-widget-strip.png) | ![](screenshots/17-widget-streak.png) |

Code: `widget/`.

## Backup

Everything, including preferences, can be exported to a JSON file and imported again through the system file picker. The app needs no storage permission. A CSV export opens in any spreadsheet.

**Import from file** takes both. JSON replaces everything. CSV adds: columns by name in any order (`date`, `habit` and `status` are needed; `amount`, `target`, `unit` and `note` are optional), days already logged stay as they are, a new name becomes a new habit. It asks first ("Add 3 habits and 92 days?", and how many rows couldn't be read). Undo takes out exactly what was added, or puts the old data back after a JSON import or a Drive restore. Files saved again by Windows programs, which put a byte order mark in front, are read too. **Copy instructions for AI** copies a prompt that turns old data into that CSV in any AI chat, and its icon is a check for 2 seconds; Asusual itself has no AI and sends nothing. Code: `data/backup/CsvImport.kt`.

Since 1.5.0 backup has its own screen: More → **Backups** opens **Backup & restore**, which starts with a card showing the last backup and the one action that matters (Back up now, Try again, Connect Google Drive, or Export now in the F-Droid build). The Google Play and GitHub builds can also back up to the user's own Google Drive: Connect an account, then Back up now, a schedule (every night while charging, weekly, monthly or off; Wi-Fi only by default) and Restore from any of the last 10 backups. The files sit in Drive's hidden app folder, which only Asusual can see. Details and edge cases: [`DRIVE-BACKUP.md`](DRIVE-BACKUP.md). The F-Droid build has no Drive.

Code: `data/backup/`, `ui/more/BackupRestoreScreen.kt`, `ui/more/BackupSection.kt`, `ui/more/DriveSection.kt`, `src/drive/`.

## Settings

The More tab covers backup, the app language (English, Hindi, Spanish, German, French, Portuguese (Brazil), Japanese or the phone's language, applied at once), theme (system, light, dark), dynamic color or an accent color, font (a sheet like Language: Lexend, system, Space Grotesk, Outfit, Atkinson Hyperlegible, each shown in itself), text size, the first day of the week, the default reminder time, notification settings and About.

Code: `ui/more/`, `data/SettingsRepository.kt`, `ui/theme/`, `AppLanguage.kt`; text in `res/values*/strings.xml`.

## Shortcuts and links

Long-press Asusual's icon for **Add note** and **New habit** (1.5.0). `asusual://` links open a tab (`asusual://today`, `habits`, `journal`, `insights`, `more`), New note (`asusual://note/new`), New habit (`asusual://habit/new`) or a habit's page (`asusual://habit/<id>`); they never change data. `weft://` and `sprout://` (the app's earlier names) work the same. Widgets and notifications use the same path, so a habit that was deleted opens nothing.

Code: `ui/nav/AppLink.kt`, `res/xml/shortcuts.xml`.

## Updates

The GitHub build checks GitHub Releases for a newer version: from About → Check for updates, and on its own at most once a day. A newer version shows the Update available sheet with up to five What's new lines from the release notes; Update downloads the APK with progress, checks it against the release's SHA256SUMS.txt and opens Android's installer (Android asks once to allow installs from Asusual). Later hides that version until the next one. More → About Asusual shows an "Update available" pill. The update sheet and the support prompt never show on the same launch. The F-Droid build has no checker; F-Droid updates it. The Play build (1.5.0) uses Google Play's In-App Updates: About → Check for updates asks Play and opens Play's update screen, and the same check runs once a day on launch; a version the user backed out of isn't offered again.

Code: `data/update/UpdateManager.kt`, `ui/update/UpdateUi.kt`, `domain/Versions.kt`, `src/play/.../PlayUpdates.kt`; the permission and FileProvider are in `src/github/AndroidManifest.xml`.

## Support

About ends with the developer, mid apps (its mark, and "Contact: hello.midapps@gmail.com"; tapping writes an email), above "Made by Nisab Mohd & Contributors". It has a Sponsor link (not in the `play` build, where Google Play's payments policy rules it out; the support prompt drops its Sponsor button there too) and, in the `play` build once it is listed (`PLAY_LISTED`), a Rate on Play Store link; the support prompt offers the same button, which shows Google Play's in-app rating card (1.5.0) and falls back to the store page. The `foss` and `github` builds never link to Google Play. After a week of use and 30 check-ins, Asusual asks once whether you'd like to support it; it asks again at most once a week, stops after four "Maybe later"s, and waits 180 days after you rate, star or sponsor.

Code: `support/`, `ui/about/`.
