#!/usr/bin/env python3
"""ไอคอน Xenion แบบพิกเซล (สไตล์ Minecraft): ก้อนตัว X หนาๆ ด้านข้างยื่นลงล่างเป็นก้อน 3D แบบบล็อก
หน้าตัวอักษรไล่เขียว emerald เป็นแถบสี (ไม่ไล่ลื่น) มีจุดลายแบบบล็อก ขอบดำ 1 พิกเซล และประกายพิกเซล 3 เส้น บนพื้นเกือบดำ
(ตัว X ทรงเดียวกับ X_ROWS ใน ui/Brand.kt แต่หนากว่า)
วาดบนตาราง แล้วขยายแบบ NEAREST ให้ขอบพิกเซลคม

ใช้: gen_icon.py <res_dir> [preview.png]
เขียน: drawable-nodpi/ic_launcher_foreground.png, ic_launcher_monochrome.png (adaptive icon),
       drawable/ic_launcher_background.xml, mipmap-xxxhdpi/ic_launcher.png (Android 7), drawable-nodpi/logo_mark.png"""
import random, sys, pathlib
from PIL import Image, ImageDraw

res = pathlib.Path(sys.argv[1])
H = lambda h: tuple(int(h.lstrip('#')[i:i + 2], 16) for i in (0, 2, 4))
BG = H("0B0D0F")
OUT = H("06100A")
HI, L1, L2, L3, L4 = H("D2FFB0"), H("8DE565"), H("5CC845"), H("43A936"), H("2F8A2B")
SIDE, SIDE2, SEAM = H("1D5E20"), H("123F16"), H("0C2C10")
SPARK = H("D8FF6E")

# ตัว X วาดเองทีละแถว (แขนหนา 4 พิกเซล ขั้นบันไดทีละ 1) — อ่านง่ายตอนขนาดเล็ก
X_ROWS = [
    "XXXX......XXXX",
    "XXXXX....XXXXX",
    ".XXXXX..XXXXX.",
    "..XXXXXXXXXX..",
    "...XXXXXXXX...",
    "....XXXXXX....",
    "....XXXXXX....",
    "...XXXXXXXX...",
    "..XXXXXXXXXX..",
    ".XXXXX..XXXXX.",
    "XXXXX....XXXXX",
    "XXXX......XXXX",
]
S = len(X_ROWS[0])
OX, OY = 6, 7
face = {(OX + x, OY + y) for y, row in enumerate(X_ROWS) for x, ch in enumerate(row) if ch == "X"}
DEPTH = 3              # ด้านข้างของก้อน: ยื่นลงล่าง 3 พิกเซล แบบหน้าข้างของบล็อก
side = set()
for (x, y) in face:
    for i in range(1, DEPTH + 1):
        if (x, y + i) not in face: side.add((x, y + i))
body = face | side
outline = {(x + dx, y + dy) for (x, y) in body for dx in (-1, 0, 1) for dy in (-1, 0, 1)} - body

# ประกาย 3 เส้น มุมขวาบน
spark = set()
sx, sy = OX + S, OY - 1
spark |= {(sx, sy - 2), (sx, sy - 3), (sx, sy - 4)}              # ขึ้น
spark |= {(sx + 2, sy - 1), (sx + 3, sy - 2)}                    # ทแยง
spark |= {(sx + 3, sy + 1), (sx + 4, sy + 1), (sx + 5, sy + 1)}  # ขวา
spark_out = {(x + dx, y + dy) for (x, y) in spark for dx in (-1, 0, 1) for dy in (-1, 0, 1)} - spark - body

rnd = random.Random(11)
px = {}
fy0 = min(y for _, y in face); fy1 = max(y for _, y in face)
for p in outline: px[p] = OUT
SPARK_OUT = OUT + (1,)  # สีเดียวกับขอบ แต่แยกไว้ให้แอปรู้ว่าเป็นส่วนของประกาย
for p in spark_out: px[p] = SPARK_OUT
for (x, y) in side:
    # ข้างก้อน: ตะเข็บเข้มติดหน้าตัวอักษร, ส่วนล่างของข้างเข้มกว่า
    d = next(i for i in range(1, DEPTH + 1) if (x, y - i) in face)
    c = SIDE if d == 1 else SIDE2 if d == DEPTH else H("17501B")
    if (x - 1, y) not in body or (x + 1, y) not in body: c = SEAM if c != SIDE else SIDE2
    px[(x, y)] = c
for (x, y) in face:
    t = (y - fy0) / max(1, fy1 - fy0)
    c = L1 if t < 0.22 else L2 if t < 0.55 else L3 if t < 0.85 else L4
    if (x, y - 1) not in face: c = HI if t < 0.6 else L1                                       # ขอบรับแสงด้านบน
    elif (x - 1, y) not in face: c = L1 if t < 0.55 else L2                                    # ขอบซ้ายสว่าง
    elif (x, y + 1) not in face or (x + 1, y) not in face: c = L4                              # ขอบล่าง/ขวาเข้ม
    elif rnd.random() < 0.10: c = L1 if c in (L2, L3) else L3                                  # ลายจุดแบบบล็อก
    px[(x, y)] = c
for p in spark: px[p] = SPARK

