# Asusual privacy policy

_Last updated: 24 December 2026_

Asusual (called Weft, and Sprout before that, until November 2026) is an open-source habit tracker for Android, published by Mohd. Nisab under the developer name mid apps ("we"). This policy covers the Asusual app from Google Play, GitHub Releases and F-Droid.

## What Asusual stores

Your habits, check-ins, notes and settings are stored on your device, in the app's private storage. We don't run a server and never receive this data. In the Google Play and GitHub builds you can also choose to keep backups in your own Google Drive (see below).

## What Asusual collects and shares

We collect nothing: Asusual has no account, no ads, no analytics and no crash reporting, and it doesn't share data with anyone. The only data that leaves your phone is the optional Google Drive backup, which goes to your own Google account (Google Play's Data safety section lists it as collected, optional and not shared).

- The F-Droid build doesn't connect to the internet and contains no Google code.
- The Google Play build connects to the internet only for Google Drive backup, once you connect it (see below). Checking for updates and the "Rate on Play Store" card go through the Google Play app on your phone, not through Asusual.
- The GitHub build connects to GitHub (`api.github.com` and GitHub's download servers) to check for a new version of Asusual and download it; that request contains no personal data. It also connects to Google for Google Drive backup, once you connect it.

## Permissions

- **Notifications**: to show the habit reminders you set.
- **Alarms & reminders** (exact alarms): optional, so reminders arrive on time.
- **Full-screen notifications**: so a habit reminder you set as an alarm can ring over the lock screen. Without it, the alarm rings as a notification.
- **Display over other apps**: optional (Reminders & alarms → On this phone). It lets Asusual open a ringing alarm itself when the phone is off or locked and Android didn't open it. Asusual draws nothing visible over other apps.
- **Health Connect: read steps, sleep and exercise** (Android 14 and later): optional. Asked for when you set a habit to "Fill in from Health Connect" (only the kind you pick), or when you tap Connect for Health Connect on Today's "Back up, steps and alarms" card or in About → Connected apps (steps and sleep). See below.
- **Run at startup**: to set your reminders again after the phone restarts.

## Health Connect

Allowing access from Today's card or Connected apps doesn't read anything by itself: Asusual only reads for habits you set to fill in.

If you turn on "Fill in from Health Connect" for a habit, Asusual reads the one kind of data you pick (your step count, time asleep, or minutes of exercise) for today and yesterday, while the app is open. It adds them up into that habit's amount for the day and keeps only that number, on your phone, with your other check-ins. It never writes to Health Connect and never reads anything else from it.

That amount is part of your check-ins, so it is included in exports and in your own Google Drive backup if you use them. We never receive it. It isn't used for ads and isn't sold or shared with anyone. Turn it off for the habit, or remove Asusual's access in Health Connect, at any time.

## Backups and exports

- **Export** writes a JSON or CSV file wherever you choose, using Android's file picker. What happens to that file afterwards is up to you.
- **Import** reads only the JSON or CSV file you pick, on your phone. Nothing in it is sent anywhere.
- **Copy instructions for AI** puts a fixed text on your phone's clipboard, with none of your data in it. Asusual doesn't read the clipboard and doesn't connect to any AI. If you paste the text and your old data into an AI chat, that goes to the company that runs it, under its privacy policy.
- **Google Drive backup** (Google Play and GitHub builds, off until you tap Connect): you pick a Google account and allow Asusual to use its own hidden folder in that account's Drive (the `drive.appdata` permission) and to read the account's email address, which Asusual shows on its Backup & restore screen. Asusual can only see the files it made there, not the rest of your Drive. Each backup is the same data as a JSON export (your habits, check-ins, notes and settings), compressed, plus your phone's name and the number of habits, so you can tell backups apart when restoring. Backups go straight from your phone to your Drive, when you tap "Back up now" or on the schedule you choose (overnight while charging, on Wi-Fi only unless you turn that off). Asusual keeps the latest 10 and deletes older ones. Google stores them under your Google account and Google's privacy policy; we never receive them.
  - Asusual uses the Google account access only to keep and restore these backups and to show the account's email address. It doesn't use it for ads, doesn't sell it or share it with anyone, and no person reads it. Asusual's use and transfer of information received from Google APIs adheres to the [Google API Services User Data Policy](https://developers.google.com/terms/api-services-user-data-policy), including the Limited Use requirements.
  - **Disconnect** stops backups and removes Asusual's access to your account; the backups stay in your Drive. **Delete backups from Drive** deletes them. You can also delete them in Google Drive (Settings → Manage apps → Asusual → Delete hidden app data) and remove Asusual's access in your Google account's security settings.
- **Android backup**: if your phone's backup is turned on, Android may include Asusual's data in your device backup. Google runs that backup under your Google account and its own privacy policy. Asusual never sees it.

## Deleting your data

Uninstall Asusual, or clear its storage in Android Settings → Apps → Asusual → Storage. If you used Google Drive backup, also use "Delete backups from Drive" (or delete Asusual's hidden data in Google Drive) as described above. Because we hold no copy, there is nothing for us to delete on our side.

## Children

Asusual isn't directed at children under 13 and collects no data from anyone.

## Changes

If this policy changes, the new version is published at this address with a new date.

## Contact

Email hello.midapps@gmail.com, or open an issue at https://github.com/nisabmohd/asusual/issues.
