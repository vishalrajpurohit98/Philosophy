#!/usr/bin/env bash
# Installs the APK on an emulator and checks that the real app opens, turns a card, goes back, survives a restart and does not crash.
set -euo pipefail
APP=io.github.vishalrajpurohit98.ashvattha
mkdir -p shots
rm -f shots/gone
# The emulator program sometimes stops by itself. The workflow then tries once more. A fault in the app leaves the emulator running and fails at once.
trap 'code=$?; if [ $code -ne 0 ] && ! timeout 20 adb get-state >/dev/null 2>&1; then touch shots/gone; echo "The emulator stopped"; fi; kill $(jobs -p) 2>/dev/null || true; exit $code' EXIT
# A slow emulator may say that its own home screen is not responding. Trouble in this app is found in the log at the end.
adb shell settings put global hide_error_dialogs 1
sleep 20
adb install -r out/*.apk
adb logcat -c
# Kept outside the emulator, so that it is still there if the emulator stops.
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
sees 'Make it yours'; tap 'One quiet notification a day'; sees 'Allow'; tap Allow; sees 'It makes no sound'; shot welcome3; tap Begin
sees 'Today’s card'; shot today
tap Learn; sees 'Search a word'; shot cards
read -r W H <<< "$(adb shell wm size | tail -1 | grep -oE '[0-9]+x[0-9]+' | tr x ' ')"
adb shell input swipe $((W / 2)) $((H * 3 / 4)) $((W / 2)) $((H * 2 / 5)) 600; sleep 2
tap 'Act, then let go'; sees 'Your claim is on the action alone'; shot card
tap 'Mark as read'; sees 'Mark as not read'; shot marked
tap Story; sees 'The eye of the bird'; shot story
tap More; sees 'Share as a picture'; tap 'Share as a picture'; sleep 4; shot share; adb shell input keyevent BACK; sleep 1
sees 'The eye of the bird'; tap More; sees 'Reading view'; tap 'Reading view'; sleep 2; shot reading; adb shell input keyevent BACK
sees 'The eye of the bird'
adb shell input keyevent BACK; sees 'To read 39'; tap 'Read 1'; sees 'Act, then let go'; shot read; tap 'To read 39'; sleep 1
for _ in 1 2 3 4 5 6; do adb shell input swipe $((W / 2)) $((H * 3 / 4)) $((W / 2)) $((H / 4)) 200; done
for _ in 1 2 3 4 5 6 7 8; do adb shell input swipe $((W / 2)) $((H / 4)) $((W / 2)) $((H * 3 / 4)) 200; done
sees 'Big questions'; shot learn; tap Journey; sees 'of 5 read'; shot journey; adb shell input keyevent BACK; sees 'Big questions'
tap Facts; sees 'Spread-out learning'; shot facts; tap 'Mark as read'; sees 'To read 549'; tap Body; sees 'Who has more bones'; shot body; tap 'Share as a picture'; sleep 6; shot factshare; adb shell input keyevent BACK; sees 'Who has more bones'; adb shell input keyevent BACK; sees 'Big questions'
tap You; sees 'No leaves yet'; shot tree
adb shell input keyevent BACK; sees 'Today’s card'
# Android may close an app in the background. What was read must still be there.
adb shell input keyevent HOME; sleep 2; adb shell am force-stop "$APP"; adb shell am start -W -n "$APP/.MainActivity"
sees 'Today’s card'; tap Learn; sees '1 of 40 cards read'
# Android has the reminder in its list of alarms. Fire it now and open the card from the notification.
adb shell dumpsys alarm | grep -q "$APP.REMIND" && echo 'The reminder is set'
adb root >/dev/null; sleep 4; adb wait-for-device
adb shell am broadcast -a "$APP.REMIND" -n "$APP/.DailyReceiver" >/dev/null; sleep 3
adb shell dumpsys notification --noredact | grep -q "pkg=$APP" && echo 'The notification is shown'
adb shell cmd statusbar expand-notifications; sleep 2; shot notification
title=$(adb shell dumpsys notification --noredact | grep -A40 "pkg=$APP" | grep -oE 'android.title=String \([^)]*\)' | head -1 | sed -E 's/.*\((.*)\)/\1/'); echo "Today: $title"
tap "$title"; sees 'In simple words'; shot fromnotification; adb shell input keyevent BACK
# The daily plan. A card that was read before still gets its day, and the reminder then speaks of the fact alone.
sees 'Search a word'; adb shell input keyevent BACK; sees 'See the plan'; tap 'See the plan'; sees 'What would you like each day'; tap 'Start the plan'; sees '0 of 40 days done'; shot plan
adb shell input keyevent BACK; sees 'Day 1 of 40'; tap 'Mark today’s card as read'; sees 'Tomorrow: Your own path'; shot plantoday
adb shell am broadcast -a "$APP.REMIND" -n "$APP/.DailyReceiver" >/dev/null; sleep 3; adb shell dumpsys notification --noredact | grep -q 'Your fact for today' && echo 'The reminder follows the plan'
# A short fact opens, with its button for questions.
tap Learn; sees 'Search a word'; tap Facts; sees 'To read 549'; tap Body; sees 'Who has more bones'; tap 'Who has more bones: a baby or an adult.'; sees 'Ask about this fact'; shot factopen; tap 'Ask about this fact'; sees 'Connect a free AI model first'; shot factask
adb shell input keyevent BACK; sees 'Who has more bones'; adb shell input keyevent BACK
# The home screen widget. Home screens differ, so this part only takes pictures.
sees 'Search a word'; tap Settings; sees 'Text size'; adb shell input swipe $((W / 2)) $((H * 3 / 4)) $((W / 2)) $((H / 5)) 400; sleep 1
if tap 'Add the widget'; then sleep 3; shot addwidget; tap 'Add to home screen' || tap 'Add automatically' || true; sleep 3; adb shell input keyevent HOME; sleep 3; shot home; fi || true
if adb logcat -d | grep -E "FATAL EXCEPTION|ANR in $APP"; then adb logcat -d | grep -A25 'FATAL EXCEPTION'; exit 1; fi
echo 'The app opens and works'
