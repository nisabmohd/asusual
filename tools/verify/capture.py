#!/usr/bin/env python3
"""Recaptures the design PNGs in design/ from the app, the way they have been taken since 2026-10-19.

The debug build's sample habits on Sunday 27 Sep, the status bar at 9:30 (demo mode), the default Green accent and Lexend,
1080 x 2400 at 420 dpi. Needs a rootable emulator (a "default" system image, e.g. Sprout_API_35) to set
the date, and the play debug build (it has the debug-only SampleDataActivity, SheetPreviewActivity and DriveStateActivity).

    ./gradlew :app:assemblePlayDebug
    python3 tools/verify/capture.py              # every screen this script knows
    python3 tools/verify/capture.py insights     # only the names that contain these words
"""
import os
import sys
import time

sys.path.insert(0, os.path.dirname(__file__))
import device as d  # noqa: E402

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
APK = os.path.join(ROOT, "app/build/outputs/apk/play/debug/app-play-debug.apk")
# CAPTURE_DIR=<dir> saves elsewhere, e.g. to compare with a mockup before replacing it.
DESIGN = os.environ.get("CAPTURE_DIR") or os.path.join(ROOT, "design")
# The Google account shown on the Backup & restore captures.
ACCOUNT = "alex.rivera@gmail.com"

SCREENS = []


def screen(fn):
    SCREENS.append(fn)
    return fn


def save(name, wait=1.2):
    """Saves the screen as design/<name>.png once the UI has settled."""
    # Again before each shot: a notice posted since (USB debugging) brings the icons back.
    d.shell("am broadcast -a com.android.systemui.demo -e command notifications -e visible false")
    time.sleep(wait)
    with open(os.path.join(DESIGN, name + ".png"), "wb") as f:
        f.write(d.subprocess.run([d.ADB, "exec-out", "screencap", "-p"], capture_output=True).stdout)
    print("saved", name)


def save_full_length(name, height):
    """A long screen in one capture: the display is made [height] px tall for the shot."""
    d.shell(f"wm size 1080x{height}")
    time.sleep(2.5)
    save(name)
    d.shell("wm size reset")
    time.sleep(2)


def demo_status_bar():
    # Gesture navigation (the thin handle), as on every earlier capture.
    d.shell("cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural")
    time.sleep(2)
    d.shell("settings put global sysui_demo_allowed 1")
    for cmd in (
        "-e command enter",
        "-e command clock -e hhmm 0930",
        "-e command battery -e level 100 -e plugged false",
        "-e command network -e wifi show -e level 4 -e fully true -e mobile hide",
        "-e command notifications -e visible false",
    ):
        d.shell(f"am broadcast -a com.android.systemui.demo {cmd}")


def fresh(card=False, features=""):
    """An empty app past Get started, filled with the debug build's sample habits; [features] are on, as on a new install none."""
    d.shell(f"pm clear {d.PACKAGE}")
    d.shell(f"pm grant {d.PACKAGE} android.permission.POST_NOTIFICATIONS")
    d.shell(f"am start -W -n {d.PACKAGE}/.SampleDataActivity --ez card {str(card).lower()} --es features '{features}'")
    time.sleep(1.5)
    d.shell(f"am start -W -n {d.PACKAGE}/.MainActivity")
    assert d.exists("Today", timeout=20)


def turn_on(features):
    """Exactly these extras (keys, or "all") on; the habits stay."""
    d.shell(f"am start -W -n {d.PACKAGE}/.SampleDataActivity --es features '{features}'")
    time.sleep(1.5)
    d.shell(f"am start -W -n {d.PACKAGE}/.MainActivity")
    time.sleep(1)


def setup():
    root = d.adb("root")
    assert "cannot run as root" not in root, "needs a rootable emulator image to set the date"
    time.sleep(2)
    d.adb("wait-for-device")
    d.shell("settings put global auto_time 0")
    d.shell("date 092709302026.00")  # Sunday 27 Sep 2026, 9:30
    demo_status_bar()
    d.adb("uninstall", d.PACKAGE)
    out = d.adb("install", APK)
    assert "Success" in out, f"install failed: {out}"
    fresh()
    time.sleep(1.5)


def teardown():
    d.shell("am broadcast -a com.android.systemui.demo -e command exit")
    d.shell("settings put global auto_time 1")


# --- screens ----------------------------------------------------------------------------------


@screen
def welcome():
    """Get started: the first screen, two habits picked, then the practice card after a few tries."""
    d.shell(f"pm clear {d.PACKAGE}")
    d.shell(f"am start -W -n {d.PACKAGE}/.MainActivity")
    assert d.exists("Get started", timeout=20)
    save("welcome")
    dark(True)
    save("welcome-dark")
    dark(False)
    d.tap("Get started", timeout=10)
    d.tap("Read", timeout=10)
    d.tap("Drink water")
    save("welcome-pick")
    d.tap("Continue")
    d.tap("Mark Read done", timeout=10)
    d.tap("Mark Read not done")
    d.long_press("Read")
    d.tap("What stopped you from finishing?")
    d.type_text("Fell asleep after 10 pages.")
    d.tap("Save")
    time.sleep(6)  # the Undo bar leaves
    save_full_length("welcome-practice", 2798)
    fresh()


