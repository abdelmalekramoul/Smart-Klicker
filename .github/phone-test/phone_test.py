#!/usr/bin/env python3
# Copyright (C) 2026 Smart Klicker contributors
#
# This program is free software: you can redistribute it and/or modify
# it under the terms of the GNU General Public License as published by
# the Free Software Foundation, either version 3 of the License, or
# (at your option) any later version.
#
# This program is distributed in the hope that it will be useful,
# but WITHOUT ANY WARRANTY; without even the implied warranty of
# MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
# GNU General Public License for more details.
#
# You should have received a copy of the GNU General Public License
# along with this program.  If not, see <http://www.gnu.org/licenses/>.
"""Records touches with Smart Klicker on a virtual phone, plays the recording, and compares both with the real touches.

The touches are written to the touch screen device of the phone: Android handles them exactly as the ones of a finger,
unlike the ones of the `adb shell input` command. Android writes the time and the position of each of them, those are
the real values. The touch logger, a test application displayed below the overlays of Smart Klicker, writes what an
application receives while recording and while playing.

Usage: phone_test.py <smart_klicker.apk> <tools folder> <output folder>, with a single phone connected to adb. The tools
are built by build_tools.sh.
"""
import base64
import io
import re
import sqlite3
import subprocess
import sys
import time
import traceback
import xml.etree.ElementTree as ElementTree
from dataclasses import dataclass, field
from pathlib import Path

APP = "com.smartklicker.app"
SERVICE = f"{APP}/{APP}.SmartKlickerService"
LOGGER = "com.smartklicker.touchlogger"
PHONE_FOLDER = "/data/local/tmp/touches"

MENU_BUTTON_DP = 48
MAIN_MENU_BUTTONS = ["play", "stop", "record", "show", "config", "move"]

# Same values as in Smart Klicker
TAP_MAX_MS = 200
PERFORMED_TAP_MS = 40
UNKNOWN_TAP_MS = 50
SYSTEM_GESTURE_MS = 250
RECORD_TOLERANCE_DP = 3

TIME_TOLERANCE_MS = 8
# Android moves the fingers of a performed gesture once per frame, and can start them one frame late
REPLAY_TIME_TOLERANCE_MS = TIME_TOLERANCE_MS + 16
START_TOLERANCE_MS = 60
# With few processors, a virtual phone sometimes stops for a moment: the touch it was performing is late
STALL_TOLERANCE_MS = 400
STALLS_MAX_COUNT = 2


# --- Touches ---

@dataclass
class Finger:
    """The positions of a finger from its press to its release, as (time in ms, x, y)."""
    positions: list = field(default_factory=list)

    @property
    def start(self):
        return self.positions[0][0]

    @property
    def end(self):
        return self.positions[-1][0]

    def add(self, time_ms, x, y, still_after_ms):
        """Nothing is reported while a finger is still: after a silence, it has only left its position just before."""
        if self.positions and time_ms - self.end > still_after_ms:
            self.positions.append((time_ms - 8, *self.positions[-1][1:]))
        self.positions.append((time_ms, x, y))

    def at(self, time_ms):
        previous = self.positions[0]
        for position in self.positions[1:]:
            if position[0] > time_ms > previous[0]:
                progress = (time_ms - previous[0]) / (position[0] - previous[0])
                return tuple(previous[i] + (position[i] - previous[i]) * progress for i in (1, 2))
            if position[0] <= time_ms:
                previous = position
        return previous[1:]

    def distance_to(self, other, time_tolerance):
        """
        Maximum distance with another finger, both starting at the same time. A virtual phone sometimes stops for a
        moment, then sends several positions at once: only the last one counts, and the other finger can be there a few
        milliseconds sooner or later.
        """
        shifts = range(-time_tolerance, time_tolerance + 1)
        next_times = [time_ms for time_ms, _, _ in self.positions[1:]] + [float("inf")]
        return max(
            min(distance(position, other.at(time_ms - self.start + other.start + shift)) for shift in shifts)
            for (time_ms, *position), next_ms in zip(self.positions, next_times) if next_ms - time_ms > 3
        )

    def distance_to_path(self, other):
        """Maximum distance with the path of another finger, at any time."""
        def distance_to_segment(position, start, end):
            dx, dy = end[0] - start[0], end[1] - start[1]
            length2 = dx * dx + dy * dy
            progress = ((position[0] - start[0]) * dx + (position[1] - start[1]) * dy) / length2 if length2 else 0
            progress = min(max(progress, 0), 1)
            return distance(position, (start[0] + dx * progress, start[1] + dy * progress))

        return max(
            min(distance_to_segment(position[1:], start[1:], end[1:])
                for start, end in zip(other.positions, other.positions[1:]))
            for position in self.positions
        )

    def length(self):
        return max(distance(self.positions[0][1:], position[1:]) for position in self.positions)


