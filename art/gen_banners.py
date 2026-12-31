"""The eight ready-made profile banners (res/drawable-nodpi/banner_*.png): small scenes out of square pixels, 128x40.
   python3 art/gen_banners.py"""
import os
import random
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../app/src/main/res/drawable-nodpi')
W, H = 128, 40


def c(h): return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


class Scene:
    def __init__(self, seed): self.im = Image.new('RGB', (W, H)); self.r = random.Random(seed)
    def dot(self, x, y, col):
        if 0 <= x < W and 0 <= y < H: self.im.putpixel((x, y), c(col))
    def box(self, x, y, w, h, col):
        for j in range(y, y + h):
            for i in range(x, x + w): self.dot(i, j, col)
    def sky(self, *cols):
        """Bands, with one row of every other pixel where two meet."""
        n = len(cols)
        for y in range(H):
            k = min(n - 1, y * n // H)
            for x in range(W):
                last = y + 1 < H and (y + 1) * n // H > k
                self.dot(x, y, cols[k + 1] if last and k + 1 < n and (x + y) % 2 else cols[k])
    def stars(self, n, low, *cols):
        for _ in range(n): self.dot(self.r.randrange(W), self.r.randrange(low), self.r.choice(cols))
    def draw(self, x, y, rows, pal):
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch in pal: self.dot(x + i, y + j, pal[ch])
    def cloud(self, x, y, w, top, under):
        self.box(x + 3, y, w - 8, 1, top); self.box(x + 1, y + 1, w - 3, 1, top); self.box(x, y + 2, w, 1, top); self.box(x + 2, y + 3, w - 5, 1, under)
    def hills(self, base, step, deep, *cols):
        """Ground in block steps: its first rows in the first colours, the rest in the last. Returns its heights."""
        y = base; tops = []
        while len(tops) < W:
            y = max(base - deep, min(base + deep, y + self.r.choice((-1, 0, 0, 1)) * step)); tops += [y] * self.r.choice((4, 5, 6, 8))
        for x in range(W):
            for j in range(tops[x], H): self.dot(x, j, cols[min(j - tops[x], len(cols) - 1)])
        return tops[:W]
    def spruce(self, x, foot, tall, dark, lit):
        for j in range(tall):
            w = [0, 1, 1, 2, 1, 2, 3, 2, 3, 4][min(j, 9)]
            for i in range(-w, w + 1): self.dot(x + i, foot - tall + j, lit if i < 0 or (j % 3 == 0 and i == 0) else dark)
        self.box(x, foot, 1, 2, '3a2a20')


def tide():
    s = Scene(1); s.sky('4aa3f0', '62b4f5', '86caf9', 'aeddfb', 'aeddfb')
    s.box(96, 5, 9, 9, 'ffe98a'); s.box(98, 7, 5, 5, 'fffbe0')
    s.cloud(12, 6, 22, 'ffffff', 'd7ebfa'); s.cloud(52, 10, 16, 'ffffff', 'd7ebfa'); s.cloud(108, 13, 18, 'ffffff', 'd7ebfa')
    for x in range(W):                                             # an island far off
        t = 21 - (4 if 34 <= x < 46 else 2 if 30 <= x < 52 else 0)
        if 26 <= x < 56: s.box(x, t, 1, 23 - t, '5fae57' if t < 21 else 'e6d49a')
        if 26 <= x < 56 and t < 21: s.dot(x, 22, 'e6d49a')
    for y in range(23, H):
        for x in range(W): s.dot(x, y, ['3f86e0', '3575d2', '2b62bd', '224f9f'][min(3, (y - 23) // 4)])
    for y, n, col in ((23, 16, 'a9d6fb'), (25, 9, '7fbcf6'), (28, 9, '6aabf0'), (31, 8, '5a9bea'), (35, 7, '4a88da'), (38, 6, '3f78c8')):
        for _ in range(n): s.box(s.r.randrange(W), y, s.r.choice((3, 4, 6, 8)), 1, col)
    s.box(97, 24, 7, 1, 'ffe98a'); s.box(95, 26, 10, 1, 'ffe98a'); s.box(98, 28, 5, 1, 'ffe98a'); s.box(96, 31, 6, 1, 'fff3b8')
    s.draw(70, 16, ['....w.....', '....ww....', '...www....', '...wwww...', '..wwwwd...', '..wwwwdd..', '....b.....', 'bbbbbbbbbb', '.bBBBBBBb.', '..bbbbbb..'],
           {'w': 'ffffff', 'd': 'd3dee8', 'b': '6b4426', 'B': '94622f'})
    return s


def aurora():
    s = Scene(4); s.sky('071026', '0a1732', '0e2140', '143050'); s.stars(46, 26, 'ffffff', '9fb6e0', '5f78a8')
    for k, (y0, cols) in enumerate(((6, ('1f7f72', '35c796', '8df5bd')), (12, ('2a5f9e', '4a93dc', '9ed4ff')))):  # curtains of light, column by column
        y = y0
        for x in range(4 + k * 22, W - 30 + k * 26):
            if x % 3 == 0: y = max(3, min(17, y + s.r.choice((-1, 0, 0, 1))))
            long = 7 + (x * 7 % 5) - (x % 2) * 2
            for j in range(long): s.dot(x, y - long + 8 + j, cols[2] if j > long - 3 else cols[1] if j > long - 6 else cols[0])
    s.hills(31, 2, 4, 'c6daee', '90aed0', '4a6690', '35507a'); t = s.hills(35, 1, 2, 'f2f8ff', 'cfe0f2', 'a7c0de')
    for x, tall in ((8, 11), (15, 8), (44, 9), (51, 12), (58, 8), (92, 10), (112, 12), (119, 9)): s.spruce(x, t[x] - 1, tall, '14303a', '28545a')
    return s


def abyss():
    s = Scene(7); s.sky('134a86', '0f3a70', '0b2c5a', '082044', '06172f')
    for x0 in (22, 58, 90):                                         # light from above
        for y in range(22):
            for i in range(4 - y // 8): s.dot(x0 + i - y // 3, y, '1b5a9c' if y < 9 else '144678')
    for x in range(48, 82):                                         # an old temple in the deep
        t = 33 - (12 if 61 <= x < 69 else 8 if 56 <= x < 74 else 4 if 52 <= x < 78 else 1)
        for y in range(t, 36): s.dot(x, y, '2f7f83' if y == t else '1c5760' if (x + y // 2) % 4 else '236a70')
    for x in (55, 59, 70, 74): s.box(x, 29, 2, 5, '0a2a3a')
    s.box(63, 25, 4, 4, '0a2a3a'); s.box(64, 26, 2, 2, 'c9fff0')
    s.hills(35, 1, 2, '2c4660', '1e3349', '14253a')
    for x in (6, 11, 17, 30, 36, 92, 100, 106, 118, 123):
        for j in range(s.r.randrange(7, 19)): s.dot(x + (j // 2) % 2, 36 - j, '2f8a4e' if j % 3 else '4fb765')
    squid = ['.cccc.', 'cCCCCc', 'cCwCwc', 'cCCCCc', '.cccc.', '.c.c.c', 'c.c.c.', '..c..c']
    for x, y in ((28, 9), (88, 16), (108, 6)): s.draw(x, y, squid, {'c': '2fb8b0', 'C': '7df5e2', 'w': '0a3a44'})
    for _ in range(26): s.dot(s.r.randrange(W), s.r.randrange(30), s.r.choice(('5fa8dc', '3f7fb8')))
    return s


def frost():
    s = Scene(12); s.sky('8fc4ee', 'a5d2f3', 'bfe1f8', 'd8eefb')
    s.box(20, 5, 7, 7, 'ffffff'); s.box(21, 6, 5, 5, 'fffbe6')
    for cx, top, w in ((38, 9, 2), (66, 5, 2), (100, 8, 2)):          # mountains in steps, snow on top
        for x in range(W):
            t = top + (abs(x - cx) // 2) * w // 1
            for y in range(t, H):
                k = y - t; lit = x < cx
                s.dot(x, y, ('ffffff' if lit else 'dfeefa') if y < top + 9 + (x * 5 % 3) else ('9db7d3' if lit else '7f9cbd') if k % 5 else ('b0c7de' if lit else '8dabca'))
    t = s.hills(33, 1, 2, 'ffffff', 'ecf6fd', 'd3e6f5', 'bcd6ec')
    for x, tall, w in ((9, 15, 5), (17, 9, 4), (82, 18, 6), (91, 11, 4), (117, 14, 5)):   # spikes of ice
        for j in range(tall):
            ww = max(1, w * (j + 3) // tall if j < tall - 3 else w)
            for i in range(ww): s.dot(x + i - ww // 2, t[x] - tall + j + 1, '6fb2f2' if i == ww - 1 else 'b9e0ff' if i == 0 else '8fc8fa')
    for x, tall in ((52, 10), (59, 8), (72, 9)): s.spruce(x, t[x] - 1, tall, '2f5f58', 'eef7ff')
    for _ in range(40): s.dot(s.r.randrange(W), s.r.randrange(32), 'ffffff')
    return s


def reef():
    s = Scene(15); s.sky('37c0d8', '27a8ca', '1b8fb8', '1577a2', '11638a')
    for x0 in (14, 50, 84, 112):
        for y in range(18):
            for i in range(3): s.dot(x0 + i - y // 2, y, '6fdbe8' if y < 7 else '44c4da' if y < 13 else '2fb0d0')
    t = s.hills(34, 1, 2, 'f0dfa8', 'e2cd8e', 'c9b274')
    fan = ['.a.a.a.', 'aabaaba', '.abaaba', 'aaabaa.', '.aabaa.', '..aba..', '...b...']; tube = ['.aa..a.', '.ab.aa.', 'aab.ab.', 'ab.aab.', 'ab.ab..', 'aaaab..', '.aab...']
    brain = ['..aaaa..', '.abaaba.', 'aabbaaba', 'abaabbaa', 'aabaabba']
    reds, pinks, blues, golds, violets = ({'a': 'e8433f', 'b': 'a82431'}, {'a': 'f57ab5', 'b': 'c94a8c'}, {'a': '3f6bf0', 'b': '2745b4'}, {'a': 'ffd43f', 'b': 'd69a1f'}, {'a': 'b04be0', 'b': '7a2aa8'})
    for x, art, pal in ((3, fan, reds), (12, brain, pinks), (21, tube, blues), (31, fan, golds), (40, tube, violets), (58, brain, golds), (67, fan, pinks), (86, tube, reds), (94, fan, violets), (102, brain, blues), (111, tube, golds), (119, fan, reds)):
        s.draw(x, t[min(W - 1, x + 3)] - len(art) + 1, art, pal)
    fish = ['..aaa...', 'a.abaaa.', 'aaabaawa', 'aaabaaaa', 'a.abaaa.', '..aaa...']
    for x, y, a, b in ((26, 10, 'ff8a2b', 'ffffff'), (74, 7, 'ffe14a', '2b3a6b'), (54, 17, 'ff8a2b', 'ffffff'), (98, 13, '5b7bff', 'ffe14a')): s.draw(x, y, fish, {'a': a, 'b': b, 'w': '101820'})
    for x, y in ((48, 12), (49, 8), (47, 4), (92, 9), (93, 5), (16, 14), (17, 9), (118, 16), (119, 11), (118, 6)): s.dot(x, y, 'd4f6fb')
    return s


def storm():
    s = Scene(21); s.sky('20253a', '272d45', '303852', '3b4460')
    for _ in range(120):
        x, y = s.r.randrange(W), s.r.randrange(8, 34)
        for j in range(3): s.dot(x, y + j, '56648a')
    for x, y, w in ((-6, 1, 40), (26, 4, 34), (56, 0, 44), (92, 3, 42), (8, 8, 26), (78, 8, 30)):
        s.box(x + 3, y, w - 6, 2, '5a6280'); s.box(x, y + 2, w, 3, '4a516d'); s.box(x + 2, y + 5, w - 5, 2, '3a4059')
    bolt = [(74, 10, 3, 4), (72, 14, 3, 3), (70, 17, 3, 3), (72, 19, 5, 2), (74, 21, 3, 3), (72, 24, 3, 3), (70, 27, 3, 4), (69, 31, 2, 3)]
    for x, y, w, h in bolt: s.box(x - 1, y, w + 2, h, '8fa6ff')
    for x, y, w, h in bolt: s.box(x, y, w, h, 'ffffff')
    for x, y, h in ((30, 13, 5), (28, 18, 4), (30, 21, 4)): s.box(x, y, 1, h, 'b9c6ff')
    s.hills(31, 2, 4, '39455a', '2c3547', '222a3a'); t = s.hills(35, 1, 2, '2f4a3c', '22362e', '1a2823', '141e1c')
    for x, tall in ((12, 10), (19, 12), (46, 9), (90, 11), (97, 8), (116, 12)): s.spruce(x, t[x] - 1, tall, '101a1a', '20332e')
    return s


def nebula():
    s = Scene(28); s.sky('0d0718', '130a24', '1b0f33', '130a24')
    for cx, cy, w, h, cols in ((36, 13, 34, 10, ('2c1650', '4b2384', '7a3cc0')), (86, 20, 36, 9, ('3a1448', '6b2272', 'b13c98')), (62, 7, 24, 5, ('16244e', '27418a', '4a74cc'))):
        for y in range(H):
            for x in range(W):                                   # clouds of light in square lumps of two
                X, Y = x // 2 * 2, y // 2 * 2; d = ((X - cx) / w) ** 2 + ((Y - cy) / h) ** 2 + ((X * 13 + Y * 29) % 17) / 34 - 0.2
                k = 2 if d < 0.12 else 1 if d < 0.42 else 0 if d < 0.85 else -1
                if k >= 0: s.dot(x, y, cols[k])
    s.stars(70, H, 'ffffff', 'd9c4ff', '8f78c8')
    def isle(x, y, w):
        for i in range(w):
            deep = 2 + min(i, w - 1 - i) // 2 + (i * 7 % 3)
            for j in range(deep): s.dot(x + i, y + j, 'f2f0b8' if j == 0 else 'd9d89a' if j < 3 else 'a9a672')
    isle(8, 30, 26); isle(50, 33, 18); isle(92, 28, 30)
    chorus = ['..f...f', '..p...p', '..p.ppp', '..ppp..', 'f..p...', 'p..p...', 'pppp...', '...p...', '...p...']
    for x, y in ((14, 21), (24, 21), (97, 19), (110, 19)): s.draw(x, y, chorus, {'p': '8a5f8f', 'f': 'e3c6ec'})
    for y in range(18, 28): s.box(103, y, 3, 1, '2a1b46' if y % 3 else '3a2760')
    s.box(103, 15, 3, 3, 'ff9be8'); s.dot(104, 16, 'ffffff')
    return s


def midnight():
    s = Scene(33); s.sky('060a1a', '0a1026', '0f1834', '162242'); s.stars(64, 27, 'ffffff', 'aebbe0', '66769f')
    s.box(98, 5, 9, 9, 'e9eefb'); s.box(100, 7, 2, 2, 'c3cde6'); s.box(103, 10, 3, 2, 'c3cde6'); s.dot(104, 6, 'c3cde6')
    s.hills(29, 2, 3, '1c2b4a', '17233e'); s.hills(35, 1, 1, '2a4a3a', '1f362f', '182a27')
    def house(x, y, w, lit):
        for j in range((w + 2) // 2): s.box(x - 1 + j, y - j - 1, w + 2 - 2 * j, 1, '4d3626' if j % 2 else '5f4430')
        s.box(x, y, w, 36 - y, '6f6a63'); s.box(x, y, 1, 36 - y, '3f2e22'); s.box(x + w - 1, y, 1, 36 - y, '3f2e22')
        for i in lit: s.box(x + i, y + 2, 2, 2, 'ffc95a'); s.dot(x + i, y + 2, 'fff0b0')
    house(14, 29, 12, (2, 8)); house(34, 27, 16, (3, 11)); house(58, 30, 10, (4,)); house(82, 28, 14, (2, 10)); house(108, 29, 12, (5,))
    for x in (41, 88): s.box(x, 32, 2, 4, '3a281c')
    for x in (30, 54, 74, 102): s.box(x, 32, 1, 4, '4d3626'); s.box(x - 1, 30, 3, 2, 'ffd873'); s.dot(x, 30, 'fff6cf')
    for x, tall in ((5, 12), (70, 11), (124, 12)): s.spruce(x, 35, tall, '0f2324', '1c3a38')
    return s


for f in (tide, aurora, abyss, frost, reef, storm, nebula, midnight):
    f().im.quantize(64, dither=Image.Dither.NONE).save(f'{OUT}/banner_{f.__name__}.png', optimize=True)
