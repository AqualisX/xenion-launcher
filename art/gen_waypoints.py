"""The pictures a waypoint is drawn with in the game (needs numpy and Pillow):  python3 art/gen_waypoints.py"""
import os
import numpy as np
from PIL import Image
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'client-mod/src/main/resources/assets/xenion-client/textures')
GLASS = f'{OUT}/gui/sprites/glass'


def save(alpha, path, meta):
    a = (np.clip(alpha, 0, 1) * 255 + 0.5).astype(np.uint8)
    Image.fromarray(np.dstack([np.full_like(a, 255)] * 3 + [a]), 'RGBA').save(path, optimize=True)
    if meta: open(path + '.mcmeta', 'w').write(meta + '\n')


def grid(w, h, k):
    """Pixel centres in units of the game's own pixels."""
    return np.meshgrid((np.arange(w * k) + 0.5) / k, (np.arange(h * k) + 0.5) / k)


K = 6
# a pill: round ends of 8, and one pixel in the middle that stretches
x, y = grid(17, 17, K)
away = np.hypot(x - np.clip(x, 8, 9), y - np.clip(y, 8, 9))
NINE = '{"gui": {"scaling": {"type": "nine_slice", "width": 17, "height": 17, "border": 8, "stretch_inner": true}}}'
save((8 - away) * K + 0.5, f'{GLASS}/pill.png', NINE)
line = np.minimum((8 - away) * K + 0.5, (away - 7.45) * K + 0.5)
save(np.minimum(line, 1) * (1 - 0.45 * np.clip(y / 17, 0, 1)), f'{GLASS}/pill_rim.png', NINE)
# a dot, and the point under a pill
x, y = grid(16, 16, K)
save((8 - np.hypot(x - 8, y - 8)) * K + 0.5, f'{GLASS}/dot.png', None)
save(np.minimum((8 - np.abs(x - 8) * 1.0 - y) * K / 1.414 + 0.5, 1), f'{GLASS}/tip.png', None)

# the light: soft to the sides, with slow streaks that run up it (the top meets the bottom)
w, h = 64, 128
u = (np.arange(w) + 0.5) / w * 2 - 1
v = np.arange(h) / h * 2 * np.pi
side = np.exp(-(u / 0.36) ** 2) * np.clip((1 - np.abs(u)) * 4, 0, 1)
streak = 0.86 + 0.09 * np.sin(v[:, None] * 2 + u * 2.2) + 0.05 * np.sin(v[:, None] * 5 - u * 3.1 + 1)
os.makedirs(f'{OUT}/world', exist_ok=True)
save(side * streak, f'{OUT}/world/beam.png', '{ "texture": { "blur": true } }')
# on the ground: a glow (left) and a ring (right)
n = 128
c = (np.arange(n) + 0.5) / n * 2 - 1
r = np.hypot(*np.meshgrid(c, c))
glow = np.clip(1 - r, 0, 1) ** 1.8
ring = np.exp(-((r - 0.84) / 0.045) ** 2) + 0.35 * np.exp(-((r - 0.74) / 0.12) ** 2) * (r < 0.9)
ring *= np.clip((1 - r) * 12, 0, 1)
save(np.hstack([glow, ring]), f'{OUT}/world/ground.png', '{ "texture": { "blur": true } }')
