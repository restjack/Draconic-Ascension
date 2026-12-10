"""Machine art (issue #70): DA's own models and textures for the Compact Generator, Mob Grinder and Celestial Manipulator.

Usage: python -I tools/make_machine_art.py            (writes the shipped Option A assets)
       python -I tools/make_machine_art.py --mockups  (also redraws the mockup sheets)
The owner picked Option A for all three blocks (2026-12-06). The shipped assets: textures/block/{generator,grinder,celestial}/,
models/block/{generator,grinder,celestial}/<tier>[_on].json, blockstates and item definitions, and the grinder's sword
textures (textures/block/grinder/sword_<tier>.png, drawn on by GrinderRenderer).
Mockup sheets: docs/mockups/art-machines/<block>.png (two options per block, every tier, idle and active) and overview.png.
  Option A - DA's existing look: the crystals' tier slab (field_crystal_side / top, crystal_bottom) under a body drawn
             from the same steel, with the slab's tier colours.
  Option B - new 16x art in Draconic Evolution's machine style (dark frame bars, ribbed steel panels, bolts), drawn
             here from scratch. No Draconic Evolution or Brandon's Core texture or model is read.

Models are Minecraft block-model elements (from / to / faces, auto UVs as the game computes them), so the same data
that the sheets render can be written out as the shipped models once an option is chosen.
Texture convention while drawing: alpha 254 = emissive (full bright, glows in the sheets), 255 = normal.

HD resource pack (#78): python -I tools/make_machine_art.py --scale 2 draws the shipped Option A textures again at 32x
into src/hdpack (textures only, models untouched), on the HD slab steel from make_slab_assets.py: bevelled rims, a
grate with glowing coals, round eye sockets, a turning fan, a shaded orb. No Pillow needed.
"""
import math
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import hdkit as H  # noqa: E402  (also lets PIL imports work without Pillow)
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "..", "src", "main", "resources", "assets", "draconicascension")
TEX = os.path.join(ASSETS, "textures", "block")
OUT = os.path.join(HERE, "..", "docs", "mockups", "art-machines")

TIERS = ["drake", "wyvern", "draconic", "chaotic"]
# Bright accent (crystal_bottom brackets) and stripe (field_crystal_side) per tier, read from DA's own textures.
ACCENT, STRIPE = {}, {}
for _t in TIERS:
    ACCENT[_t] = Image.open(os.path.join(TEX, f"crystal_bottom_{_t}.png")).convert("RGB").getpixel((2, 2))
    STRIPE[_t] = Image.open(os.path.join(TEX, f"field_crystal_side_{_t}.png")).convert("RGB").getpixel((5, 12))


# ---------- pixel helpers ----------
def C(c, f=1.0, a=255):
    return tuple(max(0, min(255, round(v * f))) for v in c[:3]) + (a,)


def E(c, f=1.0):
    return C(c, f, 254)


def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def da(name):
    return Image.open(os.path.join(TEX, name + ".png")).convert("RGBA")


def rect(im, x0, y0, x1, y1, c):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            im.putpixel((x, y), c)


def hline(im, x0, x1, y, c):
    rect(im, x0, y, x1, y, c)


def vline(im, x, y0, y1, c):
    rect(im, x, y0, x, y1, c)


def disc(im, cx, cy, r, fn):
    for y in range(16):
        for x in range(16):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if d <= r:
                c = fn(x, y, d)
                if c:
                    im.putpixel((x, y), c)


# ---------- Option A textures: drawn from DA's crystal slab art ----------
RIM_L, RIM_D, HOLE = (0x6C, 0x6C, 0x78), (0x26, 0x26, 0x2E), (0x0B, 0x07, 0x10)


def a_metal():
    """DA's slab steel without its rim (make_slab_assets.steel_plain at 16x, #216); callers add a_rim."""
    import make_slab_assets as SL
    return SL.to_image(SL.steel_plain(1, "machine-a"))


def a_rim(im, x0=0, y0=0, x1=15, y1=15):
    hline(im, x0, x1, y0, C(RIM_L))
    vline(im, x0, y0, y1, C(RIM_L))
    hline(im, x0 + 1, x1, y1, C(RIM_D))
    vline(im, x1, y0 + 1, y1, C(RIM_D))


def a_side(t, vents=True):
    im = a_metal()
    a_rim(im)
    hline(im, 2, 13, 3, C(STRIPE[t]))  # the slab's stripe, repeated high on the body
    if vents:
        for y in (6, 8, 10):
            hline(im, 3, 12, y, C(HOLE))
            hline(im, 3, 12, y + 1, C(RIM_L, 0.85))
    return im


def a_top(t, centre):
    """Crystal top: rim, tier pips in the corners, a centre feature drawn by centre(im)."""
    im = a_metal()
    a_rim(im)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        im.putpixel((x, y), C(STRIPE[t]))
    centre(im)
    return im


def gen_a(t, on):
    side = a_side(t)
    front = a_metal()
    a_rim(front)
    hline(front, 2, 13, 3, C(STRIPE[t]))
    # Furnace mouth: dark recess with a bevel and three grate bars; fire behind them when burning.
    rect(front, 3, 6, 12, 12, C(RIM_D))
    rect(front, 4, 7, 11, 12, C(HOLE))
    hline(front, 3, 12, 5, C(RIM_L))
    for y in range(7, 13):
        for x in range(4, 12):
            if on:
                k = (y - 7) / 5
                front.putpixel((x, y), E(mix((0xFF, 0xE0, 0x80), ACCENT[t], 0.25 + 0.5 * (1 - k)) if (x + y) % 3 else mix((0xFF, 0x80, 0x20), ACCENT[t], 0.4)))
    for x in (5, 8, 10):
        vline(front, x, 7, 12, C(RIM_L, 0.7))
    hline(front, 3, 12, 13, C(RIM_L, 0.8))

    def exhaust(im):
        disc(im, 8, 8, 4.2, lambda x, y, d: C(RIM_D) if d > 3.2 else (C(HOLE) if (x + y) % 2 else C(RIM_L, 0.55)))

    top = a_top(t, exhaust)
    cap = a_metal()
    a_rim(cap)
    hline(cap, 0, 15, 1, E(ACCENT[t]) if on else C(STRIPE[t]))  # the stack is 2 px tall: rows 0-1 show
    return dict(side=side, front=front, top=top, cap=cap)


