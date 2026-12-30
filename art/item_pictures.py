"""Crops the Shop's item pictures drawn by WorldShots ("item:wings:190:4", "item:gloves:-30:20" at 2000x2000)
into app/src/main/res/drawable-nodpi/item_vampire_*.webp.   python3 art/item_pictures.py <folder with the pictures>"""
import glob, os, sys
from PIL import Image

RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../app/src/main/res/drawable-nodpi')
for thing in ('wings', 'gloves'):
    im = Image.open(glob.glob(f'{sys.argv[1]}/item_{thing}_*.png')[0]).convert('RGBA')
    im = im.crop(im.getchannel('A').point(lambda a: 255 if a > 14 else 0).getbbox())
    im.thumbnail((480, 480), Image.LANCZOS)
    im.save(f'{RES}/item_vampire_{thing}.webp', quality=88, method=6)
    print(thing, im.size)
