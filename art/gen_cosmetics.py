"""The capes and the little pictures the Shop's auras are made of: pixel by pixel, the way the game's own are.
   python3 art/gen_cosmetics.py
Writes cape_<name>.png / cape_tex_<name>.png and auras.png for the app, and the same for the game."""
import os
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
APP = os.path.join(HERE, '../app/src/main/res/drawable-nodpi')
MOD = os.path.join(HERE, '../client-mod/src/main/resources/assets/xenion-client/textures')


def colour(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


# The outside of a cape is 10x16: colours, the edge's, the inside's, then its rows.
# A row of 5 is the left half of one that is the same on both sides.
CAPES = {
    'mark': ({'k': '0b1430', 'n': '122250', 'b': '1d3f96', 'l': '4f8dfb', 'w': 'f4f9ff', 's': 'a9ccff'}, 'k', 'n',
             'bbbbb bnnnn bnnnn bnnnl bnnnw bnnnw bnnls bnlsw blwww bnlsw bnnls bnnnw bnnnw bnnnl bnnnn bbbbb'),
    'ember': ({'k': '2a0b10', 'r': '55131a', 'R': '86201c', 'o': 'd4501f', 'y': 'f5a131', 'w': 'ffe28c'}, 'k', 'r',
              'kkkkk krrrr krrrr yrrry yorrw yyorw oyyoy royyw kroyy krroy krrRy krroy kryRo RorRy oyoRo yoyoR'),
    'night': ({'n': '121737', 'N': '1a2250', 'p': '27316b', 'h': '0a0c20', 'm': 'f5eecb', 'M': 'c9bd86', 's': 'dfe8ff', 'w': 'ffc65c'}, 'h', 'n',
              'nnnnnnnnnn nnnnnnnsnn nsnnnnnnnn nnnnmmMnnn nnnmmMnnnn nnmmMnnnns nnmmnnnnnn NNmmNNNNNN NNmmmNNNmN NNNmmmmmNN '
              'NsNNMMMNNN NNNNNNNNsN NNppNNNNNN NppppNNppN pphhpphhhp hhwhhhhwhh'),
    'forest': ({'d': '12291c', 'G': '1e4a30', 'g': '2b6239', 'l': '4b9440', 'L': '8ccb4f', 't': '6e4526'}, 'd', 'G',
               'ddddd dGGGG dGGGL dGGLl dGGll dGGgl dGGLl dGLll dGlll dGggl dGLll dLlll dllll dgggt dGGGt ddddd'),
    'blossom': ({'c': 'fde4ea', 'p': 'f8c6d4', 'q': 'ec9bb4', 'b': '6d4339', 'B': '8f5c49', 'w': 'ffffff', 'v': 'ffd3e0', 'y': 'dc4c7c'}, 'q', 'p',
                'cccccccccc bBcccccccc cbBbcwwccc cccBwwwwcc cccwwyywwc cccvwyywvc ccccwwwwbB pwpppvvpBp wywpppppbb pvpppppbwp '
                'ppppppBwyw pppwppppvp pppppppppp qqpqqqwqqp qwqqqqqqqq qqqqqqqqqq'),
}


def save_cape(name):
    palette, edge, inside, rows = CAPES[name]
    rows = [r + r[::-1] if len(r) == 5 else r for r in rows.split()]
    assert len(rows) == 16 and all(len(r) == 10 for r in rows), name
    front = Image.new('RGBA', (10, 16))
    tex = Image.new('RGBA', (64, 32))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            front.putpixel((x, y), colour(palette[ch]))
    e, i = colour(palette[edge]), colour(palette[inside])
    tex.paste(e, (1, 0, 21, 1)); tex.paste(e, (0, 1, 1, 17)); tex.paste(e, (11, 1, 12, 17))
    tex.paste(i, (12, 1, 22, 17)); tex.paste(front, (1, 1))
    front.resize((160, 256), Image.NEAREST).save(f'{APP}/cape_{name}.png', optimize=True)
    tex.save(f'{APP}/cape_tex_{name}.png', optimize=True)
    tex.save(f'{MOD}/cape/{name}.png', optimize=True)


SPRITES = {   # 8x8: . clear, 1..3 white to shade (tinted when drawn), letters real colours
    'ember': ['........', '........', '..1111..', '..1111..', '..1111..', '..1111..', '........', '........'],
    'flame': ['...o....', '..oo....', '..oyo.o.', '.ooyooo.', '.oywyyo.', '.oywwyo.', '.ooywyo.', '..ooyo..'],
    'petal': ['........', '..pp....', '.pppp.p.', '.pvpppp.', '.qvvppp.', '..qqpp..', '...qq...', '........'],
    'curl': ['........', '........', '..ppp...', '.pvvpp..', '.qq.vpp.', '.....qp.', '........', '........'],
    'flake': ['...11...', '.1.11.1.', '..1221..', '11211211', '11211211', '..1221..', '.1.11.1.', '...11...'],
    'star': ['........', '........', '...11...', '..1111..', '..1111..', '...11...', '........', '........'],
    'shard': ['...1....', '..112...', '..112...', '.11223..', '.11223..', '.11223..', '.12233..', '..233...'],
    'fly': ['........', '..1111..', '.111111.', '.111111.', '.111111.', '.111111.', '..1111..', '........'],
}
COL = {'1': 'ffffff', '2': 'cfe3f8', '3': '93b9e6', 'o': 'e8541b', 'y': 'ffb02e', 'w': 'fff0a8', 'p': 'ffc9da', 'v': 'fff0f5', 'q': 'e887a8'}


def auras():
    sheet = Image.new('RGBA', (128, 32))
    # the light round things: three square steps, not a blur
    c = 4
    for size, a in ((24, 40), (16, 80), (8, 140)):
        o = (32 - size) // 2
        for y in range(o, o + size):
            for x in range(o, o + size):
                corner = (x - o < c or x >= o + size - c) and (y - o < c or y >= o + size - c)
                if not corner or size == 8:
                    sheet.putpixel((x, y), (255, 255, 255, a))
    for i, rows in enumerate(SPRITES.values()):
        for y, row in enumerate(rows):
            for x, ch in enumerate(row):
                if ch != '.':
                    sheet.putpixel((32 + i * 8 + x, y), colour(COL[ch]))
    sheet.save(f'{APP}/auras.png', optimize=True)
    sheet.save(f'{MOD}/cosmetic/auras.png', optimize=True)


if __name__ == '__main__':
    for name in CAPES:
        save_cape(name)
    auras()
