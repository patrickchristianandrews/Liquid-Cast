#!/usr/bin/env bash
set -euo pipefail
apk="$1"
pkg=com.liquidmusic.player.tv
adb install -r "$apk"
adb logcat -c
adb shell settings put global hide_error_dialogs 1
trap 'adb logcat -d -b crash > output/launch-crash.txt || true; adb shell dumpsys activity activities > output/launch-activities.txt || true' EXIT
adb shell getprop ro.build.characteristics | tee output/TV-EMULATOR.txt
grep -Ei 'tv|television' output/TV-EMULATOR.txt
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER -p "$pkg" | tee output/TV-LAUNCHER.txt
grep -F "$pkg/" output/TV-LAUNCHER.txt
for attempt in 1 2; do
  adb shell am force-stop "$pkg"
  adb shell am start -W -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER -p "$pkg" | tee "output/launch-start-$attempt.txt"
  sleep 12
  adb shell pidof "$pkg" | grep -E '[0-9]+'
  adb shell dumpsys activity activities | grep -E "(mResumedActivity|topResumedActivity).*com\.liquidmusic\.player\.tv"
  adb shell input keyevent KEYCODE_DPAD_RIGHT
  adb shell input keyevent KEYCODE_DPAD_LEFT
  adb shell input keyevent KEYCODE_DPAD_DOWN
  adb exec-out screencap -p > "output/screen-$attempt.png"
  if adb logcat -d -b crash | grep -F "Process: $pkg"; then echo "LM Pastel TV crashed"; exit 1; fi
done
echo "Android TV launcher, start/relaunch, and D-pad input smoke checks passed."
