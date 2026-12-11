"""Dragon Busts and Dragon Heads (#372): their textures, at any scale, and their model elements.

Used by tools/make_deco_blocks.py (the 16x textures, models, blockstates and data) and by tools/deco_hd.py (the same
textures at 32x and 64x for the HD packs). Standalone: python -I tools/make_deco_statues.py [--scale N] writes only these
textures (16x into the mod, N > 1 into the HD pack source); --preview also draws docs/mockups/dragon-statues/*.png.

All DA's own art and DA's own dragon: a carved graphite statue in the deco look (the building set's grain and tier
colours), drawn and built by this script. Nothing is copied or traced from Draconic Evolution's dragon or the vanilla
Ender Dragon (models or textures); no pixels are read from any other mod or pack.

The dragon (snout towards north, -z, like every DA block model that faces somewhere): a boxy skull, a long snout with
nostrils and two fangs, a lower jaw, brow ridges, glowing tier eyes, a crest of fins along the top and horns that sweep
back and curl up in segments. The tiers grow: Drake two short horns; Wyvern longer three-part horns; Draconic longer
still, cheek spikes and glowing horn tips; Chaotic the longest, a second lower pair, cheek spikes and glowing tips.

Bust: the head on a neck over a two-step plinth (Polished Stone sides, the capital's framed top).
Head: the same head on a short neck stub, mounted on a shield-shaped plaque on the south side (the wall behind it);
its horns sweep up the plaque.

Textures (per tier):
  dragon_scales_<t>  graphite scales in offset rows, each rim catching a little tier colour; tiles
  dragon_horn_<t>    horn: dark at the root side, ridged with tier-coloured diagonal bands
  dragon_eye_<t>     a glowing tier eye with a dark slit (shown whole on a small emissive face)
  dragon_snout_<t>   the snout's front: scales, two nostrils with a tier glow inside, a row of teeth along the bottom
and one shared: dragon_tooth (ivory fangs).
"""
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import hdkit as H  # noqa: E402
import deco_hd as D  # noqa: E402

TIERS = D.TIERS
GRAPH, GBASE, EDGE, WHITE = D.GRAPH, D.GBASE, D.EDGE, D.WHITE
C = D.C
IVORY = (226, 218, 196)
KINDS = ("bust", "head")  # Deco ids <t>_dragon_bust, <t>_dragon_head


