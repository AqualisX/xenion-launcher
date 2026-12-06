#!/usr/bin/env python3
"""ไอคอน Xenion แบบก้อนตัวอักษร 3D: ตัว X หนาๆ สีเขียว emerald ไล่เฉด ยื่นเป็นก้อนลงซ้ายล่าง
ขอบเข้มหนา เส้นสว่างตามขอบบน เอียงนิดๆ และประกาย 3 เส้นมุมขวาบน บนพื้นเกือบดำ
(แรงบันดาลใจจากสไตล์ตัวอักษร 3D ทั่วไป ไม่ได้ใช้โลโก้/ตัวอักษร/สีของใคร)

ใช้: gen_icon.py <res_dir> [preview.png]
เขียน: drawable-nodpi/ic_launcher_foreground.png, ic_launcher_monochrome.png (adaptive icon),
       drawable/ic_launcher_background.xml, mipmap-xxxhdpi/ic_launcher.png (Android 7), drawable-nodpi/logo_mark.png"""
import math, sys, pathlib
from PIL import Image, ImageDraw, ImageFilter, ImageChops

res = pathlib.Path(sys.argv[1])
N = 1600                      # ทำงานที่ความละเอียดสูงแล้วค่อยย่อ
BG = (11, 13, 15)
OUTLINE = (6, 16, 9)

def lerp(a, b, t): return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))

def x_mask(size, half, a):
    """ตัว X หนา ปลายตัดตรง มุมมนเล็กน้อย (จุดกลาง = กลางภาพ)"""
    m = Image.new("L", (size, size), 0)
    d = ImageDraw.Draw(m)
    c = size / 2
    P = lambda x, y: (c + x * half, c + y * half)
    d.polygon([P(-1, -1), P(-1 + a, -1), P(1, 1), P(1 - a, 1)], fill=255)
    d.polygon([P(1 - a, -1), P(1, -1), P(-1 + a, 1), P(-1, 1)], fill=255)
    r = int(half * 0.06)
    m = m.filter(ImageFilter.GaussianBlur(r)).point(lambda v: 255 if v > 128 else 0)
    return m

def vgrad(size, stops, box):
    """ไล่สีแนวตั้งภายในช่วง y ของ box"""
    g = Image.new("RGB", (size, size))
    y0, y1 = box
    px = g.load()
    col = []
    for y in range(size):
        t = min(1, max(0, (y - y0) / max(1, (y1 - y0))))
        for i in range(len(stops) - 1):
            (ta, ca), (tb, cb) = stops[i], stops[i + 1]
            if t <= tb or i == len(stops) - 2:
                col.append(lerp(ca, cb, min(1, max(0, (t - ta) / (tb - ta)))))
                break
    d = ImageDraw.Draw(g)
    for y, cc in enumerate(col): d.line([(0, y), (size, y)], fill=cc)
    return g

def shift(m, dx, dy):
    out = Image.new("L", m.size, 0); out.paste(m, (int(dx), int(dy))); return out

def dilate(m, r):
    k = 2 * int(r) + 1
    while k > 25:  # MaxFilter ช้ากับ kernel ใหญ่: ทำหลายรอบ
        m = m.filter(ImageFilter.MaxFilter(25)); k -= 24
    return m.filter(ImageFilter.MaxFilter(k if k % 2 else k + 1)) if k > 1 else m

def emblem(half_frac=0.30, tilt=-9, sparks=True):
    """คืน (ภาพ RGBA ขนาด N, mask รวมของตัวก้อน) ตัว X อยู่กลาง"""
    half = N * half_frac
    face = x_mask(N, half, 0.74)
    depth = half * 0.22
    steps = int(depth)
    # ส่วนยื่น (ข้างก้อน) ไปทางซ้ายล่าง
    ext = Image.new("L", (N, N), 0)
    for i in range(1, steps + 1):
        ext = ImageChops.lighter(ext, shift(face, -i * 0.55, i * 0.85))
    body = ImageChops.lighter(ext, face)
    out_r = half * 0.075
    outline = dilate(body, out_r)

    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    img.paste(OUTLINE + (255,), (0, 0), outline)
    top, bot = N / 2 - half, N / 2 + half + depth
    side = vgrad(N, [(0, (40, 120, 44)), (1, (14, 64, 24))], (top, bot))
    img.paste(side, (0, 0), ext)
    # เส้นแบ่งหน้า/ข้าง เข้มๆ
    edge = ImageChops.subtract(dilate(face, half * 0.018), face)
    img.paste((10, 40, 16), (0, 0), ImageChops.multiply(edge, ext))
    front = vgrad(N, [(0, (176, 255, 120)), (0.35, (88, 205, 64)), (0.75, (52, 160, 46)), (1, (34, 120, 38))], (N / 2 - half, N / 2 + half))
    img.paste(front, (0, 0), face)
    # เส้นสว่างตามขอบบน (ด้านที่รับแสง) และเงาอ่อนตามขอบล่างด้านใน
    hl = ImageChops.subtract(face, shift(face, half * 0.03, half * 0.05))
    img.paste((225, 255, 200), (0, 0), hl.point(lambda v: int(v * 0.9)))
    sh = ImageChops.subtract(face, shift(face, -half * 0.025, -half * 0.04))
    img.paste((26, 96, 32), (0, 0), sh.point(lambda v: int(v * 0.6)))
    # จุดเงาวาวเล็กๆ ที่ปลายแขนบนซ้าย
    d = ImageDraw.Draw(img)
    gx, gy = N / 2 - half * 0.78, N / 2 - half * 0.86
    d.rounded_rectangle([gx, gy, gx + half * 0.16, gy + half * 0.07], radius=half * 0.035, fill=(240, 255, 225))

    if sparks:
        # ประกาย 3 เส้น มุมขวาบน
        cx, cy = N / 2 + half * 1.02, N / 2 - half * 1.0
        sp = Image.new("L", (N, N), 0)
        sd = ImageDraw.Draw(sp)
        lines = []
        for ang, l0, l1 in ((-100, 0.18, 0.46), (-55, 0.16, 0.50), (-12, 0.18, 0.46)):
            a = math.radians(ang)
            p0 = (cx + math.cos(a) * half * l0, cy + math.sin(a) * half * l0)
            p1 = (cx + math.cos(a) * half * l1, cy + math.sin(a) * half * l1)
            lines.append((p0, p1))
        w = int(half * 0.11)
        for p0, p1 in lines:
            sd.line([p0, p1], fill=255, width=w)
            for p in (p0, p1): sd.ellipse([p[0] - w / 2, p[1] - w / 2, p[0] + w / 2, p[1] + w / 2], fill=255)
        img.paste(OUTLINE + (255,), (0, 0), dilate(sp, half * 0.05))
        img.paste((214, 255, 120), (0, 0), sp)
        outline = ImageChops.lighter(outline, dilate(sp, half * 0.05))

    img = img.rotate(tilt, resample=Image.BICUBIC, center=(N / 2, N / 2))
    mask = outline.rotate(tilt, resample=Image.BICUBIC, center=(N / 2, N / 2))
    # จัดให้อยู่กลางภาพ (ส่วนยื่นทำให้เอียงไปซ้ายล่าง)
    bb = mask.getbbox()
    dx = N / 2 - (bb[0] + bb[2]) / 2; dy = N / 2 - (bb[1] + bb[3]) / 2
    img2 = Image.new("RGBA", (N, N), (0, 0, 0, 0)); img2.paste(img, (int(dx), int(dy)), img)
    m2 = Image.new("L", (N, N), 0); m2.paste(mask, (int(dx), int(dy)))
    return img2, m2

