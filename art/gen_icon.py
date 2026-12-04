#!/usr/bin/env python3
"""ไอคอน Xenion: "x_" ตัว monospace (x ขาว, เคอร์เซอร์ฟ้า) บนพื้นเกือบดำ — เรียบ ไม่ใช้ภาพที่ AI สร้าง
ใช้: gen_icon.py <font.ttf> <res_dir>"""
import sys, pathlib
from PIL import Image, ImageDraw, ImageFont

font_path, res = sys.argv[1], pathlib.Path(sys.argv[2])
BG = (7, 8, 12, 255); WHITE = (237, 239, 243, 255); BLUE = (141, 183, 255, 255)

def glyph(size, scale):
    """วาด x_ กลางภาพ; scale = สัดส่วนความสูงตัวอักษรต่อขนาดภาพ"""
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    f = ImageFont.truetype(font_path, int(size * scale))
    w_x = d.textlength("x", font=f); w_u = d.textlength("_", font=f)
    total = w_x + w_u * 0.9
    x0 = (size - total) / 2
    asc, desc = f.getmetrics()
    y = (size - asc) / 2 - size * 0.06
    d.text((x0, y), "x", font=f, fill=WHITE)
    d.text((x0 + w_x * 0.95, y), "_", font=f, fill=BLUE)
    # จัดให้อยู่กลางภาพจริงตามขอบเขตของหมึก
    box = img.getbbox(); part = img.crop(box)
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    out.paste(part, ((size - part.width) // 2, (size - part.height) // 2))
    return out

# adaptive foreground 432 (ส่วนปลอดภัยกลาง 66%)
glyph(432, 0.42).save(res / "mipmap-xxxhdpi/ic_launcher_foreground.png")
# legacy + โลโก้ในแอป
for path, size in [(res / "mipmap-xxxhdpi/ic_launcher.png", 192), (res / "drawable-nodpi/logo_mark.png", 256)]:
    base = Image.new("RGBA", (size, size), BG)
    base.alpha_composite(glyph(size, 0.6))
    base.save(path)
print("ok")
