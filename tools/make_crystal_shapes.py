"""DA's own crystal shape (#70): options drawn as a mockup sheet, and the picked one written as an OBJ.

DE's crystal is about 1.5 tall and 0.5 wide (a six-sided band with a point at each end). These shapes keep that
size so every renderer's scale still fits, but the geometry is our own.

    python tools/make_crystal_shapes.py            # mockup sheet -> docs/mockups/crystal-shape/sheet.png
    python tools/make_crystal_shapes.py --obj B    # write option B as assets/draconicascension/models/block/crystal.obj
"""
import argparse
import math
import os

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def ring(n, r, y, twist=0.0):
    return [(r * math.cos(2 * math.pi * i / n + twist), y, r * math.sin(2 * math.pi * i / n + twist)) for i in range(n)]


def build(rings, tip_top, tip_bottom):
    """rings bottom to top, each a list of n points; returns (verts, tri faces as index triples, outward)."""
    v = [p for rg in rings for p in rg] + [(0, tip_top, 0), (0, tip_bottom, 0)]
    n = len(rings[0])
    top, bot = len(v) - 2, len(v) - 1
    f = []
    for k in range(len(rings) - 1):
        a, b = k * n, (k + 1) * n
        for i in range(n):
            j = (i + 1) % n
            f += [(a + i, b + i, b + j), (a + i, b + j, a + j)]
    last = (len(rings) - 1) * n
    for i in range(n):
        j = (i + 1) % n
        f.append((last + i, top, last + j))
        f.append((i, (j), bot))
    return v, f


OPTIONS = {
    "A": ("Hex, longer points", "6 sides like DE, shorter band, longer tips",
          lambda: build([ring(6, .25, -.28), ring(6, .25, .28)], .75, -.75)),
    "B": ("Octagon", "8 sides, slimmer band",
          lambda: build([ring(8, .24, -.32), ring(8, .24, .32)], .75, -.75)),
    "C": ("Twisted hex", "top ring turned 30 degrees: triangle facets on the band",
          lambda: build([ring(6, .25, -.32), ring(6, .25, .32, math.pi / 6)], .75, -.75)),
    "D": ("Waisted hex", "band bulges at the middle, three rings",
          lambda: build([ring(6, .21, -.36), ring(6, .27, 0, math.pi / 6), ring(6, .21, .36)], .75, -.75)),
}


def normal(v, a, b, c):
    pa, pb, pc = v[a], v[b], v[c]
    u = [pb[i] - pa[i] for i in range(3)]
    w = [pc[i] - pa[i] for i in range(3)]
    n = (u[1] * w[2] - u[2] * w[1], u[2] * w[0] - u[0] * w[2], u[0] * w[1] - u[1] * w[0])
    ln = math.sqrt(sum(x * x for x in n)) or 1
    return tuple(x / ln for x in n)


def fix_winding(v, f):
    """Make every face point away from the shape's centre (a convex shape)."""
    mid = [sum(p[i] for p in v) / len(v) for i in range(3)]
    out = []
    for a, b, c in f:
        n = normal(v, a, b, c)
        cen = [(v[a][i] + v[b][i] + v[c][i]) / 3 - mid[i] for i in range(3)]
        out.append((a, b, c) if sum(n[i] * cen[i] for i in range(3)) > 0 else (a, c, b))
    return out


# Option A's half crystal, for the Field and Ward Crystals (sits on their base, flat bottom at y 0.04, point at 0.84).
HALF_A = lambda: build([ring(6, .25, .04), ring(6, .25, .36)], .84, .04)


