#!/usr/bin/env python3
"""ภาพแบนเนอร์เริ่มต้นของหน้า Home (ผู้ใช้เปลี่ยนเป็นรูปของตัวเองได้)
ฉากพิกเซลกลางคืนโทน emerald: ฟ้าไล่เป็นขั้น ดาว พระจันทร์เหลี่ยม เนินเขาซ้อน 3 ชั้น ต้นไม้บล็อก
ซ้ายล่างมืดไว้ให้ตัวหนังสือขาวอ่านง่าย, ขวาล่างมีพื้นหญ้าให้ Steve ยืน
วาดที่ 320x180 แล้วแอปขยายแบบไม่เบลอ (FilterQuality.None)

ใช้: gen_banner.py <res_dir> [preview.png]"""
import math, random, sys, pathlib
from PIL import Image

W, H = 320, 180
img = Image.new("RGB", (W, H))
px = img.load()
rnd = random.Random(20)

def hexc(h):
    h = h.lstrip("#"); return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))

# ---- ฟ้า: ไล่เป็นแถบ (ไม่ไล่ลื่น) จากน้ำเงินเข้มด้านบนเป็นเขียวหม่นใกล้ขอบฟ้า
SKY = [hexc(c) for c in ("#0B1016", "#0D141B", "#101A20", "#122025", "#152829", "#18302D", "#1C3830")]
for y in range(H):
    band = min(len(SKY) - 1, int(y / 118 * len(SKY)))
    for x in range(W):
        # ขอบแถบหยักเป็นพิกเซลเล็กน้อย กันเส้นตรงดูแข็ง
        b = band
        if (y % 17) == 16 and (x // 2 + y) % 3 == 0: b = min(len(SKY) - 1, band + 1)
        px[x, y] = SKY[b]

# ---- ดาว
for _ in range(70):
    x, y = rnd.randrange(W), rnd.randrange(90)
    c = rnd.choice(["#5E7F78", "#8FB3A8", "#C9E6DA"])
    px[x, y] = hexc(c)
    if rnd.random() < 0.12 and 0 < x < W - 1 and 0 < y:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)): px[x + dx, y + dy] = hexc("#4C6A63")

# ---- พระจันทร์เหลี่ยม (ขวาบน) ขอบเข้ม 1 พิกเซล
mx, my, ms = 232, 22, 16
for y in range(my - 1, my + ms + 1):
    for x in range(mx - 1, mx + ms + 1): px[x, y] = hexc("#1A2A2C")
for y in range(my, my + ms):
    for x in range(mx, mx + ms):
        c = "#E6F2D8"
        if (x - mx, y - my) in {(4, 4), (5, 4), (4, 5), (10, 9), (11, 9), (11, 10), (6, 11), (7, 11)}: c = "#C6D8BC"
        if y == my + ms - 1 or x == mx + ms - 1: c = "#BFD1B4"
        px[x, y] = hexc(c)