def more_row(name):
    """Opens More's row [name], not the tab with the same name."""
    link("more")
    d.scroll_to(name)
    x, y = min((n for n in d.dump() if n.label == name), key=lambda n: n.bounds[1]).center
    d.tap_xy(x, y)
    time.sleep(1)


@screen
def extras_card():
    """The first days' card on Today and the Make it yours sheet it opens."""
    fresh(card=True)
    save("today-features-card")
    dark(True)
    save("today-features-card-dark")
    dark(False)
    d.tap("Have a look")
    save("make-it-yours-sheet")
    d.tap("Done")
    fresh()


@screen
def extras_pages():
    """Habit options (as on a new install, and all on), its question, and More → Journal."""
    turn_on("")
    more_row("Habit options")
    save("habit-options")
    more_row("Journal")
    save("journal-settings")
    turn_on("all")
    seed([COFFEE, dict(COFFEE, name="Phone time", icon="mobile_off", colorHue=215, target=2, unit="h")])
    more_row("Habit options")
    dark(True)
    save("habit-options-all-on-dark")
    dark(False)
    d.tap("Limits")
    save("habit-options-turn-off-sheet")
    d.back()
    fresh()


@screen
def icon_and_color():
    """New habit as it is with every extra off, and the sheet behind the habit's tile."""
    turn_on("")
    link("habit/new")
    d.tap("Measure")
    save_full_length("new-habit-plain", 2700)
    d.tap("Name")
    d.type_text("Walk 10k steps")
    for label, text in (("Target", "10000"), ("Unit", "steps"), ("Step", "500")):
        d.tap(label)
        d.shell("input keyevent KEYCODE_MOVE_END KEYCODE_DEL")  # Step starts at 1
        d.type_text(text)
    d.back()  # the keyboard
    d.tap("Icon and colour")
    d.tap("Run")
    d.tap("Green")
    d.tap("Done")
    save_full_length("new-habit-measure", 2700)
    d.tap("Icon and colour")
    save("icon-color-sheet")
    dark(True)
    save("icon-color-sheet-dark")
    dark(False)
    d.back()
    d.back()
    if d.exists("Discard", contains=True, timeout=1):
        d.tap("Discard", contains=True)


@screen
def journal_prompt():
    turn_on("notePrompt")
    d.nav("Journal")
    save("journal-prompt")
    d.tap("Write")
    save("write-about-sheet")
    d.back()
    turn_on("")


@screen
def how_to():
    d.nav("More")
    d.scroll_to("How to use Asusual")
    d.tap("How to use Asusual")
    save_full_length("how-to", 2700)
    d.back()


@screen
def more():
    d.nav("More")
    d.scroll_to_top()
    save_full_length("more", 4000)
    d.scroll_to("Accent")
    save("more-accent-picker")
    dark(True)
    save("more-accent-picker-dark")
    dark(False)


@screen
def about():
    d.nav("More")
    d.scroll_to("About Asusual")
    d.tap("About Asusual")
    time.sleep(1)
    save_full_length("about", 3250)
    d.back()


# design/navigation-bar.png is cut from the 2026-11-08 mockup (insights.png), not captured.


# design/notifications.png is a mockup (rendered from its HTML), not captured: there is no lock screen to capture it on.


@screen
def amount_sheet_duration():
    d.nav("Today")
    d.scroll_to("Workout")
    d.long_press("Workout")
    save("amount-sheet-duration")
    d.back()


@screen
def support_prompt_sheet():
    d.nav("Today")
    d.shell(f"am start -n {d.PACKAGE}/.SheetPreviewActivity --es sheet support")
    save("support-prompt-sheet")
    d.back()


@screen
def update_sheet():
    d.nav("Today")
    d.shell(f"am start -n {d.PACKAGE}/.SheetPreviewActivity --es sheet update")
    save("update-sheet")
    d.back()


@screen
def edit_day_sheet():
    d.nav("Habits")
    d.tap("Week")
    time.sleep(1.5)
    # Read's mark for Saturday 26 Sep (a partial day with a note in the sample data).
    marks = [n for n in d.dump() if n.label.startswith("Read") and "Saturday" in n.label]
    if not marks:
        marks = [n for n in d.dump() if "Saturday, 26 Sep" in n.label]
    assert marks, "no Saturday mark for Read"
    d.tap_xy(*marks[0].center)
    save("edit-day-sheet")
    d.back()


