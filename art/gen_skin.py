"""Draws the Fenix skin (64x64, wide arms). Our own design: a black hooded jacket with ember feathers."""
from PIL import Image
import random, math, sys
im = Image.new('RGBA', (64, 64), (0, 0, 0, 0)); px = im.load()
R = random.Random(7)
def hx(s): return tuple(int(s[i:i+2], 16) for i in (0, 2, 4))
def mul(c, k): return tuple(max(0, min(255, int(round(v * k)))) for v in c)
def mix(a, b, t): t = max(0, min(1, t)); return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))
def ramp(stops, t):
    t = max(0, min(1, t)) * (len(stops) - 1); i = min(int(t), len(stops) - 2); return mix(stops[i], stops[i + 1], t - i)
COAL = hx('17131a'); COAL2 = hx('231c26'); COAL3 = hx('32282f'); INK = hx('0c090d')
RED = hx('c9142f'); RED2 = hx('e8354a'); DEEP = hx('7c0b1e'); GOLD = hx('f6b04a'); HOT = hx('ffe0a0')
EMBER = [hx('5c0715'), hx('a50f27'), hx('d92a35'), hx('f0633a'), hx('fbb04e')]
SKIN = hx('e2ab88'); SKIN2 = hx('c98d6d')
HAIR = [hx('120c12'), hx('1e1419'), hx('3a1219'), hx('8e1326'), hx('d9322f')]
def put(x, y, c, a=255): px[x, y] = tuple(c) + (a,)
def jit(c, k=0.05): return mul(c, 1 + R.uniform(-k, k))
# faces of a box at (u,v) size w,h,d : name -> (x, y, w, h)
def box(u, v, w, h, d): return dict(right=(u, v+d, d, h), front=(u+d, v+d, w, h), left=(u+d+w, v+d, d, h), back=(u+2*d+w, v+d, w, h), top=(u+d, v, w, d), bottom=(u+d+w, v, w, d))
def paint(b, f):
    for n, (x0, y0, w, h) in b.items():
        for y in range(h):
            for x in range(w):
                c = f(n, x, y, w, h)
                if c is not None:
                    if len(c) == 4: put(x0+x, y0+y, c[:3], c[3])
                    else: put(x0+x, y0+y, c)
def lit(n): return dict(front=1.0, back=0.92, right=0.9, left=0.9, top=1.12, bottom=0.6)[n]

# ---------------------------------------------------------------- head
H = box(0, 0, 8, 8, 8)
def head(n, x, y, w, h):
    if n == 'bottom': return jit(mul(SKIN2, 0.8), .03)
    if n == 'top': return jit(ramp(HAIR, 0.1 + 0.12 * ((x + y) % 3)), .08)
    if n == 'front':
        # hair falls over the forehead, longer on one side
        fringe = [3, 2, 2, 1, 1, 2, 3, 4][x]
        if y < fringe: return jit(ramp(HAIR, [0.1, 0.22, 0.34, 0.5][y] + (0.2 if x == 6 and y > 1 else 0)), .05)
        if y == 4 and x in (1, 6): return hx('fff4ea')
        if y == 4 and x in (2, 5): return hx('d81f34')
        if y == 3 and x in (2, 5): return hx('7a4a3a')                    # brows
        if y >= 6: return jit(hx('2a1f26') if y == 6 else hx('1c151b'), .04) if x not in (3, 4) or y == 6 else DEEP   # a scarf over the mouth
        return jit(SKIN if 1 <= x <= 6 and y < 5 else mul(SKIN, 0.92), .02)
    # sides and back: hair, then the neck / scarf
    if y >= 6: return jit(hx('1d151b'), .05)
    if n in ('left', 'right') and y >= 3:
        fx = x if n == 'left' else w - 1 - x      # 0 = next to the face
        if fx <= 1 and y in (4, 5): return jit(mul(SKIN, 0.9), .03)
    return jit(ramp(HAIR, 0.08 + 0.10 * y + 0.10 * ((x * 5 + y * 3) % 3 == 0)), .08)
