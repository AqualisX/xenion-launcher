#!/usr/bin/env bash
# Task 2: unit test ของ Rust core + APK มี libxenion_core.so ที่จัดตำแหน่ง 16 KB และมีฟังก์ชัน JNI
set -euo pipefail
cd "$(dirname "$0")/../.."
cargo test -p xenion-core
./gradlew assembleDebug -q
apk=app/build/outputs/apk/debug/app-debug.apk
unzip -l "$apk" | grep -q 'lib/arm64-v8a/libxenion_core.so'
tools/check-16kb.sh "$apk"
tmp="$(mktemp -d)"; unzip -q -o "$apk" 'lib/arm64-v8a/libxenion_core.so' -d "$tmp"
llvm-nm -D "$tmp/lib/arm64-v8a/libxenion_core.so" | grep -q 'Java_com_xenoorigin_xenion_core_XenionCore_coreVersion'
echo "TASK2 OK"
