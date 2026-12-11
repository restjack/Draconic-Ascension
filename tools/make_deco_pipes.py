"""Decorative Pipes (#373): their textures, at any scale, their model elements and their multipart blockstate.

Used by tools/make_deco_blocks.py (the 16x textures, models, blockstates and data) and by tools/deco_hd.py (the same
textures at 32x and 64x for the HD packs). Standalone: python -I tools/make_deco_pipes.py [--scale N] writes only these
textures (16x into the mod, N > 1 into the HD pack source); --preview also draws docs/mockups/deco-pipes/*.png.

All DA's own art: a graphite steel tube in the deco look (the building set's grain and tier colours), drawn and built by
this script. Nothing is copied or traced from Draconic Evolution's energy pipes or crystals, or from any other mod or
pack; no pixels are read from them.

The pipe (DecoPipeBlock; joins in PipeJoin): a 6 px tube (5 to 11) with a glowing tier line along each of its four
sides. Six side properties, each none / pipe / machine. A linked side draws an arm out to the block edge, where a 1 px
coupling ring meets the next pipe's ring; a machine side also draws a 10 x 10 flange plate against the machine. The
middle is a plain stretch of tube for a straight run, and an 8 px joint collar (a tier ring on each face) for every other
shape: end, corner, T, cross, junction and a lone pipe.

Textures (per tier):
  pipe_<t>         the tube skin, rows 5 to 10 across the tube, running along u; coupling rings at u 0 and 15
  pipe_v_<t>       the same turned a quarter (for faces whose v runs along the tube)
  pipe_joint_<t>   the collar face, drawn in 4 to 12: a bevelled plate with a tier ring and a steel hub
  pipe_flange_<t>  the flange plate, drawn in 3 to 13: four bolts and a tier ring round the tube; a steel rim outside
  pipe_glow_<t>    the glowing tier line (an emissive element over the tube)
"""
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import hdkit as H  # noqa: E402
import deco_hd as D  # noqa: E402

TIERS = D.TIERS
C = D.C
STEEL, EDGE, WHITE = D.STEEL, D.EDGE, D.WHITE
GLOW = 14  # light_emission of the tier line (no block light: it only looks lit)

DIRS = ("down", "up", "north", "south", "west", "east")  # Direction order, PipeJoin's side numbers
AXIS = {"down": 1, "up": 1, "north": 2, "south": 2, "west": 0, "east": 0}  # 0 x, 1 y, 2 z
POSITIVE = {"down": False, "up": True, "north": False, "south": True, "west": False, "east": True}
LINKED = "pipe|machine"


# ---------------------------------------------------------------- textures
def skin(t, s):
    """The tube's skin, running along u: across it (v 5 to 10) a dark edge, a lit row, the line's slot (under the glow
    element), a shaded row and a dark edge; a coupling ring at each block end (u 0 and 15). Rows outside 5 to 10 repeat
    the look for the particles."""
    a = TIERS[t]
    c = D.grain(H.Canvas(16, 16, s), STEEL, "pipe" + t, mix_=0.35)

    def f(u, v, old):
        w = (v - 5) % 6  # 0..6 across the tube
        if w < 1:
            k = 0.62
        elif w < 2:
            k = 1.18
        elif w < 4:
            return H.mix(EDGE, C(a, 0.5), 0.35)  # the slot the glow line sits in
        elif w < 5:
            k = 0.92
        else:
            k = 0.66
        col = H.shade(old, k)
        if u < 1 or u >= 15:  # the coupling ring: brighter steel with a tier tint, a dark seam at the very end
            col = H.mix(H.shade(old, k * 1.25), C(a, 0.8), 0.3)
            if u < 0.35 or u >= 15.65:
                col = H.shade(col, 0.55)
        return col
    c.fn(f)
    return c


def transpose(c):
    """The canvas turned so that u and v swap (rows become columns)."""
    out = H.Canvas(c.lw, c.lh, c.s)
    for Y in range(c.H):
        for X in range(c.W):
            out.px[Y * out.W + X] = c.px[X * c.W + Y]
    return out


def joint(t, s):
    """The joint collar's face (4 to 12): a bevelled steel plate, a tier ring round a steel hub, a dark rim."""
    a = TIERS[t]
    c = D.grain(H.Canvas(16, 16, s), STEEL, "pjoint" + t, mix_=0.5)
    c.shade_rect(0, 0, 15, 15, 0.85)
    c.frame(4, 4, 11, 11, EDGE)
    c.bevel(5, 5, 10, 10, H.shade(STEEL[3], 1.25), H.shade(STEEL[2], 0.6))
    c.ring(8, 8, 2.1, 3.0, C(a, 0.9))
    c.ring(8, 8, 1.6, 2.1, EDGE)
    c.disc(8, 8, 1.6, H.shade(STEEL[1], 1.1))
    if s > 1:
        c.disc(7.6, 7.6, 0.6, H.shade(STEEL[3], 1.35))
    return c


