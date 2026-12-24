#!/usr/bin/env bash
# Installs the APK, opens it and checks that the first screen and the Back button work.
set -euo pipefail
APP=io.github.vishalrajpurohit98.ashvattha
mkdir -p shots
adb install -r out/*.apk
adb logcat -c
adb shell am start -W -n "$APP/.MainActivity"

sees() { # waits up to a minute for a text on the screen
  for _ in $(seq 20); do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    if adb shell cat /sdcard/ui.xml 2>/dev/null | grep -qF "$1"; then echo "Found: $1"; return 0; fi
    sleep 3
  done
  echo "Not found: $1"; adb exec-out screencap -p > shots/failed.png; adb logcat -d | tail -80; return 1
}
tap() { # taps the middle of the first element with this label
  local b; b=$(adb shell cat /sdcard/ui.xml | grep -oE "(text|content-desc)=\"$1\"[^>]*bounds=\"[^\"]+\"" | head -1 | grep -oE '[0-9]+' | tail -4 | tr '\n' ' ')
  read -r x1 y1 x2 y2 <<< "$b"; adb shell input tap $(((x1 + x2) / 2)) $(((y1 + y2) / 2))
}

sees 'on your mind'; sleep 3
adb exec-out screencap -p > shots/today.png
tap Cards; sees 'All cards'; sleep 2
adb exec-out screencap -p > shots/cards.png
adb shell input keyevent BACK; sees 'on your mind'
if adb logcat -d | grep -E "FATAL EXCEPTION|Uncaught (Syntax|Reference|Type)Error"; then echo 'The app reported an error'; exit 1; fi
echo 'The app opens and works'