@dataclass
class Touch:
    """Everything between the press of a first finger and the release of the last one."""
    fingers: list
    is_back: bool = False

    @property
    def start(self):
        return min(finger.start for finger in self.fingers)

    @property
    def end(self):
        return max(finger.end for finger in self.fingers)

    @property
    def duration(self):
        return self.end - self.start

    def is_click(self, slop):
        return len(self.fingers) == 1 and self.fingers[0].length() <= slop

    def describe(self):
        return f"{len(self.fingers)} finger(s), {self.duration:.0f} ms, " \
               f"from {tuple(round(v) for v in self.fingers[0].positions[0][1:])} " \
               f"to {tuple(round(v) for v in self.fingers[0].positions[-1][1:])}"

    def describe_positions(self):
        return " / ".join(
            " ".join(f"{t - self.start:.0f}:{x:.0f},{y:.0f}" for t, x, y in finger.positions) for finger in self.fingers)


def distance(a, b):
    return ((a[0] - b[0]) ** 2 + (a[1] - b[1]) ** 2) ** 0.5


def read_real_touches(getevent_log, scale_x, scale_y):
    """The touches from the output of `getevent -lt`."""
    touches, fingers, slots, active = [], [], {}, {}
    slot = 0
    changed, pressed, released = set(), set(), set()
    for match in re.finditer(r"\[\s*(\d+\.\d+)\]\s+(EV_\w+)\s+(\w+)\s+(\w+)", getevent_log):
        time_ms, kind, code, value = float(match[1]) * 1000, match[2], match[3], match[4]
        if kind == "EV_ABS":
            value = int(value, 16)
            if code == "ABS_MT_SLOT":
                slot = value
            elif code == "ABS_MT_TRACKING_ID":
                (released if value == 0xFFFFFFFF else pressed).add(slot)
            elif code in ("ABS_MT_POSITION_X", "ABS_MT_POSITION_Y"):
                slots.setdefault(slot, {})[code[-1]] = value * (scale_x if code[-1] == "X" else scale_y)
                changed.add(slot)
        elif code == "SYN_REPORT":
            for s in pressed:
                active[s] = Finger()
                fingers.append(active[s])
            for s in (changed | pressed | released) & set(active):
                active[s].add(time_ms, slots[s]["X"], slots[s]["Y"], still_after_ms=50)
            for s in released:
                active.pop(s, None)
            changed, pressed, released = set(), set(), set()
            if fingers and not active:
                touches.append(Touch(fingers))
                fingers = []
    return touches


def read_logged_touches(log):
    """The touches received by the touch logger, and the number of back gestures."""
    touches, fingers, active, back_count = [], [], {}, 0
    for line in log.splitlines():
        action, time_ms, *pointers = line.split()
        time_ms = float(time_ms)
        if action == "BACK":
            back_count += 1
            continue
        positions = {p.split(",")[0]: tuple(float(v) for v in p.split(",")[1:]) for p in pointers}
        if action in ("DOWN", "CANCEL"):
            fingers, active = [], {}
        if action == "DOWN" or action.startswith("POINTER_DOWN"):
            pointer = next(iter(positions)) if action == "DOWN" else action.split(":")[1]
            active[pointer] = Finger()
            fingers.append(active[pointer])
        for pointer, finger in active.items():
            # A performed gesture moves on each frame
            finger.add(time_ms, *positions[pointer], still_after_ms=24)
        if action.startswith("POINTER_UP"):
            active.pop(action.split(":")[1], None)
        elif action == "UP":
            touches.append(Touch(fingers))
    return touches, back_count


