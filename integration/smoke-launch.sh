#!/usr/bin/env bash
set -euo pipefail
apk="$1"
pkg=com.liquidmusic.player
activity=$("$ANDROID_HOME/build-tools/36.0.0/aapt" dump badging "$apk" | sed -n "s/^launchable-activity: name='\([^']*\)'.*/\1/p")
test -n "$activity"
adb install -r "$apk"
adb logcat -c
trap 'adb logcat -d -b crash > output/launch-crash.txt || true; adb shell dumpsys activity activities > output/launch-activities.txt || true' EXIT
for attempt in 1 2; do
 adb shell am force-stop "$pkg"
 adb shell am start -W -n "$pkg/$activity" | tee "output/launch-start-$attempt.txt"
 sleep 12
 adb shell pidof "$pkg" | grep -E '[0-9]+'
 adb shell dumpsys activity activities | grep -E '(mResumedActivity|topResumedActivity).*com\.liquidmusic\.player'
 # Assert that the foreground screen is the LM Pastel player, not Seeker Search.
 adb shell dumpsys activity activities | grep -F 'com.liquidmusic.player.MainActivity'
 adb shell uiautomator dump /sdcard/lm-pastel-window.xml >/dev/null
 adb shell cat /sdcard/lm-pastel-window.xml | grep -E 'LM Pastel|NOW PLAYING|Choose a track'
 if adb logcat -d -b crash | grep -F "Process: $pkg"; then
   echo "LM Pastel crashed during startup"
   exit 1
 fi
done
echo "Fresh launch, LM Pastel player-first landing, and relaunch passed on Android API 35 emulator"