def flange(t, s):
    """The flange plate (3 to 13): a steel rim outside it, a bevelled plate, a bolt in each corner, a tier ring round
    the tube (which covers 5 to 11)."""
    a = TIERS[t]
    c = D.grain(H.Canvas(16, 16, s), STEEL, "pflange" + t, mix_=0.5)

    def rim(u, v, old):  # outside the plate: the plate's 2 px edge, a tier line through it
        if 3 <= u < 13 and 3 <= v < 13:
            return None
        return H.mix(H.shade(old, 0.8), C(a, 0.7), 0.25 if (u < 1 or u >= 15 or v < 1 or v >= 15) else 0.0)
    c.fn(rim)
    c.frame(3, 3, 12, 12, EDGE)
    c.bevel(4, 4, 11, 11, H.shade(STEEL[3], 1.2), H.shade(STEEL[2], 0.65))
    c.ring(8, 8, 3.2, 4.1, C(a, 0.85))
    for x, y in ((4.5, 4.5), (11.5, 4.5), (4.5, 11.5), (11.5, 11.5)):
        c.bolt(x, y, 0.9, H.shade(STEEL[3], 1.1))
    return c


def glow(t, s):
    """The tier line: the tier colour, a little whiter along the middle of the 2 px strip."""
    a = TIERS[t]
    c = H.Canvas(16, 16, s)

    def f(u, v, old):
        d = min(abs(u - 8), abs(v - 8))
        return H.mix(a, WHITE, 0.32 * max(0.0, 1 - d))
    c.fn(f)
    return c


def textures(t, s):
    """Every pipe texture of tier t at scale s: {name: canvas} (names without the tier)."""
    k = skin(t, s)
    return {"pipe": k, "pipe_v": transpose(k), "pipe_joint": joint(t, s), "pipe_flange": flange(t, s), "pipe_glow": glow(t, s)}


def save_all(scale):
    """Writes every pipe texture at `scale` (16x into the mod, above into the HD pack source). Returns the count."""
    n = 0
    for t in TIERS:
        for k, c in textures(t, scale).items():
            D.save(c, f"{k}_{t}", scale)
            n += 1
    return n


# ---------------------------------------------------------------- model elements (16x units)
# A face's texture axes (vanilla's default UV): u runs along U_AXIS, v along V_AXIS (0 x, 1 y, 2 z).
U_AXIS = {"north": 0, "south": 0, "west": 2, "east": 2, "up": 0, "down": 0}
V_AXIS = {"north": 1, "south": 1, "west": 1, "east": 1, "up": 2, "down": 2}
FACE_AXIS = {"north": 2, "south": 2, "west": 0, "east": 0, "up": 1, "down": 1}
ALL = ("north", "east", "south", "west", "up", "down")


def _uv(f, frm, to):
    """Vanilla's default UV for a face of the box (the patch of the texture under the face)."""
    x1, y1, z1 = frm
    x2, y2, z2 = to
    u, v = {"up": ((x1, x2), (z1, z2)), "down": ((x1, x2), (16 - z2, 16 - z1)), "north": ((16 - x2, 16 - x1), (16 - y2, 16 - y1)),
            "south": ((x1, x2), (16 - y2, 16 - y1)), "west": ((z1, z2), (16 - y2, 16 - y1)), "east": ((16 - z2, 16 - z1), (16 - y2, 16 - y1))}[f]
    return [round(u[0], 3), round(v[0], 3), round(u[1], 3), round(v[1], 3)]


def box(frm, to, tex_of, faces, emit=0, cull=()):
    """One element: tex_of(face) gives each face's texture key; faces in `cull` cull against that side's neighbour."""
    frm = [round(v, 3) for v in frm]
    to = [round(v, 3) for v in to]
    e = {"from": frm, "to": to, "faces": {}}
    for f in faces:
        face = {"uv": _uv(f, frm, to), "texture": tex_of(f)}
        if f in cull:
            face["cullface"] = f
        e["faces"][f] = face
    if emit:
        e["light_emission"] = emit
    return e


def span(axis, lo, hi, a, b):
    """(from, to) of a box from lo to hi along `axis`, a to b on the other two."""
    frm, to = [a, a, a], [b, b, b]
    frm[axis], to[axis] = lo, hi
    return frm, to


