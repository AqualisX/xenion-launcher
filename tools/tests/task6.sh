#!/usr/bin/env bash
# Task 6: ชุดทดสอบ Rust ทั้งหมด + ทดสอบกับ Mojang จริง (ignored) + APK ผ่าน 16 KB และมี JNI downloadGame
set -euo pipefail
cd "$(dirname "$0")/../.."
cargo test -p xenion-core
cargo test -p xenion-core --test download_verify -- --ignored
./gradlew assembleDebug -q
apk=app/build/outputs/apk/debug/app-debug.apk
tools/check-16kb.sh "$apk"
tmp="$(mktemp -d)"; unzip -q -o "$apk" 'lib/arm64-v8a/libxenion_core.so' -d "$tmp"
llvm-nm -D "$tmp/lib/arm64-v8a/libxenion_core.so" | grep -q 'Java_com_xenoorigin_xenion_core_XenionCore_downloadGame'
echo "TASK6 OK"
