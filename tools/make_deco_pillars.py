"""Stone pillars, capitals (#355) and bases (#364): their textures, at any scale, and their model elements.

Used by tools/make_deco_blocks.py (the 16x textures, models, blockstates and data) and by tools/deco_hd.py (the same
textures at 32x and 64x for the HD packs). Standalone: python -I tools/make_deco_pillars.py [--scale N] writes only these
textures (16x into the mod, N > 1 into the HD pack source), so a change here needs no rerun of every deco file.

All DA's own art: the graphite grain, bevels, frames and tier colours of the deco building set (deco_hd.py), drawn by
script. No pixels from DE or any other pack.

Textures (per tier):
  pillar_side_<t>     the plain shaft: three flutes, a faint tier line down the middle one; tiles top to bottom
  pillar_cap_<t>      the shaft with the end cap in rows 0-4: a dark lip, a raised tier band, a studded groove, a
                      second tier band and the cap's shadow (the models flip it for a cap at the bottom)
  pillar_end_<t>      the end face: frame, bevel and a tier ring round a dark centre with a tier stud
  capital_side_<t>    the capital's sides, row by row the parts of the model (v = 16 - y): row 0 the top step, rows
                      1-5 the abacus (a tier band), row 6 the groove, rows 7-11 the carved echinus (eggs and tier
                      darts), row 12 a tier necking ring, rows 13-15 the flutes running on from the pillar
  capital_top_<t>     the top: frame, bevel, a tier ring and a centre stud; its frame rows also cover the overhang's
                      top and bottom faces (the base's too, and the base's underside)
  base_side_<t>       the base's sides (#364), the capital's mirror, row by row (v = 16 - y): rows 0-2 the flutes
                      running down from the pillar, row 3 a tier fillet, rows 4-8 the torus (a round moulding with a
                      twisted tier cord), row 9 the groove, rows 10-14 the plinth (a tier band), row 15 the bottom step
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
FLUTES = (3.5, 8.0, 12.5)  # flute centres (logical x); each 2.5 px wide
FLUTE_HALF = 1.25


def flute_shade(u):
    """Brightness factor across the shaft at logical x u: lit fillets, each flute a dark hollow whose right wall
    catches the light (light from the top left), the block edge a dark line so a corner reads."""
    if u < 1 or u >= 15:
        return None
    for cx in FLUTES:
        d = u - cx
        if abs(d) < FLUTE_HALF:
            t = d / FLUTE_HALF  # -1 .. 1 across the flute
            return 0.5 + 0.55 * max(0.0, t) ** 2 + 0.1 * (1 - t * t)
    return 1.35


def shaft(t, s, seed):
    """The fluted shaft over the whole texture (rows wrap, so stacked pillars run on with no seam)."""
    a = TIERS[t]
    c = D.grain(H.Canvas(16, 16, s), GRAPH, seed)

    def f(u, v, old):
        k = flute_shade(u)
        return EDGE if k is None else H.shade(old, k)
    c.fn(f)
    # the faint tier line down the bottom of the middle flute
    X0, X1 = (int(7.6 * s), int(8.4 * s)) if s > 1 else (7, 8)
    for Y in range(c.H):
        for X in range(X0, X1):
            c.put(X, Y, H.mix(c.get(X, Y), C(a, 0.55), 0.7))
    return c


def pillar_side(t, s):
    return shaft(t, s, "pil" + t)


def cap_band(c, t, y0):
    """The end cap in rows y0..y0+4 (y0 at the block end): lip, tier band, studded groove, tier band, shadow."""
    a = TIERS[t]
    c.rect(0, y0, 15, y0, C(EDGE, 1.2))
    D.row(c, 0, 15, y0 + 1, a, hi=1.25, lo=0.9)
    D.row(c, 0, 15, y0 + 2, C(GBASE, 1.05), hi=1.15, lo=0.8)
    for cx in FLUTES:  # a small tier stud over each flute
        c.disc(cx, y0 + 2.5, 0.55, H.mix(a, WHITE, 0.25))
    D.row(c, 0, 15, y0 + 3, C(a, 0.8), hi=1.1, lo=0.75)
    c.rect(0, y0 + 4, 15, y0 + 4, EDGE)


def pillar_cap(t, s):
    c = shaft(t, s, "pil" + t)
    cap_band(c, t, 0)
    return c


def pillar_end(t, s):
    a = TIERS[t]
    c = D.grain(H.Canvas(16, 16, s), GRAPH, "pend" + t)
    D.frame(c, 0, 0, 15, 15, EDGE)
    D.bevel(c, 1, 1, 14, 14, GBASE)
    c.fn(lambda u, v, old: H.shade(old, 0.75) if math.hypot(u - 8, v - 8) < 4.6 else None, 2, 2, 13, 13)
    c.ring(8, 8, 4.6, 5.6, C(a, 0.85))
    c.ring(8, 8, 5.6, 6.0, C(EDGE, 1.1))
    c.disc(8, 8, 1.3, C(a, 0.95))
    c.disc(7.7, 7.7, 0.5, H.mix(a, WHITE, 0.4))
    return c


def capital_side(t, s):
    a = TIERS[t]
    c = shaft(t, s, "cap" + t)  # rows 13-15: the flutes running on from the pillar below
    D.grain(c, GRAPH, "capb" + t, box=(0, 0, 15, 12))
    # row 0: the top step, a lit edge
    D.row(c, 0, 15, 0, C(GBASE, 1.1), hi=1.3, lo=1.0)
    # rows 1-5: the abacus
    D.row(c, 0, 15, 1, C(GBASE, 1.0), hi=1.4, lo=1.1)
    D.row(c, 0, 15, 3, a, hi=1.25, lo=0.85)
    c.rect(0, 5, 15, 5, C(GBASE, 0.6))
    # row 6: the groove
    c.rect(0, 6, 15, 6, EDGE)
    # rows 7-11: the echinus, eggs (lit graphite, dark rim) with a tier dart between each two; period 4 so it wraps

    def egg(u, v):
        k = (u % 4) - 1.5
        return (k / 1.45) ** 2 + ((v - 9.5) / 2.35) ** 2 <= 1

    def egg_in(u, v):
        k = (u % 4) - 1.5
        return (k / 0.95) ** 2 + ((v - 9.35) / 1.75) ** 2 <= 1
    c.fn(lambda u, v, old: C(EDGE, 1.15), 0, 7, 15, 11)
    egg_col = D.STEEL[1]
    c.fn(lambda u, v, old: C(egg_col, 0.55) if egg(u, v) else None, 0, 7, 15, 11)
    c.fn(lambda u, v, old: H.shade(egg_col, 1.1 - 0.4 * max(0.0, min(1.0, (v - 7.6) / 3.5))) if egg_in(u, v) else None, 0, 7, 15, 11)
    for x in (3, 7, 11, 15):  # the darts: a tier point between the eggs
        c.fn(lambda u, v, old, x=x: C(a, 1.0 - 0.25 * (v - 7.5) / 4) if abs(u - (x + 0.5)) <= 0.45 * (1 - (v - 8) / 4) and v >= 8 else None,
             x, 7, x, 11)
    # row 12: the necking ring in the tier colour
    D.row(c, 0, 15, 12, a, hi=1.2, lo=0.8)
    return c


def capital_top(t, s):
    a = TIERS[t]
    c = D.grain(H.Canvas(16, 16, s), GRAPH, "capt" + t)
    D.frame(c, 0, 0, 15, 15, EDGE)
    D.bevel(c, 1, 1, 14, 14, GBASE)
    c.frame(3, 3, 12, 12, C(a, 0.85))
    c.disc(8, 8, 1.4, C(a, 0.95))
    c.disc(7.7, 7.7, 0.55, H.mix(a, WHITE, 0.4))
    return c


def base_side(t, s):
    """#364: the base's sides, the capital's look upside down: the flutes come down from the pillar into a tier
    fillet, a round torus with a twisted tier cord, a groove, then the wide plinth with a tier band."""
    a = TIERS[t]
    c = shaft(t, s, "base" + t)  # rows 0-2: the flutes running down from the pillar above
    D.grain(c, GRAPH, "baseb" + t, box=(0, 3, 15, 15))
    # row 3: the fillet ring in the tier colour
    D.row(c, 0, 15, 3, a, hi=1.2, lo=0.8)
    # rows 4-8: the torus, lit from above and round (darker to its foot), a dark line at its top and foot
    steel = D.STEEL[1]

    def torus(u, v, old):
        k = (v - 4) / 5  # 0 at the top of the torus, 1 at its foot
        return H.shade(steel, 1.15 - 0.5 * k * k - 0.15 * (1 - math.sin(math.pi * k)))
    c.fn(torus, 0, 4, 15, 8)

    def cord(u, v, old):  # a twisted cord: tier strands leaning one way, period 4 so it wraps
        if abs(((u - v) % 4) - 2) < 0.7 and 5 <= v < 8:
            return H.mix(old, C(a, 1.05 - 0.3 * (v - 5) / 3), 0.75)
        return None
    c.fn(cord, 0, 5, 15, 7)
    c.rect(0, 4, 15, 4, C(EDGE, 1.3))
    # row 9: the groove
    c.rect(0, 9, 15, 9, EDGE)
    # rows 10-14: the plinth: a lit top edge, a tier band, a shaded foot
    D.row(c, 0, 15, 10, C(GBASE, 1.0), hi=1.4, lo=1.1)
    D.row(c, 0, 15, 12, a, hi=1.25, lo=0.85)
    c.rect(0, 14, 15, 14, C(GBASE, 0.6))
    # row 15: the bottom step, in the block and in shadow
    D.row(c, 0, 15, 15, C(GBASE, 0.85), hi=1.0, lo=0.7)
    return c


TEXTURES = {"pillar_side": pillar_side, "pillar_cap": pillar_cap, "pillar_end": pillar_end,
            "capital_side": capital_side, "capital_top": capital_top, "base_side": base_side}


def textures(t, s):
    """Every pillar and capital texture of tier t at scale s: {name: canvas} (names without the tier)."""
    return {k: f(t, s) for k, f in TEXTURES.items()}


# ---------------------------------------------------------------- model elements (16x units, like every DA model)
def _wrap(a, b):
    """A UV range moved into 0..16 by whole textures (the textures tile, so the overhang runs on round corners)."""
    while b > 16:
        a, b = a - 16, b - 16
    while a < 0:
        a, b = a + 16, b + 16
    return a, b


def face_uv(f, frm, to):
    """The UV of face f of a box: vanilla's default mapping, moved into 0..16 by whole textures instead of clamped."""
    x1, y1, z1 = frm
    x2, y2, z2 = to
    u, v = {"up": ((x1, x2), (z1, z2)), "down": ((x1, x2), (16 - z2, 16 - z1)), "north": ((16 - x2, 16 - x1), (16 - y2, 16 - y1)),
            "south": ((x1, x2), (16 - y2, 16 - y1)), "west": ((z1, z2), (16 - y2, 16 - y1)), "east": ((16 - z2, 16 - z1), (16 - y2, 16 - y1))}[f]
    u, v = _wrap(*u), _wrap(*v)
    return [u[0], v[0], u[1], v[1]]


