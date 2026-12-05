#!/usr/bin/env python3
"""ไอคอน Xenion แบบปุ่มพิกเซล (ตาม Xenion_Rounded_Pixel_Button_Spec.md):
ตัว X พิกเซลสีขาวบนก้อน emerald มีเส้นสว่างด้านบน ขอบล่างเข้ม และจุดแสง 3x3 สองจุด ไม่มีไล่สี ไม่มีแสงฟุ้ง
รูปทรง X ต้องตรงกับ X_ROWS ใน ui/Brand.kt

ใช้: gen_icon.py <res_dir>   (เขียน vector ของ adaptive icon + PNG สำหรับ Android 7)"""
import random, sys, pathlib
from PIL import Image, ImageDraw

X_ROWS = [
    "XX......XX",
    "XXX....XXX",
    ".XXX..XXX.",
    "..XXXXXX..",
    "...XXXX...",
    "...XXXX...",
    "..XXXXXX..",
    ".XXX..XXX.",
    "XXX....XXX",
    "XX......XX",
]
BASE, TOP, LIP, OUTLINE, WHITE = "#3E9C35", "#63C754", "#25641F", "#0E1012", "#FFFFFF"

res = pathlib.Path(sys.argv[1])

# ---------------------------------------------------------------- adaptive icon (viewport 108, เห็นจริง 18..90)
CELL = 4.4
X0 = 54 - 5 * CELL
Y0 = 52 - 5 * CELL

def x_path(dx=0.0, dy=0.0):
    parts = []
    for r, row in enumerate(X_ROWS):
        for c, ch in enumerate(row):
            if ch == "X":
                x, y = X0 + c * CELL + dx, Y0 + r * CELL + dy
                parts.append(f"M{x:.2f},{y:.2f}h{CELL}v{CELL}h-{CELL}z")
    return "".join(parts)

def vector(body):
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            '<!-- สร้างโดย art/gen_icon.py: อย่าแก้ด้วยมือ -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n'
            + body + '</vector>\n')

rnd = random.Random(7)
grain = []
for gy in range(18, 90, 3):
    for gx in range(18, 90, 3):
        v = rnd.random()
        if v < 0.10: grain.append((gx, gy, "#0F000000"))
        elif v < 0.16: grain.append((gx, gy, "#0DFFFFFF"))
bg = f'    <path android:pathData="M0,0h108v108h-108z" android:fillColor="{BASE}"/>\n'
for gx, gy, col in grain:
    bg += f'    <path android:pathData="M{gx},{gy}h3v3h-3z" android:fillColor="{col}"/>\n'
bg += f'    <path android:pathData="M0,18h108v3h-108z" android:fillColor="{TOP}"/>\n'
bg += f'    <path android:pathData="M0,80h108v28h-108z" android:fillColor="{LIP}"/>\n'
(res / "drawable/ic_launcher_background.xml").write_text(vector(bg))

fg = f'    <path android:pathData="{x_path(0, CELL * 0.75)}" android:fillColor="#73000000"/>\n'
fg += f'    <path android:pathData="{x_path()}" android:fillColor="{WHITE}"/>\n'
(res / "drawable/ic_launcher_foreground.xml").write_text(vector(fg))
(res / "drawable/ic_launcher_monochrome.xml").write_text(
    vector(f'    <path android:pathData="{x_path()}" android:fillColor="#FFFFFFFF"/>\n'))

# ---------------------------------------------------------------- PNG: ก้อนปุ่มเต็ม (ขอบ obsidian มุมมน) บนพื้นใส
def tile(size):
    u = size / 16.0  # ตาราง 16 ช่อง เหมือน drawMark ใน Brand.kt
    S = 4
    big = Image.new("RGBA", (size * S, size * S), (0, 0, 0, 0))
    d = ImageDraw.Draw(big)
    U = u * S
    rad = 2.5 * U
    d.rounded_rectangle([0, 0, 16 * U - 1, 16 * U - 1], rad, fill=OUTLINE)
    inner = Image.new("RGBA", big.size, (0, 0, 0, 0))
    di = ImageDraw.Draw(inner)
    di.rectangle([U, U, 15 * U, 15 * U], fill=BASE)
    g = random.Random(3)
    for gy in range(16):
        for gx in range(16):
            v = g.random()
            if v < 0.12: di.rectangle([gx * U, gy * U, (gx + 0.5) * U, (gy + 0.5) * U], fill="#3A9132")
    di.rectangle([U, U, 15 * U, 1.75 * U], fill=TOP)
    di.rectangle([U, 13 * U, 15 * U, 15 * U], fill=LIP)
    mask = Image.new("L", big.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([U, U, 15 * U, 15 * U], 1.6 * U, fill=255)
    big.paste(inner, (0, 0), mask)
    d = ImageDraw.Draw(big)
    for r, row in enumerate(X_ROWS):
        for c, ch in enumerate(row):
            if ch == "X":
                x, y = (3 + c) * U, (2.5 + r) * U
                d.rectangle([x, y + 0.6 * U, x + U, y + 1.6 * U], fill="#1E4F19")
    for r, row in enumerate(X_ROWS):
        for c, ch in enumerate(row):
            if ch == "X":
                x, y = (3 + c) * U, (2.5 + r) * U
                d.rectangle([x, y, x + U, y + U], fill=WHITE)
    for gx in (2.0, 13.4):
        d.rectangle([gx * U, 2.2 * U, (gx + 0.6) * U, 2.8 * U], fill="#D9F0D6")
    return big.resize((size, size), Image.LANCZOS)

tile(192).save(res / "mipmap-xxxhdpi/ic_launcher.png")
tile(256).save(res / "drawable-nodpi/logo_mark.png")
tile(512).save(pathlib.Path(__file__).parent / "icon_preview.png")
print("ok")
