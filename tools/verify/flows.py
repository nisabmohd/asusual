#!/usr/bin/env python3
"""End-to-end journeys through 2.0.0, the way a person goes through them: set something up, use it, change
their mind, undo, close the app, come back tomorrow or next week.

    ./gradlew :app:assemblePlayDebug
    python3 tools/verify/flows.py             # every journey
    python3 tools/verify/flows.py timer pause # only journeys whose name contains these words

Needs a rootable emulator (a "default" system image such as Sprout_API_35): the journeys move the clock,
and read and fill the database. Each one starts from its own data, so they run in any order. The
clock, permissions and phone settings are put back at the end. SMOKE_APK, SMOKE_SKIP and FAIL_SHOTS work
as in smoke.py.
"""
import datetime
import json
import os
import re
import sys
import time

sys.path.insert(0, os.path.dirname(__file__))
import device as d  # noqa: E402
import smoke  # noqa: E402

JOURNEYS = []


def journey(fn):
    """A check of smoke.py's kind; kept apart too, so this file can run alone."""
    def run():
        begin()
        fn()
    run.__name__ = fn.__name__
    JOURNEYS.append(run)
    return smoke.check(run)


# --- the phone ---------------------------------------------------------------------------------

DATA = f"/data/data/{d.PACKAGE}"
DOWNLOADS = "/sdcard/Download"
# A Wednesday in the middle of a month, so the week and the month have days on both sides.
START = datetime.datetime(2026, 9, 23, 10, 0)


def clock(when):
    """Sets the phone's clock; `day()` and the app follow."""
    d.shell(f"date {when:%m%d%H%M%Y.%S}")
    time.sleep(1.2)


def now():
    return datetime.datetime.strptime(d.shell("date '+%Y-%m-%d %H:%M:%S'").strip(), "%Y-%m-%d %H:%M:%S")


def day():
    return smoke._epoch_day()


def clear_files():
    """The files of earlier journeys, from the folder and from Android's own list of files (the picker shows that one)."""
    d.shell(f"content delete --uri content://media/external/file --where \"_data like '%/Download/asusual%'\"; rm -f {DOWNLOADS}/asusual*")


def begin():
    """The same phone for every journey: rooted, 10:00 on START, English, upright, light, usual text size."""
    d.screen_size = UPRIGHT
    smoke.root()
    d.shell(f"am force-stop {d.PACKAGE}")
    d.shell("cmd statusbar collapse; settings put global auto_time 0; settings put system accelerometer_rotation 0")
    d.shell("cmd window user-rotation lock 0; settings put system font_scale 1.0; cmd uimode night no")
    # The Undo bar's 4 s are less than two looks at the screen; Android's own setting for people who need longer.
    d.shell("settings put secure accessibility_interactive_ui_timeout_ms 12000")
    clear_files()
    clock(START)


def put_back():
    d.shell(f"cmd locale set-app-locales {d.PACKAGE} --locales ''")
    d.shell("cmd window user-rotation lock 0; settings put system font_scale 1.0; cmd uimode night no")
    d.shell("settings delete secure accessibility_interactive_ui_timeout_ms; cmd statusbar collapse")
    clear_files()
    d.shell(f"date {datetime.datetime.now():%m%d%H%M%Y.%S}; settings put global auto_time 1")


def allow(notifications=True, exact=True, full_screen=True):
    d.shell(f"pm {'grant' if notifications else 'revoke'} {d.PACKAGE} android.permission.POST_NOTIFICATIONS")
    if not exact:
        d.shell(f"dumpsys deviceidle whitelist -{d.PACKAGE}")
    d.shell(f"appops set {d.PACKAGE} SCHEDULE_EXACT_ALARM {'allow' if exact else 'deny'}")
    d.shell(f"appops set {d.PACKAGE} USE_FULL_SCREEN_INTENT {'allow' if full_screen else 'deny'}")


# --- the app -----------------------------------------------------------------------------------

def new_install():
    """Asusual as on the day it is installed."""
    d.shell(f"pm clear {d.PACKAGE}")
    allow()
    d.open_app()
    assert d.exists("Get started", timeout=12), "Get started missing on a fresh install"


def app_with(habits=(), entries=(), notes=(), card=False, features="all"):
    """
    Asusual past Get started with exactly this data: habits as dicts of columns (id is the place in the
    list, from 1), entries as (habit id, days ago, status, amount[, from Health Connect]), notes as
    (habit id, days ago, text). [features]: the keys of the extras that are on; [card]: Today's
    "Want more?" is still there.
    """
    turn(False)  # upright, whatever an interrupted journey left
    d.shell(f"pm clear {d.PACKAGE}")
    allow()
    d.shell(f"am start -W -n {d.PACKAGE}/.SampleDataActivity --ez card {str(card).lower()} --es features '{features}'")
    time.sleep(1.5)
    d.shell(f"am force-stop {d.PACKAGE}")
    today, ms = day(), int(d.shell("date +%s").strip()) * 1000
    lines = ["delete from entry", "delete from note", "delete from habit", "delete from sqlite_sequence"]
    for i, h in enumerate(habits):
        row = dict(
            id=i + 1, icon="menu_book", colorHue=215, trackType="CHECK", target=1, unit="", step=1, daysMask=127, sortOrder=i,
            archived=0, askForNote=0, showOnWidget=1, createdAt=ms - 80 * 86_400_000, durationUnit="MINUTES",
            reminderType="NOTIFICATION", extraReminders="", atMost=0, pauses="", healthSource="NONE",
        )
        row.update(h)
        lines.append(f"insert into habit({','.join(row)}) values({','.join(repr(v) for v in row.values())})")
    for e in entries:
        hid, ago, status, amount = e[:4]
        lines.append(
            "insert into entry(habitId,date,status,amount,loggedAt,fromHealth) "
            f"values({hid},{today - ago},'{status}',{amount},{ms - ago * 86_400_000 - 3_600_000},{int(len(e) > 4)})")
    for hid, ago, text in notes:
        lines.append(f"insert into note(habitId,date,text,updatedAt) values({hid},{today - ago},'{text}',{ms})")
    path = os.path.join(os.environ.get("TMPDIR", "/tmp"), f"asusual-flows-{os.getpid()}.sql")
    with open(path, "w") as f:
        f.write("begin;" + ";".join(lines) + ";commit;pragma wal_checkpoint(truncate);")
    d.adb("push", path, "/data/local/tmp/flows.sql")
    os.remove(path)
    out = d.shell(f"sqlite3 {smoke.DB} < /data/local/tmp/flows.sql 2>&1; rm /data/local/tmp/flows.sql")
    assert "rror" not in out, out
    open_today()


def open_today():
    d.open_app()
    assert d.exists("Today", timeout=10), "Asusual didn't open on Today"


def reopen():
    """Swiped away and opened again."""
    d.shell(f"am force-stop {d.PACKAGE}")
    open_today()


def process_dies():
    """Android takes the app's process in the background; its alarms and notifications stay."""
    d.home()
    d.shell(f"kill -9 $(pidof {d.PACKAGE})")
    time.sleep(1)


def link(path):
    d.shell(f"am start -W -a android.intent.action.VIEW -d asusual://{path} {d.PACKAGE}")
    time.sleep(1.2)


def next_day(days=1, at=(10, 0)):
    """The clock moves on while Asusual is closed; then it is opened again."""
    d.shell(f"am force-stop {d.PACKAGE}")
    clock((now() + datetime.timedelta(days=days)).replace(hour=at[0], minute=at[1], second=0))
    open_today()


def sees(*texts, timeout=6.0, contains=False):
    """Every one of [texts] is on screen together."""
    end, missing = time.time() + timeout, list(texts)
    while True:
        labels = [n.label.replace("\u202f", " ").replace("\u00a0", " ") for n in d.dump()]
        missing = [t for t in texts if not any(l == t or (contains and t in l) for l in labels)]
        if not missing:
            return
        if time.time() > end:
            raise AssertionError(f"not on screen: {missing}; there is {[l for l in labels if l][:45]}")
        time.sleep(0.3)