paint(H, head)

# hat layer: a hood pushed back a little, open at the face, with a crest of ember feathers
HO = box(32, 0, 8, 8, 8)
def feather(t): return ramp(EMBER, t)
def hood(n, x, y, w, h):
    if n == 'front':
        if y == 0: return jit(mul(COAL3, 1.0), .05)
        if x in (0, 7) and y <= 5: return jit(COAL2 if y else COAL3, .05)
        if y == 1 and x in (1, 2): return jit(DEEP, .04)
        # one lock of hair with a glowing end over the hood's edge
        if (x, y) in ((5, 1), (6, 2)): return feather({1: .4, 2: .75}[y])
        return None
    if n == 'bottom': return None
    if n == 'top':
        if x in (3, 4): return jit(feather(0.35 + 0.6 * y / 7), .04)       # the crest runs front to back
        if x in (2, 5) and y % 2 == 0: return jit(feather(0.12 + 0.3 * y / 7), .04)
        return jit(COAL2, .07)
    if n == 'back':
        if x in (3, 4) and y <= 5: return jit(feather(0.95 - 0.16 * y), .04)
        if x in (2, 5) and y in (1, 2, 3, 4): return jit(feather(0.55 - 0.12 * y), .04)
        return jit(mul(COAL2, 1.05 - 0.05 * y), .06)
    fx = x if n == 'left' else w - 1 - x
    if fx == 0: return jit(DEEP if y <= 6 else COAL, .05)                    # lined hood edge
    if y in (2, 3) and fx in (3, 4, 5, 6): return jit(feather(0.15 + 0.17 * (fx - 3) + (0.12 if y == 2 else 0)), .04)   # wing on the side
    if y == 4 and fx in (4, 5): return jit(feather(0.18), .04)
    return jit(mul(COAL2, 1.08 - 0.05 * y), .06)
paint(HO, hood)

# ---------------------------------------------------------------- body: black jacket, red lining, gold clasp
B = box(16, 16, 8, 12, 4)
def body(n, x, y, w, h):
    s = lit(n)
    if n == 'top': return jit(COAL2, .05)
    if n == 'bottom': return jit(INK, .05)
    base = mul(COAL2, (1.12 - 0.028 * y) * s)
    if n == 'front':
        if x in (3, 4):
            if y <= 1: return jit(hx('1d151b'), .04)
            return jit(ramp([RED2, RED, DEEP], (y - 2) / 9), .04)        # open front shows the red shirt
        if x in (2, 5): return jit(mul(COAL3, 1.15 if y < 9 else .9), .04) # jacket edge
        if y == 9: return jit(hx('3b2a2c'), .04)
        if (x == 1 and y in (3, 4)) or (x == 6 and y in (3, 4)): return jit(mul(base, 1.25), .04)
    if n in ('left', 'right') and y == 9: return jit(hx('3b2a2c'), .04)
    if n == 'back':
        # a phoenix with raised wings
        art = ["........",
               "#......#",
               "##....##",
               "##.##.##",
               ".######.",
               "..####..",
               "..####..",
               "...##...",
               "..#..#..",
               "........",
               "........",
               "........"]
        if art[y][x] == '#':
            t = 0.98 - 0.115 * (y - 1) + (0.1 if x in (0, 7) else 0)
            return jit(feather(t), .03)
        if y == 9: return jit(hx('3b2a2c'), .04)
    return jit(base, .05)
paint(B, body)
# jacket layer: raised collar, belt, clasp, a short tail at the back
BO = box(16, 32, 8, 12, 4)
def coat(n, x, y, w, h):
    if n in ('top',): return jit(COAL3, .05) if y in (0, 3) or x in (0, 7) else None
    if n == 'bottom': return None
    if y == 0: return jit(COAL3 if not (n == 'front' and x in (3, 4)) else DEEP, .05)
    if n == 'front':
        if y == 1 and x in (0, 1, 6, 7): return jit(COAL3, .05)
        if y == 9: return GOLD if x in (3, 4) else jit(hx('4a3335'), .04)
        if y in (10, 11) and x in (0, 1, 6, 7): return jit(mul(COAL2, .95), .05)
        if y == 11 and x in (0, 7): return RED
    if n == 'back':
        if y == 9: return jit(hx('4a3335'), .04)
        if y in (10, 11): return jit(RED if (y == 11 and x % 2 == 0) else COAL2, .05)
    if n in ('left', 'right'):
        if y == 9: return jit(hx('4a3335'), .04)
        if y in (10, 11): return jit(RED if y == 11 and x % 2 == 0 else COAL2, .05)
    return None
