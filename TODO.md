# To do

Open work, roughly in priority order. Pick one, open an issue to say you're on it, and follow [`AGENTS.md`](AGENTS.md).

## 2.0.0 (branch `release-2.0.0`, design round 2026-12-24)

Built from `asusual-design-changes-2026-12-24.zip` (all three versions of that day); what changed and the rules are in [`DESIGN-CHANGES.md`](DESIGN-CHANGES.md). Not committed or released yet.

| # | Feature | Design | Build |
|---|---|---|---|
| 1 | Days a week ("3 days a week" on any days) | in | done |
| 2 | Every N days | removed by the designer | not planned |
| 3 | Pause a habit | in | done |
| 4 | Timer in the amount sheet | in | done |
| 5 | Several reminders (up to 5) | in | done |
| 6 | Limit habits ("At most") | in | done |
| 7 | Morning / Afternoon / Evening / Any time on Today | in | done |
| 8 | Share picture of a streak | in | done |
| 9 | App lock | rejected by the designer | not planned |
| 10 | Health Connect (Android 14+, reads only) | in | done |
| 11 | Log days before a habit's start | in | done |
| 12 | Import from CSV, with Copy instructions for AI | in | done |
| 13 | Connected apps in About, the "Back up, steps and alarms" card on Today, How to use | in | done |
| 14 | Journal prompt "How did today go?" | in | done |
| 15 | Today's lines and card order | in | done |
| 16 | Get started in two steps, no sample habits | in | done |
| 17 | Green by default, six named accents, calmer greys | in | done |
| - | Empty states, On this phone, lifted dark colours, one segmented control, filled nav icons | in | done |

### Before release
- [ ] **Check it in the app,** then commit (the maintainer). Version 2.0.0 (34), `CHANGELOG.md` and the store's "What's new" (`34.txt`) are written.
- [ ] **The extras sheet with a real Google account** (release build): Today → Set up → Connect, then Backups should say it backed up.
- [ ] **Health Connect with real data:** a phone with steps or sleep in Health Connect. On the emulator only the permission flow and a filled-in amount from test data were checked.
- [ ] **Play Console → App content → Health apps declaration** for reading steps, sleep and exercise; Play can hold the release without it. The answers are in [`docs/PLAY-DATA-SAFETY.md`](docs/PLAY-DATA-SAFETY.md). Update the privacy policy on the developer's site too (`PRIVACY.md` is done).
- [ ] **Timer on a real phone:** an hour with the app closed, and the notification on ColorOS.
- [ ] **An alarm during a call:** the card says "Ringing softly while you're on a call".
- [ ] **Smoke suite:** not run and not extended for this round (user, 2026-12-24). `tools/verify/smoke.py` needs work before it can pass: it expects the sample habits on a fresh install (start `.SampleDataActivity` instead), "Skip for now", three Get started steps, the old Extra phone settings sheet and the Reminder card's warning.
- [ ] **Translations** of the new texts (de, es, fr, hi, ja, pt-BR) read by a native speaker.
- [ ] README and store screenshots (`docs/screenshots/`, `release/`), if the new screens should be in them.

## Later, only if many ask
- [ ] A direct import for one app, such as Loop. The CSV import covers every app through a spreadsheet or an AI chat.

## Testing (on a real phone)
- [ ] **Alarm reminders (Android 14+, Play build):** ring full screen with the phone locked (slide = Done), silenced by the power button in a pocket, and with Do Not Disturb on (the alarm channel bypasses it). After the full-screen intent declaration in Play Console, check Play kept `USE_FULL_SCREEN_INTENT` (Settings → Apps → Asusual → Full screen notifications). The emulator covers every other case (smoke `alarm_*`).
- [ ] **Google Drive on the release build:** install `weft-v1.6.0-github.apk` (or the Play build), Connect Google Drive (tick Google Drive), Back up now, Restore. The minified Drive path hasn't run on the emulator since it lost its connection to Google (2026-11-02).
- [ ] **Google Drive edge cases:** Switch account with two accounts; revoke Asusual in the Google account, then Back up now (it should ask again).
- [ ] **In-App Updates** from a Play install with a lower versionCode (internal testing or internal app sharing): About → Check for updates, and the daily prompt on launch; back out once and check that version isn't offered again.
- [ ] **In-App Review** from the support prompt on a Play install (Play shows it a few times at most; the store page is the fallback).
