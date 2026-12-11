"""HD versions (#78) of the decorative block textures (#67, #71): the same layouts as the 16x ones, drawn at a higher size.

Run through `python -I tools/make_deco_blocks.py --scale N` (N = 2 for 32x, 4 for 64x; tools/make_hd_pack.py does it).
Writes textures/block/deco/** (+ the .mcmeta of the animated ones) into the HD pack source for that scale; models,
blockstates and the rest stay the 16x run's job. No Pillow needed. All DA's own art: nothing is read from DE or a pack.

Each function here matches one 16x texture of make_deco_blocks.py / make_deco_mockups.py / make_deco_lights_v2.py.
The models' UVs are in 16x units, so every part sits on the same logical pixels as at 16x (a tier stripe on row 6 stays
on row 6); the detail inside is drawn at the real size: grain per real pixel with a soft mottle, bevels that fade
inwards, smooth glow falloff, round gems and studs. Widths are in logical pixels (or a share of one), so 32x and 64x
draw the same shapes and no line thins out to one real pixel at 64x.

Alpha: the 16x deco textures are either opaque or cut out (alpha 0 / 255 only), and the game picks a block's render
layer from that. The HD ones keep it: shapes on a see-through texture are drawn with hard edges (smooth colour inside).
"""
import colorsys
import json
import math
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import hdkit as H  # noqa: E402

# the 16x palettes (tools/make_deco_mockups.py; copied so this file needs no PIL)
TIERS = {"drake": (0x48, 0xB8, 0xFF), "wyvern": (0xA5, 0x64, 0xFF), "draconic": (0xFF, 0x9D, 0x3E),
         "chaotic": (0xE9, 0x38, 0x51)}
GRAPH = [(36, 32, 50), (40, 36, 55), (44, 39, 60), (33, 30, 46), (47, 42, 63)]
GBASE = (40, 36, 55)
STEEL = [(70, 70, 80), (76, 76, 86), (66, 66, 76), (82, 82, 92)]
STONE = [(24, 20, 34), (28, 23, 40), (21, 18, 30), (32, 26, 45)]
EDGE = (18, 16, 26)
WHITE = (255, 255, 255)
BLACK = (0, 0, 0)
DUSK = (30, 28, 40)  # make_deco_lights_v2: the "off" crystal colours lean to this
CLEAR = (0, 0, 0, 0)


# ---------------------------------------------------------------- small helpers
def lum(c):
    return c[0] * 0.3 + c[1] * 0.59 + c[2] * 0.11


def smoothstep(e0, e1, x):
    t = max(0.0, min(1.0, (x - e0) / (e1 - e0)))
    return t * t * (3 - 2 * t)


def mottle(seed, u, v, cell=2.0, period=16):
    """Smooth value noise in logical units (0..1), wrapping every `period` logical pixels so blocks tile."""
    n = int(period / cell)
    x, y = u / cell - 0.5, v / cell - 0.5
    ix, iy = math.floor(x), math.floor(y)
    fx, fy = x - ix, y - iy
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)

    def h(i, j):
        return H.hash01(seed, "m", i % n, j % n)
    top = h(ix, iy) + (h(ix + 1, iy) - h(ix, iy)) * fx
    bot = h(ix, iy + 1) + (h(ix + 1, iy + 1) - h(ix, iy + 1)) * fx
    return top + (bot - top) * fy


