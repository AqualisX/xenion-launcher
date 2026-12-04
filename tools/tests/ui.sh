#!/usr/bin/env bash
# หน้าแอป (Compose): unit test ของตรรกะ UI + ชุดทดสอบ Rust + APK ผ่าน 16 KB, แนวนอน, มีฟอนต์และ license
set -euo pipefail
cd "$(dirname "$0")/../.."
cargo test -p xenion-core
./gradlew testDebugUnitTest assembleDebug -q
apk=app/build/outputs/apk/debug/app-debug.apk
tools/check-16kb.sh "$apk"
# เก็บผลไว้ก่อนแล้วค่อย grep (กัน SIGPIPE + pipefail ทำให้สคริปต์ล้มทั้งที่เจอ)
manifest="$("${ANDROID_HOME:?}/build-tools/34.0.0/aapt2" dump xmltree --file AndroidManifest.xml "$apk")"
listing="$(unzip -l "$apk")"
grep -q 'screenOrientation' <<<"$manifest"
grep -q 'res/font/pixelify_sans_bold.ttf' <<<"$listing"
grep -q 'assets/licenses/OFL-pixelifysans.txt' <<<"$listing"
grep -q 'assets/licenses/OFL-inter.txt' <<<"$listing"
echo "UI OK"
