#!/usr/bin/env bash
# Installs the APK on an emulator and checks that the real app opens, turns a card, goes back, survives a restart and does not crash.
set -euo pipefail
APP=io.github.vishalrajpurohit98.ashvattha
mkdir -p shots
adb install -r out/*.apk
adb logcat -c
adb shell am start -W -n "$APP/.MainActivity" | tee shots/start.txt

dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true; adb shell cat /sdcard/ui.xml 2>/dev/null || true; }
sees() { # waits up to a minute for a text on the screen
  for _ in $(seq 20); do
    if dump | grep -qF "$1"; then echo "Found: $1"; return 0; fi
    sleep 3
  done
  echo "Not found: $1"; adb exec-out screencap -p > shots/failed.png; adb logcat -d | tail -80; return 1
}
tap() { # taps the middle of the first element with this label
  local b; b=$(dump | grep -oE "(text|content-desc)=\"$1\"[^>]*bounds=\"[^\"]+\"" | head -1 | grep -oE '[0-9]+' | tail -4 | tr '\n' ' ')
  read -r x1 y1 x2 y2 <<< "$b"; adb shell input tap $(((x1 + x2) / 2)) $(((y1 + y2) / 2))
}
shot() { sleep 2; adb exec-out screencap -p > "shots/$1.png"; }

sees 'on your mind'; shot today
tap Cards; sees 'Search a word'; shot cards
tap 'Act, then let go'; sees 'Your claim is on the action alone'; shot card
tap Story; sees 'The eye of the bird'; shot story
adb shell input keyevent BACK; sees 'Search a word'
read -r W H <<< "$(adb shell wm size | tail -1 | grep -oE '[0-9]+x[0-9]+' | tr x ' ')"
for _ in 1 2 3 4 5 6; do adb shell input swipe $((W / 2)) $((H * 3 / 4)) $((W / 2)) $((H / 4)) 200; done
tap Journey; sees 'of 5 read'; shot journey
tap Explore; sees 'Picture stories'
tap Tree; sees 'No leaves yet'; shot tree
adb shell input keyevent BACK; sees 'on your mind'
# Android may close an app in the background. What was read must still be there.
adb shell input keyevent HOME; sleep 2; adb shell am force-stop "$APP"; adb shell am start -W -n "$APP/.MainActivity"
tap Journey 2>/dev/null || { sees 'on your mind'; tap Journey; }; sees '1 of 5 read'
if adb logcat -d | grep -E "FATAL EXCEPTION|ANR in $APP"; then adb logcat -d | grep -A25 'FATAL EXCEPTION'; exit 1; fi
echo 'The app opens and works'