def gone(*texts, timeout=4.0, contains=False):
    end = time.time() + timeout
    while True:
        labels = [n.label.replace("\u202f", " ").replace("\u00a0", " ") for n in d.dump()]
        left = [t for t in texts if any(l == t or (contains and t in l) for l in labels)]
        if not left:
            return
        if time.time() > end:
            raise AssertionError(f"still on screen: {left}")
        time.sleep(0.3)


def undo(message):
    """The Undo bar with [message]; taps its Undo (the last one: the bar is drawn on top)."""
    end = time.time() + 8
    while time.time() < end:
        nodes = d.dump()
        if any(n.label == message for n in nodes):
            d.tap_xy(*[n for n in nodes if n.label == "Undo"][-1].center)
            return
    raise AssertionError(f"no Undo bar saying {message!r}")


def until(what, read, timeout=6.0):
    """Waits for the database: a write lands a moment after the tap."""
    end = time.time() + timeout
    while True:
        value = read()
        if value:
            return value
        if time.time() > end:
            raise AssertionError(what)
        time.sleep(0.3)


def is_logged(habit, want, ago=0):
    until(f"habit {habit}, {ago} days ago: wanted {want!r}, got {smoke.entry(habit, day() - ago)!r}",
          lambda: smoke.entry(habit, day() - ago).replace(".0", "") == want)


def column(name, habit=1):
    return smoke.sql(f"select {name} from habit where id={habit}")


def swipe_card(name, right=True):
    n = d.scroll_to(name)
    assert n, f"no card for {name}"
    w, _ = d.screen_size()
    a, b = (0.2, 0.95) if right else (0.8, 0.05)
    d.swipe(int(w * a), n.center[1], int(w * b), n.center[1], 300)


def tap_last(label):
    smoke.tap_lowest(label)


def tap_in_view(label, contains=False):
    n = d.scroll_to(label, contains, max_swipes=14)
    assert n, f"not on this screen: {label!r}"
    d.tap_xy(*n.center)


UPRIGHT = d.screen_size


def turn(sideways):
    d.screen_size = (lambda: UPRIGHT()[::-1]) if sideways else UPRIGHT  # `wm size` stays the upright one
    d.shell(f"cmd window user-rotation lock {int(sideways)}")
    time.sleep(2)


def notifications():
    """Asusual's posted notifications as "title | text", in the shade's words."""
    out = d.shell("dumpsys notification --noredact").split("mArchive")[0]
    found = []
    for record in re.split(r"\n    NotificationRecord\(", out)[1:]:
        if f"pkg={d.PACKAGE}" not in record.split("\n")[0]:
            continue
        title = re.search(r"android\.title=\w+ \((.*)\)", record)
        text = re.search(r"android\.text=\w+ \((.*)\)", record)
        if title:
            found.append(f"{title.group(1)} | {text.group(1) if text else ''}")
    return found


def reminders():
    """The times ("2026-09-23 13:00") Android will wake Asusual for a habit's reminder."""
    out = d.shell("dumpsys alarm")
    return sorted(set(re.findall(r"tag=\*walarm\*:app\.sprout\.habits\.action\.REMINDER\n\s+type=\S+ origWhen=(\d{4}-\d\d-\d\d \d\d:\d\d)", out.replace("\r", ""))))


def reminder_set_for(*want):
    until(f"reminders wanted at {want}, set for {reminders()}", lambda: reminders() == sorted(want) or (not want and not reminders()))


def saved_settings():
    return d.shell(f"strings {DATA}/files/datastore/settings.preferences_pb")


WAKE = dict(name="Wake up at 7", icon="alarm", colorHue=38)
READ = dict(name="Read", trackType="AMOUNT", target=20, unit="pages")
WORKOUT = dict(name="Workout", icon="fitness_center", colorHue=12, trackType="AMOUNT", target=45, unit="min", step=5)
COFFEE = dict(name="Coffee", icon="local_cafe", colorHue=330, trackType="AMOUNT", target=2, unit="cups", atMost=1)
SWIM = dict(name="Swim", icon="pool", colorHue=192)


# --- the journeys ------------------------------------------------------------------------------


@journey
def new_user_from_get_started_to_the_second_day():
    new_install()
    d.tap("Get started")
    sees("Pick a few habits", "Skip")
    # Nothing picked: Continue waits.
    d.tap("Continue")
    sees("Pick a few habits")
    d.tap("Read")
    d.tap("Add your own habit")
    sees("Your own habit", "Add this habit")
    if not d.exists("Name", timeout=1):
        d.tap_xy(*next(n for n in d.dump() if "EditText" in n.cls).center)
    else:
        d.tap("Name")
    d.type_text("Call mum")
    d.back()
    d.tap("Add this habit")
    sees("Call mum")
    d.tap("Continue")
    sees("Try it on this card", "Skip")
    d.tap("Mark Read done")  # practice only: nothing may be saved
    tap_in_view("Go to Today")
    sees("Read", "Call mum", "of today", timeout=10)
    assert smoke.sql("select count(*) from entry") == "0", "the practice card was saved"
    assert smoke.sql("select group_concat(name) from habit") == "Read,Call mum", "not just the picked habits: no samples"
    # The first real log, and changing their mind.
    d.tap("Mark Call mum done")
    undo("Call mum marked done")
    is_logged(2, "")
    d.tap("Mark Call mum done")
    is_logged(2, "DONE|1")
    reopen()
    gone("Get started")
    sees("Mark Call mum not done")
    next_day()
    sees("Mark Call mum done")


@journey
def new_user_skips():
    new_install()
    d.tap("Get started")
    d.tap("Read")
    d.tap("Skip")  # from the picks: nothing to start with
    sees("Nothing here yet", "Add habit", timeout=10)
    assert smoke.sql("select count(*) from habit") == "0", "skipping left habits behind"
    link("insights")
    sees("Insights", "Not enough to show yet")
    gone("This week", timeout=1)
    reopen()
    sees("Add habit")
    d.tap("Add habit")
    sees("New habit", "Name")
    d.tap("Close")
    # From the practice: with what was picked.
    new_install()
    d.tap("Get started")
    d.tap("Workout")
    d.tap("Continue")
    sees("Try it on this card")
    d.tap("Skip")
    sees("Workout", "of today", timeout=10)
    assert smoke.sql("select group_concat(name) from habit") == "Workout"


@journey
def get_started_survives_back_and_turning():
    new_install()
    d.tap("Get started")
    d.tap("Workout")
    turn(True)
    turn(False)
    d.tap("Continue")
    sees("Try it on this card")
    d.back()
    sees("Pick a few habits")
    d.tap("Workout")  # taken back: nothing picked any more, so Continue waits
    d.tap("Continue")
    sees("Pick a few habits")
    d.tap("Workout")
    d.tap("Continue")
    tap_in_view("Go to Today")
    sees("Workout", timeout=10)
    assert smoke.sql("select group_concat(name) from habit") == "Workout"


CARD = "Want more?"


@journey
def features_card_not_now_is_for_good():
    app_with([WAKE], card=True, features="")
    sees(CARD, "Timer, alarms, groups and more. Turn on only what helps.", "Not now", "Have a look")
    d.tap("Not now")
    gone(CARD)
    until("the answer isn't kept", lambda: "featuresCardHidden" in saved_settings())
    reopen()
    gone(CARD, timeout=2)


@journey
def features_card_opens_make_it_yours():
    app_with([WAKE], card=True, features="")
    d.tap("Have a look")
    sees("Make it yours", "All optional. You’ll find each one in More too.")
    for title in ALL_SWITCHES:
        assert not switched(title), f"{title} is on from the start"
    d.tap("Timer")
    until("the timer didn't turn on", lambda: switched("Timer"))
    d.tap("Done")
    sees("of today")
    gone(CARD, timeout=2)
    reopen()
    gone(CARD, timeout=2)
    open_options()
    assert switched("Timer"), "Habit options doesn't know what Make it yours turned on"


