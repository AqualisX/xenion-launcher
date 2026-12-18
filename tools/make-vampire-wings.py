"""
Makes the vampire wings for the Shop: their shape (vampire_wings.txt) and their picture
(wings_vampire.png, 1024x512), written for both the launcher and the client mod so they always match.

The wing is designed flat (a bat's arm, four long fingers and the skin between them, with scalloped
edges), painted onto the picture at 16 texels a model pixel, then bent into 3D: the skin billows back
between the bones, and the bones are tapered, glossy tubes with joints, claws and a blood gem.

Lines in vampire_wings.txt (model pixels: y up from the feet, front +z, the player's right = -x;
u v are texels in the 1024x512 picture):
  piece vampire_wings BODY <FLAP_RIGHT|FLAP_LEFT> 0 0 <pivot x y z>
  quad  <x y z> x4  <u v> x4 [<nx ny nz> x4]   the solid model (drawn two-sided), with smooth normals if given
  glow  <x y z> x4  <u v> x4      the same skin again, glowing faintly at the rim (added as light)
  edge  <x y z>                   a point on the skin's free edge, where the aura's mist drips from
Run from the repo root: python3 tools/make-vampire-wings.py
"""
import math
import os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

TW, TH = 1024, 512
K = 16                       # texels per model pixel on the skin
U0, V0 = 0.0, 32.0           # flat wing coords (span x, height y) -> texel (x*K, (V0-y)*K)
GLOW_DU = 512                # the glow copy of the skin sits 512 texels to the right

# ---- the flat wing (the left wing, +x; the right one is its mirror) -------------------------------
S = (1.6, 21.2)              # root on the shoulder blade
E = (7.4, 25.6)              # elbow
W = (12.6, 28.3)             # wrist
TIPS = [(23.4, 27.0), (23.6, 19.2), (19.6, 11.6), (13.0, 8.4)]
B = (3.2, 12.2)              # where the skin meets the back, low
BEND = [0.9, 0.7, 0.6, 0.5]  # knuckles sit a little off the straight line (curved fingers)
SCALE = 0.75                 # the whole wing, shrunk round its pivot on the shoulder
PIVOT = (1.5, 21.5, -2.8)    # (x for the left wing; mirrored for the right)


def lerp(a, b, t): return (a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t)


def knuckle(i):
    tx, ty = TIPS[i]
    mx, my = lerp(W, (tx, ty), 0.52)
    dx, dy = tx - W[0], ty - W[1]
    L = math.hypot(dx, dy)
    return (mx - dy / L * BEND[i], my + dx / L * BEND[i])


KN = [knuckle(i) for i in range(4)]


def scallop(a, b, depth, n=14):
    """Points from a to b along an arc bowed toward the wrist (the skin's free edge)."""
    out = []
    mid = lerp(a, b, 0.5)
    c = lerp(mid, W, depth)
    for k in range(n + 1):
        t = k / n
        out.append(((1 - t) ** 2 * a[0] + 2 * (1 - t) * t * c[0] + t * t * b[0],
                    (1 - t) ** 2 * a[1] + 2 * (1 - t) * t * c[1] + t * t * b[1]))
    return out


def outline():
    pts = [S, E, W, TIPS[0]]
    for i in range(3):
        pts += scallop(TIPS[i], TIPS[i + 1], 0.24)[1:]
    pts += scallop(TIPS[3], B, 0.18)[1:]
    pts += scallop(B, S, 0.10)[1:]
    return pts


OUT = outline()
BONES = [  # (from, to, radius at start, radius at end)
    (S, E, 0.85, 0.75), (E, W, 0.75, 0.62),
] + [b for i in range(4) for b in ((W, KN[i], 0.5, 0.36), (KN[i], TIPS[i], 0.36, 0.2))]


def seg_dist(p, a, b):
    ax, ay = a; bx, by = b; px, py = p
    dx, dy = bx - ax, by - ay
    t = max(0.0, min(1.0, ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy)))
    return math.hypot(px - ax - t * dx, py - ay - t * dy)


def bone_dist(p): return min(seg_dist(p, a, b) for a, b, _, _ in BONES)


def frame_z(x, y):
    """The bones' surface: just behind the back, curving further back toward the tips."""
    return -2.55 - 0.06 * x - 0.012 * x * x


def skin_z(x, y):
    """The skin billows back between the bones."""
    d = bone_dist((x, y))
    return frame_z(x, y) - 0.95 * (1 - math.exp(-d / 2.2))


