"""Crystal light redesign (issue #67, round 2): five designs, drawn from real block models.

Usage: python -I tools/make_deco_lights_v2.py
Writes docs/mockups/deco-lights-v2.html and docs/mockups/deco-v2/*.png.

The owner found the first crystal light rough in game although its mockup looked fine: the mockup was drawn freehand, the
game drew the model. Here every picture is rendered from Minecraft model elements (from/to, element rotation, explicit
UVs on 16x16 textures, blockstate x/y rotation, vanilla face shading, block light levels), the same data the block's
model JSON will hold once the owner picks one. All art is our own.
"""
import math
import os
import sys

try:
    import numpy as np
except ImportError:  # only the mockup renders need numpy; textures() and the model shapes do not (#78)
    np = None
from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import make_deco_mockups as M  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
DOCS = os.path.join(HERE, "..", "docs", "mockups")
OUT = os.path.join(DOCS, "deco-v2")
TEXDIR = os.path.join(HERE, "..", "src", "main", "resources", "assets", "draconicascension", "textures", "block", "deco")
TIERS = list(M.TIERS)
BG = (22, 20, 30)


# ------------------------------------------------------------------ textures (16x16, 1 texel = 1 model unit)
def rgba(c, k=1.0):
    return tuple(max(0, min(255, round(v * k))) for v in c[:3]) + (255,)


# a band per face width, so each face of a crystal reads as one facet: light left edge, body, dark right edge
BANDS = {1: (0, "m"), 2: (1, "ld"), 3: (3, "lmd"), 4: (6, "lmmd"), 5: (10, "llmmd")}


def crystal_side(t, lit):
    a = M.TIERS[t]
    if lit:
        tone = {"l": M.mix(a, M.WHITE, 0.45), "m": M.mix(a, M.WHITE, 0.1), "d": M.mix(a, (0, 0, 0), 0.25)}
    else:
        dark = M.mix(a, (30, 28, 40), 0.7)
        tone = {"l": M.mix(dark, M.WHITE, 0.15), "m": dark, "d": M.mix(dark, (0, 0, 0), 0.35)}
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        k = 1.0 - 0.28 * max(0, y - 1) / 14  # rows are heights: 16 - y; brighter towards the top
        for start, cols in BANDS.values():
            for j, c in enumerate(cols):
                im.putpixel((start + j, y), rgba(tone[c], k))
        im.putpixel((15, y), rgba(tone["l"]))
    return im


def crystal_top(t, lit):
    """Top faces: a faceted star (diagonals light, quarters mid), positional UVs."""
    a = M.TIERS[t]
    base = M.mix(a, M.WHITE, 0.25) if lit else M.mix(a, (30, 28, 40), 0.65)
    hi = M.mix(base, M.WHITE, 0.4 if lit else 0.15)
    lo = M.mix(base, (0, 0, 0), 0.2)
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            c = hi if abs(abs(dx) - abs(dy)) < 1 else (base if (dx < 0) == (dy < 0) else lo)
            im.putpixel((x, y), rgba(c))
    return im


def metal(seed="m"):
    im = M.noise(M.STEEL, seed)
    out = Image.new("RGBA", (16, 16))
    out.putdata([rgba(M.mix(p[:3], (30, 28, 40), 0.45)) for p in im.get_flattened_data()])
    return out


def graphite():
    return Image.open(os.path.join(TEXDIR, "graphite.png")).convert("RGBA")


def accent(t, lit):
    """Tier-coloured trim: a lighter top row, darker bottom row."""
    a = M.TIERS[t] if lit else M.mix(M.TIERS[t], (30, 28, 40), 0.7)
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), rgba(a, 1.15 if y % 4 == 0 else (0.75 if y % 4 == 3 else 1.0)))
    return im


def plinth_tex(t, lit):
    """Graphite with a tier line two texels under the top of a 4-high plinth side (rows 12-15 are y 0-4)."""
    im = graphite().copy()
    a = M.TIERS[t] if lit else M.mix(M.TIERS[t], (30, 28, 40), 0.7)
    for x in range(16):
        im.putpixel((x, 13), rgba(a))
    return im


