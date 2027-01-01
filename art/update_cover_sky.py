"""The picture of Fenix 3.0 for Discord: you and a friend in the clouds round the app, under a real blue sky.

  HERO_LIGHT=day WORLD_SIZE=3000x3000 WORLD_SHOTS="hero:16:-12:CHEER@30:w,hero:-26:-12:DANCE@180:g" ... --tests '*WorldShots*'
  python3 art/update_cover_sky.py <folder with hero_*.png> <sky.jpg> <folder with cut-out clouds a..e.png> 3.0 out.png

The sky and the clouds are a photo: Poly Haven "kloofendal_48d_partly_cloudy_puresky" (CC0).
"""
import glob, os, random, sys
import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont
from scipy.ndimage import distance_transform_edt, gaussian_filter, map_coordinates

Image.MAX_IMAGE_PIXELS = None
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../app/src/main/res')
W, H, K = 1920, 1080, 1.5                   # the picture, and how much larger it is drawn
w, h = round(W * K), round(H * K)
px = lambda v: round(v * K)
font = lambda name, size: ImageFont.truetype(f'{ROOT}/font/{name}.ttf', px(size))
art = lambda name: Image.open(f'{ROOT}/drawable-nodpi/{name}').convert('RGBA')
rgb = lambda s: np.array([int(s[i:i + 2], 16) for i in (0, 2, 4)], float)
pic = lambda a: Image.fromarray(np.clip(a, 0, 255).astype('uint8'))


def ramp(stops, t):
    p = [s[0] for s in stops]; c = np.array([rgb(s[1]) for s in stops])
    return np.stack([np.interp(t, p, c[:, i]) for i in range(3)], -1)


def fade(size, stops, slant=0.0):
    y, x = np.mgrid[0:size[1], 0:size[0]].astype(float)
    return pic(ramp(stops, y / max(size[1] - 1, 1) + slant * (x / size[0] - 0.5))).convert('RGBA')


def shape(size, draw):
    """A mask drawn four times larger, for clean edges."""
    m = Image.new('L', (size[0] * 4, size[1] * 4)); draw(ImageDraw.Draw(m), 4); return m.resize(size, Image.LANCZOS)


def rounded(size, r):
    return shape(size, lambda d, q: d.rounded_rectangle((0, 0, size[0] * q - 1, size[1] * q - 1), r * q, fill=255))


def masked(im, m):
    im = im.copy(); im.putalpha(ImageChops.multiply(im.getchannel('A'), m)); return im


def line(mask, wide, colour, top=1.0, bottom=1.0):
    """A line just inside [mask], brighter at the top than at the bottom."""
    d = distance_transform_edt(np.pad(np.asarray(mask) > 127, 1))[1:-1, 1:-1]; a = np.clip(1 - np.abs(d - wide * K / 2 - 0.5) / (wide * K / 2 + 0.5), 0, 1)
    a *= np.linspace(top, bottom, mask.height)[:, None]
    return Image.fromarray(np.dstack([np.full(a.shape, c) for c in colour] + [a * 255]).astype('uint8'), 'RGBA')


def sky(photo):
    im = Image.open(photo).convert('RGB'); f = im.width / 2000
    c = im.crop((round(640 * f), round(92 * f), round(1360 * f), round(497 * f))).transpose(Image.FLIP_LEFT_RIGHT).resize((w, h), Image.LANCZOS)
    a = np.asarray(c).astype(float) / 255
    y, x = np.mgrid[0:h, 0:w].astype(float); x /= w; y /= h
    # the photo's blue made the blue of Fenix, clouds left white
    lum = a @ [.3, .59, .11]; white = np.clip(1.25 - (a.max(-1) - a.min(-1)) * 3.1, 0, 1)[..., None]
    blue = ramp([(0, '1E74F2'), (0.45, '4BA2FF'), (0.8, '9FD3FF'), (1, 'D6EEFF')], y) / 255
    blue = np.clip(blue * (0.62 + 0.72 * lum[..., None]), 0, 1)
    g = np.clip((lum - 0.42) / 0.50, 0, 1)[..., None]; puff = np.array([.66, .82, .99]) * (1 - g) + np.array([1, 1, 1]) * g
    c = blue * (1 - white) + puff * white
    sun = np.hypot((x - 0.236) * w / h, y - 0.36)
    c = 1 - (1 - c) * (1 - 0.62 * np.exp(-(sun / 0.30) ** 2)[..., None] * np.array([1, .97, .90]))
    mid = np.hypot((x - 0.5) * w / h * 0.72, y - 0.30)      # a soft light behind the number
    c = 1 - (1 - c) * (1 - 0.34 * np.exp(-(mid / 0.34) ** 2)[..., None])
    return pic(c * 255).filter(ImageFilter.GaussianBlur(1.6 * K)).convert('RGBA')