def render(v, f, size, yaw, pitch, colour):
    """Flat-shaded orthographic render, painter's order."""
    img = Image.new("RGBA", size, (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    cy_, sy_ = math.cos(yaw), math.sin(yaw)
    cp, sp = math.cos(pitch), math.sin(pitch)

    def tf(p):
        x, y, z = p
        x, z = x * cy_ - z * sy_, x * sy_ + z * cy_
        y, z = y * cp - z * sp, y * sp + z * cp
        return x, y, z

    t = [tf(p) for p in v]
    scale = size[1] / 1.75
    light = (-.45, .6, .65)
    ln = math.sqrt(sum(c * c for c in light))
    light = [c / ln for c in light]
    faces = []
    for a, b, c in f:
        pa, pb, pc = t[a], t[b], t[c]
        u = [pb[i] - pa[i] for i in range(3)]
        w = [pc[i] - pa[i] for i in range(3)]
        n = (u[1] * w[2] - u[2] * w[1], u[2] * w[0] - u[0] * w[2], u[0] * w[1] - u[1] * w[0])
        nl = math.sqrt(sum(x * x for x in n)) or 1
        n = [x / nl for x in n]
        if n[2] <= 0:  # facing away (camera looks down -z... towards +z is visible)
            continue
        shade = .35 + .65 * max(0, sum(n[i] * light[i] for i in range(3)))
        faces.append(((pa[2] + pb[2] + pc[2]) / 3, [pa, pb, pc], shade))
    faces.sort(key=lambda x: x[0])
    for _, pts, shade in faces:
        poly = [(size[0] / 2 + p[0] * scale, size[1] / 2 - p[1] * scale) for p in pts]
        col = tuple(min(255, int(c * shade)) for c in colour) + (255,)
        d.polygon(poly, fill=col, outline=tuple(min(255, int(c * 1.25)) for c in colour) + (255,))
    return img


TIERS = [("Ice (Conductor)", (190, 215, 235)), ("Drake / green", (80, 220, 120)), ("Chaotic / red", (235, 70, 60))]


def sheet(out):
    pw, ph = 170, 300
    head = 70
    W = pw * 4 + 40
    H = 60 + len(OPTIONS) * (ph + head)
    img = Image.new("RGBA", (W, H), (24, 22, 30, 255))
    d = ImageDraw.Draw(img)
    try:
        big, small = ImageFont.truetype("arial.ttf", 22), ImageFont.truetype("arial.ttf", 14)
    except OSError:
        big = small = ImageFont.load_default()
    d.text((20, 18), "DA crystal shape (#70): pick one. Size matches DE's (1.5 tall, ~0.5 wide).", font=big, fill=(235, 235, 235))
    y = 60
    for key, (name, note, mk) in OPTIONS.items():
        v, f = mk()
        f = fix_winding(v, f)
        d.text((20, y + 8), f"{key}  {name}", font=big, fill=(255, 210, 120))
        d.text((20, y + 38), note, font=small, fill=(190, 190, 200))
        x = 20
        views = [(TIERS[0][1], 0.0, 0.0)] + [(c, .35, -.3) for _, c in TIERS]
        for colour, yaw, pitch in views:
            img.alpha_composite(render(v, f, (pw, ph), yaw + .2, pitch, colour), (x, y + head))
            x += pw
        y += ph + head
    os.makedirs(os.path.dirname(out), exist_ok=True)
    img.save(out)
    print("wrote", out)


def write_obj(mk, title, out):
    v, f = mk()
    f = fix_winding(v, f)
    lines = [f"# Draconic Ascension {title}; made by tools/make_crystal_shapes.py", "o Crystal"]
    lines += [f"v {x:.5f} {y:.5f} {z:.5f}" for x, y, z in v]
    lines += ["vt 0 0", "vt 1 0", "vt 0.5 1"]
    lines += ["vn %.5f %.5f %.5f" % normal(v, *t) for t in f]
    lines += [f"f {a + 1}/1/{i + 1} {b + 1}/2/{i + 1} {c + 1}/3/{i + 1}" for i, (a, b, c) in enumerate(f)]
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with open(out, "w", newline="\n") as fh:
        fh.write("\n".join(lines) + "\n")
    print("wrote", out)


def write_textures(tex):
    """crystal_far.png: the crystal's plain look when the shader is off (far away), light grain, tinted by the renderer.
    pedestal_halo.png: the soft glow behind the Pedestal orb and in every crystal's core (the status glow), white so the
    colour tints it. The glow is in the alpha (#219): the halo is drawn with the eyes type, which blends by alpha in
    this Minecraft, so a grey glow on opaque pixels showed as a dark round disc."""
    import random
    rnd = random.Random(70)
    far = Image.new("RGBA", (64, 64))
    far.putdata([(v, v, v, 255) for v in (rnd.randint(205, 245) for _ in range(64 * 64))])
    halo = Image.new("RGBA", (32, 32))
    px = []
    for y in range(32):
        for x in range(32):
            r = math.hypot(x - 15.5, y - 15.5) / 15.5
            glow = max(0.0, 1 - r) ** 1.6 + 0.45 * math.exp(-((r - .78) / .07) ** 2)   # soft middle, faint rim
            v = int(255 * min(1.0, glow))
            px.append((255, 255, 255, v) if v else (0, 0, 0, 0))
    halo.putdata(px)
    os.makedirs(tex, exist_ok=True)
    far.save(os.path.join(tex, "crystal_far.png"))
    halo.save(os.path.join(tex, "pedestal_halo.png"))
    print("wrote crystal_far.png, pedestal_halo.png in", tex)


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--obj", choices=sorted(OPTIONS))
    ap.add_argument("--textures", action="store_true", help="write crystal_far.png and pedestal_halo.png")
    a = ap.parse_args()
    if a.textures:
        write_textures(os.path.join(ROOT, "src/main/resources/assets/draconicascension/textures/block"))
    elif a.obj:
        models = os.path.join(ROOT, "src/main/resources/assets/draconicascension/models/block")
        write_obj(OPTIONS[a.obj][2], f"crystal, option {a.obj} ({OPTIONS[a.obj][0]})", os.path.join(models, "crystal.obj"))
        if a.obj == "A":
            write_obj(HALF_A, "half crystal, option A", os.path.join(models, "crystal_half.obj"))
    else:
        sheet(os.path.join(ROOT, "docs/mockups/crystal-shape/sheet.png"))