def textures(t, lit):
    return {"crystal": crystal_side(t, lit), "crystal_top": crystal_top(t, lit), "metal": metal(),
            "graphite": graphite(), "accent": accent(t, lit), "plinth": plinth_tex(t, lit)}


# ------------------------------------------------------------------ model elements (the model JSON's own terms)
FACES = ("down", "up", "north", "south", "west", "east")


def uv_of(f, frm, to):
    x1, y1, z1 = frm
    x2, y2, z2 = to
    uv = {"up": (x1, z1, x2, z2), "down": (x1, 16 - z2, x2, 16 - z1), "north": (16 - x2, 16 - y2, 16 - x1, 16 - y1),
          "south": (x1, 16 - y2, x2, 16 - y1), "west": (z1, 16 - y2, z2, 16 - y1), "east": (16 - z2, 16 - y2, 16 - z1, 16 - y1)}[f]
    return [min(16, max(0, v)) for v in uv]


def box(frm, to, tex, emit=False, rot=None, top=None):
    """An element; `rot` = (axis, angle, origin). Crystal sides use the band for their width (UV rows = real height)."""
    e = {"from": list(frm), "to": list(to), "faces": {}}
    for f in FACES:
        if tex == "crystal" and f not in ("up", "down"):
            w = max(1, round(to[0] - frm[0] if f in ("north", "south") else to[2] - frm[2]))
            v1, v2 = 16 - to[1], 16 - frm[1]
            # wider than any band: the 5-wide band, stretched (a little coarser); a flat lens: the light column
            uv = [BANDS[w][0], v1, BANDS[w][0] + w, v2] if w in BANDS else ([10, v1, 15, v2] if w <= 7 else [15, v1, 16, v2])
            e["faces"][f] = {"uv": uv, "texture": "#crystal"}
        elif tex == "crystal":
            e["faces"][f] = {"uv": uv_of(f, frm, to), "texture": "#crystal_top"}
        else:
            e["faces"][f] = {"uv": uv_of(f, frm, to), "texture": "#" + (top if top and f in ("up", "down") else tex)}
    if rot:
        e["rotation"] = {"axis": rot[0], "angle": rot[1], "origin": list(rot[2])}
    if emit:
        e["light_emission"] = 15
    return e


def crystal(cx, cz, y0, parts, turn=45, emit=True):
    """A crystal standing at (cx, cz): stacked (width, height) boxes, turned on Y so its corners face out (facets)."""
    out, y = [], y0
    for w, h in parts:
        out.append(box((cx - w / 2, y, cz - w / 2), (cx + w / 2, y + h, cz + w / 2), "crystal", emit,
                       ("y", turn, (cx, 8, cz)) if turn else None))
        y += h
    return out


def design_a():
    """A: Socket Spire. One tall faceted crystal held by four prongs in a round socket."""
    els = [box((4, 0, 4), (12, 2, 12), "metal"), box((5, 2, 5), (11, 3, 11), "accent", top="metal")]
    for x, z in ((5, 5), (10, 5), (5, 10), (10, 10)):
        els.append(box((x, 3, z), (x + 1, 6, z + 1), "metal"))
    els += crystal(8, 8, 3, [(4, 8), (3, 2), (2, 2), (1, 1)])
    return els


def design_b():
    """B: Caged Crystal. A crystal inside a four-post metal frame with a cap and a tier band."""
    els = [box((4, 0, 4), (12, 1, 12), "metal"), box((5, 1, 5), (11, 2, 11), "accent", top="metal"),
           box((4, 11, 4), (12, 12, 12), "metal"), box((6, 12, 6), (10, 13, 10), "accent", top="metal")]
    for x, z in ((4, 4), (11, 4), (4, 11), (11, 11)):
        els.append(box((x, 1, z), (x + 1, 11, z + 1), "metal"))
    els += crystal(8, 8, 2, [(3, 1), (5, 5), (3, 2), (1, 1)])
    return els


