#!/usr/bin/env python3
"""Fenix Client's logo (a four-pointed star), app icon and name tag mark, all made from art/star_source.jpg.

Run from the repo root:  python3 art/gen_fenix.py
The star is blue on light grounds and the app icon, white on dark ones."""
import pathlib
import numpy as np
from PIL import Image, ImageDraw

ROOT = pathlib.Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"
MOD = ROOT / "client-mod/src/main/resources/assets/xenion-client/textures"

STAR_BLUE = (37, 99, 235)
WHITE = (255, 255, 255)


def star(colour, w):
    """The four-pointed star, w px wide, in one colour on a clear ground."""
    lum = np.asarray(Image.open(ROOT / "art/star_source.jpg").convert("L")).astype(np.float32)
    # the source is white on black: its brightness is the shape, less the JPEG's noise at both ends
    mask = Image.fromarray((((lum - 24) / 207).clip(0, 1) * 255).round().astype(np.uint8), "L")
    mask = mask.crop(mask.getbbox())
    mask = mask.resize((w, round(mask.height * w / mask.width)), Image.LANCZOS)
    out = Image.new("RGBA", mask.size, colour + (255,))
    out.putalpha(mask)
    return out


def centred(canvas, img, dx=0, dy=0):
    canvas.alpha_composite(img, ((canvas.width - img.width) // 2 + dx, (canvas.height - img.height) // 2 + dy))
    return canvas


def cape():
    """The Fenix cape (64x32 layout at 8x): near-black blue cloth, blue light rising from the hem, the white star."""
    s = 8
    w, h = 10 * s, 16 * s
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    v = yy / (h - 1)
    u = np.abs(xx / (w - 1) - 0.5) * 2
    weave = 1 + 0.05 * np.where(((xx.astype(int) // 2) + (yy.astype(int) // 2)) % 2 == 0, 1, -1)
    glow = np.clip((v - 0.42) / 0.58, 0, 1) ** 2.1 * (0.72 + 0.28 * np.cos(u * 2.6))
    r = (12 + 5 * (1 - v) + 18 * glow) * weave
    g = (15 + 6 * (1 - v) + 84 * glow) * weave
    b = (24 + 8 * (1 - v) + 206 * glow) * weave
    front = Image.fromarray(np.dstack([r, g, b, np.full_like(r, 255)]).clip(0, 255).astype(np.uint8), "RGBA")
    d = ImageDraw.Draw(front)
    d.rectangle((3, 3, w - 4, h - 4), outline=(24, 56, 122, 255))
    big = star(WHITE, 50)
    front.alpha_composite(big, ((w - 50) // 2, 30))
    tex = Image.new("RGBA", (64 * s, 32 * s))
    td = ImageDraw.Draw(tex)
    td.rectangle((0, s, 22 * s - 1, 17 * s - 1), fill=(13, 16, 26, 255))
    td.rectangle((s, 0, 21 * s - 1, s - 1), fill=(13, 16, 26, 255))
    inside = Image.fromarray(np.dstack([14 + 6 * v, 18 + 26 * v, 30 + 70 * v, np.full_like(v, 255)]).astype(np.uint8), "RGBA")
    tex.alpha_composite(inside, (12 * s, s))
    tex.alpha_composite(front, (s, s))
    return front, tex


def main():
    nodpi = RES / "drawable-nodpi"
    # adaptive icon: 432 px = 108 dp; the star stays inside the 66 dp safe circle
    fg = centred(Image.new("RGBA", (432, 432)), star(STAR_BLUE, 192))
    fg.save(nodpi / "ic_launcher_foreground.png", optimize=True)
    mono = Image.new("RGBA", fg.size, (255, 255, 255, 255))
    mono.putalpha(fg.split()[3])
    mono.save(nodpi / "ic_launcher_monochrome.png", optimize=True)
    (RES / "drawable/ic_launcher_background.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n<!-- made by art/gen_fenix.py -->\n'
        '<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">\n'
        '    <solid android:color="#FFFFFFFF"/>\n</shape>\n')
    leg = Image.new("RGBA", (192, 192))
    ImageDraw.Draw(leg).rounded_rectangle((8, 8, 184, 184), 42, fill=(255, 255, 255, 255))
    centred(leg, star(STAR_BLUE, 118)).save(RES / "mipmap-xxxhdpi/ic_launcher.png", optimize=True)

    star(WHITE, 512).save(nodpi / "logo_mark.png", optimize=True)
    star(STAR_BLUE, 512).save(nodpi / "logo_mark_ink.png", optimize=True)

    front, tex = cape()
    front.save(nodpi / "cape_mark.png", optimize=True)
    tex.save(nodpi / "cape_tex_mark.png", optimize=True)
    tex.save(MOD / "cape/mark.png", optimize=True)
    (MOD / "cape/mark.png.mcmeta").write_text('{ "texture": { "blur": true } }\n')

    g = star(WHITE, 256)
    g.save(MOD / "gui/logo.png", optimize=True)
    star(STAR_BLUE, 256).save(MOD / "gui/logo_ink.png", optimize=True)
    glyph = star(WHITE, 32)
    glyph.save(MOD / "font/aqualis_mark.png", optimize=True)
    print("logo", g.size, "(AqualisPause.LOGO_W/LOGO_H)  glyph", glyph.size)


if __name__ == "__main__":
    main()
