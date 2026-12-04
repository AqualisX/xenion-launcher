#!/usr/bin/env bash
# รอบแก้ผลรีวิว: ชุดทดสอบ Rust ทั้งหมด + APK ผ่าน 16 KB + manifest กัน recreate ตอนหมุนจอ
set -euo pipefail
cd "$(dirname "$0")/../.."
cargo test -p xenion-core
cargo test -p xenion-core --test download_verify -- --ignored
./gradlew assembleDebug -q
apk=app/build/outputs/apk/debug/app-debug.apk
tools/check-16kb.sh "$apk"
tmp="$(mktemp -d)"; unzip -q -o "$apk" 'lib/arm64-v8a/libxenion_core.so' -d "$tmp"
for fn in coreVersion ensureJre downloadGame exitMessage; do
  llvm-nm -D "$tmp/lib/arm64-v8a/libxenion_core.so" | grep -q "Java_com_xenoorigin_xenion_core_XenionCore_$fn"
done
"${ANDROID_HOME:?}/build-tools/34.0.0/aapt2" dump xmltree --file AndroidManifest.xml "$apk" | grep -q 'configChanges'
echo "REVIEW-FIXES OK"
