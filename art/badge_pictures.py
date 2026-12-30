"""The achievement badges and the ready-made profile pictures: small drawings of our own, thick like an item
held in the game, turned a little and lit softly.   python3 art/badge_pictures.py
Writes app/src/main/res/drawable-nodpi/badge_*.webp and avatar_*.webp."""
import os
import numpy as np
from PIL import Image, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__)); OUT = os.path.join(HERE, '../app/src/main/res/drawable-nodpi')
C = dict(R='8E0F22', r='D61F35', o='FF7A3C', y='FFD166', w='F4ECEA', g='A89C9F', d='4A383D', k='23161A', G='3F8F3B', L='7CCB5A',
         b='3B7FD9', c='8FE3FF', n='7A4B2A', N='B98450', p='FFA9C6', P='E0608F', Y='D9962E', s='E9B48F', m='D8D2F0')
ART = dict(
first_flight='.....rr.....|....rwwr....|....wccw....|....wccw....|....wwww....|...rwwwwr...|..rrwwwwrr..|..rRwwwwRr..|..R.dddd.R..|.....yy.....|....oyyo....|.....oo.....',
new_world='............|..LLLLLLLL..|..LGLLGLLL..|..GNGGNGGN..|..NNnNNNnN..|..NnNNNgNN..|..NNNNnNNN..|..nNgNNNNn..|..NNNNnNNN..|..NnNNNNnN..|............|............',
server_hopper='.gggggggggg.|.gdLLdddddg.|.gddddddddg.|.gggggggggg.|.gdLLdddddg.|.gddddddddg.|.gggggggggg.|.gdrrdddLLg.|.gddddddddg.|.gggggggggg.|...dd..dd...|............',
collector='............|..nnnnnnnn..|.nNNNNNNNNn.|.nNNNNNNNNn.|.nNNNNNNNNn.|.nnnnyynnnn.|.nNNNyyNNNn.|.nNNNNNNNNn.|.nNNNNNNNNn.|.nNNNNNNNNn.|.nnnnnnnnnn.|............',
mod_smith='............|..gggggggg..|.gwwwwwwwwg.|.gwwwwwwwwg.|.ggggNNgggg.|.....Nn.....|.....Nn.....|.....Nn.....|.....Nn.....|.....Nn.....|.....rR.....|............',
decorator='..........NN|.........NNn|........NNn.|.......NNn..|......ggn...|.....gwg....|....rrg.....|...rorr.....|..rorrr.....|..rrrr......|.rrr........|............',
new_skin='..rrrrrrrr..|.rrrrrrrrrr.|.rRkkkkkkRr.|.rkkkkkkkkr.|.rksssssskr.|.rswkssKwsr.|.rswkssKwsr.|.rssssssssr.|.rRssnnssRr.|..rRssssRr..|...rrrrrr...|............',
explorer='....gggg....|..ggddddgg..|.gddddddrdg.|.gdddddrrdg.|gddddrrrdddg|gdddwrrddddg|gdddwwrddddg|gddwwwdddddg|.gwwddddddg.|.gwdddddddg.|..ggddddgg..|....gggg....',
steady_hand='............|............|..gg....gg..|.wwwwwwwwww.|wwdwwwwwwrww|wdddwwwwowyw|wwdwwddwwLww|wwwwwwwwwwww|wwwg....gwww|www......www|.w........w.|............',
regular='..d..dd..d..|.rrrrrrrrrr.|.rrrrrrrrrr.|.wwwwwwwwww.|.wgwgwwgwgw.|.wwwwwwwwww.|.wgwgwwrwgw.|.wwwwwwwwww.|.wgwgwwgwww.|.wwwwwwwwww.|............|............',
named='......YYYY..|.....YyyyyY.|....YyykkyY.|...YyyykkyY.|..YyyyyyyyY.|.YynyyyyyY..|YynnyyyyY...|YyyynnyY....|.YyynyY.....|..YyyY......|...YY.......|............',
first_friend='............|..rrr..rrr..|.rowrrrrrrr.|.rwrrrrrrrr.|.rorrrrrrrR.|.rrrrrrrrrR.|..rrrrrrrR..|...rrrrrR...|....rrrR....|.....rR.....|............|............',
party='............|..nnn..kkk..|..nsn..ksk..|..sss..sss..|.rrrrrbbbbb.|.rrrrrbbbbb.|.srrrsbbbs..|..rrr..bbb..|..ddd..kkk..|..d.d..k.k..|..d.d..k.k..|............',
full_lobby='............|............|.y...yy...y.|.yy.yyyy.yy.|.yyyyyyyyyy.|.yyyyyyyyyy.|.yryybbyyry.|.yryybbyyry.|.yyyyyyyyyy.|.YYYYYYYYYY.|............|............',
dressed_up='............|...yyyyyy...|..rrrrrrrr..|..rrrrrrrr..|..rrrrRrrr..|.rrRrrRrrrr.|.rrRrrrrRrr.|.rrRrrrrRrr.|.rrRrRrrRrr.|.rrrrRrrrrr.|.RRrRRRrRRR.|..R..R...R..',
wardrobe='............|...cccccc...|..cwcccccb..|.cwwccccccb.|.cccccccccb.|..cccccccb..|...cccccb...|....cccb....|.....cb.....|............|............|............',
)
FACES = dict(
ember=('.....r......|.....rr.....|....rrr.....|...rrrrr....|...rrorr.r..|..rrrorrrr..|..rroooorr..|.rrooyoorr..|.rroyyyoorr.|.rroyyyyorr.|..rrywwyrr..|...rrrrrr...', '3A0A12', '170509'),
night=('....wwww....|..wwmmm.....|.wwmm.......|.wmmm....y..|wwmm........|wmmm........|wmmm........|wwmm...y....|.wmmm.....w.|.wwmmm...ww.|..wwmmmwww..|....wwww....', '1A2338', '080A14'),
forest=('.....LL.....|....LLLG....|...LLLGG....|...LGLLLG...|..LLLLGGG...|..LLGLLLGG..|.LLLLLGGGG..|.LLGLLLLGGG.|.....nN.....|.....nN.....|.....nN.....|....nnNN....', '17301C', '08110A'),
frost=('.....ww.....|..w..cc..w..|...c.cc.c...|....cccc....|.w.ccwwcc.w.|wcccwwwwcccw|wcccwwwwcccw|.w.ccwwcc.w.|....cccc....|...c.cc.c...|..w..cc..w..|.....ww.....', '15303F', '071118'),
blossom=('............|....pp......|...pppp.pp..|...ppPppppp.|.ppppPyPppp.|.pppPyyyPpp.|..pppPyPppp.|..ppppPppp..|...ppp.pp...|...pp....L..|.........LL.|.........L..', '3B1524', '16070D'),
)
K = 3                                      # drawn this much larger, then brought down

