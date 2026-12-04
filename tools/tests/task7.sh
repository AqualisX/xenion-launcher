#!/usr/bin/env bash
# Task 7 (ส่วน Rust): ชุดทดสอบทั้งหมดของ core + APK ผ่าน 16 KB และมี JNI exitMessage
set -euo pipefail
cd "$(dirname "$0")/../.."
cargo test -p xenion-core
./gradlew assembleDebug -q
apk=app/build/outputs/apk/debug/app-debug.apk
tools/check-16kb.sh "$apk"
tmp="$(mktemp -d)"; unzip -q -o "$apk" 'lib/arm64-v8a/libxenion_core.so' -d "$tmp"
llvm-nm -D "$tmp/lib/arm64-v8a/libxenion_core.so" | grep -q 'Java_com_xenoorigin_xenion_core_XenionCore_exitMessage'
echo "TASK7 OK"
