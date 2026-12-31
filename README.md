# Asusual

Asusual (formerly Weft, and Sprout before that) is a small, open-source habit tracker for Android. It keeps your habits and notes on your phone, works without an account, and the APK is about 3 MB.

**No ads · No tracking · No account · Free and open source (GPL v3)** · [Website](https://nisabmohd.com/asusual)

[<img src="docs/badges/github.png" alt="Get it on GitHub" height="80">](https://github.com/nisabmohd/asusual/releases/latest)
[<img src="docs/badges/obtainium.png" alt="Get it on Obtainium" height="80">](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/nisabmohd/asusual)

| Today | Log an amount | Week | Overall |
| --- | --- | --- | --- |
| ![Today](docs/screenshots/02-today.png) | ![Log an amount](docs/screenshots/03-log-amount.png) | ![Week view](docs/screenshots/04-habits-week.png) | ![Overall heatmap](docs/screenshots/05-habits-overall.png) |
| **Habit detail** | **Journal** | **Insights** | **Dark mode** |
| ![Habit detail](docs/screenshots/06-habit-detail.png) | ![Journal](docs/screenshots/07-journal.png) | ![Insights](docs/screenshots/09-insights.png) | ![Dark mode](docs/screenshots/13-today-dark.png) |

More: [welcome](docs/screenshots/01-welcome.png), [filter by habit](docs/screenshots/08-filter-by-habit.png), [date range](docs/screenshots/10-date-range.png), [new habit](docs/screenshots/12-new-habit.png), [settings](docs/screenshots/11-more.png), [Google Drive backup](docs/screenshots/19-drive-backup.png), [font](docs/screenshots/18-font-sheet.png).

### Alarms

Turn on Ring like an alarm in More → Reminders & alarms and any reminder can be an alarm. It rings full screen, even on a locked phone, until you slide it done, log an amount, skip today or dismiss it. Snooze up to three times. One screen shows what your phone needs to allow, and you pick the sound.

| Ringing | Reminders & alarms |
| --- | --- |
| ![Alarm ringing on a locked phone](docs/screenshots/20-alarm.png) | ![Reminders & alarms settings](docs/screenshots/22-alarm-setup.png) |

### Widgets

<img src="docs/screenshots/21-widgets.png" alt="All four widgets on one home screen" width="270">

| Today | This week | Today strip | Streak |
| --- | --- | --- | --- |
| ![Today widget](docs/screenshots/14-widget-today.png) | ![This week widget](docs/screenshots/15-widget-week.png) | ![Today strip widget](docs/screenshots/16-widget-strip.png) | ![Streak widget](docs/screenshots/17-widget-streak.png) |

## What it does

Each day, every habit is done, partly done (with an amount such as 15 of 20 pages) or skipped. Swipe right to mark a habit done, swipe left to skip it, tap its circle to toggle it, or press and hold to log an amount and add a note. Swiping the other way undoes a swipe. Days you skip are left out of your score, so one bad day doesn't sink the week.

You can also:

- keep it as simple as that, or turn on only the features you use (limits, a timer, alarms, Health Connect, groups on Today), each in the part of More it belongs to
- ask for a habit every day, on chosen weekdays, or 1 to 6 times a week on any days
- set a limit ("at most 2 cups"), time habits measured in minutes or hours, and pause a habit without losing its streak
- fill in steps, sleep or exercise from Health Connect (Android 14 and later), read only
- see each week at a glance, or the last 26 weeks as a heatmap, with scores and streaks, and share a streak as a picture
- keep a Journal of short notes tied to a habit and a day, filtered by habit or by dates
- look back at any date range in Insights, for all habits or a few, with each habit ranked by score or by streak
- get a reminder at the time you pick, as a notification with Done / +step / Dismiss buttons or as an alarm that rings full screen until you slide it done, snoozing up to three times (with Asusual's own tone or any sound on your phone, and one place to allow what alarms need), and a nudge in the evening to add a note when you skip a habit that asks for one
- add four home-screen widgets that stay in sync with the app; the Today widget marks habits done from the home screen
- export everything, including your settings, to a JSON file and import it again, export a CSV for spreadsheets, or bring old data in from a CSV
- back up to your own Google Drive, by hand or every night while charging, and restore any of the last 10 backups (Google Play and GitHub builds)
- long-press the app icon for Add note and New habit
- choose light or dark, dynamic color from your wallpaper or an accent color, one of five fonts and a text size
- use it in English, Hindi, Spanish, German, French, Portuguese (Brazil) or Japanese, separately from the phone's language

[`docs/FEATURES.md`](docs/FEATURES.md) describes each feature in detail.

## Download

Download `asusual-vX.Y.Z-github.apk` from the latest [GitHub release](https://github.com/nisabmohd/asusual/releases). There are three builds:

- `github` is the one on GitHub Releases. It checks GitHub for new versions (About → Check for updates, or once a day on its own), then downloads and installs the update for you. It has Google Drive backup, which uses Google's sign-in library and needs Google Play services on the phone.
- `foss` has no Google code, no update check and no network access at all. This is the one for F-Droid, which updates it. Backup is to a file only.
- `play` is the Google Play build: updates and ratings through Google Play, and Google Drive backup.

**Obtainium:** tap the Obtainium badge above on your phone, or add `https://github.com/nisabmohd/asusual` in [Obtainium](https://github.com/ImranR98/Obtainium). When it asks which APK to install, pick the `foss` one; Obtainium keeps it up to date. All GitHub builds are signed with the same key, so you can switch between them without losing your data.

Asusual runs on Android 8.0 and later.

## Privacy

Asusual has no ads, no analytics and no trackers. It asks for notifications, for reminders; "Alarms & reminders" if you want them on the minute (and for alarm reminders); and full-screen notifications, so an alarm reminder can ring over the lock screen. Displaying over other apps is optional and only used to open a ringing alarm. On Android 14 and later it can read steps, sleep or exercise from Health Connect, only if you turn that on. Your data only leaves the phone when you export it or turn on Google Drive backup, which writes to a hidden folder in your own Drive that only Asusual can see. See the [privacy policy](https://nisabmohd.com/asusual/privacy) ([`PRIVACY.md`](PRIVACY.md)).

## Build

You need JDK 17 or later and the Android SDK (API 36).

```sh
./gradlew :app:assembleFossDebug
./gradlew :app:assemblePlayRelease
```

Kotlin, Jetpack Compose and Material 3, with Room, DataStore, Navigation Compose and Glance. Charts are drawn with Compose `Canvas`. No dependency injection, chart or image libraries.

## Contributing

See [`CONTRIBUTING.md`](CONTRIBUTING.md) for setup and testing, and [`AGENTS.md`](AGENTS.md) for the rules every change follows. Open tasks are in [`TODO.md`](TODO.md).

## Support

Asusual is free and has no ads. I build it because I enjoy it. If it helps you, you can [sponsor me on GitHub](https://github.com/sponsors/nisabmohd) or star the repo.

## Contact

Asusual is made by **mid apps** (Nisab Mohd & contributors). Questions, ideas or press: [hello.midapps@gmail.com](mailto:hello.midapps@gmail.com). Bugs and feature requests: [GitHub Issues](https://github.com/nisabmohd/asusual/issues).

## License

Asusual is licensed under the [GNU General Public License v3.0](LICENSE). The bundled fonts (Space Grotesk, Outfit, Lexend and Atkinson Hyperlegible Next) use the SIL Open Font License 1.1; see [`licenses/fonts`](licenses/fonts). The Asusual mark (the wave in the app icon) is mid apps' own, and the app's icons are [Solar](https://www.figma.com/community/file/1166831539721848736) by 480 Design, CC BY 4.0; see [`licenses/icons`](licenses/icons).