# ---------------------------------------------------------------- textures
def scales(t, s):
    """Scales in offset rows (4 wide, 3 high, every other row shifted 2): each scale a rounded plate, lit at its top,
    its lower rim a thin tier line. Period 16 in both directions so the texture tiles."""
    a = TIERS[t]
    c = D.grain(H.Canvas(16, 16, s), GRAPH, "drg" + t)

    def f(u, v, old):
        r = int(v // 4)
        ox = 2 if r % 2 else 0
        cx = ((u - ox) // 4) * 4 + ox + 2  # the scale's centre column
        cy = r * 4 + 1.2  # its top; the scale hangs down from here
        dx, dy = (u - cx) / 2.1, (v - cy) / 3.0
        d = math.hypot(dx, dy)
        if dy < 0:  # above this row's top: the row above's scale bottom shows
            return H.shade(old, 0.85)
        if d > 1.0:
            return H.shade(old, 0.7)
        if d > 0.82:
            return H.mix(H.shade(old, 0.9), C(a, 0.7), 0.4)
        return H.shade(old, 1.18 - 0.3 * dy)
    c.fn(f)
    return c


def horn(t, s):
    """Diagonal ridges (period 4) on dark graphite, every ridge a tier band with a lit edge; works on any face."""
    a = TIERS[t]
    c = D.grain(H.Canvas(16, 16, s), D.STEEL, "drh" + t, mix_=0.3)

    def f(u, v, old):
        p = (u + v) % 4
        if p < 1.0:
            return H.mix(a, WHITE, 0.25)
        if p < 2.2:
            return C(a, 0.95 - 0.2 * (p - 1))
        return H.mix(H.shade(old, 0.7), C(a, 0.4), 0.25)
    c.fn(f)
    return c


def eye(t, s):
    """A bright tier eye: white-hot centre fading to the tier colour, a dark slit down the middle."""
    a = TIERS[t]
    c = H.Canvas(16, 16, s)

    def f(u, v, old):
        d = math.hypot((u - 8) / 8, (v - 8) / 8)
        col = H.mix(H.mix(a, WHITE, 0.55), a, min(1.0, d))
        if abs(u - 8) < 1.3 * (1 - abs(v - 8) / 9):
            return C(a, 0.25)
        return col
    c.fn(f)
    return c


def snout(t, s):
    """The snout's front: scales, two nostrils (dark, a tier glow deep inside), the lip, teeth along the bottom."""
    a = TIERS[t]
    c = scales(t, s)
    for nx in (4.5, 11.5):
        c.fn(lambda u, v, old, nx=nx: EDGE if ((u - nx) / 2.0) ** 2 + ((v - 5) / 1.5) ** 2 <= 1 else None, nx - 2, 3, nx + 2, 7)
        c.fn(lambda u, v, old, nx=nx: C(a, 0.8) if ((u - nx) / 0.9) ** 2 + ((v - 5.4) / 0.7) ** 2 <= 1 else None, nx - 1, 4, nx + 1, 6)
    D.row(c, 0, 15, 10, C(GBASE, 0.9), hi=1.3, lo=0.7)  # the upper lip
    c.rect(0, 11, 15, 15, (16, 12, 20))  # the dark mouth behind the teeth
    for k in range(8):  # the teeth: a point every 2 px, hanging from the lip
        x0 = 2 * k
        c.fn(lambda u, v, old, x0=x0: H.shade(IVORY, 1.05 - 0.25 * (v - 11) / 4)
             if abs(u - (x0 + 1)) <= 1.0 * (1 - (v - 11) / 4.2) else None, x0, 11, x0 + 1, 15)
    return c


def tooth(s):
    """Ivory with a faint grain, lit to one side: the fangs."""
    c = D.grain(H.Canvas(16, 16, s), [H.shade(IVORY, k) for k in (0.85, 0.92, 1.0, 1.05)], "drtooth", mix_=0.6)
    c.fn(lambda u, v, old: H.shade(old, 1.1 - 0.3 * u / 16))
    return c


TEXTURES = {"dragon_scales": scales, "dragon_horn": horn, "dragon_eye": eye, "dragon_snout": snout}


def textures(t, s):
    """Every statue texture of tier t at scale s: {name: canvas} (names without the tier)."""
    return {k: f(t, s) for k, f in TEXTURES.items()}


def save_all(scale):
    """Writes every statue texture at `scale` (16x into the mod, above into the HD pack source). Returns the count."""
    n = 0
    for t in TIERS:
        for k, c in textures(t, scale).items():
            D.save(c, f"{k}_{t}", scale)
            n += 1
    D.save(tooth(scale), "dragon_tooth", scale)
    return n + 1


# ---------------------------------------------------------------- the dragon's shape per tier
# horns: segments root to tip, each (length, thickness, x-rotation in degrees; negative turns the tip up), the
# pair's centre x offset from the midline, and whether the tip glows. crest: fins along the top of the skull.
SHAPES = {
    "drake": {"horns": [(3.5, 1.6, -20), (2.5, 1.0, -48)], "spread": 2.2, "glow": False, "crest": 2, "cheek": False, "lower": False},
    "wyvern": {"horns": [(4.0, 1.8, -15), (3.0, 1.3, -38), (1.8, 0.8, -62)], "spread": 2.3, "glow": False, "crest": 2, "cheek": False,
               "lower": False},
    "draconic": {"horns": [(4.5, 2.0, -12), (3.5, 1.4, -34), (2.2, 0.9, -60)], "spread": 2.4, "glow": True, "crest": 3, "cheek": True,
                 "lower": False},
    "chaotic": {"horns": [(5.0, 2.2, -10), (4.0, 1.6, -30), (2.6, 1.0, -55)], "spread": 2.5, "glow": True, "crest": 3, "cheek": True,
                "lower": True},
}
JAW_OPEN = 25  # #377: how far the lower jaw turns down (degrees) in the open model
HORN_GLOW = 12  # light_emission of a glowing horn tip
EYE_GLOW = 15


# ---------------------------------------------------------------- model elements (16x units)
def _uv(f, frm, to):
    """Vanilla's default UV for a face (each axis kept inside 0..16 by whole textures, like the pillars)."""
    x1, y1, z1 = frm
    x2, y2, z2 = to
    u, v = {"up": ((x1, x2), (z1, z2)), "down": ((x1, x2), (16 - z2, 16 - z1)), "north": ((16 - x2, 16 - x1), (16 - y2, 16 - y1)),
            "south": ((x1, x2), (16 - y2, 16 - y1)), "west": ((z1, z2), (16 - y2, 16 - y1)), "east": ((16 - z2, 16 - z1), (16 - y2, 16 - y1))}[f]
    out = []
    for lo, hi in (u, v):
        while hi > 16:
            lo, hi = lo - 16, hi - 16
        while lo < 0:
            lo, hi = lo + 16, hi + 16
        out.append((round(lo, 3), round(hi, 3)))
    return [out[0][0], out[1][0], out[0][1], out[1][1]]


ALL_FACES = ("north", "east", "south", "west", "up", "down")


def box(frm, to, tex, faces=ALL_FACES, full=(), rot=None, emit=0, cull=()):
    """One element. tex: a texture key ('#scales') or {face: key} with 'side' for the rest; faces in `full` show the
    whole texture (uv 0 0 16 16) instead of the box's own patch; rot: (axis, degrees, origin)."""
    frm = [round(v, 3) for v in frm]
    to = [round(v, 3) for v in to]
    e = {"from": frm, "to": to, "faces": {}}
    for f in faces:
        key = tex if isinstance(tex, str) else tex.get(f, tex.get("side"))
        face = {"uv": [0, 0, 16, 16] if f in full else _uv(f, frm, to), "texture": key}
        if f in cull:
            face["cullface"] = f
        e["faces"][f] = face
    if rot:
        axis, angle, origin = rot
        e["rotation"] = {"origin": [round(v, 3) for v in origin], "axis": axis, "angle": round(angle, 3)}
    if emit:
        e["light_emission"] = emit
    return e


def horn_chain(xc, y, z, segs, glow, lift=0.0, out=1):
    """A horn from its root at (xc, y, z) going back (+z): each segment a square rod rotated about x (its own angle plus
    `lift`, negative turns up), the next one starting at its tip, a little further out (out = -1 west, 1 east)."""
    els = []
    for i, (ln, th, ang) in enumerate(segs):
        a = ang + lift
        h = th / 2
        tip = glow and i == len(segs) - 1
        els.append(box((xc - h, y - h, z), (xc + h, y + h, z + ln), "#horn", faces=("north", "east", "south", "west", "up", "down"),
                       rot=("x", a, (xc, y, z)), emit=HORN_GLOW if tip else 0))
        r = math.radians(a)
        y, z = y - ln * math.sin(r), z + ln * math.cos(r)  # rotationX: (0, 0, L) -> (0, -L sin a, L cos a)
        xc += out * 0.35
    return els


def head_elements(t, dy=0.0, dz=0.0, lift=0.0, open_=False):
    """The dragon's head (skull, snout, jaw, fangs, brows, eyes, crest, horns) in bust position moved by dy, dz.
    The skull is x 5-11, y 9-14, z 5-11 at the bust; the snout reaches z 0.5. open_ (#377): the lower jaw turned
    down by JAW_OPEN degrees about its hinge at the back of the snout, its top (the inside of the mouth) shown."""
    sh = SHAPES[t]

    def p(x, y, z):
        return (x, y + dy, z + dz)

    side = {"side": "#scales"}
    els = [
        box(p(5, 9, 5), p(11, 14, 11), side),  # skull
        box(p(6, 10, 0.5), p(10, 13, 5), {"side": "#scales", "north": "#snout"}, faces=("north", "east", "west", "up", "down"),
            full=("north",)),  # snout (its back is inside the skull)
        box(p(7, 13, 1.5), p(9, 13.6, 5), side, faces=("north", "east", "west", "up")),  # the ridge down the snout
        box(p(6.5, 9, 1.2), p(9.5, 10, 5), side, faces=("north", "east", "west", "down") + (("up",) if open_ else ()),
            rot=("x", -JAW_OPEN, p(8, 10, 5)) if open_ else None),  # lower jaw (#377: turns down when open)
        box(p(6.1, 9.2, 1.0), p(6.7, 10, 1.6), "#tooth", faces=("north", "east", "west", "south", "down")),  # fangs
        box(p(9.3, 9.2, 1.0), p(9.9, 10, 1.6), "#tooth", faces=("north", "east", "west", "south", "down")),
        box(p(4.8, 13, 4.4), p(7, 14.6, 6.6), side),  # brow ridges
        box(p(9, 13, 4.4), p(11.2, 14.6, 6.6), side),
        box(p(4.95, 11.2, 6.0), p(4.95, 12.6, 8.6), "#eye", faces=("west",), full=("west",), emit=EYE_GLOW),  # eyes
        box(p(11.05, 11.2, 6.0), p(11.05, 12.6, 8.6), "#eye", faces=("east",), full=("east",), emit=EYE_GLOW),
    ]
    for k in range(sh["crest"]):  # fins along the top of the skull, taller towards the back
        z0 = 7.2 + 1.4 * k
        els.append(box(p(7.6, 14, z0), p(8.4, 15 + 0.4 * k, z0 + 1.0), "#horn", faces=("north", "east", "south", "west", "up"),
                       rot=("x", -20, p(8, 14, z0))))
    for sgn in (-1, 1):
        xc = 8 + sgn * sh["spread"]
        y, z = 13.6 + dy, 9.4 + dz
        els += horn_chain(xc, y, z, sh["horns"], sh["glow"], lift, out=sgn)
        if sh["cheek"]:  # a spike back along each cheek, under the eye
            x0 = 4.3 if sgn < 0 else 11
            els.append(box(p(x0, 9.8, 6.5), p(x0 + 0.7, 10.6, 10.5), "#horn", faces=("north", "east", "south", "west", "up", "down"),
                           rot=("x", -14, p(x0 + 0.35, 10.2, 6.5))))
        if sh["lower"]:  # Chaotic: a second, lower pair, straight back and a little down
            els += horn_chain(8 + sgn * 3.2, 11.6 + dy, 10.0 + dz, [(3.0, 1.3, 12), (2.0, 0.8, -10)], False, lift * 0.5, out=sgn)
    return els


def bust_elements(t, open_=False):
    """The bust: plinth (two steps), a neck leaning forward, the head on top (its jaw open with open_, #377)."""
    plinth = {"side": "#plinth", "up": "#plinth_top", "down": "#plinth"}
    els = [
        box((3, 0, 3), (13, 2, 13), {"side": "#plinth", "up": "#plinth", "down": "#plinth"}, cull=("down",)),
        box((4, 2, 4), (12, 3, 12), plinth, faces=("north", "east", "south", "west", "up"), full=("up",)),
        box((5.5, 3, 7.5), (10.5, 7.5, 12), {"side": "#scales"}, faces=("north", "east", "south", "west", "up")),  # neck
        box((6, 7, 7), (10, 10, 11.6), {"side": "#scales"}, faces=("north", "east", "south", "west")),
    ]
    return els + head_elements(t, open_=open_)


def head_wall_elements(t, open_=False):
    """The wall head: a shield-shaped plaque against the wall to the south, the head out from it on a short neck. The
    head sits 3 px lower and 2 px further south than on the bust; its horns turn up 25 degrees more, up the plaque."""
    plaque = {"side": "#plinth", "north": "#plinth_top"}
    els = [
        box((2, 3, 14), (14, 14, 16), plaque, full=("north",), cull=("south",)),
        box((4, 1.5, 14), (12, 3, 16), {"side": "#plinth"}, faces=("north", "east", "south", "west", "down"), cull=("south",)),
        box((6, 0.5, 14), (10, 1.5, 16), {"side": "#plinth"}, faces=("north", "east", "south", "west", "down"), cull=("south",)),
        box((5, 14, 14), (11, 15, 16), {"side": "#plinth"}, faces=("north", "east", "south", "west", "up"), cull=("south",)),
        box((5.5, 5, 12.5), (10.5, 10.5, 14), {"side": "#scales"}, faces=("north", "east", "west", "up", "down")),  # neck stub
    ]
    return els + head_elements(t, dy=-3, dz=2, lift=-25, open_=open_)


def elements(t, kind, open_=False):
    """The model elements of a bust or head; open_ (#377): the jaw open (the <id>_open model)."""
    return bust_elements(t, open_) if kind == "bust" else head_wall_elements(t, open_)


def bounds(els):
    """The smallest box (from, to) round every element corner, rotations applied: for the checks and the outline."""
    import model_faces as MF
    lo, hi = [99.0] * 3, [-99.0] * 3
    for e in els:
        for f in e["faces"]:
            for q in MF._corners(f, e["from"], e["to"]):
                q = MF._rot(q, e.get("rotation"))
                for k in range(3):
                    lo[k], hi[k] = min(lo[k], q[k]), max(hi[k], q[k])
    return lo, hi


# ---------------------------------------------------------------- preview (for the hub; not shipped)
def preview(out_dir):
    """Draws each bust and head (all four tiers) at 16x into a sheet, with a small software renderer: every model
    face filled from its texture, lit from the top left, seen from the front-left above (the inventory view)."""
    import pngio
    sheet_w, cell = 4 * 256, 256
    rows = []
    for kind in KINDS:
        row = [(120, 124, 135, 255)] * (sheet_w * cell)
        for i, t in enumerate(TIERS):
            img = render(t, kind, cell)
            for Y in range(cell):
                for X in range(cell):
                    px = img[Y * cell + X]
                    if px[3]:
                        row[Y * sheet_w + i * cell + X] = px
        rows += row
    os.makedirs(out_dir, exist_ok=True)
    path = os.path.join(out_dir, "dragon-statues-16x.png")
    pngio.write_png(path, sheet_w, cell * len(KINDS), rows)
    return path


def _tex_for(t):
    c16 = {k: c for k, c in textures(t, 1).items()}
    plinth = D.polished(t, 1)
    import make_deco_pillars as P
    top = P.capital_top(t, 1)
    return {"#scales": c16["dragon_scales"], "#horn": c16["dragon_horn"], "#eye": c16["dragon_eye"], "#snout": c16["dragon_snout"],
            "#tooth": tooth(1), "#plinth": plinth, "#plinth_top": top}


def render(t, kind, size, yaw=-35.0, pitch=28.0):
    """A size x size RGBA picture of the model (a z-buffered fill of every face quad)."""
    import model_faces as MF
    tex = _tex_for(t)
    els = elements(t, kind)
    img = [(0, 0, 0, 0)] * (size * size)
    zb = [1e9] * (size * size)
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    k = size / 26.0

    def view(q):
        x, y, z = q[0] - 8, q[1] - 8, q[2] - 8
        x, z = x * cy - z * sy, x * sy + z * cy  # turn about y
        y, z = y * cp - z * sp, y * sp + z * cp  # tilt to look down
        return size / 2 + x * k, size / 2 - y * k, z

    light = (-0.45, 0.8, -0.4)
    for e in els:
        r = e.get("rotation")
        for f, face in e["faces"].items():
            n = MF._vrot(MF.NORMAL[f], r)
            vx = view((8 + n[0], 8 + n[1], 8 + n[2]))[2] - view((8, 8, 8))[2]
            if vx > 1e-6:  # facing away from the eye (z grows away)
                continue
            quad = MF._corners(f, e["from"], e["to"])
            pts = [view(MF._rot(q, r)) for q in quad]
            u0, v0, u1, v1 = face["uv"]
            src = tex[face["texture"]]
            bright = 1.0 if e.get("light_emission") else 0.55 + 0.45 * max(0.0, sum(n[i] * light[i] for i in range(3)))
            # the quad's texture corners in _corners order
            uvc = _quad_uv(f, e["from"], e["to"], (u0, v0, u1, v1))
            _fill(img, zb, size, pts, uvc, src, bright)
    return img


def _quad_uv(f, frm, to, uv):
    """The (u, v) of each corner of MF._corners(f) (vanilla's mapping: u along the face's right, v down)."""
    u0, v0, u1, v1 = uv
    x1, y1, z1 = frm
    x2, y2, z2 = to
    corners = {"up": [(u0, v0), (u1, v0), (u1, v1), (u0, v1)],
               "down": [(u0, v1), (u1, v1), (u1, v0), (u0, v0)],
               "north": [(u1, v1), (u0, v1), (u0, v0), (u1, v0)],
               "south": [(u0, v1), (u1, v1), (u1, v0), (u0, v0)],
               "west": [(u0, v1), (u1, v1), (u1, v0), (u0, v0)],
               "east": [(u1, v1), (u0, v1), (u0, v0), (u1, v0)]}
    return corners[f]


def _fill(img, zb, size, pts, uvc, src, bright):
    for tri in ((0, 1, 2), (0, 2, 3)):
        (ax, ay, az), (bx, by, bz), (cx_, cy_, cz) = (pts[i] for i in tri)
        (au, av), (bu, bv), (cu, cv) = (uvc[i] for i in tri)
        den = (by - cy_) * (ax - cx_) + (cx_ - bx) * (ay - cy_)
        if abs(den) < 1e-9:
            continue
        for Y in range(max(0, int(min(ay, by, cy_))), min(size, int(max(ay, by, cy_)) + 1)):
            for X in range(max(0, int(min(ax, bx, cx_))), min(size, int(max(ax, bx, cx_)) + 1)):
                px, py = X + 0.5, Y + 0.5
                w0 = ((by - cy_) * (px - cx_) + (cx_ - bx) * (py - cy_)) / den
                w1 = ((cy_ - ay) * (px - cx_) + (ax - cx_) * (py - cy_)) / den
                w2 = 1 - w0 - w1
                if w0 < -1e-4 or w1 < -1e-4 or w2 < -1e-4:
                    continue
                z = w0 * az + w1 * bz + w2 * cz
                i = Y * size + X
                if z >= zb[i]:
                    continue
                u = w0 * au + w1 * bu + w2 * cu
                v = w0 * av + w1 * bv + w2 * cv
                col = src.get(min(src.W - 1, max(0, int(u / 16 * src.W))), min(src.H - 1, max(0, int(v / 16 * src.H))))
                zb[i] = z
                img[i] = (H.clamp(col[0] * bright), H.clamp(col[1] * bright), H.clamp(col[2] * bright), 255)


if __name__ == "__main__":
    if "--preview" in sys.argv:
        print(preview(os.path.join(H.ROOT, "docs", "mockups", "dragon-statues")))
    else:
        print("statue textures at scale %d: %d" % (H.scale_arg(), save_all(H.scale_arg())))