def design_c():
    """C: Flush Lens. A low square sconce: metal frame, a faceted crystal lens. Flat on walls, a floor light."""
    els = [box((3, 0, 3), (13, 1, 13), "metal"), box((3, 1, 3), (13, 2, 4), "metal"), box((3, 1, 12), (13, 2, 13), "metal"),
           box((3, 1, 4), (4, 2, 12), "metal"), box((12, 1, 4), (13, 2, 12), "metal")]
    els.append(box((4, 1, 4), (12, 3, 12), "crystal", True))
    els += crystal(8, 8, 3, [(4, 1)], turn=45)
    for x, z in ((3, 3), (12, 3), (3, 12), (12, 12)):
        els.append(box((x, 2, z), (x + 1, 3, z + 1), "accent"))
    return els


def design_d():
    """D: Floating Crystal. A double-pointed crystal hovering over a graphite plinth with a tier line."""
    els = [box((5, 0, 5), (11, 4, 11), "plinth", top="graphite"), box((4, 4, 4), (12, 5, 12), "metal"),
           box((6, 5, 6), (10, 6, 10), "accent", top="metal")]
    els += crystal(8, 8, 7, [(1, 1), (2, 1), (4, 4), (2, 2), (1, 1)])
    return els


def design_e():
    """E: Shard Ring. A centre crystal and four shards leaning out from a round base, small studs between them."""
    els = [box((3, 0, 3), (13, 1, 13), "metal"), box((5, 1, 5), (11, 2, 11), "accent", top="metal")]
    els += crystal(8, 8, 2, [(3, 6), (2, 2), (1, 1)])
    for (x1, z1, x2, z2, axis, ang, o) in ((10, 7, 12, 9, "z", -22.5, (11, 1, 8)), (4, 7, 6, 9, "z", 22.5, (5, 1, 8)),
                                          (7, 4, 9, 6, "x", -22.5, (8, 1, 5)), (7, 10, 9, 12, "x", 22.5, (8, 1, 11))):
        els.append(box((x1, 1, z1), (x2, 6, z2), "crystal", True, (axis, ang, o)))
        cx, cz = (x1 + x2) / 2, (z1 + z2) / 2
        els.append(box((cx - 0.5, 6, cz - 0.5), (cx + 0.5, 7, cz + 0.5), "crystal", True, (axis, ang, o)))
    for x, z in ((4, 4), (11, 4), (4, 11), (11, 11)):
        els.append(box((x, 1, z), (x + 1, 2, z + 1), "accent"))
    return els


def io_mount():
    """The IO mount (our own take on an energy-IO style holder): a round plate, a tier ring and four arms leaning in
    towards a crystal that floats over the middle."""
    els = [box((4, 0, 4), (12, 1, 12), "metal"), box((5, 1, 5), (11, 2, 11), "accent", top="metal"),
           box((6, 2, 6), (10, 3, 10), "metal")]
    for (x1, z1, x2, z2, axis, ang, o) in ((11, 7.5, 12, 8.5, "z", 22.5, (11.5, 1, 8)), (4, 7.5, 5, 8.5, "z", -22.5, (4.5, 1, 8)),
                                          (7.5, 4, 8.5, 5, "x", 22.5, (8, 1, 4.5)), (7.5, 11, 8.5, 12, "x", -22.5, (8, 1, 11.5))):
        els.append(box((x1, 1, z1), (x2, 6, z2), "metal", rot=(axis, ang, o)))
    return els


def octagon(cx, cz, y0, parts):
    """Stacked layers with an eight-sided cross-section: each layer is a box plus the same box turned 45 degrees."""
    out, y = [], y0
    for w, h in parts:
        frm, to = (cx - w / 2, y, cz - w / 2), (cx + w / 2, y + h, cz + w / 2)
        out += [box(frm, to, "crystal", True), box(frm, to, "crystal", True, ("y", 45, (cx, 8, cz)))]
        y += h
    return out


