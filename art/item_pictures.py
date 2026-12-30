"""Crops the Shop's item pictures drawn by WorldShots ("item:wings:190:4", "item:gloves:-30:20" at 2000x2000;
auras: "item:aura_petals:25:6" and so on at 2400x1140)
into app/src/main/res/drawable-nodpi/item_*.webp.   python3 art/item_pictures.py <folder with the pictures>"""
import glob, os, sys
from PIL import Image

RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../app/src/main/res/drawable-nodpi')
for thing in ('wings', 'gloves', 'aura_embers', 'aura_petals', 'aura_fireflies', 'aura_frost'):
    found = glob.glob(f'{sys.argv[1]}/item_{thing}_*.png')
    if not found: continue
    im = Image.open(found[0]).convert('RGBA')
    im = im.crop(im.getchannel('A').point(lambda a: 255 if a > 14 else 0).getbbox())
    im.thumbnail((480, 480), Image.LANCZOS)
    name = thing if thing.startswith('aura_') else 'vampire_' + thing
    im.save(f'{RES}/item_{name}.webp', quality=88, method=6)
    print(thing, im.size)
