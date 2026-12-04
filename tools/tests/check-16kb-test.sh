#!/usr/bin/env bash
# ทดสอบ tools/check-16kb.sh: .so แบบ 4 KB ต้องไม่ผ่าน, แบบ 16 KB ต้องผ่าน
set -euo pipefail
here="$(cd "$(dirname "$0")/.." && pwd)"
ndk="${ANDROID_NDK_HOME:?ตั้ง ANDROID_NDK_HOME}"
cc="$(ls "$ndk"/toolchains/llvm/prebuilt/*/bin/aarch64-linux-android24-clang | head -1)"
tmp="$(mktemp -d)"   # โฟลเดอร์ชั่วคราวเล็กๆ ระบบจะล้างเอง
mkdir -p "$tmp/bad/lib/arm64-v8a" "$tmp/good/lib/arm64-v8a"
echo 'int f(void){return 1;}' > "$tmp/a.c"
"$cc" -shared -Wl,-z,max-page-size=4096  -o "$tmp/bad/lib/arm64-v8a/lib4k.so"   "$tmp/a.c"
"$cc" -shared -Wl,-z,max-page-size=16384 -o "$tmp/good/lib/arm64-v8a/lib16k.so" "$tmp/a.c"
(cd "$tmp/bad"  && zip -q ../bad.apk  lib/arm64-v8a/lib4k.so)
(cd "$tmp/good" && zip -q ../good.apk lib/arm64-v8a/lib16k.so)
if "$here/check-16kb.sh" "$tmp/bad.apk" >/dev/null; then echo "FAIL: 4 KB .so ผ่านทั้งที่ไม่ควร"; exit 1; fi
"$here/check-16kb.sh" "$tmp/good.apk" >/dev/null || { echo "FAIL: 16 KB .so ไม่ผ่านทั้งที่ควรผ่าน"; exit 1; }
echo "PASS: check-16kb.sh จับ 4 KB และยอมรับ 16 KB"