@screen
def note_actions_sheet():
    d.nav("Journal")
    d.long_press("Only 8 pages", contains=True)
    save("note-actions-sheet")
    d.back()


@screen
def drive_account_sheet():
    # The device's clock (27 Sep), not this computer's: "Backed up today, 9:12 AM".
    now = int(d.shell("date +%s").strip())
    hour_ago = (now - 18 * 60) * 1000
    d.shell(f"am start -n {d.PACKAGE}/.DriveStateActivity --es account {ACCOUNT} --el lastBackupAt {hour_ago} --ei count 7")
    time.sleep(1)
    d.nav("More")
    d.scroll_to_top()
    d.tap("Backups", contains=True)
    d.scroll_to("Google account")
    d.tap("Google account")
    save("drive-account-sheet")
    d.back()
    d.back()


@screen
def backup_screens():
    """Backup & restore, connected and not, and its Frequency sheet."""
    now = int(d.shell("date +%s").strip())
    for account in ("", ACCOUNT):
        extra = f"--es account {account} --el lastBackupAt {(now - 18 * 60) * 1000} --ei count 7" if account else ""  # no extras: disconnected
        d.shell(f"am start -n {d.PACKAGE}/.DriveStateActivity {extra}")
        time.sleep(1)
        d.nav("More")
        d.scroll_to_top()
        d.tap("Backups", contains=True)
        save("backup-restore" if account else "backup-restore-not-connected")
        if account:
            d.tap("Frequency")
            save("backup-frequency-sheet")
            d.back()
        d.back()


@screen
def language_and_font():
    d.nav("More")
    d.scroll_to("Font")
    d.tap("Font")
    save("font-sheet")
    d.back()
    d.scroll_to("Language")
    d.tap("Language")
    save("language-sheet")
    d.back()


@screen
def new_note():
    """New note before typing and while typing."""
    link("note/new")
    save("new-note")
    d.tap("What", contains=True)
    d.type_text("Busy d")
    time.sleep(1)
    save("new-note-typing")
    d.back()
    d.back()
    if d.exists("Discard", contains=True, timeout=1):
        d.tap("Discard", contains=True)


@screen
def filter_sheet():
    d.nav("Journal")
    d.tap("Filter by habit")
    save("filter-sheet")
    d.back()


@screen
def journal_empty():
    """The Journal filtered to Vitamins, which has no notes (design 2026-11-09)."""
    d.nav("Journal")
    d.tap("Filter by habit")
    d.tap("Vitamins")
    d.tap("Show notes for 1 habit", contains=True)
    assert d.exists("No Vitamins notes yet", timeout=4)
    save("journal-empty")
    d.tap("Show all notes")


def journal_reset():
    """Filters last while the app is open: restart it so the next screen starts unfiltered."""
    d.shell(f"am force-stop {d.PACKAGE}")
    d.shell(f"am start -W -n {d.PACKAGE}/.MainActivity")
    time.sleep(1.5)


def journal_pick_habits(*names):
    d.tap("Filter by habit")
    for n in names:
        d.tap(n)
    d.tap("Show notes for", contains=True)
    time.sleep(1)


def journal_pick_dates(first, last):
    d.tap("Filter by date")
    d.tap(first)
    d.tap(last)
    d.tap("Show ", contains=True)
    time.sleep(1)


@screen
def today():
    d.nav("Today")
    d.scroll_to_top()
    save("today")
    dark(True)
    save("today-dark")
    dark(False)


@screen
def journal():
    """Compact note cards, one day's notes grouped (design 2026-11-11)."""
    d.nav("Journal")
    d.scroll_to_top()
    save("journal")


@screen
def journal_filters():
    """The Journal filtered by habits, by dates, and by both (journal-*-filter)."""
    d.nav("Journal")
    journal_pick_habits("Read", "No sugar")
    save("journal-habit-filter")
    journal_reset()
    d.nav("Journal")
    journal_pick_dates("21", "24")
    save("journal-date-filter")
    journal_pick_habits("No sugar", "Drink water")
    save("journal-date-habit-filter")
    journal_reset()


@screen
def date_range_sheet():
    d.nav("Journal")
    d.tap("Filter by date")
    d.tap("September 21", contains=True)
    d.tap("September 27", contains=True)
    save("date-range-sheet")
    d.back()


@screen
def reminder_time_sheet():
    d.nav("More")
    d.scroll_to("Reminders & alarms")
    d.tap("Reminders & alarms")
    d.tap("Default reminder")
    save("reminder-time-sheet")
    d.back()
    d.back()


@screen
def icon_picker():
    d.nav("Today")
    d.tap("New habit")
    d.tap("Icon and colour")
    d.tap("All icons")
    save("icon-picker")
    d.back()
    d.back()
    d.back()


