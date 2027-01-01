"""The wide pictures over the bot's messages in Discord, one for each room: our blue, the star and a big 3D thing.

  node shot.js 2880 "v=G&word=ask&k=1.5&y=0.02&turn=-.5" "v=W&word=ask&k=1.2&y=0.02&turn=.45"      # in art/number, see its README; the same with word=load
  python3 art/room_covers.py <folder with the out_*.png> <folder for the pictures>
"""
import os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../app/src/main/res')
W, H = 2880, 990                            # drawn half as large again as it is saved
font = lambda name, size: ImageFont.truetype(f'{RES}/font/{name}.ttf', size)


# room: its big words, the small ones under them, and what stands on the right (a drawn sign, or planets)
ROOMS = {
    'questions': ('Questions?', 'Pick yours below', 'ask'),
    'download': ('Download', 'For Android 12 or newer', 'load'),
    'versions': ('Versions', 'See what you can play', ('frost', 'green', 'blossom')),
}


def sign(file, tall, turn):
    n = Image.open(file).convert('RGBA'); n = n.crop(n.getbbox())
    return n.resize((round(n.width * tall / n.height), tall), Image.LANCZOS).rotate(turn, Image.BICUBIC, expand=True)


def at(im, x, y):
    l = Image.new('RGBA', (W, H)); l.paste(im, (round(x - im.width / 2), round(y - im.height / 2))); return l


def shadow(l, blur, dy, strength, colour=(0, 20, 90)):
    m = Image.new('L', (W, H)); m.paste(l.getchannel('A').filter(ImageFilter.GaussianBlur(blur)).point(lambda v: round(v * strength)), (0, dy))
    s = Image.new('RGBA', (W, H), colour + (0,)); s.putalpha(m); return s


def picture(shots, big_words, words, thing):
    y, x = np.mgrid[0:H, 0:W]; t = np.clip(x / W * .75 + y / H * .25, 0, 1)[..., None]
    a = (np.array([12, 58, 214]) * (1 - t) + np.array([52, 140, 255]) * t) / 255
    light = np.exp(-((x - 2250) ** 2 + (y - 420) ** 2) / (2 * 560 ** 2))[..., None] * np.array([170, 220, 255]) / 255 * .55
    im = Image.fromarray(((1 - (1 - a) * (1 - light)) * 255).astype('uint8')).convert('RGBA')
    l = Image.new('RGBA', (W, H)); d = ImageDraw.Draw(l)
    for u, w in ((1180, 300), (1560, 90), (2500, 420)): d.polygon([(u + 420, 0), (u + 420 + w, 0), (u - 120 + w, H), (u - 120, H)], fill=(255, 255, 255, 20))
    im.alpha_composite(l)
    star = Image.open(f'{RES}/drawable-nodpi/logo_mark.png').convert('RGBA'); big = star.resize((1150, 1150), Image.LANCZOS); big.putalpha(big.getchannel('A').point(lambda v: v * 16 // 255)); im.alpha_composite(at(big, 330, 760))
    if isinstance(thing, str):
        big, small = f'{shots}/out_v_G_word_{thing}_k_1.5_y_0.02_turn_-.5.png', f'{shots}/out_v_W_word_{thing}_k_1.2_y_0.02_turn_.45.png'; behind = (small, small)
    else: big, *behind = [f'{RES}/drawable-nodpi/planet_{n}.webp' for n in thing]
    for file, (x, y, tall, turn) in zip(behind, ((2640, 300, 330, -14), (1840 if thing == 'ask' else 1745, 770, 240, 16))):
        l = at(sign(file, tall, turn).filter(ImageFilter.GaussianBlur(5)), x, y); im.alpha_composite(shadow(l, 20, 20, .35)); im.alpha_composite(l)
    l = at(sign(big, 800 if thing == 'ask' else 740, -6), 2240, 500); im.alpha_composite(shadow(l, 60, 0, .6, (200, 230, 255))); im.alpha_composite(shadow(l, 26, 36, .5)); im.alpha_composite(l)
    im.alpha_composite(star.resize((112, 112), Image.LANCZOS), (190, 196)); d = ImageDraw.Draw(im); d.text((330, 252), 'Fenix Client', 'white', font('chakra_petch_semibold', 66), 'lm')
    l = Image.new('RGBA', (W, H)); ImageDraw.Draw(l).text((180, 470), big_words, 'white', font('chakra_petch_bold', 250), 'lm'); im.alpha_composite(shadow(l, 14, 14, .4)); im.alpha_composite(l)
    d.text((190, 680), words, (222, 238, 255), font('chakra_petch_semibold', 84), 'lm')
    a = np.asarray(im.convert('RGB')).astype(float) / 255; a = a + .10 * (a - .5) * (1 - np.abs(2 * a - 1)); y, x = np.mgrid[0:H, 0:W]
    a *= (1 - .48 * np.clip(np.hypot((x / W - .5) * 1.5, (y / H - .5) * .9) - .45, 0, 1))[..., None]
    return Image.fromarray((a.clip(0, 1) * 255).astype('uint8')).resize((1920, 660), Image.LANCZOS).filter(ImageFilter.UnsharpMask(1.1, 40, 2))


if __name__ == '__main__':
    for room, what in ROOMS.items(): picture(sys.argv[1], *what).save(f'{sys.argv[2]}/{room}.jpg', quality=92, subsampling=0, optimize=True, progressive=True)
