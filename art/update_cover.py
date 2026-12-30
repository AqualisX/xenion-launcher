"""The picture that goes with an update: you and a friend in our own skin round a tilted card of the app, on a warm red sky.

  WORLD_SIZE=2400x2400 WORLD_SHOTS="hero:30:6:CHEER@60:w,hero:-32:-6:WAVE@120:g,hero:30:-12:1" ... --tests '*WorldShots*'
  python3 art/update_cover.py <folder with hero_*.png>                 the two layers in the app (the version is written between them)
  python3 art/update_cover.py <folder with hero_*.png> 2.31 out.png    one picture with its version, for the website and Discord
"""
import glob, os, random, sys
import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../app/src/main/res')
W, H, K = 1280, 720, 2                      # the picture, and how much larger it is drawn
w, h = W * K, H * K
font = lambda name, size: ImageFont.truetype(f'{ROOT}/font/{name}.ttf', round(size * K))
art = lambda name: Image.open(f'{ROOT}/drawable-nodpi/{name}').convert('RGBA')
rgb = lambda s: tuple(int(s[i:i + 2], 16) for i in (0, 2, 4))


def ramp(stops, t):
    """Colours along [t] (0..1 array) from (place, hex) stops."""
    p = [s[0] for s in stops]; c = np.array([rgb(s[1]) for s in stops], float)
    return np.stack([np.interp(t, p, c[:, i]) for i in range(3)], -1)


def sky():
    y, x = np.mgrid[0:h, 0:w].astype(float); x /= w; y /= h
    c = ramp([(0, 'FFD9CC'), (0.34, 'F7A99C'), (0.66, 'E4574F'), (1, '8E1322')], np.clip(y * 0.86 + (x - 0.5) * 0.16 + 0.02, 0, 1))
    # the low sun behind the number, in soft rings
    r = np.hypot((x - 0.5) * w / h, y - 0.30)
    c += np.array([60, 44, 34]) * np.exp(-(r / 0.34) ** 2)[..., None]
    c -= 46 * np.clip(np.hypot((x - 0.5) * 1.25, (y - 0.45) * 1.1) - 0.45, 0, 1)[..., None]
    c += np.random.default_rng(1).normal(0, 1.2, (h, w, 1))      # keeps the long gradients from banding
    return Image.fromarray(np.clip(c, 0, 255).astype('uint8')).convert('RGBA')


def rounded(size, r, fill):
    m = Image.new('L', size, 0); ImageDraw.Draw(m).rounded_rectangle((0, 0, size[0] - 1, size[1] - 1), r, fill=255)
    im = fill if isinstance(fill, Image.Image) else Image.new('RGBA', size, fill)
    im = im.copy(); im.putalpha(ImageChops.multiply(im.getchannel('A'), m)); return im


def fade(size, stops, across=False):
    t = np.linspace(0, 1, size[0] if across else size[1])
    c = ramp(stops, t).astype('uint8')
    a = np.repeat(c[None], size[1], 0) if across else np.repeat(c[:, None], size[0], 1)
    return Image.fromarray(a).convert('RGBA')