def cells(art, thick):
    rows = art.split('|'); n = len(rows); g = np.zeros((n + 2, n + 2, thick + 2, 4))
    for y, row in enumerate(rows):
        assert len(row) == n, (art[:20], y, row)
        for x, ch in enumerate(row):
            if ch == '.': continue
            v = C[ch if ch in C else ch.lower()]; g[x + 1, n - y, 1:-1] = [int(v[i:i + 2], 16) / 255 for i in (0, 2, 4)] + [1]
    return g

def draw(art, size, yaw=-30, pitch=16, thick=2, zoom=1.14):
    g = cells(art, thick); n = size * K; dim = np.array(g.shape[:3]); m = dim / 2
    a, b = np.radians(yaw), np.radians(pitch)
    turn = np.array([[np.cos(a), 0, np.sin(a)], [0, 1, 0], [-np.sin(a), 0, np.cos(a)]]) @ np.array([[1, 0, 0], [0, np.cos(b), -np.sin(b)], [0, np.sin(b), np.cos(b)]]).T
    y, x = np.mgrid[0:n, 0:n]; r = (dim[0] - 2) / 2 * zoom
    p = np.stack([(x + .5) / n * 2 - 1, 1 - (y + .5) / n * 2, np.zeros((n, n))], -1) * r
    far = 11.; o = (p + [0, 0, far]) @ turn.T + m; d = -np.array([0, 0, 1.]) @ turn.T
    solid = g[..., 3] > 0
    def full(q):
        i = np.floor(q).astype(int); ok = ((i >= 0) & (i < dim)).all(-1); i = np.clip(i, 0, dim - 1)
        return solid[i[..., 0], i[..., 1], i[..., 2]] & ok
    # walk from side to side of the squares, all rays together
    t = np.zeros((n, n)); hit = np.zeros((n, n), bool); axis = np.zeros((n, n), int); live = np.ones((n, n), bool)
    pos = np.floor(o).astype(int); step = np.sign(d).astype(int); safe = np.where(np.abs(d) < 1e-9, 1e-9, d)
    nxt = (pos + (step > 0) - o) / safe; dt = np.abs(1 / safe)
    for _ in range(90):
        ax = np.argmin(nxt, -1); t = np.where(live, np.take_along_axis(nxt, ax[..., None], -1)[..., 0], t); axis = np.where(live, ax, axis)
        for k in range(3):
            s = live & (ax == k); pos[..., k] += s * step[k]; nxt[..., k] += s * dt[k]
        inside = ((pos >= 0) & (pos < dim)).all(-1); q = np.clip(pos, 0, dim - 1)
        now = live & inside & solid[q[..., 0], q[..., 1], q[..., 2]]; hit |= now; live &= ~now
    at = o + t[..., None] * d; q = np.clip(pos, 0, dim - 1); col = g[q[..., 0], q[..., 1], q[..., 2], :3] ** 2.2
    nrm = -np.eye(3)[axis] * step[axis][..., None]
    sun = np.array([-.42, .66, .95]) ; sun /= np.linalg.norm(sun); sunw = sun @ turn.T
    light = .34 + .20 * np.clip(nrm @ (np.array([0, 1., 0]) @ turn.T), -.4, 1) + 1.0 * np.clip(nrm @ sunw, 0, 1)
    shade = np.zeros((n, n)); rnd = np.random.default_rng(4); rays = 26
    for _ in range(rays):                  # how open the place is: soft shade in the corners
        v = rnd.normal(size=3); v /= np.linalg.norm(v); v = np.where((nrm @ v)[..., None] < 0, -v, v); b_ = np.zeros((n, n), bool)
        for s in (.35, .8, 1.4, 2.1, 3): b_ |= full(at + nrm * .03 + v * s)
        shade += b_
    dark = np.zeros((n, n), bool)
    for s in np.arange(.3, 9, .35): dark |= full(at + nrm * .03 + sunw * s)
    light = np.where(dark, .34 + (light - .34) * .42, light) * (1 - .62 * shade / rays)
    f = at - np.floor(at); f = np.minimum(f, 1 - f); f[np.arange(n)[:, None], np.arange(n)[None], axis] = 1
    edge = np.clip(1 - f.min(-1) / .07, 0, 1) * .10                       # a thin bright line where squares meet
    rgb = np.clip(col * light[..., None] * 1.12 + edge[..., None] * light[..., None] * .5, 0, 1) ** (1 / 2.2)
    im = np.concatenate([rgb * hit[..., None], hit[..., None]], -1).reshape(size, K, size, K, 4).mean((1, 3))
    return im                              # colour already times alpha

