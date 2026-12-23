#!/usr/bin/env bash
# Collect the screen pictures taken by the tests.
set -euo pipefail
mkdir -p shots
find app/build/outputs -name 'shot_*.jpg' -exec cp {} shots/ \;
ls -l shots
