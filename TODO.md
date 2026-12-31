# To do

Open work, roughly in priority order. Pick one, open an issue to say you're on it, and follow [`AGENTS.md`](AGENTS.md).

## 2.0.0 (branch `release-2.0.0`)

Everything in the round is built; [`CHANGELOG.md`](CHANGELOG.md) lists it. Version 2.0.0 (34) and the store's "What's new" (`34.txt`) are written.

- [ ] **Push the branch and release** (the maintainer).
- [ ] **Play Console → App content → Health apps declaration** for reading steps, sleep and exercise; Play can hold the release without it. The answers are in [`docs/PLAY-DATA-SAFETY.md`](docs/PLAY-DATA-SAFETY.md). Update the privacy policy on the developer's site too (`PRIVACY.md` is done).
- [ ] **Translations** of the new texts (de, es, fr, hi, ja, pt-BR) read by a native speaker.

## Testing (only a real phone or account can)

Everything else is covered by the unit tests, the component tests and `tools/verify/smoke.py`.

- [ ] **Google Drive, release build:** More → Features → Back up to Google Drive → Connect, Backups says it backed up, Back up now, Restore. Then switch between two accounts, and revoke Asusual in the Google account (Back up now should ask again).
- [ ] **Health Connect:** a watch or fitness app that writes steps or sleep.
- [ ] **Timer:** an hour with the app closed, and its notification on ColorOS.
- [ ] **Alarms, Play build:** full screen on a locked phone, the power button in a pocket, Do Not Disturb on, and during a call ("Ringing softly while you're on a call"). After the full-screen intent declaration, check Play kept `USE_FULL_SCREEN_INTENT` (Settings → Apps → Asusual → Full screen notifications).
