# Design tokens (extracted from `Habit Tracker UI.html`)

The designs are the PNGs in this folder, one per screen.

## Colors
`tone(h, s, l)` = `hsl(h s% l%)`. Default accent hue = **155** (Green, the logo; design 2026-12-24). It was Rust 12 from 1.6.2 and Amber 38 before. Installs keep the hue they saved; Amber is read as Rust, Plum (330) and the first Green (150) as Rose.

Accents (More → Appearance, shown when Dynamic color is off), in order: **Green 155**, Teal 192, Blue 215, Purple 275, Rose 345, Rust 12. The design captures use Green.

App palette `seedColorScheme(h, dark)` in `ui/theme/Color.kt`. Green has fixed brand values; Rust keeps primary #9E442E and primaryContainer #FCDCD4 in light. With Dynamic color on (Android 12+) the wallpaper scheme replaces all of it; habit colours never change.

| Role | Light | Dark | Green light | Green dark |
| --- | --- | --- | --- | --- |
| background | hsl(h 18% 96%) | hsl(h 8% 7%) | #F3F7F5 | #101312 |
| card (surfaceContainerLowest) | hsl(h 30% 99%) | hsl(h 7% 12%) | #FCFDFD | #1C211F |
| surfaceContainer (nav bar) | hsl(h 20% 93%) | hsl(h 7% 14%) | #EAF1EE | #212624 |
| surfaceContainerHigh | hsl(h 16% 91%) | hsl(h 6% 19%) | #E4ECE9 | #2E3331 |
| primary | hsl(h 55% 38%) | hsl(h 60% 78%) | #2B6F52 | #92D3B5 |
| onPrimary | #FFFFFF | hsl(h 60% 15%) | #FFFFFF | #0F3D2A |
| primaryContainer | hsl(h 60% 90%) | hsl(h 30% 24%) | #D6EBE0 | #2B5040 |
| onPrimaryContainer | hsl(h 62% 17%) | hsl(h 60% 90%) | #104630 | #D6F5E8 |
| secondaryContainer | hsl(h 22% 87%) | hsl(h 10% 24%) | #D7E5DF | #37433E |
| onSecondaryContainer | hsl(h 30% 16%) | hsl(h 30% 90%) | #1D352B | #DEEDE7 |
| onSurface (text) | hsl(h 12% 11%) | #E9E4E2 | #191F1D | #E9E4E2 |
| onSurfaceVariant (muted) | hsl(h 7% 36%) | hsl(h 6% 68%) | #55625D | #A9B2AE |
| outline | hsl(h 7% 60%) | hsl(h 5% 45%) | #92A09A | #6D7874 |
| outlineVariant | hsl(h 10% 84%) | hsl(h 6% 25%) | #D2DAD7 | #3C4440 |
| error | #B82832 | #F9949B | | |
| errorContainer | #FCD9DB | #62282C | | |

A small card-coloured tile or button on a primaryContainer card uses `ColorScheme.inkOnContainerTile`: onPrimaryContainer, or onSurface when the contrast is under 4.5 (some phones' dynamic colours in dark).

Dark is the "lifted" set: cards are lighter than the page. A Done card is filled with the habit's `soft` in light and `mid` in dark (`HabitColors.done`).

Colours that can't follow the accent (`res/values*/colors.xml`):
- Launch screen (`asusual_bg`) and the widgets' loading screen (`widget_bg`) follow the system on Android 12+ (`system_neutral1_10` / `system_neutral1_900`, Glance's `widgetBackground`). Below 12, and always for the launcher shortcuts, they are the Green values above.
- Widgets below Android 12 use `seedColorScheme(LOGO_HUE)`. On 12+ they use the wallpaper colours.
- The launcher icon background is the logo's green `#2B6F52` (`asusual_primary`).

Habit palette `hab(hue, dark)`:

| Token | Light | Dark |
| --- | --- | --- |
| solid | tone(h,48,40) | tone(h,42,66) |
| soft | tone(h,55,92) | tone(h,20,18) |
| mid | tone(h,48,82) | tone(h,24,22) |
| on | #ffffff | tone(h,40,12) |
| ink | tone(h,50,24) | tone(h,50,85) |

Habit card: bg = skip ? hi : card; progress fill = done ? done : soft; icon tile = done ? solid : partial ? mid : skip ? card : soft.

Sample habit hues: sun 38, book 215, drop 192, calm 275, dumbbell 12, pill 95, leaf 150, pen 330.

## Habit icons (24x24, stroke 1.9, round caps/joins, no fill)
- sun: circle(12,12,r4) + `M12 2.5v2M12 19.5v2M4.6 4.6L6 6M18 18l1.4 1.4M2.5 12h2M19.5 12h2M4.6 19.4L6 18M18 6l1.4-1.4`
- book: `M5 4.5A1.5 1.5 0 0 1 6.5 3H19v14H6.5A1.5 1.5 0 0 0 5 18.5z` + `M5 18.5A1.5 1.5 0 0 0 6.5 20H19`
- drop: `M12 3.5s6 6.4 6 10.5a6 6 0 0 1-12 0c0-4.1 6-10.5 6-10.5z`
- calm: `M12 19c-1.8-1.6-3-3.8-3-6.5s1.2-5.2 3-7c1.8 1.8 3 4.3 3 7s-1.2 4.9-3 6.5z` + `M12 19c-3.5 0-7-2-8-6 2.6-.2 5 .6 6.6 2.2` + `M12 19c3.5 0 7-2 8-6-2.6-.2-5 .6-6.6 2.2`
- dumbbell: `M6.5 7v10M3.5 9.5v5M17.5 7v10M20.5 9.5v5M6.5 12h11`
- pill: rect(x3 y8.5 w18 h7 rx3.5) rotated -45° about (12,12) + `M9.5 9.5l5 5`
- leaf: `M5 19c0-8 5-14 14-14 0 9-6 14-14 14z` + `M5 19l8-8`
- pen: `M4 20h4L19 9l-4-4L4 16z` + `M14 6l4 4`

UI glyphs: plus `M12 5v14M5 12h14`, check `M5 12.5l4.5 4.5L19 7.5`.
