"""The wide picture over the questions in Discord, in the style of the version covers (update_cover_sky.py).

  node shot.js 2880 "v=G&word=help&k=.86&y=0.02&gap=110"      # in art/number, see its README
  python3 art/help_cover.py <folder with hero_*.png> <sky.jpg> <folder with clouds a..e.png> word.png out.png
"""
import glob, sys
import numpy as np
from PIL import Image, ImageFilter
import update_cover_sky as u
from update_cover_sky import K, W, add, bat, cloud, pic, player, shadow, sky, sparks, star, w, h

TALL = 660


def picture(heroes, photo, clouds, word):
    hero = lambda n: Image.open(sorted(glob.glob(f'{heroes}/{n}'))[0]).convert('RGBA')
    im = add(sky(photo), sparks(40, 4, 3.2, .5), .8)
    n = Image.open(word).convert('RGBA'); n = n.crop(n.getbbox()); s = 900 * K / n.width; n = n.resize((round(n.width * s), round(n.height * s)), Image.LANCZOS)
    l = Image.new('RGBA', (w, h)); x, y = (w - n.width) // 2 + round(8 * K), round(306 * K - n.height / 2); l.paste(n, (x, y))
    halo = Image.new('RGBA', (w, h), (255, 255, 255, 0)); halo.putalpha(l.getchannel('A').filter(ImageFilter.GaussianBlur(46 * K)).point(lambda v: round(v * .5))); im.alpha_composite(halo)
    im.alpha_composite(shadow(l, 20, 24, 0.42)); im.alpha_composite(l); im = add(im, star((x / K + 42, y / K + 26), 120)); im = add(im, star(((x + n.width) / K - 60, y / K + 30), 66), .8)
    left, right = player(hero('hero_*CHEER*'), (238, 452), 690, 5, 1), player(hero('hero_*DANCE*'), (1690, 462), 735, -4, 1)
    for p in (left, right): im.alpha_composite(shadow(p, 26, 18, 0.42)); im.alpha_composite(p)
    im.alpha_composite(bat((600, 74), 84, -14, True)); im.alpha_composite(bat((1352, 84), 64, 12, False, .6))
    for a in (('b', (230, 625), 900, 3, 1), ('a', (1730, 645), 760, 3, 1, True), ('e', (720, 655), 860, 2.5, 1), ('b', (1210, 660), 760, 3, 1, True), ('c', (60, 660), 520, 4, 1)): im.alpha_composite(cloud(clouds, *a))
    a = np.asarray(im.convert('RGB').resize((W, u.H), Image.LANCZOS).crop((0, 0, W, TALL))).astype(float) / 255; a = a + 0.10 * (a - 0.5) * (1 - np.abs(2 * a - 1))
    return pic(a * 255).filter(ImageFilter.UnsharpMask(1.2, 45, 2))


if __name__ == '__main__': picture(*sys.argv[1:5]).save(sys.argv[5])
