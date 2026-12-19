"""Disenchanters (#499; Drake #602): their textures at any scale, their models, block states and item models, and a preview sheet.

python -I tools/make_disenchanters.py            16x textures into the mod, plus the models, states and item models
python -I tools/make_disenchanters.py --scale N  the same textures at N x 16 into the HD pack source (2: src/hdpack, 4: src/hdpack64)
python -I tools/make_disenchanters.py --preview DIR   a preview sheet there instead (not shipped)

All DA's own art, drawn by script in the deco look (tools/deco_hd.py: the graphite grain, frame, bevel and tier
colours of the stone set, like make_repair_stations.py, whose base and bolts it shares). No pixels from DE or any other
pack; no Pillow.

Textures (textures/block/disenchanter/), per tier t (drake, wyvern, draconic, chaotic):
  top_<t>     the work face: an open book in a sunken bed, a glyph lifting off its pages in the tier colour, tier studs
              in the corners
  side_<t>    a steel plate with a sunken window: three glyph bars rising to a book band, lit in the tier colour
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
TIERS = ["drake", "wyvern", "draconic", "chaotic"]  # #602: Drake in the deco Drake blue 0x48B8FF
GRAPH, GBASE, EDGE, WHITE = D.GRAPH, D.GBASE, D.EDGE, D.WHITE
C = D.C
MOD = "draconicascension"
FAMILY = "disenchanter"
PAPER = (222, 214, 196)


def base(t, s, seed):
    """Graphite with the deco frame and bevel."""
    c = D.grain(H.Canvas(16, 16, s), GRAPH, seed + t)
    D.frame(c, 0, 0, 15, 15, EDGE)
    D.bevel(c, 1, 1, 14, 14, GBASE)
    return c


def top(t, s):
    """The work face: a sunken bed, an open book (two pages and a spine), a glyph lifting off it, tier studs."""
    c = base(t, s, "dis_t")
    c.shade_rect(2, 2, 13, 13, 0.78)
    if s > 1:
        c.bevel(2, 2, 13, 13, C(GBASE, 0.6), C(GBASE, 1.25))
    a = TIER_COLOURS[t]
    for cx, cy in ((1.5, 1.5), (14.5, 1.5), (14.5, 14.5), (1.5, 14.5)):
        c.gem(cx, cy, 0.65 if s > 1 else 0.55, C(a, 0.85), glow=False)
    # the book: its cover in the tier colour, two pages, a dark spine
    c.polygon([(3.0, 9.0), (8.0, 8.2), (13.0, 9.0), (13.0, 12.6), (8.0, 12.0), (3.0, 12.6)], C(a, 0.55))
    c.polygon([(3.6, 8.8), (7.8, 8.2), (7.8, 11.6), (3.6, 12.0)], H.shade(PAPER, 0.92))
    c.polygon([(8.2, 8.2), (12.4, 8.8), (12.4, 12.0), (8.2, 11.6)], H.shade(PAPER, 0.82))
    c.line(8.0, 8.2, 8.0, 11.8, 0.4, C(GBASE, 0.6))
    for y in (9.4, 10.4):  # lines of text
        c.line(4.4, y, 7.2, y - 0.2, 0.3, H.shade(PAPER, 0.6))
        c.line(8.8, y - 0.2, 11.6, y, 0.3, H.shade(PAPER, 0.55))
    # the glyph lifting off the pages: a small diamond rune over an upward stroke, lit in the tier colour
    lit = H.mix(a, WHITE, 0.55)
    c.line(8.0, 7.6, 8.0, 5.2, 0.5, C(a, 0.9))
    c.polygon([(8.0, 2.6), (9.4, 4.0), (8.0, 5.4), (6.6, 4.0)], C(a, 0.95))
    c.polygon([(8.0, 3.3), (8.7, 4.0), (8.0, 4.7), (7.3, 4.0)], lit)
    for x, y in ((5.6, 6.2), (10.4, 6.0)):  # two sparks beside it
        c.line(x - 0.6, y, x + 0.6, y, 0.35, lit)
        c.line(x, y - 0.6, x, y + 0.6, 0.35, lit)
    if s > 1:
        c.disc(8.0, 4.0, 0.35, H.rgba(WHITE, 230))
    return c


def side(t, s):
    """The side: a sunken window with three glyph bars rising to a book band, four bolts."""
    c = base(t, s, "dis_s")
    a = TIER_COLOURS[t]
    c.shade_rect(5, 2, 10, 13, 0.6)  # the window
    if s > 1:
        c.bevel(5, 2, 10, 13, C(GBASE, 0.5), C(GBASE, 1.3))
    for i, y in enumerate((10.4, 7.6, 4.8)):  # glyph bars, brighter as they rise
        c.rect(6.2, y, 8.8, y + 1.0, C(a, 0.55 + 0.15 * i))
        if s > 1:
            c.line(6.3, y + 0.15, 8.7, y + 0.15, 0.3, H.mix(a, WHITE, 0.35))
    c.rect(5.6, 12.0, 9.4, 12.8, H.shade(PAPER, 0.7))  # the book band at the foot
    for cx, cy in ((2.8, 3.5), (13.2, 3.5), (2.8, 12.5), (13.2, 12.5)):
        c.bolt(cx, cy, 0.9, C(GBASE, 1.7))
    c.line(2.8, 6.0, 2.8, 10.0, 0.6, C(a, 0.7))  # tier lines beside the window
    c.line(13.2, 6.0, 13.2, 10.0, 0.6, C(a, 0.7))
    return c


def bottom(s):
    c = D.grain(H.Canvas(16, 16, s), GRAPH, "disb")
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
        variants = {f"active={x}": {"model": m} for x in ("false", "true")}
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
    path = os.path.join(out_dir, "disenchanters_preview.png")
    sheet.save(path)
    return path


if __name__ == "__main__":
    if "--preview" in sys.argv:
        print(preview(sys.argv[sys.argv.index("--preview") + 1]))
    else:
        sc = H.scale_arg()
        print("disenchanter textures at scale %d: %d" % (sc, save_textures(sc)))
        if sc == 1:
            write_models()
            print("models, block states and item models written")