def glass(mask, sky_im, body, depth=26):
    """[mask] as a thick piece of polished blue glass: round edges that catch the light and the sky on its face."""
    m = np.asarray(mask).astype(float) / 255
    d = distance_transform_edt(m > 0.5); r = depth * K
    z = np.sqrt(np.clip(1 - (1 - np.clip(d / r, 0, 1)) ** 2, 0, 1)) * r; z = gaussian_filter(z, 2.2 * K)
    gy, gx = np.gradient(z); n = np.dstack([-gx, -gy, np.ones_like(z)]); n /= np.linalg.norm(n, axis=-1, keepdims=True)
    ys = np.where(m.any(1))[0]; y0, y1 = ys[0], ys[-1]
    t = np.clip((np.mgrid[0:h, 0:w][0] - y0) / (y1 - y0), 0, 1)
    c = ramp(body, t) / 255
    lamp = np.array([-.46, -.70, .55]); lamp /= np.linalg.norm(lamp)
    lit = np.clip(n @ lamp, 0, 1); c = c * (0.58 + 0.62 * lit[..., None])
    # the sky, bent by the edges
    s = np.asarray(sky_im.convert('RGB').filter(ImageFilter.GaussianBlur(5 * K))).astype(float) / 255
    Y, X = np.mgrid[0:h, 0:w].astype(float); q = [np.clip(h * 0.95 - Y * 0.9 + n[..., 1] * 260 * K, 0, h - 1), np.clip(X + n[..., 0] * 260 * K, 0, w - 1)]
    bent = np.dstack([map_coordinates(s[..., i], q, order=1) for i in range(3)])
    edge = (1 - n[..., 2]) ** 1.3; k = np.clip(0.16 + 0.75 * edge, 0, 0.8)[..., None]
    c = 1 - (1 - c) * (1 - bent * k * (0.45 + 0.55 * lit[..., None]))
    half = lamp + np.array([0, 0, 1]); half /= np.linalg.norm(half)
    c += (np.clip(n @ half, 0, 1) ** 70 * 0.95 * (edge > 0.02))[..., None]
    # a broad gleam over the upper left
    gleam = np.clip(1 - np.abs((X / w - 0.5) * 1.5 + (Y - y0) / (y1 - y0) * 0.42 - 0.02) / 0.055, 0, 1) * (1 - edge).clip(0, 1)
    c += 0.16 * gaussian_filter(gleam, 2)[..., None]
    c += (np.clip(n @ np.array([.5, .8, .1]), 0, 1) ** 3 * 0.5)[..., None] * np.array([.35, .75, 1])   # light from the clouds below
    return Image.fromarray(np.dstack([np.clip(c, 0, 1) * 255, m * 255]).astype('uint8'), 'RGBA')


def moved(im, dx, dy):
    o = Image.new(im.mode, im.size); o.paste(im, (round(dx), round(dy))); return o


def shadow(im, blur, dy, strength, colour=(8, 34, 92)):
    a = im.getchannel('A').filter(ImageFilter.GaussianBlur(blur * K)).point(lambda v: round(v * strength))
    s = Image.new('RGBA', im.size, colour + (0,)); s.putalpha(moved(a, 0, dy * K)); return s


def add(base, light, strength=1.0):
    """[light] (RGB, black = nothing) added like light is."""
    a, b = np.asarray(base.convert('RGB')).astype(float) / 255, np.asarray(light.convert('RGB')).astype(float) / 255 * strength
    return pic((1 - (1 - a) * (1 - np.clip(b, 0, 1))) * 255).convert('RGBA')


def number(text, sky_im):
    m = Image.new('L', (w, h)); f = font('chakra_petch_bold', 500)
    ImageDraw.Draw(m).text((w / 2, px(292)), text, 255, f, 'mm')
    return glass(m, sky_im, [(0, '4A9BFF'), (0.35, '1F6BF5'), (1, '0A2FA8')])