@screen
def drive_restore_sheet():
    now = int(d.shell("date +%s").strip())
    d.shell(f"am start -n {d.PACKAGE}/.DriveStateActivity --es account {ACCOUNT} --el lastBackupAt {(now - 18 * 60) * 1000} --ei count 7")
    time.sleep(1)
    d.nav("More")
    d.scroll_to_top()
    d.tap("Backups", contains=True)
    d.tap("Restore from Drive")
    # The list needs backups in a real Drive; without one there is only an error to show.
    if d.exists("Couldn't reach", contains=True):
        d.back()
        raise AssertionError("no backups in Drive, drive-restore-sheet.png is left as it is")
    save("drive-restore-sheet")
    d.back()
    d.back()


@screen
def habit_detail():
    """Read's page (edit, archive and delete buttons; recaptured 2026-11-08 for the new Edit / Archive icons)."""
    db = f"/data/data/{d.PACKAGE}/databases/sprout.db"
    hid = d.shell(f'sqlite3 {db} "select id from habit where name=\'Read\'"').strip()
    d.shell(f"am start -a android.intent.action.VIEW -d asusual://habit/{hid} {d.PACKAGE}")
    assert d.exists("Read", timeout=8)
    save("habit-detail")
    d.back()


@screen
def new_habit():
    d.nav("Today")
    d.tap("New habit")
    save("new-habit")
    d.back()


def wake_up_alarm():
    """Wake up at 7 as an alarm at 6:30, not logged today; returns its id."""
    db = f"/data/data/{d.PACKAGE}/databases/sprout.db"
    d.shell(f"am force-stop {d.PACKAGE}")
    d.shell(f'sqlite3 {db} "update habit set reminderType=\'ALARM\', reminderMinutes=390 where name=\'Wake up at 7\'"')
    day = d.shell("date +%s").strip()
    hid = d.shell(f'sqlite3 {db} "select id from habit where name=\'Wake up at 7\'"').strip()
    d.shell(f'sqlite3 {db} "delete from entry where habitId={hid} and date={int(day) // 86400}"')
    return hid


@screen
def alarm_ringing():
    """The ringing screen for Wake up at 7 (made an alarm at 6:30), opened over the lock screen."""
    hid = wake_up_alarm()
    d.shell(f"appops set {d.PACKAGE} USE_FULL_SCREEN_INTENT allow")
    d.shell("date 092706302026.00")  # 6:30, so the screen shows the alarm's own time
    demo_status_bar()
    d.shell("am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0630")
    d.shell("input keyevent KEYCODE_SLEEP")
    time.sleep(1.5)
    d.shell(f"am broadcast -n {d.PACKAGE}/.notify.ReminderReceiver -a app.sprout.habits.action.REMINDER --el habitId {hid}")
    time.sleep(4)
    save("alarm-3-ringing")
    d.shell(f"am broadcast -n {d.PACKAGE}/.notify.ReminderActionReceiver -a app.sprout.habits.action.ALARM_DISMISS --el habitId {hid}")
    d.shell("date 092709302026.00")
    d.shell("am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0930")
    d.shell("input keyevent KEYCODE_WAKEUP")
    d.shell("wm dismiss-keyguard")
    time.sleep(1.5)


@screen
def alarm_during_call():
    """Wake up at 7 ringing at 6:30 during a call: only the card, over the phone app."""
    hid = wake_up_alarm()
    d.shell("date 092706302026.00")
    demo_status_bar()
    d.shell("am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0630")
    d.home()
    d.adb("emu", "gsm", "call", "5550123")
    time.sleep(3)
    d.adb("emu", "gsm", "accept", "5550123")
    time.sleep(2)
    d.shell("input keyevent KEYCODE_CALL")  # brings the call's own screen up
    time.sleep(2)
    d.shell(f"am broadcast -n {d.PACKAGE}/.notify.ReminderReceiver -a app.sprout.habits.action.REMINDER --el habitId {hid}")
    time.sleep(3)
    save("alarm-12-during-a-call")
    d.shell(f"am broadcast -n {d.PACKAGE}/.notify.ReminderActionReceiver -a app.sprout.habits.action.ALARM_DISMISS --el habitId {hid}")
    d.adb("emu", "gsm", "cancel", "5550123")
    d.shell("date 092709302026.00")
    d.shell("am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0930")
    d.home()
    d.shell(f"am start -W -n {d.PACKAGE}/.MainActivity")


