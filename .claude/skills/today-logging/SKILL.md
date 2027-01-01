---
name: today-logging
description: How the Today screen logs habits (swipe, tap, hold, undo, score) and how to verify it. Use when changing Today, habit cards, the amount sheet or scoring.
---

# Today and logging

**Rules (AGENTS.md):** outcomes are DONE, PARTIAL (with amount) or SKIP. Swipe right = DONE, swipe left = SKIP, tap circle = toggle DONE, press and hold = amount sheet. Undo snackbar after each change. A past scheduled day with no entry counts as SKIP; today not logged is OPEN (counts as 0).

**Code**
- `ui/today/TodayViewModel.kt`: state for the selected day, `markDone`, `markSkipped`, `toggleDone`, `saveLog`, `undo` (restores the exact previous entry).
- `ui/today/HabitCard.kt` (4 states), `SwipeableHabitCard.kt` (swipe state lives in the card), `LogSheet.kt`, `TodayScreen.kt` (week strip, score card, list, Add note button that lifts above the snackbar).
- `domain/Scoring.kt`: `outcomeOf`, `dayCredit`, `score`.

**Log sheet (1.6.0):** `LogSheet` ends with the filled `NoteField` (its placeholder is the outcome's question) and the Cancel | Save `ButtonPair`. A change made from a notification button shows in Today's Undo bar on the next open (`NotificationUndo`, `DayLogger.offer`).

**Verify:** `python3 tools/verify/smoke.py today` (score, circle toggle, swipe + undo, hold sheet). Unit tests: `ScoringTest`.

**Pitfalls**
- A partial card has a 40 dp ring with the % inside (drawn in `HabitCard.kt`); tapping it toggles Done like the other circles.
- `TodayContent` draws nothing under the header while `state.loading`, or the app opens on a "0% of today" card that is replaced a moment later.
- Check habits have no Partial in the sheet; a partial amount that reaches the target saves as DONE.
- The week strip's numbers are in `CappedFontScale`; the cards grow (`heightIn(min = 68.dp)`).

**Since 2026-12-24**
- `TodayLine.kt` writes every card's line (also for the Journal's Write about sheet); its table and `TodayLineTest` go together. Cards re-sort when logged, and `TodayContent` keeps the scroll where it was.
- `TodayUiState.sections` (day parts, then Done for this week) is what the screen draws; `HabitRowUi.counted` decides the score card and its segments. Limits and any-days rest days aren't counted.
- Limits (`limitPercent != null`): swipe right and the circle open the sheet, the card never fills, the sheet has no Partial.
- Timer: `notify/HabitTimer.kt` keeps only the start time in the `timer` preferences; the sheet gets it from `LocalHabitTimer` (null in Get started and over a ringing alarm). To test long runs, move `startedAt` back in `shared_prefs/timer.xml` with the app stopped.
- The timer stops at midnight and logs to the day it started (`RunningTimer.endsAt`, the loop in `HabitTimer.start`).
- `FeaturesCard.kt` is the first week's "Want more?" (`showsFeaturesCard`); Not now sets `featuresCardHidden`; Have a look opens `MakeItYoursSheet`, and closing that sets it too. Day parts need `Feature.GROUPS`, the Timer pill `Feature.TIMER` (a running timer keeps its pill).
- `data/HealthConnect.kt` fills entries in on resume; `entry.fromHealth` marks them, and any log by hand clears it.