@journey
def features_card_leaves_after_a_week():
    app_with([WAKE], card=True, features="")
    next_day(6, at=(9, 0))
    sees(CARD)
    next_day(1, at=(11, 0))
    sees("of today")
    gone(CARD, timeout=2)


def open_options():
    link("more")
    tap_in_view("Habit options")
    sees("Week starts on")


def open_reminders():
    link("more")
    tap_in_view("Reminders & alarms")
    sees("Default reminder")


def switched(title):
    """Whether the switch row [title] is on. The switch is the whole row."""
    d.scroll_to(title)
    nodes = d.dump()
    x, y = next(n for n in nodes if n.label == title).center
    return next(n for n in nodes if n.checkable and n.bounds[0] <= x <= n.bounds[2] and n.bounds[1] <= y <= n.bounds[3]).checked


SWITCHES = ("Time-of-day groups", "Limits", "Timer", "Health Connect")
ALL_SWITCHES = SWITCHES + ("Alarms", "Note prompt")


@journey
def features_off_is_a_plain_app():
    """A new person's Asusual: nothing optional anywhere, and everything still logs."""
    app_with([dict(READ, reminderMinutes=480), dict(WORKOUT, reminderMinutes=1050)], [(1, 0, "DONE", 20)], features="")
    sees("Read", "Workout")
    for header in ("Morning", "Evening"):
        assert not d.exists(header, timeout=0.5), f"{header} without Time-of-day groups"
    d.long_press("Workout")
    sees("Save")
    assert not d.exists("Timer", timeout=0.5), "the amount sheet has a Timer"
    d.back()
    link("journal")
    sees("No notes yet")
    assert not d.exists("How did today go?", timeout=0.5), "the Journal asks without Note prompt"
    link("habit/new")
    d.tap("Measure")
    sees("Target")
    assert not d.exists("Count it as, Target", timeout=0.5), "New habit offers a limit"
    assert not d.scroll_to("Fill in from Health Connect"), "New habit offers Health Connect"
    tap_in_view("tap to set a time", contains=True)
    sees("Set reminder")
    assert not d.exists("Alarm", timeout=0.5), "the Reminder sheet offers an alarm"
    d.tap("Set reminder")
    sees("Tap the reminder to change its time.")
    d.back()
    if d.exists("Discard", contains=True, timeout=1):
        d.tap("Discard", contains=True)
    open_reminders()
    sees("Ring like an alarm", "Send notifications", "Notification sound")
    assert not switched("Ring like an alarm"), "alarms are on from the start"
    for label in ("Ring alarms on time", "Show alarms full screen", "On this phone", "Alarm sound", "Vibrate"):
        assert not d.exists(label, timeout=0.3), f"Reminders shows {label}"
    d.back()
    tap_in_view("About Asusual")
    d.scroll_to("mid apps")
    assert not d.exists("Health Connect", timeout=0.5), "About names Health Connect"


@journey
def features_turn_on_at_once_and_stay():
    app_with([dict(READ, reminderMinutes=480), dict(WORKOUT, reminderMinutes=1050)], features="")
    open_options()
    for title in SWITCHES:
        assert not switched(title), f"{title} is on from the start"
        d.tap(title)
        until(f"{title} didn't turn on", lambda: switched(title))
    # Turning on asks for no permission.
    assert d.PACKAGE in smoke.top_activity(), "turning an extra on left Asusual"
    open_reminders()
    d.tap("Ring like an alarm")
    until("alarms didn't turn on", lambda: switched("Ring like an alarm"))
    assert d.PACKAGE in smoke.top_activity(), "turning alarms on left Asusual"
    link("more")
    tap_in_view("Journal")  # the row; the tab of the same name is under the list
    sees("Prompts", "Writing")
    d.tap("Note prompt")
    until("the note prompt didn't turn on", lambda: switched("Note prompt"))
    link("today")
    sees("Morning", "Evening")
    d.long_press("Workout")
    sees("Timer", "Save")
    d.back()
    reopen()
    sees("Morning")
    open_options()
    for title in SWITCHES:
        assert switched(title), f"{title} went off again"
    open_reminders()
    assert switched("Ring like an alarm"), "alarms went off again"


@journey
def features_in_use_ask_before_going_off():
    """Coffee keeps its limit and Wake up its alarm; only the controls leave, and come back."""
    app_with([COFFEE, dict(WAKE, reminderType="ALARM", reminderMinutes=390)])
    open_options()
    d.scroll_to("Limits")
    d.tap("Limits")
    sees("Turn off limits?", "Cancel", "Turn off")
    assert d.exists("Coffee uses a limit", contains=True), "the question doesn't name the habit"
    turn(True)
    turn(False)
    d.tap("Cancel")
    assert switched("Limits"), "Cancel turned limits off"
    d.tap("Limits")
    d.tap("Turn off")
    until("limits stayed on", lambda: not switched("Limits"))
    open_reminders()
    d.tap("Ring like an alarm")
    sees("Turn off alarms?")
    d.tap("Turn off")
    until("alarms stayed on", lambda: not switched("Ring like an alarm"))
    link("today")
    sees("Nothing yet · at most 2 cups")
    link("habit/1")
    d.tap("Edit habit")
    sees("Limit")
    assert not d.exists("Count it as, Limit", timeout=0.5), "the limit's menu stayed"
    d.tap("Save")
    assert smoke.sql("select atMost from habit where id=1") == "1", "saving took the limit away"
    smoke.fire(2)
    assert smoke.ringing(), "the alarm of a habit that has one didn't ring"
    smoke.press_action(2, "ALARM_DISMISS")
    open_options()
    d.scroll_to("Limits")
    d.tap("Limits")
    until("limits stayed off", lambda: switched("Limits"))
    link("habit/1")
    d.tap("Edit habit")
    sees("Count it as, Limit")


@journey
def a_timer_running_when_its_feature_goes_off_can_be_stopped():
    app_with([WORKOUT])
    d.long_press("Workout")
    d.tap("Timer")
    sees("Stop")
    d.back()
    open_options()
    d.scroll_to("Timer")
    d.tap("Timer")
    until("the timer stayed on", lambda: not switched("Timer"))
    link("today")
    d.long_press("Workout")
    d.tap("Stop")
    gone("Stop")
    assert not d.exists("Timer", timeout=0.5) and not d.exists("Resume", timeout=0.5), "the pill stayed after Stop"


@journey
def days_a_week_through_two_weeks():
    app_with()
    d.tap("Add habit")
    d.tap("Name")
    d.type_text("Swim laps")
    d.back()
    tap_in_view("Any days")
    sees("3 days a week", "Any 3 days you like, Monday to Sunday.")
    d.tap("More days")
    sees("4 days a week")
    d.tap("Fewer days")
    d.tap("Fewer days")
    sees("2 days a week")
    d.tap("Save")
    sees("Swim laps", timeout=8)
    assert column("timesPerWeek") == "2"
    # Made on Wednesday: it counts back to nothing, and asks for no more days than are left.
    sees("0 of 2 this week")
    d.tap("Mark Swim laps done")
    sees("1 of 2 this week", contains=True)
    next_day(1)
    sees("1 of 2 this week")
    gone("Done for this week", timeout=1)
    next_day(2)  # Saturday, one to go, two days left
    sees("1 of 2 this week")
    d.tap("Mark Swim laps done")
    sees("2 of 2 this week", contains=True)
    next_day(1)  # Sunday: the week is done, the card waits at the bottom
    sees("Done for this week", "2 of 2 this week")
    gone("of today", timeout=1)
    # One more is an extra, not a problem.
    d.tap("Mark Swim laps done")
    is_logged(1, "DONE|1")
    link("habits")
    sees("Since 23 Sep", "100% complete this week")  # the week it began says since when
    next_day(1)  # Monday, a new week
    sees("0 of 2 this week")
    gone("Done for this week", timeout=1)
    d.tap("Swim laps")
    sees("0 of 2", "this week", "1 week", "best streak")