def alarm_permissions(notifications, exact, full_screen, restart=True):
    """Sets what alarms are allowed (1.6.2's Set up alarms), on a phone that passes for a OnePlus."""
    if restart:
        d.shell(f"am force-stop {d.PACKAGE}")
        d.shell("setprop debug.asusual.maker oneplus")
    d.shell(f"pm {'grant' if notifications else 'revoke'} {d.PACKAGE} android.permission.POST_NOTIFICATIONS")
    # Off the battery allow-list (root puts the app there): allow-listed apps may always set exact alarms.
    d.shell(f"dumpsys deviceidle whitelist -{d.PACKAGE}")
    d.shell(f"appops set {d.PACKAGE} SCHEDULE_EXACT_ALARM {'allow' if exact else 'deny'}")
    d.shell(f"appops set {d.PACKAGE} USE_FULL_SCREEN_INTENT {'allow' if full_screen else 'deny'}")
    if restart:
        d.shell(f"am start -W -n {d.PACKAGE}/.MainActivity")
        time.sleep(1.5)
    else:
        # Asusual re-reads them when it comes back to the front, as after the system settings page.
        d.shell("input keyevent KEYCODE_HOME")
        time.sleep(1)
        d.shell(f"am start -W -n {d.PACKAGE}/.MainActivity")
        time.sleep(1.5)


def alarm_permissions_reset():
    d.shell(f"am force-stop {d.PACKAGE}")
    d.shell("setprop debug.asusual.maker ''")
    alarm_permissions(True, True, True, restart=False)


@screen
def alarm_setup():
    """Set up alarms (alarm-9a/b/c), opened by picking Alarm on New habit's Reminder sheet."""
    turn_on("alarms")
    alarm_permissions(False, False, False)
    d.nav("Today")
    d.tap("New habit")
    d.scroll_to("tap to set a time", contains=True)
    d.tap("tap to set a time", contains=True)
    d.tap("Alarm")  # nothing is allowed: Set up alarms opens over the Reminder sheet
    assert d.exists("Set up alarms", timeout=5)
    save("alarm-9a-setup-sheet-none")
    alarm_permissions(True, True, False, restart=False)
    assert d.exists("Set up alarms", timeout=5)
    save("alarm-9b-setup-sheet-partly")
    alarm_permissions(True, True, True, restart=False)
    assert d.exists("Done", timeout=5)
    save("alarm-9c-setup-sheet-all-set")
    d.tap("Done")
    d.back()
    d.back()
    if d.exists("Discard", contains=True, timeout=1):
        d.tap("Discard", contains=True)
    alarm_permissions_reset()
    turn_on("")


@screen
def more_reminders_alarms():
    """More with its Reminders & alarms row (full screen can't ring), the screen with On this phone,
    and the Alarm sound sheet (design 2026-12-24). With alarms off it is only what notifications need."""
    turn_on("")
    link("more")
    d.scroll_to("Reminders & alarms")
    d.tap("Reminders & alarms")
    save("more-reminders-screen")
    d.back()
    turn_on("alarms")
    alarm_permissions(True, True, False)
    d.nav("More")
    d.scroll_to_top()
    save_full_length("more-reminders-alarms-row", 4000)
    d.scroll_to("Reminders & alarms")
    d.tap("Reminders & alarms")
    assert d.exists("Allow Asusual to", timeout=5)
    save_full_length("more-reminders-alarms-screen", 3300)
    d.scroll_to("Alarm sound")
    d.tap("Alarm sound")
    d.tap("Asusual")  # plays it: the row says "Playing"
    save("alarm-11-sound-sheet")
    d.back()
    d.back()
    alarm_permissions_reset()
    turn_on("")


@screen
def archive_habit_sheet():
    """Archive asks first (2026-11-11, docs/DESIGN-RULES.md 10): the prompt over Habit detail."""
    d.nav("Habits")
    d.tap("Read")
    d.tap("Archive")  # the header's round button (its description)
    assert d.exists("Archive Read?", timeout=5)
    save("archive-habit-sheet")
    d.tap("Cancel")
    d.back()


@screen
def insights():
    d.nav("Insights")
    d.scroll_to_top()
    save_full_length("insights", 3760)


# --- flexible goals and the other 2026-12-24 features -------------------------------------------


@screen
def today_and_habits():
    """The plain screens with the sample habits."""
    d.nav("Habits")
    d.tap("Week")
    save("habits-week")
    d.tap("Overall")
    save("habits-overall")


DB = f"/data/data/{d.PACKAGE}/databases/sprout.db"
TODAY = 20723  # Sunday 27 Sep 2026


def link(path):
    d.shell(f"am start -W -a android.intent.action.VIEW -d asusual://{path} {d.PACKAGE}")
    time.sleep(1.5)


def dark(on):
    d.shell(f"cmd uimode night {'yes' if on else 'no'}")
    time.sleep(2)


