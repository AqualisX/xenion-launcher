"""The Shop's capes and the little pictures its auras are made of, all drawn here.
   python3 art/gen_cosmetics.py
Writes cape_<name>.png / cape_tex_<name>.png and auras.png for the app, and the same for the game."""
import os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
APP = os.path.join(HERE, '../app/src/main/res/drawable-nodpi')
MOD = os.path.join(HERE, '../client-mod/src/main/resources/assets/xenion-client/textures')
S, W, H = 8, 80, 128          # a cape's outside is 10x16 at 8x
yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
V, U = yy / (H - 1), xx / (W - 1)


def rgb(*stops):
    """Colours down the cape: (place 0..1, (r, g, b)) …"""
    at = [s[0] for s in stops]
    return np.dstack([np.interp(V, at, [s[1][c] for s in stops]) for c in range(3)])


def image(a):
    return Image.fromarray(np.dstack([a.clip(0, 255), np.full((H, W), 255)]).astype(np.uint8), 'RGBA')


def folds(a, k=0.07):
    """Cloth: soft folds that grow to the hem, and a fine weave."""
    f = 1 + k * np.sin(U * 21 + np.sin(V * 3) * 0.8) * (0.3 + 0.7 * V)
    weave = 1 + 0.025 * np.where(((xx.astype(int) // 2) + (yy.astype(int) // 2)) % 2 == 0, 1, -1)
    return a * (f * weave)[..., None]


def layer():
    im = Image.new('RGBA', (W * 4, H * 4))
    return im, ImageDraw.Draw(im)


def down(im):
    return im.resize((W, H), Image.LANCZOS)


def glow(base, im, r, times=1):
    g = im.filter(ImageFilter.GaussianBlur(r))
    for _ in range(times):
        base.alpha_composite(g)
    base.alpha_composite(im)


def ember():
    im = image(folds(rgb((0, (26, 9, 11)), (0.45, (52, 10, 14)), (0.8, (120, 22, 16)), (1, (196, 58, 20)))))
    l, d = layer()
    # flames licking up from the hem, three depths
    for k, (col, top, n) in enumerate((((150, 26, 18, 255), 66, 6), ((224, 74, 22, 255), 44, 5), ((255, 178, 62, 255), 24, 4))):
        w = W * 4 / n
        for i in range(-1, n + 1):
            x = (i + 0.5 * (k % 2)) * w
            t = (H - top - 10 * ((i * 7 + k * 3) % 3)) * 4
            d.polygon([(x - w * .05, H * 4), (x + w * .10, t + (H * 4 - t) * .55), (x + w * .42, t + (H * 4 - t) * .30), (x + w * .46, t),
                       (x + w * .70, t + (H * 4 - t) * .36), (x + w * .92, t + (H * 4 - t) * .60), (x + w * 1.05, H * 4)], fill=col)
    im.alpha_composite(down(l).filter(ImageFilter.GaussianBlur(0.5)))
    # the bird: spread wings and a long tail, in one light colour
    l, d = layer()
    c = W * 2
    def both(p, f):
        d.polygon([(c + x * 4, y * 4) for x, y in p], fill=f); d.polygon([(c - x * 4, y * 4) for x, y in p], fill=f)
    f = (255, 206, 120, 255)
    both([(0, 30), (6, 33), (14, 27), (24, 16), (31, 14), (28, 23), (31, 24), (25, 32), (27, 34), (18, 41), (8, 44), (0, 46)], f)
    both([(0, 44), (5, 44), (4, 56), (9, 68), (3, 63), (0, 76)], f)
    d.polygon([(c - 10, 124), (c, 92), (c + 10, 124), (c, 140)], fill=f)
    glow(im, down(l), 3)
    return im, (26, 9, 11), (110, 30, 16)


def night():
    im = image(folds(rgb((0, (10, 13, 30)), (0.6, (22, 28, 62)), (1, (52, 48, 96))), 0.05))
    r = np.random.default_rng(5)
    d = ImageDraw.Draw(im)
    for _ in range(74):
        x, y = int(r.integers(3, W - 3)), int(r.integers(4, H - 40)); b = int(r.integers(90, 235))
        d.point((x, y), fill=(b, b, min(255, b + 20), 255))
    l, d = layer()
    # a thin moon, four bigger stars, and hills along the hem
    m = Image.new('L', l.size); md = ImageDraw.Draw(m)
    md.ellipse((92, 92, 212, 212), fill=255); md.ellipse((122, 78, 236, 192), fill=0)
    l.paste((244, 238, 214, 255), (0, 0), m)
    for x, y, s in ((58, 60, 4), (12, 24, 3), (60, 22, 3), (18, 78, 3)):
        d.polygon([(x * 4, (y - s) * 4), (x * 4 + 3, y * 4 - 3), ((x + s) * 4, y * 4), (x * 4 + 3, y * 4 + 3), (x * 4, (y + s) * 4), (x * 4 - 3, y * 4 + 3), ((x - s) * 4, y * 4), (x * 4 - 3, y * 4 - 3)], fill=(250, 246, 226, 255))
    glow(im, down(l), 4)
    l, d = layer()
    for k, (col, base, amp) in enumerate((((30, 30, 66, 255), 100, 9), ((16, 17, 40, 255), 112, 7))):
        d.polygon([(0, H * 4)] + [(x, (base + amp * np.sin(x / 46 + k * 2.2) - 3 * np.sin(x / 17 + k)) * 4) for x in range(0, W * 4 + 1, 4)] + [(W * 4, H * 4)], fill=col)
    im.alpha_composite(down(l))
    return im, (10, 13, 30), (40, 38, 78)


def forest():
    im = image(folds(rgb((0, (20, 38, 28)), (0.5, (28, 62, 40)), (1, (44, 92, 48)))))
    l, d = layer()
    # a vine down the middle with leaves on both sides
    pts = [(W * 2 + 30 * np.sin(y / 62), y) for y in range(24, H * 4 - 36, 4)]
    d.line(pts, fill=(150, 190, 96, 255), width=7, joint='curve')
    for i, y in enumerate(range(52, H * 4 - 60, 40)):
        x = W * 2 + 30 * np.sin(y / 62); s = 1 if i % 2 else -1; k = 1.0 + 0.35 * np.sin(y / H / 4 * np.pi)
        leaf = [(0, 0), (22, -26), (56, -34), (88, -18), (62, 2), (28, 8)]
        d.polygon([(x + s * a * k, y + b * k) for a, b in leaf], fill=(112, 172, 78, 255) if i % 3 else (168, 206, 96, 255))
        d.line([(x, y), (x + s * 74 * k, y - 18 * k)], fill=(58, 104, 52, 255), width=4)
    glow(im, down(l), 2)
    d = ImageDraw.Draw(im)
    d.rectangle((2, 2, W - 3, H - 3), outline=(150, 128, 70, 255)); d.rectangle((3, 3, W - 4, H - 4), outline=(96, 82, 46, 255))
    return im, (20, 38, 28), (36, 74, 42)


def blossom():
    im = image(folds(rgb((0, (250, 226, 230)), (0.55, (246, 196, 208)), (1, (226, 138, 164))), 0.05))
    l, d = layer()
    d.line([(-8, 150), (70, 122), (140, 128), (214, 84), (330, 70)], fill=(92, 58, 54, 255), width=13, joint='curve')
    d.line([(140, 128), (190, 170), (252, 180)], fill=(92, 58, 54, 255), width=9, joint='curve')
    d.line([(70, 122), (104, 74), (110, 40)], fill=(92, 58, 54, 255), width=8, joint='curve')
    r = np.random.default_rng(9)
    def flower(x, y, s, a0):
        for k in range(5):
            a = a0 + k * 2 * np.pi / 5
            cx, cy = x + np.cos(a) * s, y + np.sin(a) * s
            d.ellipse((cx - s * .78, cy - s * .78, cx + s * .78, cy + s * .78), fill=(255, 244, 246, 255) if k % 2 else (255, 230, 236, 255))
        d.ellipse((x - s * .42, y - s * .42, x + s * .42, y + s * .42), fill=(222, 92, 128, 255))
    for x, y, s in ((40, 134, 20), (112, 42, 18), (104, 92, 14), (156, 128, 24), (214, 84, 22), (280, 74, 18), (250, 182, 20), (196, 170, 13)):
        flower(x, y, s, r.random() * 6)
    for _ in range(17):   # petals on the wind
        x, y, s, a = r.random() * W * 4, 220 + r.random() * 270, 8 + r.random() * 8, r.random() * 6
        p = [(np.cos(a) * u - np.sin(a) * v, np.sin(a) * u + np.cos(a) * v) for u, v in ((-s, 0), (-s * .2, -s * .6), (s, -s * .2), (s * .7, s * .2), (0, s * .55))]
        d.polygon([(x + u, y + v) for u, v in p], fill=(255, 240, 244, 255))
    im.alpha_composite(down(l))
    return im, (240, 200, 210), (216, 132, 158)


def save_cape(name, made):
    front, top, hem = made
    tex = Image.new('RGBA', (64 * S, 32 * S))
    d = ImageDraw.Draw(tex)
    side = np.dstack([np.interp(V, [0, 1], [top[c], hem[c]]) for c in range(3)]) * 0.86
    inside = image(folds(side, 0.04))
    d.rectangle((S, 0, 21 * S - 1, S - 1), fill=top + (255,))
    tex.alpha_composite(inside.crop((0, 0, S, H)), (0, S)); tex.alpha_composite(inside.crop((0, 0, S, H)), (11 * S, S))
    tex.alpha_composite(inside, (12 * S, S)); tex.alpha_composite(front, (S, S))
    front.save(f'{APP}/cape_{name}.png', optimize=True)
    tex.save(f'{APP}/cape_tex_{name}.png', optimize=True)
    tex.save(f'{MOD}/cape/{name}.png', optimize=True)
    with open(f'{MOD}/cape/{name}.png.mcmeta', 'w') as f:
        f.write('{ "texture": { "blur": true } }\n')


SPRITES = {   # 8x8: . clear, 1..4 white to shade (tinted when drawn), a..d real colours
    'ember': ['........', '...22...', '..2112..', '.211112.', '.211112.', '..2112..', '...22...', '........'],
    'feather': ['......a.', '.....aa.', '...aab..', '..aabb..', '.aabbc..', '.abbc...', '.bcc....', 'c.......'],
    'petal': ['........', '..pp....', '.pppp.p.', '.pqpppp.', '..qqppp.', '...qqpp.', '....qq..', '........'],
    'curl': ['........', '...ppp..', '..ppppp.', '..pqqpp.', '...q.qp.', '......q.', '........', '........'],
    'flake': ['...1....', '.1.1.1..', '..111...', '1112111.', '..111...', '.1.1.1..', '...1....', '........'],
    'star': ['........', '...1....', '...1....', '.11111..', '...1....', '...1....', '........', '........'],
    'shard': ['...1....', '..112...', '..112...', '.11223..', '.11223..', '.11223..', '..123...', '...3....'],
    'fly': ['........', '...11...', '..1111..', '.111111.', '.111111.', '..1111..', '...11...', '........'],
}
COL = {'1': (255, 255, 255), '2': (222, 236, 250), '3': (168, 200, 236), 'a': (255, 232, 150), 'b': (255, 156, 58), 'c': (206, 48, 24),
       'p': (255, 206, 222), 'q': (240, 142, 176)}


def auras():
    sheet = Image.new('RGBA', (128, 32))
    g = np.mgrid[0:32, 0:32].astype(np.float32)
    r = np.hypot(g[0] - 15.5, g[1] - 15.5) / 15.5
    a = np.clip(1 - r, 0, 1) ** 2 * 255
    sheet.paste(Image.fromarray(np.dstack([np.full((32, 32), 255)] * 3 + [a]).astype(np.uint8), 'RGBA'), (0, 0))
    for i, rows in enumerate(SPRITES.values()):
        for y, row in enumerate(rows):
            for x, ch in enumerate(row):
                if ch != '.':
                    sheet.putpixel((32 + i * 8 + x, y), COL[ch] + (255,))
    sheet.save(f'{APP}/auras.png', optimize=True)
    sheet.save(f'{MOD}/cosmetic/auras.png', optimize=True)


if __name__ == '__main__':
    for name, f in (('ember', ember), ('night', night), ('forest', forest), ('blossom', blossom)):
        save_cape(name, f())
    auras()