def read_scenario(database):
    """The touches of the recorded scenario, from its start."""
    connection = sqlite3.connect(database)
    connection.row_factory = sqlite3.Row
    tables = [row["name"] for row in connection.execute("SELECT name FROM sqlite_master WHERE type='table'")]

    def table(*columns):
        for name in tables:
            names = {row["name"] for row in connection.execute(f"PRAGMA table_info('{name}')")}
            if set(columns) <= names:
                return name
        raise AssertionError(f"No table with {columns} in {tables}")

    touches, time_ms = [], 0
    actions = table("dumb_scenario_id", "press_duration")
    finger_table = table("dumb_action_id", "start_time_ms")
    motion_table = table("finger_id", "motion_type")
    for action in connection.execute(f"SELECT * FROM {actions} ORDER BY priority").fetchall():
        print("  ", {key: action[key] for key in action.keys() if action[key] is not None})
        if action["pause_duration"] is not None:
            time_ms += action["pause_duration"]
        elif action["press_duration"] is not None:
            position = (action["x"], action["y"])
            touches.append(Touch([Finger([(time_ms, *position), (time_ms + action["press_duration"], *position)])]))
            time_ms = touches[-1].end
        else:
            fingers = []
            for row in connection.execute(
                    f"SELECT * FROM {finger_table} WHERE dumb_action_id = ? ORDER BY `index`", (action["id"],)).fetchall():
                finger, finger_ms, position = Finger(), time_ms + row["start_time_ms"], None
                for motion in connection.execute(
                        f"SELECT * FROM {motion_table} WHERE finger_id = ? ORDER BY `index`", (row["id"],)):
                    finger_ms += motion["duration_ms"] or 0
                    if motion["x"] is not None:
                        position = (motion["x"], motion["y"])
                    finger.positions.append((finger_ms, *position))
                fingers.append(finger)
            touches.append(Touch(fingers))
            time_ms = touches[-1].end
    return touches


# --- Phone ---

def adb(*arguments, check=True, binary=False, timeout=60):
    result = subprocess.run(["adb", *arguments], capture_output=True, timeout=timeout)
    if check and result.returncode != 0:
        raise AssertionError(f"adb {arguments} failed: {result.stdout.decode()} {result.stderr.decode()}")
    return result.stdout if binary else result.stdout.decode(errors="replace")


def shell(command, **options):
    return adb("shell", command, **options)


def wait_for(description, condition, timeout_s=20):
    deadline = time.monotonic() + timeout_s
    while time.monotonic() < deadline:
        result = condition()
        if result:
            return result
        time.sleep(0.3)
    raise AssertionError(f"Timeout: {description}")


