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

if has_flash:
    tap("Turn light on")
    check("Torch turns on", visible("Turn light off") and visible("ON"))
    (out / "camera_torch_on.txt").write_text(shell("dumpsys media.camera"))
    top()
    shot("02_torch_on")
    button = find("Turn light off")
    if button is not None:
        x, y = centre(button)
        shell("; ".join([f"input tap {x} {y}"] * 20))
        time.sleep(2)
        check("20 rapid taps end in the starting state", visible("Turn light off"))
    tap("Turn light off")
    check("Torch turns off", visible("OFF"))
    top()

for mode, status, name in (("SOS", "Sending SOS", "03_sos"), ("Strobe", "Strobing at 5 Hz", "04_strobe")):
    tap(mode)
    top()
    shot(name)
    if has_flash:
        tap("Turn light on")
        check(f"{mode} starts", visible(status))
        time.sleep(3)
        shell("input keyevent KEYCODE_HOME")
        time.sleep(2)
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
tap("Settings")
node = find("Light on at launch")
checked = [n for n in nodes() if n.get("checkable") == "true" and n.get("checked") == "true"]
check("Preferences survive a restart", node is not None and len(checked) >= 1)
tap("Light on at launch")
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
