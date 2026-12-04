#!/usr/bin/env bash
# Task 1: build ผ่าน + ตัวตรวจ 16 KB ทำงานถูก
set -euo pipefail
cd "$(dirname "$0")/../.."
./gradlew assembleDebug -q
test -f app/build/outputs/apk/debug/app-debug.apk
tools/tests/check-16kb-test.sh