@journey
def days_a_week_must_do_near_the_end():
    app_with([dict(SWIM, timesPerWeek=3), WAKE], [(1, 1, "DONE", 1)])  # Tuesday done
    next_day(3)  # Saturday: two to go, two days left
    sees("2 to go, 2 days left")
    cards = [n.label for n in d.dump() if n.label in ("Swim", "Wake up at 7")]
    assert cards[0] == "Swim", "the habit that must be done today isn't first"
    sees("2 left", contains=True)
    next_day(1)  # Sunday: it can't be reached any more, but today still counts
    sees("2 to go, 1 day left")
    link("habits")
    sees("1 of 3 days")
    next_day(1)
    link("habits")
    d.tap("Previous week")
    sees("1 of 3 days")


@journey
def days_a_week_reminder_stops_once_reached():
    app_with([dict(SWIM, timesPerWeek=2, reminderMinutes=780)], [(1, 1, "DONE", 1)])
    smoke.fire(1)
    assert any(n.startswith("Swim |") for n in notifications()), f"no reminder with one day to go: {notifications()}"
    smoke.press_action(1, "REMINDER_DONE")
    is_logged(1, "DONE|1")
    next_day(1)
    smoke.fire(1)
    assert not notifications(), f"reminded in a week that is done: {notifications()}"
    next_day(4)  # Monday
    smoke.fire(1)
    assert notifications(), "no reminder in the new week"


@journey
def days_a_week_follows_the_first_day_of_the_week():
    app_with([dict(SWIM, timesPerWeek=2)], [(1, 2, "DONE", 1), (1, 3, "DONE", 1)])  # Monday and Sunday
    sees("1 of 2 this week")
    open_options()
    d.tap("Week starts on")
    d.tap("Sunday")
    d.back()
    d.nav("Today")
    sees("Done for this week", "2 of 2 this week")


@journey
def limit_under_over_and_skipped():
    app_with([COFFEE, WAKE], [(1, 1, "DONE", 2)])
    sees("Nothing yet · at most 2 cups")
    # Neither a tap nor a swipe marks a limit done: they ask how much.
    for way in ("tap", "swipe"):
        d.tap("Log amount") if way == "tap" else swipe_card("Coffee")
        sees("At most 2 cups · today", "Done", "Skip", "Save")
        gone("Partial", timeout=1)
        assert smoke.entry(1) == "", f"a {way} logged a limit"
        d.tap("Cancel")
    d.tap("Log amount")
    d.tap("More")
    sees("cups · 1 left")
    d.tap("Save")
    is_logged(1, "DONE|1")
    sees("1 of at most 2 cups")
    # Under the limit is only a promise until the day is over: the score is about Wake up at 7 alone.
    sees("0 done · 1 left")
    d.tap("Log amount")
    d.tap("More")
    d.tap("More")
    sees("cups · 1 over")
    d.tap("Save")
    is_logged(1, "PARTIAL|3")
    sees("3 cups · at most 2 cups", "0 done · 1 left")
    undo("Coffee · 3 cups")
    is_logged(1, "DONE|1")
    d.long_press("Coffee")
    d.tap("More")
    d.tap("More")
    d.tap("Save")
    next_day()
    sees("Nothing yet · at most 2 cups")
    link("habits")
    assert any("Coffee" in n.label and "Wednesday" in n.label and "skipped" in n.label for n in d.dump()), "a day over the limit isn't marked as not kept"
    # The day in between without a log is kept.
    next_day()
    link("habits")
    assert any("Coffee" in n.label and "Thursday" in n.label and "done" in n.label for n in d.dump()), "a day with nothing logged isn't kept"
    link("today")
    swipe_card("Coffee", right=False)
    is_logged(1, "SKIP|0")
    sees("Skipped")
    swipe_card("Coffee")
    is_logged(1, "")


@journey
def pause_until_a_date_and_back():
    app_with([dict(READ, reminderMinutes=780), WAKE], [(1, a, "DONE", 20) for a in range(1, 6)])
    link("habit/1")
    d.tap("Edit habit")
    tap_in_view("Pause")
    sees("Pause Read", "Back on Sat 26 Sep", "Back on Wed 30 Sep", "Back on Wed 7 Oct", "Until I resume", "Pick a date")
    d.tap("For 3 days")
    tap_last("Pause")
    undo("Read paused until Sat 26 Sep")  # changed their mind
    until("Undo left the pause", lambda: smoke.sql("select 'x'||pauses from habit where id=1") == "x")
    link("habit/1")
    d.tap("Edit habit")
    tap_in_view("Pause")
    d.tap("For 3 days")
    tap_last("Pause")
    until("not paused", lambda: column("pauses") == f"{day()}-{day() + 3}")
    # The reminder waits for the day it is back, and one that still arrives says nothing.
    reminder_set_for("2026-09-26 13:00")
    smoke.fire(1)
    assert not notifications(), f"reminded during the pause: {notifications()}"
    sees("Paused until Sat 26 Sep", "Resume")
    link("today")
    gone("Read", timeout=2)
    next_day(2)
    gone("Read", timeout=2)
    link("habits")
    assert any("Read" in n.label and "Thursday" in n.label and "paused" in n.label for n in d.dump()), "a paused day isn't marked paused"
    next_day(1)  # Saturday, back by itself
    sees("Read", "20 pages")
    link("habit/1")
    gone("Paused until Sat 26 Sep", timeout=1)
    # Five days before the break and none lost to it.
    d.tap("Back")
    link("habits")
    d.tap("Overall")
    sees("5-day streak")


@journey
def pause_until_resumed_from_edit_and_from_its_page():
    app_with([dict(READ, reminderMinutes=780)], [(1, 1, "DONE", 20)])
    link("habit/1")
    d.tap("Edit habit")
    tap_in_view("Pause")
    d.tap("Until I resume")
    tap_last("Pause")
    until("not paused", lambda: column("pauses") == f"{day()}-")
    reminder_set_for()
    link("today")
    sees("Everything is paused", "Enjoy the break. Resume a habit from Habits when you’re ready.")
    gone("Add note", timeout=1)
    next_day(30)
    sees("Everything is paused")
    link("habit/1")
    d.tap("Resume")
    undo("Read resumed")
    until("Undo didn't pause it again", lambda: column("pauses") == f"{day() - 30}-")
    sees("Resume")
    d.tap("Edit habit")
    n = d.scroll_to("Resume")
    assert n, "Edit habit doesn't offer Resume"
    d.tap_xy(*n.center)
    until("Resume in Edit habit did nothing", lambda: column("pauses") == f"{day() - 30}-{day()}")
    reminder_set_for(f"{now():%Y-%m-%d} 13:00")
    link("today")
    sees("Read", "20 pages")


@journey
def everything_paused_names_the_first_day_back():
    app_with([READ, WAKE], [])
    t = day()
    d.shell(f"am force-stop {d.PACKAGE}")
    smoke.sql(f"update habit set pauses='{t}-{t + 14}' where id=1; update habit set pauses='{t - 1}-{t + 2}' where id=2")
    open_today()
    sees("Everything is paused", "Your habits come back on Fri 25 Sep", contains=True)
    next_day(2)
    sees("Wake up at 7")
    gone("Read", timeout=1)


@journey
def pause_picked_in_the_calendar():
    app_with([READ])
    link("habit/1")
    d.tap("Edit habit")
    tap_in_view("Pause")
    d.tap("Pick a date")
    # Today and earlier can't be picked: the habit would never be away.
    d.tap("Wednesday, September 23, 2026")
    d.tap("Tuesday, September 22, 2026")
    sees("Use 30 Sep")
    d.tap("Next month")
    d.tap("Friday, October 2, 2026")
    d.tap("Use 2 Oct")
    sees("Back on Fri 2 Oct")
    d.back()  # out of the sheet without Pause: nothing happens
    assert column("pauses") == "", "closing the sheet paused it"
    tap_in_view("Pause")
    d.tap("Pick a date")
    d.tap("Tuesday, September 29, 2026")
    d.tap("Use 29 Sep")
    tap_last("Pause")
    until("the picked date isn't the end", lambda: column("pauses") == f"{day()}-{day() + 6}")