def grinder_a(t, on):
    side = a_side(t)
    front = a_metal()
    a_rim(front)
    hline(front, 2, 13, 3, C(STRIPE[t]))
    # Two eyes in the sensor's style: a dark socket ring, a pupil that burns tier-red when running.
    for cx in (5, 11):
        disc(front, cx, 8, 2.6, lambda x, y, d: C(RIM_D) if d > 1.6 else (E(mix(ACCENT[t], (255, 230, 200), 0.6 if d < 0.8 else 0.1)) if on else C(HOLE)))
    # Jaw grille
    rect(front, 4, 11, 11, 13, C(HOLE))
    for x in range(4, 12, 2):
        vline(front, x, 11, 13, C(RIM_L, 0.8))

    def intake(im):
        rect(im, 3, 3, 12, 12, C(RIM_D))
        rect(im, 4, 4, 11, 11, C(HOLE))
        for k in range(4, 12):  # fan blades, a static four-arm cross; the renderer's fan spins over it
            im.putpixel((k, k), C(RIM_L, 0.7))
            im.putpixel((15 - k, k), C(RIM_L, 0.7))
        rect(im, 7, 7, 8, 8, C(ACCENT[t]))

    top = a_top(t, intake)
    return dict(side=side, front=front, top=top)


def celestial_a(t, on):
    post = a_metal()
    a_rim(post)
    vline(post, 7, 0, 15, C(STRIPE[t]))
    ring = a_metal()
    a_rim(ring)
    hline(ring, 0, 15, 1, C(STRIPE[t]))  # the ring is 2 px tall: rows 0-1 show
    import make_slab_assets as SL
    plain = H.Canvas(16, 16)
    plain.metal(SL.STEEL, "machine-plain", amp=0.06, streak=0.04)  # the same plain metal as the HD one
    plain = SL.to_image(plain)
    orb = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            k = 1 - math.hypot(x - 5, y - 5) / 14
            orb.putpixel((x, y), E(mix(ACCENT[t], (255, 255, 255), max(0.0, k * 0.8))) if on else C(mix(ACCENT[t], (255, 255, 255), max(0.0, k * 0.5)), 0.8))
    return dict(post=post, ring=ring, orb=orb, plain=plain)


# ---------- Option B textures: Draconic Evolution's machine style, drawn fresh ----------
FRAME = (0x14, 0x1C, 0x20)          # near-black teal frame bars
B_STEEL = [(0x5E, 0x60, 0x66), (0x62, 0x64, 0x6A), (0x5A, 0x5C, 0x62), (0x66, 0x68, 0x6E)]
B_DARK = (0x2C, 0x2E, 0x33)


def b_panel(seed, ribs=True):
    """Grey steel panel: soft noise, darker rim, bolts in the corners, horizontal ribs."""
    r = random.Random(seed)
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), C(r.choice(B_STEEL)))
    for k in range(16):
        for p in ((k, 0), (k, 15), (0, k), (15, k)):
            im.putpixel(p, C(B_STEEL[0], 0.62))
    for k in range(1, 15):
        im.putpixel((k, 1), C(B_STEEL[0], 1.18))
        im.putpixel((1, k), C(B_STEEL[0], 1.18))
    if ribs:
        for y in range(4, 13, 2):
            hline(im, 3, 12, y, C(B_STEEL[0], 0.78))
            hline(im, 3, 12, y - 1, C(B_STEEL[0], 1.12))
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        im.putpixel((x, y), C(B_DARK))
    return im


def b_frame(t):
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), C(FRAME, 1.25 if (x + y) % 5 == 0 else 1.0))
    return im


def b_band(t, on):
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            c = mix(STRIPE[t], (255, 255, 255), 0.35) if y % 4 == 0 else STRIPE[t]
            im.putpixel((x, y), E(c) if on else C(c, 0.9))
    return im


def gen_b(t, on):
    side = b_panel("gs" + t)
    hline(side, 2, 13, 13, C(STRIPE[t]))
    front = b_panel("gf" + t, ribs=False)
    rect(front, 3, 3, 12, 11, C(B_DARK))
    rect(front, 4, 4, 11, 10, C(FRAME))
    for y in range(4, 11):
        for x in range(4, 12):
            if on:
                front.putpixel((x, y), E(mix((0xFF, 0xD0, 0x60), (0xFF, 0x50, 0x10), (y - 4) / 7)) if x % 2 else E((0xFF, 0x90, 0x30), 0.8))
            elif x % 2 == 0:
                front.putpixel((x, y), C(B_STEEL[0], 0.5))
    hline(front, 3, 12, 13, C(STRIPE[t]))
    top = b_panel("gt" + t, ribs=False)
    disc(top, 8, 8, 5.2, lambda x, y, d: C(B_DARK) if d > 4.3 else (C(FRAME) if (x * 3 + y) % 4 else C(B_STEEL[2], 0.8)))
    disc(top, 8, 8, 1.2, lambda x, y, d: C(STRIPE[t]))
    return dict(side=side, front=front, top=top, frame=b_frame(t), band=b_band(t, on))