paint(BO, coat)

# ---------------------------------------------------------------- arms: dark sleeves that catch fire towards the hands
def arm(outer):
    def f(n, x, y, w, h):
        s = lit(n)
        if n == 'top': return jit(COAL3, .05)
        if n == 'bottom': return jit(hx('1a1216'), .05)
        if y >= 10: return jit(mul(hx('241a1f'), s), .05)                 # glove
        if y == 9: return jit(mul(hx('d98a3a'), s), .05)                    # cuff
        k = (x + dict(front=0, right=1, back=2, left=3).get(n, 0)) % 4
        top = [8, 6, 7, 8][k]
        if y >= top: return jit(mul(ramp([DEEP, RED, hx('ec5a34')], (y - top + (1 if top == 8 else 0)) / 2), s), .03)   # small flames above the cuff
        if y == 1 and n != outer: return jit(mul(COAL3, s), .05)
        return jit(mul(COAL2, (1.1 - .03 * y) * s), .05)
    return f
paint(box(40, 16, 4, 12, 4), arm('left')); paint(box(32, 48, 4, 12, 4), arm('right'))
# sleeve layer: feathers over the shoulders, a guard over the cuff
def pad(outer):
    def f(n, x, y, w, h):
        if n == 'top': return jit(ramp([DEEP, RED], .55 + .2 * ((x + y) % 3)), .04)
        if n == 'bottom': return None
        cut = [2, 1, 2, 1][x % 4] + (1 if n == outer else 0)
        if y <= cut: return jit(mul(ramp([RED, RED, hx('ec5a34')] if y == cut else [RED, DEEP], y / 3), lit(n)), .04)
        if y == 10 and n in ('front', outer): return jit(COAL3, .05)
        if y == 11 and n == outer and x in (1, 2): return RED2
        return None
    return f
paint(box(40, 32, 4, 12, 4), pad('right')); paint(box(48, 48, 4, 12, 4), pad('left'))

# ---------------------------------------------------------------- legs: dark trousers, a red stripe, boots with a glowing sole
def leg(outer):
    def f(n, x, y, w, h):
        s = lit(n)
        if n == 'top': return jit(COAL, .05)
        if n == 'bottom': return jit(feather(.45), .05)
        if y == 11: return jit(mul(feather(.62), s), .04)
        if y >= 8: return jit(mul(hx('1b1419'), (1.25 if y == 8 else 1) * s), .05)
        if n == outer and x in (1, 2): return jit(mul(RED if x == 1 else DEEP, s * (1 - .05 * y)), .04)
        if n == 'front' and y == 5: return jit(mul(hx('3a2f38'), s), .05)
        return jit(mul(hx('2a222b'), (1.08 - .03 * y) * s), .06)
    return f
paint(box(0, 16, 4, 12, 4), leg('right')); paint(box(16, 48, 4, 12, 4), leg('left'))
def boot(outer):
    def f(n, x, y, w, h):
        if n in ('top', 'bottom'): return None
        if y == 8: return jit(hx('3b2a2c'), .04)
        if y == 9 and n == outer and x in (1, 2): return GOLD
        if y == 10 and n == 'front': return jit(COAL3, .05)
        return None
    return f
paint(box(0, 32, 4, 12, 4), boot('right')); paint(box(0, 48, 4, 12, 4), boot('left'))
im.save(sys.argv[1]); im.resize((512, 512), 0).save(sys.argv[1].replace('.png', '_big.png'))