class Phone:

    def __init__(self, output):
        self.output = output
        # The connection can be lost for a moment after the start of the phone
        wait_for("root", lambda: "adbd" in adb("root", check=False), timeout_s=60)
        time.sleep(1)
        adb("wait-for-device")
        self.sdk = int(shell("getprop ro.build.version.sdk"))
        self.width, self.height = map(int, re.findall(r"(\d+)x(\d+)", shell("wm size"))[-1])
        self.density = int(re.findall(r"(\d+)", shell("wm density"))[-1]) / 160
        print(f"Android sdk {self.sdk}, screen {self.width}x{self.height}, density {self.density}")

    def screenshot(self, name):
        data = adb("exec-out", "screencap", "-p", binary=True)
        (self.output / f"{name}.png").write_bytes(data)
        try:
            from PIL import Image
            image = Image.open(io.BytesIO(data)).convert("RGB")
            image.thumbnail((400, 900))
            small = io.BytesIO()
            image.save(small, "JPEG", quality=60)
            print(f"SCREENSHOT {name} {base64.b64encode(small.getvalue()).decode()}")
        except ImportError:
            pass

    # Reading the content of the screen disconnects the accessibility services for a moment: Smart Klicker would close
    # its menu. It must only be used before starting a scenario.
    def nodes(self):
        for _ in range(5):
            shell("uiautomator dump /sdcard/ui.xml", check=False)
            content = shell("cat /sdcard/ui.xml", check=False)
            if "<hierarchy" in content:
                nodes = []
                for node in ElementTree.fromstring(content[content.index("<hierarchy"):]).iter("node"):
                    left, top, right, bottom = map(int, re.findall(r"-?\d+", node.get("bounds")))
                    nodes.append(dict(node.attrib, x=(left + right) // 2, y=(top + bottom) // 2))
                return nodes
            time.sleep(1)
        raise AssertionError("Can't read the content of the screen")

    def find(self, description, condition, timeout_s=60):
        def find_node():
            nodes = self.nodes()
            # The other applications can be too slow for the virtual phone: "... isn't responding"
            wait_button = next((node for node in nodes if node["text"] == "Wait"), None)
            if wait_button:
                self.tap(wait_button["x"], wait_button["y"])
            return next((node for node in nodes if condition(node)), None)

        return wait_for(description, find_node, timeout_s)

    @staticmethod
    def tap(x, y):
        shell(f"input tap {int(x)} {int(y)}")

    def overlays(self):
        """The overlay windows of Smart Klicker currently displayed, as (left, top, right, bottom)."""
        content = shell("dumpsys window windows")
        frames = []
        for block in re.split(r"\n  Window #\d+ ", content)[1:]:
            if f" {APP}" not in block.split("\n")[0] and f"package={APP} " not in block:
                continue
            if not re.search(r"\bty=(ACCESSIBILITY_OVERLAY|2032)\b", block) or "mHasSurface=true" not in block:
                continue
            if "isVisible=false" in block or "mViewVisibility=0x8" in block:
                continue
            frame = re.search(r"\bm?[fF]rame=\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", block)
            if frame:
                frames.append(tuple(map(int, frame.groups())))
        return frames

    def menu(self):
        """The floating menu is the only narrow overlay."""
        return next((f for f in self.overlays() if 0 < f[2] - f[0] < self.width * 0.35 and f[3] - f[1] > 0), None)

    def tap_main_menu(self, button):
        left, top, right, bottom = wait_for("the main menu", self.menu)
        offset = MAIN_MENU_BUTTONS.index(button) - (len(MAIN_MENU_BUTTONS) - 1) / 2
        self.tap((left + right) / 2, (top + bottom) / 2 + offset * MENU_BUTTON_DP * self.density)


class TouchScreen:
    """Writes to the touch screen device of the phone."""

    def __init__(self, phone):
        self.phone = phone
        description = shell("getevent -lp")
        devices = re.split(r"add device \d+: ", description)[1:]
        touch_screens = [d for d in devices if "ABS_MT_POSITION_X" in d]
        # A virtual phone has one touch screen for each display it can have: the first one is not always listed first
        self.description = next((d for d in touch_screens if "multi_touch_1\"" in d), touch_screens[0])
        self.device = self.description.split()[0]
        print("Touch screen:", self.description)
        self.max_x, self.max_y = (
            int(re.search(rf"{code}\s*:.*?max (\d+)", self.description)[1])
            for code in ("ABS_MT_POSITION_X", "ABS_MT_POSITION_Y")
        )
        self.events, self.time_ms, self.tracking_id, self.active = [], 0, 100, set()

    @property
    def scale(self):
        return self.phone.width / (self.max_x + 1), self.phone.height / (self.max_y + 1)

    def write(self, *events):
        self.events += [(round(self.time_ms * 1000), *event) for event in (*events, (0, 0, 0))]
        return self

    def position(self, x, y):
        scale_x, scale_y = self.scale
        return (3, 0x35, round(x / scale_x)), (3, 0x36, round(y / scale_y))

    def down(self, x, y, slot=0):
        self.tracking_id += 1
        events = [(3, 0x2F, slot), (3, 0x39, self.tracking_id), *self.position(x, y)]
        if "ABS_MT_PRESSURE" in self.description:
            events.append((3, 0x3A, 500))
        if "ABS_MT_TOUCH_MAJOR" in self.description:
            events.append((3, 0x30, 5))
        if "BTN_TOUCH" in self.description and not self.active:
            events.append((1, 0x14A, 1))
        self.active.add(slot)
        return self.write(*events)

    def move(self, *positions):
        return self.write(*(e for slot, (x, y) in enumerate(positions) for e in ((3, 0x2F, slot), *self.position(x, y))))

    def up(self, slot=0):
        self.active.discard(slot)
        events = [(3, 0x2F, slot), (3, 0x39, -1)]
        if "BTN_TOUCH" in self.description and not self.active:
            events.append((1, 0x14A, 0))
        return self.write(*events)

    def wait(self, ms):
        self.time_ms += ms
        return self

    def tap(self, x, y, ms=60):
        return self.down(x, y).wait(ms).up()

    def swipe(self, path, ms):
        """A touch screen reports about 120 positions per second."""
        steps = max(round(ms / 8.3), 1)
        for step in range(1, steps + 1):
            self.wait(ms / steps).move(*path(step / steps))
        return self

    def play(self):
        """Runs everything, and returns the real touches."""
        script = self.phone.output / "events.txt"
        script.write_text("".join(f"{' '.join(map(str, event))}\n" for event in self.events))
        adb("push", str(script), f"{PHONE_FOLDER}/events.txt")

        # In a terminal, for each line to be written immediately
        with open(self.phone.output / "real_touches.txt", "wb") as output:
            process = subprocess.Popen(["adb", "shell", "-tt", f"getevent -lt {self.device}"], stdout=output)
            try:
                time.sleep(1)
                shell(f"{PHONE_FOLDER}/touch_player {self.device} {PHONE_FOLDER}/events.txt", timeout=120)
                time.sleep(0.5)
            finally:
                process.terminate()
                process.wait()
        return read_real_touches((self.phone.output / "real_touches.txt").read_text(errors="replace"), *self.scale)


# --- Checks ---

class Checks:

    def __init__(self, phone):
        self.phone = phone
        self.slop = 8 * phone.density + 1
        self.errors = []

    def check(self, condition, message):
        if not condition:
            self.errors.append(message)
            print("  ERROR", message)

    def compare(self, title, expected, actual, starts, duration_tolerance, distance_tolerance,
                is_other_duration=lambda a, b: False, time_tolerance=TIME_TOLERANCE_MS, stalls_max_count=0):
        """
        :param starts: the expected start of each touch from the first one, None to not check them.
        :param is_other_duration: true if a touch rightly has another duration than the expected one.
        :param time_tolerance: a finger can be at each position this number of milliseconds sooner or later.
        :param stalls_max_count: the number of touches which can be late because the virtual phone has stopped.
        """
        print(f"\n{title}")
        self.check(len(expected) == len(actual), f"{title}: {len(expected)} touches expected, but got {len(actual)}")
        previous_start_error, stalls_count = 0, 0
        for index, (a, b) in enumerate(zip(expected, actual)):
            name = f"{title}, touch {index + 1}"
            start_error = (b.start - actual[0].start) - starts[index] if starts else 0
            duration_error = 0 if is_other_duration(a, b) else b.duration - a.duration
            distance_error = path_error = float("inf")
            if len(a.fingers) == len(b.fingers):
                pairs = list(zip(a.fingers, b.fingers))
                if a.is_click(self.slop):
                    distance_error = path_error = distance(pairs[0][0].positions[0][1:], pairs[0][1].positions[0][1:])
                else:
                    distance_error = max(f.distance_to(g, time_tolerance) for f, g in pairs)
                    path_error = max(f.distance_to_path(g) for f, g in pairs)
            print(f"  {index + 1:2}: {a.describe()} | start {start_error:+.0f} ms, duration {duration_error:+.0f} ms, "
                  f"distance {distance_error:.1f} px, from the path {path_error:.1f} px")
            self.check(len(a.fingers) == len(b.fingers), f"{name}: {len(b.fingers)} finger(s)")
            self.check(path_error <= distance_tolerance, f"{name}: {path_error:.1f} px away from the path")

            # The time since the start of the previous touch
            interval_error = start_error - previous_start_error
            previous_start_error = start_error
            time_errors = []
            if abs(interval_error) > START_TOLERANCE_MS:
                time_errors.append(f"{name}: starts {interval_error:+.0f} ms after the previous one")
            if abs(duration_error) > duration_tolerance:
                time_errors.append(f"{name}: duration {duration_error:+.0f} ms")
            if path_error <= distance_tolerance < distance_error:
                time_errors.append(f"{name}: {distance_error:.1f} px away")
            if time_errors and stalls_count < stalls_max_count \
                    and max(abs(interval_error), abs(duration_error)) <= STALL_TOLERANCE_MS:
                stalls_count += 1
                print("     The virtual phone has stopped:", time_errors)
                continue
            for error in time_errors:
                self.check(False, error)
            if distance_error > distance_tolerance:
                print("     expected:", a.describe_positions())
                print("     got:", b.describe_positions())


def expected_starts(touches):
    """
    When each touch must start in the scenario: the application only receives a touch once it is finished while
    recording, the scenario must not contain the time spent by the user waiting for it.
    """
    starts = [0]
    for previous, touch in zip(touches, touches[1:]):
        starts.append(starts[-1] + touch.start - previous.start)
        # The system goes back immediately, there is nothing to wait for. Nobody notices the delay of a tap
        if not previous.is_back and TAP_MAX_MS < previous.duration <= touch.start - previous.end:
            starts[-1] -= max(previous.duration - (0 if touch.is_back else touch.duration), 0)
    return starts


# --- Test ---

def install(phone, app_apk, tools):
    adb("install", "-r", app_apk, timeout=180)
    adb("install", "-r", f"{tools}/touch_logger.apk")
    shell(f"rm -rf {PHONE_FOLDER} && mkdir -p {PHONE_FOLDER}")
    adb("push", f"{tools}/touch_player", f"{PHONE_FOLDER}/touch_player")
    shell(f"chmod 755 {PHONE_FOLDER}/touch_player")
    shell(f"appops set {APP} SYSTEM_ALERT_WINDOW allow")
    if phone.sdk >= 33:
        shell(f"pm grant {APP} android.permission.POST_NOTIFICATIONS")
    # The most difficult screen: a camera in it, and gestures for the navigation
    shell("cmd overlay enable com.android.internal.display.cutout.emulation.tall", check=False)
    shell("cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural", check=False)
    time.sleep(3)
    shell("settings put global hide_error_dialogs 1")
    shell("svc power stayon true")
    shell("wm dismiss-keyguard")
    shell("logcat -c", check=False)


def is_service_connected():
    services = re.search(r"\n\s*(?:Bound )?services:\{(.*)", shell("dumpsys accessibility"))
    return services and "Smart Klicker" in services[1]


def start_scenario(phone):
    shell(f"settings put secure enabled_accessibility_services {SERVICE}")
    shell("settings put secure accessibility_enabled 1")
    shell(f"am start -W -n {APP}/.scenarios.ScenarioActivity")

    create = phone.find("the button to create a scenario", lambda n: n["text"] == "Create a scenario"
                        or n["content-desc"] == "Create a new scenario")
    phone.screenshot("1_scenarios")
    phone.tap(create["x"], create["y"])
    simple = phone.find("the simple scenario type", lambda n: n["text"] == "Simple")
    phone.tap(simple["x"], simple["y"])
    title = phone.find("the creation dialog", lambda n: n["text"] == "New scenario")
    buttons = [n for n in phone.nodes() if n["clickable"] == "true" and abs(n["y"] - title["y"]) < 60 * phone.density]
    save = max(buttons, key=lambda n: n["x"])
    phone.screenshot("2_creation")
    phone.tap(save["x"], save["y"])
    start = phone.find("the created scenario", lambda n: n["text"] == "No actions yet")
    wait_for("the accessibility service", is_service_connected)
    time.sleep(1)
    phone.tap(start["x"], start["y"])
    wait_for("the main menu", phone.menu)


def read_touch_log():
    return shell(f"cat /data/data/{LOGGER}/files/touches.txt", check=False)


# Position of the back gesture in add_gestures
BACK_INDEX = -2


def add_gestures(screen, phone, left, right):
    """What the user does, between the given positions."""
    def x(ratio):
        return left + (right - left) * ratio

    height = phone.height
    screen.tap(x(0.3), height * 0.30, ms=60).wait(700)
    # Long press, then waits for the application to receive it
    screen.tap(x(0.5), height * 0.45, ms=900).wait(1600)
    # Quick swipe
    screen.down(x(0.6), height * 0.70)
    screen.swipe(lambda p: [(x(0.6), height * (0.70 - 0.35 * p))], ms=250).up().wait(900)
    # Slow and curved path, slowing down
    screen.down(x(0.1), height * 0.40)
    screen.swipe(lambda p: [(x(0.1 + 0.8 * (1 - (1 - p) ** 2)), height * (0.40 + 0.2 * p * p))], ms=900).up().wait(1800)
    # Double tap
    screen.tap(x(0.4), height * 0.35, ms=50).wait(120).tap(x(0.4), height * 0.35, ms=50).wait(900)
    # Quick series, a finger is never pressed twice exactly at the same place
    for index in range(8):
        screen.tap(x(0.7) + index * 7 % 10, height * 0.55 + index * 5 % 9, ms=50).wait(90)
    screen.wait(1500)
    # Pinch
    screen.down(x(0.45), height * 0.50).wait(20).down(x(0.55), height * 0.52, slot=1)
    screen.swipe(lambda p: [(x(0.45 - 0.3 * p), height * (0.50 - 0.1 * p)),
                            (x(0.55 + 0.3 * p), height * (0.52 + 0.1 * p))], ms=400)
    screen.up(slot=1).wait(30).up().wait(1500)
    # Drag and drop: long press, move, wait, release
    screen.down(x(0.2), height * 0.65).wait(600)
    screen.swipe(lambda p: [(x(0.2 + 0.6 * p), height * (0.65 - 0.25 * p))], ms=500).wait(300).up().wait(2200)
    # Back gesture, from the edge which is not next to the menu
    edge, direction = (phone.width - 2, -1) if right > phone.width / 2 else (2, 1)
    screen.down(edge, height * 0.55)
    screen.swipe(lambda p: [(edge + direction * phone.width * 0.4 * p, height * 0.55)], ms=200).up().wait(1000)
    screen.tap(x(0.5), height * 0.60, ms=80).wait(300)


def run(phone, checks):
    start_scenario(phone)
    shell(f"am start -W -n {LOGGER}/.TouchLogger")
    time.sleep(1)
    menu = phone.menu()
    phone.screenshot("3_main_menu")
    print("Main menu:", menu)

    margin = 30 * phone.density
    left, right = max(((margin, menu[0] - margin), (menu[2] + margin, phone.width - margin)), key=lambda s: s[1] - s[0])
    assert right - left > phone.width * 0.4, "Not enough space next to the menu"

    print("\n--- Recording ---")
    phone.tap_main_menu("record")
    wait_for("the recorder", lambda: any(f[2] - f[0] >= phone.width * 0.9 for f in phone.overlays()))
    time.sleep(1.5)
    phone.screenshot("4_recorder")
    recorder_menu = wait_for("the recorder menu", phone.menu)
    print("Recorder menu:", recorder_menu)

    screen = TouchScreen(phone)
    add_gestures(screen, phone, left, right)
    real = screen.play()
    print(f"{len(real)} real touches, from the start of the phone:")
    print("  " + ", ".join(f"{touch.start:.0f}-{touch.end:.0f}" for touch in real))
    time.sleep(2)
    phone.screenshot("5_recorded")
    real[BACK_INDEX].is_back = True
    real_without_back = [touch for touch in real if not touch.is_back]
    (phone.output / "received_touches.txt").write_text(read_touch_log())
    received, back_count = read_logged_touches(read_touch_log())

    # Stop is the button before the last one
    padding = (menu[3] - menu[1] - len(MAIN_MENU_BUTTONS) * MENU_BUTTON_DP * phone.density) / 2
    phone.tap((recorder_menu[0] + recorder_menu[2]) / 2, recorder_menu[3] - padding - 1.5 * MENU_BUTTON_DP * phone.density)
    wait_for("the end of the recording",
             lambda: not any(f[2] - f[0] >= phone.width * 0.9 for f in phone.overlays()) and phone.menu())
    time.sleep(1.5)

    is_tap = lambda touch: touch.is_click(checks.slop) and touch.duration <= TAP_MAX_MS
    checks.check(back_count == 1, f"While recording: went back {back_count} time(s) instead of 1")
    checks.compare("Real touches, received by the application while recording", real_without_back, received,
                   starts=None, duration_tolerance=30, distance_tolerance=10 * phone.density,
                   # A tap is shortened, or received directly
                   is_other_duration=lambda a, b: is_tap(a) and min(a.duration, PERFORMED_TAP_MS) - 2 <= b.duration <= a.duration,
                   time_tolerance=REPLAY_TIME_TOLERANCE_MS, stalls_max_count=STALLS_MAX_COUNT)

    for name in shell(f"ls /data/data/{APP}/databases").split():
        if name.startswith("dumb_database"):
            adb("pull", f"/data/data/{APP}/databases/{name}", str(phone.output / name))
    print("\nSaved scenario")
    scenario = read_scenario(phone.output / "dumb_database")
    assert len(scenario) == len(real), f"{len(real)} real touches, but {len(scenario)} in the scenario"
    starts = expected_starts(real)
    checks.compare("Real touches, in the scenario", real_without_back,
                   [touch for touch, real_touch in zip(scenario, real) if not real_touch.is_back],
                   [start for start, real_touch in zip(starts, real) if not real_touch.is_back],
                   duration_tolerance=22, distance_tolerance=RECORD_TOLERANCE_DP * phone.density + 2,
                   # The duration of a tap received directly by the application is unknown
                   is_other_duration=lambda a, b: is_tap(a) and b.duration == UNKNOWN_TAP_MS)
    back = scenario[BACK_INDEX]
    print(f"  Back gesture: {back.describe()}")
    is_complete = min(abs(back.duration - ms) for ms in (SYSTEM_GESTURE_MS, real[BACK_INDEX].duration)) <= 22
    checks.check(is_complete and back.fingers[0].length() > phone.width * 0.35,
                 f"The back gesture is not complete in the scenario: {back.describe()}")

    print("\n--- Playing ---")
    log_length = len(read_touch_log())
    phone.tap_main_menu("play")
    time.sleep(1.5)
    phone.screenshot("6_play")
    if not phone.menu():
        # The scenario starts once the tip shown the first time is closed
        print("Tip closed at", shell("cat /proc/uptime").split()[0])
        shell("input keyevent KEYCODE_BACK")
    time.sleep(scenario[-1].end / 1000 + 3)
    phone.screenshot("7_played")
    played, back_count = read_logged_touches(read_touch_log()[log_length:])
    checks.check(back_count == 1, f"While playing: went back {back_count} time(s) instead of 1")
    expected = [touch for touch in scenario if touch is not back]
    checks.compare("Scenario, received by the application while playing", expected, played,
                   [touch.start - expected[0].start for touch in expected],
                   duration_tolerance=30, distance_tolerance=10 * phone.density,
                   time_tolerance=REPLAY_TIME_TOLERANCE_MS, stalls_max_count=STALLS_MAX_COUNT)

    print("\n--- Second recording ---")
    phone.tap_main_menu("record")
    time.sleep(1.5)
    phone.screenshot("8_existing_actions")


def main():
    app_apk, tools, output = sys.argv[1], sys.argv[2], Path(sys.argv[3])
    output.mkdir(parents=True, exist_ok=True)
    phone = Phone(output)
    checks = Checks(phone)
    try:
        install(phone, app_apk, tools)
        run(phone, checks)
    except Exception as error:  # Everything is useful to understand what happened on the phone
        traceback.print_exc(file=sys.stdout)
        checks.errors.append(f"{type(error).__name__}: {error}")
        phone.screenshot("error")
        print("Overlays:", phone.overlays())

    if checks.errors:
        print("\nWhat the application received, without the moves:")
        print("\n".join(line for line in read_touch_log().splitlines() if not line.startswith("MOVE")))

    crashes = shell("logcat -d -b crash", check=False)
    checks.check(APP not in crashes, "Smart Klicker crashed")
    if crashes.strip():
        print(crashes[-6000:])
    print(shell("logcat -d | grep -iE 'RecordedTouch|DumbScenarioRecorder|MotionEventInjector|GestureExecutor|InputDispatcher' | tail -60",
                check=False))

    for error in checks.errors[:8]:
        print(f"::error::{error}")
    print("FAILED" if checks.errors else "PASSED")
    sys.exit(1 if checks.errors else 0)


if __name__ == "__main__":
    main()
