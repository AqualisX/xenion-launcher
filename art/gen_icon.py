#!/usr/bin/env python3
"""ไอคอน Aqualis จากโลโก้ต้นฉบับ art/aqualis_mark.png (โลโก้ใหม่ พื้นหลังโปร่งใส ตัดจาก art/aqualis_icon_source.png)

ใช้: gen_icon.py <res_dir>   (เขียนพื้นผิวในเกมของ client-mod ด้วย)
เขียน: drawable-nodpi/ic_launcher_foreground.png, ic_launcher_monochrome.png (adaptive icon 108dp @4x),
       drawable/ic_launcher_background.xml (พื้นดำตามธีมแอป), mipmap-xxxhdpi/ic_launcher.png, drawable-nodpi/logo_mark.png"""
import sys, pathlib
from PIL import Image, ImageDraw

res = pathlib.Path(sys.argv[1])
mark = Image.open(pathlib.Path(__file__).with_name("aqualis_mark.png")).convert("RGBA")
mark = mark.crop(mark.split()[3].getbbox())

def fit(img, w):
    return img.resize((w, round(img.height * w / img.width)), Image.LANCZOS)

def centered(canvas, img):
    canvas.alpha_composite(img, ((canvas.width - img.width) // 2, (canvas.height - img.height) // 2))
    return canvas

BG = (5, 5, 6, 255)  # Ground0 ใน ui/Theme.kt

# adaptive icon: 432px = 108dp; โลโก้กว้าง 52dp ให้ทั้งรูปอยู่ในวงปลอดภัย 66dp
fg = centered(Image.new("RGBA", (432, 432)), fit(mark, 208))
fg.save(res / "drawable-nodpi/ic_launcher_foreground.png", optimize=True)
mono = Image.new("RGBA", fg.size, (255, 255, 255, 0)); mono.putalpha(fg.split()[3])
Image.composite(Image.new("RGBA", fg.size, (255, 255, 255, 255)), mono, fg.split()[3]).save(res / "drawable-nodpi/ic_launcher_monochrome.png", optimize=True)
(res / "drawable/ic_launcher_background.xml").write_text(
    '<?xml version="1.0" encoding="utf-8"?>\n<!-- สร้างโดย art/gen_icon.py: อย่าแก้ด้วยมือ -->\n'
    '<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">\n'
    '    <solid android:color="#FF050506"/>\n</shape>\n')

# ไอคอนแบบเก่า 192px: แผ่นดำมุมมน
leg = Image.new("RGBA", (192, 192))
ImageDraw.Draw(leg).rounded_rectangle((8, 8, 184, 184), 42, fill=BG)
centered(leg, fit(mark, 136)).save(res / "mipmap-xxxhdpi/ic_launcher.png", optimize=True)

# โลโก้ในแอป (พื้นโปร่งใส)
fit(mark, 512).save(res / "drawable-nodpi/logo_mark.png", optimize=True)

# ในเกม (client-mod): โลโก้หน้า Pause/Title และตัวอักษรไอคอนหน้าชื่อ (พื้นโปร่งใส)
mod = pathlib.Path(__file__).resolve().parent.parent / "client-mod/src/main/resources/assets/xenion-client/textures"
gui = fit(mark, 256); gui.save(mod / "gui/logo.png", optimize=True)
glyph = mark.resize((round(mark.width * 32 / mark.height), 32), Image.LANCZOS); glyph.save(mod / "font/aqualis_mark.png", optimize=True)
print("logo.png", gui.size, "glyph", glyph.size, "→ ตั้ง AqualisPause.LOGO_W/LOGO_H ให้ตรง")