def card():
    """The app in short: its bar, your games as planets and Play."""
    cw, ch, p = 860 * K, 470 * K, 24 * K
    im = rounded((cw, ch), 44 * K, fade((cw, ch), [(0, '2A1318'), (0.5, '16090D'), (1, '0D0608')]))
    d = ImageDraw.Draw(im)
    logo = art('logo_mark.png'); logo = logo.crop(logo.getbbox()); logo.thumbnail((54 * K, 46 * K), Image.LANCZOS)
    im.alpha_composite(logo, (p + 14 * K, p + 12 * K))
    d.text((p + 82 * K, p + 35 * K), 'Fenix Client', (246, 238, 238), font('chakra_petch_semibold', 34), 'lm')
    y = p + 84 * K; g = 16 * K; tw = (cw - 2 * p - 2 * g) // 3; th = 172 * K
    for i, name in enumerate(('planet_green', 'planet_blossom', 'planet_crystal')):
        on = i == 1; x = p + i * (tw + g)
        t = rounded((tw, th), 28 * K, fade((tw, th), [(0, '5A1520'), (1, '2A0A10')] if on else [(0, '2B171C'), (1, '1B0E12')]))
        e = ImageDraw.Draw(t); e.rounded_rectangle((K, K, tw - K, th - K), 27 * K, outline=(255, 92, 100, 255) if on else (70, 50, 55, 255), width=(3 if on else 2) * K)
        s = round(th * (0.80 if on else 0.68)); pl = art(name + '.webp').resize((s, s), Image.LANCZOS)
        disc = Image.new('L', (s * 2, s * 2), 0); ImageDraw.Draw(disc).ellipse((6, 6, s * 2 - 6, s * 2 - 6), fill=255); pl.putalpha(disc.resize((s, s), Image.LANCZOS))
        t.alpha_composite(pl, ((tw - s) // 2, (th - s) // 2)); im.alpha_composite(t, (x, y))
    # Play, with the app's cut corners
    y += th + g; bw, bh = cw - 2 * p, ch - p - y; c = 34 * K
    b = fade((bw, bh), [(0, 'F43A48'), (1, 'B40F24')]); m = Image.new('L', (bw, bh), 0)
    ImageDraw.Draw(m).polygon([(12 * K, 0), (bw - c, 0), (bw, c), (bw, bh - 12 * K), (bw - 12 * K, bh), (c, bh), (0, bh - c), (0, 12 * K)], fill=255)
    l = Image.new('RGBA', (bw, bh)); ImageDraw.Draw(l).polygon([(bw * 0.72, 0), (bw * 0.86, 0), (bw * 0.79, bh), (bw * 0.65, bh)], fill=(255, 255, 255, 30)); b.alpha_composite(l)
    e = ImageDraw.Draw(b)
    f = font('chakra_petch_bold', 58); tx = e.textlength('Play', f); x0 = (bw - tx - 60 * K) / 2; ym = bh / 2
    e.polygon([(x0, ym - 22 * K), (x0 + 38 * K, ym), (x0, ym + 22 * K)], fill='white'); e.text((x0 + 60 * K, ym), 'Play', 'white', f, 'lm')
    b.putalpha(m); im.alpha_composite(b, (p, y))
    ImageDraw.Draw(im).rounded_rectangle((K, K, cw - K, ch - K), 43 * K, outline=(150, 74, 80, 255), width=2 * K)
    return im


def tilt(im, quad):
    """[im] stretched so its corners (left top, right top, right bottom, left bottom) land on [quad] of the whole picture."""
    a, b = [], []
    for (X, Y), (u, v) in zip(quad, ((0, 0), (im.width, 0), (im.width, im.height), (0, im.height))):
        a += [[X, Y, 1, 0, 0, 0, -u * X, -u * Y], [0, 0, 0, X, Y, 1, -v * X, -v * Y]]; b += [u, v]
    return im.transform((w, h), Image.PERSPECTIVE, np.linalg.solve(np.array(a, float), np.array(b, float)), Image.BICUBIC)


def down(im, dy):
    """[im] moved down by [dy], with nothing coming back in at the top."""
    o = Image.new(im.mode, im.size); o.paste(im, (0, round(dy))); return o


def shade(im, blur, dy, strength, colour=(60, 4, 12)):
    a = im.getchannel('A').filter(ImageFilter.GaussianBlur(blur * K)).point(lambda v: round(v * strength))
    s = Image.new('RGBA', im.size, colour + (0,)); s.putalpha(down(a, dy * K)); return s


def put(base, im, at, tall, turn=0.0, blur=0.0, flip=False):
    """A cut-out standing with its middle at [at], [tall] high; far or very near ones a little out of focus."""
    im = im.crop(im.getbbox())
    if flip: im = im.transpose(Image.FLIP_LEFT_RIGHT)
    s = tall * K / im.height; im = im.resize((round(im.width * s), round(im.height * s)), Image.LANCZOS)
    if turn: im = im.rotate(turn, Image.BICUBIC, expand=True)
    l = Image.new('RGBA', (w, h)); x, y = round(at[0] * K - im.width / 2), round(at[1] * K - im.height / 2)
    l.paste(im, (x, y))
    base.alpha_composite(shade(l, 22, 16, 0.42))
    base.alpha_composite(l.filter(ImageFilter.GaussianBlur(blur * K)) if blur else l)


def cube(size, turn, tip, colours, seed):
    """A block of our own: rounded light on its edges, soft 8 x 8 squares, seen a little from above."""
    n = size * K; im = Image.new('RGBA', (n * 2, n * 2)); r = random.Random(seed)
    a, b = np.radians(turn), np.radians(tip)
    ry = np.array([[np.cos(a), 0, np.sin(a)], [0, 1, 0], [-np.sin(a), 0, np.cos(a)]]); rx = np.array([[1, 0, 0], [0, np.cos(b), -np.sin(b)], [0, np.sin(b), np.cos(b)]])
    m = rx @ ry; d = ImageDraw.Draw(im)
    see = lambda q: (n + q[0] * n * 0.62 * 4 / (4 - q[2]), n - q[1] * n * 0.62 * 4 / (4 - q[2]))
    faces = [((0, 1, 0), (-1, 1, -1), (2, 0, 0), (0, 0, 2)), ((0, -1, 0), (-1, -1, 1), (2, 0, 0), (0, 0, -2)), ((0, 0, 1), (-1, 1, 1), (2, 0, 0), (0, -2, 0)),
             ((0, 0, -1), (1, 1, -1), (-2, 0, 0), (0, -2, 0)), ((1, 0, 0), (1, 1, 1), (0, 0, -2), (0, -2, 0)), ((-1, 0, 0), (-1, 1, -1), (0, 0, 2), (0, -2, 0))]
    for nrm, o, u, v in faces:
        q = m @ np.array(nrm, float)
        if q[2] <= 0.02: continue
        lit = 0.42 + 0.62 * max(0.0, float(q @ np.array([-0.5, 0.66, 0.56]))); g = 8
        for i in range(g):
            for j in range(g):
                c = np.array(rgb(colours[r.choice((0, 0, 0, 1, 1, 2))]), float) * lit * (1.16 if i == 0 or j == 0 else 1)
                p = [m @ (np.array(o, float) + np.array(u) * x / g + np.array(v) * y / g) for x, y in ((i, j), (i + 1.03, j), (i + 1.03, j + 1.03), (i, j + 1.03))]
                d.polygon([see(k) for k in p], fill=tuple(int(min(255, k)) for k in c))
    return im


def embers(base, n, seed, near):
    r = random.Random(seed); l = Image.new('RGBA', (w, h)); d = ImageDraw.Draw(l)
    for _ in range(n):
        x, y = r.uniform(0, w), r.uniform(h * 0.05, h); s = r.uniform(2, 5) * K * (2.2 if near else 1); a = r.uniform(0, 1.57)
        d.polygon([(x + s * np.cos(a + k * 1.5708), y + s * np.sin(a + k * 1.5708)) for k in range(4)], fill=r.choice([(255, 226, 170), (255, 150, 92), (255, 92, 84)]) + (r.randint(130, 235),))
    glow = l.filter(ImageFilter.GaussianBlur(7 * K)); base.alpha_composite(glow); base.alpha_composite(l.filter(ImageFilter.GaussianBlur(3 * K if near else 0.6 * K)))


def number(text):
    """The version, large behind the card. The app writes the same itself (UpdateCover)."""
    f = font('chakra_petch_bold', 300); l = Image.new('L', (w, h), 0)
    ImageDraw.Draw(l).text((w / 2, 222 * K), text, 255, f, 'mm')
    t = fade((w, h), [(0, 'FF5A55'), (0.12, 'F0303E'), (0.5, 'A60B20'), (1, 'A60B20')]); t.putalpha(l); return t


def layers(src):
    hero = lambda n: Image.open(sorted(glob.glob(f'{src}/{n}'))[0]).convert('RGBA')
    ember, night = ('E4483C', 'C32F2C', 'FF9A4A'), ('2B1B22', '20131A', '3A242C')
    back = sky(); embers(back, 60, 3, False)
    put(back, cube(60, 28, 24, night, 1), (216, 92), 78, 14, 1.6); put(back, cube(60, -24, 30, ember, 2), (1010, 70), 62, -12, 2.0); put(back, cube(60, 40, 20, ember, 3), (408, 150), 44, 8, 2.4)
    front = Image.new('RGBA', (w, h))
    q = [(330, 296), (950, 296), (1040, 700), (240, 700)]; q = [(x * K, y * K) for x, y in q]
    c = tilt(card(), q)
    side = Image.new('RGBA', (w, h), rgb('5E0E1A') + (0,)); side.putalpha(c.getchannel('A'))     # its thickness
    front.alpha_composite(shade(c, 40, 30, 0.75, (50, 0, 8)))
    for k in range(16, 0, -1): front.alpha_composite(down(side, k * K))
    front.alpha_composite(c)
    put(front, hero('hero_*CHEER*'), (150, 470), 560, 9)
    put(front, hero('hero_*WAVE*'), (1136, 500), 600, -8)
    put(front, cube(90, 32, 26, night, 5), (1010, 690), 150, 10, 2.6); put(front, cube(90, -30, 22, ember, 6), (300, 694), 130, -14, 2.6)
    embers(front, 16, 9, True)
    return back, front


if __name__ == '__main__':
    back, front = layers(sys.argv[1])
    if len(sys.argv) > 3:
        t = number(sys.argv[2]); back.alpha_composite(shade(t, 18, 14, 0.5)); back.alpha_composite(t); back.alpha_composite(front)
        back.convert('RGB').resize((W, H), Image.LANCZOS).save(sys.argv[3])
    else:
        out = f'{ROOT}/drawable-nodpi'
        back.convert('RGB').resize((W // 2, H // 2), Image.LANCZOS).save(f'{out}/update_back.webp', quality=82, method=6)
        front.resize((W * 3 // 4, H * 3 // 4), Image.LANCZOS).save(f'{out}/update_front.webp', quality=84, method=6)
        for n in ('back', 'front'): print(n, os.path.getsize(f'{out}/update_{n}.webp'))
