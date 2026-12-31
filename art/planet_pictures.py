"""The small still pictures of the square planets (res/drawable-nodpi/planet_*.webp), from the same maps the 3D ones wear.

  WORLD_SHOTS=maps ... --tests '*WorldShots*'
  python3 art/planet_pictures.py <folder with map_*.png>
"""
import glob, os, sys
import numpy as np
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../app/src/main/res/drawable-nodpi')
SIZE, K, N = 384, 3, 16                   # the picture, how much larger it is drawn, squares along a side (half the 3D map's: shown small, more of them only blur)
c30, s30 = np.cos(np.pi / 6), 0.5
# the cube from a corner, a little from above: where each side starts, and one step along and down it (in cube edges)
SIDES = [((0, 4), (-c30, -s30), (c30, -s30), (c30, s30), 1.12, True),      # top: brightest
         ((0, 0), (-c30, -s30), (c30, s30), (0, 1), 0.92, False),          # left
         ((1, 0), (0, 0), (c30, -s30), (0, 1), 0.60, False)]               # right: in shade


def coarse(m):
    """Each 2x2 of the map as the one of its four squares nearest to their middle colour: no mixed colours, so edges stay clear."""
    h, w = m.shape[0] // 2, m.shape[1] // 2
    q = m.reshape(h, 2, w, 2, 4).transpose(0, 2, 1, 3, 4).reshape(h, w, 4, 4)
    near = ((q - np.median(q, 2, keepdims=True)) ** 2).sum(-1).argmin(-1)
    out = np.take_along_axis(q, near[..., None, None], 2)[:, :, 0]
    grey = out[..., :3].mean(-1, keepdims=True)
    out[..., :3] = np.clip(128 + (grey + (out[..., :3] - grey) * 1.12 - 128) * 1.08, 0, 255)
    return out


def picture(m):
    n = SIZE * K; y, x = np.mgrid[0:n, 0:n].astype(float); e = n * 0.485
    px, py = (x + 0.5 - n / 2) / e, (y + 0.5 - n / 2) / e
    out = np.zeros((n, n, 4))
    for (cx, cy), start, along, down, light, top in SIDES:
        if top: start, along, down = (-c30, -s30), (c30, -s30), (c30, s30); cx, cy = 0, 1
        d = along[0] * down[1] - along[1] * down[0]; ax, ay = px - start[0], py - start[1]
        u = (ax * down[1] - ay * down[0]) / d; v = (ay * along[0] - ax * along[1]) / d
        on = (u >= 0) & (u < 1) & (v >= 0) & (v < 1)
        q = m[(cy * N + np.clip(v * N, 0, N - 1).astype(int)), (cx * N + np.clip(u * N, 0, N - 1).astype(int))]
        fire = np.clip(1 - q[..., 3:] / 255 * 2.2, 0, 1)
        col = q[..., :3] * (light + (1.15 - light) * fire)
        out[on] = np.concatenate([np.clip(col, 0, 255), np.full(col.shape[:2] + (1,), 255.)], -1)[on]
    a = out[..., 3:] / 255; out[..., :3] *= a
    out = out.reshape(SIZE, K, SIZE, K, 4).mean((1, 3)); al = np.maximum(out[..., 3:] / 255, 1e-6); out[..., :3] /= al
    return Image.fromarray(np.clip(out, 0, 255).round().astype('uint8'), 'RGBA')


for f in sorted(glob.glob(os.path.join(sys.argv[1], 'map_*.png'))):
    name = os.path.basename(f)[4:-4]
    picture(coarse(np.array(Image.open(f).convert('RGBA')).astype(float))).save(f'{OUT}/planet_{name}.webp', lossless=True, method=6)
    print(name)
