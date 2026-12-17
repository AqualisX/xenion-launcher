#!/usr/bin/env python3
"""Draws the vampire gloves texture (64x32, Minecraft box UV layout) used by the launcher and the
client mod. Run: python3 tools/make-gloves-texture.py <out.png>. Same seed = same picture.

Layout (u, v = top-left of each box's net; see GloveModel.kt / Gloves.java):
  glove  (0, 0)  w4 h5 d4   leather over the hand, a red stitch line round it
  cuff   (0, 10) w4 h2 d4   flared cuff (leather, a red rim on top)
  gem    (20, 0) 1x1x1      blood gem on the back of the hand
  claw   (24, 0)            small claws (solid)
  wing   (28, 0)            bat-wing tips on the cuff (leather) ...
  tip    (32, 0)            ... and their red ends; also the thin red trim round the cuff's top
  trim   (36, 0)            the crimson trim round the cuff's bottom
  bats   (0, 20), (16, 20)  16x8 bat, wings up / wings down (the aura)
  spark  (40, 0)            4x4 white: a spark of the aura in game (tinted)
  mist   (48, 0)            16x16 soft round puff, premultiplied (for glow)
  mist   (48, 16)           the same puff in plain white with soft alpha (tinted, blended in game)
"""
import random, sys
from PIL import Image

W, H = 64, 32
img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
px = img.load()
rnd = random.Random(7)

def c(r, g, b, n=0.0):
    k = 1.0 + (rnd.random() - 0.5) * 2 * n
    return (max(0, min(255, int(r * k))), max(0, min(255, int(g * k))), max(0, min(255, int(b * k))), 255)

LEATHER = (26, 18, 28); RED = (140, 13, 25); CRIMSON = (204, 20, 41)
def fill(x0, y0, x1, y1, col, n=0.0):
    for y in range(y0, y1):
        for x in range(x0, x1):
            px[x, y] = c(*col, n)

# glove: leather with noise; a stitch line two rows above the cuff, and lighter knuckles on the front
fill(0, 0, 16, 9, LEATHER, 0.45)
for x in range(0, 16):
    if x % 2 == 0: px[x, 6] = c(*RED, 0.15)
for x in range(4, 8): px[x, 8] = c(46, 32, 48, 0.2)           # knuckles (front face, bottom row = fingertips side)
# cuff: leather, red top edge, crimson bottom edge; its top face gets a red rim
fill(0, 10, 16, 16, (34, 24, 36), 0.5)
for x in range(4, 8):
    px[x, 10] = c(*RED, 0.1); px[x, 13] = c(*RED, 0.1)
for y in range(10, 14):
    px[4, y] = c(*RED, 0.1); px[7, y] = c(*RED, 0.1)
# gem, claws, wing tips
fill(20, 0, 24, 2, (242, 31, 51), 0.1); px[21, 1] = (255, 160, 160, 255)
fill(24, 0, 28, 4, (89, 8, 18), 0.15)
fill(28, 0, 32, 4, LEATHER, 0.3)
fill(32, 0, 36, 4, RED, 0.1)
fill(36, 0, 40, 4, CRIMSON, 0.1)

# aura pieces for the game (the launcher draws these in its shader)
fill(40, 0, 44, 4, (255, 255, 255), 0)
for y in range(16):
    for x in range(16):
        r = (((x + 0.5 - 8) ** 2 + (y + 0.5 - 8) ** 2) ** 0.5) / 8
        f = max(0.0, 1.0 - r) ** 2
        v = int(round(255 * f))
        px[48 + x, y] = (v, v, v, v)   # premultiplied, so it also works added as light
        px[48 + x, 16 + y] = (255, 255, 255, v)   # the same puff, plain white: blended over the picture

# bats: 16x8, body in the middle, two frames
BAT = [
    # wings up
    ["................",
     ".#............#.",
     ".##..........##.",
     "..###.#..#.###..",
     "...##########...",
     "....###RR###....",
     "......####......",
     ".......##......."],
    # wings down
    ["................",
     "................",
     "......#..#......",
     "....###RR###....",
     "..############..",
     ".####.####.####.",
     ".##....##....##.",
     ".#............#."],
]
for f, rows in enumerate(BAT):
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch == '#': px[f * 16 + x, 20 + y] = c(22, 8, 12, 0.3)
            elif ch == 'R': px[f * 16 + x, 20 + y] = (255, 42, 64, 255)

img.save(sys.argv[1])