def seed(habits, entries=()):
    """Replaces the data: habits as dicts of columns, entries as (habit id, days ago, status, amount[, from Health])."""
    d.shell(f"am force-stop {d.PACKAGE}")
    now = int(d.shell("date +%s").strip()) * 1000
    sql = ["delete from entry", "delete from note", "delete from habit"]
    for i, h in enumerate(habits):
        row = dict(
            id=i + 1, trackType="CHECK", target=1, unit="", step=1, daysMask=127, sortOrder=i, archived=0, askForNote=0,
            showOnWidget=1, createdAt=now - 80 * 86_400_000, durationUnit="MINUTES", reminderType="NOTIFICATION",
            extraReminders="", atMost=0, pauses="", healthSource="NONE",
        )
        row.update(h)
        values = ",".join(repr(v) if isinstance(v, str) and v != "null" else str(v) for v in row.values())
        sql.append(f"insert into habit({','.join(row)}) values({values})")
    for e in entries:
        hid, ago, status, amount = e[:4]
        at = now - ago * 86_400_000 - 158 * 60_000  # 6:52 AM
        sql.append(f"insert into entry(habitId,date,status,amount,loggedAt,fromHealth) values({hid},{TODAY - ago},'{status}',{amount},{at},{int(len(e) > 4)})")
    path = os.path.join(os.environ.get("TMPDIR", "/tmp"), "asusual-seed.sql")
    with open(path, "w") as f:
        f.write("begin;" + ";".join(sql) + ";commit;pragma wal_checkpoint(truncate);")
    d.adb("push", path, "/data/local/tmp/seed.sql")
    os.remove(path)
    out = d.shell(f"sqlite3 {DB} < /data/local/tmp/seed.sql; rm /data/local/tmp/seed.sql")
    assert "rror" not in out, out
    d.shell(f"am start -W -n {d.PACKAGE}/.MainActivity")
    time.sleep(2)


WAKE = dict(name="Wake up at 7", icon="alarm", colorHue=38, reminderMinutes=420)
READ = dict(name="Read", icon="menu_book", colorHue=215, trackType="AMOUNT", target=20, unit="pages", reminderMinutes=480)
WORKOUT = dict(name="Workout", icon="fitness_center", colorHue=12, trackType="AMOUNT", target=45, unit="min", step=5, timesPerWeek=3, reminderMinutes=1050)
WALK = dict(name="Walk outside", icon="directions_walk", colorHue=150, trackType="AMOUNT", target=8000, unit="steps", step=500, healthSource="STEPS")
COFFEE = dict(name="Coffee", icon="local_cafe", colorHue=330, trackType="AMOUNT", target=2, unit="cups", atMost=1)
SWIM = dict(name="Swim", icon="pool", colorHue=192, timesPerWeek=2)


def flexible_data(workout_today=False, **changes):
    turn_on("all")
    habits = [dict(h) for h in (WAKE, READ, WORKOUT, WALK, COFFEE, SWIM)]
    for h in habits:
        h.update(changes)
    entries = [(1, 0, "DONE", 1), (2, 0, "PARTIAL", 15), (4, 0, "PARTIAL", 5240, 1), (5, 0, "DONE", 1)]
    for ago in range(1, 70):
        entries += [(1, ago, "DONE", 1)] if ago % 12 else []
        entries += [(2, ago, "PARTIAL", 12) if ago % 5 == 0 else (2, ago, "DONE", 20)] if ago % 9 else []
        entries += [(3, ago, "DONE", 45)] if ago % 7 in (3, 5) or (ago % 7 == 1 and ago > 7) else []
        entries += [(4, ago, "DONE", 8000, 1)] if ago % 4 else [(4, ago, "PARTIAL", 6100, 1)]
        entries += [(5, ago, "PARTIAL", 3)] if ago % 13 == 0 else []
        entries += [(6, ago, "DONE", 1)] if ago % 7 in (4, 6) else []
    if changes.get("pauses"):
        entries = [e for e in entries if e[1]]
    seed(habits, entries)


@screen
def flexible_goals():
    """Days a week, groups, limits, Health Connect, the timer and Share, on one set of habits."""
    d.shell(f"pm grant {d.PACKAGE} android.permission.health.READ_STEPS")
    flexible_data()
    save_full_length("today-groups", 2780)
    dark(True)
    save_full_length("today-groups-dark", 2780)
    link("habits")
    d.tap("Week")
    save("habits-week-dark")
    dark(False)
    save("habits-week-any-days")
    d.tap("Overall")
    save("habits-overall-any-days")
    link("habit/3")
    save("habit-detail-any-days")
    link("habit/2")
    d.tap("Share Read")
    time.sleep(2)
    d.back()
    with open(os.path.join(DESIGN, "share-picture.png"), "wb") as f:
        f.write(d.subprocess.run([d.ADB, "exec-out", f"cat /data/data/{d.PACKAGE}/cache/share/asusual-streak.png"], capture_output=True).stdout)
    link("insights")
    for _ in range(3):
        d.swipe(540, 1800, 540, 500)
    d.tap("Streak")
    save("insights-streak")
    link("today")
    d.scroll_to_top(2)
    d.long_press("Coffee")
    save("amount-sheet-limit")
    d.back()


