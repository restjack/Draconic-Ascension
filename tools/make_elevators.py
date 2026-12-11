"""Elevator Crystals (#358): their textures at any scale, their models, block states and item models, and a preview sheet.

python -I tools/make_elevators.py            16x textures into the mod, plus the models, states and item models
python -I tools/make_elevators.py --scale N  the same textures at N x 16 into the HD pack source (2: src/hdpack, 4: src/hdpack64)
python -I tools/make_elevators.py --preview DIR   a preview sheet there instead (not shipped)

All DA's own art, drawn by script in the deco look (tools/deco_hd.py: the graphite grain, frame, bevel and tier
colours of the stone set, like make_launch_pads.py). No pixels from DE or any other pack; no Pillow.

Textures (textures/block/elevator_crystal/), per tier t (drake, wyvern, draconic, chaotic, creative):
  top_<t>     the face you stand on: a sunken field with a ring and a cut crystal in the middle, tier studs in the
              corners
  side_<t>    a tall crystal in a sunken slot, an arrow up in its top half and an arrow down in its bottom half
  bottom      one shared underside
Creative uses the four tier colours in turn.
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import hdkit as H  # noqa: E402
import deco_hd as D  # noqa: E402

TIER_COLOURS = dict(D.TIERS)
ORDER = list(D.TIERS)  # drake, wyvern, draconic, chaotic
TIERS = ORDER + ["creative"]
GRAPH, GBASE, EDGE, WHITE = D.GRAPH, D.GBASE, D.EDGE, D.WHITE
C = D.C
MOD = "draconicascension"
FAMILY = "elevator_crystal"


def colour(t, i=0):
    """The accent of tier t; Creative takes the tier colours in turn (i picks one)."""
    return TIER_COLOURS[t] if t in TIER_COLOURS else TIER_COLOURS[ORDER[i % len(ORDER)]]


def base(t, s, seed):
    """Graphite with the deco frame and bevel."""
    c = D.grain(H.Canvas(16, 16, s), GRAPH, seed + t)
    D.frame(c, 0, 0, 15, 15, EDGE)
    D.bevel(c, 1, 1, 14, 14, GBASE)
    return c


# 16x pixel art of the side crystal: a tall diamond, cols 5-10, rows 2-13 (row: first col, last col)
SIDE_ROWS = {2: (7, 8), 3: (7, 8), 4: (6, 9), 5: (6, 9), 6: (5, 10), 7: (5, 10), 8: (5, 10), 9: (5, 10),
             10: (6, 9), 11: (6, 9), 12: (7, 8), 13: (7, 8)}
# the arrows inside it at 16x: up in rows 4-6, down in rows 9-11
UP_16 = ((7, 4), (8, 4), (6, 5), (9, 5), (7, 5), (8, 5))
DOWN_16 = ((6, 10), (9, 10), (7, 10), (8, 10), (7, 11), (8, 11))


def side(t, s):
    """The side: a tall crystal in a sunken slot; up arrow in its top half, down arrow in its bottom half."""
    c = base(t, s, "elev_s")
    c.shade_rect(4, 1, 11, 14, 0.72)  # the slot
    if s > 1:
        c.bevel(4, 1, 11, 14, C(GBASE, 0.55), C(GBASE, 1.25))
    top_col, bot_col = colour(t, 0), colour(t, 2 if t == "creative" else 0)
    if s == 1:
        for y, (x0, x1) in SIDE_ROWS.items():
            a = top_col if y < 8 else bot_col
            for x in range(x0, x1 + 1):
                edge = x in (x0, x1)
                c.put(x, y, C(a, 0.6 if edge else (0.95 if x < 8 else 0.8)))
        for X, Y in UP_16:
            c.put(X, Y, H.mix(top_col, WHITE, 0.55))
        for X, Y in DOWN_16:
            c.put(X, Y, H.mix(bot_col, WHITE, 0.55))
        return c
    # the crystal: a dark rim, then the body lit on the left, in two halves for Creative
    rim = [(7.5, 1.6), (11.1, 6.2), (11.1, 9.8), (7.5, 14.4), (3.9, 9.8), (3.9, 6.2)]
    body = [(7.5, 2.3), (10.4, 6.4), (10.4, 9.6), (7.5, 13.7), (4.6, 9.6), (4.6, 6.4)]
    c.polygon([(x + 0.5, y) for x, y in rim], C(top_col, 0.45))
    c.polygon([(x + 0.5, y) for x, y in body], C(top_col, 0.85))
    if t == "creative":
        c.polygon([(5.1, 8.0), (10.9, 8.0), (10.9, 10.1), (8.0, 14.2), (5.1, 10.1)], C(bot_col, 0.85))
    c.polygon([(8.0, 2.6), (8.0, 13.4), (5.2, 9.5), (5.2, 6.5)], H.rgba(WHITE, 40))  # the lit left facet
    c.line(5.4, 8.0, 10.6, 8.0, 0.25, H.rgba(WHITE, 60))  # the girdle
    w = 0.9 if s == 2 else 0.8
    for y0, d, col in ((6.4, -1, top_col), (9.6, 1, bot_col)):  # up arrow, then down arrow
        tip = y0 + d * 1.6
        c.line(6.3, y0, 8.0, tip, w, H.mix(col, WHITE, 0.6))
        c.line(8.0, tip, 9.7, y0, w, H.mix(col, WHITE, 0.6))
    return c


def top(t, s):
    """The face you stand on: a sunken round field, a ring and a cut crystal in the middle, tier studs in the corners."""
    c = base(t, s, "elev_t")
    c.shade_rect(3, 3, 12, 12, 0.8)
    if s > 1:
        c.bevel(3, 3, 12, 12, C(GBASE, 0.6), C(GBASE, 1.25))
    for i, (cx, cy) in enumerate(((2.0, 2.0), (13.0, 2.0), (13.0, 13.0), (2.0, 13.0))):
        if s == 1:
            c.put(int(cx), int(cy), C(colour(t, i), 0.75))
        else:
            c.gem(cx + 0.5, cy + 0.5, 0.7, C(colour(t, i), 0.85), glow=False)
    a = colour(t, 0)
    if s == 1:
        for X, Y in ((6, 4), (7, 4), (8, 4), (9, 4), (10, 5), (11, 6), (11, 7), (11, 8), (11, 9), (10, 10), (9, 11),
                     (8, 11), (7, 11), (6, 11), (5, 10), (4, 9), (4, 8), (4, 7), (4, 6), (5, 5)):
            c.put(X, Y, C(colour(t, (X >= 8) + 2 * (Y >= 8)) if t == "creative" else a, 0.9))
        for X, Y in ((7, 6), (8, 6), (6, 7), (9, 7), (6, 8), (9, 8), (7, 9), (8, 9)):
            c.put(X, Y, C(a, 0.75))
        for X, Y in ((7, 7), (8, 7), (7, 8), (8, 8)):
            c.put(X, Y, H.mix(a, WHITE, 0.45 if (X, Y) != (7, 7) else 0.75))
        return c
    if t == "creative":
        for i in range(4):
            c.shape(lambda u, v, q=i: 3.4 ** 2 <= (u - 8.0) ** 2 + (v - 8.0) ** 2 <= 4.4 ** 2
                    and ((u >= 8.0) == (q in (1, 2))) and ((v >= 8.0) == (q in (2, 3))), C(colour(t, i), 0.9),
                    (3, 3, 13, 13))
    else:
        c.ring(8.0, 8.0, 3.4, 4.4, C(a, 0.9))
    # the cut crystal: an eight-sided stone with a lit top-left
    oct_ = [(6.6, 5.6), (9.4, 5.6), (10.4, 6.6), (10.4, 9.4), (9.4, 10.4), (6.6, 10.4), (5.6, 9.4), (5.6, 6.6)]
    c.polygon(oct_, C(a, 0.55))
    c.polygon([(x * 0.8 + 1.6, y * 0.8 + 1.6) for x, y in oct_], C(a, 0.95))
    c.polygon([(6.9, 6.5), (8.0, 6.5), (8.0, 8.0), (6.5, 8.0), (6.5, 6.9)], H.mix(a, WHITE, 0.55))
    c.disc(7.0, 7.0, 0.35, H.rgba(WHITE, 220))
    return c


def bottom(s):
    c = D.grain(H.Canvas(16, 16, s), GRAPH, "elevb")
    D.frame(c, 0, 0, 15, 15, EDGE)
    return c


def tex_dir(scale):
    return H.tex_dir(scale, "block", FAMILY)


def save_textures(scale):
    d = tex_dir(scale)
    os.makedirs(d, exist_ok=True)
    n = 0
    for t in TIERS:
        top(t, scale).save(os.path.join(d, f"top_{t}.png"))
        side(t, scale).save(os.path.join(d, f"side_{t}.png"))
        n += 2
    bottom(scale).save(os.path.join(d, "bottom.png"))
    return n + 1


# ---------------------------------------------------------------- models, block states, item models (16x run only)
def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def write_models():
    a = H.MOD_ASSETS
    for t in TIERS:
        m = f"{MOD}:block/{FAMILY}/{t}"
        write_json(os.path.join(a, "models", "block", FAMILY, f"{t}.json"),
                   {"parent": "minecraft:block/cube_bottom_top",
                    "textures": {"top": f"{MOD}:block/{FAMILY}/top_{t}", "side": f"{MOD}:block/{FAMILY}/side_{t}",
                                 "bottom": f"{MOD}:block/{FAMILY}/bottom", "particle": f"{MOD}:block/{FAMILY}/side_{t}"}})
        write_json(os.path.join(a, "blockstates", f"{t}_{FAMILY}.json"), {"variants": {"": {"model": m}}})
        write_json(os.path.join(a, "items", f"{t}_{FAMILY}.json"), {"model": {"type": "minecraft:model", "model": m}})


# ---------------------------------------------------------------- preview sheet (for the hub; not shipped)
def iso(t, s, scale_px=2):
    """A rough tilted view of the block: its top squashed to half height over its side, for the sheet only."""
    tp, sd = top(t, s), side(t, s)
    W = 16 * s * scale_px
    out = H.Canvas(16 * scale_px, 16 * scale_px * 3 // 2, s, (0, 0, 0, 0))
    th = W // 2
    for Y in range(th):
        for X in range(W):
            out.put(X, Y, tp.get(X * tp.W // W, Y * tp.H // th))
    for Y in range(W):
        for X in range(W):
            out.put(X, th + Y, H.shade(sd.get(X * sd.W // W, Y * sd.H // W), 0.8))
    return out


def preview(out_dir, s=4):
    """Per tier a row: top and side at 64x, then the top and side at 16x and 32x (each shown 64 px), then a tilted view."""
    gap, cell = 4, 16 * s

    def up(c):
        o = H.Canvas(16, 16, s)
        for Y in range(o.H):
            for X in range(o.W):
                o.put(X, Y, c.get(X * c.W // o.W, Y * c.H // o.H))
        return o
    rows = [[top(t, 4), side(t, 4), up(top(t, 1)), up(side(t, 1)), up(top(t, 2)), up(side(t, 2))] for t in TIERS]
    tilted = [iso(t, 2) for t in TIERS]
    cols = len(rows[0])
    row_h = max(cell, tilted[0].H)
    W = gap + cols * (cell + gap) + tilted[0].W + gap
    Hh = gap + len(rows) * (row_h + gap)
    sheet = H.Canvas(W, Hh, 1, (20, 18, 28, 255))

    def put(c, ox, oy):
        for Y in range(c.H):
            for X in range(c.W):
                p = c.get(X, Y)
                if p[3]:
                    sheet.put(ox + X, oy + Y, p)
    for j, row_ in enumerate(rows):
        for i, c in enumerate(row_):
            put(c, gap + i * (cell + gap), gap + j * (row_h + gap))
        put(tilted[j], gap + cols * (cell + gap), gap + j * (row_h + gap))
    os.makedirs(out_dir, exist_ok=True)
    path = os.path.join(out_dir, "elevator_crystals_preview.png")
    sheet.save(path)
    return path


if __name__ == "__main__":
    if "--preview" in sys.argv:
        print(preview(sys.argv[sys.argv.index("--preview") + 1]))
    else:
        sc = H.scale_arg()
        print("elevator crystal textures at scale %d: %d" % (sc, save_textures(sc)))
        if sc == 1:
            write_models()
            print("models, block states and item models written")
