"""Builds Aqualis Pixel, the app's own pixel heading font (capitals, digits, common marks).

Each glyph is drawn on a grid 7 pixels tall and then thickened (2-pixel stems); one font pixel = 1/8 em, so at 24sp a pixel is 3sp.
Lower-case letters show the capitals. Run: python3 tools/make_pixel_font.py
Output: app/src/main/res/font/aqualis_pixel.ttf  (designed for Aqualis by XenoORIGIN)
"""
import os
from fontTools.fontBuilder import FontBuilder
from fontTools.pens.ttGlyphPen import TTGlyphPen

PX = 125  # units per font pixel; 8 pixels per em

G = {
'A': """.###.|#...#|#...#|#####|#...#|#...#|#...#""",
'B': """####.|#...#|#...#|####.|#...#|#...#|####.""",
'C': """.####|#....|#....|#....|#....|#....|.####""",
'D': """####.|#...#|#...#|#...#|#...#|#...#|####.""",
'E': """#####|#....|#....|####.|#....|#....|#####""",
'F': """#####|#....|#....|####.|#....|#....|#....""",
'G': """.####|#....|#....|#..##|#...#|#...#|.####""",
'H': """#...#|#...#|#...#|#####|#...#|#...#|#...#""",
'I': """###|.#.|.#.|.#.|.#.|.#.|###""",
'J': """....#|....#|....#|....#|#...#|#...#|.###.""",
'K': """#...#|#..#.|#.#..|##...|#.#..|#..#.|#...#""",
'L': """#....|#....|#....|#....|#....|#....|#####""",
'M': """#...#|##.##|#.#.#|#.#.#|#...#|#...#|#...#""",
'N': """#...#|##..#|#.#.#|#..##|#...#|#...#|#...#""",
'O': """.###.|#...#|#...#|#...#|#...#|#...#|.###.""",
'P': """####.|#...#|#...#|####.|#....|#....|#....""",
'Q': """.###.|#...#|#...#|#...#|#.#.#|#..#.|.##.#""",
'R': """####.|#...#|#...#|####.|#.#..|#..#.|#...#""",
'S': """.####|#....|#....|.###.|....#|....#|####.""",
'T': """#####|..#..|..#..|..#..|..#..|..#..|..#..""",
'U': """#...#|#...#|#...#|#...#|#...#|#...#|.###.""",
'V': """#...#|#...#|#...#|#...#|.#.#.|.#.#.|..#..""",
'W': """#...#|#...#|#...#|#.#.#|#.#.#|##.##|#...#""",
'X': """#...#|#...#|.#.#.|..#..|.#.#.|#...#|#...#""",
'Y': """#...#|#...#|.#.#.|..#..|..#..|..#..|..#..""",
'Z': """#####|....#|...#.|..#..|.#...|#....|#####""",
'0': """.###.|#...#|#..##|#.#.#|##..#|#...#|.###.""",
'1': """.#.|##.|.#.|.#.|.#.|.#.|###""",
'2': """.###.|#...#|....#|..##.|.#...|#....|#####""",
'3': """####.|....#|....#|.###.|....#|....#|####.""",
'4': """#...#|#...#|#...#|#####|....#|....#|....#""",
'5': """#####|#....|#....|####.|....#|....#|####.""",
'6': """.###.|#....|#....|####.|#...#|#...#|.###.""",
'7': """#####|....#|...#.|..#..|..#..|..#..|..#..""",
'8': """.###.|#...#|#...#|.###.|#...#|#...#|.###.""",
'9': """.###.|#...#|#...#|.####|....#|....#|.###.""",
'.': """.|.|.|.|.|.|#""",
',': """..|..|..|..|..|.#|#.""",
'!': """#|#|#|#|#|.|#""",
'?': """.###.|#...#|....#|..##.|..#..|.....|..#..""",
':': """.|.|#|.|.|#|.""",
';': """..|..|.#|..|..|.#|#.""",
'-': """...|...|...|###|...|...|...""",
'_': """#####|.....|.....|.....|.....|.....|.....""",  # drawn at the bottom below
'/': """....#|...#.|...#.|..#..|.#...|.#...|#....""",
"'": """#|#|.|.|.|.|.""",
'"': """#.#|#.#|...|...|...|...|...""",
'(': """.#|#.|#.|#.|#.|#.|.#""",
')': """#.|.#|.#|.#|.#|.#|#.""",
'+': """.....|..#..|..#..|#####|..#..|..#..|.....""",
'=': """.....|.....|#####|.....|#####|.....|.....""",
'%': """##..#|##.#.|...#.|..#..|.#...|.#.##|#..##""",
'&': """.##..|#..#.|#.#..|.#...|#.#.#|#..#.|.##.#""",
'#': """.#.#.|.#.#.|#####|.#.#.|#####|.#.#.|.#.#.""",
'·': """.|.|.|#|.|.|.""",
'*': """.....|#.#.#|.###.|#####|.###.|#.#.#|.....""",
'<': """...#|..#.|.#..|#...|.#..|..#.|...#""",
'>': """#...|.#..|..#.|...#|..#.|.#..|#...""",
'[': """##|#.|#.|#.|#.|#.|##""",
']': """##|.#|.#|.#|.#|.#|##""",
}
G['_'] = """.....|.....|.....|.....|.....|.....|#####"""

