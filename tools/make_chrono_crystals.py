"""Chrono Crystals (#512): their block textures at any scale.

python -I tools/make_chrono_crystals.py            16x textures into the mod
python -I tools/make_chrono_crystals.py --scale N  the same textures at N x 16 into the HD pack source (2: src/hdpack, 4: src/hdpack64)

All DA's own art, drawn by script in the deco look (tools/deco_hd.py: the graphite grain, frame, bevel and tier
colours of the stone set, like make_elevators.py). No pixels from DE or any other pack; no Pillow. The models, block
states and item models are hand-written JSON (the field crystal slab plus the chrono_crystal item layer).

Textures (textures/block/chrono_crystal/), per tier t (drake, wyvern, draconic, chaotic, creative):
  top_<t>     the slab top: a sunken clock face with twelve tier-coloured marks round its edge
  side_<t>    the slab side (only rows 11-15 show): a tier stripe with tick marks
  bottom      one shared underside
Creative uses the four tier colours in turn.
"""
import math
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
FAMILY = "chrono_crystal"


def colour(t, i=0):
    """The accent of tier t; Creative takes the tier colours in turn (i picks one)."""
    return TIER_COLOURS[t] if t in TIER_COLOURS else TIER_COLOURS[ORDER[i % len(ORDER)]]


def base(t, s, seed):
    """Graphite with the deco frame and bevel."""
    c = D.grain(H.Canvas(16, 16, s), GRAPH, seed + t)
    D.frame(c, 0, 0, 15, 15, EDGE)
    D.bevel(c, 1, 1, 14, 14, GBASE)
    return c


# 16x clock marks: twelve points round a circle of radius 5.5 about (7.5, 7.5)
MARKS_16 = [(int(round(7.5 + 5.5 * math.sin(k * math.pi / 6))), int(round(7.5 - 5.5 * math.cos(k * math.pi / 6))))
            for k in range(12)]


def top(t, s):
    """The slab top: a sunken round face, twelve marks (the four quarter marks brighter) and a faint inner ring."""
    c = base(t, s, "chrono_t")
    if s == 1:
        for y in range(16):
            for x in range(16):
                if (x - 7.5) ** 2 + (y - 7.5) ** 2 <= 6.2 ** 2:
                    c.put(x, y, H.shade(c.get(x, y), 0.78))
        for k, (x, y) in enumerate(MARKS_16):
            col = colour(t, k // 3)
            c.put(x, y, H.mix(col, WHITE, 0.4) if k % 3 == 0 else C(col, 0.8))
        return c
    c.shape(lambda u, v: (u - 8.0) ** 2 + (v - 8.0) ** 2 <= 6.4 ** 2, H.rgba((0, 0, 0), 70), (1, 1, 15, 15))
    c.ring(8.0, 8.0, 6.1, 6.5, C(GBASE, 0.55))
    for k in range(12):
        a = k * math.pi / 6
        col = colour(t, k // 3)
        r0 = 4.4 if k % 3 == 0 else 4.9
        x0, y0 = 8.0 + r0 * math.sin(a), 8.0 - r0 * math.cos(a)
        x1, y1 = 8.0 + 5.7 * math.sin(a), 8.0 - 5.7 * math.cos(a)
        c.line(x0, y0, x1, y1, 0.8 if k % 3 == 0 else 0.55,
               H.mix(col, WHITE, 0.45) if k % 3 == 0 else C(col, 0.85))
    c.ring(8.0, 8.0, 3.1, 3.35, H.rgba(C(colour(t, 0), 0.7), 150))
    return c


def side(t, s):
    """The slab side: rows 11-15 show. A sunken tier stripe on row 13 with tick marks, frame and bevel round it."""
    c = base(t, s, "chrono_s")
    c.shade_rect(1, 12, 14, 14, 0.75)
    for x in range(2, 14):
        col = colour(t, (x - 2) // 3)
        if s == 1:
            c.put(x, 13, C(col, 0.95 if x % 3 == 2 else 0.7))
        else:
            D.row(c, x, x, 13, C(col, 0.95 if x % 3 == 2 else 0.7))
    if s > 1:
        for x in range(2, 14, 3):
            c.line(x + 0.5, 12.2, x + 0.5, 12.9, 0.35, H.mix(colour(t, (x - 2) // 3), WHITE, 0.5))
    return c


def bottom(s):
    c = D.grain(H.Canvas(16, 16, s), GRAPH, "chronob")
    D.frame(c, 0, 0, 15, 15, EDGE)
    return c


def save_textures(scale):
    d = H.tex_dir(scale, "block", FAMILY)
    os.makedirs(d, exist_ok=True)
    n = 0
    for t in TIERS:
        top(t, scale).save(os.path.join(d, f"top_{t}.png"))
        side(t, scale).save(os.path.join(d, f"side_{t}.png"))
        n += 2
    bottom(scale).save(os.path.join(d, "bottom.png"))
    return n + 1


if __name__ == "__main__":
    sc = H.scale_arg()
    print("chrono crystal textures at scale %d: %d" % (sc, save_textures(sc)))
