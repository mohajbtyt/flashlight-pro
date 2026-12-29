#!/usr/bin/env python3
"""Installs the release APK on a running emulator and drives it through the UI.

Usage: smoke_test.py APK OUTPUT_DIR
Writes screenshots and report.md to OUTPUT_DIR; exits non-zero if a check fails.
"""
import pathlib
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PACKAGE = "com.flashlightpro.app"
ACTIVITY = f"{PACKAGE}/.MainActivity"
apk, out = sys.argv[1], pathlib.Path(sys.argv[2])
out.mkdir(parents=True, exist_ok=True)
results, notes = [], []


def adb(*args, check=False, binary=False):
    done = subprocess.run(["adb", *args], capture_output=True, timeout=300)
    if check and done.returncode:
        raise RuntimeError(f"adb {args}: {done.stderr.decode(errors='replace')}")
    return done.stdout if binary else done.stdout.decode(errors="replace")


def shell(command):
    return adb("shell", command)


def check(name, ok, detail=""):
    results.append((name, bool(ok), detail))
    print(("PASS " if ok else "FAIL ") + name + (f" ({detail})" if detail else ""), flush=True)


def nodes():
    for _ in range(6):
        shell("rm -f /sdcard/ui.xml; uiautomator dump /sdcard/ui.xml")
        xml = shell("cat /sdcard/ui.xml")
        if xml.startswith("<?xml"):
            found = list(ET.fromstring(xml).iter("node"))
            # Slow emulators sometimes raise "isn't responding" dialogs for system apps.
            waits = [n for n in found if n.get("resource-id") == "android:id/aerr_wait"]
            if not waits:
                return found
            tap_node(waits[0])
        time.sleep(1)
    return []


def matches(node, label):
    return label in (node.get("text"), node.get("content-desc"))


def centre(node):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
    return (x1 + x2) // 2, (y1 + y2) // 2


def tap_node(node):
    x, y = centre(node)
    shell(f"input tap {x} {y}")


def screen_size():
    width, height = map(int, re.findall(r"(\d+)x(\d+)", shell("wm size"))[-1])
    return width, height


def swipe(up):
    width, height = screen_size()
    x = max(8, width // 40)  # the left margin, so sliders are never dragged
    a, b = int(height * 0.75), int(height * 0.3)
    start, end = (a, b) if up else (b, a)
    shell(f"input swipe {x} {start} {x} {end} 300")
    time.sleep(0.8)


def find(label, scroll=True):
    for direction in (None, True, True, False, False, False) if scroll else (None,):
        if direction is not None:
            swipe(direction)
        for node in nodes():
            if matches(node, label):
                return node
    return None


def tap(label):
    node = find(label)
    if node is None:
        check(f"'{label}' is on screen", False)
        return False
    tap_node(node)
    time.sleep(1.2)
    return True


def visible(label):
    return find(label) is not None


def shot(name):
    (out / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True))


def torch_events():
    """The camera service's own record of torch switches, most recent first."""
    return [line.strip() for line in shell("dumpsys media.camera").splitlines() if "Torch for camera" in line]


def torch_transitions(since):
    """(milliseconds, lit) for each torch change the camera HAL logged after `since`."""
    changes = []
    for line in adb("logcat", "-d", "-v", "threadtime").splitlines():
        found = re.match(r"(\S+ (\d+):(\d+):(\d+)\.(\d+)).*torch status is now AVAILABLE_(ON|OFF)", line)
        if found and found[1][:14] >= since:
            hours, minutes, seconds, millis = (int(found[i]) for i in range(2, 6))
            changes.append((((hours * 60 + minutes) * 60 + seconds) * 1000 + millis, found[6] == "ON"))
    return changes