@screen
def habit_editor():
    """New / Edit habit: any days, several reminders, At most, Health Connect, Pause."""
    flexible_data()
    link("habit/3")
    d.tap("Edit habit")
    d.scroll_to("Tap the reminder", contains=True)
    save("new-habit-any-days")
    d.scroll_to("Pause")
    d.tap("Pause")
    save("pause-sheet")
    d.back()
    d.back()
    journal_reset()
    link("habit/5")
    d.tap("Edit habit")
    save("new-habit-at-most")
    d.tap("Count it as, Limit")
    save("count-it-as-sheet")
    d.back()
    d.back()
    journal_reset()
    link("habit/4")
    d.tap("Edit habit")
    save("new-habit-health-connect")
    d.tap("Fill in from Health Connect")
    save("health-connect-sheet")
    d.back()
    d.back()
    flexible_data(extraReminders="780,1080")
    link("habit/2")
    d.tap("Edit habit")
    d.scroll_to("Add time")
    save("new-habit-several-reminders")
    d.back()
    alarm_permissions(True, True, True)
    turn_on("all")
    seed([dict(WAKE, reminderMinutes=390, reminderType="ALARM")])
    link("habit/1")
    d.tap("Edit habit")
    d.scroll_to("Add time")
    save("alarm-1-new-habit-reminder")
    d.tap("6:30", contains=True)
    time.sleep(1.5)
    save("alarm-2-reminder-sheet")
    d.back()
    d.back()
    alarm_permissions_reset()


@screen
def timer():
    """The amount sheet's timer: running, stopped, goal reached; Today and the notification."""
    prefs = f"/data/data/{d.PACKAGE}/shared_prefs/timer.xml"

    def run(minutes, seconds):
        d.shell(f"am force-stop {d.PACKAGE}")
        owner = d.shell(f"stat -c %U /data/data/{d.PACKAGE}").strip()
        started = int(d.shell("date +%s").strip()) * 1000 - (minutes * 60 + seconds) * 1000
        rows = "".join(f'<long name="{k}" value="{v}" />' for k, v in dict(habitId=3, day=TODAY, base=0, startedAt=started).items())
        d.shell(f"echo '<map>{rows}</map>' > {prefs}; chown {owner}:{owner} {prefs}; chmod 660 {prefs}")
        d.shell(f"am start -W -n {d.PACKAGE}/.MainActivity")
        time.sleep(2)

    flexible_data()
    d.long_press("Workout")
    save("amount-sheet-timer-ready")
    d.back()
    run(12, 20)
    save("today-timer")
    d.long_press("Workout")
    save("amount-sheet-timer-running")
    d.tap("Stop", timeout=3)
    save("amount-sheet-timer-stopped")
    d.back()
    run(45, 5)
    d.long_press("Workout")
    save("amount-sheet-timer-goal")
    d.back()
    run(12, 20)
    dark(True)
    d.shell("cmd statusbar expand-notifications")
    save("timer-notification-dark")
    d.shell("cmd statusbar collapse")
    dark(False)
    d.shell(f"am force-stop {d.PACKAGE}; rm {prefs}")
    # Timer and Undo together, on a habit in hours.
    seed([dict(READ, name="Study", unit="hour", target=1, step=0.25)], [(1, 0, "PARTIAL", 0.12)])
    d.long_press("Study")
    save("amount-sheet-timer-undo")
    d.tap("Timer")
    save("amount-sheet-timer-undo-running")
    d.tap("Stop")
    save("amount-sheet-timer-undo-resume")
    d.back()


@screen
def card_lines():
    """Every line a Today card can have (design 2026-12-24, 15)."""
    turn_on("")
    seed(
        [
            dict(WORKOUT, target=45, reminderMinutes="null"), dict(name="Walk outside", icon="directions_walk", colorHue=150, reminderMinutes=780),
            dict(name="Vitamins", icon="nutrition", colorHue=95), dict(READ, reminderMinutes="null"),
            dict(name="Water plants", icon="potted_plant", colorHue=150, timesPerWeek=2), dict(COFFEE, name="Sweets", icon="breakfast_dining", target=1, unit=""),
            dict(name="Stretch", icon="self_improvement", colorHue=192, trackType="AMOUNT", target=45, unit="min"),
            dict(name="Drink water", icon="water_drop", colorHue=192, trackType="AMOUNT", target=8, unit="glasses"), dict(COFFEE, colorHue=38),
            dict(name="Screen time", icon="mobile_off", colorHue=215, trackType="AMOUNT", target=2, unit="h", atMost=1),
            dict(WALK, name="Walk 10k steps", target=10000), dict(WAKE, reminderMinutes="null"), dict(name="Floss", icon="dentistry", colorHue=330, timesPerWeek=3),
            dict(name="Sleep 8 h", icon="bed", colorHue=275, trackType="AMOUNT", target=8, unit="h", healthSource="SLEEP"),
            dict(name="No smoking", icon="smoke_free", colorHue=275), dict(name="Evening journal", icon="edit_note", colorHue=330, timesPerWeek=3),
        ],
        [(8, 0, "PARTIAL", 5), (9, 0, "DONE", 1), (10, 0, "PARTIAL", 2.5), (11, 0, "PARTIAL", 8240, 1), (12, 0, "DONE", 1), (13, 0, "DONE", 1),
         (13, 2, "DONE", 1), (14, 0, "DONE", 8.2, 1), (15, 0, "SKIP", 0), (1, 1, "DONE", 45), (1, 3, "DONE", 45), (5, 2, "DONE", 1),
         (16, 1, "DONE", 1), (16, 2, "DONE", 1), (16, 4, "DONE", 1)],
    )
    save_full_length("today-card-lines", 4560)


