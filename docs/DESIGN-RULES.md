# Design rules (2026-11-08, updated 2026-12-24)

These come on top of `docs/SPACING.md` and `docs/TYPOGRAPHY.md`. Follow them in every new screen and when touching an old one.

## 1. Sheets, never dialogs
- Every prompt, picker, confirmation and action list is a modal bottom sheet. Don't use `AlertDialog` or a centred card.
- Sheet: 28dp top corners, drag handle (32×4dp, outlineVariant), 20dp side padding, 28dp bottom padding (above the gesture bar).
- Header: a left-aligned title (22sp Medium), then optionally a muted subtitle (14sp, onSurfaceVariant, 4–6dp below), then 16–20dp to the content.
- An icon tile on top of the title is not needed. The sheet's title says what it is.
- A sheet never closes from a gesture meant for its content. `AsusualSheet` gives lists their touches back while Material's sheet settles, and a control that is itself dragged up and down (the time wheel) gets `Modifier.holdsSheet()`: a drag that starts on it never closes the sheet; one that starts on the handle or title does. `SheetFlickTest` checks it with the phone's own swipes (Compose's test clock never shows this bug).

## 2. One button pair
- When there are two actions (cancel + confirm, later + do it, snooze + dismiss), use two equal buttons:
  - 48dp tall, fully rounded (24dp), `weight(1f)` each, 8dp apart, filling the content width
  - left: **secondary**, secondaryContainer / onSecondaryContainer (tone(h,22,87) / tone(h,30,16))
  - right: **primary**, primary / onPrimary
- With one action, use one full-width 48dp button: primary when it confirms, secondary when it only closes (e.g. "Maybe later").
- Never outlined buttons, never text-only Cancel next to a filled Save, and never two primaries.
- Labels: 16sp Medium, sentence case, a verb ("Save", "Update", "Set reminder").

## 3. Action sheets use grouped rows
- Group the rows with 2dp gaps. The first row has 24dp top corners and 6dp bottom corners, the middle rows 6dp, and the last row 6dp top and 24dp bottom. Don't use dividers.
- Row: 60dp tall, surfaceContainerHigh, 16dp horizontal padding, 16dp gap. Use 68dp when the row has a second line. Actions are one line: a verb, no subtitle.
- Leading tile: 40dp, 14dp corners, **primaryContainer** with a 20dp onPrimaryContainer icon, the same tile as "Help translate Asusual". Never secondaryContainer or a habit soft colour on a surfaceContainerHigh row; they blend into it.
- Give the list room: 20dp from the title block to the first row, and clear space above the gesture bar.
- Label: 16sp Medium. An optional second line is 14sp onSurfaceVariant. Add a trailing chevron only when the row opens something.
- Destructive: errorContainer tile, error icon and label, always the last row.

## 4. Choice rows (picking one option)
- Always the existing `ChoiceRow`, exactly as in Backup frequency: edge to edge (no inset, no rounded corners), 24dp side padding, ~56dp tall, 16sp Medium title, 14sp muted subtitle, radio on the right. When chosen, it's tinted surfaceContainerHigh with a primary radio. Never cards or rounded tiles for a pick-one list.

## 5. Text fields inside sheets
- Filled, not outlined: surfaceContainerHigh, 24dp corners, 16dp × 12dp padding, `body` (16sp) text.
- Placeholder: a question fitting the habit/day, in onSurfaceVariant ("How did the workout go?", "What stopped you from finishing?").

## 6. Colour roles for controls
| Control | Container | Content |
| --- | --- | --- |
| Primary button | primary tone(h,55,38) | onPrimary #fff |
| Secondary button, tonal action | secondaryContainer tone(h,22,87) | onSecondaryContainer tone(h,30,16) |
| Icon button, −/+ step buttons, tracks | surfaceContainerHigh tone(h,16,91) | onSurface |
| Selected nav pill, icon tiles on tinted rows | primaryContainer tone(h,60,90) | onPrimaryContainer tone(h,62,17) |
| Small tile or button in the card colour on a primaryContainer card | surfaceContainerLowest | `inkOnContainerTile`: onPrimaryContainer, or onSurface where that can't be read (dynamic color in the dark theme) |
| Destructive | errorContainer | error |

Habit colours (`hab()`) are only for a habit's own content: its tile, progress, the Needs-focus tile, the alarm ringing screen's background, tile and slide bar. Buttons always use the roles above, even on a habit-coloured screen.

## 7. Icons
- Use Solar icons, Linear (outline) style, everywhere: 24dp grid, 1.5 stroke, round caps. Don't hand-draw icons.
- The ones used in these designs: `alarm`, `check`, `close`, `alt-arrow-right`, `pen`, `share`, `trash-bin-trash`, `transfer-horizontal`, `link-minimalistic-2`, `calendar`, `filter`, `cup-star`, `like`, `star`, `heart`. Nav: `home-smile`, `checklist-minimalistic`, `notebook`, `chart-square`, `tuning-2`. Habits: `alarm`, `waterdrop`, `book-minimalistic`, `pills`, `walking`, `dumbbell-large-minimalistic`, `meditation`, `pen-new-square`.
- Sizes: 22dp in header buttons and habit tiles, 20dp in action-row tiles, 18dp in chips.

## 8. Fonts
- Lexend everywhere (400 / 500 / 600 / 700). The design exports embed Lexend, so the PNGs show the real font.

## 9. Keep the app's look
- Prefer the existing components (`HabitTile`, `ChoiceRow`, grouped rows, section headers) over new ones.
- Change one thing at a time. Try new ideas on a copy first; once one is picked, it replaces the original, so there are no duplicates.

## 10. Ask first, then offer Undo (user, 2026-11-11)
- A change that removes something or takes it out of sight asks first with a `PromptSheet` (Cancel | action): Archive habit, Delete habit, Delete note (from Edit note and from the Journal's long-press sheet), Clear suggestion history, Disconnect Google Drive, Delete backups from Drive, Restore / Import. After a restore or an import, Undo puts everything back as it was.
- Once it's done, the Undo snackbar says so ("Read archived · Undo") on the screen the person is on, or the one they land on when the change closes the screen (`PendingUndo` + `PendingUndoHost`, `ui/UndoableActions.kt`). Undo puts it back exactly: a deleted habit returns with its days and notes.
- Reversible changes that lose nothing don't ask (Restore an archived habit, toggles, logging a day) but still get the snackbar where they already did.
- No Undo when it can't be undone from the app: Disconnect (needs the Google sign-in again) shows a plain message.

## 11. Android's settings pages
- Open them only through `notify/SystemPages.kt`: inside Asusual's task (never `FLAG_ACTIVITY_NEW_TASK`, which can bring back a Settings page left open instead of the one asked for), with fallbacks from the exact page to the app's notification page to its app info, so every phone opens something right. No lists of phone makers for these rows.
- A row that opens a page says under its title what it is for and where it goes.

## 12. Named sizes only (user, 2026-11-11: "smallest detail matters")
- Every gap, size, corner and icon comes from a token: `ui/theme/Dimens.kt` (`ScreenPadding`, `CardPadding`, `CardGap`, `TileTextGap`, `TitleLineGap`, `IconSize`…) or a component's own constants (`HabitTileSize`, `ButtonHeight`, `Sheet*`, `Note*`). Never a raw `16.dp` in a screen; `NoRawSizesTest` checks it.
- Everything sits on the 4 dp grid. The documented exceptions are named too: 2 dp hairlines, 22 dp icons, 14 dp tile corners, 6 dp inner group corners, the widgets' own values (`widget/WidgetDimens.kt`, tied to `WidgetLayout`).
- The same element always uses the same token: a title is 2 dp above its line in every row, a tile 16 dp from its text, every chevron 20 dp.
- A design that asks for sizes off the app's scale (15 / 13 sp, a 36 dp tile, 14 dp padding) is built with the app's own styles and tokens, and the difference is said.

# Rules added 2026-12-24

From the design review of December 2026, for every screen, old and new.

## 13. Name and logo
- The app is **Asusual** in every string. Never "Weft".
- The logo is a white wave on #2B6F52 (`AppLogo`). Use it on the launcher icon, the About header (80 dp), the More › About row (24 dp), the notification small icon (a monochrome wave), the share picture and the Get started screen.

## 14. Status bar and top spacing
- The status bar is 48 dp, with the time on the left (system font, 14) and wifi and battery on the right.
- On a tab screen the page title (28) starts 28 dp below the status bar. On a screen with a top bar, the 64 dp bar starts 3 dp below it.

## 15. Segmented controls: one style
- Outlined, 40 dp tall, 20 dp corners. The selected part is secondaryContainer with a 16 dp check icon in front of its label.
- This covers Week/Overall, Check off/Measure, Pick days/Any days, Done/Partial/Skip and Score/Streak. It is `Segments`; there's no filled-pill variant. A label is never cut, in any language (`SegmentsTest`).

## 16. Navigation bar
- The selected tab uses the Solar **Bold Duotone** version of its icon inside the primaryContainer pill, with a Medium label. The other tabs use Solar Linear.

## 17. Tiles and circles
- 40 dp and 44 dp tiles have 14 dp corners. 56 dp tiles have 18 dp corners.
- Trailing circles on Today cards (the todo ring, partial ring, timer ring and done check) are 40 dp. Ring labels are 12 Medium.

## 18. Colour in text
- Text is onSurface or onSurfaceVariant only. Colour is for text buttons (primary) and errors.
- Step labels, ringing-screen titles and section headers stay plain text.

## 19. Behind a sheet
- Draw the real screen the sheet came from under the scrim, never a made-up one.

## 20. No sample habits
- The app ships with no sample habits and has no "Remove sample data".
- If someone picks nothing during setup, or later archives or deletes everything, Today shows its empty state.

## 21. Setup never blocks
- Every welcome step has **Skip** at the top right. Continue stays disabled until something is picked, and Skip is always there.
- Optional features never get a setup step or a popup. Each is on the More page it belongs to (rule 26); for the first week one quiet primaryContainer card on Today offers them, with "Not now" and "Have a look" (the Make it yours sheet).

## 22. Pick lists use round checks
- In a list where someone picks several items (Welcome › pick habits), the check is a 26 dp circle: a 2 dp onSurfaceVariant outline when off, and a primary fill with a white check when on. In Compose it is `RoundCheck`; don't use the square M3 `Checkbox`.
- To pick one item, keep using `ChoiceRow` with a radio (rule 4).

## 23. Prompts and info cards
- A gentle prompt inside a list, like the Journal's "How did today go?" or Today's "Want more?" card, is an **info row**: primaryContainer, a 40 dp tile, a title and one line, and one text action. That way it can't be mistaken for a habit card.

## 24. Accent colours
- There are six accents: **Green** (the default, matching the logo), Teal, Blue, Purple, Rose and Rust. The accent only changes the accent roles: primary, primaryContainer, secondaryContainer, switches and text buttons.
- Greys stay nearly neutral; the formulas are in `design/TOKENS.md`. Habit colours never change. Dynamic colour (off by default) replaces the accent roles.
- Dark mode is "Lifted dark" (`design/TOKENS.md`).

## 25. Keep it simple
- The app is for every age group. Use one line where one line is enough, no jargon, and no feature lists or bragging on first-run screens. Add a new control only when an existing one can't do the job.
- Before adding anything, check the existing screens and these rules. Reuse what's there (sheets, ChoiceRow, grouped rows, the one button pair, info rows, chips).

## 26. Optional features stay out of the way
- Something many people won't use gets a switch **on the settings page it belongs to**, off on a new install: habits in Habit options, reminders in Reminders & alarms, notes in Journal. There is no page that only lists features. Core things never do: Check off and Measure, Partial, Skip, days, reminders, notes, Pause, Undo, Share.
- Off hides its controls everywhere (rows, menus, pills, headers, How to tips), and leaves no hint that something is hidden.
- Off never changes a habit. One that uses the feature keeps working, and saving it keeps what is hidden. Turning off something habits use asks first and names them.
- Switching on takes effect at once. A permission is asked for when the feature is first used, not at the switch.
- The switches are part of a backup. An update turns on what the habits already use.

## 27. More is four short groups
- Backup & restore, Appearance, General, Help. Every group has a header.
- A row that opens a page or a sheet of its own has a 24 dp icon and a chevron. A row that changes a value in place has no icon. Never mix the two in one group.
- A row's line says what is inside, or its value ("Default reminder 9:00 AM"), or what is wrong in the error colour.

## 28. Forms show what most people fill in
- New habit is the name, how it's tracked, the days, the reminder and two switches. What has a good default and is rarely changed sits one tap away: the icon and colour are behind the habit's tile, which has a small pen badge and a line that says so.
- In a sheet that changes the form behind it, a tap counts at once, and one full-width **Done** closes it.

## 29. One loud thing per screen (design 2027-01-02)
- Only Regular and Medium, never a heavier weight. Size and colour make the order, not boldness.
- The score is the loud thing on Today and Insights (`score`, 44 sp). Nothing else on those screens is above 28 sp.
- Habit names are Medium; the names of settings are Regular (`settingName`), because every row there has the same importance.
- Section headers are 14 sp Medium in the text colour. Dates, summaries and the line under a name are Regular and muted.