def check_timing(mode, changes):
    (out / f"timing_{mode}.txt").write_text(
        "\n".join(f"{t} {'on' if lit else 'off'}" for t, lit in changes) + "\n")
    lit = [b[0] - a[0] for a, b in zip(changes, changes[1:]) if a[1] and not b[1]]
    dark = [b[0] - a[0] for a, b in zip(changes, changes[1:]) if not a[1] and b[1]]
    if len(lit) < 4 or not dark:
        check(f"{mode} flashes the torch repeatedly", False, f"{len(changes)} changes logged")
        return
    median = lambda values: sorted(values)[len(values) // 2]
    if mode == "Strobe":
        check("Strobe runs at 5 Hz", abs(median(lit) - 100) <= 30 and abs(median(dark) - 100) <= 30,
              f"{len(lit)} flashes, median {median(lit)} ms lit / {median(dark)} ms dark")
    else:
        # Every flash must be a 200 ms dot or a 600 ms dash, give or take emulator jitter.
        symbols = "".join("." if abs(v - 200) <= 90 else "-" if abs(v - 600) <= 120 else "?" for v in lit)
        check("SOS flashes follow Morse timing", "?" not in symbols and "...---" in symbols,
              f"{symbols}; lit ms {lit}")


def switch_is_on(title):
    if find(title) is None:
        return None
    for node in nodes():
        if node.get("checkable") == "true" and any(c.get("text") == title for c in node.iter("node")):
            return node.get("checked") == "true"
    return None


def launch():
    output = shell(f"am start -W -n {ACTIVITY}")
    time.sleep(3)
    total = re.search(r"TotalTime: (\d+)", output)
    return int(total.group(1)) if total else None


def top():
    for _ in range(3):
        swipe(False)


api = shell("getprop ro.build.version.sdk").strip()
installed = adb("install", "-r", apk)
check("APK installs", "Success" in installed, installed.strip().splitlines()[-1] if installed.strip() else "")
adb("logcat", "-c")
shell("settings put system accelerometer_rotation 0")
# Skip Android's one-time "Viewing full screen" bubble, which covers the screen light.
shell("settings put secure immersive_mode_confirmations confirmed")
# A cold CI emulator's own launcher and system UI often stall; keep their popups from
# swallowing taps. Crashes and ANRs of this app are still caught from logcat.
shell("settings put global hide_error_dialogs 1")
time.sleep(30)

times = []
for _ in range(3):
    shell(f"am force-stop {PACKAGE}")
    time.sleep(1)
    times.append(launch())
check("Cold start", all(times), f"am start -W TotalTime: {times} ms (emulator)")
shot("01_main")
check("Title is shown", visible("FlashLight Pro"))
memory = shell(f"dumpsys meminfo {PACKAGE}")
pss = re.search(r"TOTAL(?: PSS:)?\s+(\d+)", memory)
notes.append(f"Memory after start: {int(pss.group(1)) / 1024:.0f} MB total PSS (emulator)" if pss else "No meminfo")

has_flash = not any(matches(n, "No camera flash found") for n in nodes())
notes.append(f"Emulator reports a camera flash: {'yes' if has_flash else 'no'}")
if not has_flash:
    check("No-flash device shows a message and opens in Screen mode",
          visible("Screen brightness"))
    top()

if has_flash:
    tap("Turn light on")
    check("Torch turns on", visible("Turn light off") and visible("ON"))
    events = torch_events()
    check("Camera service reports the torch on", events and "turned on" in events[0], events[0] if events else "no events")
    slider = find("Flash brightness")
    sliders = [n for n in nodes() if n.get("content-desc") == "Flash brightness"]
    if sliders:
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", sliders[0].get("bounds")))
        # Drag from inside the track to its far end, as a finger would.
        y = (y1 + y2) // 2
        shell(f"input swipe {x1 + (x2 - x1) // 4} {y} {x2 - 2} {y} 600")
        time.sleep(1.5)
        levels = [re.fullmatch(r"(\d+) / (\d+)", n.get("text") or "") for n in nodes()]
        level = next((m for m in levels if m), None)
        check("Brightness slider reaches the maximum level",
              level and level[1] == level[2],
              f"{level[0] if level else 'no level shown'}; slider bounds {sliders[0].get('bounds')}")
        shot("02b_brightness")
        check("Torch stays on while brightness changes", visible("Turn light off"))
    else:
        notes.append("No adjustable brightness on this device")
    top()
    shot("02_torch_on")
    button = find("Turn light off")
    if button is not None:
        x, y = centre(button)
        shell("; ".join([f"input tap {x} {y}"] * 20))
        time.sleep(2)
        check("20 rapid taps end in the starting state", visible("Turn light off"))
    tap("Turn light off")
    events = torch_events()
    check("Torch turns off", visible("OFF") and events and "turned off" in events[0])
    top()

for mode, status, name in (("SOS", "Sending SOS", "03_sos"), ("Strobe", "Strobing at 5 Hz", "04_strobe")):
    tap(mode)
    top()
    shot(name)
    if has_flash:
        started = shell("date '+%m-%d %H:%M:%S'").strip()
        tap("Turn light on")
        check(f"{mode} starts", visible(status))
        time.sleep(3)
        check_timing(mode, torch_transitions(started))
        shell("input keyevent KEYCODE_HOME")
        left = time.time()
        # Android delivers onStop once the home screen has settled, which takes a while
        # on a slow emulator. Wait for the torch to go dark and stay dark.
        stopped, waited = False, 0.0
        while not stopped and time.time() - left < 20:
            events = torch_events()
            waited = time.time() - left
            time.sleep(2)
            stopped = bool(events) and "turned off" in events[0] and torch_events() == events
        check(f"{mode} leaves the torch off in the background", stopped, f"confirmed after {waited:.0f} s")
        launch()
        top()
        check(f"{mode} stops after leaving the app", visible("Turn light on"))

tap("Screen")
top()
tap("Turn light on")
lamp = "Screen light. Tap to show or hide controls"
check("Screen light opens", visible(lamp))
shot("05_screen_light")
tap("Red night light")
shot("06_screen_light_red")
tap("Turn light off")
check("Screen light closes", visible("FlashLight Pro"))

tap("Settings")
check("Settings opens", visible("Appearance"))
shot("07_settings")
tap("Light")
top()
shot("08_settings_light")
tap("Light on at launch")
tap("Vibration feedback")
check("Switches change", switch_is_on("Light on at launch") is True and switch_is_on("Vibration feedback") is False)
shell("input keyevent KEYCODE_BACK")
time.sleep(1.5)
check("Back returns to the main screen", visible("FlashLight Pro"))
top()
shot("09_main_light")

shell(f"am force-stop {PACKAGE}")
launch()
if has_flash:
    check("Light on at launch is remembered and works", visible("Turn light off"))
    tap("Turn light off")
top()
shot("11_after_restart")
tap("Settings")
auto, vibration = switch_is_on("Light on at launch"), switch_is_on("Vibration feedback")
check("Preferences survive a restart", auto is True and vibration is False, f"launch={auto} vibration={vibration}")
tap("Light on at launch")
tap("Vibration feedback")
top()
tap("Dark")
shell("input keyevent KEYCODE_BACK")
time.sleep(1.5)

tap("Torch")
shell("settings put system user_rotation 1")
time.sleep(3)
shot("10_landscape")
check("Landscape layout shows the power button",
      any(matches(n, "Turn light on") or matches(n, "Turn light off") for n in nodes()))
shell("settings put system user_rotation 0")
time.sleep(2)

monkey = shell(f"monkey -p {PACKAGE} -s 7 --pct-syskeys 0 --pct-anyevent 0 --pct-rotation 0 --throttle 30 -v 1500")
(out / "monkey.txt").write_text(monkey)
check("1500 random UI events without a crash or ANR", "Monkey finished" in monkey)

log = adb("logcat", "-d", "-v", "threadtime")
(out / "logcat_app.txt").write_text("\n".join(
    line for line in log.splitlines() if re.search(r"FlashLight|flashlightpro|AndroidRuntime", line)))
crashed = re.search(rf"Process: {PACKAGE}|ANR in {PACKAGE}", log)
check("No crash in logcat", crashed is None)

report = [f"# Smoke test, API {api}", "", "| Check | Result | Detail |", "|---|---|---|"]
report += [f"| {name} | {'pass' if ok else 'FAIL'} | {detail} |" for name, ok, detail in results]
report += [""] + [f"- {note}" for note in notes]
(out / "report.md").write_text("\n".join(report) + "\n")
sys.exit(0 if all(ok for _, ok, _ in results) else 1)
