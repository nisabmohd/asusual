# Asusual typography rule (applies to every screen)

Use **only** these 11 text styles. Define them once in `ui/theme/Type.kt` as `AsusualType.*`, and never write a raw `fontSize` / `fontWeight` anywhere else.
Weights are only **Regular (400)** and **Medium (500)**; there is no heavier text ("calmer type", design 2027-01-02). One loud thing per screen: the score. Line height: about 1.3 for titles and labels, 1.5 for body and notes.

| Style | Font | Size | Weight | Colour | Use it for (and nothing else) |
| --- | --- | --- | --- | --- | --- |
| `display` | Lexend* | 40sp | Medium | text | Big input numbers: amount stepper "15", the widget streak "11" |
| `score` | Lexend* | 44sp, 52sp line | Medium | text | The score on Today and Insights ("40%", "87%"), the one loud thing on a screen |
| `screenTitle` | Lexend* | 28sp | Medium | text | Tab titles (Today, Habits, Journal, Insights, More), the habit name in habit detail, the middle row of the time wheel ("9", "00", "AM") |
| `title` | Lexend* | 22sp | Medium | text | Top-bar titles (New habit, New note, About), sheet and dialog titles, stat values ("13 days"), the reminder time "9:00 AM", the time wheel's other rows (muted) |
| `cardTitle` | Lexend* | 16sp | Medium | text | Habit names in every card and row, card titles (Today's "Want more?", About's "Free and open source"), choices and actions in sheets, button labels (`AsusualButton`), the week range "21 – 27 Sep" |
| `settingName` | Lexend* | 16sp | Regular | text | The name of a setting: More and its pages (Habit options, Reminders & alarms, Journal, About), Set up alarms, and the switch rows in New habit |
| `body` | Lexend* | 16sp | Regular | text | Note text, paragraphs, text fields |
| `supporting` | Lexend* | 14sp | Regular | muted | The line under a name, the date under Today's title, day summaries ("31 done · 5 partial"), ("15 / 20 pages", "7 of 7 days · 2-day streak", "Best streak · 6 days"), **all trailing text on cards** ("Every day", "4-day streak", note time "9:12 AM", "2 notes", "Best: Tuesday"), descriptions |
| `label` | Lexend* | 14sp | Medium | depends | **Section headers above a group** (text colour: "Today", "Morning", "Habit breakdown", "Backup & restore"; see Grouping in SPACING.md), small buttons, chips, segmented buttons, **main trailing value** ("100%", text colour), calendar day numbers |
| `caption` | Lexend* | 12sp | Regular / Medium | muted | Helper text under fields, legends, field labels ("Name", "Target"; Medium), nav bar labels, font descriptions, labels inside rings ("75%"; Medium, shrinking to fit), accent names, "today" under "1/7" |
| `tiny` | Lexend* | 11sp | Medium | muted | Weekday names (Mon…Sun, M…S), heatmap month labels |

\* Every style uses the font chosen in More → Font (Lexend by default), titles included (user, 2026-10-19: "if I change font then it must change consistently"). Until then titles were always Outfit. Only the Font sheet (each font drawn in itself) and the home-screen widgets (Android only allows system fonts there) differ.

**Numbers follow the body font.** A number drawn at `display`, `screenTitle` or `title` size (the amount "15 / 20", the time wheel, stat values "13 days") uses `displayNumber`, `screenTitleNumber` or `titleNumber`: the same size and weight in the chosen font, so it matches the text around it (2026-10-07). The widget streak "11" stays in the system font, like all widget text.

**Each font's weight axis** is set a step above its name, because Android draws strokes lighter than the browser the designs are made in (the same values as in Unspent). In `Type.kt`, Regular / Medium: Lexend 440 / 540, Outfit 450 / 550, Atkinson Hyperlegible 440 / 680, Space Grotesk 490 / 620 (its strokes are about 17% thinner than Lexend's). The weights in code stay 400 and 500.

**Exceptions (only these):**
- The New note editor uses 18sp Regular with 1.55 line height, for comfortable writing.
- The time on the alarm ringing screen is 88sp (`AsusualType.alarmTime`, design 2026-11-08).
- The value in Insights' Patterns cards ("Tuesday", "No sugar") is 18sp Medium (`AsusualType.patternValue`, design 2026-11-08).
- Text that would be cut off shrinks to fit, never below its floor in `Type.kt`: nav bar labels (`NavLabelMinSize` 9sp), habit detail stat values (`StatValueMinSize` 16sp) and every button label (`ButtonLabelMinSize` 12sp, e.g. "Snooze 10 min" at a large text size, 2026-11-08).
- Font previews in More → Font show each name in its own font at 16sp, with "Aa" at 22sp.
- Note cards (Journal, habit detail): the name `cardTitle`, the outcome · time line `supporting` muted, the note `body` (design 2026-11-11b).
- (Not an exception: design 2026-11-11 asked for 15 / 13 / 14sp on the info rows and note cards; they use `cardTitle`, `supporting` and `body` like every card, user 2026-11-11: "looks so small".)

Numbers that count while you look at them (the timer, the amount sheet, a chip's time) add `.tabular()`: the same style with digits of equal width.

## Rules that keep screens consistent
1. **Every habit card or row** (Today, Week, Overall, Journal, habit detail, Insights → By habit, filter sheet, the info rows) uses: `cardTitle` for the name (a setting: `settingName`), `supporting` for the line under it, `supporting` for plain trailing text, or `label` (text colour) when the trailing text is the main value.
2. **Section headers** above a group of cards are always `label` in the text colour, 4dp from the left edge of the cards. Never 22sp, never primary colour.
3. **Inside a card**, its own title is `cardTitle`. A card never contains a `title` or `screenTitle`, except stat cards, whose value uses `title`.
4. **Never mix sizes on one line**, except a hero number followed by its unit ("87%" `score` + "average" `supporting`).
5. **No coloured text** except primary text buttons ("See all", "Clear", "This week") and the error colour (Delete). Habit colours are only for icons, fills and marks, never for text.
6. When in doubt, pick the style of the same element on the **Today** screen.

## What changed in 2026-10 (older values; the table above wins)
- **Insights → By habit:** the line under the habit name went from 12sp to 14sp (`supporting`). "By habit" became a muted 14sp section label (was 16sp).
- **Journal:** the day headers are muted 14sp Medium; "2 notes" and the note time are 14sp `supporting` (were 12sp).
- **Habit detail:** the stat labels are 14sp (were 12sp). "Notes" is a muted 14sp section label (was 22sp). The note time is 14sp.
- **More:** the section labels are muted (were primary colour).
- **New habit:** the form labels (Icon, Color, How do you track it?, Days, Reminder) are muted.
- **Habits → Overall:** "Last 26 weeks" is a 14sp section label.
- **Date range sheet:** the selected range line is 14sp `supporting`, the weekday letters are 11sp `tiny`, and the day numbers are 14sp Medium (same as the habit detail calendar).
- **Welcome:** the headline is 40sp `display` (was 36sp).