@journey
def several_reminders_ring_in_turn():
    app_with([READ])
    link("habit/1")
    d.tap("Edit habit")
    tap_in_view("tap to set a time", contains=True)
    sees("Reminder", "Set reminder")
    d.tap("10")  # one below 9:00 AM
    d.tap("Set reminder")
    n = d.scroll_to("Add time")
    assert n, "no Add time while the reminder is on"
    first = [x.label for x in d.dump() if x.label.startswith("Remove ")]
    assert len(first) == 1, f"the first time isn't a chip: {first}"
    d.tap("Add time")
    d.tap("Set reminder")
    d.tap("Add time")
    d.tap("Set reminder")
    sees("Tap a time to change it. Later ones skip if it’s done.")
    d.tap("Save")
    until("times not saved", lambda: column("extraReminders").count(",") == 1)
    times = sorted([int(column("reminderMinutes"))] + [int(x) for x in column("extraReminders").split(",")])
    assert times[1] - times[0] == 240 and times[2] - times[1] == 240, times
    # Now for real: the phone's clock reaches each one, with the app closed.
    d.shell(f"am force-stop {d.PACKAGE}")
    smoke.sql("update habit set reminderMinutes=780, extraReminders='1020,1200' where id=1")
    open_today()
    reminder_set_for("2026-09-23 13:00")
    d.home()
    clock(START.replace(hour=12, minute=59, second=57))
    until(f"no reminder at 1 PM: {notifications()}", lambda: any(n.startswith("Read |") for n in notifications()), 12)
    reminder_set_for("2026-09-23 17:00")
    smoke.press_action(1, "ALARM_DISMISS")
    assert not notifications(), "Dismiss left the reminder"
    clock(START.replace(hour=16, minute=59, second=57))
    until("no second reminder at 5 PM", lambda: notifications(), 12)
    smoke.press_action(1, "REMINDER_DONE")
    is_logged(1, "DONE|20")
    until("Done left the reminder", lambda: not notifications())
    clock(START.replace(hour=19, minute=59, second=57))
    time.sleep(8)
    assert not notifications(), f"reminded at 8 PM although it is done: {notifications()}"
    reminder_set_for("2026-09-24 13:00")


@journey
def reminder_chips_add_change_remove():
    app_with([dict(READ, reminderMinutes=480, extraReminders="780,1080")])

    def chips():
        return [n.label.replace("\u202f", " ").replace("Remove ", "") for n in d.dump() if n.label.startswith("Remove ")]

    link("habit/1")
    d.tap("Edit habit")
    assert d.scroll_to("Add time"), "no Add time"
    assert chips() == ["8:00 AM", "1:00 PM", "6:00 PM"], chips()
    # The same time twice is one time.
    def chip(time_, action):
        n = next(n for n in d.dump() if n.label.replace("\u202f", " ").startswith(action) and time_ in n.label.replace("\u202f", " "))
        d.tap_xy(*n.center)
    # Up to five, then Add time leaves.
    d.tap("Add time")
    d.tap("Set reminder")
    d.tap("Add time")
    d.tap("Set reminder")
    assert len(chips()) == 5, chips()
    gone("Add time", timeout=1)
    # Taking the first away makes the next one the main time.
    chip("8:00 AM", "Remove ")
    assert chips()[0] == "1:00 PM", chips()
    sees("Add time")
    while len(chips()) > 1:
        chip(chips()[-1], "Remove ")
    chip("1:00 PM", "Remove ")
    # Without a time there is no reminder.
    sees("Off · tap to set a time")
    gone("Add time", timeout=1)
    d.tap("Save")
    until("still has a reminder", lambda: smoke.sql("select coalesce(reminderMinutes,'none')||'/'||extraReminders from habit") == "none/")
    reminder_set_for()


@journey
def the_time_wheel_never_closes_its_sheet():
    app_with([dict(READ, reminderMinutes=780)])
    link("habit/1")
    d.tap("Edit habit")
    tap_in_view("1:00", contains=True)
    sees("Reminder", "Set reminder")
    hour = d.find("Hour")
    assert hour, "no Hour column"
    x, (top, bottom) = hour.center[0], (hour.bounds[1], hour.bounds[3])
    for ms in (60, 120, 300, 700):
        for _ in range(3):  # down, down, down, far past the first row
            d.shell(f"input swipe {x} {top + 40} {x} {bottom - 20} {ms}")
        sees("Set reminder", timeout=2)
    d.shell(f"input swipe {x} {top + 20} {x} {bottom + 500} 100")  # on past the wheel's edge
    sees("Set reminder", timeout=2)
    # On purpose it does close: the title pulled down.
    title = [n for n in d.dump() if n.label == "Reminder"][-1]
    _, h = d.screen_size()
    d.swipe(title.center[0], title.center[1], title.center[0], h - 50, 300)
    gone("Set reminder")
    assert column("reminderMinutes") == "780", "closing the sheet changed the time"


@journey
def timer_keeps_time_with_the_app_closed():
    app_with([WORKOUT, dict(READ, name="Study", unit="min", target=30)])
    d.long_press("Workout")
    d.tap("Timer")
    sees("Stop")
    d.back()
    sees("Stop the timer for Workout")
    until("no timer notification", lambda: any(n.startswith("Workout | of 45 min") for n in notifications()))
    process_dies()
    # Stopping rounds to the nearest minute: the way to Stop must end before 12:30.
    clock(now() + datetime.timedelta(minutes=11, seconds=45))
    open_today()
    sees("Timer · 12:", contains=True)
    until("the notification isn't back", lambda: any("Workout" in n for n in notifications()))
    d.tap("Stop the timer for Workout")
    is_logged(1, "PARTIAL|12")
    undo("Workout · 12 of 45 min") if d.exists("Workout · 12 of 45 min", timeout=3) else tap_last("Undo")
    is_logged(1, "")
    until("its notification stays", lambda: not notifications())


@journey
def timer_moves_on_to_another_habit():
    app_with([WORKOUT, dict(READ, name="Study", unit="min", target=30)])
    d.long_press("Workout")
    d.tap("Timer")
    d.back()
    clock(now() + datetime.timedelta(minutes=5))
    d.long_press("Study")
    d.tap("Timer")
    d.back()
    is_logged(1, "PARTIAL|5")  # one timer at a time: the first one's minutes are kept
    sees("Stop the timer for Study")
    gone("Stop the timer for Workout", timeout=1)
    # The other habit's sheet saves without touching this timer.
    d.long_press("Workout")
    d.tap("Save")
    sees("Stop the timer for Study")
    # Done by hand while it runs: that log stands and the timer is over.
    swipe_card("Study")
    is_logged(2, "DONE|30")
    gone("Stop the timer for Study")
    until("its notification stays", lambda: not notifications())


@journey
def timer_past_its_goal_and_from_the_notification():
    app_with([WORKOUT], [(1, 0, "PARTIAL", 40)])
    d.long_press("Workout")
    d.tap("Timer")  # carries on from 40
    clock(now() + datetime.timedelta(minutes=10))
    sees("goal reached", contains=True)
    d.back()
    d.home()
    smoke.press_action(1, "STOP_TIMER")
    is_logged(1, "DONE|45")  # no more than the goal
    until("Stop left the notification", lambda: not notifications())
    open_today()
    tap_last("Undo")
    is_logged(1, "PARTIAL|40")


@journey
def timer_stops_at_midnight():
    app_with([WORKOUT])
    clock(START.replace(hour=23, minute=40))
    d.long_press("Workout")
    d.tap("Timer")
    d.back()
    process_dies()
    started = day()
    clock((START + datetime.timedelta(days=1)).replace(hour=8))
    open_today()
    until("not saved to the day it started", lambda: smoke.entry(1, started).startswith("PARTIAL|"))
    amount = float(smoke.entry(1, started).split("|")[1])
    assert 19 <= amount <= 20, f"{amount} min logged for 23:40 to midnight"
    assert smoke.entry(1) == "", "midnight's timer logged the new day"
    gone("Stop the timer for Workout", timeout=2)


