"""Makes the small pictures of the ready-made looks from ScreenShots.lookPictures ("lookpic_<look>.png") and of
yourself from WorldShots ("item:you:25:6").   python3 art/look_pictures.py <folder> [<folder with item_you_*.png>]"""
import glob, os, sys
from PIL import Image

RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../app/src/main/res/drawable-nodpi')
for p in sorted(glob.glob(sys.argv[1] + '/lookpic_*.png')):
    name = os.path.basename(p).split('_')[1][:-4]
    im = Image.open(p).convert('RGB').resize((640, 304), Image.LANCZOS)
    im.save(f'{RES}/look_{name}.webp', quality=82, method=6); print(name, os.path.getsize(f'{RES}/look_{name}.webp'))
for p in glob.glob((sys.argv[2] if len(sys.argv) > 2 else sys.argv[1]) + '/item_you_*.png'):
    im = Image.open(p).convert('RGBA'); im = im.crop(im.getbbox()); im.thumbnail((200, 260), Image.LANCZOS)
    im.save(f'{RES}/look_you.webp', quality=88, method=6); print('you', im.size)