def design_f():
    """F: IO mount with a double-pointed eight-sided crystal."""
    return io_mount() + octagon(8, 8, 5, [(1, 1), (2, 1), (3, 1), (4, 2), (3, 1), (2, 1), (1, 1)])


def design_g():
    """G: IO mount with a tall eight-sided prism and a pointed top."""
    return io_mount() + octagon(8, 8, 5, [(2, 1), (3, 6), (2, 1), (1, 1)])


def design_h():
    """H: IO mount with three small crystals in a tight cluster, the middle one tallest."""
    return io_mount() + crystal(8, 8, 5, [(3, 5), (2, 2), (1, 1)]) + crystal(6.5, 9, 5, [(2, 3), (1, 1)], turn=22.5)         + crystal(9.5, 7, 5, [(2, 4), (1, 1)], turn=22.5)


DESIGNS = [
    ("A", "Socket Spire", design_a, "One tall faceted crystal held by four prongs in a round socket. Simple and readable at any distance."),
    ("B", "Caged Crystal", design_b, "A crystal inside a four-post metal frame with a tier-coloured cap. Reads as a lantern, sturdier look."),
    ("C", "Flush Lens", design_c, "A low square sconce with a faceted crystal lens. Sits flat on walls and ceilings, a floor light on the ground."),
    ("D", "Floating Crystal", design_d, "A double-pointed crystal hovering over a graphite plinth with a glowing tier line."),
    ("E", "Shard Ring", design_e, "A centre crystal with four shards leaning outward from a round base. The most decorative of the five."),
    ("F", "IO Mount: Octahedron", design_f, "Energy-IO style: a round mount with four arms leaning in, holding a floating crystal. This one: a double-pointed eight-sided gem."),
    ("G", "IO Mount: Prism", design_g, "The same IO mount with a tall eight-sided prism and a pointed top."),
    ("H", "IO Mount: Cluster", design_h, "The same IO mount with three small floating crystals, the middle one tallest."),
]


# ------------------------------------------------------------------ renderer: model elements -> pixels
SHADE = lambda n: min(1.0, n[0] ** 2 * 0.6 + n[1] ** 2 * (1.0 if n[1] > 0 else 0.5) + n[2] ** 2 * 0.8)  # vanilla diffuse


def _rot(p, axis, deg, o):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    x, y, z = p[0] - o[0], p[1] - o[1], p[2] - o[2]
    if axis == "x":
        y, z = y * c - z * s, y * s + z * c
    elif axis == "y":
        x, z = x * c + z * s, -x * s + z * c
    else:
        x, y = x * c - y * s, x * s + y * c
    return (x + o[0], y + o[1], z + o[2])


