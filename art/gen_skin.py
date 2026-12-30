"""Draws the Fenix skin (64x64, slim arms): flat colours, hair down to the eyes, one touch of red.
   python3 art/gen_skin.py [<look> [<out.png>]]     looks: black (the one in the app), white, red"""
import os, sys
from PIL import Image

HAIR = ('0d0d10', '131317', '1b1b20')
RED = 'd3172f'
SKIN, SHADE, BLUSH = 'e3bda3', 'cf9f86', 'c48f77'
LOOKS = {
    #        top      its folds  hem       trousers            their light  shoes    soles
    'black': ('101013', '18181c', '232329', ('2f2f34', '3a3a40'), '46464d', 'f1eeee', 'c9c3c4'),
    'white': ('f4f2f2', 'e6e2e3', 'd2cccd', ('19191d', '202025'), '2b2b31', '121215', 'e9e6e6'),
    'red': ('b8132a', 'a51024', '870c1c', ('131316', '1a1a1e'), '25252b', 'f1eeee', 'c9c3c4'),
}


def draw(look):
    top, fold, hem, (cloth, cloth2), cloth3, shoe, sole = LOOKS[look]
    im = Image.new('RGBA', (64, 64)); px = im.load()
    hx = lambda s: tuple(int(s[i:i + 2], 16) for i in (0, 2, 4)) + (255,)

    def box(u, v, bw, bh, bd, f):
        """Paints a box's six sides from its corner in the picture; f(side, x, y) gives a colour or None (see-through)."""
        for side, x0, y0, sw, sh in (('right', u, v + bd, bd, bh), ('front', u + bd, v + bd, bw, bh), ('left', u + bd + bw, v + bd, bd, bh),
                                     ('back', u + 2 * bd + bw, v + bd, bw, bh), ('top', u + bd, v, bw, bd), ('bottom', u + bd + bw, v, bw, bd)):
            for y in range(sh):
                for x in range(sw):
                    c = f(side, x, y)
                    if c: px[x0 + x, y0 + y] = hx(c)

    def rows(art, key):
        """A little picture written as text."""
        return lambda x, y: key.get(art[y][x]) if y < len(art) and x < len(art[y]) else None

    # ---- head: strands of hair, small eyes low in the face
    strand = lambda i, y: HAIR[(1, 2, 1, 0, 2, 1, 2, 0)[i % 8]] if y < 6 else HAIR[(0, 1, 0, 0, 1, 0, 1, 0)[i % 8]]
    face = rows(('hhhhhhhh', 'hhhhhhhh', 'hhhhhhhh', 'hhhhhhhh', 'hhhdhhhh', 'dhsddshd', 'dwkssrwd', 'bssssssb'),
                {'d': SHADE, 's': SKIN, 'b': BLUSH, 'w': 'fbf8f7', 'r': '2a070d', 'k': '2a070d'})

    def head(side, x, y):
        if side == 'front': return face(x, y) or strand(x + 3, y)
        if side == 'top': return HAIR[1 if (x * 3 + y) % 5 else 2]
        if side == 'bottom': return SHADE if y < 6 else HAIR[0]
        near = x if side == 'left' else 7 - x                       # steps back from the face
        if side in ('left', 'right') and y >= 5 and near <= (1 if y < 7 else 2): return BLUSH if near == 1 and y == 6 else SHADE
        return strand(x + (0 if side == 'back' else 5), y)
    box(0, 0, 8, 8, 8, head)

    hair = {'0': HAIR[0], '1': HAIR[1], '2': HAIR[2]}
    lock = {'front': rows(('........', '..2..1..', '.121.21.', '12112121', '1.1211.1', '1..1...1', '0......0', '........'), hair),
            'left': rows(('........', '..2...1.', '.121.12.', '12112121', '11.12112', '1..1.111', '1....1.1', '........'), hair),
            'right': rows(('........', '.1...2..', '.21.121.', '12121121', '21121.11', '111.1..1', '1.1....1', '........'), hair),
            'back': rows(('........', '..2..1..', '.121121.', '12112121', '21121211', '12111121', '11112.11', '.1.11.1.'), hair)}
    box(32, 0, 8, 8, 8, lambda side, x, y: lock[side](x, y) if side in lock else None)

    # ---- the top: one flat colour, a round neck, a red tab on the chest and our F on the back
    neck = rows(('..ssss..', '...dd...'), {'s': SKIN, 'd': SHADE})

    def body(side, x, y):
        if side == 'top': return SKIN if 2 <= x <= 5 and y >= 1 else top
        if side == 'bottom': return cloth
        if y == 11: return cloth if side in ('left', 'right') else cloth2
        if side == 'front' and neck(x, y): return neck(x, y)
        if y >= 9 and x in (1, 6) or y == 10 and x == 2: return fold
        return fold if side in ('left', 'right') and x in (0, 3) else top
    box(16, 16, 8, 12, 4, body)
    ink = 'f6f2f2' if look == 'red' else RED
    chest = rows(('', '', '', '', '.....rr.'), {'r': ink})
    back = rows(('', '', '..rrrr..', '..r.....', '..rrr...', '..r.....', '..r.....'), {'r': ink})
    box(16, 32, 8, 12, 4, lambda side, x, y: chest(x, y) if side == 'front' else back(x, y) if side == 'back' else hem if y == 10 and side in ('left', 'right') else None)

    # ---- arms: wide short sleeves, a band on one wrist
    def arm(band):
        def f(side, x, y):
            if side == 'top': return top
            if side == 'bottom': return SHADE
            if y < 5: return fold if side in ('left', 'right') and x in (0, 3) else top
            if y == 5: return SHADE                                 # the sleeve's shadow
            if band and y == 9: return band
            return SHADE if side == 'back' or side in ('left', 'right') and x == (0 if side == 'right' else 3) else SKIN
        return f
    sleeve = lambda side, x, y: (hem if y == 4 else top if y == 3 else None) if side not in ('top', 'bottom') else None
    box(40, 16, 3, 12, 4, arm(None)); box(40, 32, 3, 12, 4, sleeve)
    box(32, 48, 3, 12, 4, arm(ink if look != 'red' else '131316')); box(48, 48, 3, 12, 4, sleeve)

    # ---- legs: loose trousers with light down the front, clean shoes
    def leg(outer):
        def f(side, x, y):
            if side == 'top': return cloth
            if side == 'bottom': return sole
            if y == 11: return sole
            if y >= 9: return shoe
            if side == 'front': return (cloth2, cloth3, cloth2, cloth)[x if outer == 'right' else 3 - x] if y <= 4 else cloth2 if x != (3 if outer == 'right' else 0) else cloth
            if side == outer: return cloth2 if x in (1, 2) else cloth
            return cloth
        return f

    def cuff(side, x, y):
        if side in ('top', 'bottom'): return None
        return cloth if y == 8 or y == 9 and (side == 'back' or side != 'front' and x in ((0, 1) if side == 'right' else (2, 3))) else cloth2 if y == 7 else None
    box(0, 16, 4, 12, 4, leg('right')); box(0, 32, 4, 12, 4, cuff)
    box(16, 48, 4, 12, 4, leg('left')); box(0, 48, 4, 12, 4, cuff)
    return im


if __name__ == '__main__':
    look = sys.argv[1] if len(sys.argv) > 1 else 'black'
    out = sys.argv[2] if len(sys.argv) > 2 else os.path.join(os.path.dirname(os.path.abspath(__file__)), '../app/src/main/res/drawable-nodpi/skin_fenix.png')
    draw(look).save(out)
