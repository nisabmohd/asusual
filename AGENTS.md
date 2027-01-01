# Rules for contributors and AI agents

These rules apply to every change, whether a person or an AI agent makes it. They keep Asusual small, fast and consistent. If a rule gets in your way, open an issue before breaking it.

## Hard rules

- Ask before adding any dependency. Most of the app's size comes from libraries, so the default answer is to use the platform or write the few lines yourself. The libraries already in use are listed in `gradle/libs.versions.toml`.
- Never add `material-icons-extended`. Icons are Solar (Linear) vector drawables in `app/src/main/res/drawable`, made by `tools/solar_icon.py`; never mix in another set.
- No dependency injection framework (use `AppContainer`), no chart library (use Compose `Canvas`), no image library, no networking library.
- The `foss` flavor must never contain Google or Play Services code. Put Play-only code in `src/play` (stand-ins in `src/noPlay`) and Google Drive code in `src/drive` (play and github; stand-ins in `src/noDrive`).
- Release builds stay minified: R8 full mode, `isMinifyEnabled = true`, `isShrinkResources = true`. Check the APK size after changes that could grow it (target: under 5 MB; today it is about 2.8 MB).
- Build, test and run the app after every change. Don't commit until the maintainer has checked it and asks for a commit.

## Names

The app was called Sprout until 1.5.0 (2026-11-01), then Weft until 1.6.3 (2026-11-16). User-facing text, class names (`AsusualApp`, `AsusualType`…), export file names and links say **Asusual**. These stored names stay as they are on purpose, so Sprout and Weft installs update to Asusual and keep their data; never rename them:

- The package / applicationId `app.sprout.habits` and the `app/sprout/habits` source folders. A new package would be a new app on Google Play, GitHub/Obtainium and F-Droid, leaving users behind on Sprout.
- The database file `sprout.db`, the backup file's `"app":"sprout"` tag (old and new versions read each other's files), the Drive backup names `sprout-backup-*`, the `weft://` and `sprout://` links (still accepted next to `asusual://`) and the `app.sprout.habits.action.*` intent actions.
- The alarm sound setting's stored keys `"weft"` and `"weft_soft"` (`AlarmSound.ASUSUAL` / `ASUSUAL_SOFT`; in settings and backups). They are shown as "Asusual" and "Asusual · Soft".
- The keys in `data/Feature.kt` (`"groups"`, `"notePrompt"`…; in settings and backups).
- The `SPROUT_KEYSTORE_*` variables and GitHub secrets, `keystore/sprout-release.jks` and its alias: renaming them only risks a broken release build.
- GitHub update checks: old installs find a new version by the asset name ending `-github.apk` and by `SHA256SUMS.txt`, so release assets keep that ending and that file.

## Behaviour rules