def box(frm, to, tex, faces, cull=()):
    """A model element: faces maps face -> texture key (sides: '#side'; top and bottom often '#top')."""
    e = {"from": list(frm), "to": list(to), "faces": {}}
    for f in faces:
        face = {"uv": face_uv(f, frm, to), "texture": tex.get(f, tex.get("side"))}
        if f in cull:
            face["cullface"] = f
        e["faces"][f] = face
    return e


SIDES = ("north", "east", "south", "west")
# Echinus: 1 px out, y 4-9; abacus: 2 px out, y 10-15 (the top px stays in, a step; nothing touches the block's top
# plane, so the overhang never flickers against a ceiling block over the next block).
BANDS = ((4, 9, 1), (10, 15, 2))
# #364: the base is the capital upside down: plinth 2 px out, y 1-6, torus 1 px out, y 7-12. The bottom px stays in, so
# the overhang ends 1 px above the floor and never flickers against the block under the next block.
BASE_BANDS = ((1, 6, 2), (7, 12, 1))
OVERHANG_TEX = {"side": "#side", "up": "#top", "down": "#top"}


def _side_box(side, lo, hi, out, a0=0, a1=16):
    """The box of a band on one side: along the side from a0 to a1, `out` px past the block."""
    return {"north": ((a0, lo, -out), (a1, hi, 0)), "south": ((a0, lo, 16), (a1, hi, 16 + out)),
            "west": ((-out, lo, a0), (0, hi, a1)), "east": ((16, lo, a0), (16 + out, hi, a1))}[side]


