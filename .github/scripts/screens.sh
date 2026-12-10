#!/usr/bin/env bash
# Installs the debug app on the emulator, seeds sample tracker data and captures each tab.
set -u
PKG=io.github.zeeshanplasterwala.rakatcounter
OUT=shots
mkdir -p "$OUT"
adb install -r app/build/outputs/apk/releaseCheck/app-releaseCheck.apk
adb shell pm grant $PKG android.permission.CAMERA

# Sample data: last 45 days, today 2 prayed
python3 - <<'PY'
import datetime, random
random.seed(7)
today = datetime.date.today()
rows = []
for back in range(1, 46):
    d = today - datetime.timedelta(days=back)
    r = random.random()
    if r < 0.55: s = "PPPPP"
    elif r < 0.85:
        s = "".join(random.choice("PPPPM") for _ in range(5))
    else:
        s = "".join(random.choice("PPM-") for _ in range(5))
    rows.append(f'    <string name="d_{d.isoformat()}">{s}</string>')
rows.append(f'    <string name="d_{today.isoformat()}">PP---</string>')
open("/tmp/tracker.xml", "w").write("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n" + "\n".join(rows) + "\n</map>\n")
PY

adb shell am start -W -n $PKG/app.rakat.counter.MainActivity
sleep 3
adb shell am force-stop $PKG
adb push /tmp/tracker.xml /data/local/tmp/tracker.xml
adb shell chmod 644 /data/local/tmp/tracker.xml
adb shell run-as $PKG mkdir -p shared_prefs
adb shell run-as $PKG cp /data/local/tmp/tracker.xml shared_prefs/tracker.xml

shot() { sleep 2; adb exec-out screencap -p > "$OUT/$1.png"; }
tap_text() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null
  read X Y < <(python3 - "$1" <<'PY'
import re, sys
xml = open("/tmp/ui.xml", encoding="utf-8").read()
for m in re.finditer(r'<node [^>]*>', xml):
    n = m.group(0)
    if f'text="{sys.argv[1]}"' in n:
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        x1, y1, x2, y2 = map(int, b.groups())
        print((x1 + x2) // 2, (y1 + y2) // 2)
        break
PY
)
  adb shell input tap "$X" "$Y"
}
swipe_up() { adb shell input swipe 540 1900 540 700 400; }

adb shell am start -W -n $PKG/app.rakat.counter.MainActivity
shot 1-today
swipe_up; shot 2-today-scrolled
tap_text Calendar; shot 3-calendar
swipe_up; shot 4-calendar-day
swipe_up; swipe_up; shot 5-progress
tap_text Counter; shot 6-counter
tap_text "Start prayer"; sleep 7; shot 9-prayer-screen
adb shell input keyevent KEYCODE_BACK; sleep 2

adb shell cmd uimode night yes
sleep 2
tap_text Today; shot 7-today-dark
tap_text Calendar; shot 8-calendar-dark
adb shell cmd uimode night no
ls -la "$OUT"