def grinder_b(t, on):
    side = b_panel("ms" + t)
    hline(side, 2, 13, 13, C(STRIPE[t]))
    front = b_panel("mf" + t, ribs=False)
    # A skull plate: brow ridge, two sockets with tier-red eyes when running, a toothed grille.
    rect(front, 3, 4, 12, 12, C(B_STEEL[0], 0.85))
    hline(front, 3, 12, 4, C(B_STEEL[0], 1.2))
    for x0 in (4, 9):
        rect(front, x0, 6, x0 + 2, 8, C(FRAME))
        if on:
            rect(front, x0 + 1, 7, x0 + 1, 7, E(mix(ACCENT[t], (255, 255, 255), 0.5)))
            front.putpixel((x0, 7), E(ACCENT[t]))
            front.putpixel((x0 + 2, 7), E(ACCENT[t]))
    rect(front, 5, 10, 10, 11, C(FRAME))
    for x in range(5, 11, 2):
        front.putpixel((x, 10), C(B_STEEL[3], 1.2))
    hline(front, 3, 12, 13, C(STRIPE[t]))
    top = b_panel("mt" + t, ribs=False)
    rect(top, 3, 3, 12, 12, C(FRAME))
    for k in range(3, 13):
        top.putpixel((k, k), C(B_STEEL[2], 0.9))
        top.putpixel((15 - k, k), C(B_STEEL[2], 0.9))
    rect(top, 7, 7, 8, 8, C(STRIPE[t]))
    return dict(side=side, front=front, top=top, frame=b_frame(t), band=b_band(t, on))


def celestial_b(t, on):
    plinth = b_panel("cp" + t, ribs=False)
    hline(plinth, 0, 15, 12, C(STRIPE[t]))
    ptop = b_panel("ct" + t, ribs=False)
    rect(ptop, 3, 3, 12, 12, C(FRAME))
    disc(ptop, 8, 8, 4.5, lambda x, y, d: (E(mix(ACCENT[t], (255, 255, 255), 0.4 * (1 - d / 4.5))) if on else C(ACCENT[t], 0.7)) if d < 4.5 else None)
    arm = b_panel("ca" + t, ribs=False)
    vline(arm, 7, 0, 15, C(STRIPE[t]))
    sun = Image.new("RGBA", (16, 16))
    moon = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            sc, mc = mix((0xFF, 0xF0, 0x90), (0xFF, 0xA0, 0x20), ((x + y) % 4) / 4), mix((0xE8, 0xEE, 0xFF), (0x90, 0x98, 0xB8), 0.6 if (x * 7 + y * 3) % 5 == 0 else 0.1)
            sun.putpixel((x, y), E(sc) if on else C(sc, 0.7))
            moon.putpixel((x, y), E(mc) if on else C(mc, 0.7))
    return dict(plinth=plinth, ptop=ptop, arm=arm, frame=b_frame(t), sun=sun, moon=moon)


# ---------- models: element lists (Minecraft block-model elements) ----------
def el(a, b, faces):
    """faces: {face: texture key} or {face: (texture key, uv)}; missing uv = the game's auto UV."""
    return dict(from_=a, to=b, faces={f: (v if isinstance(v, tuple) else (v, None)) for f, v in faces.items()})


ALL6 = ("north", "south", "east", "west", "up", "down")


def box(a, b, tex, top=None, front=None, skip=()):
    f = {k: tex for k in ALL6 if k not in skip}
    if top:
        f["up"] = top
    if front:
        f["north"] = front
    return el(a, b, f)


def slab():
    sides = {k: ("wside", [0, 11, 16, 16]) for k in ("north", "south", "east", "west")}
    return el([0, 0, 0], [16, 5, 16], dict(sides, up="wtop", down="bottom"))


def a_slab_tex(t):
    return dict(wside=da(f"field_crystal_side_{t}"), wtop=da(f"field_crystal_top_{t}"), bottom=da(f"crystal_bottom_{t}"))


def frame_bars(lo=0, hi=16, w=1):
    """The 12 edge bars of a DE-style machine frame."""
    out = []
    for x in (lo, hi - w):
        for z in (lo, hi - w):
            out.append(box([x, lo, z], [x + w, hi, z + w], "frame"))
    for y in (lo, hi - w):
        for z in (lo, hi - w):
            out.append(box([lo + w, y, z], [hi - w, y + w, z + w], "frame"))
        for x in (lo, hi - w):
            out.append(box([x, y, lo + w], [x + w, y + w, hi - w], "frame"))
    return out


def model_gen_a(t, on):
    tx = dict(a_slab_tex(t), **gen_a(t, on))
    els = [slab(),
           box([1, 5, 1], [15, 14, 15], "side", top="top", front="front"),
           box([5, 14, 5], [11, 16, 11], "cap", top="top")]
    return els, tx


def model_gen_b(t, on):
    tx = gen_b(t, on)
    els = frame_bars() + [box([0.5, 0.5, 0.5], [15.5, 15.5, 15.5], "side", top="top", front="front"),
                          box([0.25, 11, 0.25], [15.75, 12, 15.75], "band", skip=("up", "down"))]
    return els, tx


def model_grinder_a(t, on):
    tx = dict(a_slab_tex(t), **grinder_a(t, on))
    return [slab(), box([1, 5, 1], [15, 15, 15], "side", top="top", front="front")], tx


def model_grinder_b(t, on):
    tx = grinder_b(t, on)
    els = frame_bars() + [box([0.5, 0.5, 0.5], [15.5, 15.5, 15.5], "side", top="top", front="front"),
                          box([0.25, 14, 0.25], [15.75, 15, 15.75], "band", skip=("up", "down"))]
    return els, tx


def model_celestial_a(t, on):
    tx = dict(a_slab_tex(t), **celestial_a(t, on))
    els = [slab()]
    for x in (1, 13):
        for z in (1, 13):
            els.append(box([x, 5, z], [x + 2, 14, z + 2], "post"))
    els += [box([1, 14, 1], [15, 16, 3], "ring", top="plain"), box([1, 14, 13], [15, 16, 15], "ring", top="plain"),
            box([1, 14, 3], [3, 16, 13], "ring", top="plain"), box([13, 14, 3], [15, 16, 13], "ring", top="plain"),
            box([7, 5, 7], [9, 7, 9], "post"),
            box([5.5, 7, 5.5], [10.5, 12, 10.5], "orb")]
    return els, tx