def card():
    """The app in short: its bar, your games and Play."""
    cw, ch, p = px(1240), px(700), px(34)
    hull = rounded((cw, ch), px(62))
    im = masked(fade((cw, ch), [(0, '17356F'), (0.45, '0B1C42'), (1, '071330')], 0.16), hull)
    glow = np.zeros((ch, cw, 4)); y, x = np.mgrid[0:ch, 0:cw]; glow[..., :3] = (84, 160, 255)
    glow[..., 3] = 95 * np.exp(-((x / cw - 0.5) / 0.34) ** 2 - ((y / ch - 0.36) / 0.30) ** 2); im.alpha_composite(masked(Image.fromarray(glow.astype('uint8'), 'RGBA'), hull))
    d = ImageDraw.Draw(im)
    logo = art('logo_mark.png'); logo = logo.crop(logo.getbbox()); logo.thumbnail((px(78), px(66)), Image.LANCZOS); ly = p + px(44)
    im.alpha_composite(logo, (p + px(14), ly - logo.height // 2)); d.text((p + px(106), ly), 'Fenix Client', (255, 255, 255), font('chakra_petch_semibold', 48), 'lm')
    # what the app's bar has on its right: your coins and your face
    face = px(64); fx = cw - p - px(10) - face
    skin = art('skin_fenix.png'); head = skin.crop((8, 8, 16, 16)); head.alpha_composite(skin.crop((40, 8, 48, 16)))
    im.paste(head.resize((face, face), Image.NEAREST), (fx, ly - face // 2), rounded((face, face), px(18)))
    pill = (px(190), px(56)); pm = rounded(pill, px(28)); at = (fx - px(20) - pill[0], ly - pill[1] // 2)
    im.alpha_composite(masked(Image.new('RGBA', pill, (120, 180, 255, 46)), pm), at); im.alpha_composite(line(pm, 1.5, (170, 210, 255), .6, .2), at)
    for r, c in ((17, (92, 168, 255, 255)), (11, (12, 32, 74, 255)), (6, (92, 168, 255, 255))): d.ellipse((at[0] + px(32 - r), ly - px(r), at[0] + px(32 + r), ly + px(r)), fill=c)
    d.text((at[0] + px(64), ly), '3,000', (255, 255, 255), font('chakra_petch_semibold', 33), 'lm')
    y = p + px(104); g = px(24); tw = (cw - 2 * p - 2 * g) // 3; th = px(292)
    for i, (name, label) in enumerate((('planet_green', '1.21.11'), ('planet_frost', '26.4.1'), ('planet_blossom', '26.3'))):
        on = i == 1; x = p + i * (tw + g); tm = rounded((tw, th), px(40))
        t = masked(fade((tw, th), [(0, '3E8DFF'), (1, '123F9E')] if on else [(0, '24447E'), (1, '11264F')], 0.2), tm)
        s = round(th * (0.72 if on else 0.62)); pl = art(name + '.webp').resize((s, s), Image.LANCZOS); cy = round(th * 0.43)
        l = Image.new('RGBA', (tw, th)); l.paste(pl, ((tw - s) // 2, cy - s // 2)); t.alpha_composite(masked(shadow(l, 12, 14, 0.6, (3, 12, 40)), tm)); t.alpha_composite(l)
        ImageDraw.Draw(t).text((tw / 2, th - px(36)), label, (255, 255, 255) if on else (190, 213, 248), font('chakra_petch_semibold', 36), 'mm')
        t.alpha_composite(line(tm, 4 if on else 2, (190, 224, 255) if on else (120, 165, 230), 1 if on else .7, .55 if on else .25))
        if on: l = Image.new('RGBA', (cw, ch)); l.paste(t, (x, y)); im.alpha_composite(masked(shadow(l, 26, 0, 0.75, (70, 150, 255)), hull))
        im.alpha_composite(t, (x, y))
    # Play, with the app's cut corners
    y += th + g; bw, bh = cw - 2 * p, ch - p - y; c = px(48); e = px(16)
    bm = shape((bw, bh), lambda d, q: d.polygon([(a * q, b * q) for a, b in [(e, 0), (bw - c, 0), (bw, c), (bw, bh - e), (bw - e, bh), (c, bh), (0, bh - c), (0, e)]], fill=255))
    b = masked(fade((bw, bh), [(0, '5AABFF'), (0.48, '2A79F8'), (0.52, '1F6BF0'), (1, '0E45C4')]), bm)
    shine = Image.new('RGBA', (bw, bh)); q = ImageDraw.Draw(shine)
    for a, z, o in ((.70, .82, 44), (.84, .87, 30)): q.polygon([(bw * z + bh * .25, 0), (bw * a + bh * .25, 0), (bw * a - bh * .25, bh), (bw * z - bh * .25, bh)], fill=(255, 255, 255, o))
    b.alpha_composite(masked(shine, bm)); b.alpha_composite(line(bm, 3, (205, 232, 255), .95, .12))
    f = font('chakra_petch_bold', 92); word = Image.new('RGBA', (bw, bh)); q = ImageDraw.Draw(word); tx = q.textlength('Play', f); x0 = (bw - tx - px(92)) / 2; ym = bh / 2
    q.polygon([(x0, ym - px(34)), (x0 + px(58), ym), (x0, ym + px(34))], fill='white'); q.text((x0 + px(92), ym - px(3)), 'Play', 'white', f, 'lm')
    b.alpha_composite(shadow(word, 6, 5, 0.45, (4, 24, 90))); b.alpha_composite(word)
    l = Image.new('RGBA', (cw, ch)); l.paste(b, (p, y)); im.alpha_composite(masked(shadow(l, 20, 4, 0.55, (40, 120, 255)), hull)); im.alpha_composite(b, (p, y))
    im.alpha_composite(line(hull, 3, (176, 214, 255), .95, .35)); return im


def tilt(im, quad):
    a, b = [], []
    for (X, Y), (u, v) in zip(quad, ((0, 0), (im.width, 0), (im.width, im.height), (0, im.height))):
        a += [[X, Y, 1, 0, 0, 0, -u * X, -u * Y], [0, 0, 0, X, Y, 1, -v * X, -v * Y]]; b += [u, v]
    return im.transform((w, h), Image.PERSPECTIVE, np.linalg.solve(np.array(a, float), np.array(b, float)), Image.BICUBIC)


def player(im, at, tall, turn, sun):
    """A player standing with the middle of the picture at [at]: black clothes that show their shape, and the sky round their edges."""
    im = im.crop(im.getbbox()); s = tall * K / im.height; im = im.resize((round(im.width * s), round(im.height * s)), Image.LANCZOS).rotate(turn, Image.BICUBIC, expand=True)
    l = Image.new('RGBA', (w, h)); l.paste(im, (round(at[0] * K - im.width / 2), round(at[1] * K - im.height / 2)))
    a = np.asarray(l).astype(float) / 255; c, m = a[..., :3], a[..., 3]
    dark = np.clip(1 - c.max(-1) / 0.22, 0, 1)[..., None]
    c = c + dark * (c * 2.2 + np.array([.020, .030, .055]))                                   # blacks with some of the sky in them
    y = np.mgrid[0:h, 0:w][0] / h; c = 1 - (1 - c) * (1 - np.array([.10, .20, .38]) * (np.clip(y - 0.45, 0, 1) * 0.9)[..., None])   # light up from the clouds
    def rim(dx, dy, wide): return np.clip(gaussian_filter(m, wide * K * 0.35) - gaussian_filter(np.asarray(moved(Image.fromarray((m * 255).astype('uint8')), dx * wide * K, dy * wide * K)).astype(float) / 255, wide * K * 0.5), 0, 1) * m
    c = 1 - (1 - c) * (1 - np.clip(rim(sun, .75, 3.2) * 0.80, 0, 1)[..., None] * np.array([1, .96, .88]))
    c = 1 - (1 - c) * (1 - np.clip(rim(-sun, .1, 3) * 0.50, 0, 1)[..., None] * np.array([.45, .74, 1]))
    return Image.fromarray(np.dstack([np.clip(c, 0, 1) * 255, m * 255]).astype('uint8'), 'RGBA')


def cloud(src, name, at, wide, blur, alpha=1.0, flip=False, tint=(1, 1, 1)):
    im = Image.open(f'{src}/{name}.png').convert('RGBA')
    if flip: im = im.transpose(Image.FLIP_LEFT_RIGHT)
    a = np.asarray(im).astype(float) / 255; a[..., :3] *= a[..., 3:]; W2, H2 = round(wide * K), round(im.height * wide * K / im.width)
    a = np.dstack([np.asarray(Image.fromarray(a[..., i].astype('float32')).resize((W2, H2), Image.BICUBIC)) for i in range(4)])
    l = np.zeros((h, w, 4)); x, y = round(at[0] * K - W2 / 2), round(at[1] * K - H2 / 2); x0, y0, x1, y1 = max(x, 0), max(y, 0), min(x + W2, w), min(y + H2, h)
    l[y0:y1, x0:x1] = a[y0 - y:y1 - y, x0 - x:x1 - x]
    if blur: l = gaussian_filter(l, (blur * K, blur * K, 0), mode='nearest')
    o = np.clip(l[..., 3:], 0, 1); c = np.clip(l[..., :3] / np.maximum(o, 1e-4), 0, 1) * tint
    return Image.fromarray((np.dstack([c, o * alpha]) * 255).clip(0, 255).astype('uint8'), 'RGBA')


def bat(at, size, turn, up, blur=0):
    """One of the two bats that fly round the wings in the game."""
    b = art('gloves_vampire.png').crop((1, 21, 15, 28) if up else (17, 22, 31, 28)); k = max(1, px(size) // b.width)
    b = b.resize((b.width * k, b.height * k), Image.NEAREST).rotate(turn, Image.BICUBIC, expand=True)
    l = Image.new('RGBA', (w, h)); l.paste(b, (px(at[0]) - b.width // 2, px(at[1]) - b.height // 2)); return l.filter(ImageFilter.GaussianBlur(blur * K)) if blur else l


def sparks(n, seed, size, blur):
    r = random.Random(seed); l = Image.new('RGB', (w, h)); d = ImageDraw.Draw(l)
    for _ in range(n):
        x, y, s, a = r.uniform(0, w), r.uniform(0, h * 0.86), r.uniform(.5, 1) * size * K, r.uniform(0, 1.57); v = r.uniform(.5, 1)
        d.polygon([(x + s * np.cos(a + k * 1.5708), y + s * np.sin(a + k * 1.5708)) for k in range(4)], fill=tuple(int(k * v) for k in (235, 246, 255)))
    return l.filter(ImageFilter.GaussianBlur(blur * K))


def picture(heroes, photo, clouds, text):
    hero = lambda n: Image.open(sorted(glob.glob(f'{heroes}/{n}'))[0]).convert('RGBA')
    im = sky(photo); back = im.copy()
    n = number(text, back); im = add(im, sparks(40, 4, 3.2, .5), .8)
    im.alpha_composite(shadow(n, 34, 26, 0.50)); side = Image.new('RGBA', (w, h), (7, 30, 112, 0)); side.putalpha(n.getchannel('A'))
    for k in range(px(20), 0, -1): im.alpha_composite(moved(side, 0, k))
    im.alpha_composite(n)
    im.alpha_composite(cloud(clouds, 'b', (700, 470), 620, 2, .96)); im.alpha_composite(cloud(clouds, 'e', (1290, 480), 620, 2, .92, True))
    q = [(x * K, y * K) for x, y in ((548, 462), (1372, 462), (1476, 1000), (444, 1000))]; c = tilt(card(), q)
    im.alpha_composite(shadow(c, 50, 40, 0.60)); side = Image.new('RGBA', (w, h), (20, 74, 190, 0)); side.putalpha(c.getchannel('A'))
    for k in range(px(24), 0, -1): im.alpha_composite(moved(side, 0, k))
    im.alpha_composite(c)
    left, right = player(hero('hero_*CHEER*'), (312, 618), 765, 5, 1), player(hero('hero_*DANCE*'), (1636, 622), 795, -4, 1)
    for p in (left, right): im.alpha_composite(shadow(p, 26, 18, 0.42)); im.alpha_composite(p)
    im.alpha_composite(bat((520, 118), 96, -14, True)); im.alpha_composite(bat((92, 150), 72, 12, False, .6))
    for a in (('b', (210, 985), 900, 3, 1), ('a', (1730, 985), 820, 3, 1, True), ('e', (760, 1068), 900, 2.5, 1), ('b', (1250, 1076), 780, 3, 1, True), ('c', (60, 1040), 560, 4, 1)): im.alpha_composite(cloud(clouds, *a))
    # a last touch of contrast, and a little darker into the corners
    a = np.asarray(im.convert('RGB').resize((W, H), Image.LANCZOS)).astype(float) / 255; a = a + 0.10 * (a - 0.5) * (1 - np.abs(2 * a - 1))
    y, x = np.mgrid[0:H, 0:W]; a *= (1 - 0.16 * np.clip(np.hypot((x / W - .5) * 1.25, (y / H - .5) * 1.1) - .45, 0, 1) * 2)[..., None]
    return pic(a * 255).filter(ImageFilter.UnsharpMask(1.2, 45, 2))


if __name__ == '__main__': picture(*sys.argv[1:5]).save(sys.argv[5])