@journey
def timer_only_for_minutes_or_hours_and_today():
    app_with([READ, dict(WORKOUT, unit="h", target=2, step=0.25)])
    d.long_press("Read")
    sees("Save")
    gone("Timer", timeout=1)
    d.back()
    d.long_press("Workout")
    d.tap("Timer")
    clock(now() + datetime.timedelta(minutes=90))
    d.tap("Stop")
    sees("1.5 / 2")
    d.tap("Resume")
    clock(now() + datetime.timedelta(minutes=6))
    d.tap("Save")  # saving stops it too
    is_logged(2, "PARTIAL|1.6")
    link("habits")
    d.tap_xy(*next(n for n in d.dump() if n.label.startswith("Workout") and "Tuesday" in n.label).center)
    sees("Save")
    gone("Timer", timeout=1)


@journey
def a_very_short_timer_logs_nothing():
    app_with([WORKOUT])
    d.long_press("Workout")
    d.tap("Timer")
    d.back()
    d.tap("Stop the timer for Workout")
    time.sleep(1)
    assert smoke.entry(1) == "", "a few seconds were logged"
    sees("45 min")


@journey
def days_before_the_start():
    ms = int(d.shell("date +%s").strip()) * 1000
    app_with([dict(READ, createdAt=ms - 2 * 86_400_000), WAKE])
    start = column("createdAt")
    link("habits")
    d.tap("Previous week")
    sees("Tap a day before the start to log it", "Since 21 Sep")
    mark = next(n for n in d.dump() if n.label.startswith("Read") and "Friday" in n.label)
    assert "before the start" in mark.label, mark.label
    d.tap_xy(*mark.center)
    sees("Friday, 18 Sep · goal 20 pages")
    d.tap("Done")
    d.tap("Save")
    undo("Read marked done · Fri 18 Sep")
    until("Undo left the earlier start", lambda: column("createdAt") == start)
    is_logged(1, "", ago=5)
    d.tap_xy(*mark.center)
    d.tap("Done")
    d.tap("Save")
    is_logged(1, "DONE|20", ago=5)
    until("the start didn't move back", lambda: int(column("createdAt")) < int(start))
    # The days between are skips now that the habit is older.
    sees("Since 18 Sep")
    # The calendar on its page does the same for a day in the month.
    link("habit/1")
    day_ = next((n for n in d.dump() if "14" in n.label and "Sep" in n.label), None)
    if day_:
        d.tap_xy(*day_.center)
        sees("Monday, 14 Sep · goal 20 pages")
        d.tap("Cancel")


@journey
def journal_asks_about_one_habit():
    app_with([WAKE, READ], [(1, 0, "DONE", 1)])
    link("journal")
    sees("Today", "How did today go?", "1 marked, no note yet", "Write")
    d.tap("Write")
    sees("New note", "Wake up at 7")
    d.tap("How did it go?")
    d.type_text("Slept well")
    d.back()
    d.tap("Save")
    until("the note isn't about today", lambda: smoke.sql("select habitId||'|'||date||'|'||text from note") == f"1|{day()}|Slept well")
    gone("How did today go?")
    sees("1 note")
    sees("Slept well", contains=True)
    # Logged later: it asks again, about that one only.
    link("today")
    swipe_card("Read", right=False)
    link("journal")
    sees("How did today go?", "1 marked, no note yet")
    # Without its log there is nothing to ask about.
    link("today")
    swipe_card("Read")
    is_logged(2, "")
    link("journal")
    gone("How did today go?")


@journey
def journal_asks_about_several_and_not_today():
    app_with([WAKE, READ, COFFEE, dict(SWIM, archived=1)], [(1, 0, "SKIP", 0), (2, 0, "PARTIAL", 5), (3, 0, "DONE", 1), (4, 0, "DONE", 1)], [(2, 2, "Good chapter")])
    link("journal")
    # A limit isn't over until the day is, and an archived habit isn't asked about.
    sees("How did today go?", "2 marked, no note yet")
    d.tap("Write")
    sees("Write about", "Marked today, no note yet", "Wake up at 7", "Skipped", "5 / 20 pages", "Not today")
    d.back()
    sees("How did today go?")
    d.tap("Write")
    tap_last("Read")
    sees("New note", "What stopped you from finishing?")
    d.tap("Close")
    link("journal")
    # Not while a filter is on: the list is about something else then.
    d.tap("Filter by habit")
    tap_last("Read")
    d.tap("Show notes for 1 habit")
    gone("How did today go?")
    sees("Good chapter", contains=True)
    d.tap("Remove habit filter") if d.exists("Remove habit filter", timeout=1) else reopen()
    link("journal")
    d.tap("Write")
    d.tap("Not today")
    gone("How did today go?")
    reopen()
    link("journal")
    gone("How did today go?", timeout=2)
    next_day()
    swipe_card("Read")
    link("journal")
    sees("How did today go?", "1 marked, no note yet")


@journey
def sharing_a_streak():
    app_with([dict(READ, name="Read"), dict(WAKE, name="A very long habit name that keeps going on and on for a while"), dict(SWIM, timesPerWeek=1)],
             [(1, a, "DONE", 20) for a in range(1, 13)] + [(3, 9, "DONE", 1)])
    sizes = []
    for i, name in ((1, "Read"), (2, "A very long habit name that keeps going on and on for a while"), (3, "Swim")):
        link(f"habit/{i}")
        d.shell(f"rm -f {DATA}/cache/share/asusual-streak.png")
        d.tap(f"Share {name}")
        until(f"no picture for {name}", lambda: d.shell(f"ls {DATA}/cache/share").strip() == "asusual-streak.png")
        until("Android's share sheet didn't open", lambda: "ChooserActivity" in smoke.top_activity() or "ResolverActivity" in smoke.top_activity() or "intentresolver" in smoke.top_activity())
        head = d.shell(f"od -An -tu1 -j16 -N8 {DATA}/cache/share/asusual-streak.png").split()
        width, height = (int.from_bytes(bytes(map(int, head[k:k + 4])), "big") for k in (0, 4))
        assert (width, height) == (1080, 1350), f"the picture is {width} x {height}"
        sizes.append(int(d.shell(f"stat -c %s {DATA}/cache/share/asusual-streak.png")))
        d.back()
        until("Back from sharing left the habit's page", lambda: d.PACKAGE in smoke.top_activity())
    assert min(sizes) > 10_000, f"an empty picture: {sizes}"


@journey
def health_connect_asks_first():
    app_with([dict(READ, name="Walk", unit="steps", target=8000)])
    d.shell(f"pm revoke {d.PACKAGE} android.permission.health.READ_STEPS; pm clear-permission-flags {d.PACKAGE} android.permission.health.READ_STEPS user-set user-fixed")
    link("habit/1")
    d.tap("Edit habit")
    tap_in_view("Fill in from Health Connect")
    sees("Steps", "Sleep", "Exercise", "Off", "Asusual only reads what you pick here.")
    d.tap("Off")
    tap_last("Done")
    sees("Off")
    d.tap("Fill in from Health Connect")
    d.tap("Steps")
    tap_last("Done")
    until("Android wasn't asked", lambda: "health" in smoke.top_activity().lower() or "permission" in smoke.top_activity().lower())
    d.back()
    d.open_app()
    sees("Allow steps in Health Connect")
    d.tap("Save")
    until("the source isn't kept", lambda: column("healthSource") == "STEPS")
    # Not allowed: the habit still works by hand.
    d.open_app()
    link("today")
    sees("8,000 steps")
    swipe_card("Walk")
    is_logged(1, "DONE|8000")
    d.shell(f"pm grant {d.PACKAGE} android.permission.health.READ_STEPS")
    reopen()
    is_logged(1, "DONE|8000")  # logged by hand: it stays
    link("habit/1")
    d.tap("Edit habit")
    tap_in_view("Fill in from Health Connect")
    d.back()
    sees("Steps · reads only", "What you log by hand always wins.")