def tube(axis, lo, hi):
    """A stretch of tube along `axis` from lo to hi: its four long sides (skin running along the tube) and the glowing
    tier line on each, the line stopping 1 px short of a block edge so the coupling ring shows. The ends are open (they
    meet the next piece, a collar or a flange)."""
    sides = [f for f in ALL if FACE_AXIS[f] != axis]

    def skin_of(f):
        return "#pipe" if U_AXIS[f] == axis else "#pipe_v"
    frm, to = span(axis, lo, hi, 5, 11)
    els = [box(frm, to, skin_of, sides)]
    glo, ghi = max(lo, 1), min(hi, 15)
    neg, pos = {0: ("west", "east"), 1: ("down", "up"), 2: ("north", "south")}[axis]
    ends = ([pos] if hi == 16 else []) + ([neg] if lo == 0 else [])  # the line's end at the ring
    for p in (q for q in range(3) if q != axis):  # p: the axis the strip sticks out along (its two faces)
        frm, to = [7, 7, 7], [9, 9, 9]
        frm[axis], to[axis] = glo, ghi
        frm[p], to[p] = 4.75, 11.25
        faces = [f for f in ALL if FACE_AXIS[f] == p] + ends
        els.append(box(frm, to, lambda f: "#glow", faces, emit=GLOW))
    return els


def arm_elements(d):
    """The arm towards side d: tube from the middle (5 or 11) out to the block edge."""
    ax = AXIS[d]
    return tube(ax, 11, 16) if POSITIVE[d] else tube(ax, 0, 5)


def core_elements(axis):
    """The middle of a straight run along `axis`: tube from 5 to 11 (its line meets the arms' lines)."""
    return tube(axis, 5, 11)


def collar_elements():
    """The joint collar, 4 to 12, every face (a tier ring round the hub; the tube passes through it on linked sides)."""
    return [box((4, 4, 4), (12, 12, 12), lambda f: "#joint", ALL)]


def flange_elements(d):
    """The flange plate on side d, 3 to 13 and 2 deep, against the machine there (that face culls against it)."""
    ax = AXIS[d]
    frm, to = span(ax, 14, 16, 3, 13) if POSITIVE[d] else span(ax, 0, 2, 3, 13)
    return [box(frm, to, lambda f: "#flange", ALL, cull=(d,))]


def inventory_elements():
    """The item: a straight run along x (west to east) with a flange on the west end."""
    return arm_elements("west") + core_elements(0) + arm_elements("east") + flange_elements("west")


# ---------------------------------------------------------------- blockstate
def _when_pair(a, b):
    return {a: LINKED, b: LINKED}


def collar_when():
    """The collar's condition: any two linked sides at right angles, or at most one linked side. Together that is
    every shape but a straight run (PipeJoin.collar; PipeBlockstateTest checks all 729)."""
    cases = []
    for i, a in enumerate(DIRS):
        for b in DIRS[i + 1:]:
            if AXIS[a] != AXIS[b]:
                cases.append(_when_pair(a, b))
    cases.append({d: "none" for d in DIRS})
    for d in DIRS:
        cases.append({k: (LINKED if k == d else "none") for k in DIRS})
    return {"OR": cases}


def straight_when(axis):
    """A straight run along `axis`: both sides on it linked, the other four not."""
    return {d: (LINKED if AXIS[d] == axis else "none") for d in DIRS}


def multipart(models):
    """The multipart list: models = {"core_0".."core_2", "collar", "arm_<d>", "flange_<d>": model ref}."""
    parts = [{"when": straight_when(ax), "apply": {"model": models[f"core_{ax}"]}} for ax in range(3)]
    parts.append({"when": collar_when(), "apply": {"model": models["collar"]}})
    for d in DIRS:
        parts.append({"when": {d: LINKED}, "apply": {"model": models[f"arm_{d}"]}})
        parts.append({"when": {d: "machine"}, "apply": {"model": models[f"flange_{d}"]}})
    return parts


def model_elements():
    """{name suffix: elements} of every model one tier needs (the suffix goes after the block id)."""
    out = {f"core_{'xyz'[ax]}": core_elements(ax) for ax in range(3)}
    out["collar"] = collar_elements()
    for d in DIRS:
        out[f"arm_{d}"] = arm_elements(d)
        out[f"flange_{d}"] = flange_elements(d)
    out["inventory"] = inventory_elements()
    return out


# ---------------------------------------------------------------- preview (for the hub; not shipped)
SCENES = [  # (label, links by side); a "machine" side gets a plain cube in the picture
    ("straight", {"west": "pipe", "east": "pipe"}),
    ("corner", {"west": "pipe", "south": "pipe"}),
    ("T", {"west": "pipe", "east": "pipe", "south": "pipe"}),
    ("cross", {"west": "pipe", "east": "pipe", "north": "pipe", "south": "pipe"}),
    ("up and round", {"west": "pipe", "up": "pipe", "south": "pipe"}),
    ("into a machine", {"north": "pipe", "south": "machine"}),
    ("down into a machine", {"up": "pipe", "down": "machine"}),
]


