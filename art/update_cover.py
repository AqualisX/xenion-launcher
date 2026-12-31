"""The picture that goes with an update: the Fenix star in blue on plain white.

  python3 art/update_cover.py             the two layers in the app (the star opens out over the white)
  python3 art/update_cover.py out.png     one picture, for the website and Discord
"""
import sys
from PIL import Image
from gen_fenix import RES, STAR_BLUE, centred, star

W, H = 1280, 720
# the Updates page crops the picture to 2.4:1, so the star stays well inside the middle 533 px
TALL = 400


def layers():
    one = star(STAR_BLUE, TALL)
    mark = star(STAR_BLUE, round(one.width * TALL / one.height))
    return Image.new("RGB", (W, H), "white"), centred(Image.new("RGBA", (W, H)), mark)


if __name__ == "__main__":
    back, front = layers()
    if len(sys.argv) > 1:
        out = back.convert("RGBA")
        out.alpha_composite(front)
        out.convert("RGB").save(sys.argv[1])
    else:
        back.resize((W // 2, H // 2)).save(RES / "drawable-nodpi/update_back.webp", lossless=True)
        front.save(RES / "drawable-nodpi/update_front.webp", lossless=True)
