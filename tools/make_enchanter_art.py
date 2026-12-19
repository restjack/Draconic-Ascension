"""Draconic Enchanter (#422; Drake #602): its textures at any scale, its models, block states and item models.

python -I tools/make_enchanter_art.py            16x textures into the mod, plus the models, states and item models
python -I tools/make_enchanter_art.py --scale N  the same textures at N x 16 into the HD pack source (2: src/hdpack, 4: src/hdpack64)

All DA's own art, drawn by script in the deco look (tools/deco_hd.py: the graphite grain, frame, bevel and tier
colours of the stone set, like the Launch Pad script). No pixels from DE or any other pack; no Pillow.

Textures (textures/block/enchanter/), per tier t (drake, wyvern, draconic, chaotic):
  top_<t>    a framed graphite plate with a rune ring in the tier colour round a bright centre, tier studs in the corners
  side_<t>   graphite with a lit lip, an open book drawn in the tier colour, and the tier stripe above a dark foot
  bottom     one shared underside
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import hdkit as H  # noqa: E402
import deco_hd as D  # noqa: E402

TIERS = ["drake", "wyvern", "draconic", "chaotic"]  # #602: Drake in the deco Drake blue 0x48B8FF
GRAPH, GBASE, EDGE, WHITE = D.GRAPH, D.GBASE, D.EDGE, D.WHITE
C = D.C
MOD = "draconicascension"


def colour(t):
    return D.TIERS[t]


def top(t, s):
    c = D.grain(H.Canvas(16, 16, s), GRAPH, "ench" + t)
    D.frame(c, 0, 0, 15, 15, EDGE)
    D.bevel(c, 1, 1, 14, 14, GBASE)
    a = colour(t)
    for cx, cy in ((2.0, 2.0), (13.0, 2.0), (13.0, 13.0), (2.0, 13.0)):
        if s == 1:
            c.put(int(cx), int(cy), C(a, 0.75))
        else:
            c.gem(cx + 0.5, cy + 0.5, 0.7, C(a, 0.85), glow=False)
    if s == 1:
        ring = [(6, 3), (7, 3), (8, 3), (9, 3), (10, 4), (11, 5), (12, 6), (12, 7), (12, 8), (12, 9), (11, 10), (10, 11),
                (9, 12), (8, 12), (7, 12), (6, 12), (5, 11), (4, 10), (3, 9), (3, 8), (3, 7), (3, 6), (4, 5), (5, 4)]
        for X, Y in ring:
            c.put(X, Y, C(a, 0.95))
        for X, Y in ((7, 5), (8, 10), (5, 8), (10, 7)):  # four rune marks inside the ring
            c.put(X, Y, C(a, 0.7))
        for X, Y in ((7, 7), (8, 7), (7, 8), (8, 8)):
            c.put(X, Y, H.mix(a, WHITE, 0.5))
    else:
        c.ring(8.0, 8.0, 4.0, 5.0, C(a, 0.95))
        c.ring(8.0, 8.0, 2.6, 2.9, C(a, 0.55))
        for x0, y0, x1, y1 in ((8.0, 3.2, 8.0, 4.6), (8.0, 11.4, 8.0, 12.8), (3.2, 8.0, 4.6, 8.0), (11.4, 8.0, 12.8, 8.0)):
            c.line(x0, y0, x1, y1, 0.6, H.mix(a, WHITE, 0.3))
        c.disc(8.0, 8.0, 1.6, H.mix(a, WHITE, 0.45))
        c.disc(7.7, 7.7, 0.6, H.mix(a, WHITE, 0.85))
    return c


def side(t, s):
    c = D.grain(H.Canvas(16, 16, s), GRAPH, "enchs" + t)
    D.frame(c, 0, 0, 15, 15, EDGE)
    D.row(c, 1, 14, 1, C(GBASE, 1.3), 1.15, 0.95)
    a = colour(t)
    D.row(c, 1, 14, 13, a, 1.25, 0.8)
    D.row(c, 1, 14, 14, EDGE, 1.2, 0.9)
    page = H.mix(a, WHITE, 0.55)
    if s == 1:
        # an open book: pages over a cover in the tier colour, the spine dipping in the middle
        for X in range(3, 13):
            c.put(X, 10, C(a, 0.9))
        for Y in range(6, 11):
            c.put(3, Y, C(a, 0.9))
            c.put(12, Y, C(a, 0.9))
        for X in list(range(4, 7)) + list(range(9, 12)):
            for Y in range(5, 10):
                c.put(X, Y, page)
        for Y in range(6, 10):
            c.put(7, Y, page)
            c.put(8, Y, page)
        for Y in range(6, 11):
            c.put(7 if Y % 2 else 8, Y, C(a, 0.6))
        for X in (5, 10):
            c.put(X, 7, C(a, 0.7))
            c.put(X, 8, C(a, 0.7))
    else:
        c.polygon([(4.0, 5.6), (7.9, 7.0), (7.9, 11.2), (4.0, 9.8)], C(a, 0.9))
        c.polygon([(12.0, 5.6), (8.1, 7.0), (8.1, 11.2), (12.0, 9.8)], C(a, 0.9))
        c.polygon([(4.6, 6.2), (7.6, 7.3), (7.6, 10.4), (4.6, 9.3)], page)
        c.polygon([(11.4, 6.2), (8.4, 7.3), (8.4, 10.4), (11.4, 9.3)], page)
        for k in range(3):
            y = 7.4 + k * 0.9
            c.line(5.2, y - 0.4 + 0.0, 7.0, y + 0.25, 0.25, C(a, 0.55))
            c.line(9.0, y + 0.25, 10.8, y - 0.4, 0.25, C(a, 0.55))
        c.line(8.0, 6.8, 8.0, 11.3, 0.4, C(a, 0.45))
    return c


def bottom(s):
    c = D.grain(H.Canvas(16, 16, s), GRAPH, "enchb")
    D.frame(c, 0, 0, 15, 15, EDGE)
    return c


def save_textures(scale):
    d = H.tex_dir(scale, "block", "enchanter")
    os.makedirs(d, exist_ok=True)
    n = 0
    for t in TIERS:
        top(t, scale).save(os.path.join(d, f"top_{t}.png"))
        side(t, scale).save(os.path.join(d, f"side_{t}.png"))
        n += 2
    bottom(scale).save(os.path.join(d, "bottom.png"))
    return n + 1


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def write_models():
    a = H.MOD_ASSETS
    for t in TIERS:
        write_json(os.path.join(a, "models", "block", "enchanter", f"{t}.json"), {
            "parent": "minecraft:block/cube_bottom_top",
            "textures": {"top": f"{MOD}:block/enchanter/top_{t}", "side": f"{MOD}:block/enchanter/side_{t}",
                         "bottom": f"{MOD}:block/enchanter/bottom", "particle": f"{MOD}:block/enchanter/side_{t}"}})
        write_json(os.path.join(a, "blockstates", f"{t}_enchanter.json"),
                   {"variants": {"": {"model": f"{MOD}:block/enchanter/{t}"}}})
        write_json(os.path.join(a, "items", f"{t}_enchanter.json"),
                   {"model": {"type": "minecraft:model", "model": f"{MOD}:block/enchanter/{t}"}})


if __name__ == "__main__":
    sc = H.scale_arg()
    print("enchanter textures at scale %d: %d" % (sc, save_textures(sc)))
    if sc == 1:
        write_models()
        print("models, block states and item models written")
