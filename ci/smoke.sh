#!/usr/bin/env bash
set -euo pipefail
mkdir -p artifacts
trap 'adb logcat -d > artifacts/logcat.txt 2>&1 || true' EXIT
adb devices -l | tee artifacts/devices.txt
adb shell getprop ro.build.version.sdk | tee artifacts/android-api.txt
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell pm clear com.example.cloudprobe
adb shell am start -W -n com.example.cloudprobe/.MainActivity | tee artifacts/activity-start.txt

dump_ui() {
  adb shell uiautomator dump /sdcard/probe.xml >/dev/null
  adb exec-out cat /sdcard/probe.xml > "$1"
}
wait_for_count() {
  local expected="$1" out="$2"
  for attempt in $(seq 1 8); do
    if dump_ui "$out" && grep -Fq "text=\"Count: $expected\"" "$out"; then
      return 0
    fi
    sleep 1
  done
  echo "Counter did not reach expected value $expected" >&2
  return 1
}
wait_for_count 0 artifacts/before.xml
adb exec-out screencap -p > artifacts/before.png
read -r x y < <(python3 - <<'PY'
import re
import xml.etree.ElementTree as ET
root = ET.parse("artifacts/before.xml")
button = next(n for n in root.iter("node") if n.get("text") == "Increment" and n.get("clickable") == "true")
x1, y1, x2, y2 = map(int, re.findall(r"\d+", button.get("bounds")))
print((x1+x2)//2, (y1+y2)//2)
PY
)
echo "Touching Increment at ($x,$y)" | tee artifacts/touch.txt
adb shell input tap "$x" "$y"
wait_for_count 1 artifacts/after.xml
adb exec-out screencap -p > artifacts/after.png
echo "PASS: APK installed, activity launched, real touch changed Count: 0 to Count: 1." | tee artifacts/smoke-result.txt