def _state(p, rx, ry):
    """Blockstate rotation about the block centre: x=90 turns up to north, then y=90 turns north to east."""
    x, y, z = p[0] - 8, p[1] - 8, p[2] - 8
    for _ in range(rx // 90):
        y, z = z, -y
    for _ in range(ry // 90):
        x, z = -z, x
    return (x + 8, y + 8, z + 8)


# corners of each face as (origin = uv (u1,v1), +u corner, +v corner), from the box's min/max
FACE_CORNERS = {
    "up": lambda a, b: ((a[0], b[1], a[2]), (b[0], b[1], a[2]), (a[0], b[1], b[2])),
    "down": lambda a, b: ((a[0], a[1], b[2]), (b[0], a[1], b[2]), (a[0], a[1], a[2])),
    "north": lambda a, b: ((b[0], b[1], a[2]), (a[0], b[1], a[2]), (b[0], a[1], a[2])),
    "south": lambda a, b: ((a[0], b[1], b[2]), (b[0], b[1], b[2]), (a[0], a[1], b[2])),
    "west": lambda a, b: ((a[0], b[1], a[2]), (a[0], b[1], b[2]), (a[0], a[1], a[2])),
    "east": lambda a, b: ((b[0], b[1], b[2]), (b[0], b[1], a[2]), (b[0], a[1], b[2])),
}


NORMAL = {"up": (0, 1, 0), "down": (0, -1, 0), "north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0)}


class Canvas:
    def __init__(self, w, h, scale, ox, oy):
        self.w, self.h, self.s, self.ox, self.oy = w, h, scale, ox, oy
        self.rgb = np.zeros((h, w, 3), np.float32)
        self.rgb[:] = BG
        self.depth = np.full((h, w), -1e9, np.float32)

    def project(self, P):
        x, y, z = P[..., 0], P[..., 1], P[..., 2]
        sx = (x - z) * 0.866 * self.s + self.ox
        sy = (x + z) * 0.5 * self.s - y * self.s + self.oy
        return sx, sy, x + y + z

    def face(self, c0, cu, cv, n, uv, tex, light):
        """Fill one textured quad: c0 at uv (u1, v1), cu at (u2, v1), cv at (u1, v2); n its outward normal.
        light: brightness, or a function of the sample positions."""
        c0, cu, cv, n = map(np.array, (c0, cu, cv, n))
        n = n / np.linalg.norm(n)
        if n @ np.array([1, 1, 1]) <= 0:
            return
        shade = SHADE(n)
        lu, lv = np.linalg.norm(cu - c0), np.linalg.norm(cv - c0)
        nu, nv = max(2, int(lu * self.s * 2.2)), max(2, int(lv * self.s * 2.2))
        su, sv = np.meshgrid((np.arange(nu) + 0.5) / nu, (np.arange(nv) + 0.5) / nv)
        P = c0 + su[..., None] * (cu - c0) + sv[..., None] * (cv - c0)
        u = uv[0] + su * (uv[2] - uv[0])
        v = uv[1] + sv * (uv[3] - uv[1])
        tx = np.clip(np.floor(u).astype(int), 0, 15)
        ty = np.clip(np.floor(v).astype(int), 0, 15)
        tex_a = np.asarray(tex, np.float32)
        col = tex_a[ty, tx]
        keep = col[..., 3] > 0
        b = light(P + n * 0.02) if callable(light) else np.full(P.shape[:2], light, np.float32)
        rgb = col[..., :3] * (shade * b)[..., None]
        sx, sy, d = self.project(P)
        px, py = np.floor(sx).astype(int), np.floor(sy).astype(int)
        ok = keep & (px >= 0) & (px < self.w) & (py >= 0) & (py < self.h)
        px, py, d, rgb = px[ok], py[ok], d[ok] + 0.0, rgb[ok]
        order = np.argsort(-d)
        idx = py[order] * self.w + px[order]
        _, first = np.unique(idx, return_index=True)
        sel = order[first]
        flat_d = self.depth.reshape(-1)
        flat_c = self.rgb.reshape(-1, 3)
        pid = py[sel] * self.w + px[sel]
        nearer = d[sel] > flat_d[pid]
        flat_d[pid[nearer]] = d[sel][nearer]
        flat_c[pid[nearer]] = rgb[sel][nearer]

    def model(self, els, texs, at=(0, 0, 0), rx=0, ry=0, light=1.0, lit=True):
        """Draw model elements in the block at `at` (block coords), with blockstate rotation rx/ry."""
        for e in els:
            a, b = e["from"], e["to"]
            emissive = lit and e.get("light_emission", 0) > 0
            for f, fd in e["faces"].items():
                pts = list(FACE_CORNERS[f](a, b))
                nv = NORMAL[f]
                pts += [(pts[0][0] + nv[0], pts[0][1] + nv[1], pts[0][2] + nv[2])]  # a point off the face, for the normal
                if "rotation" in e:
                    r = e["rotation"]
                    pts = [_rot(p, r["axis"], r["angle"], r["origin"]) for p in pts]
                pts = [_state(p, rx, ry) for p in pts]
                pts = [((p[0] + at[0] * 16) / 16, (p[1] + at[1] * 16) / 16, (p[2] + at[2] * 16) / 16) for p in pts]
                n = tuple(pts[3][i] - pts[0][i] for i in range(3))
                self.face(pts[0], pts[1], pts[2], n, fd["uv"], texs[fd["texture"][1:]], 1.0 if emissive else light)

    def cube(self, tex, at, light=1.0, faces=("up", "north", "south", "west", "east")):
        els = [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": {f: {"uv": [0, 0, 16, 16], "texture": "#t"} for f in faces}}]
        self.model(els, {"t": tex}, at, light=light)

    def image(self):
        return Image.fromarray(np.clip(self.rgb, 0, 255).astype(np.uint8))


def block_light(lights, ambient=0):
    """Vanilla block light: level = max(source - Manhattan distance), brightness from the default light curve."""
    def f(P):
        bx, by, bz = np.floor(P[..., 0] - 1e-4), np.floor(P[..., 1] - 1e-4), np.floor(P[..., 2] - 1e-4)
        lvl = np.full(P.shape[:2], float(ambient))
        for (lx, ly, lz, L) in lights:
            dist = np.abs(bx - lx) + np.abs(by - ly) + np.abs(bz - lz)
            lvl = np.maximum(lvl, L - dist)
        x = np.clip(lvl, 0, 15) / 15
        curve = x / (4 - 3 * x)  # the vanilla light curve, blended for brightness 50% as in the game's options
        curve = 0.5 * curve + 0.5 * (1 - (1 - x) ** 4)
        return 0.08 + 0.92 * curve
    return f


# ------------------------------------------------------------------ pictures
CW, CH = 230, 250


def single(els, t, lit, wall=False, scale=7):
    if wall:
        scale = 6
    c = Canvas(CW, CH, scale * 16, 115 if not wall else 125, 125 if not wall else 95)
    texs = textures(t, lit)
    if wall:
        c.cube(Image.open(os.path.join(TEXDIR, f"polished_{t}.png")).convert("RGBA"), (-1, 0, 0), light=0.8)
        c.model(els, texs, (0, 0, 0), rx=90, ry=90, light=0.9, lit=lit)
    else:
        floor = {"from": [0, -2, 0], "to": [16, 0, 16], "faces": {f: {"uv": [0, 0, 16, 2 if f != "up" else 16], "texture": "#t"} for f in ("up", "south", "east")}}
        c.model([floor], {"t": Image.open(os.path.join(TEXDIR, f"polished_{t}.png")).convert("RGBA")}, light=0.8)
        c.model(els, texs, light=0.9, lit=lit)
    return c.image()


def plain_stone(bricks):
    """A light grey stone (our own), so the light the crystals give shows on it; brick courses for the walls."""
    im = Image.new("RGBA", (16, 16))
    n = M.noise(M.GROUND, "scene" + str(bricks))
    for y in range(16):
        for x in range(16):
            c = M.mix(n.getpixel((x, y))[:3], (150, 150, 158), 0.55)
            edge = (y % 4 == 3 or (x + (4 if (y // 4) % 2 else 0)) % 8 == 7) if bricks else (x == 15 or y == 15)
            im.putpixel((x, y), rgba(c, 0.7 if edge else 1.0))
    return im


def scene(els):
    """A small room: polished stone floor, brick walls on the north and west, the four tiers on the floor, two on walls."""
    W, H, S = 900, 600, 64
    c = Canvas(W, H, S, 450, 170)
    lights = [(1, 0, 1, 14), (4, 0, 1, 14), (1, 0, 4, 14), (4, 0, 4, 14), (0, 1, 2, 14), (2, 1, 0, 14)]
    L = block_light(lights)
    floor, brick = plain_stone(False), plain_stone(True)
    for x in range(-1, 7):
        for z in range(-1, 7):
            c.cube(floor, (x, -1, z), light=L, faces=("up",))
    for i in range(-1, 7):
        for y in range(0, 3):
            c.cube(brick, (i, y, -1), light=L, faces=("south",))
            c.cube(brick, (-1, y, i), light=L, faces=("east",))
    for (x, z), t in zip(((1, 1), (4, 1), (1, 4), (4, 4)), TIERS):
        c.model(els, textures(t, True), (x, 0, z), light=L)
    # on the west wall (pointing east) and on the north wall (pointing south)
    c.model(els, textures("drake", True), (0, 1, 2), rx=90, ry=90, light=L)
    c.model(els, textures("chaotic", True), (2, 1, 0), rx=90, ry=180, light=L)
    return c.image()


def label(img, text, size=14):
    d = ImageDraw.Draw(img)
    try:
        font = ImageFont.truetype("arial.ttf", size)
    except OSError:
        font = ImageFont.load_default()
    d.text((8, 6), text, fill=(200, 196, 214), font=font)
    return img


def sheet(key, name, make):
    els = make()
    rows = []
    for lit, wall, text in ((True, False, "Lit (no signal)"), (False, False, "Off (redstone signal)"), (True, True, "On a wall")):
        row = Image.new("RGB", (4 * CW, CH), BG)
        for i, t in enumerate(TIERS):
            row.paste(single(els, t, lit, wall), (i * CW, 0))
        rows.append(label(row, text))
    img = Image.new("RGB", (4 * CW, 3 * CH), BG)
    for i, r in enumerate(rows):
        img.paste(r, (0, i * CH))
    img.save(os.path.join(OUT, f"light-{key}-tiers.png"))
    scene(els).save(os.path.join(OUT, f"light-{key}-scene.png"))
    big = Image.new("RGB", (400, 400), BG)
    cv = Canvas(400, 400, 230, 200, 150)
    cv.model(els, textures("chaotic", True), light=0.9)
    big = cv.image()
    big.save(os.path.join(OUT, f"light-{key}-close.png"))


HTML = """<!DOCTYPE html>
<html lang="en"><head><meta charset="utf-8"><title>Crystal light: new designs</title>
<style>
body{{background:#16141e;color:#d8d4e6;font:15px/1.5 system-ui,sans-serif;margin:0;padding:24px 32px}}
h1{{font-size:24px;margin:0 0 4px}} h2{{font-size:20px;margin:36px 0 4px}} p{{max-width:820px;color:#aaa4bd}}
.row{{display:flex;gap:16px;flex-wrap:wrap;align-items:flex-start}} img{{image-rendering:pixelated;border:1px solid #2c2838;border-radius:6px}}
.note{{background:#201d2b;border-left:3px solid #e93851;padding:10px 14px;max-width:820px}}
</style></head><body>
<h1>Crystal light: 5 new designs, plus an IO mount with 3 crystals</h1>
<p>Pick one. A to E are five different lights; F, G and H share one mount in the style of an energy IO crystal, with three different crystals on it. Every picture is drawn from the block model itself (the elements, their rotations and 16&times;16 textures the
game will load), with Minecraft's face shading and block light levels, so what you see here is what the game draws.
Tiers left to right: Drake, Wyvern, Draconic, Chaotic. Off = what the plain light looks like with a redstone signal (and
the inverted light without one).</p>
<p class="note">The scene: four floor lights (one per tier), one on the west wall and one on the north wall, in a dark room.
The floor and walls are lit by block light from the lights (level 14, minus one per block).</p>
{sections}
</body></html>
"""


def main():
    os.makedirs(OUT, exist_ok=True)
    sections = []
    for key, name, make, blurb in DESIGNS:
        sheet(key, name, make)
        sections.append(f"""<h2>{key}: {name}</h2><p>{blurb}</p>
<div class="row"><img src="deco-v2/light-{key}-close.png" width="400" alt="{name}, close up">
<img src="deco-v2/light-{key}-tiers.png" width="920" alt="{name}, all tiers"></div>
<div class="row" style="margin-top:12px"><img src="deco-v2/light-{key}-scene.png" width="900" alt="{name}, in a room"></div>""")
    with open(os.path.join(DOCS, "deco-lights-v2.html"), "w", encoding="utf-8", newline="\n") as f:
        f.write(HTML.format(sections="\n".join(sections)))
    print("wrote", len(DESIGNS), "designs")


if __name__ == "__main__":
    main()