@screen
def paused():
    """A paused habit's page, and Today with everything paused."""
    flexible_data(pauses=f"{TODAY}-{TODAY + 7}")
    link("habit/2")
    save("habit-detail-paused")
    link("today")
    dark(True)
    save("today-everything-paused-dark")
    dark(False)


@screen
def days_before_start():
    """Habits → Week on the week a habit was added: the days before it can be logged."""
    turn_on("")
    now = int(d.shell("date +%s").strip()) * 1000
    seed([dict(READ, createdAt=now - 10 * 86_400_000), dict(WAKE, createdAt=now - 80 * 86_400_000)],
         [(1, a, "DONE", 20) for a in range(1, 11)] + [(2, a, "DONE", 1) for a in range(1, 60) if a % 11])
    link("habits")
    d.tap("Previous week")
    save("habits-week-before-start")


@screen
def nothing_yet():
    """The empty states (Journal filtered is journal-empty)."""
    turn_on("")
    seed([])
    save("today-empty")
    link("habits")
    save("habits-empty")
    link("journal")
    save("journal-no-notes")
    link("insights")
    save("insights-empty")


@screen
def import_csv():
    """Import from file with a CSV: the question, what it added, a file that can't be read, and the copied instructions."""
    turn_on("")
    seed([dict(READ)], [(1, 1, "DONE", 20)])
    folder = "/sdcard/Download"
    days = [f"2026-09-{n:02d}" for n in range(1, 27)]
    rows = [f"{day},{habit},done" for habit in ("Run", "Stretch", "Vitamins") for day in days] + ["yesterday,Run,done", "2026-09-04,Run,maybe"]
    for name, text in (("old-habits.csv", "date,habit,status\n" + "\n".join(rows)), ("notes.csv", "hello,there\n")):
        path = os.path.join(os.environ.get("TMPDIR", "/tmp"), name)
        with open(path, "w") as f:
            f.write(text)
        d.adb("push", path, f"{folder}/{name}")
        os.remove(path)
        d.shell(f"content call --method scan_file --uri content://media --arg {folder}/{name}")

    def pick(name):
        d.tap("Import from file")
        if not d.exists(name, timeout=4):
            d.tap("Show roots")
            d.tap("Downloads")
        d.tap(name, timeout=6)
        time.sleep(1.5)

    d.nav("More")
    d.tap("Backups", contains=True)
    row = d.find("Copy instructions for AI")
    d.shell(f"input tap {row.center[0]} {row.center[1]}")
    save("import-instructions-copied", wait=0.3)  # the check stays for two seconds
    time.sleep(5)
    pick("old-habits.csv")
    save("import-csv-sheet")
    d.tap("Add")
    save("import-csv-added")
    d.tap("Undo")
    time.sleep(2)
    pick("notes.csv")
    save("import-csv-unreadable")
    d.shell(f"rm {folder}/old-habits.csv {folder}/notes.csv")


def main(words):
    picked = [s for s in SCREENS if not words or any(w in s.__name__ for w in words)]
    # The alarm capture clears Wake up at 7's day in the sample data, and the ones after it replace
    # the sample data: take them last.
    last = [alarm_ringing, flexible_goals, habit_editor, timer, card_lines, paused, days_before_start, import_csv, nothing_yet]
    picked.sort(key=lambda s: last.index(s) + 1 if s in last else 0)
    setup()
    try:
        for s in picked:
            try:
                # Each screen starts from Asusual in front (a sheet's Back may have left the app).
                d.shell(f"am start -n {d.PACKAGE}/.MainActivity")
                time.sleep(1.5)
                s()
            except Exception as e:  # keep going: one screen failing shouldn't stop the rest
                print("FAILED", s.__name__, e)
                d.shell(f"am start -n {d.PACKAGE}/.MainActivity")
                time.sleep(2)
    finally:
        teardown()


if __name__ == "__main__":
    main(sys.argv[1:])