def scene_elements(links):
    """The elements one block draws for these links (the blockstate's choice, built the same way)."""
    linked = [d for d in DIRS if links.get(d, "none") != "none"]
    straight = len(linked) == 2 and AXIS[linked[0]] == AXIS[linked[1]]
    els = core_elements(AXIS[linked[0]]) if straight else collar_elements()
    for d in linked:
        els = els + arm_elements(d)
        if links[d] == "machine":
            els = els + flange_elements(d)
    return els


def _machine_box(d):
    """A plain dark machine cube on side d (only in the preview)."""
    off = {"east": (16, 0, 0), "west": (-16, 0, 0), "south": (0, 0, 16), "north": (0, 0, -16), "up": (0, 16, 0), "down": (0, -16, 0)}[d]
    e = box(off, tuple(o + 16 for o in off), lambda f: "#machine", ALL)
    for face in e["faces"].values():
        face["uv"] = [0, 0, 16, 16]
    return e


def preview(out_dir):
    """Every tier (rows) in each scene (columns) at 16x, with a small software renderer (make_deco_statues'): every
    face filled from its texture, lit from the top left, seen from the front-left above. Neighbouring pipes are drawn
    as a short stub of the same pipe so each join reads."""
    import pngio
    cell = 200
    w, h = cell * len(SCENES), cell * len(TIERS)
    sheet = [(120, 124, 135, 255)] * (w * h)
    for r, t in enumerate(TIERS):
        tx = textures(t, 1)
        tex = {"#pipe": tx["pipe"], "#pipe_v": tx["pipe_v"], "#joint": tx["pipe_joint"], "#flange": tx["pipe_flange"],
               "#glow": tx["pipe_glow"], "#machine": D.polished(t, 1)}
        for col, (_label, links) in enumerate(SCENES):
            els = list(scene_elements(links))
            for d, kind in links.items():
                if kind == "machine":
                    els.append(_machine_box(d))
                else:  # the next pipe's near half, so the ring and the line carry on
                    off = [0, 0, 0]
                    off[AXIS[d]] = 16 if POSITIVE[d] else -16
                    opp = {"down": "up", "up": "down", "north": "south", "south": "north", "west": "east", "east": "west"}[d]
                    for e in arm_elements(opp):
                        e = dict(e, **{"from": [e["from"][k] + off[k] for k in range(3)], "to": [e["to"][k] + off[k] for k in range(3)]})
                        els.append(e)
            img = render(els, tex, cell)
            for Y in range(cell):
                for X in range(cell):
                    px = img[Y * cell + X]
                    if px[3]:
                        sheet[(r * cell + Y) * w + col * cell + X] = px
    os.makedirs(out_dir, exist_ok=True)
    path = os.path.join(out_dir, "deco-pipes-16x.png")
    pngio.write_png(path, w, h, sheet)
    return path


def render(els, tex, size, yaw=-35.0, pitch=-28.0, span_=40.0):
    """A size x size RGBA picture of the elements (make_deco_statues.render, for any elements and textures)."""
    import make_deco_statues as S
    import model_faces as MF
    img = [(0, 0, 0, 0)] * (size * size)
    zb = [1e9] * (size * size)
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    k = size / span_

    def view(q):
        x, y, z = q[0] - 8, q[1] - 8, q[2] - 8
        x, z = x * cy - z * sy, x * sy + z * cy
        y, z = y * cp - z * sp, y * sp + z * cp
        return size / 2 + x * k, size / 2 - y * k, z

    light = (-0.45, 0.8, -0.4)
    for e in els:
        for f, face in e["faces"].items():
            n = MF.NORMAL[f]
            if view((8 + n[0], 8 + n[1], 8 + n[2]))[2] - view((8, 8, 8))[2] > 1e-6:
                continue
            pts = [view(q) for q in MF._corners(f, e["from"], e["to"])]
            src = tex[face["texture"]]
            bright = 1.0 if e.get("light_emission") else 0.55 + 0.45 * max(0.0, sum(n[i] * light[i] for i in range(3)))
            S._fill(img, zb, size, pts, S._quad_uv(f, e["from"], e["to"], face["uv"]), src, bright)
    return img


if __name__ == "__main__":
    if "--preview" in sys.argv:
        print(preview(os.path.join(H.ROOT, "docs", "mockups", "deco-pipes")))
    else:
        print("pipe textures at scale %d: %d" % (H.scale_arg(), save_all(H.scale_arg())))
