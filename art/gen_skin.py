"""Draws the Fenix skins (64x64, slim arms): soft dark hair over the face, calm grey eyes, plain clothes.
   python3 art/gen_skin.py [<look> [<out.png>]]     looks: black (the one in the app), ghost, white"""
import os, sys
from PIL import Image

RED = 'c8142d'
LOOKS = {
    # hair: a dark and a light strand, darker the lower they hang; skin: face, its edge, its shade
    # eyes: the lash and the lit part beside the black; top, sleeve edge; trousers from the hip down; shoes, soles
    'black': dict(hair=(('151516', '1b1b1d'), ('131314', '19191a'), ('101011', '161617'), ('0c0c0d', '121213')),
                  skin=('d0ac95', 'c69c86', 'bb8b76'), eye=('29292b', 'adadb0', '000000'),
                  top='0a0a0b', hem='131315', legs=('0a0a0b',) * 12, inner='070708', shoe='0a0a0b', sole='050505', band=RED, mark=RED),
    'ghost': dict(hair=(('323234', '39393b'), ('303032', '38383a'), ('2b2b2d', '353537'), ('252527', '2c2c2e')),
                  skin=('fbfafa', 'eceaea', 'dbd8d8'), eye=('8c8c8f', 'd9d9dc', '1b1b1d'),
                  top='0a0a0b', hem='131315', legs=('0a0a0b',) * 12, inner='070708', shoe='0a0a0b', sole='050505', band=None, mark='5c5c60'),
    'white': dict(hair=(('151516', '1b1b1d'), ('131314', '19191a'), ('101011', '161617'), ('0c0c0d', '121213')),
                  skin=('d0ac95', 'c69c86', 'bb8b76'), eye=('29292b', 'adadb0', '000000'),
                  top='fafafa', hem='ebebec', legs=('0c0c0d', '8f8f92', 'a3a3a6', '9a9a9d', '8b8b8e', '7e7e81', '737376', '69696c', '616164', '59595c', '0c0c0d', '0c0c0d'),
                  inner='4b4b4e', shoe='0c0c0d', sole='050505', band='0c0c0d', mark=RED),
}


def draw(look):
    L = LOOKS[look]
    skin, edge, shade = L['skin']; lash, lit, dark = L['eye']; top, hem = L['top'], L['hem']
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

    # ---- head: strands down from the crown, two of them hanging between and beside the eyes
    LIGHT = (0, 1, 0, 0, 1, 0, 1, 0)
    strand = lambda x, y: L['hair'][min(3, y // 2)][LIGHT[x % 8]]
    face = rows(('', '', '', '', '..k..k..', '.lk.skl.', '.wkssKw.', 'essssss' + 'e'),
                {'k': dark, 'K': dark, 'l': lash, 'w': lit, 's': skin, 'e': edge})
    ear = {'left': rows(('', '', '', '', '', '.aa', '.ss', 'ss'), {'a': shade, 's': edge}),
           'right': rows(('', '', '', '', '', '.....aa', '.....ss', '......ss'), {'a': shade, 's': edge})}

    def head(side, x, y):
        if side == 'top': return L['hair'][0 if 1 <= x <= 6 and 1 <= y <= 6 else 1][1 if (x in (2, 5) and y > 1) else 0]
        if side == 'bottom': return skin if y > 3 and 1 <= x <= 6 else edge if y > 5 else L['hair'][3][0]
        if side == 'front': return face(x, y) or strand(x, y)
        return ear.get(side, lambda *_: None)(x, y) or strand(x + 1, y)
    box(0, 0, 8, 8, 8, head)

    # loose hair standing off the head: parted a little to one side, longer at the temples
    lock = {'front': rows(('...##...', '.######.', '.##.###.', '##..####', '##....##', '#......#'), {'#': 1}),
            'left': rows(('........', '##..#...', '##.##...', '###.##..', '#.#..#..', '#.......'), {'#': 1}),
            'right': rows(('........', '...#..##', '...##.##', '..##.###', '..#..#.#', '.......#'), {'#': 1}),
            'back': rows(('........', '.#....#.', '.##..##.', '.######.', '##.##.##', '#..##..#', '....#...'), {'#': 1})}
    box(32, 0, 8, 8, 8, lambda side, x, y: strand(x + (0 if side in ('front', 'back') else 1), y) if side in lock and lock[side](x, y) else None)

    # ---- the top: one flat colour and an open neck; a small F low on the back
    belt = L['legs'][0]
    mark = rows(('', '', '...mm', '...m', '...mm', '...m'), {'m': L['mark']})

    def body(side, x, y):
        if side == 'top': return skin if 3 <= x <= 4 and y >= 2 else top
        if side == 'bottom': return belt
        if side == 'front' and y < 2 and 3 <= x <= 4: return (skin, edge)[y]
        return top
    box(16, 16, 8, 12, 4, body)
    box(16, 32, 8, 12, 4, lambda side, x, y: mark(x, y) if side == 'back' else None)

    # ---- arms: plain sleeves, short with the arm bare below (long for the ghost); a thin band on one wrist
    long = look == 'ghost'

    def arm(side, x, y):
        if side == 'top': return top
        if side == 'bottom': return edge
        if y < 4 or long and y < 10: return top
        return edge if side == 'back' or side in ('left', 'right') and x == (0 if side == 'right' else 3) else skin
    sleeve = lambda side, x, y: hem if y == (9 if long else 3) and side not in ('top', 'bottom') else None
    band = lambda side, x, y: L['band'] if y == 9 and side not in ('top', 'bottom') else None
    box(40, 16, 3, 12, 4, arm); box(40, 32, 3, 12, 4, sleeve)
    box(32, 48, 3, 12, 4, arm); box(48, 48, 3, 12, 4, lambda *a: sleeve(*a) or band(*a))

    # ---- legs: wide trousers falling over the shoes
    wide = look == 'white'

    def leg(inside):
        def f(side, x, y):
            if side == 'top': return belt
            if side == 'bottom': return L['sole']
            if y >= 10: return L['shoe'] if y == 10 or not wide else L['sole']
            c = L['legs'][y]
            if side == inside: return belt if y == 0 else L['inner']
            # the seam between the legs (seen from behind, left and right are the other way round)
            if wide and y > 0 and side in ('front', 'back') and x == (3 if (inside == 'left') == (side == 'front') else 0): return L['inner']
            return c
        return f

    def cuff(right):
        def f(side, x, y):
            if not wide or side in ('top', 'bottom') or not 7 <= y <= 10: return None
            if y == 10 and (x + (0 if right else 1)) % 2: return None
            return L['inner'] if side == ('left' if right else 'right') else L['legs'][min(9, y)]
        return f
    box(0, 16, 4, 12, 4, leg('left')); box(0, 32, 4, 12, 4, cuff(True))
    box(16, 48, 4, 12, 4, leg('right')); box(0, 48, 4, 12, 4, cuff(False))
    return im


if __name__ == '__main__':
    look = sys.argv[1] if len(sys.argv) > 1 else 'black'
    out = sys.argv[2] if len(sys.argv) > 2 else os.path.join(os.path.dirname(os.path.abspath(__file__)), '../app/src/main/res/drawable-nodpi/skin_fenix.png')
    draw(look).save(out)