# ---- เนินเขา 3 ชั้น (ไกล → ใกล้) เป็นขั้นบันไดทุก 4 พิกเซลแบบบล็อก
def ridge(base, amp, freq, phase, step=4):
    out = []
    for x in range(0, W, step):
        h = base - amp * (0.55 * math.sin(x * freq + phase) + 0.3 * math.sin(x * freq * 2.3 + phase * 1.7) + 0.15 * math.sin(x * freq * 5.1))
        out += [int(h) // 2 * 2] * step
    return out[:W]

# ---- แถบแสงเหนือ (aurora) สีเขียวเป็นขั้น 3 ระดับ วางทับฟ้าแบบผสมสี
AUR = [(0.10, (40, 120, 80)), (0.18, (60, 170, 100)), (0.28, (90, 210, 130))]
for x in range(W):
    cy = 44 + 14 * math.sin(x * 0.021 + 0.6) + 6 * math.sin(x * 0.053)
    thick = 10 + 5 * math.sin(x * 0.034 + 1.3)
    for y in range(int(cy - thick), int(cy + thick)):
        if not 0 <= y < H: continue
        d = abs(y - cy) / thick
        lvl = 2 if d < 0.25 else 1 if d < 0.6 else 0
        if lvl == 0 and (x + y) % 2: continue  # ขอบนอกเป็นตาราง dither
        a, c = AUR[lvl]
        a *= 0.55 + 0.45 * (0.5 + 0.5 * math.sin(x * 0.012 + 2.0))
        r, g, b = px[x, y]
        px[x, y] = (int(r + (c[0] - r) * a), int(g + (c[1] - g) * a), int(b + (c[2] - b) * a))

layers = [
    (ridge(112, 16, 0.018, 0.4), "#1F4339", "#2A5747"),
    (ridge(128, 14, 0.024, 2.1), "#163329", "#21493A"),
    (ridge(146, 10, 0.03, 4.0), "#0E231B", "#183A2B"),
]
for top, body, rim in layers:
    for x in range(W):
        for y in range(max(0, top[x]), H):
            px[x, y] = hexc(rim if y < top[x] + 2 else body)

# ---- ต้นไม้บล็อกบนเนินกลาง (ใบเป็นก้อน 2 ชั้น ลำต้น 2 พิกเซล)
def tree(x, ground, s=1):
    lw = 10 * s
    for y in range(ground - 6 * s, ground):
        for dx in range(2 * s): px[x + 4 * s + dx, y] = hexc("#2A1F17")
    for y in range(ground - 16 * s, ground - 6 * s):
        for dx in range(lw):
            c = "#245934" if (dx + y) % 5 else "#2F6E40"
            px[x + dx, y] = hexc(c)
    for y in range(ground - 20 * s, ground - 16 * s):
        for dx in range(2 * s, lw - 2 * s): px[x + dx, y] = hexc("#3A8A4C" if y == ground - 20 * s else "#2F6E40")

mid = layers[1][0]
for tx in (24, 58, 150, 178, 262):
    tree(tx, mid[tx + 5] + 1)

# ---- พื้นหญ้าด้านหน้า (เต็มความกว้าง) ชั้นหญ้า + ดิน มีลายพิกเซลคงที่
G0 = 160
for x in range(W):
    for y in range(G0, H):
        d = y - G0
        if d < 3 + (1 if (x * 7) % 5 == 0 else 0):
            c = rnd.choice(["#2F6B2A", "#357A2F", "#2A6026"])
        else:
            c = rnd.choice(["#2B2018", "#33261C", "#261C15"])
        px[x, y] = hexc(c)

# ---- ยอดหญ้าและดอกไม้เล็กๆ บนขอบพื้น
for x in range(0, W, 3):
    if rnd.random() < 0.35: px[x, G0 - 1] = hexc("#3F8A35")
for x in (196, 214, 241, 288, 303):
    px[x, G0 - 2] = hexc(rnd.choice(["#E8D44D", "#E05A5A", "#E6F2D8"])); px[x, G0 - 1] = hexc("#2F6B2A")

# ---- หิ่งห้อย emerald จุดเล็กๆ บางจุด
for _ in range(9):
    x, y = rnd.randrange(150, W - 10), rnd.randrange(120, 156)
    px[x, y] = hexc("#7BE36A")

# ---- มุมซ้ายล่างมืดลงเป็นขั้น (ให้ตัวหนังสือขาวอ่านง่าย) — คูณสีแบบทีละแถบ ไม่ไล่ลื่น
for y in range(H):
    for x in range(W):
        k = 1.0
        fx = 1 - x / (W * 0.62)
        fy = (y - H * 0.35) / (H * 0.65)
        t = max(0.0, min(1.0, fx)) * max(0.0, min(1.0, fy))
        BAYER = ((0, 8, 2, 10), (12, 4, 14, 6), (3, 11, 1, 9), (15, 7, 13, 5))
        q = t * 4
        lvl = int(q) + (1 if (q - int(q)) * 16 > BAYER[y % 4][x % 4] else 0)
        k -= min(lvl, 4) / 4 * 0.5
        r, g, b = px[x, y]
        px[x, y] = (int(r * k), int(g * k), int(b * k))

res = pathlib.Path(sys.argv[1])
img.save(res / "drawable-nodpi/banner_default.png")
if len(sys.argv) > 2:
    img.resize((W * 4, H * 4), Image.NEAREST).save(sys.argv[2])
print("ok")