def grain(c, pal, seed, box=None, mix_=0.5):
    """Stone / graphite: every real pixel picks a palette colour (darkest to lightest), half fine grain, half a soft
    two-pixel mottle, so the block reads like its 16x self from afar and has real grain up close."""
    pal = sorted(pal, key=lum)
    s, g = c.s, H.fine(c.s)  # grain cell: one real pixel at 32x, two at 64x (the same look)

    def f(u, v, old):
        k = mix_ * mottle(seed, u, v) + (1 - mix_) * H.hash01(seed, int(u * s) // g, int(v * s) // g)
        return pal[min(len(pal) - 1, int(k * len(pal)))]
    x0, y0, x1, y1 = box or (0, 0, c.lw - 1, c.lh - 1)
    c.fn(f, x0, y0, x1, y1)
    return c


def edge_w(c):
    """Width of a highlight / shadow line inside one logical pixel: half of it (never thinner than one real pixel)."""
    return H.fine(c.s)


def frame(c, x0, y0, x1, y1, col):
    """The 16x one-pixel outline (M.ring) as a logical-pixel frame: darkest outside, a touch lighter inside."""
    c.frame(x0, y0, x1, y1, col)
    if c.s > 1:
        X0, X1 = c.span(x0, x1)
        Y0, Y1 = c.span(y0, y1)
        w = edge_w(c)
        inner = H.shade(col, 1.35)
        for k in range(w, c.s):
            for X in range(X0 + k, X1 - k):
                c.put(X, Y0 + k, inner)
                c.put(X, Y1 - 1 - k, inner)
            for Y in range(Y0 + k, Y1 - k):
                c.put(X0 + k, Y, inner)
                c.put(X1 - 1 - k, Y, inner)


def bevel(c, x0, y0, x1, y1, base, hi=1.35, lo=0.6):
    """M.bevel at the real size: a logical-pixel ring, light top / left and dark bottom / right, fading inwards."""
    X0, X1 = c.span(x0, x1)
    Y0, Y1 = c.span(y0, y1)
    for k in range(c.s):
        t = k / (c.s - 1) if c.s > 1 else 0
        light, dark = H.shade(base, hi - (hi - 1) * 0.45 * t), H.shade(base, lo + (1 - lo) * 0.35 * t)
        for X in range(X0 + k, X1 - k):
            c.put(X, Y0 + k, light)
            c.put(X, Y1 - 1 - k, dark)
        for Y in range(Y0 + k + 1, Y1 - k - 1):
            c.put(X0 + k, Y, light)
            c.put(X1 - 1 - k, Y, dark)


def row(c, x0, x1, y, col, hi=1.2, lo=0.78):
    """One logical row of colour with a lit top and a shaded bottom (a raised stripe)."""
    X0, X1 = c.span(x0, x1)
    Y0, _ = c.span(y, y)
    for j in range(c.s):
        t = j / (c.s - 1) if c.s > 1 else 0.5
        k = hi + (lo - hi) * t
        for X in range(X0, X1):
            c.put(X, Y0 + j, H.shade(col, k))


def C(c, f=1.0):
    return H.shade(c, f)


def hard(c, inside, colour_at, box):
    """A cut-out shape: opaque where at least half the real pixel is inside, colour_at(u, v) there."""
    X0, Y0 = int(math.floor(box[0] * c.s)), int(math.floor(box[1] * c.s))
    X1, Y1 = int(math.ceil(box[2] * c.s)), int(math.ceil(box[3] * c.s))
    for Y in range(max(0, Y0), min(c.H, Y1)):
        for X in range(max(0, X0), min(c.W, X1)):
            if c.coverage(X, Y, inside) >= 0.5:
                u, v = c.centre(X, Y)
                c.put(X, Y, colour_at(u, v))


# ---------------------------------------------------------------- 1. building set (style C)
def polished(t, s):
    a = TIERS[t]
    c = grain(H.Canvas(16, 16, s), GRAPH, "pol" + t)
    frame(c, 0, 0, 15, 15, EDGE)
    bevel(c, 1, 1, 14, 14, GBASE)
    for y in (3, 12):
        row(c, 3, 12, y, C(a, 0.8))
    return c


def bricks(t, s):
    a = TIERS[t]
    c = grain(H.Canvas(16, 16, s), GRAPH, "brk" + t)
    mortar = EDGE
    for y in range(16):
        off = 4 if (y // 4) % 2 else 0
        for x in range(16):
            if y % 4 == 3 or (x + off) % 8 == 7:
                c.rect(x, y, x, y, mortar)
            elif y % 4 == 0:
                c.rect(x, y, x, y, C(GBASE, 1.25))
            elif y % 4 == 2:
                c.rect(x, y, x, y, C(a, 0.7))
    w = edge_w(c)
    for y0 in range(0, 16, 4):
        off = 4 if (y0 // 4) % 2 else 0
        Y0, _ = c.span(y0, y0)
        for X in range(c.W):  # the top edge of each course catches the light
            x = X // s
            if (x + off) % 8 != 7:
                for j in range(w):
                    c.put(X, Y0 + j, C(GBASE, 1.45 - 0.1 * j))
        for x in range(16):  # a soft shadow on the brick end before each joint
            if (x + off) % 8 == 7:
                Xe = c.span(x, x)[0] - 1
                for Y in range(Y0, Y0 + 3 * s):
                    if 0 <= Xe < c.W:
                        c.put(Xe, Y, H.shade(c.get(Xe, Y), 0.8))
        Ym = c.span(y0 + 3, y0 + 3)[0]
        for X in range(c.W):  # mortar: the bottom of the course above casts a darker line
            c.put(X, Ym, C(EDGE, 0.7))
    return c


def tiles(t, s):
    a = TIERS[t]
    c = grain(H.Canvas(16, 16, s), GRAPH, "til" + t)
    for ty in (0, 8):
        for tx in (0, 8):
            bevel(c, tx + 1, ty + 1, tx + 6, ty + 6, GBASE)
    for i in (0, 7, 8, 15):
        c.rect(i, 0, i, 15, EDGE)
        c.rect(0, i, 15, i, EDGE)
    for cx, cy in ((8, 8), (0, 0), (16, 0), (0, 16), (16, 16)):  # round studs where the tiles meet
        c.disc(cx, cy, 1.05, C(a, 0.55))
        c.disc(cx, cy, 0.85, a)
        c.disc(cx - 0.25, cy - 0.25, 0.4, H.mix(a, WHITE, 0.45))
    return c


def chiseled(t, s):
    a = TIERS[t]
    c = grain(H.Canvas(16, 16, s), GRAPH, "chi" + t)
    frame(c, 0, 0, 15, 15, EDGE)
    bevel(c, 1, 1, 14, 14, GBASE)
    frame(c, 3, 3, 12, 12, EDGE)
    c.fn(lambda u, v, old: C(GBASE, 0.62 + 0.12 * (1 - min(1.0, math.hypot(u - 8, v - 8) / 5.5))), 4, 4, 11, 11)
    rx, ry = 4.9, 2.65

    def eye(u, v):
        return ((u - 8) / rx) ** 2 + ((v - 8) / ry) ** 2 <= 1

    def eye_col(u, v):
        return C(H.mix(a, WHITE, 0.25 * max(0.0, (8 - v) / ry)), 0.95 - 0.12 * max(0.0, (v - 8) / ry))
    c.shape(eye, C(a, 0.95), (3.1, 5.35, 12.9, 10.65))
    c.fn(lambda u, v, old: eye_col(u, v) if eye(u, v) else None, 4, 5, 11, 10)

    def slit(u, v):
        half = 0.95 * math.sqrt(max(0.0, 1 - ((v - 8) / (ry + 0.05)) ** 2))
        return abs(u - 8) <= half
    c.shape(slit, EDGE, (6.9, 5.3, 9.1, 10.7))
    return c


def deco_set(t, s):
    return {"polished": polished(t, s), "bricks": bricks(t, s), "tiles": tiles(t, s), "chiseled": chiseled(t, s)}


def gem(t, s):
    """crystal_<tier>: diagonal facets (a light ridge, then darker towards the next ridge), period 6 like the 16x."""
    a = TIERS[t]
    c = H.Canvas(16, 16, s)

    def f(u, v, old):
        p = (u + v - 1) % 6
        if p < 1:
            return H.mix(a, WHITE, 0.55 * (1 - 0.5 * abs(p - 0.5)))
        return C(a, 1.03 - 0.38 * (p - 1) / 5)
    c.fn(f)
    return c


# ---------------------------------------------------------------- 2. rune stone
def vein_path(t):
    """The same random vein as make_deco_mockups.rune(t, "C"): (main path, branch), 16x pixel cells."""
    r = random.Random("vein" + t)
    main, x, y = [], 0, r.randrange(4, 12)
    while x < 16:
        main.append((x, y))
        x += 1
        y = max(1, min(14, y + r.choice((-1, 0, 0, 1))))
    branch, bx, by = [], r.randrange(5, 10), 0
    while by < 16:
        branch.append((bx, by))
        by += 1
        bx = max(1, min(14, bx + r.choice((-1, 0, 1))))
    return main, branch


def rune_veins(t, s, n=16):
    """The glowing veins (only the glow; the stone is its own texture), a pulse running along them."""
    a = TIERS[t]
    lit = H.mix(a, WHITE, 0.3)
    main, branch = vein_path(t)
    L = len(main) + len(branch)
    # polylines through the pixel centres, run out to the texture edge; each point keeps its 16x index
    lines = [[(-0.01, main[0][1] + 0.5, 0)] + [(x + 0.5, y + 0.5, k) for k, (x, y) in enumerate(main)]
             + [(16.01, main[-1][1] + 0.5, len(main) - 1)],
             [(branch[0][0] + 0.5, -0.01, len(main))]
             + [(x + 0.5, y + 0.5, len(main) + k) for k, (x, y) in enumerate(branch)]
             + [(branch[-1][0] + 0.5, 16.01, L - 1)]]
    return draw_veins(lit, s, lines, L, n)


def draw_veins(lit, s, lines, L, n=16):
    """Glowing veins along polylines of (u, v, k) points (16x units; k = the pulse index along the vein), a pulse
    running along k with a cycle of L, n frames. Shared by the old veins and the joined tile veins (#220)."""
    half = 0.5

    def nearest(u, v):
        best = (9.0, 0.0)
        for line in lines:
            for (x0, y0, k0), (x1, y1, k1) in zip(line, line[1:]):
                dx, dy = x1 - x0, y1 - y0
                ln = dx * dx + dy * dy or 1e-9
                q = max(0.0, min(1.0, ((u - x0) * dx + (v - y0) * dy) / ln))
                d = math.hypot(x0 + q * dx - u, y0 + q * dy - v)
                if d < best[0]:
                    best = (d, k0 + (k1 - k0) * q)
        return best

    near = {}
    frames = []
    for f in range(n):
        c = H.Canvas(16, 16, s, CLEAR)
        for Y in range(c.H):
            for X in range(c.W):
                if (X, Y) not in near:
                    near[(X, Y)] = nearest(*c.centre(X, Y))
                d, k = near[(X, Y)]
                if d > half:
                    continue
                dd = (k - f * L / n) % L
                b = 0.5 + 0.5 * math.exp(-(min(dd, L - dd) ** 2) / 6)
                core = 1 - d / half
                c.put(X, Y, H.mix(C(lit, b), WHITE, 0.3 * b * core * core))
        frames.append(c)
    return frames


# ---------------------------------------------------------------- 3. energy trim
def trim_base(t, s):
    a = TIERS[t]
    c = grain(H.Canvas(16, 16, s), GRAPH, "cB")

    def f(u, v, old):
        x, y = int(u), int(v)
        inx, inz = 4 <= y <= 11, 4 <= x <= 11
        if not (inx or inz):
            return None
        if (inx and not inz and y in (4, 11)) or (inz and not inx and x in (4, 11)):
            k = 1.2 if (y == 4 and not inz) or (x == 4 and not inx) else 0.85  # rails: lit side, shaded side
            return C(STEEL[1], k)
        if (inx and y in (6, 9)) or (inz and x in (6, 9)):
            return C(a, 0.3)
        if (inx and 7 <= v < 9) or (inz and 7 <= u < 9):
            return C(old, 0.8)  # the channel under the glowing line
        return None
    c.fn(f)
    return c


def trim_flow(t, s, n=8):
    a = TIERS[t]
    lit = H.mix(a, WHITE, 0.45)
    frames = []
    for f in range(n):
        c = H.Canvas(16, 16, s, CLEAR)
        for horizontal in (True, False):
            def g(u, v, old, horizontal=horizontal):
                along, across = (u, v) if horizontal else (v, u)
                if not 7 <= across < 9:
                    return None
                k = (abs(along - 8) - 2 * f) % 8
                w = max(0.0, 1 - abs(k - 1) / 1.6) ** 0.8  # a packet two pixels long, soft ends
                body = H.mix(C(a, 0.85), lit, w)
                return C(body, 1.12 - 0.22 * abs(across - 8))  # round across: brighter in the middle
            c.fn(g)
        frames.append(c)
    return frames


# ---------------------------------------------------------------- 4. crystal lights (make_deco_lights_v2)
BANDS = {1: (0, "m"), 2: (1, "ld"), 3: (3, "lmd"), 4: (6, "lmmd"), 5: (10, "llmmd")}


def light_tones(a, lit):
    if lit:
        return {"l": H.mix(a, WHITE, 0.45), "m": H.mix(a, WHITE, 0.1), "d": H.mix(a, BLACK, 0.25)}
    dark = H.mix(a, DUSK, 0.7)
    return {"l": H.mix(dark, WHITE, 0.15), "m": dark, "d": H.mix(dark, BLACK, 0.35)}


def crystal_side(a, lit, s):
    """Each band (one per face width) is one facet: its tones blend smoothly from the light edge to the dark edge."""
    tones = light_tones(a, lit)
    c = H.Canvas(16, 16, s)

    def f(u, v, old):
        k = 1.0 - 0.28 * max(0.0, v - 1.5) / 14
        x = int(u)
        if x == 15:
            return tones["l"]
        for w, (start, cols) in BANDS.items():
            if start <= x < start + w:
                p = (u - start) * len(cols) / w - 0.5  # position in column centres
                i = max(0, min(len(cols) - 1, math.floor(p)))
                j = min(len(cols) - 1, i + 1)
                q = max(0.0, min(1.0, p - i))
                body = H.mix(tones[cols[i]], tones[cols[j]], q)
                sparkle = 1 + 0.05 * (H.hash01("cs", int(u * s) // H.fine(s), int(v * s / 3) // H.fine(s)) - 0.5)
                return C(body, k * sparkle)
        return old
    c.fn(f)
    return c


def crystal_top(a, lit, s):
    base = H.mix(a, WHITE, 0.25) if lit else H.mix(a, DUSK, 0.65)
    hi = H.mix(base, WHITE, 0.4 if lit else 0.15)
    lo = H.mix(base, BLACK, 0.2)
    c = H.Canvas(16, 16, s)

    def f(u, v, old):
        dx, dy = u - 8, v - 8
        quarter = base if (dx < 0) == (dy < 0) else lo
        return H.mix(quarter, hi, 1 - smoothstep(0.55, 1.05, abs(abs(dx) - abs(dy))))
    c.fn(f)
    if lit:
        c.disc(8, 8, 0.9, H.mix(hi, WHITE, 0.5))
    return c


def light_metal(s):
    return grain(H.Canvas(16, 16, s), [H.mix(p, DUSK, 0.45) for p in STEEL], "m")


def accent(a, lit, s):
    """Tier trim in 4-pixel bands: lit top edge, body, shaded bottom."""
    a = a if lit else H.mix(a, DUSK, 0.7)
    c = H.Canvas(16, 16, s)

    def f(u, v, old):
        p = v % 4
        if p < 1:
            k = 1.15 + 0.12 * (1 - p)
        elif p < 3:
            k = 1.06 - 0.06 * (p - 1)
        else:
            k = 0.82 - 0.14 * (p - 3)
        return C(a, k)
    c.fn(f)
    return c


def graphite(seed, s):
    return grain(H.Canvas(16, 16, s), GRAPH, seed)


def plinth(a, lit, s):
    c = graphite("pl", s)
    row(c, 0, 15, 13, a if lit else H.mix(a, DUSK, 0.7))
    return c


def light_textures(a, lit, s):
    return {"crystal": crystal_side(a, lit, s), "crystal_top": crystal_top(a, lit, s), "accent": accent(a, lit, s),
            "plinth": plinth(a, lit, s)}


# ---------------------------------------------------------------- 5. Rift lamp (style B)
LAMP_GLASS, LAMP_RING = 4.3, 5.45  # radii round the centre (8, 8), logical pixels (16x: 4.2 / 5.4 at pixel centres)
DIM = (24, 20, 32)


def brackets(c, col):
    for cx, cy, dx, dy in ((2, 2, 1, 1), (13, 2, -1, 1), (2, 13, 1, -1), (13, 13, -1, -1)):
        x0, x1 = sorted((cx, cx + dx * 2))
        y0, y1 = sorted((cy, cy + dy * 2))
        c.rect(x0, cy, x1, cy, col)
        c.rect(cx, y0, cx, y1, col)


def lamp_shell(t, s, glass_fill, bracket_col):
    """Graphite, frame, bevel, the steel ring (lit top left) and what fills the glass and the brackets."""
    c = grain(H.Canvas(16, 16, s), GRAPH, "lB")
    frame(c, 0, 0, 15, 15, EDGE)
    bevel(c, 1, 1, 14, 14, GBASE)
    brackets(c, bracket_col)

    def ring_col(u, v):
        ang = math.atan2(v - 8, u - 8)
        return C(STEEL[1], 1.0 - 0.22 * math.cos(ang - math.pi / 4))  # light from the top left

    def ring_in(p, q):
        return math.hypot(p - 8, q - 8) <= LAMP_RING

    def glass_in(p, q):
        return math.hypot(p - 8, q - 8) <= LAMP_GLASS

    for Y in range(c.H):  # anti-aliased: graphite, steel ring, glass
        for X in range(c.W):
            u, v = c.centre(X, Y)
            if math.hypot(u - 8, v - 8) > LAMP_RING + 1:
                continue
            cr, cg = c.coverage(X, Y, ring_in), c.coverage(X, Y, glass_in)
            ring = ring_col(u, v)
            if cg > 0:  # a dark seam where the glass meets the ring
                seam = min(1.0, abs(math.hypot(u - 8, v - 8) - LAMP_GLASS) * c.s / 1.5)
                ring = H.mix(C(STEEL[1], 0.55), ring, seam)
            c.put(X, Y, H.mix(H.mix(c.get(X, Y), ring, cr), glass_fill(u, v), cg))
    return c


def lamp_glow_col(a, u, v, k):
    d = min(1.0, math.hypot(u - 8, v - 8) / 4.5)
    return C(H.mix(a, WHITE, 0.5 * (1 - d) ** 1.2), k)


def lamp_textures(t, s, n=16):
    """(base, glow frames, off): the lit lamp's unlit base, its glow layer per frame, the off lamp."""
    a = TIERS[t]
    base = lamp_shell(t, s, lambda u, v: DIM, DIM)
    off = lamp_shell(t, s, lambda u, v: C(a, 0.22 + 0.06 * (1 - min(1.0, math.hypot(u - 8, v - 8) / 4.5))), C(a, 0.5))
    glows = []
    for f in range(n):
        k = 0.85 + 0.15 * math.sin(2 * math.pi * f / n)
        g = H.Canvas(16, 16, s, CLEAR)
        hard(g, lambda u, v: math.hypot(u - 8, v - 8) <= LAMP_GLASS, lambda u, v: lamp_glow_col(a, u, v, k),
             (2, 2, 14, 14))
        brackets(g, C(a, k))
        # a lit edge on the brackets' outer side
        for cx, cy in ((2, 2), (13, 2), (2, 13), (13, 13)):
            g.disc(cx + 0.5, cy + 0.5, 0.32, H.mix(C(a, k), WHITE, 0.45))
        glows.append(g)
    return base, glows, off


# ---------------------------------------------------------------- 6. lantern, chain
def lantern_glass(t, s):
    a = TIERS[t]
    c = H.Canvas(16, 16, s)

    def f(u, v, old):
        p = u % 4
        if 1 <= p < 3:
            glow = H.mix(a, WHITE, 0.15 + 0.35 * (1 - abs(v - 10) / 5))
            return C(glow, 1.06 - 0.16 * abs(p - 2))  # a round glass rod: bright in the middle
        if p < 1:
            return C(STEEL[0], 1.18 - 0.1 * p)  # mullion, lit side
        return C(STEEL[0], 0.92 - 0.12 * (p - 3))
    c.fn(f)
    return c


def chain(s):
    c = H.Canvas(16, 16, s)

    def f(u, v, old):
        p = v % 3
        if p < 1:
            return C(EDGE, 0.9 + 0.2 * p)
        q = (p - 1) / 2  # the link: lit top, shaded bottom, a little rounder in the middle columns
        return C(STEEL[1], (1.25 - 0.5 * q) * (1.0 - 0.06 * abs((u % 2) - 1)))
    c.fn(f)
    return c


# ---------------------------------------------------------------- 7. fences and gates (style C)
def fence_post(t, s):
    a = TIERS[t]
    c = grain(H.Canvas(16, 16, s), GRAPH, "postC")
    row(c, 0, 15, 5, a, hi=1.25, lo=0.95)
    row(c, 0, 15, 6, C(a, 0.8), hi=0.82, lo=1.0)  # a groove: shaded at the top
    row(c, 0, 15, 7, a, hi=1.05, lo=0.75)
    return c


def fence_band(t, s):
    a = H.mix(TIERS[t], WHITE, 0.3)
    c = H.Canvas(16, 16, s, CLEAR)
    Y0, Y1 = c.span(6, 6)
    for Y in range(Y0, Y1):
        t_ = (Y - Y0 + 0.5) / s
        for X in range(c.W):
            c.put(X, Y, H.mix(a, WHITE, 0.3 * (1 - abs(t_ - 0.5) * 2)))
    return c


def rail_strip(seed, rows_, s):
    """make_deco_mockups.strip: graphite with coloured rows (row 2, 8, 13 of a 12-high face centred on the texture)."""
    c = grain(H.Canvas(16, 16, s), GRAPH, seed)
    for y, (col, hi, lo) in rows_.items():
        row(c, 0, 15, y, col, hi, lo)
    return c


def fence_panel(t, s):
    a = TIERS[t]
    return rail_strip("pan", {2: (STEEL[1], 1.25, 0.9), 8: (C(a, 0.85), 1.2, 0.8), 13: (EDGE, 1.3, 0.8)}, s)


def fence_gate(t, s):
    a = TIERS[t]
    return rail_strip("gate", {2: (STEEL[1], 1.25, 0.9), 8: (C(a, 0.85), 1.2, 0.8), 13: (EDGE, 1.3, 0.8)}, s)


# ---------------------------------------------------------------- 8. trophy pedestal
def plate(t, n, s, ring_col=None):
    c = grain(H.Canvas(16, 16, s), GRAPH, "plate")
    o = (16 - n) // 2
    frame(c, o, o, o + n - 1, o + n - 1, EDGE)
    bevel(c, o + 1, o + 1, o + n - 2, o + n - 2, GBASE)
    if ring_col:
        square_ring(c, o + 3, o + n - 4, ring_col)
    return c


def square_ring(c, lo, hi, col):
    """A one-pixel square ring (logical lo..hi): lit outer top / left, shaded inner, brighter corners."""
    for x in range(lo, hi + 1):
        for y in (lo, hi):
            c.rect(x, y, x, y, col)
    for y in range(lo, hi + 1):
        for x in (lo, hi):
            c.rect(x, y, x, y, col)
    if c.s > 1:
        w = edge_w(c)
        X0, X1 = c.span(lo, hi)
        Y0, Y1 = c.span(lo, hi)
        for k in range(w):
            for X in range(X0 + k, X1 - k):
                c.put(X, Y0 + k, H.mix(col, WHITE, 0.3))
                c.put(X, Y1 - 1 - k, C(col, 0.8))
            for Y in range(Y0 + k, Y1 - k):
                c.put(X0 + k, Y, H.mix(col, WHITE, 0.3))
                c.put(X1 - 1 - k, Y, C(col, 0.8))


def pedestal(t, s):
    """foot, top (unlit ring), ring (the glow layer alone), gauge."""
    a = TIERS[t]
    foot = plate(t, 12, s)
    top = plate(t, 10, s, C(a, 0.6))
    ring = H.Canvas(16, 16, s, CLEAR)
    square_ring(ring, 6, 9, a)
    gauge = H.Canvas(16, 16, s, CLEAR)

    def g(u, v, old):
        if not (7 <= u < 9 and 4 <= v < 13):
            return None
        k = max(0.0, min(1.0, (12.5 - v) / 8))
        return C(H.mix(a, WHITE, 0.4 * k), 1.08 - 0.16 * abs(u - 8))
    gauge.fn(g)
    return foot, top, ring, gauge


# ---------------------------------------------------------------- writing
HUES, HUE_TICKS = 12, 80  # make_deco_blocks.py: the rainbow light


def deco_dir(scale):
    return H.tex_dir(scale, "block", "deco")


def save(canvas_or_frames, name, scale, frametime=None, interpolate=False):
    """One texture (or an animation strip with its .mcmeta, the same as the 16x save_png writes)."""
    path = os.path.join(deco_dir(scale), name + ".png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    if isinstance(canvas_or_frames, list):
        H.strip(canvas_or_frames).save(path)
        anim = {"frametime": frametime}
        if interpolate:
            anim["interpolate"] = True
        with open(path + ".mcmeta", "w", encoding="utf-8", newline="\n") as f:
            json.dump({"animation": anim}, f, indent=2)
            f.write("\n")
    else:
        canvas_or_frames.save(path)
    return path


def write_all(scale):
    """Every 16x texture make_deco_blocks.py writes (before make_deco_connect cuts its pieces), at `scale`."""
    n = 0
    for t in TIERS:
        a = TIERS[t]
        for k, c in deco_set(t, scale).items():
            save(c, f"{k}_{t}", scale)
        save(gem(t, scale), f"crystal_{t}", scale)
        save(grain(H.Canvas(16, 16, scale), STONE, "runeC"), f"rune_stone_{t}", scale)
        save(rune_veins(t, scale), f"rune_veins_{t}", scale, frametime=2)
        save(trim_base(t, scale), f"trim_{t}", scale)
        save(trim_flow(t, scale), f"trim_flow_{t}", scale, frametime=2)
        for state, lit in (("", True), ("_off", False)):
            for k, c in light_textures(a, lit, scale).items():
                save(c, f"light/{k}_{t}{state}", scale)
        base, glows, off = lamp_textures(t, scale)
        save(base, f"lamp_base_{t}", scale)
        save(glows, f"lamp_glow_{t}", scale, frametime=3)
        save(off, f"lamp_off_{t}", scale)
        save(lantern_glass(t, scale), f"lantern_glass_{t}", scale)
        save(fence_post(t, scale), f"fence_post_{t}", scale)
        save(fence_band(t, scale), f"fence_band_{t}", scale)
        save(fence_panel(t, scale), f"fence_panel_{t}", scale)
        save(fence_gate(t, scale), f"fence_gate_{t}", scale)
        foot, top, ring, gauge = pedestal(t, scale)
        save(foot, f"pedestal_foot_{t}", scale)
        save(top, f"pedestal_top_{t}", scale)
        save(ring, f"pedestal_ring_{t}", scale)
        save(gauge, f"pedestal_gauge_{t}", scale)
        n += 4 + 1 + 4 + 8 + 3 + 1 + 4 + 4
    for state, lit in (("", True), ("_off", False)):
        frames = {k: [] for k in ("crystal", "crystal_top", "accent", "plinth")}
        for h in range(HUES):
            hue = tuple(round(v * 255) for v in colorsys.hsv_to_rgb(h / HUES, 0.7, 1.0))
            for k, c in light_textures(hue, lit, scale).items():
                frames[k].append(c)
        for k, f in frames.items():
            save(f, f"light/{k}_rainbow{state}", scale, frametime=HUE_TICKS, interpolate=True)
            n += 1
    save(light_metal(scale), "light/metal", scale)
    save(graphite("pl", scale), "graphite", scale)
    save(graphite("gr", scale), "graphite_dark", scale)
    save(graphite("pc", scale), "graphite_post", scale)
    save(chain(scale), "chain", scale)
    import make_deco_pillars  # #355 (imports this file, so here, not at the top)
    n += make_deco_pillars.save_all(scale)
    import make_deco_glyphs  # #356 (imports this file too)
    n += make_deco_glyphs.save_all(scale)
    import make_deco_statues  # #372 (imports this file too)
    n += make_deco_statues.save_all(scale)
    import make_deco_pipes  # #373 (imports this file too)
    n += make_deco_pipes.save_all(scale)
    return n + 5