xs = [x for x, _ in px]; ys = [y for _, y in px]
x0, x1, y0, y1 = min(xs), max(xs), min(ys), max(ys)
art = Image.new("RGBA", (x1 - x0 + 1, y1 - y0 + 1), (0, 0, 0, 0))
for (x, y), c in px.items(): art.putpixel((x - x0, y - y0), c[:3] + (255,))
cells = [(x - x0, y - y0) for (x, y) in px]

# ---- ตารางพิกเซลเดียวกันให้โลโก้ในแอป (ui/MarkPixels.kt) จะได้ตรงกับไอคอนทุกพิกเซล
pal = []
for c in px.values():
    if c not in pal: pal.append(c)
pal.sort(key=lambda c: (c in (SPARK, SPARK_OUT), c))
CH = "abcdefghijklmnopqrstuvwxyz"
rows = []
for y in range(y0, y1 + 1):
    rows.append("".join(CH[pal.index(px[(x, y)])] if (x, y) in px else "." for x in range(x0, x1 + 1)))
kt = res.parent / "kotlin/com/xenoorigin/xenion/ui/MarkPixels.kt"
kt.write_text(
    "package com.xenoorigin.xenion.ui\n\n"
    "// สร้างโดย art/gen_icon.py: อย่าแก้ด้วยมือ — ตารางพิกเซลของก้อน X (ตรงกับไอคอนแอป)\n"
    "internal object MarkPixels {\n"
    "    /** สี ARGB ของตัวอักษร a, b, c, … ใน [ROWS] */\n"
    "    val PALETTE = longArrayOf(" + ", ".join("0xFF%02X%02X%02X" % c[:3] for c in pal) + ")\n"
    "    /** ตัวอักษรตั้งแต่ตัวนี้ขึ้นไป = ประกาย (โผล่ทีหลังในฉากเปิดแอป) */\n"
    "    const val SPARK_FROM = '" + CH[min(pal.index(SPARK), pal.index(SPARK_OUT))] + "'\n"
    "    val ROWS = listOf(\n" + "".join('        "%s",\n' % r for r in rows) + "    )\n}\n")
cw, ch = art.size

def placed(size, radius_px):
    """ขยายเป็นจำนวนเต็มเท่าที่ใหญ่สุดที่ทุกพิกเซลยังอยู่ในวงกลมรัศมี radius_px รอบกลางภาพ แล้ววางกลาง"""
    def far(n):
        ox, oy = (size - cw * n) // 2, (size - ch * n) // 2
        return max(((ox + (x + dx) * n - size / 2) ** 2 + (oy + (y + dy) * n - size / 2) ** 2) ** 0.5
                   for (x, y) in cells for dx in (0, 1) for dy in (0, 1))
    k = 1
    while far(k + 1) <= radius_px: k += 1
    big = art.resize((cw * k, ch * k), Image.NEAREST)
    can = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    can.paste(big, ((size - big.width) // 2, (size - big.height) // 2), big)
    return can

# ---- adaptive icon 108dp = 432px; ตัวเรียกแอปตัดเหลือวงกลม 66dp ตรงกลางได้
fg = placed(432, 432 * 33 / 108 * 0.98)
(res / "drawable-nodpi").mkdir(exist_ok=True)
fg.save(res / "drawable-nodpi/ic_launcher_foreground.png")
mono = Image.new("RGBA", fg.size, (0, 0, 0, 0))
mono.paste((255, 255, 255, 255), (0, 0), fg.split()[3])
mono.save(res / "drawable-nodpi/ic_launcher_monochrome.png")
for old in ("drawable/ic_launcher_foreground.xml", "drawable/ic_launcher_monochrome.xml"):
    (res / old).unlink(missing_ok=True)
(res / "drawable/ic_launcher_background.xml").write_text(
    '<?xml version="1.0" encoding="utf-8"?>\n<!-- สร้างโดย art/gen_icon.py: อย่าแก้ด้วยมือ -->\n'
    '<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">\n'
    '    <solid android:color="#FF0B0D0F"/>\n</shape>\n')

# ---- ไอคอนแบบเก่า (Android 7): สี่เหลี่ยมมุมมนสีดำ + ก้อน X
def legacy(size):
    im = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(im).rounded_rectangle([0, 0, size - 1, size - 1], radius=size * 0.22, fill=BG + (255,))
    e = placed(size, size * 0.47)
    im.paste(e, (0, 0), e)
    return im

legacy(192).save(res / "mipmap-xxxhdpi/ic_launcher.png")
legacy(256).save(res / "drawable-nodpi/logo_mark.png")
if len(sys.argv) > 2:
    prev = Image.new("RGB", (1100, 420), (32, 34, 38))
    big = legacy(360); prev.paste(big, (30, 30), big)
    for i, r in enumerate((130, 60)):
        tile = Image.new("RGBA", (260, 260), BG + (255,))
        f2 = fg.resize((int(260 * 108 / 72),) * 2, Image.NEAREST); o = (260 - f2.width) // 2
        tile.paste(f2, (o, o), f2)
        m = Image.new("L", (260, 260), 0); ImageDraw.Draw(m).rounded_rectangle([0, 0, 259, 259], r, fill=255)
        prev.paste(tile, (430 + i * 300, 80), m)
    prev.save(sys.argv[2])
print("ok", art.size)
