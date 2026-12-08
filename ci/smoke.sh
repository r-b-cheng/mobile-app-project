#!/usr/bin/env bash
set -euo pipefail
mkdir -p artifacts
trap 'adb logcat -d > artifacts/logcat.txt 2>&1 || true' EXIT
adb devices -l | tee artifacts/devices.txt
adb shell getprop ro.build.version.sdk | tee artifacts/android-api.txt
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell pm clear com.example.snake
adb shell am start -W -n com.example.snake/.MainActivity | tee artifacts/activity-start.txt

dump_ui() {
  adb shell uiautomator dump /sdcard/snake.xml >/dev/null
  adb exec-out cat /sdcard/snake.xml > "$1"
}
wait_text() {
  local expected="$1" file="$2"
  for attempt in $(seq 1 8); do
    if dump_ui "$file" && grep -Fq "text=\"$expected\"" "$file"; then return 0; fi
    sleep 1
  done
  echo "Missing expected UI text: $expected" >&2; return 1
}
coordinates() {
  python3 - "$1" "$2" <<'PY'
import sys,re,xml.etree.ElementTree as ET
node=next(n for n in ET.parse(sys.argv[1]).iter("node") if n.get("text")==sys.argv[2] and n.get("clickable")=="true")
x1,y1,x2,y2=map(int,re.findall(r"\d+",node.get("bounds")))
print((x1+x2)//2,(y1+y2)//2)
PY
}
tap_button() {
  read -r x y < <(coordinates "$1" "$2")
  adb shell input tap "$x" "$y"
}
screenshot(){ adb exec-out screencap -p > "artifacts/$1.png"; }
wait_text 'Ready to play' artifacts/ready.xml
screenshot ready
read -r start_x start_y < <(coordinates artifacts/ready.xml Start)
read -r up_x up_y < <(coordinates artifacts/ready.xml Up)
read -r restart_x restart_y < <(coordinates artifacts/ready.xml Restart)
adb shell input tap "$start_x" "$start_y"
sleep 1.25
screenshot playing
adb shell input tap "$start_x" "$start_y"
wait_text Paused artifacts/paused.xml
screenshot paused
python3 - <<'PY' | tee artifacts/growth.txt
import re,xml.etree.ElementTree as ET
nodes=list(ET.parse("artifacts/paused.xml").iter("node"))
score=next(int(re.search(r"\d+",n.get("text")).group()) for n in nodes if n.get("text","").startswith("Score: "))
length=next(int(re.search(r"\d+",n.get("text")).group()) for n in nodes if n.get("text","").startswith("Length: "))
assert score>=1 and length==3+score,(score,length)
print(f"PASS: food collection via real gameplay; score={score}, length={length}")
PY
adb shell input tap "$start_x" "$start_y"
adb shell input tap "$up_x" "$up_y"
sleep 0.9
adb shell input tap "$start_x" "$start_y"
wait_text Paused artifacts/turned.xml
screenshot turned
python3 - <<'PY' | tee artifacts/direction.txt
import re,xml.etree.ElementTree as ET
def head(path):
    for n in ET.parse(path).iter("node"):
        m=re.search(r"Head: (\d+),(\d+)",n.get("content-desc",""))
        if m:return tuple(map(int,m.groups()))
    raise AssertionError("Missing accessible board state")
a,b=head("artifacts/paused.xml"),head("artifacts/turned.xml")
assert b[1]<a[1],(a,b)
print(f"PASS: physical Up tap changed movement direction; {a} -> {b}")
PY
adb shell input tap "$restart_x" "$restart_y"
wait_text 'Ready to play' artifacts/reset.xml
grep -Fq 'text="Score: 0"' artifacts/reset.xml
grep -Fq 'text="Length: 3"' artifacts/reset.xml
adb shell input tap "$start_x" "$start_y"
sleep 7.2
wait_text 'Game over - Wall collision' artifacts/game-over.xml
screenshot game-over
adb shell input tap "$start_x" "$start_y"
sleep 0.3
screenshot replay
adb shell input tap "$start_x" "$start_y"
wait_text Paused artifacts/replay.xml
echo "PASS: emulator launch, start, food growth, pause/resume, directional touch, restart, wall collision and replay." | tee artifacts/smoke-result.txt
