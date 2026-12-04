#!/usr/bin/env bash
# ตรวจว่า .so ทุกไฟล์ใน APK มี LOAD segment alignment >= 0x4000 (16 KB)
# ใช้: tools/check-16kb.sh path/to/app.apk   → exit 0 = ผ่าน, exit 1 = มีไฟล์ที่ไม่ผ่าน
set -euo pipefail
apk="${1:?usage: check-16kb.sh <apk>}"
readelf_bin="$(command -v llvm-readelf || true)"
if [ -z "$readelf_bin" ] && [ -n "${ANDROID_NDK_HOME:-}" ]; then
  readelf_bin="$(ls "$ANDROID_NDK_HOME"/toolchains/llvm/prebuilt/*/bin/llvm-readelf 2>/dev/null | head -1 || true)"
fi
[ -z "$readelf_bin" ] && readelf_bin="$(command -v readelf)"
tmp="$(mktemp -d)"; trap 'rm -rf "$tmp"' EXIT
unzip -q -o "$apk" 'lib/*' -d "$tmp" 2>/dev/null || { echo "ไม่พบไฟล์ lib/ ใน APK"; exit 1; }
exempt_file="$(dirname "$0")/16kb-exempt.txt"
is_exempt() { [ -f "$exempt_file" ] && grep -qxF "$1" <(grep -v '^#' "$exempt_file"); }
bad=0; n=0; skipped=0
while IFS= read -r so; do
  n=$((n+1))
  if is_exempt "$(basename "$so")"; then skipped=$((skipped+1)); continue; fi
  # คอลัมน์สุดท้ายของบรรทัด LOAD คือ alignment
  while read -r align; do
    if [ "$((align))" -lt 16384 ]; then echo "ผิด: ${so#"$tmp"/} align=$align"; bad=1; fi
  done < <("$readelf_bin" -lW "$so" | awk '$1=="LOAD"{print $NF}')
done < <(find "$tmp/lib" -name '*.so')
[ "$n" -eq 0 ] && { echo "ไม่มี .so ให้ตรวจ"; exit 1; }
[ "$skipped" -gt 0 ] && echo "ข้าม: $skipped ไฟล์ของเครื่องยนต์ (ดู tools/16kb-exempt.txt)"
[ "$bad" -eq 0 ] && echo "ผ่าน: $((n-skipped)) ไฟล์ .so จัดตำแหน่ง 16 KB" || exit 1