def overhang(side, bands=BANDS):
    """The capital's (or with BASE_BANDS the base's) overhang on one side (the echinus and abacus strips). Its inner face is left out (it lies on the
    block's own face); its two ends are drawn for a side whose neighbour side is closed (no corner piece there)."""
    inner = {"north": "south", "south": "north", "west": "east", "east": "west"}[side]
    faces = [f for f in ("north", "east", "south", "west", "up", "down") if f != inner]
    return [box(*_side_box(side, lo, hi, out), OVERHANG_TEX, faces) for lo, hi, out in bands]


def corner(a, b, bands=BANDS):
    """The overhang's corner where sides a and b (one north / south, one west / east) are both open."""
    out = []
    for lo, hi, w in bands:
        x = (-w, 0) if "west" in (a, b) else (16, 16 + w)
        z = (-w, 0) if "north" in (a, b) else (16, 16 + w)
        faces = [f for f in (a, b, "up", "down")]
        out.append(box((x[0], lo, z[0]), (x[1], hi, z[1]), OVERHANG_TEX, faces))
    return out


def core(base=False):
    """The capital's full block: capital sides, its top, the pillar end underneath; all faces cull. The base's (#364)
    is the same upside down: the pillar end on top, the capital's top texture underneath."""
    tex = {"side": "#side", "up": "#end", "down": "#top"} if base else {"side": "#side", "up": "#top", "down": "#end"}
    return [box((0, 0, 0), (16, 16, 16), tex, ("down", "up") + SIDES, cull=("down", "up") + SIDES)]


