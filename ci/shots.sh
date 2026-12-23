#!/usr/bin/env bash
# Collect the screen pictures taken by the tests; on one API level also print them into the log.
set -euo pipefail
mkdir -p shots
find app/build/outputs -name 'shot_*.jpg' -exec cp {} shots/ \;
ls -l shots
if [ "$1" = 35 ]; then
  for f in shots/*.jpg; do
    [ -e "$f" ] && echo "SHOT $(basename "$f") $(base64 -w0 "$f")"
  done
fi
