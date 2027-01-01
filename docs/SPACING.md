# Asusual spacing and size rule (applies to every screen)

**Every value below is a named token** in `ui/theme/Dimens.kt` or next to its component in `ui/components/`; screens never use a raw number, and `NoRawSizesTest` fails the build if one appears (user, 2026-11-11). The full list with values: the rules zip's `SIZES.md`, generated from the code.

Everything sits on a **4dp grid**. Use only the values below, so no screen feels tighter or looser than another.
When in doubt, copy the same element on the **Today** screen.

## Gaps

| Gap | Value | Where |
| --- | --- | --- |
| Screen side padding | 16dp | Every tab and full screen (Today, Habits, Journal, Insights, More, habit detail, New habit, New note) |
| Sheet side padding | 20dp (24dp for a sheet's title row) | Bottom sheets only |
| Header to content | 16dp under the fixed tab header, then the list starts (`TabHeaderPadding`) | All five tabs |
| Title to filter chips | 12dp | Journal, Insights |
| Between cards | 8dp | Habit cards on Today, Week, Overall; Manage habits |
| Between rows of a grouped list | 2dp | Journal notes of one day, Insights → By habit, every settings group (More, About, New habit switches). Never a divider line |
| Between sections without a header | 16dp | Score card → habit cards, Insights summary card, habit detail stats → calendar |
| Above a section header | 20dp (none for the first one under the screen header) | Every section header, on every screen: Journal days, Insights, More, habit detail "Notes", New habit, Manage habits "Archived" |
| Section header → its group | 8dp | "Today", "Habit breakdown", "Notes", "Backup & restore", "Icon", "Days" |
| Section header inset | 4dp from the cards' edges | Every section header |
| Legend row | 16dp above and 16dp below | Habits → Overall ("Last 26 weeks" + Done / Partial / Skipped) |
| Inside a card | 16dp padding on all sides | Every card and grouped-list row |
| Tile or icon → text in a card or row | 16dp (`TileTextGap`, design 2027-01-02; it was 12dp) | Every habit card and row |
| Name → line under it | 2dp | Every habit card and row |
| Card header → card content | 12dp | Week marks, heatmap, score bar |
| Text → switch or value on its right | at least 12dp | Every settings and form row |
| Header buttons | 8dp apart | Every header |

So a section header always has **20dp above it and 8dp below it**. Where the list adds its own gap between items (8dp on More, 2dp in Journal, 16dp on Insights), the header's padding makes up the rest; it never adds to it.

## Grouping (one rule for every screen, 2026-10-19)

The Journal's day groups are the model. In code: `ui/components/Grouping.kt` (`SectionHeader`, `groupedShape`, `GroupGap`, `SectionGapAbove`, `SectionGapBelow`). Use these; never hand-roll a header or a group.

- **Section header:** the title in `label` (14sp Medium, text colour) on the left; on the right an optional meta in `supporting` (14sp muted: "2 notes", "Every day") or a control ("See all", Score | Streak). 4dp in, 20dp above, 8dp below. Never muted, never 22sp.
- **Group:** each row is its own white card, rows 2dp apart, 24dp corners on the outside of the group and 6dp between rows (`groupedShape`). **Never a divider line.**
- A row that stands alone is a plain 24dp card.
- Used by: Journal days, Insights (Patterns, Weekly rhythm, Habit breakdown), More (Backup & restore, Appearance, General), About links, habit detail Notes, New habit (sections and the two switches), Manage habits "Archived".

## Sheets (2026-11-08, `docs/DESIGN-RULES.md`)

Every sheet is `AsusualSheet` and is built from the same pieces, in `ui/components/`; never hand-roll one.

| Element | Value | In code |
| --- | --- | --- |
| Content side padding (rows, fields, buttons) | 20dp | `SheetSidePadding` |
| Title row and full-width choice rows' text | 24dp | `SheetTitleInset`, `SheetHeader`, `ChoiceRow` |
| Header: title (`title` 22sp) → muted line (`supporting`) | 4dp | `SheetHeader` |
| Header → content | 16dp (20dp to an action list) | `SheetHeader`, `ActionGroup` |
| List → its one full-width button (Set up alarms) | 20dp | `SheetActionGap` |
| Under the last element | 16dp + the navigation bar's inset | `Modifier.sheetBottomPadding()` |
| Buttons | 48dp, fully rounded, `cardTitle` 16sp label; a pair is two equal buttons 8dp apart | `AsusualButton`, `ButtonPair`, `ButtonHeight`, `ButtonPairGap` |
| Action rows | 60dp (68dp with a second line), surfaceContainerHigh, grouped 2dp apart, 16dp inside, 40dp tile with 14dp corners and a 20dp icon, 16dp tile → text | `ActionGroup`, `ActionRow` |
| Note field | filled surfaceContainerHigh, 24dp corners, 16 × 12dp padding, `body` text | `NoteField` |
| Yes / no question | header + Cancel | action | `PromptSheet` |

## Sizes

| Element | Size |
| --- | --- |
| Habit tile | 44dp, 14dp corners, 22dp icon (`HabitTile` in `ui/components/HabitTile.kt`; never hand-built). Everywhere a habit is listed: Today, Week, Overall, Journal, Insights and the habit picker |
| Habit tile in the habit detail and New habit headers | 56dp, 18dp corners, 28dp icon (`DetailTile*`) |
| Header icon button | 48dp circle, 22dp icon (`HeaderButtonSize`, `IconSize`) |
| Icons | 22dp in header buttons and tiles, 20dp chevrons and action tiles, 18dp in chips, 16dp in small marks (`IconSize`, `IconSizeSmall`, `IconSizeChip`, `IconSizeTiny`) |
| Top bar of a full-screen form | 64dp, 8dp from the status bar, the title 12dp from the button (`TopBarHeight`, `TopBarTitleGap`) |
| Add note button | 16dp corners, 16dp from the edges; lists end 96dp up; it lifts 72dp while the Undo bar shows (`FabShape`, `FabListEndPadding`, `SnackbarLift`) |
| Calendar day | 40dp in the date sheet and habit detail (`CalendarDaySize`) |
| Small pill button | 40dp (Remove, Undo, Check for updates; `SmallButtonHeight`) |
| Touch target | at least 48dp |
| Card corners | 24dp (habit cards on Today 22dp); grouped rows 24dp outside, 6dp between |
| Sheet and dialog corners | 28dp |
| Filter chip | 32dp tall, 8dp corners |
| Habit chip (Filter by habit sheet) | 40dp tall, 12dp corners, the 28dp tile (8dp corners, 16dp icon) centred 6dp from the left, 12dp right, chips 8dp apart both ways (`HabitChip*` in `HabitFilterSheet.kt`) |
| Empty state (every screen) | 96dp tile, 28dp corners, 44dp icon; 24dp to the title, 8dp to the line, 24dp to the button; 52dp at the sides; the tile starts 35% down the tab on every screen, whatever the header, text or button (`EmptyTileTop`), and only moves up to stay clear of Add note (`EmptyState`, `Empty*`) |
| Days a week stepper | − and + are 48dp header buttons, 4dp in; the number (`titleNumber`) 8dp before "days a week" (`body`) (`TimesPerWeek` in `EditHabitScreen.kt`) |
| Reminder times row (every time, the first one included) | 32dp chips in 48dp touch rows, 8dp apart, 16dp at the sides and 8dp above and below |
| Icon tile row (How to use, Write about, About's connected apps) | 40dp tile with a 20dp icon, 16dp to the text, at least 68dp tall (`TileRow`); a 40dp pill on the right in a 48dp touch target |
| Timer pill | 40dp like Undo's, tinted while it runs; beside the name with the live time when it is alone; when Undo is there too, centred 12dp under the number, which is then the clock; the running bar is 16dp tall (`TimerBarHeight`) |
| Week done check (Done for this week) | 16dp circle, 12dp check, 6dp before the text |
| Day mark | 32dp in Week, 16dp next to text (an outcome line, a note card's name) |
| Info row (About's Free and open source, Today's "Want more?" card in the same colours) | at least 64dp, primaryContainer, 24dp corners, the row padding (16dp sides, 12dp right of a button, 12dp top and bottom), 16dp from the tile; a 40dp white tile (14dp corners, 20dp icon); an optional 40dp white pill button, 16dp sides, `label` (`InfoRow*` in `InfoRow.kt`) |
| Note card (Journal, habit detail) | the habit row on top (44dp tile, 16dp, the name and 2dp under it the 16dp mark 8dp before "outcome · time"), the note 12dp under the row at full width, 16dp inside (`Note*` in `NoteCard.kt`, design 2026-11-11b) |
| Progress bar and score segments | 8dp tall, 6dp apart (`SegmentBarHeight`, `SegmentGap`); above eight habits one bar (`MAX_SEGMENTS`) |
| Trailing circle on a Today card (open, done, partial ring) | 40dp, 4dp stroke on the ring (`CheckCircleSize`, `ProgressRing*`) |
| Segmented control | 40dp in a 48dp touch row, outlined, the picked part secondaryContainer with a 16dp check (`Segments`) |
| Round check (a list to pick several from) | 26dp, 2dp outline when off (`RoundCheck`) |
| Accent swatch | 44dp, smaller where six and the ring don't fit (phones under about 380dp wide), first and last in line with the row padding; name 4dp under it; the picked one in a 54dp ring, 3dp thick (`AccentSwatchSize`, `AccentRing*`) |
| "Want more?" card icon | one 40dp white circle with a 20dp icon (`FeatureIconSize`) |
| New habit's tile badge | 24dp circle with a 14dp pen in a 2dp ring of the page, 8dp past the 56dp tile's side and 4dp under it (`EditBadge*`) |
| Icon grid (Icon and colour) | six 48dp tiles to a row (14dp corners), rows 12dp apart, the picked one with a 2.5dp ring (`PickedRingStroke`) |
| Habit colour swatch | 36dp, smaller where eight and the ring don't fit; the picked one in a 46dp ring, 2.5dp thick (`SwatchSize`, `SwatchRingSize`) |
| Logo | 36dp on Get started, 24dp in More's About row, 80dp on About (`AppLogo`) |

## Exceptions (only these)
- The month calendar cards (habit detail, date sheets) use 12dp side padding for the same reason.
- Today's habit cards use 16dp at the sides and 8dp above and below, with a 68dp minimum height. In code the end is 12dp, because the 40dp circle sits in a 48dp touch target.
- The three stat cards in habit detail use 12dp padding on every side, so "best streak" fits on one line on a 360dp-wide phone.
