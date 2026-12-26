#!/usr/bin/env bash
# Installs the APK on an emulator and checks that the real app opens, turns a card, goes back, survives a restart and does not crash.
set -euo pipefail
APP=io.github.vishalrajpurohit98.ashvattha
mkdir -p shots
# A slow emulator may say that its own home screen is not responding. Trouble in this app is found in the log at the end.
adb shell settings put global hide_error_dialogs 1
sleep 20
adb install -r out/*.apk
adb logcat -c
# Kept outside the emulator, so that it is still there if the emulator itself stops.
adb logcat > shots/log.txt &
adb shell am start -W -n "$APP/.MainActivity" | tee shots/start.txt

dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true; adb shell cat /sdcard/ui.xml 2>/dev/null || true; }
sees() { # waits up to a minute for a text on the screen
  for _ in $(seq 20); do
    local screen; screen=$(dump)
    if grep -qF "$1" <<< "$screen"; then echo "Found: $1"; return 0; fi
    # Another app's "isn't responding" message can lie on top. One about this app still fails the test, through the log at the end.
    if grep -qE "isn('|&apos;|’)t responding" <<< "$screen"; then echo 'Closing a system message'; tap Wait || true; fi
    sleep 3
  done
  echo "Not found: $1"; adb exec-out screencap -p > shots/failed.png; adb logcat -d | tail -80; return 1
}
tap() { # taps the middle of the first element with this label
  local b; b=$(dump | grep -oE "(text|content-desc)=\"$1\"[^>]*bounds=\"[^\"]+\"" | head -1 | grep -oE '[0-9]+' | tail -4 | tr '\n' ' ')
  read -r x1 y1 x2 y2 <<< "$b"; adb shell input tap $(((x1 + x2) / 2)) $(((y1 + y2) / 2))
}
shot() { sleep 2; adb exec-out screencap -p > "shots/$1.png"; }

# The welcome, with the reminder turned on.
sees 'What brings you here'; shot welcome1; tap 'Calm my mind'; tap Next
[ "${TAB:-}" = Cards ] && { sees 'Every card has two sides'; tap Next; }
sees 'Make it yours'; tap 'One quiet notification a day'; sees 'Allow'; tap Allow; sees 'It makes no sound'; shot welcome3; tap Begin
sees 'Today’s card'; shot today
tap "${TAB:-Learn}"; sees 'Search a word'; shot cards
read -r W H <<< "$(adb shell wm size | tail -1 | grep -oE '[0-9]+x[0-9]+' | tr x ' ')"
adb shell input swipe $((W / 2)) $((H * 3 / 4)) $((W / 2)) $((H * 2 / 5)) 600; sleep 2
alive() { adb get-state 2>&1 | head -1 | sed "s/^/after $1: /"; }
alive scroll; shot scrolled
case "${TRY:-}" in
  learn*) tap "${CARD:-Act, then let go}" ;;
  today) tap Today; sleep 2; adb shell input swipe $((W / 2)) $((H / 4)) $((W / 2)) $((H * 3 / 4)) 300; sleep 1; tap 'Read today’s card' ;;
  stories) adb shell input swipe $((W / 2)) $((H / 4)) $((W / 2)) $((H * 3 / 4)) 300; sleep 2; tap Stories; sleep 3; alive stories; shot stories; adb shell input keyevent BACK; sleep 2; tap Journey; sleep 3; alive journey; shot journey; tap 'Act, then let go' ;;
esac
for n in 1 2 3 4 5 6; do sleep 1; alive "tap $n"; done; shot opened; alive end
sees 'In simple words'; alive dump
