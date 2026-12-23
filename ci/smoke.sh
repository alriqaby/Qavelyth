#!/usr/bin/env bash
# Install the built APK on the emulator, launch it, and fail if it is not alive afterwards.
set -euo pipefail
PKG=com.qavelyth.app.debug
adb install apk/app-debug.apk
adb logcat -c || echo "note: could not clear the emulator log, continuing"
adb shell am start -W -n "$PKG/com.qavelyth.app.MainActivity"
sleep 15
adb exec-out screencap -p > "screen-api$1.png"
adb logcat -d -b crash > crash.log
if grep -q com.qavelyth.app crash.log; then
  cat crash.log
  echo "::error::The app crashed after launch"
  exit 1
fi
adb shell pidof "$PKG" || { echo "::error::The app is not running"; exit 1; }
echo "Install and launch OK on API $1"
