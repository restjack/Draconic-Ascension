"""Repair Stations (#421; Drake #602): their textures at any scale, their models, block states and item models, and a preview sheet.

python -I tools/make_repair_stations.py            16x textures into the mod, plus the models, states and item models
python -I tools/make_repair_stations.py --scale N  the same textures at N x 16 into the HD pack source (2: src/hdpack, 4: src/hdpack64)
python -I tools/make_repair_stations.py --preview DIR   a preview sheet there instead (not shipped)

All DA's own art, drawn by script in the deco look (tools/deco_hd.py: the graphite grain, frame, bevel and tier
colours of the stone set, like make_elevators.py). No pixels from DE or any other pack; no Pillow.

Textures (textures/block/repair_station/), per tier t (drake, wyvern, draconic, chaotic):
  top_<t>     the work face: a sunken bed with an anvil in the tier colour, a spark over its horn, tier studs in the
              corners
  side_<t>    a steel plate with a sunken energy gauge across it, lit in the tier colour, bolts in the corners
  bottom      one shared underside
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import hdkit as H  # noqa: E402
import deco_hd as D  # noqa: E402

TIER_COLOURS = dict(D.TIERS)
TIERS = ["drake", "wyvern", "draconic", "chaotic"]
GRAPH, GBASE, EDGE, WHITE = D.GRAPH, D.GBASE, D.EDGE, D.WHITE
C = D.C
MOD = "draconicascension"
FAMILY = "repair_station"


def base(t, s, seed):
    """Graphite with the deco frame and bevel."""
    c = D.grain(H.Canvas(16, 16, s), GRAPH, seed + t)
    D.frame(c, 0, 0, 15, 15, EDGE)
    D.bevel(c, 1, 1, 14, 14, GBASE)
    return c


# the anvil seen from above, in logical units: the face with its horn to the left
ANVIL = [(3.4, 5.6), (5.4, 5.0), (12.6, 5.0), (12.6, 8.6), (11.2, 8.6), (11.2, 10.0), (12.4, 11.0), (5.6, 11.0),
         (6.8, 10.0), (6.8, 8.6), (5.4, 8.6), (5.4, 7.4)]


def top(t, s):
    """The work face: a sunken bed, an anvil in the tier colour lit from the top left, a spark over its horn."""
    c = base(t, s, "rep_t")
    c.shade_rect(2, 2, 13, 13, 0.78)
    if s > 1:
        c.bevel(2, 2, 13, 13, C(GBASE, 0.6), C(GBASE, 1.25))
    a = TIER_COLOURS[t]
    for cx, cy in ((1.5, 1.5), (14.5, 1.5), (14.5, 14.5), (1.5, 14.5)):
        c.gem(cx, cy, 0.65 if s > 1 else 0.55, C(a, 0.85), glow=False)
    c.polygon([(x + 0.3, y + 0.4) for x, y in ANVIL], H.rgba((0, 0, 0), 120))  # its shadow
    c.polygon(ANVIL, C(a, 0.62))
    c.polygon([(5.6, 5.4), (12.2, 5.4), (12.2, 8.2), (5.6, 8.2)], C(a, 0.92))  # the face
    c.line(5.8, 5.6, 12.0, 5.6, 0.5, H.mix(a, WHITE, 0.55))  # its lit edge
    c.polygon([(3.8, 5.8), (5.6, 5.4), (5.6, 7.2)], C(a, 0.8))  # the horn
    # the spark: a small four-point star over the horn
    sp = H.mix(a, WHITE, 0.7)
    c.line(3.6, 2.6, 3.6, 4.6, 0.5, sp)
    c.line(2.6, 3.6, 4.6, 3.6, 0.5, sp)
    if s > 1:
        c.disc(3.6, 3.6, 0.45, H.rgba(WHITE, 230))
    return c


def side(t, s):
    """The side: a sunken energy gauge across the middle, lit in the tier colour, and four bolts."""
    c = base(t, s, "rep_s")
    a = TIER_COLOURS[t]
    c.shade_rect(2, 6, 13, 9, 0.6)  # the gauge slot
    if s > 1:
        c.bevel(2, 6, 13, 9, C(GBASE, 0.5), C(GBASE, 1.3))
    for i in range(5):  # five cells, lit from the left: energy going in
        x0 = 3 + i * 2.1
        c.rect(x0, 7, x0 + 1.2, 8, C(a, 0.55 + 0.1 * i))
        if s > 1:
            c.line(x0 + 0.1, 7.15, x0 + 1.9, 7.15, 0.35, H.mix(a, WHITE, 0.35))
    for cx, cy in ((3.5, 3.5), (12.5, 3.5), (3.5, 12.5), (12.5, 12.5)):
        c.bolt(cx, cy, 0.9, C(GBASE, 1.7))
    c.line(4.5, 11.0, 11.5, 11.0, 0.6, C(a, 0.7))  # the tier line under the gauge
    return c


def bottom(s):
    c = D.grain(H.Canvas(16, 16, s), GRAPH, "repb")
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
        variants = {f"active={x},done={y}": {"model": m} for x in ("false", "true") for y in ("false", "true")}
        write_json(os.path.join(a, "blockstates", f"{t}_{FAMILY}.json"), {"variants": variants})
        write_json(os.path.join(a, "items", f"{t}_{FAMILY}.json"), {"model": {"type": "minecraft:model", "model": m}})


# ---------------------------------------------------------------- preview sheet (for the hub; not shipped)
def preview(out_dir, s=4):
    """Per tier a row: top and side at 64x, then top and side at 16x shown 64 px."""
    gap, cell = 4, 16 * s

    def up(c):
        o = H.Canvas(16, 16, s)
        for Y in range(o.H):
            for X in range(o.W):
                o.put(X, Y, c.get(X * c.W // o.W, Y * c.H // o.H))
        return o
    rows = [[top(t, 4), side(t, 4), up(top(t, 1)), up(side(t, 1))] for t in TIERS]
    W = gap + len(rows[0]) * (cell + gap)
    Hh = gap + len(rows) * (cell + gap)
    sheet = H.Canvas(W, Hh, 1, (20, 18, 28, 255))
    for j, row_ in enumerate(rows):
        for i, c in enumerate(row_):
            for Y in range(c.H):
                for X in range(c.W):
                    p = c.get(X, Y)
                    if p[3]:
                        sheet.put(gap + i * (cell + gap) + X, gap + j * (cell + gap) + Y, p)
    os.makedirs(out_dir, exist_ok=True)
    path = os.path.join(out_dir, "repair_stations_preview.png")
    sheet.save(path)
    return path


if __name__ == "__main__":
    if "--preview" in sys.argv:
        print(preview(sys.argv[sys.argv.index("--preview") + 1]))
    else:
        sc = H.scale_arg()
        print("repair station textures at scale %d: %d" % (sc, save_textures(sc)))
        if sc == 1:
            write_models()
            print("models, block states and item models written")
