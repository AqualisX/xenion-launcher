#!/usr/bin/env python3
"""วาดไฟล์ build/skin-preview/*.txt (จาก SkinPreviewTest) เป็น PNG ด้วยสกินที่ส่งมา: skin_preview.py <skin.png> <dir>"""
import sys, pathlib
from PIL import Image, ImageDraw

skin = Image.open(sys.argv[1]).convert("RGBA")
d = pathlib.Path(sys.argv[2])
for txt in sorted(d.glob("*.txt")):
    quads = []
    for line in txt.read_text().splitlines():
        p = line.split()
        depth, u, v, shade = float(p[0]), int(p[1]), int(p[2]), float(p[3])
        r, g, b, a = skin.getpixel((u, v))
        if a < 26:
            continue
        pts = [(float(p[i]), float(p[i + 1])) for i in range(4, 12, 2)]
        quads.append((depth, (int(r * shade), int(g * shade), int(b * shade)), pts))
    img = Image.new("RGB", (400, 500), (36, 34, 32))
    dr = ImageDraw.Draw(img)
    for depth, col, pts in sorted(quads, key=lambda q: -q[0]):
        dr.polygon(pts, fill=col, outline=col)
    img.save(txt.with_suffix(".png"))
    print(txt.with_suffix(".png"))
