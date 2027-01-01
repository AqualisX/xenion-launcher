"""The small white shapes the in-game mods are drawn with (tinted when drawn): a thin ring, a soft
line whose edges fade out, and an arrow. Run: python3 art/gen_hud.py"""
import math, os
from PIL import Image, ImageDraw, ImageFilter
OUT = os.path.join(os.path.dirname(__file__), '..', 'client-mod/src/main/resources/assets/xenion-client/textures/gui/sprites/glass')

def white(alpha): 
    im = Image.new('RGBA', alpha.size, (255, 255, 255, 0)); im.putalpha(alpha); return im

def save(name, alpha): white(alpha).save(os.path.join(OUT, name + '.png'), optimize=True)

def drawn(size, paint, k=8):
    big = Image.new('L', (size * k, size * k), 0); paint(ImageDraw.Draw(big), size * k); return big.resize((size, size), Image.LANCZOS)

save('ring', drawn(64, lambda d, s: d.ellipse((s * .06, s * .06, s * .94, s * .94), outline=255, width=int(s * .1))))
save('arrow', drawn(64, lambda d, s: d.polygon([(s * .14, s * .16), (s * .9, s * .5), (s * .14, s * .84), (s * .34, s * .5)], fill=255)))
soft = Image.new('L', (4, 64))
for y in range(64):
    t = abs((y + .5) / 32 - 1)
    v = round(255 * math.exp(-(t * 2.1) ** 2) * (1 - t ** 6))
    for x in range(4): soft.putpixel((x, y), v)
save('soft', soft)