# ---- the picture --------------------------------------------------------------------------------
def tex(x, y): return ((x - U0) * K, (V0 - y) * K)


def paint():
    SS = 2  # paint at twice the size, then shrink: smooth edges
    big = Image.new("RGBA", (TW * SS, TH * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(big)
    poly = [(tex(x, y)[0] * SS, tex(x, y)[1] * SS) for x, y in OUT]
    # the skin: a shape mask, coloured by distance from the wrist and from the bones
    mask = Image.new("L", big.size, 0)
    ImageDraw.Draw(mask).polygon(poly, fill=255)
    w, h = 26 * K * SS, 26 * K * SS
    ys, xs = np.mgrid[0:h, 0:w].astype(np.float32)
    fx = xs / (K * SS) + U0
    fy = V0 - ys / (K * SS)
    dw = np.hypot(fx - W[0], fy - W[1])
    db = np.full(fx.shape, 99.0, np.float32)
    for a, b, _, _ in BONES:
        ax, ay = a; bx, by = b
        dx, dy = bx - ax, by - ay
        t = np.clip(((fx - ax) * dx + (fy - ay) * dy) / (dx * dx + dy * dy), 0, 1)
        db = np.minimum(db, np.hypot(fx - ax - t * dx, fy - ay - t * dy))
    rng = np.random.default_rng(11)
    noise = np.array(Image.fromarray((rng.random((h // 8, w // 8)) * 255).astype(np.uint8)).resize((w, h), Image.BICUBIC)) / 255.0
    out_t = np.clip(dw / 13.0, 0, 1)                # 0 at the wrist .. 1 far out
    near = np.exp(-db / 1.6)                        # dark near the bones
    r = 92 + 88 * out_t - 40 * near + 14 * (noise - 0.5)
    g = 6 + 14 * out_t - 4 * near + 4 * (noise - 0.5)
    b = 20 + 26 * out_t - 10 * near + 6 * (noise - 0.5)
    rgb = np.stack([r, g, b], -1).clip(0, 255).astype(np.uint8)
    skin = Image.fromarray(rgb, "RGB").convert("RGBA")
    big.paste(skin, (0, 0), mask.crop((0, 0, w, h)))
    d = ImageDraw.Draw(big)
    # veins: faint curved lines across the skin, from one finger to the next (like a real bat wing)
    vein = Image.new("RGBA", big.size, (0, 0, 0, 0))
    vd = ImageDraw.Draw(vein)
    fingers = [(W, TIPS[i]) for i in range(4)] + [(W, B)]
    for i in range(4):
        (a0, a1), (b0, b1) = fingers[i], fingers[i + 1]
        for t in (0.38, 0.62, 0.84):
            pa, pb = lerp(a0, a1, t), lerp(b0, b1, t * 0.97)
            mid = lerp(pa, pb, 0.5)
            c = lerp(mid, W, -0.10)  # bowed outward a little
            pts = []
            for k in range(13):
                q = k / 12
                x = (1 - q) ** 2 * pa[0] + 2 * (1 - q) * q * c[0] + q * q * pb[0]
                y = (1 - q) ** 2 * pa[1] + 2 * (1 - q) * q * c[1] + q * q * pb[1]
                pts.append(tex(x, y))
            vd.line([(x * SS, y * SS) for x, y in pts], fill=(60, 4, 16, 150), width=max(2, int(0.1 * K * SS)))
    vein = vein.filter(ImageFilter.GaussianBlur(1.2 * SS))
    big = Image.alpha_composite(big, vein)
    d = ImageDraw.Draw(big)
    # the rim: a bright thin edge just inside the free edge
    free = [tex(x, y) for x, y in OUT[3:]]
    d.line([(x * SS, y * SS) for x, y in free], fill=(232, 44, 70, 255), width=int(0.22 * K * SS))
    big = Image.composite(big, Image.new("RGBA", big.size, (0, 0, 0, 0)), mask)

    # the glow copy: only the rim, soft
    glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.line([(x * SS, y * SS) for x, y in free], fill=(255, 40, 70, 255), width=int(0.7 * K * SS))
    glow = glow.filter(ImageFilter.GaussianBlur(0.35 * K * SS))
    gm = Image.composite(glow, Image.new("RGBA", glow.size, (0, 0, 0, 0)), mask.crop((0, 0, w, h)))
    a = np.array(gm).astype(np.float32)
    a[..., 3] = np.clip(a[..., 3] * 0.85, 0, 255)
    big.paste(Image.fromarray(a.astype(np.uint8), "RGBA"), (GLOW_DU * SS, 0))

    img = big.resize((TW, TH), Image.LANCZOS)
    px = img.load()
    # the bone strip (x 432..464): glossy black with a red-brown sheen along the ridge
    for y in range(0, 256):
        for x in range(432, 464):
            c = abs((x - 448) / 16.0)
            hi = max(0.0, 1 - c * 2.4) ** 2
            shade = 1 - 0.55 * c
            px[x, y] = (int(22 * shade + 92 * hi), int(10 * shade + 40 * hi), int(16 * shade + 46 * hi), 255)
    # claw strip (x 464..480): ivory, darker toward the point (v grows toward the point)
    for y in range(0, 64):
        for x in range(464, 480):
            t = y / 63.0
            s = 1 - abs((x - 472) / 8.0) * 0.35
            px[x, y] = (int((236 - 120 * t) * s), int((226 - 125 * t) * s), int((204 - 125 * t) * s), 255)
    # gem (x 480..512, y 0..32): deep red with a bright glint
    for y in range(0, 32):
        for x in range(480, 512):
            dx, dy = (x - 490) / 10.0, (y - 10) / 10.0
            glint = max(0.0, 1 - math.hypot(dx, dy)) ** 3
            px[x, y] = (int(150 + 100 * glint), int(8 + 200 * glint), int(30 + 190 * glint), 255)
    return img


# ---- the shape ------------------------------------------------------------------------------------
lines = []


def f(v): return f"{v:.3f}".rstrip("0").rstrip(".")


def shrink(p):
    """Scales a point round the wing's pivot (on whichever side it is)."""
    x, y, z = p
    px = PIVOT[0] if x >= 0 else -PIVOT[0]
    return (px + (x - px) * SCALE, PIVOT[1] + (y - PIVOT[1]) * SCALE, PIVOT[2] + (z - PIVOT[2]) * SCALE)


def quad(kind, ps, uvs, ns=None):
    """ns: optional smooth normals at the 4 corners, so the curved skin and round bones shade smoothly."""
    ps = [shrink(p) for p in ps]
    tail = "" if ns is None else " " + " ".join(f(c) for n in ns for c in (np.array(n) / np.linalg.norm(n)))
    lines.append(kind + " " + " ".join(f(c) for p in ps for c in p) + " " + " ".join(f(c) for uv in uvs for c in uv) + tail)


def skin_normal(sign, x, y):
    """The skin's normal facing back (-z), from the slope of skin_z."""
    e = 0.05
    fx = (skin_z(x + e, y) - skin_z(x - e, y)) / (2 * e)
    fy = (skin_z(x, y + e) - skin_z(x, y - e)) / (2 * e)
    return (sign * fx, fy, -1.0)


def point_in(poly, x, y):
    inside = False
    n = len(poly)
    for i in range(n):
        (x1, y1), (x2, y2) = poly[i], poly[(i + 1) % n]
        if (y1 > y) != (y2 > y) and x < x1 + (y - y1) * (x2 - x1) / (y2 - y1):
            inside = not inside
    return inside


def skin(sign):
    """The skin as a grid of small quads (cells outside the shape are left out; the picture cuts the rest)."""
    step = 1.0
    for gx in np.arange(0.0, 25.0, step):
        for gy in np.arange(6.0, 31.0, step):
            cs = [(gx, gy), (gx + step, gy), (gx + step, gy + step), (gx, gy + step)]
            probe = [(gx + a * step, gy + b * step) for a in (0, 0.5, 1) for b in (0, 0.5, 1)]
            if not any(point_in(OUT, *p) for p in probe):
                continue
            ps = [(sign * x, y, skin_z(x, y)) for x, y in cs]
            uvs = [tex(x, y) for x, y in cs]
            quad("quad", ps, uvs, [skin_normal(sign, x, y) for x, y in cs])
            quad("glow", [(x, y, z - 0.02) for x, y, z in ps], [(u + GLOW_DU, v) for u, v in uvs])


def tube(sign, a, b, ra, rb, u0=432, u1=464, v0=0.0, v1=256.0, tip=False):
    """A tapered four-sided tube from a to b (flat coords) on the bone surface; a point at b when tip."""
    (ax, ay), (bx, by) = a, b
    A = np.array([sign * ax, ay, frame_z(ax, ay)]); Bp = np.array([sign * bx, by, frame_z(bx, by)])
    axis = Bp - A
    L = np.linalg.norm(axis); axis /= L
    n1 = np.cross(axis, [0, 0, 1.0]); n1 /= np.linalg.norm(n1)
    n2 = np.cross(axis, n1)
    def ring(c, r):
        return [c + r * (math.cos(k * math.pi / 2 + math.pi / 4) * n1 + math.sin(k * math.pi / 2 + math.pi / 4) * n2) for k in range(4)]
    ra_, rb_ = ring(A, ra), ring(Bp, 0.02 if tip else rb)
    vlen = min(v1 - v0, L * 24)
    for k in range(4):
        k2 = (k + 1) % 4
        quad("quad", [ra_[k], ra_[k2], rb_[k2], rb_[k]],
             [(u0, v0), (u1, v0), (u1, v0 + vlen), (u0, v0 + vlen)],
             [ra_[k] - A, ra_[k2] - A, rb_[k2] - Bp if not tip else ra_[k2] - A, rb_[k] - Bp if not tip else ra_[k] - A])
    if not tip:  # caps
        um, vm = (u0 + u1) / 2, v0 + 2
        quad("quad", ra_, [(um, vm)] * 4)
        quad("quad", rb_[::-1], [(um, vm)] * 4)


def joint(sign, p, r):
    """A small knob (an octahedron) at a joint."""
    c = np.array([sign * p[0], p[1], frame_z(*p)])
    ax = [np.array(v) * r for v in ((1, 0, 0), (0, 1, 0), (-1, 0, 0), (0, -1, 0))]
    fz = np.array([0, 0, r * 1.1])
    for k in range(4):
        a, b = c + ax[k], c + ax[(k + 1) % 4]
        for z in (fz, -fz):
            quad("quad", [a, b, c + z, c + z], [(440, 20), (456, 20), (448, 60), (448, 60)])


def wing(sign):
    lines.append(f"piece vampire_wings BODY {'FLAP_RIGHT' if sign < 0 else 'FLAP_LEFT'} 0 0 {f(sign * PIVOT[0])} {f(PIVOT[1])} {f(PIVOT[2])}")
    skin(sign)
    # where the aura's mist drips from: points along the skin's free edge
    for k in range(3, len(OUT), 3):
        x, y = OUT[k]
        lines.append("edge " + " ".join(f(c) for c in shrink((sign * x, y, skin_z(x, y)))))
    for a, b, ra, rb in BONES:
        tube(sign, a, b, ra, rb)
    for p, r in [(E, 0.95), (W, 0.85)] + [(k, 0.45) for k in KN]:
        joint(sign, p, r)
    for i, t in enumerate(TIPS):  # claws past each finger tip
        dx, dy = t[0] - KN[i][0], t[1] - KN[i][1]
        L = math.hypot(dx, dy)
        tube(sign, t, (t[0] + dx / L * 1.3, t[1] + dy / L * 1.3 - 0.25), 0.26, 0, 464, 480, 0, 64, tip=True)
    # the hooked thumb claw on the wrist
    th = (W[0] + 0.4, W[1] + 1.6)
    tube(sign, W, th, 0.4, 0.3, 464, 480, 0, 30)
    tube(sign, th, (th[0] - 0.9, th[1] + 0.7), 0.3, 0, 464, 480, 30, 64, tip=True)
    # a blood gem set in the wrist, facing back
    c = np.array([sign * W[0], W[1], frame_z(*W) - 0.75])
    r = 0.45
    ring = [c + np.array(v) for v in ((r, 0, 0), (0, r, 0), (-r, 0, 0), (0, -r, 0))]
    for k in range(4):
        a, b = ring[k], ring[(k + 1) % 4]
        quad("quad", [a, b, c + [0, 0, -0.35], c + [0, 0, -0.35]], [(482, 2), (498, 2), (490, 10), (490, 10)])


wing(-1)
wing(1)
img = paint()
for p in ["app/src/main/res/drawable-nodpi/wings_vampire.png", "client-mod/src/main/resources/assets/xenion-client/textures/cosmetic/wings_vampire.png"]:
    img.save(p)
for p in ["app/src/main/res/raw/vampire_wings.txt", "client-mod/src/main/resources/assets/xenion-client/cosmetic/vampire_wings.txt"]:
    os.makedirs(os.path.dirname(p), exist_ok=True)
    open(p, "w").write("# made by tools/make-vampire-wings.py\n" + "\n".join(lines) + "\n")
print(len(lines), "lines")