@journey
def health_connect_line_and_a_log_by_hand():
    app_with([dict(READ, name="Walk", unit="steps", target=8000, step=500, healthSource="STEPS")], [(1, 0, "PARTIAL", 5240, 1)])
    d.shell(f"pm grant {d.PACKAGE} android.permission.health.READ_STEPS")
    reopen()
    sees("5,240 / 8,000 steps", "From Health Connect")
    d.long_press("Walk")
    d.tap("More")
    d.tap("Save")
    until("a log by hand still says Health Connect", lambda: smoke.sql("select status||fromHealth from entry") == "PARTIAL0")
    gone("From Health Connect")
    tap_last("Undo")
    until("Undo lost Health Connect's log", lambda: smoke.sql("select fromHealth||'|'||amount from entry") == "1|5240.0")


def put_file(name, text):
    path = os.path.join(os.environ.get("TMPDIR", "/tmp"), f"{os.getpid()}-{name}")
    with open(path, "w") as f:
        f.write(text)
    d.adb("push", path, f"{DOWNLOADS}/{name}")
    os.remove(path)
    d.shell(f"content call --method scan_file --uri content://media --arg {DOWNLOADS}/{name}")
    time.sleep(1)


def pick_file(name):
    """Import from file, through Android's own file picker."""
    tap_in_view("Import from file")
    if not d.exists(name, timeout=4):
        d.tap("Show roots")
        d.tap("Downloads")
    d.tap(name, timeout=8)
    time.sleep(1)


def backups():
    d.nav("More")
    d.scroll_to_top(2)
    d.tap("Backups", contains=True)
    sees("Backup & restore")


@journey
def import_a_csv_change_your_mind_and_again():
    app_with([READ], [(1, 1, "SKIP", 0)], [(1, 1, "Too tired")])
    put_file("asusual-old.csv", "date,habit,status,note\n2026-09-20,Read,done,\n2026-09-22,Read,done,from the file\n2026-09-21,Run,done,Easy\n2026-09-22,Run,skip,\nyesterday,Run,done,\n")
    before = column("createdAt")
    backups()
    pick_file("asusual-old.csv")
    sees("Add 1 habit and 3 days?", "From asusual-old.csv", "1 row couldn’t be read", "Cancel", "Add", contains=True)
    turn(True)  # the question stays when the phone is turned
    sees("Add 1 habit and 3 days?")
    turn(False)
    d.tap("Cancel")
    assert smoke.sql("select count(*) from habit") == "1", "Cancel added habits"
    pick_file("asusual-old.csv")
    d.tap("Add")
    undo("Added 1 habit and 3 days")
    until("Undo left something", lambda: smoke.sql("select (select count(*) from habit)||(select count(*) from entry)||(select count(*) from note)") == "111")
    assert column("createdAt") == before, "Undo left another start"
    pick_file("asusual-old.csv")
    d.tap("Add")
    until("nothing added", lambda: smoke.sql("select count(*) from habit") == "2")
    # The day already logged, and its note, are as they were.
    is_logged(1, "SKIP|0", ago=1)
    assert smoke.sql(f"select group_concat(text) from note where habitId=1") == "Too tired"
    # The same file once more: nothing in it is new.
    time.sleep(1)
    pick_file("asusual-old.csv")
    sees("Everything in this file is already here")
    until("the same file was added twice", lambda: smoke.sql("select (select count(*) from habit)||(select count(*) from entry)") == "24")
    link("today")
    sees("Read", "Run")


@journey
def import_a_file_that_is_no_use():
    app_with([READ], [(1, 1, "DONE", 20)])
    put_file("asusual-notes.csv", "hello,there\n1,2\n")
    put_file("asusual-broken.json", '{"app":"sprout","format":')
    put_file("asusual-other.json", '{"app":"something else"}')
    backups()
    pick_file("asusual-notes.csv")
    sees("Couldn’t read this file", "Copy instructions", "OK")
    d.tap("OK")
    gone("Couldn’t read this file")
    # Cut off in the middle, or another app's: the app says it isn't its own.
    for name in ("asusual-broken.json", "asusual-other.json"):
        pick_file(name)
        sees("This isn't an Asusual backup file.")
        gone("Replace", timeout=2)
        assert d.PACKAGE in smoke.top_activity(), f"{name} closed Asusual"
        assert smoke.sql("select count(*) from entry") == "1", f"{name} changed the data"
        sees("Backup & restore")
    tap_in_view("Copy instructions for AI")
    sees("Copied. What you paste goes to that AI’s company.")


@journey
def json_backup_keeps_everything_new():
    t = day()
    app_with([dict(SWIM, timesPerWeek=3, pauses=f"{t}-{t + 7}"), dict(READ, reminderMinutes=480, extraReminders="780,1080"), COFFEE,
              dict(WORKOUT, healthSource="EXERCISE")], [(2, 0, "DONE", 20), (4, 1, "PARTIAL", 30, 1)], [(2, 0, "Chapter 4")])
    want = lambda: smoke.sql("select name,timesPerWeek,pauses,reminderMinutes,extraReminders,atMost,healthSource from habit order by sortOrder")  # noqa: E731
    before, entries = want(), smoke.sql("select habitId,date,status,amount,fromHealth from entry order by habitId")
    backups()
    tap_in_view("Export to file")
    d.tap("JSON", contains=True, timeout=4)
    d.tap("SAVE", timeout=8) if d.exists("SAVE", timeout=5) else d.tap("Save")
    until("no backup file", lambda: ".json" in d.shell(f"ls {DOWNLOADS} | grep asusual-backup"))
    name = d.shell(f"ls {DOWNLOADS} | grep asusual-backup").split()[0]
    data = json.loads(d.shell(f"cat {DOWNLOADS}/{name}"))
    assert set(data["settings"]["features"]) == {"groups", "notePrompt", "limits", "timer", "alarms", "healthConnect"}, "the backup has no features"
    assert len(data["habits"]) == 4 and len(data["entries"]) == 2 and len(data["notes"]) == 1, "the backup isn't complete"
    d.shell(f"am force-stop {d.PACKAGE}")
    smoke.sql("delete from habit; delete from entry; delete from note")
    open_today()
    sees("Add habit")
    backups()
    pick_file(name)
    sees("Replace")
    turn(True)
    turn(False)
    d.tap("Replace")
    until("not everything came back", lambda: want() == before)
    assert smoke.sql("select habitId,date,status,amount,fromHealth from entry order by habitId") == entries or smoke.sql("select count(*) from entry") == "2"
    tap_last("Undo")
    until("Undo didn't put the empty app back", lambda: smoke.sql("select count(*) from habit") == "0")


SHEET_HABITS = ([dict(READ, reminderMinutes=780), WAKE, dict(WORKOUT, timesPerWeek=3), COFFEE], [(1, 0, "DONE", 20), (2, 0, "DONE", 1)])


def walk_the_new_sheets(tag):
    """With SHEET_HABITS: every new sheet opens, its main button is on screen or can be scrolled to, and Back closes it."""
    for path, opener, button in (("habit/1", "pause", "pause"), ("habit/4", "count", "action_done"), ("habit/1", "reminder", "set_reminder")):
        link(path)
        d.tap(text("edit_habit"))
        if opener == "pause":
            tap_in_view(text("pause"))
        elif opener == "count":
            tap_in_view(f"{text('count_it_as')}, {text('limit')}")
        else:
            tap_in_view("1:00", contains=True)
        n = d.find(text(button), timeout=4)
        if n is None:
            d.scroll_to(text(button))
            n = d.find(text(button), timeout=1)
        assert n, f"{tag}: no {text(button)} on the {opener} sheet"
        d.back()
        assert d.exists(text("edit_habit")), f"{tag}: Back from the {opener} sheet didn't come back to the editor"
        d.back()
        assert d.PACKAGE in smoke.top_activity(), f"{tag}: Back from the {opener} sheet left Asusual"
    link("journal")
    d.tap(text("journal_prompt_write"))
    assert d.exists(text("journal_not_today")), f"{tag}: no Not today"
    d.back()


