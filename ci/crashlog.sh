#!/usr/bin/env bash
# What the emulator recorded about the app when a test run failed.
adb logcat -d -b all > /tmp/all.log
echo "=== app and crash lines"
grep -nE "FATAL|Fatal signal|OutOfMemory|StackOverflow|E AndroidRuntime|E art |lowmemorykiller|Process com\.qavelyth|Crash of app|DEBUG   :|Exception: |at com\.qavelyth|am_crash|am_proc_died|am_kill|am_anr|TestRunner" /tmp/all.log | grep -v "ZygoteInit\|RuntimeInit" | head -n 200