def bold(rows):
    """Thick look: every pixel also fills the one to its right (2-pixel stems, 1-pixel bars)."""
    w = len(rows[0]) + 1
    out = []
    for line in rows:
        cells = [False] * w
        for i, ch in enumerate(line):
            if ch == '#':
                cells[i] = cells[i + 1] = True
        out.append(''.join('#' if c else '.' for c in cells))
    return out

def glyph(rows):
    pen = TTGlyphPen(None)
    h = len(rows)
    for r, line in enumerate(rows):
        c = 0
        while c < len(line):  # one rectangle per run of pixels in a row
            if line[c] == '#':
                s = c
                while c < len(line) and line[c] == '#':
                    c += 1
                x0, x1 = s * PX, c * PX
                y0, y1 = (h - 1 - r) * PX, (h - r) * PX
                pen.moveTo((x0, y0)); pen.lineTo((x0, y1)); pen.lineTo((x1, y1)); pen.lineTo((x1, y0)); pen.closePath()
            else:
                c += 1
    return pen.glyph()

def main():
    names = ['.notdef', 'space']
    glyphs = {'.notdef': glyph(bold(["###", "#.#", "#.#", "#.#", "#.#", "#.#", "###"])), 'space': TTGlyphPen(None).glyph()}
    metrics = {'.notdef': (4 * PX, 0), 'space': (4 * PX, 0)}
    cmap = {32: 'space', 0xA0: 'space'}
    for ch, art in G.items():
        rows = art.split('|')
        assert len(rows) == 7, ch
        assert all(len(r) == len(rows[0]) for r in rows), ch
        rows = bold(rows)
        w = len(rows[0])
        n = 'g%04X' % ord(ch)
        names.append(n); glyphs[n] = glyph(rows); metrics[n] = ((w + 2) * PX, 0)  # 2 pixels between letters
        cmap[ord(ch)] = n
        if ch.isalpha():
            cmap[ord(ch.lower())] = n
    fb = FontBuilder(1000, isTTF=True)
    fb.setupGlyphOrder(names)
    fb.setupCharacterMap(cmap)
    fb.setupGlyf(glyphs)
    fb.setupHorizontalMetrics(metrics)
    fb.setupHorizontalHeader(ascent=1000, descent=-250)
    fb.setupNameTable({'familyName': 'Aqualis Pixel', 'styleName': 'Regular', 'copyright': 'Aqualis Pixel, designed for Aqualis by XenoORIGIN'})
    fb.setupOS2(sTypoAscender=1000, sTypoDescender=-250, sTypoLineGap=0, usWinAscent=1000, usWinDescent=250, sCapHeight=875, sxHeight=875)
    fb.setupPost()
    out = os.path.join(os.path.dirname(__file__), '..', 'app', 'src', 'main', 'res', 'font', 'aqualis_pixel.ttf')
    fb.save(out)
    print('wrote', os.path.normpath(out), len(G), 'glyphs')

main()