art, mask = emblem()

# ---- adaptive icon: foreground 108dp (432px) ทั้งก้อนต้องอยู่ในวงกลมปลอดภัย 66dp
bb = mask.getbbox()
span = max(bb[2] - bb[0], bb[3] - bb[1])
# ย่อให้ทุกจุดของก้อน (รวมประกาย) อยู่ในวงกลม 66dp ตรงกลาง ไม่โดนตัดเมื่อตัวเรียกแอปใช้ไอคอนกลม
import numpy as np
ys, xs = np.nonzero(np.array(mask) > 40)
rmax = float(np.sqrt((xs - N / 2) ** 2 + (ys - N / 2) ** 2).max())
scale = (432 * 33 / 108) * 0.97 / rmax
fg = art.resize((int(N * scale), int(N * scale)), Image.LANCZOS)
canvas = Image.new("RGBA", (432, 432), (0, 0, 0, 0))
canvas.paste(fg, ((432 - fg.width) // 2, (432 - fg.height) // 2), fg)
(res / "drawable-nodpi").mkdir(exist_ok=True)
canvas.save(res / "drawable-nodpi/ic_launcher_foreground.png")
mono = Image.new("RGBA", (432, 432), (0, 0, 0, 0))
mm = mask.resize(fg.size, Image.LANCZOS)
mono.paste((255, 255, 255, 255), ((432 - fg.width) // 2, (432 - fg.height) // 2), mm)
mono.save(res / "drawable-nodpi/ic_launcher_monochrome.png")
for old in ("drawable/ic_launcher_foreground.xml", "drawable/ic_launcher_monochrome.xml"):
    (res / old).unlink(missing_ok=True)
(res / "drawable/ic_launcher_background.xml").write_text(
    '<?xml version="1.0" encoding="utf-8"?>\n<!-- สร้างโดย art/gen_icon.py: อย่าแก้ด้วยมือ -->\n'
    '<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">\n'
    '    <solid android:color="#FF0B0D0F"/>\n</shape>\n')

# ---- ไอคอนแบบเก่า (Android 7): สี่เหลี่ยมมุมมนสีดำ + ก้อน X
def legacy(size, frac=0.74):
    S = 4; big = size * S
    im = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    ImageDraw.Draw(im).rounded_rectangle([0, 0, big - 1, big - 1], radius=big * 0.22, fill=BG + (255,))
    sc = big * frac / span
    e = art.resize((int(N * sc), int(N * sc)), Image.LANCZOS)
    im.paste(e, ((big - e.width) // 2, (big - e.height) // 2), e)
    return im.resize((size, size), Image.LANCZOS)

legacy(192).save(res / "mipmap-xxxhdpi/ic_launcher.png")
legacy(256).save(res / "drawable-nodpi/logo_mark.png")
if len(sys.argv) > 2:
    prev = Image.new("RGB", (1100, 420), (32, 34, 38))
    big = legacy(360); prev.paste(big, (30, 30), big)
    circ = Image.new("RGBA", (260, 260), BG + (255,))
    f2 = canvas.resize((int(260 * 108 / 72),) * 2, Image.LANCZOS); o = (260 - f2.width) // 2; circ.paste(f2, (o, o), f2)  # ตัวเรียกแอปแสดงแค่ 72dp กลาง
    cm = Image.new("L", (260, 260), 0); ImageDraw.Draw(cm).ellipse([0, 0, 259, 259], fill=255)
    prev.paste(circ, (430, 80), cm)
    sq = circ.copy(); sm = Image.new("L", (260, 260), 0); ImageDraw.Draw(sm).rounded_rectangle([0, 0, 259, 259], 60, fill=255)
    prev.paste(sq, (730, 80), sm)
    prev.save(sys.argv[2])
print("ok")