CORNERS = (("north", "west"), ("north", "east"), ("south", "east"), ("south", "west"))


def pillar_elements(part):
    """The pillar standing (axis y) as part single / bottom / middle / top: the cap texture where a run ends (flipped
    for the bottom end), the plain shaft elsewhere. The single pillar is two halves, a cap at each end."""
    ends = {"down": "#end", "up": "#end"}

    def el(y0, y1, uv_v, side):
        e = {"from": [0, y0, 0], "to": [16, y1, 16], "faces": {}}
        for f in SIDES:
            e["faces"][f] = {"uv": [0, uv_v[0], 16, uv_v[1]], "texture": side, "cullface": f}
        if y0 == 0:
            e["faces"]["down"] = {"uv": [0, 0, 16, 16], "texture": ends["down"], "cullface": "down"}
        if y1 == 16:
            e["faces"]["up"] = {"uv": [0, 0, 16, 16], "texture": ends["up"], "cullface": "up"}
        return e
    if part == "middle":
        return [el(0, 16, (0, 16), "#side")]
    if part == "top":
        return [el(0, 16, (0, 16), "#cap")]
    if part == "bottom":
        return [el(0, 16, (16, 0), "#cap")]
    return [el(0, 8, (8, 0), "#cap"), el(8, 16, (0, 8), "#cap")]


# ---------------------------------------------------------------- standalone: textures only
def save_all(scale):
    """Writes every pillar and capital texture at `scale` (16x into the mod, above into the HD pack source)."""
    n = 0
    for t in TIERS:
        for k, c in textures(t, scale).items():
            path = os.path.join(H.tex_dir(scale, "block", "deco"), f"{k}_{t}.png")
            os.makedirs(os.path.dirname(path), exist_ok=True)
            c.save(path)
            n += 1
    return n


if __name__ == "__main__":
    print("pillar textures at scale %d: %d" % (H.scale_arg(), save_all(H.scale_arg())))