def model_celestial_b(t, on):
    tx = celestial_b(t, on)
    els = [box([0, 0, 0], [16, 4, 16], "plinth", top="ptop")]
    # West arm holds the sun, east arm the moon: a post up the side, a short beam in, the orb hanging over the plate.
    for x0, x1, bx0, bx1, ox, orb in ((1, 3, 3, 5, 4, "sun"), (13, 15, 11, 13, 9, "moon")):
        els += [box([x0, 4, 7], [x1, 14, 9], "arm"),
                box([bx0, 12, 7], [bx1, 14, 9], "arm"),
                box([ox, 8, 6.5], [ox + 3, 11, 9.5], orb),
                box([ox + 1, 11, 7.5], [ox + 2, 12, 8.5], "frame")]
    els.append(box([7, 4, 7], [9, 5, 9], "frame"))
    return els, tx


# ---------- isometric renderer for element models ----------
AUTO_UV = {
    "down": lambda a, b: [a[0], 16 - b[2], b[0], 16 - a[2]],
    "up": lambda a, b: [a[0], a[2], b[0], b[2]],
    "north": lambda a, b: [16 - b[0], 16 - b[1], 16 - a[0], 16 - a[1]],
    "south": lambda a, b: [a[0], 16 - b[1], b[0], 16 - a[1]],
    "west": lambda a, b: [a[2], 16 - b[1], b[2], 16 - a[1]],
    "east": lambda a, b: [16 - b[2], 16 - b[1], 16 - a[2], 16 - a[1]],
}
ROT180 = {"north": "south", "south": "north", "east": "west", "west": "east", "up": "up", "down": "down"}
SHADE = {"up": 1.0, "south": 0.8, "east": 0.62}


def render(els, tex, S=10, pad=10, front_left=True):
    """Draw the model seen from above the south-east corner. front_left turns it 180 degrees so its north (front)
    face is the left visible face, as a block facing south is placed."""
    quads = []  # (depth, poly corners in world coords, colour, emissive)
    for e in els:
        a, b = e["from_"], e["to"]
        uvs = {f: (k, uv or AUTO_UV[f](a, b)) for f, (k, uv) in e["faces"].items()}
        if front_left:
            a, b = [16 - b[0], a[1], 16 - b[2]], [16 - a[0], b[1], 16 - a[2]]
            uvs = {ROT180[f]: v for f, v in uvs.items()}
        for f in ("up", "south", "east"):
            if f not in uvs:
                continue
            key, uv = uvs[f]
            im = tex[key]
            sc = im.width / 16
            if f == "up":
                n, m = b[0] - a[0], b[2] - a[2]
                pt = lambda s, r: (a[0] + s * n, b[1], a[2] + r * m)
            elif f == "south":
                n, m = b[0] - a[0], b[1] - a[1]
                pt = lambda s, r: (a[0] + s * n, b[1] - r * m, b[2])
            else:
                n, m = b[2] - a[2], b[1] - a[1]
                pt = lambda s, r: (b[0], b[1] - r * m, b[2] - s * n)
            ni, mi = max(1, round(n * 2)), max(1, round(m * 2))
            for j in range(mi):
                for i in range(ni):
                    u = uv[0] + (i + 0.5) / ni * (uv[2] - uv[0])
                    v = uv[1] + (j + 0.5) / mi * (uv[3] - uv[1])
                    c = im.getpixel((min(im.width - 1, int(u * sc)), min(im.height - 1, int(v * sc))))
                    if c[3] == 0:
                        continue
                    corners = [pt(i / ni, j / mi), pt((i + 1) / ni, j / mi), pt((i + 1) / ni, (j + 1) / mi), pt(i / ni, (j + 1) / mi)]
                    cx, cy, cz = [sum(p[k] for p in corners) / 4 for k in range(3)]
                    quads.append((cx + cy + cz, corners, c, SHADE[f]))
    proj = lambda p: ((p[0] - p[2]) * S, (p[0] + p[2]) * S / 2 - p[1] * S)
    pts = [proj(p) for q in quads for p in q[1]]
    mx, my = min(p[0] for p in pts), min(p[1] for p in pts)
    W, H = int(max(p[0] for p in pts) - mx) + 2 * pad, int(max(p[1] for p in pts) - my) + 2 * pad
    img = Image.new("RGB", (W, H), (22, 21, 28))
    glow = Image.new("RGB", (W, H), (0, 0, 0))
    dr, dg = ImageDraw.Draw(img), ImageDraw.Draw(glow)
    for _, corners, c, shade in sorted(quads, key=lambda q: q[0]):
        poly = [(proj(p)[0] - mx + pad, proj(p)[1] - my + pad) for p in corners]
        if c[3] == 254:
            dr.polygon(poly, fill=c[:3], outline=c[:3])
            dg.polygon(poly, fill=c[:3])
        else:
            col = tuple(round(v * shade) for v in c[:3])
            dr.polygon(poly, fill=col, outline=col)
    halo = glow.filter(ImageFilter.GaussianBlur(S * 0.9)).point(lambda v: int(v * 0.6))
    return ImageChops.add(img, halo)


# ---------- sheets ----------
def font(n):
    for f in ("arialbd.ttf", "arial.ttf", "DejaVuSans.ttf"):
        try:
            return ImageFont.truetype(f, n)
        except OSError:
            pass
    return ImageFont.load_default(n)


def tex_strip(tex, keys, z=6):
    tiles = [tex[k].resize((16 * z, 16 * z), Image.NEAREST) for k in keys]
    im = Image.new("RGB", (len(tiles) * (16 * z + 6), 16 * z + 18), (22, 21, 28))
    d = ImageDraw.Draw(im)
    for i, t in enumerate(tiles):
        im.paste(t.convert("RGB"), (i * (16 * z + 6), 0), t.getchannel("A").point(lambda v: 255 if v else 0))
        d.text((i * (16 * z + 6), 16 * z + 3), keys[i], fill=(170, 170, 180), font=font(12))
    return im