@journey
def new_sheets_dark_large_and_in_hindi():
    global LANGUAGE
    app_with(*SHEET_HABITS)
    d.shell("cmd uimode night yes")
    time.sleep(2)
    walk_the_new_sheets("dark")
    d.shell("cmd uimode night no; settings put system font_scale 1.5")
    time.sleep(2)
    walk_the_new_sheets("large text")
    d.shell(f"settings put system font_scale 1.0; cmd locale set-app-locales {d.PACKAGE} --locales hi")
    time.sleep(2)
    LANGUAGE = "-hi"
    try:
        walk_the_new_sheets("Hindi")
    finally:
        LANGUAGE = ""


@journey
def new_sheets_turned():
    app_with(*SHEET_HABITS)
    turn(True)
    try:
        walk_the_new_sheets("turned")
    finally:
        # While the app is open and read: uiautomator puts back the rotation it saw last, in the next journey too.
        turn(False)
        d.dump()


LANGUAGE = ""


def text(name):
    """A text of the app in the language of the moment, from its strings.xml."""
    with open(os.path.join(smoke.ROOT, f"app/src/main/res/values{LANGUAGE}/strings.xml")) as f:
        m = re.search(rf'<string name="{name}"[^>]*>(.*?)</string>', f.read(), re.S)
    return m.group(1).replace("\\'", "'")


@journey
def back_closes_one_thing_at_a_time():
    app_with([dict(READ, reminderMinutes=780), dict(COFFEE)], [(1, 0, "DONE", 20)])
    for path, steps in (
        ("habit/1", ("Edit habit", "Pause")), ("habit/2", ("Edit habit", "Count it as, Limit")),
        ("habit/1", ("Edit habit", "Fill in from Health Connect")),
    ):
        link(path)
        for s in steps:
            tap_in_view(s)
        d.back()
        sees("Edit habit", "Close")
        d.back()
        sees("best streak")
        d.back()
        sees("Today")
    d.long_press("Coffee")
    sees("Save")
    d.back()
    gone("Save")
    link("journal")
    d.back()
    sees("of today")


@journey
def accents_and_the_wallpapers_colours():
    app_with([READ])
    d.nav("More")
    for name in ("Teal", "Blue", "Purple", "Rose", "Rust", "Green"):
        assert d.scroll_to(name), f"no {name} accent"
    d.tap("Rust")
    d.nav("Today")
    d.nav("More")
    d.scroll_to("Rust")
    x, y = d.find("Rust").center
    assert any((n.selected or n.checked) and n.bounds[0] <= x <= n.bounds[2] and n.bounds[1] <= y <= n.bounds[3] for n in d.dump()), "Rust isn't the picked one"
    # The switch to the wallpaper's colours takes the swatches away, and back.
    d.scroll_to_top(1)
    tap_in_view("Dynamic color")
    gone("Rust")
    tap_in_view("Dynamic color")
    sees("Rust")


@journey
def how_to_use_and_connected_apps():
    app_with([dict(READ, name="Walk", unit="steps", target=8000, healthSource="STEPS")])
    d.shell(f"pm grant {d.PACKAGE} android.permission.health.READ_STEPS")
    d.nav("More")
    tap_in_view("How to use Asusual")
    sees("How to use", "On Today", "Swipe right", "Swipe left", "Tap the circle", "Press and hold")
    for tip in ("Fix a past day", "Take a break", "More than one reminder", "Back up"):
        assert d.scroll_to(tip), f"How to use says nothing about: {tip}"
    d.back()
    tap_in_view("About Asusual")
    assert d.scroll_to("Connected apps"), "no Connected apps on About"
    sees("Google Drive", "Not connected", "Health Connect", "Reads steps for 1 habit")
    d.tap("Google Drive")
    sees("Backup & restore")
    d.back()
    sees("About")
    d.shell(f"pm revoke {d.PACKAGE} android.permission.health.READ_STEPS")
    reopen()


@journey
def links_open_what_they_name():
    app_with([READ, dict(SWIM, archived=1)])
    for path, there in (("today", "of today"), ("habits", "Overall"), ("journal", "No notes yet"), ("insights", "Not enough to show yet"),
                        ("more", "Appearance"), ("habit/new", "New habit"), ("note/new", "New note"), ("habit/1", "best streak"), ("habit/2", "Swim")):
        link(path)
        sees(there)
        if path.endswith("new"):
            d.tap("Close")
    link("today")
    for path in ("habit/99", "habit/x", "nowhere", "habit/-1"):
        link(path)
        sees("of today")
    # The names Asusual had before still work.
    for old in ("weft", "sprout"):
        d.shell(f"am start -W -a android.intent.action.VIEW -d {old}://habits {d.PACKAGE}")
        sees("Overall")
        link("today")


@journey
def an_alarm_leaves_a_paused_or_finished_habit_alone():
    app_with([dict(WAKE, reminderType="ALARM", reminderMinutes=390, pauses=f"{day()}-"), dict(SWIM, reminderType="ALARM", reminderMinutes=390, timesPerWeek=1)], [(2, 1, "DONE", 1)])
    for habit, why in ((1, "is paused"), (2, "is done for the week")):
        smoke.fire(habit)
        assert not smoke.ringing() and not smoke.sound_playing(), f"rang although the habit {why}"
    d.shell(f"am force-stop {d.PACKAGE}")
    smoke.sql("update habit set pauses='' where id=1")
    open_today()
    smoke.fire(1)
    assert smoke.ringing(), "no alarm once the pause is over"
    smoke.press_action(1, "ALARM_DISMISS")


@journey
def insights_counts_weeks_free_days_and_limits():
    app_with([dict(SWIM, timesPerWeek=2), READ, COFFEE],
             [(1, a, "DONE", 1) for a in (1, 2, 3, 4, 5, 11, 12)] + [(2, a, "DONE", 20) for a in range(1, 8)] + [(3, 1, "PARTIAL", 4)])
    link("insights")
    sees("This week", "average")
    assert d.scroll_to("Habit breakdown")
    tap_in_view("Streak")
    d.scroll_to("Swim")
    sees("Best 3 weeks")
    d.tap("Swim")
    sees("2 of 2", "3 weeks", "best streak")
    link("habits")
    d.tap("Previous week")
    sees("2 of 2 days · 1 extra")


# MAIN
def main(words):
    skip = [w for w in os.environ.get("SMOKE_SKIP", "").split(",") if w]
    picked = [j for j in JOURNEYS if (not words or any(w in j.__name__ for w in words)) and not any(w in j.__name__ for w in skip)]
    assert "Success" in d.adb("install", "-r", smoke.APK), f"couldn't install {smoke.APK}"
    failed = skipped = 0
    try:
        for j in picked:
            began = time.time()
            try:
                j()
                print(f"PASS  {j.__name__} ({time.time() - began:.0f} s)")
            except smoke.Skip as e:
                skipped += 1
                print(f"SKIP  {j.__name__}: {e}")
            except Exception as e:  # noqa: BLE001 - report and go on with the next
                failed += 1
                where = e.__traceback__
                while where.tb_next and where.tb_next.tb_frame.f_code.co_filename == __file__ and where.tb_next.tb_frame.f_code.co_name not in ("sees", "gone", "until", "undo", "is_logged", "tap_in_view"):
                    where = where.tb_next
                print(f"FAIL  {j.__name__} (line {where.tb_lineno}): {e}")
                if os.environ.get("FAIL_SHOTS"):
                    with open(os.path.join(os.environ["FAIL_SHOTS"], j.__name__ + ".png"), "wb") as f:
                        f.write(d.subprocess.run([d.ADB, "exec-out", "screencap", "-p"], capture_output=True).stdout)
    finally:
        put_back()
    print(f"\n{len(picked) - failed - skipped}/{len(picked)} passed, {skipped} skipped")
    return failed


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
