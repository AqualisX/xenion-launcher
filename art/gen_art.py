#!/usr/bin/env python3
"""สร้างภาพพิกเซลของ Xenion เอง (ไม่ใช้ภาพจากเกม): ฉากหน้าแรก + ไอคอนแอป
ใช้: gen_art.py <out_dir>   → scene.png (422×195 พิกเซลศิลป์), icon_*.png"""
import sys, math, pathlib
import numpy as np
from PIL import Image

out = pathlib.Path(sys.argv[1]); out.mkdir(parents=True, exist_ok=True)
rng = np.random.default_rng(20261204)

def hexc(h): h = h.lstrip('#'); return np.array([int(h[i:i+2], 16) for i in (0, 2, 4)], dtype=float)
BAYER = np.array([[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]]) / 16.0

def value_noise(w, h, cell, seed):
    g = np.random.default_rng(seed).random((h // cell + 2, w // cell + 2))
    ys, xs = np.mgrid[0:h, 0:w]
    fx, fy = xs / cell, ys / cell
    x0, y0 = fx.astype(int), fy.astype(int)
    tx, ty = fx - x0, fy - y0
    tx, ty = tx * tx * (3 - 2 * tx), ty * ty * (3 - 2 * ty)
    a, b = g[y0, x0], g[y0, x0 + 1]; c, d = g[y0 + 1, x0], g[y0 + 1, x0 + 1]
    return (a * (1 - tx) + b * tx) * (1 - ty) + (c * (1 - tx) + d * tx) * ty

def fbm(w, h, seed, cells=(48, 24, 12, 6)):
    n = sum(value_noise(w, h, c, seed + i) * (0.5 ** i) for i, c in enumerate(cells))
    return n / sum(0.5 ** i for i in range(len(cells)))

def palette_pick(t, cols):
    """เลือกสีจากขั้น (ไม่ไล่เฉด) แบบพิกเซลอาร์ต พร้อม dither ระหว่างขั้น"""
    return cols

# ------------------------------------------------------------------ scene
W, H = 422, 195
img = np.zeros((H, W, 3))
ys, xs = np.mgrid[0:H, 0:W]
bay = BAYER[ys % 4, xs % 4]

# ท้องฟ้า: ดำลึก → กรมท่า ใกล้ขอบโลก (เป็นขั้น + dither)
sky = [hexc('#04050A'), hexc('#070A16'), hexc('#0B1124'), hexc('#111A36')]
t = np.clip((ys / H) ** 1.6 * 3.2, 0, 2.999)
k = np.floor(t + (bay - 0.5) * 0.9).clip(0, 3).astype(int)
for i, c in enumerate(sky): img[k == i] = c

# ดาว
for _ in range(260):
    x, y = rng.integers(0, W), rng.integers(0, 150)
    b = rng.random()
    c = hexc('#EEF1F7') if b > 0.9 else hexc(rng.choice(['#8C93A3', '#5B6276', '#3C4358', '#9DB8F2', '#E9D9B8']))
    img[y, x] = c
for x, y in [(60, 22), (250, 15), (118, 70), (395, 98), (300, 64), (24, 120)]:
    img[y, x] = hexc('#FFFFFF')
    for dx, dy in [(1, 0), (-1, 0), (0, 1), (0, -1)]:
        img[y + dy, x + dx] = hexc('#9DB8F2')

# โลก
cx, cy, r = 211.0, 452.0, 312.0
d = np.hypot(xs + 0.5 - cx, ys + 0.5 - cy)
inside = d <= r
land_n = fbm(W, H, 11)
cloud_n = fbm(W, H, 29, cells=(16, 8, 4, 2))
lat = (cy - ys) / r
# แสงอาทิตย์บนทรงกลม: ทิศจากซ้ายบนค่อนมาหน้า → เส้นแบ่งกลางวัน/กลางคืนโค้งตามโลก
nx, ny = (xs + 0.5 - cx) / r, (ys + 0.5 - cy) / r
nz = np.sqrt(np.clip(1 - nx * nx - ny * ny, 0, 1))
sd = np.array([-0.8, -0.05, 0.6]); sd = sd / np.linalg.norm(sd)
lam = nx * sd[0] + ny * sd[1] + nz * sd[2]
sun = np.clip(lam * 1.25 + 0.1, 0, 1)
night = (lam + (bay - 0.5) * 0.08) < 0.08
ocean = [hexc('#0A2357'), hexc('#123A86'), hexc('#1D58B4'), hexc('#2A6FD0')]
land = [hexc('#245E2E'), hexc('#3A7C35'), hexc('#4E8F3A'), hexc('#6A9A45')]
limb = np.clip((r - d) / 26.0, 0, 1)  # 0 ที่ขอบ → 1 ด้านใน
shade = np.clip(sun * (0.45 + 0.55 * limb), 0, 1)
lvl = np.floor(shade * 3.999 + (bay - 0.5) * 0.8).clip(0, 3).astype(int)
is_land = land_n > 0.56
for i in range(4):
    img[inside & ~is_land & (lvl == i)] = ocean[i]
    img[inside & is_land & (lvl == i)] = land[i]
clouds = inside & (cloud_n > 0.64)
cl = [hexc('#7F8CA6'), hexc('#B9C6DC'), hexc('#E6EDF7')]
cl_lvl = np.floor(shade * 2.999 + (bay - 0.5) * 0.6).clip(0, 2).astype(int)
for i in range(3): img[clouds & (cl_lvl == i)] = cl[i]
# ฝั่งกลางคืน + ไฟเมือง
nm = inside & night
img[nm & ~is_land] = hexc('#060C1E'); img[nm & is_land] = hexc('#0C1410'); img[nm & clouds] = hexc('#1A2236')
lights = nm & is_land & ~clouds & (np.random.default_rng(53).random((H, W)) > 0.86) & (fbm(W, H, 61, cells=(12, 6)) > 0.45)
img[lights] = hexc('#FFC861'); img[lights & (bay > 0.75)] = hexc('#FF9F45')
# ขอบสว่างของโลก + บรรยากาศเป็นขั้น
rim = inside & (d > r - 1.5) & ~night
img[rim] = hexc('#BFD8FF')
atm = [(r + 1.5, '#9CC0FF'), (r + 3.5, '#6F97E6'), (r + 6.5, '#3B5BB0'), (r + 10.5, '#1F2F66')]
prev = r
for lim, col in atm:
    band = (d > prev) & (d <= lim)
    c = hexc(col) * np.where(night, 0.45, 1.0)[..., None]
    img[band] = c[band]
    prev = lim
far = (d > prev) & (d <= prev + 5) & (bay > (d - prev) / 5)
img[far] = hexc('#162248')

# ดวงจันทร์
mx, my, mr = 352.0, 40.0, 17.0
md = np.hypot(xs + 0.5 - mx, ys + 0.5 - my)
moon = md <= mr
mlight = np.clip(((mx - xs) + 4) / mr * 0.9 + 0.35, 0, 1)
moon_cols = [hexc('#3E4352'), hexc('#6B7182'), hexc('#A7ADBA'), hexc('#D9DCE3')]
ml = np.floor(mlight * 3.999 + (bay - 0.5) * 0.7).clip(0, 3).astype(int)
for i in range(4): img[moon & (ml == i)] = moon_cols[i]
for (ccx, ccy, cr) in [(346, 34, 3.2), (357, 46, 2.4), (343, 47, 1.8), (351, 30, 1.5), (360, 36, 1.4)]:
    cd = np.hypot(xs + 0.5 - ccx, ys + 0.5 - ccy)
    crater = moon & (cd <= cr)
    img[crater] = img[crater] * 0.72
    edge = moon & (cd > cr - 0.9) & (cd <= cr) & (ys + 0.5 > ccy)
    img[edge] = np.minimum(img[edge] * 1.25, 255)

# เกาะลอย (ใต้เท้าตัวละคร) — ตำแหน่งกลางพื้นที่ว่างของหน้าแอป
ix, iy, iw = 165, 103, 52
D = 26
for y in range(iy, iy + D):
    depth = y - iy
    prof = 1.0 if depth < 4 else max(0.0, 1 - ((depth - 4) / (D - 4)) ** 2.2) ** 0.6
    jitter = (rng.random() - 0.5) * 2.2 if depth > 4 else 0
    half = iw / 2 * prof + jitter
    if half <= 0.8: break
    for x in range(int(round(ix - half)), int(round(ix + half))):
        n = rng.random()
        if depth == 0:   c = '#7CC04B' if n > 0.35 else '#5FA83A'
        elif depth == 1: c = '#5FA83A' if n > 0.45 else '#4C8C2E'
        elif depth == 2: c = '#4C8C2E' if n > 0.6 else '#7A5433'
        elif depth < 10: c = '#7A5433' if n > 0.22 else ('#5E3F25' if n > 0.08 else '#946A42')
        else:            c = '#6E7480' if n > 0.5 else ('#4F5460' if n > 0.18 else '#7A5433')
        img[y, x] = hexc(c)
        # ขอบซ้ายสว่าง ขอบขวามืด (แสงจากซ้าย)
        if depth > 2 and x == int(round(ix + half)) - 1: img[y, x] = img[y, x] * 0.6
        if depth > 2 and x == int(round(ix - half)): img[y, x] = np.minimum(img[y, x] * 1.2, 255)
    if depth > 3: img[y, int(round(ix - half)):int(round(ix + half))] *= max(0.6, 1 - depth * 0.014)
# หญ้าแตกยอด + ดอกไม้
for x in range(ix - iw // 2 + 2, ix + iw // 2 - 2):
    if rng.random() > 0.72: img[iy - 1, x] = hexc('#7CC04B')
for x, c in [(ix - 15, '#E8484B'), (ix + 12, '#F4D03F'), (ix + 19, '#E8E8F0')]:
    img[iy - 1, x] = hexc('#4C8C2E'); img[iy - 2, x] = hexc(c)
# รากห้อย
for x in [ix - 9, ix - 2, ix + 6, ix + 13]:
    for y in range(iy + 20, iy + 20 + int(rng.integers(3, 8))):
        if img[y, x].sum() < 60 or y >= H: break
        img[y, x] = hexc('#5E3F25')

Image.fromarray(img.clip(0, 255).astype(np.uint8)).save(out / 'scene.png')

# ------------------------------------------------------------------ icon (32×32)
S = 32
ic = np.zeros((S, S, 3))
iy_, ix_ = np.mgrid[0:S, 0:S]
ib = BAYER[iy_ % 4, ix_ % 4]
ic[:] = hexc('#05060D'); ic[(iy_ > 14) & (ib > 0.6)] = hexc('#070A16')
for x, y in [(4, 5), (26, 3), (9, 12), (28, 11), (17, 4), (3, 17)]: ic[y, x] = hexc('#8C93A3')
ic[4, 26] = hexc('#EEF1F7')
ed = np.hypot(ix_ + 0.5 - 16, iy_ + 0.5 - 52)
er = 31.0
e_in = ed <= er
ic[e_in] = hexc('#1D58B4')
ic[e_in & (fbm(S, S, 7, cells=(8, 4)) > 0.55)] = hexc('#3A7C35')
ic[e_in & (ix_ > 22)] = ic[e_in & (ix_ > 22)] * 0.45
ic[e_in & (ed > er - 1)] = hexc('#BFD8FF')
ic[(ed > er) & (ed <= er + 1.2)] = hexc('#8DB7FF')
ic[(ed > er + 1.2) & (ed <= er + 2.6)] = hexc('#3B5BB0')
# เกาะลอยเล็กๆ ตรงกลาง (ภาพเดียวกับหน้าแรก) + ดาวสว่าง
isl = ["..GGGGGGGGGGGG..", ".GgGGgGGGgGGgGG.", "DdDDDdDDDDdDDDdD", ".DDdDDDDDdDDDDD.", "..DDDsDDDDDsDD..", "...sDDsDDDDss...", "....ssDsSsDs....", ".....ssSsss.....", "......sSss......", ".......ss......."]
pal = {'G': '#7CC04B', 'g': '#5FA83A', 'D': '#7A5433', 'd': '#5E3F25', 's': '#6E7480', 'S': '#4F5460'}
for j, row in enumerate(isl):
    for i, ch in enumerate(row):
        if ch in pal: ic[9 + j, 8 + i] = hexc(pal[ch])
for x in (11, 15, 20): ic[8, x] = hexc('#7CC04B')
ic[7, 13] = hexc('#F4D03F'); ic[8, 13] = hexc('#4C8C2E')
ic[3, 25] = hexc('#FFFFFF')
for dx, dy in [(1, 0), (-1, 0), (0, 1), (0, -1)]: ic[3 + dy, 25 + dx] = hexc('#9DB8F2')
icon = Image.fromarray(ic.clip(0, 255).astype(np.uint8))
icon.save(out / 'icon_32.png')
icon.resize((512, 512), Image.NEAREST).save(out / 'icon_512.png')
print('ok', out)
