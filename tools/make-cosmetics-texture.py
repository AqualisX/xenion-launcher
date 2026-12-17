#!/usr/bin/env python3
"""Draws the shop cosmetics texture (128x64) used by the launcher and the client mod.
Run: python3 tools/make-cosmetics-texture.py <out.png>. Same seed = same picture.

Eight 32x32 swatches; every box of CosmeticModel.kt / Cosmetics.java takes its colour from one
(the box's UV net starts 1 px inside the swatch, so even the widest box stays inside it):
  0 (0, 0)   aqua crystal (crown spikes), with light glints
  1 (32, 0)  silver (crown band)
  2 (64, 0)  deep Aqualis blue (crown gem)
  3 (96, 0)  bright gold (halo)
  4 (0, 32)  dark dragon scales (wing arms)
  5 (32, 32) dark red membrane (wings)
  6 (64, 32) bone (wing claws)
  7 (96, 32) spare
"""
import random, sys
from PIL import Image

W, H = 128, 64
img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
px = img.load()
rnd = random.Random(11)

def c(col, n):
    k = 1.0 + (rnd.random() - 0.5) * 2 * n
    return tuple(max(0, min(255, int(v * k))) for v in col) + (255,)

SW = [((127, 227, 255), 0.18), ((214, 226, 238), 0.10), ((29, 104, 255), 0.12), ((255, 211, 77), 0.08),
      ((42, 30, 46), 0.35), ((122, 30, 42), 0.22), ((207, 195, 168), 0.12), ((128, 128, 128), 0.0)]
for i, (col, n) in enumerate(SW):
    x0, y0 = (i % 4) * 32, (i // 4) * 32
    for y in range(y0, y0 + 32):
        for x in range(x0, x0 + 32):
            px[x, y] = c(col, n)
# glints in the crystal, scale rows on the dragon arms, veins in the membrane
for _ in range(60):
    x, y = rnd.randrange(0, 32), rnd.randrange(0, 32); px[x, y] = (230, 252, 255, 255)
for y in range(32, 64, 2):
    for x in range(0, 32, 2): px[x + (y // 2) % 2, y] = c((70, 48, 74), 0.2)
for y in range(34, 64, 4):
    for x in range(32, 64): px[x, y] = c((96, 20, 32), 0.1)
img.save(sys.argv[1])