- Each habit has one outcome per scheduled day: DONE, PARTIAL (with an amount) or SKIP. A past scheduled day with no entry counts as SKIP. Today without an entry is open and counts as 0.
- Score = (DONE + PARTIAL amount ÷ target) ÷ scheduled days, leaving logged skips out of the total; a past day with no entry counts as 0.
- A streak is consecutive scheduled days that are DONE or PARTIAL. A SKIP ends it. Days the habit isn't scheduled are ignored, and today not being logged yet doesn't break it.
- **Any-days habits** (`timesPerWeek`, 1 to 6): the week counts, not the day. An empty day is free, never a SKIP; score = days kept ÷ goal, at most 100%, and only times that no longer fit in the week count as 0; streaks count weeks. See `HabitHistory.scoredDays`.
- **Extras** (`data/Feature.kt`): optional controls, off on a new install; each switch is on the More page it belongs to (Habit options, Reminders & alarms, Journal). Off hides the controls and never changes a habit that uses them. New optional things get a switch there (`docs/DESIGN-RULES.md` 26).
- **Limits** (`atMost`): at or under the limit is DONE, also with nothing logged, once the day is over; over it counts as 0 and ends the streak. **Paused** days (`pauses`) are left out of the score and the streak.
- Logging a day before the habit's start moves the start back to it.
- Health Connect is read only, through the platform API (Android 14+, no library), and never replaces what the user logged by hand.
- Swipe right marks DONE, swipe left marks SKIP, tapping the circle toggles DONE, and press and hold opens the amount sheet. Every change shows an Undo snackbar.
- One entry is a Note (buttons say "Add note") and the tab listing them is Journal. Don't use the words "reflect" or "reflection" anywhere in the app.
- A note is one habit, one date and free text.
- Writing suggestions in New note (starter phrases, past notes, sentence completion) come only from a fixed phrase list in `strings.xml` and the user's own notes, worked out on the phone (`domain/NoteSuggestions.kt`). No model, no network. More → Journal turns them off or clears what they learned.
- Notifications are a title and one line with their buttons (`features/FEATURE-NOTIFICATION-ACTIONS.md`). Tapping one opens the habit.
- Each habit keeps its own fixed hue. App chrome follows the chosen accent (Green, the logo's, by default), or dynamic color when the user turns it on (Android 12 and later). Never hardcode an accent: what can't follow it (launch screen, widget loading screen) follows the system, and falls back to the logo's green (hue 155) below Android 12; see `design/TOKENS.md`.

## Design and text

- Screens follow the designs in `design/` (one PNG per screen, e.g. `today.png`, `journal.png`, `icon-picker.png`). Exact colors and icon paths are in `design/TOKENS.md`. Since 2026-10-19 they are captures of the app with the debug build's sample habits (27 Sep); when a screen changes, recapture its PNG too. All captures use the default **Green** accent. `habit-card-states`, `notifications`, `app-icon`, `drive-restore-sheet` and the `alarm-4` to `alarm-8` screens are mockups.
- Play Store shots in `release/phone-screenshots/` are framed by `tools/store_shots.py`, which keeps the status bar clear of the frame's corners.
- Gaps and sizes follow [`docs/SPACING.md`](docs/SPACING.md): 16 dp side padding, cards 8 dp apart, sections 16 dp apart, 16 dp inside a card, section headers with 20 dp above and 8 dp below, a 44 dp habit tile wherever a habit is listed.
- Charts (Insights) are drawn with Compose `Canvas` and use only the app colors: primary for done, the light primary tone for partial, outline grey for the rest. Every chart mark that can be tapped shows its numbers and has a content description.
- When a screen changes, retake its screenshot in `docs/screenshots/` (see `release/README.md` for how they are staged) in the same commit. Don't invent a new value; copy the same element on Today.
- Text uses only the eleven styles in [`docs/TYPOGRAPHY.md`](docs/TYPOGRAPHY.md), available as `AsusualType.*` from `ui/theme/Type.kt`. Never set a font size or weight anywhere else, and never read `MaterialTheme.typography` in a screen. Every style, headings included, uses the chosen font (Lexend by default).
- Haptics go through `ui/components/Haptics.kt`, so the same kind of action always feels the same. A new switch, chip, choice or stepper gets the matching one (`ChoiceRow` ticks by itself). They use only the effects every phone has had since Android 8: `ToggleOn`, `SegmentTick` and the like need Android 14 and stay silent below it.
- Text must grow with the user's font size. Only text inside a fixed-size shape (rings, segmented buttons, the navigation bar, the week columns) may cap its scaling, using `CappedFontScale`.
- Filters, pickers and choices (dates, times, habits, amounts, week start) open in a bottom sheet, never a dialog, inline chips or menus. Use `DateRangeSheet`, `DatePickerSheet`, `TimePickerSheet` and `HabitFilterSheet` in `ui/components`. `TimePickerSheet` (the wheel) is the only time picker: every time setting uses it. There are no dialogs: confirming something is a `PromptSheet`. Every sheet is a `AsusualSheet` (ui/components): it opens fully and stops at 90% of the screen, so put long content in a scrolling list with `Modifier.weight(1f, fill = false)` and keep the main button below it. Full screens are only for creating or editing (New habit, New note).
- Tab headers (`TabHeader`, plus the filter chips on Journal and Insights) sit above the list, not inside it, so they stay in place while the list scrolls.
- Widgets follow the system: wallpaper colors on Android 12+ (the logo's green below that) and the system light or dark mode. Never apply the in-app theme, accent or dynamic-color setting to them.
- Every clickable element is at least 48 dp and has a label TalkBack can read. Gestures such as swipe and press and hold also get an accessibility action.
- Write UI text the way a person would say it: short, specific and plain. No marketing words, no exclamation marks.

## Code

- A habit tile is `HabitTile` and a partial ring is `ProgressRing` (`ui/components/HabitTile.kt`, sizes `HabitTileSize` 44dp / `HabitTileCorner` 14dp / `HabitTileIconSize` 22dp, `ProgressRingSize` 40dp / `ProgressRingStroke` 4dp). Never hand-build either; grouped lists use `ui/components/Grouping.kt`.
- New UI gets a component test in `app/src/androidTest` (a whole screen extends `ScreenTest`) and a smoke check; a new flow gets a journey in `tools/verify/flows.py`; new logic gets a unit test.
- Pure logic goes in `domain/` with unit tests. Scoring and streak rules are easy to get subtly wrong, so change the tests first.
- UI state classes are immutable, lazy lists use stable keys, swipe state lives inside the card, and statistics run off the main thread.
- Query only what the screen shows (the visible week or month).

## Workflow

1. Read the skill for the feature you're changing in `.claude/skills/`. It explains how the feature works, where the code is and how to check it.
2. Make the change, then run the unit tests and the smoke suite (`python3 tools/verify/smoke.py`, see `CONTRIBUTING.md`).
3. For UI changes, also check dark mode and the largest font size.
4. Add a check to `tools/verify/smoke.py` for new behaviour, update or add the feature's skill, and add anything left undone to `TODO.md`.
5. When the maintainer asks for a commit, write a message that says what changed and why.

## Consistency (2026-11-08)
- Before building any UI, find the existing element of the same kind and reuse it: `AsusualSheet` + `SheetHeader`, `AsusualButton` / `ButtonPair`, `PromptSheet`, `ActionGroup` / `ActionRow`, `NoteField`, `ChoiceSheet` / `ChoiceRow`, `HabitTile`, `EmptyState`, `InfoRow`, `SectionHeader` / `groupedShape`. No dialogs: every prompt is a sheet.
- Sizes and gaps come from named constants and `docs/SPACING.md` (Sheets: `SheetSidePadding` 20, `SheetTitleInset` 24, `sheetBottomPadding()`); text only from `AsusualType`. A new size gets a constant and a doc line in the same change. See CLAUDE.md → Hard rules → Consistency first.
- The logo is drawn only by `tools/asusual_mark.py` (launcher, in-app mark, notification icon, store icon, site), centred on its canvas.

