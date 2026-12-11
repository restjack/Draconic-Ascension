"""Glyph Tiles (#356): their textures, at any scale, and a preview sheet.

Used by tools/make_deco_blocks.py (the 16x textures, then the models, blockstates and data) and by tools/deco_hd.py (the
same textures at 32x and 64x for the HD packs). Standalone: python -I tools/make_deco_glyphs.py [--scale N] writes only
these textures (16x into the mod, N > 1 into the HD pack source). --preview DIR writes a preview sheet there instead.

All DA's own art: the graphite grain, frame, bevel and tier colours of the deco building set (deco_hd.py), drawn by
script. No pixels from DE or any other pack.

Textures (per tier t and rune r, r = GlyphRules.RUNE_KEYS):
  glyph_<r>_<t>       the top: the polished stone frame and bevel, a faint tier ring, the rune cut into it (a dark
                      groove with a hint of the tier colour, its upper-left wall in shadow, a lit lip to the lower right)
  glyph_glow_<r>_<t>  the glow over the groove only (cut out: alpha 0 or 255), an animation of FRAMES frames that
                      brightens and dims (the slow pulse, client only); the game tints it darker for a weak signal
The sides and bottom use the Polished Stone texture of the tier.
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
RUNES = ("ember", "claw", "wing", "eye", "crown", "star")  # GlyphRules.RUNE_KEYS, same order
FRAMES, FRAMETIME = 16, 5  # the pulse: 16 frames of 5 ticks, blended: one slow breath every 4 seconds

def half(s):
    """Half the groove width (logical px): one real pixel wide at 16x (lines run through pixel centres), a little wider
    above, so the HD runes are not hairlines."""
    return 0.5 if s == 1 else 0.65


# Each rune: segments ("s", x0, y0, x1, y1), rings ("r", cx, cy, radius) and dots ("d", cx, cy, radius), logical px. The
# points sit on 16x pixel centres (x.5) and the slants are 45 degrees, so the 16x rune is a clean one-pixel line. The
# runes are centred on (7.5, 7.5), half a pixel off the block centre, as a one-pixel line must be.
SHAPES = {
    "ember": [("s", 7.5, 3.5, 11.5, 7.5), ("s", 11.5, 7.5, 7.5, 11.5), ("s", 7.5, 11.5, 3.5, 7.5), ("s", 3.5, 7.5, 7.5, 3.5),
              ("d", 7.5, 7.5, 0.75)],
    "claw": [("s", 3.5, 8.5, 8.5, 3.5), ("s", 3.5, 12.5, 12.5, 3.5), ("s", 7.5, 12.5, 12.5, 7.5)],
    "wing": [("s", 3.5, 4.5, 7.5, 8.5), ("s", 7.5, 8.5, 11.5, 4.5), ("s", 3.5, 7.5, 7.5, 11.5), ("s", 7.5, 11.5, 11.5, 7.5)],
    "eye": [("r", 7.5, 7.5, 3.5), ("s", 7.5, 2.5, 7.5, 12.5)],
    "crown": [("s", 3.5, 11.5, 11.5, 11.5), ("s", 3.5, 11.5, 3.5, 4.5), ("s", 11.5, 11.5, 11.5, 4.5), ("s", 3.5, 4.5, 5.5, 6.5),
              ("s", 5.5, 6.5, 7.5, 4.5), ("s", 7.5, 4.5, 9.5, 6.5), ("s", 9.5, 6.5, 11.5, 4.5), ("d", 7.5, 9.0, 0.75)],
    "star": [("s", 3.5, 3.5, 11.5, 11.5), ("s", 11.5, 3.5, 3.5, 11.5), ("s", 2.5, 7.5, 12.5, 7.5)],
}


def _seg(u, v, x0, y0, x1, y1):
    dx, dy = x1 - x0, y1 - y0
    ln = dx * dx + dy * dy or 1e-9
    q = max(0.0, min(1.0, ((u - x0) * dx + (v - y0) * dy) / ln))
    return math.hypot(x0 + q * dx - u, y0 + q * dy - v)


def depth(rune, u, v, h=0.65):
    """How far inside the groove of half width h (logical px, > 0 inside, 0 at its edge, < 0 outside)."""
    best = -9.0
    for p in SHAPES[rune]:
        if p[0] == "s":
            d = h - _seg(u, v, *p[1:])
        elif p[0] == "r":
            d = h - abs(math.hypot(u - p[1], v - p[2]) - p[3])
        else:
            d = p[3] - math.hypot(u - p[1], v - p[2])
        best = max(best, d)
    return best


def mask(rune, c):
    """{(X, Y): depth} of the real pixels in the groove: at least half the pixel inside (hard edges, as cut-outs need).
    The carved top and the glow use the very same pixels."""
    h = half(c.s)
    out = {}
    for Y in range(c.H):
        for X in range(c.W):
            u, v = c.centre(X, Y)
            if depth(rune, u, v, h + 1.0) <= 0:  # far outside: skip the slow coverage test
                continue
            if c.coverage(X, Y, lambda u_, v_: depth(rune, u_, v_, h) > 0) >= 0.5:
                out[(X, Y)] = max(0.0, depth(rune, u, v, h)) / h  # 0 at the edge, 1 on the centre line
    return out


def top(t, rune, s):
    """The carved top of one rune."""
    a = TIERS[t]
    c = D.grain(H.Canvas(16, 16, s), GRAPH, "gly" + t)
    D.frame(c, 0, 0, 15, 15, EDGE)
    D.bevel(c, 1, 1, 14, 14, GBASE)
    for cx, cy in ((2.5, 2.5), (13.5, 2.5), (2.5, 13.5), (13.5, 13.5)):  # tier studs, so an unlit tile reads as its tier
        c.disc(cx, cy, 0.6, C(a, 0.6))
    h = half(s)
    m = mask(rune, c)
    off = 1.0 if s == 1 else 0.5  # the groove walls: one pixel at 16x, half a 16x pixel above
    groove = H.mix(EDGE, a, 0.16)
    for (X, Y), d in m.items():
        u, v = c.centre(X, Y)
        col = C(groove, 0.85 + 0.3 * d)  # a touch lighter along the bottom of the cut
        if s > 1 and depth(rune, u - off, v - off, h) <= 0:  # the upper-left wall: in shadow
            col = C(groove, 0.62)
        c.put(X, Y, col)
    for Y in range(c.H):  # the lip on the lower right of the cut catches the light
        for X in range(c.W):
            if (X, Y) in m:
                continue
            u, v = c.centre(X, Y)
            if depth(rune, u - off, v - off, h) > 0 and 1.5 < u < 14.5 and 1.5 < v < 14.5:
                c.put(X, Y, C(GBASE, 1.4 if s == 1 else 1.3))
    return c


def pulse(f):
    """Brightness of frame f: a smooth breath between 0.72 and 1."""
    return 0.72 + 0.28 * (0.5 + 0.5 * math.cos(2 * math.pi * f / FRAMES))


def glow(t, rune, s, frames=FRAMES):
    """The glow over the groove, one canvas per frame: the tier colour, a whiter core, brighter and dimmer by frame."""
    a = TIERS[t]
    lit = H.mix(a, WHITE, 0.2)
    base = H.Canvas(16, 16, s, D.CLEAR)
    m = mask(rune, base)
    out = []
    for f in range(frames):
        b = pulse(f)
        c = H.Canvas(16, 16, s, D.CLEAR)
        for (X, Y), d in m.items():
            core = d if s > 1 else 0.6
            c.put(X, Y, H.mix(C(lit, b), WHITE, 0.5 * b * core * core))
        out.append(c)
    return out


def save_tier(t, scale):
    """Every glyph texture of one tier at `scale` (16x into the mod, above into the HD pack source)."""
    n = 0
    for r in RUNES:
        D.save(top(t, r, scale), f"glyph_{r}_{t}", scale)
        D.save(glow(t, r, scale), f"glyph_glow_{r}_{t}", scale, frametime=FRAMETIME, interpolate=True)
        n += 2
    return n


def save_all(scale):
    return sum(save_tier(t, scale) for t in TIERS)


# ---------------------------------------------------------------- preview sheet (for the hub; not shipped)
def tinted(c, k):
    """The glow canvas multiplied by a grey (GlyphRules.glowTint)."""
    out = c.copy()
    out.px = [(round(p[0] * k), round(p[1] * k), round(p[2] * k), p[3]) for p in c.px]
    return out


def tint_of(level):
    """GlyphRules.glowTint as a factor: level 1 is 0.4, 15 is 1.0."""
    return 0.4 + 0.6 * (max(1, min(15, level)) - 1) / 14


def preview(out_dir, s=4):
    """A sheet: per tier a row unlit and a row lit at signal 15 (every rune), then one tier at signals 1, 4, 8, 15 and
    the pulse frames. 64 px a tile at s = 4. Also each tier's 32x lit tiles as a 3 x 2 floor."""
    gap = 4
    cell = 16 * s
    tiers = list(TIERS)
    rows = []
    for t in tiers:
        rows.append([top(t, r, s) for r in RUNES])
        lit = []
        for r in RUNES:
            c = top(t, r, s)
            c.paste(glow(t, r, s, 1)[0], 0, 0)
            lit.append(c)
        rows.append(lit)
    t0 = "draconic"
    sig = []
    for lv in (1, 4, 8, 15):
        c = top(t0, "eye", s)
        c.paste(tinted(glow(t0, "eye", s, 1)[0], tint_of(lv)), 0, 0)
        sig.append(c)
    frames = glow(t0, "crown", s)
    for f in (0, 4, 8):
        c = top(t0, "crown", s)
        c.paste(frames[f], 0, 0)
        sig.append(c)
    rows.append(sig)
    W = len(RUNES) * (cell + gap) + gap + (cell + gap)
    Hh = len(rows) * (cell + gap) + gap
    sheet = H.Canvas(W, Hh, 1, (20, 18, 28, 255))
    for j, row in enumerate(rows):
        for i, c in enumerate(row):
            ox, oy = gap + i * (cell + gap), gap + j * (cell + gap)
            for Y in range(c.H):
                for X in range(c.W):
                    sheet.put(ox + X, oy + Y, c.get(X, Y))
    os.makedirs(out_dir, exist_ok=True)
    path = os.path.join(out_dir, "glyph_tiles_preview.png")
    sheet.save(path)
    return path


if __name__ == "__main__":
    if "--preview" in sys.argv:
        print(preview(sys.argv[sys.argv.index("--preview") + 1]))
    else:
        print("glyph textures at scale %d: %d" % (H.scale_arg(), save_all(H.scale_arg())))
