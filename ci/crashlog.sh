#!/usr/bin/env bash
# What the emulator recorded about the app when a test run failed.
adb logcat -d -b all -v threadtime > /tmp/all.log
start=$(grep -n "TestRunner: started" /tmp/all.log | head -n 1 | cut -d: -f1)
echo "=== app and crash lines"
if [ -z "$start" ]; then tail -n 300 /tmp/all.log; exit 0; fi
tail -n +"$start" /tmp/all.log |
  grep -E "TestRunner|FATAL|Fatal signal|OutOfMemory|StackOverflow|AndroidRuntime|qavelyth| art |lowmemorykiller|DEBUG   :|libc |Exception|^.*at |am_crash|am_proc_died|am_kill|am_anr" |
  grep -vE "RilRequest|ZygoteInit|RuntimeInit|Chimera" | head -n 160
echo "=== memory"
tail -n +"$start" /tmp/all.log | grep -E "Killing '.*qavelyth|Killing '.*app\.debug|Out of memory|Killed process|anon-rss|Process com\.qavelyth|am_proc_died.*qavelyth" | head -n 20
