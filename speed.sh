A=io.github.vishalrajpurohit98.ashvattha
sleep 60
for round in 1 2 3; do for v in old new; do
  adb uninstall $A >/dev/null 2>&1; adb install $v/*.apk >/dev/null; sleep 5
  one() { adb shell am force-stop $A; sleep 3; adb shell am start -W -n $A/.MainActivity | grep TotalTime | grep -oE '[0-9]+'; }
  first=$(one); sleep 8; l=''; for _ in 1 2 3 4 5 6; do l="$l $(one)"; sleep 1; done
  echo "RESULT $round $v first $first then$l"
  adb shell cmd package compile -m speed-profile -f $A >/dev/null; l=''; for _ in 1 2 3 4 5 6; do l="$l $(one)"; sleep 1; done
  echo "RESULT $round $v prepared$l"
done; done
