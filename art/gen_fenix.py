#!/usr/bin/env python3
"""Fenix Client's logo and main cape, made from art/fenix_logo_source.png; its app icon (a blue star on
white) and the white star in front of name tags, made from art/star_source.jpg.

Run from the repo root:  python3 art/gen_fenix.py
Two versions of the mark are written: "ink" (the logo as drawn, for light grounds) and
"steel" (the same folds with the dark end lifted, so it still reads on black)."""
import pathlib
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = pathlib.Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"
MOD = ROOT / "client-mod/src/main/resources/assets/xenion-client/textures"

# the two folded bars, traced on the 1254 px source
TOP = [(599, 343.5), (1036, 343), (828, 544.5), (580, 544.5), (340, 777), (340, 590)]
LOW = [(611.5, 582.5), (925, 582.5), (773, 727.5), (635, 728.5), (635, 818), (455, 996), (455, 733)]
BOX = (340, 343, 1036, 996)


def cut():
    """The mark on a clear ground: the source's own colours inside the traced shapes, smooth edges."""
    src = Image.open(ROOT / "art/fenix_logo_source.png").convert("RGB")
    k = 4
    mask = Image.new("L", (src.width * k, src.height * k))
    d = ImageDraw.Draw(mask)
    for shape in (TOP, LOW):
        d.polygon([(x * k, y * k) for x, y in shape], fill=255)
    mask = mask.resize(src.size, Image.LANCZOS)
    inner = np.asarray(mask.filter(ImageFilter.MinFilter(7))) > 250
    rgb = np.asarray(src).astype(np.float32)
    # spread the inside colours over the edge pixels, which the white page had mixed into
    known = inner.copy()
    out = rgb * known[..., None]
    for _ in range(16):
        w = np.zeros(known.shape, np.float32)
        acc = np.zeros_like(out)
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (-1, -1), (1, -1), (-1, 1)):
            r = np.roll(known, (dy, dx), (0, 1))
            acc += np.roll(out, (dy, dx), (0, 1)) * r[..., None]
            w += r
        fill = (~known) & (w > 0)
        out[fill] = acc[fill] / w[fill][..., None]
        known |= fill
    img = np.dstack([out, np.asarray(mask).astype(np.float32)]).clip(0, 255).astype(np.uint8)
    return Image.fromarray(img, "RGBA").crop(BOX)


STAR_BLUE = (37, 99, 235)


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


def steel(mark):
    a = np.asarray(mark).astype(np.float32)
    lum = a[..., :3].mean(axis=2) / 255
    v = 0.30 + 0.70 * lum ** 0.62
    out = np.dstack([v * 252, v * 252, v * 255, a[..., 3]])
    return Image.fromarray(out.clip(0, 255).astype(np.uint8), "RGBA")


def fit(img, w):
    return img.resize((w, round(img.height * w / img.width)), Image.LANCZOS)


def centred(canvas, img, dx=0, dy=0):
    canvas.alpha_composite(img, ((canvas.width - img.width) // 2 + dx, (canvas.height - img.height) // 2 + dy))
    return canvas


def cape(mark):
    """The Fenix cape (64x32 layout at 8x): black cloth, ember rising from the hem, the steel mark."""
    s = 8
    w, h = 10 * s, 16 * s
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    v = yy / (h - 1)
    u = np.abs(xx / (w - 1) - 0.5) * 2
    weave = 1 + 0.05 * np.where(((xx.astype(int) // 2) + (yy.astype(int) // 2)) % 2 == 0, 1, -1)
    ember = np.clip((v - 0.42) / 0.58, 0, 1) ** 2.1 * (0.72 + 0.28 * np.cos(u * 2.6))
    r = (15 + 6 * (1 - v) + 176 * ember) * weave
    g = (15 + 6 * (1 - v) + 12 * ember) * weave
    b = (17 + 6 * (1 - v) + 20 * ember) * weave
    front = Image.fromarray(np.dstack([r, g, b, np.full_like(r, 255)]).clip(0, 255).astype(np.uint8), "RGBA")
    d = ImageDraw.Draw(front)
    d.rectangle((3, 3, w - 4, h - 4), outline=(92, 20, 27, 255))
    big = fit(mark, 50)
    front.alpha_composite(big, ((w - 50) // 2, 30))
    tex = Image.new("RGBA", (64 * s, 32 * s))
    td = ImageDraw.Draw(tex)
    td.rectangle((0, s, 22 * s - 1, 17 * s - 1), fill=(17, 15, 17, 255))
    td.rectangle((s, 0, 21 * s - 1, s - 1), fill=(17, 15, 17, 255))
    inside = Image.fromarray(np.dstack([20 + 60 * v, 14 + 4 * v, 16 + 6 * v, np.full_like(v, 255)]).astype(np.uint8), "RGBA")
    tex.alpha_composite(inside, (12 * s, s))
    tex.alpha_composite(front, (s, s))
    return front, tex


def main():
    ink = cut()
    st = steel(ink)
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

    fit(st, 512).save(nodpi / "logo_mark.png", optimize=True)
    fit(ink, 512).save(nodpi / "logo_mark_ink.png", optimize=True)

    front, tex = cape(st)
    front.save(nodpi / "cape_mark.png", optimize=True)
    tex.save(nodpi / "cape_tex_mark.png", optimize=True)
    tex.save(MOD / "cape/mark.png", optimize=True)

    g = fit(st, 256)
    g.save(MOD / "gui/logo.png", optimize=True)
    fit(ink, 256).save(MOD / "gui/logo_ink.png", optimize=True)
    glyph = star((255, 255, 255), 32)
    glyph.save(MOD / "font/aqualis_mark.png", optimize=True)
    print("logo", g.size, "(AqualisPause.LOGO_W/LOGO_H)  glyph", glyph.size)


if __name__ == "__main__":
    main()