def save(im, name):
    a = np.maximum(im[..., 3:], 1e-6); out = np.concatenate([im[..., :3] / a, im[..., 3:]], -1)
    Image.fromarray((np.clip(out, 0, 1) * 255).round().astype('uint8'), 'RGBA').save(f'{OUT}/{name}.webp', quality=90, method=6); print(name)

def ground(size, top, bottom):
    h = lambda s: np.array([int(s[i:i + 2], 16) / 255 for i in (0, 2, 4)])
    y, x = np.mgrid[0:size, 0:size] / size; r = np.clip(np.hypot(x - .5, y - .42) / .75, 0, 1)[..., None]
    return h(top) * 1.35 * (1 - r) + h(bottom) * r

def on_ground(im, size, top, bottom):
    a = Image.fromarray((im[..., 3] * 255).astype('uint8')).filter(ImageFilter.GaussianBlur(size * .035)); a = np.roll(np.asarray(a) / 255., (int(size * .045), int(size * .02)), (0, 1))
    g = ground(size, top, bottom) * (1 - a[..., None] * .55)
    return np.concatenate([g * (1 - im[..., 3:]) + im[..., :3], np.ones((size, size, 1))], -1)

def make(job):
    kind, k = job
    if kind == 'badge': save(draw(ART[k].replace('K', 'k'), 132), 'badge_' + k); return
    art, top, bottom = FACES[k]; save(on_ground(draw(art, 176, yaw=-24, zoom=1.42), 176, top, bottom), 'avatar_' + k)

if __name__ == '__main__':
    from multiprocessing import Pool
    logo = Image.open(OUT + '/logo_mark.png').convert('RGBA'); logo = logo.crop(logo.getbbox()); logo.thumbnail((116, 116), Image.LANCZOS)
    im = np.zeros((176, 176, 4)); a = np.asarray(logo) / 255.; y, x = (176 - a.shape[0]) // 2, (176 - a.shape[1]) // 2
    im[y:y + a.shape[0], x:x + a.shape[1]] = np.concatenate([a[..., :3] * a[..., 3:], a[..., 3:]], -1)
    save(on_ground(im, 176, '3A0A12', '120608'), 'avatar_fenix')
    with Pool(3) as p: p.map(make, [('badge', k) for k in ART] + [('avatar', k) for k in FACES], 1)
