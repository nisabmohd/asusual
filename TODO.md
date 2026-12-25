# To do

Open work, roughly in priority order. Pick one, open an issue to say you're on it, and follow [`AGENTS.md`](AGENTS.md).

## 2.0.0 (branch `release-2.0.0`)

Everything in the round is built; [`CHANGELOG.md`](CHANGELOG.md) lists it. Version 2.0.0 (34) and the store's "What's new" (`34.txt`) are written.

- [ ] **Push the branch and release** (the maintainer).
- [ ] **Play Console → App content → Health apps declaration** for reading steps, sleep and exercise; Play can hold the release without it. The answers are in [`docs/PLAY-DATA-SAFETY.md`](docs/PLAY-DATA-SAFETY.md). Update the privacy policy on the developer's site too (`PRIVACY.md` is done).
- [ ] **Translations** of the new texts (de, es, fr, hi, ja, pt-BR) read by a native speaker.

## Design

- [ ] **Amount sheet with both Timer and Undo.** A habit in minutes or hours that already has something logged today shows both, and no design covers it (the timer mockups have only the timer pill). Built for now: a row of their own under the name, half each, 40dp ([`design/amount-sheet-timer-undo.png`](design/amount-sheet-timer-undo.png), a capture). To design: that sheet with Timer, with the time running and with Resume, on a 347dp wide phone too, where the name and "Goal 1 hour · today" have to stay on one line each.

## Testing (only a real phone or account can)

Everything else is covered by the unit tests, the component tests and `tools/verify/smoke.py`.

- [ ] **Google Drive, release build:** Today → Set up → Connect, Backups says it backed up, Back up now, Restore. Then switch between two accounts, and revoke Asusual in the Google account (Back up now should ask again).
- [ ] **Health Connect:** a watch or fitness app that writes steps or sleep.
- [ ] **Timer:** an hour with the app closed, and its notification on ColorOS.
- [ ] **Alarms, Play build:** full screen on a locked phone, the power button in a pocket, Do Not Disturb on, and during a call ("Ringing softly while you're on a call"). After the full-screen intent declaration, check Play kept `USE_FULL_SCREEN_INTENT` (Settings → Apps → Asusual → Full screen notifications).