BLOCKS = [
    ("compact_generator", "Compact Generator", TIERS, model_gen_a, model_gen_b,
     ["side", "front", "top", "cap"], ["side", "front", "top", "frame", "band"],
     "A: the crystals' tier slab under a steel furnace body; tier stripe, tier pips, exhaust stack with a tier ring.",
     "B: Draconic Evolution's machine style: dark frame bars, ribbed steel panels, fire window; tier band and stripe."),
    ("mob_grinder", "Mob Grinder", TIERS[1:], model_grinder_a, model_grinder_b,
     ["side", "front", "top"], ["side", "front", "top", "frame", "band"],
     "A: tier slab under a steel body; Sensor-style eyes that burn in the tier colour while it runs; fan intake on top.",
     "B: DE machine frame; skull plate whose eyes light in the tier colour while running; fan grille on top."),
    ("celestial_manipulator", "Celestial Manipulator", TIERS[1:], model_celestial_a, model_celestial_b,
     ["post", "ring", "orb"], ["plinth", "ptop", "arm", "sun", "moon"],
     "A: tier slab, four steel posts and a top ring around a tier-coloured orb (glows while working).",
     "B: DE-style plinth with a glowing tier plate, two steel arms holding a sun and a moon."),
]


def sheet(bid, title, tiers, ma, mb, ka, kb, da_, db_):
    """One row per tier: idle, running, back view, then that tier's textures."""
    parts = []
    for label, fn, keys, blurb in (("Option A - DA's own look (crystal slab)", ma, ka, da_),
                                   ("Option B - new art, Draconic Evolution style", mb, kb, db_)):
        rows = [(t, [render(*fn(t, False)), render(*fn(t, True)), render(*fn(t, False), front_left=False)],
                 tex_strip(fn(t, True)[1], keys)) for t in tiers]
        parts.append((label, blurb, rows))
    cw = max(im.width for p in parts for r in p[2] for im in r[1])
    ch = max(im.height for p in parts for r in p[2] for im in r[1])
    sw = max(r[2].width for p in parts for r in p[2])
    W = 130 + 3 * cw + 30 + sw + 20
    H = 70 + len(parts) * (70 + len(tiers) * (ch + 10)) + 20
    out = Image.new("RGB", (W, H), (14, 13, 18))
    d = ImageDraw.Draw(out)
    d.text((20, 18), f"{title} - mockups (issue #70)", fill=(235, 235, 240), font=font(28))
    y = 70
    for label, blurb, rows in parts:
        d.text((20, y), label, fill=(235, 235, 240), font=font(22))
        d.text((20, y + 32), blurb, fill=(170, 170, 185), font=font(15))
        for k, h in enumerate(("idle", "running", "back")):
            d.text((130 + k * cw + cw // 2 - 20, y + 52), h, fill=(120, 120, 135), font=font(13))
        y += 70
        for t, ims, strip in rows:
            d.text((20, y + ch // 2 - 10), t, fill=ACCENT[t], font=font(20))
            for k, im in enumerate(ims):
                out.paste(im, (130 + k * cw + (cw - im.width) // 2, y + ch - im.height))
            out.paste(strip, (130 + 3 * cw + 30, y + (ch - strip.height) // 2))
            y += ch + 10
        y += 20
    out = out.crop((0, 0, W, y))
    os.makedirs(OUT, exist_ok=True)
    out.save(os.path.join(OUT, bid + ".png"), optimize=True)


def overview():
    """All three blocks on one page to pick from: per block, Option A's tiers beside Option B's, running state."""
    rows = []
    for bid, title, tiers, ma, mb, *_ in BLOCKS:
        rows.append((title, tiers, [[render(*fn(t, True), S=7) for t in tiers] for fn in (ma, mb)]))
    cw = max(im.width for r in rows for o in r[2] for im in o)
    ch = max(im.height for r in rows for o in r[2] for im in o)
    gap = 60
    W = 40 + 2 * (4 * cw) + gap
    H = 80 + len(rows) * (ch + 90)
    out = Image.new("RGB", (W, H), (14, 13, 18))
    d = ImageDraw.Draw(out)
    d.text((20, 16), "Machine art (issue #70): pick A or B per block", fill=(235, 235, 240), font=font(28))
    for k, lab in enumerate(("Option A - DA crystal-slab look", "Option B - new Draconic Evolution style")):
        d.text((20 + k * (4 * cw + gap), 56), lab, fill=(200, 200, 215), font=font(20))
    y = 90
    for title, tiers, opts in rows:
        d.text((20, y), title, fill=(235, 235, 240), font=font(22))
        y += 34
        for k, ims in enumerate(opts):
            x0 = 20 + k * (4 * cw + gap)
            for i, im in enumerate(ims):
                out.paste(im, (x0 + i * cw + (cw - im.width) // 2, y + ch - im.height))
                d.text((x0 + i * cw + cw // 2 - 25, y + ch + 2), tiers[i], fill=ACCENT[tiers[i]], font=font(15))
        if True:
            vx = 20 + 4 * cw + gap // 2
            d.line((vx, y, vx, y + ch), fill=(60, 60, 75), width=2)
        y += ch + 56
    out = out.crop((0, 0, W, y))
    out.save(os.path.join(OUT, "overview.png"), optimize=True)


# ---------- shipped assets (Option A) ----------
import json
import sys

MODELS = os.path.join(ASSETS, "models", "block")
MOD = "draconicascension"


def overlay_only(im, x0, y0, x1, y1, keep=lambda c: True):
    """A copy of im with everything outside the rect (and pixels keep() rejects) transparent."""
    out = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            c = im.getpixel((x, y))
            if keep(c):
                out.putpixel((x, y), c)
    return out


def sword(t):
    """Grinder sword parts, one region each (GrinderRenderer maps every face of a part onto its region):
    blade u0-4 v0-12, guard u4-8 v0-4, grip u4-8 v4-10, pommel u8-12 v0-4."""
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(12):
        for x in range(4):
            im.putpixel((x, y), C((0xE4, 0xE8, 0xF0) if x == 1 else (0xB8, 0xBE, 0xC8) if x == 2 else (0x8A, 0x90, 0x9C)))
    rect(im, 4, 0, 7, 3, C(STRIPE[t]))
    hline(im, 4, 7, 0, C(ACCENT[t]))
    for y in range(4, 10):
        for x in range(4, 8):
            im.putpixel((x, y), C((0x3A, 0x2E, 0x2A) if (x + y) % 2 else (0x26, 0x20, 0x1E)))
    rect(im, 8, 0, 11, 3, C(ACCENT[t]))
    im.putpixel((9, 1), C(mix(ACCENT[t], (255, 255, 255), 0.6)))
    return im


def solid(im):
    """Emissive marks (alpha 254) back to plain opaque pixels; the models' light_emission makes them glow."""
    return Image.merge("RGBA", (*im.split()[:3], im.getchannel("A").point(lambda v: 255 if v else 0)))


def save(im, *path):
    f = os.path.join(TEX, *path)
    os.makedirs(os.path.dirname(f), exist_ok=True)
    solid(im).save(f)


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


SLAB_CULL = {"north", "south", "east", "west", "down"}


def model_json(els, textures, light=None):
    """els in the renderer's form; light: {element index: light_emission}."""
    out = []
    for i, e in enumerate(els):
        faces = {}
        for f, (k, uv) in e["faces"].items():
            face = {"texture": "#" + k}
            if uv:
                face["uv"] = uv
            if i == 0 and k in ("wside", "bottom") and f in SLAB_CULL:
                face["cullface"] = f
            faces[f] = face
        j = {"from": e["from_"], "to": e["to"], "faces": faces}
        if light and i in light:
            j["light_emission"] = light[i]
        out.append(j)
    return {"parent": "minecraft:block/block", "textures": dict(textures, particle=textures.get("side", textures.get("post"))),
            "elements": out}


def tex_ref(folder, t, keys, shared=()):
    m = {k: f"{MOD}:block/{folder}/{t}_{k}" for k in keys}
    m.update({k: f"{MOD}:block/{folder}/{k}" for k in shared})
    m.update(wside=f"{MOD}:block/field_crystal_side_{t}", wtop=f"{MOD}:block/field_crystal_top_{t}", bottom=f"{MOD}:block/crystal_bottom_{t}")
    return m


FACING_Y = {"north": 0, "south": 180, "west": 270, "east": 90}


def facing_states(folder, t):
    v = {}
    for f, y in FACING_Y.items():
        for on in (False, True):
            m = {"model": f"{MOD}:block/{folder}/{t}{'_on' if on else ''}"}
            if y:
                m["y"] = y
            v[f"active={str(on).lower()},facing={f}"] = m
    return {"variants": v}


def item(path, model):
    write_json(os.path.join(ASSETS, "items", path + ".json"), {"model": {"type": "minecraft:model", "model": model}})


def ship():
    for t in TIERS:
        # Compact Generator: slab, body, stack; when running, a lit fire plate a tenth of a pixel in front of the mouth.
        idle, on = gen_a(t, False), gen_a(t, True)
        for k in ("side", "front", "top", "cap"):
            save(idle[k], "generator", f"{t}_{k}.png")
        save(overlay_only(on["front"], 4, 7, 11, 11), "generator", f"{t}_fire.png")
        els, _ = model_gen_a(t, False)
        els[2]["faces"].pop("down")
        tx = tex_ref("generator", t, ("side", "front", "top", "cap", "fire"))
        write_json(os.path.join(MODELS, "generator", f"{t}.json"), model_json(els, {k: v for k, v in tx.items() if k != "fire"}))
        fire = el([4, 5, 0.9], [12, 9, 1], {"north": "fire"})
        write_json(os.path.join(MODELS, "generator", f"{t}_on.json"), model_json(els + [fire], tx, {len(els): 15}))
        write_json(os.path.join(ASSETS, "blockstates", f"{t}_compact_generator.json"), facing_states("generator", t))
        item(f"{t}_compact_generator", f"{MOD}:block/generator/{t}")

    for t in TIERS[1:]:
        # Mob Grinder: slab and body; when running, the eyes on a lit plate in front of the face.
        idle, on = grinder_a(t, False), grinder_a(t, True)
        for k in ("side", "front", "top"):
            save(idle[k], "grinder", f"{t}_{k}.png")
        save(overlay_only(on["front"], 2, 5, 13, 10, lambda c: c[3] == 254), "grinder", f"{t}_eyes.png")
        save(sword(t), "grinder", f"sword_{t}.png")
        els, _ = model_grinder_a(t, False)
        tx = tex_ref("grinder", t, ("side", "front", "top", "eyes"))
        write_json(os.path.join(MODELS, "grinder", f"{t}.json"), model_json(els, {k: v for k, v in tx.items() if k != "eyes"}))
        eyes = el([2, 5, 0.9], [14, 11, 1], {"north": "eyes"})
        write_json(os.path.join(MODELS, "grinder", f"{t}_on.json"), model_json(els + [eyes], tx, {len(els): 15}))
        write_json(os.path.join(ASSETS, "blockstates", f"{t}_mob_grinder.json"), facing_states("grinder", t))
        item(f"{t}_mob_grinder", f"{MOD}:block/grinder/{t}")

        # Celestial Manipulator: no running state, so the orb always shows lit. Since #72 the block and the item show
        # the slab only (<t>_base) and CelestialRenderer draws the crystal pendant; <t> is the classic ring-and-orb
        # model, used when the client config picks the classic look.
        cel = celestial_a(t, True)
        for k in ("post", "ring", "orb"):
            save(cel[k], "celestial", f"{t}_{k}.png")
        if t == "wyvern":
            save(cel["plain"], "celestial", "metal.png")
        els, _ = model_celestial_a(t, True)
        tx = tex_ref("celestial", t, ("post", "ring", "orb"), shared=("metal",))
        for e in els:
            e["faces"] = {f: ("metal" if k == "plain" else k, uv) for f, (k, uv) in e["faces"].items()}
        write_json(os.path.join(MODELS, "celestial", f"{t}.json"), model_json(els, tx, {len(els) - 1: 15}))
        base = model_json(els[:1], {k: tx[k] for k in ("wside", "wtop", "bottom")})
        base["textures"]["particle"] = tx["post"]
        write_json(os.path.join(MODELS, "celestial", f"{t}_base.json"), base)
        write_json(os.path.join(ASSETS, "blockstates", f"{t}_celestial_manipulator.json"), {"variants": {"": {"model": f"{MOD}:block/celestial/{t}_base"}}})
        base_ref = f"{MOD}:block/celestial/{t}_base"
        write_json(os.path.join(ASSETS, "items", f"{t}_celestial_manipulator.json"), {"model": {
            "type": "minecraft:condition", "property": f"{MOD}:celestial_classic_look",
            "on_true": {"type": "minecraft:model", "model": f"{MOD}:block/celestial/{t}"},
            "on_false": {"type": "minecraft:composite", "models": [
                {"type": "minecraft:model", "model": base_ref},
                {"type": "minecraft:special", "base": base_ref,
                 "model": {"type": f"{MOD}:celestial_pendant", "tier": TIERS.index(t)}}]}}})


# ------------------------------------------------------------------ HD (#78): Option A at scale s
def a_metal_hd(s, seed):
    import make_slab_assets as SL
    return SL.steel_hd(s, "machine-" + seed)


def stripe_hd(c, t, y, x0=2, x1=13, colour=None):
    import make_slab_assets as SL
    return SL.strip_hd(c, colour or STRIPE[t], row=y, x0=x0, x1=x1)


def a_side_hd(t, s):
    c = a_metal_hd(s, "side")
    stripe_hd(c, t, 3)
    for y in (6, 8, 10):  # vents: a dark slot with a lit lower lip and a soft shadow at the top
        c.rect(3, y, 12, y, HOLE)
        c.rect(3, y + 1, 12, y + 1, H.shade(RIM_L, 0.85))
        if s > 1:
            c.rect(3, y, 12, y - 0.5 + 0.5 / s, H.shade(HOLE, 0.5))
            c.rect(3, y + 1, 12, y + 1.5 - 0.5 / s, H.mix(RIM_L, (255, 255, 255), 0.25))
    return c


def a_top_hd(t, s, seed):
    c = a_metal_hd(s, seed)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        c.gem(x + 0.5, y + 0.5, 0.7, STRIPE[t])
    return c


def gen_a_hd(t, on, s):
    side = a_side_hd(t, s)
    front = a_metal_hd(s, "front")
    stripe_hd(front, t, 3)
    front.rect(3, 6, 12, 12, RIM_D)  # furnace mouth: recess, bevel, three grate bars
    front.rect(4, 7, 11, 12, HOLE)
    front.rect(3, 5, 12, 5, RIM_L)
    if s > 1:
        front.rect(3, 5, 12, 5.5 - 0.5 / s, H.mix(RIM_L, (255, 255, 255), 0.3))
    fire = H.Canvas(16, 16, s)  # the lit plate in front of the mouth (fire.png), also painted on the front when on
    hot, warm = (0xFF, 0xE0, 0x80), (0xFF, 0x80, 0x20)

    def flame(u, v, old):
        k = (v - 7) / 5
        n = H.hash01("fire" + t, int(u * s), int(v * s))
        tongue = 0.5 + 0.5 * math.sin(u * 2.3 + v * 0.9 + n * 1.5)
        col = H.mix(mix(hot, ACCENT[t], 0.25 + 0.5 * (1 - k)), mix(warm, ACCENT[t], 0.4), (1 - tongue) * 0.7)
        return H.shade(col, 0.85 + 0.3 * tongue * (1 - k))
    fire.fn(flame, 4, 7, 11, 11)
    for x in (5, 8, 10):  # the grate bars stay dark in front of the coals
        fire.rect(x, 7, x, 11, (0, 0, 0, 0))
    if on:
        front.paste(fire, 0, 0)
    for x in (5, 8, 10):  # grate bars, lit on the left edge
        front.rect(x, 7, x, 12, H.shade(RIM_L, 0.7))
        if s > 1:
            front.rect(x, 7, x - 0.5 + 0.5 / s, 12, H.shade(RIM_L, 1.0))
    front.rect(3, 13, 12, 13, H.shade(RIM_L, 0.8))
    top = a_top_hd(t, s, "top")
    top.disc(8, 8, 4.2, RIM_D)  # exhaust: a dark ring and a mesh
    top.ring(8, 8, 3.7, 4.2, H.shade(RIM_L, 0.7))
    top.shape(lambda u, v: (int(u * s) + int(v * s)) % (2 if s > 1 else 2) == 0, H.shade(RIM_L, 0.55), (4.8, 4.8, 11.2, 11.2))
    top.shape(lambda u, v: (u - 8) ** 2 + (v - 8) ** 2 <= 3.2 ** 2 and (int(u * s) + int(v * s)) % 2 == 1, HOLE,
              (4.8, 4.8, 11.2, 11.2))
    top.ring(8, 8, 3.2, 3.6, H.shade(RIM_D, 0.7))
    cap = a_metal_hd(s, "cap")
    cap.rect(0, 1, 15, 1, ACCENT[t] if on else STRIPE[t])  # the stack is 2 px tall: rows 0-1 show
    if s > 1:
        cap.rect(0, 1, 15, 1.5 - 0.5 / s, H.mix(ACCENT[t] if on else STRIPE[t], (255, 255, 255), 0.35))
    return dict(side=side, front=front, top=top, cap=cap)


def grinder_a_hd(t, on, s):
    side = a_side_hd(t, s)
    front = a_metal_hd(s, "gfront")
    stripe_hd(front, t, 3)
    eyes = H.Canvas(16, 16, s)
    for cx in (5, 11):
        front.disc(cx, 8, 2.6, H.shade(RIM_D, 0.8))
        front.ring(cx, 8, 2.2, 2.6, H.shade(RIM_L, 0.75))
        front.disc(cx, 8, 1.6, HOLE)
        eyes.disc(cx, 8, 1.6, H.shade(ACCENT[t], 0.8))  # the lit eye (eyes.png): iris, hot pupil, glint
        eyes.disc(cx, 8, 1.15, ACCENT[t])
        eyes.disc(cx, 8, 0.7, mix(ACCENT[t], (255, 230, 200), 0.6))
        eyes.disc(cx - 0.45, 7.55, 0.3, (255, 255, 255, 230))
    if on:
        front.paste(eyes, 0, 0)
    front.rect(4, 11, 11, 13, HOLE)  # jaw grille
    for x in range(4, 12, 2):
        front.rect(x, 11, x, 13, H.shade(RIM_L, 0.8))
        if s > 1:
            front.rect(x, 11, x, 11.5 - 0.5 / s, H.mix(RIM_L, (255, 255, 255), 0.2))
    top = a_top_hd(t, s, "gtop")
    top.rect(3, 3, 12, 12, RIM_D)
    top.rect(4, 4, 11, 11, HOLE)
    top.bevel(3, 3, 12, 12, H.shade(RIM_D, 0.6), H.shade(RIM_L, 0.9))
    for a in (45, 135):  # fan blades, a static four-arm cross; the renderer's fan spins over it
        r = math.radians(a)
        dx, dy = 3.8 * math.cos(r), 3.8 * math.sin(r)
        top.line(8 - dx, 8 - dy, 8 + dx, 8 + dy, 0.9, H.shade(RIM_L, 0.7))
    top.disc(8, 8, 1.3, H.shade(ACCENT[t], 0.6))
    top.disc(8, 8, 1.0, ACCENT[t])
    top.disc(7.7, 7.7, 0.35, H.mix(ACCENT[t], (255, 255, 255), 0.5))
    # eyes.png is a cut-out overlay on the block model at 16x: keep its alpha 0 / 255 so the render layer stays the same
    eyes.px = [p[:3] + ((255 if p[3] >= 128 else 0),) for p in eyes.px]
    return dict(side=side, front=front, top=top, eyes=eyes)


def celestial_a_hd(t, s):
    post = a_metal_hd(s, "post")
    post.rect(7, 0, 7, 15, STRIPE[t])
    if s > 1:
        post.rect(7, 0, 7.5 - 0.5 / s, 15, H.mix(STRIPE[t], (255, 255, 255), 0.35))
    ring = a_metal_hd(s, "ring")
    ring.rect(0, 1, 15, 1, STRIPE[t])  # the ring is 2 px tall: rows 0-1 show
    if s > 1:
        ring.rect(0, 1, 15, 1.5 - 0.5 / s, H.mix(STRIPE[t], (255, 255, 255), 0.35))
    import make_slab_assets as SL
    plain = H.Canvas(16, 16, s)
    plain.metal(SL.STEEL, "machine-plain", amp=0.06, streak=0.04)  # a_metal without the rim (the 16x plain has none)
    orb = H.Canvas(16, 16, s)

    def glow(u, v, old):
        k = max(0.0, 1 - math.hypot(u - 5, v - 5) / 14)
        swirl = 0.04 * math.sin(u * 1.7 + v * 1.1)  # faint plasma swirl
        return mix(ACCENT[t], (255, 255, 255), min(1.0, k * 0.8 + swirl))
    orb.fn(glow)
    return dict(post=post, ring=ring, orb=orb, plain=plain)


def sword_hd(t, s):
    """sword() at scale s: same regions (blade u0-4 v0-12, guard u4-8 v0-4, grip u4-8 v4-10, pommel u8-12 v0-4)."""
    c = H.Canvas(16, 16, s)
    c.fn(lambda u, v, old: H.mix((0x8A, 0x90, 0x9C), (0xE4, 0xE8, 0xF0), max(0.0, 1 - abs(u - 1.6) / 1.6))
         if u < 3 else (0x8A, 0x90, 0x9C), 0, 0, 3, 11)  # blade: a polished ridge fading to the edges
    c.rect(4, 0, 7, 3, STRIPE[t])
    c.rect(4, 0, 7, 0, ACCENT[t])
    c.bevel(4, 0, 7, 3, H.mix(STRIPE[t], (255, 255, 255), 0.3), H.shade(STRIPE[t], 0.6))
    c.fn(lambda u, v, old: (0x3A, 0x2E, 0x2A) if int(u * 2 + v * 2) % 3 else (0x26, 0x20, 0x1E), 4, 4, 7, 9)  # wrap
    c.rect(8, 0, 11, 3, ACCENT[t])
    c.bevel(8, 0, 11, 3, H.mix(ACCENT[t], (255, 255, 255), 0.3), H.shade(ACCENT[t], 0.6))
    c.gem(9.5, 1.5, 0.8, mix(ACCENT[t], (255, 255, 255), 0.6), glow=False)
    return c


def hd(scale):
    """The shipped machine textures at scale (2 = 32x) into the HD pack source (#78)."""
    for t in TIERS:
        g = gen_a_hd(t, False, scale)
        for k in ("side", "front", "top", "cap"):
            g[k].save(H.tex_dir(scale, "block", "generator", f"{t}_{k}.png"))
        lit = gen_a_hd(t, True, scale)["front"]  # fire.png: the lit mouth with its grate bars, as the 16x overlay
        fire = H.Canvas(16, 16, scale)
        for Y in range(*fire.span(7, 11)):
            for X in range(*fire.span(4, 11)):
                fire.put(X, Y, lit.get(X, Y))
        fire.save(H.tex_dir(scale, "block", "generator", f"{t}_fire.png"))
    for t in TIERS[1:]:
        g = grinder_a_hd(t, False, scale)
        for k in ("side", "front", "top", "eyes"):
            g[k].save(H.tex_dir(scale, "block", "grinder", f"{t}_{k}.png"))
        sword_hd(t, scale).save(H.tex_dir(scale, "block", "grinder", f"sword_{t}.png"))
        cel = celestial_a_hd(t, scale)
        for k in ("post", "ring", "orb"):
            cel[k].save(H.tex_dir(scale, "block", "celestial", f"{t}_{k}.png"))
        if t == "wyvern":
            cel["plain"].save(H.tex_dir(scale, "block", "celestial", "metal.png"))


if __name__ == "__main__" and H.scale_arg() > 1:
    hd(H.scale_arg())
elif __name__ == "__main__":
    ship()
    print("wrote assets")
    if "--mockups" in sys.argv:
        for b in BLOCKS:
            sheet(*b)
            print("wrote", b[0])
        overview()
        print("wrote overview")
