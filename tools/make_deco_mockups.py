"""Decorative block mockups (issue #67): 16x16 textures for 2-3 design options per block,
isometric renders (a lineup of the four tiers and a small in-world scene per tier), and the
HTML pages docs/mockups/deco-*.html that show them.

Usage: python -I tools/make_deco_mockups.py
Writes docs/mockups/deco/*.png and docs/mockups/deco-*.html. Mockups only: nothing here ships.
All art is drawn from scratch below; no Draconic Evolution or other textures are read.

Texture convention: alpha 255 = normal pixel, alpha 254 = emissive (drawn full bright and
added to the glow layer in renders), anything lower = translucent (glass).
"""
import math
import os
import random

from PIL import Image, ImageChops, ImageDraw, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
DOCS = os.path.join(HERE, "..", "docs", "mockups")
IMG = os.path.join(DOCS, "deco")

TIERS = {
    "drake": (0x48, 0xB8, 0xFF),
    "wyvern": (0xA5, 0x64, 0xFF),
    "draconic": (0xFF, 0x9D, 0x3E),
    "chaotic": (0xE9, 0x38, 0x51),
}
GRAPH = [(36, 32, 50), (40, 36, 55), (44, 39, 60), (33, 30, 46), (47, 42, 63)]
GBASE = (40, 36, 55)
STEEL = [(70, 70, 80), (76, 76, 86), (66, 66, 76), (82, 82, 92)]
STONE = [(24, 20, 34), (28, 23, 40), (21, 18, 30), (32, 26, 45)]
GROUND = [(46, 48, 54), (52, 54, 60), (42, 44, 50), (56, 58, 64), (38, 40, 46)]
EDGE = (18, 16, 26)
WHITE = (255, 255, 255)


# ---------- pixel helpers ----------
def C(c, f=1.0, a=255):
    return tuple(max(0, min(255, round(v * f))) for v in c[:3]) + (a,)


def G(c, f=1.0):
    return C(c, f, 254)


def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def blank():
    return Image.new("RGBA", (16, 16), (0, 0, 0, 0))


def noise(pal, seed, im=None):
    im = im or blank()
    r = random.Random(seed)
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), C(r.choice(pal)))
    return im


def rect(im, x0, y0, x1, y1, c):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            im.putpixel((x, y), c)


def ring(im, x0, y0, x1, y1, c):
    for x in range(x0, x1 + 1):
        im.putpixel((x, y0), c)
        im.putpixel((x, y1), c)
    for y in range(y0, y1 + 1):
        im.putpixel((x0, y), c)
        im.putpixel((x1, y), c)


def bevel(im, x0, y0, x1, y1, base):
    lt, dk = C(base, 1.35), C(base, 0.6)
    for x in range(x0, x1 + 1):
        im.putpixel((x, y0), lt)
        im.putpixel((x, y1), dk)
    for y in range(y0 + 1, y1):
        im.putpixel((x0, y), lt)
        im.putpixel((x1, y), dk)


def brackets(im, lo, hi, c, n=3):
    for cx, cy, dx, dy in ((lo, lo, 1, 1), (hi, lo, -1, 1), (lo, hi, 1, -1), (hi, hi, -1, -1)):
        for k in range(n):
            im.putpixel((cx + dx * k, cy), c)
            im.putpixel((cx, cy + dy * k), c)


def panel(w, h, border, inner):
    """16x16 texture with only a centred w x h rect drawn: the part a w x h box face shows."""
    im = blank()
    x0, y0 = (16 - w) // 2, (16 - h) // 2
    for j in range(h):
        for i in range(w):
            edge = i in (0, w - 1) or j in (0, h - 1)
            im.putpixel((x0 + i, y0 + j), border if edge and border else inner(i, j, w, h))
    return im


def glow_in(a, k=0.55):
    def f(i, j, w, h):
        d = math.hypot((i - (w - 1) / 2) / max(1, w / 2), (j - (h - 1) / 2) / max(1, h / 2))
        return G(mix(a, WHITE, k * max(0.0, 1 - d)), 0.85 + 0.15 * max(0.0, 1 - d))
    return f


def strip(w, h, marks, seed, pal=GRAPH):
    """Graphite texture with coloured rows at positions relative to a centred w x h face."""
    im = noise(pal, seed)
    y0 = (16 - h) // 2
    for r, c in marks.items():
        rect(im, 0, y0 + r, 15, y0 + r, c)
    return im


def gem(tier):
    a = TIERS[tier]
    im = blank()
    for y in range(16):
        for x in range(16):
            t = (x + y) % 6
            c = G(mix(a, WHITE, 0.55)) if t == 0 else G(a, (1.0, 1.0, 0.85, 0.85, 0.65)[t - 1])
            im.putpixel((x, y), c)
    return im


def facet(tier):
    """Crystal faces: vertical facets (light edge, mid, dark) and a paler tip."""
    a = TIERS[tier]
    im = blank()
    for y in range(16):
        for x in range(16):
            k = (0.6 + 0.4 * (1 - y / 15)) if y > 2 else 1.0
            c = (mix(a, WHITE, 0.55), a, mix(a, (0, 0, 0), 0.35))[x % 3]
            im.putpixel((x, y), G(mix(c, WHITE, 0.25) if y < 2 else c, k if x % 3 else 1))
    return im


def shard(x, y, z, w, h, lx, lz, tex):
    """A pointed crystal: body, a narrower neck pushed by the lean, a 1 px tip pushed further."""
    body = h - 4
    n = max(1, w - 1)
    return [(x, y, z, w, body, w, tex, tex),
            (x + (w - n) // 2 + lx * (w > 2), y + body, z + (w - n) // 2 + lz * (w > 2), n, 2, n, tex, tex),
            (x + w // 2 - (w % 2 == 0) + lx * (w > 2), y + body + 2, z + w // 2 - (w % 2 == 0) + lz * (w > 2), 1, 2, 1, tex, tex)]


def solid(c):
    im = blank()
    rect(im, 0, 0, 15, 15, c)
    return im


def chain_tex():
    im = blank()
    for y in range(16):
        rect(im, 0, y, 15, y, C(STEEL[1]) if y % 3 else C(EDGE))
    return im


# ---------- 1. building set ----------
def deco_set(tier, s):
    a = TIERS[tier]
    out = {}
    im = noise(GRAPH, "pol" + tier + s)
    ring(im, 0, 0, 15, 15, C(EDGE))
    bevel(im, 1, 1, 14, 14, GBASE)
    if s == "A":
        ring(im, 3, 3, 12, 12, C(a, 0.8))
    elif s == "B":
        brackets(im, 2, 13, C(a))
    else:
        rect(im, 3, 3, 12, 3, C(a, 0.8))
        rect(im, 3, 12, 12, 12, C(a, 0.8))
    out["polished"] = im

    mortar = {"A": C(a, 0.6), "B": C((54, 54, 62)), "C": C(EDGE)}[s]
    im = noise(GRAPH, "brk" + tier + s)
    for y in range(16):
        off = 4 if (y // 4) % 2 else 0
        for x in range(16):
            if y % 4 == 3 or (x + off) % 8 == 7:
                im.putpixel((x, y), mortar)
            elif y % 4 == 0:
                im.putpixel((x, y), C(GBASE, 1.25))
            elif s == "C" and y % 4 == 2:
                im.putpixel((x, y), C(a, 0.7))
    if s == "B":
        for x, y in ((1, 1), (11, 5), (5, 9), (13, 13)):
            rect(im, x, y, x + 1, y, C(a))
    out["bricks"] = im

    im = noise(GRAPH, "til" + tier + s)
    for ty in (0, 8):
        for tx in (0, 8):
            bevel(im, tx + 1, ty + 1, tx + 6, ty + 6, GBASE)
            if s == "B":
                rect(im, tx + 3, ty + 3, tx + 4, ty + 4, C(a, 0.9))
    sep = {"A": C(a, 0.7), "B": C((58, 58, 68)), "C": C(EDGE)}[s]
    for i in range(16):
        for p in ((i, 0), (i, 7), (i, 8), (i, 15), (0, i), (7, i), (8, i), (15, i)):
            im.putpixel(p, sep)
    if s == "C":
        for p in ((7, 7), (8, 7), (7, 8), (8, 8), (0, 0), (15, 0), (0, 15), (15, 15)):
            im.putpixel(p, C(a))
    out["tiles"] = im

    im = noise(GRAPH, "chi" + tier + s)
    ring(im, 0, 0, 15, 15, C(EDGE))
    bevel(im, 1, 1, 14, 14, GBASE)
    ring(im, 3, 3, 12, 12, C(EDGE))
    rect(im, 4, 4, 11, 11, C(GBASE, 0.7))
    for y in range(4, 12):
        for x in range(4, 12):
            d = abs(x - 7.5) + abs(y - 7.5)
            if s == "A" and d <= 4:
                im.putpixel((x, y), C(a, 0.95) if d > 2 else C(a, 0.5))
            elif s == "B" and d <= 4:
                im.putpixel((x, y), C(a) if d <= 1 else C(STEEL[3] if d > 3 else STEEL[0]))
            elif s == "C" and ((x - 7.5) / 4.5) ** 2 + ((y - 7.5) / 2.2) ** 2 <= 1:
                im.putpixel((x, y), C(EDGE) if x in (7, 8) else C(a, 0.95))
    out["chiseled"] = im
    return out


# ---------- 2. rune stone ----------
GLYPHS = [("101", "010", "101", "010"), ("111", "100", "111", "001"), ("110", "011", "010", "110"),
          ("010", "101", "111", "101"), ("111", "010", "010", "111"), ("100", "111", "101", "011")]


def stamp(im, g, x, y, c):
    for j, row in enumerate(g):
        for i, ch in enumerate(row):
            if ch == "1":
                im.putpixel((x + i, y + j), c)


def rune(tier, s, n=8):
    a = TIERS[tier]
    lit = mix(a, WHITE, 0.3)
    frames = []
    if s == "C":
        r = random.Random("vein" + tier)
        path, x, y = [], 0, r.randrange(4, 12)
        while x < 16:
            path.append((x, y))
            x += 1
            y = max(1, min(14, y + r.choice((-1, 0, 0, 1))))
        bx, by = r.randrange(5, 10), 0
        while by < 16:
            path.append((bx, by))
            by += 1
            bx = max(1, min(14, bx + r.choice((-1, 0, 1))))
    for f in range(n):
        im = noise(STONE, "rune" + s)
        if s == "A":
            for i, (gx, gy) in enumerate(((1, 1), (9, 2), (4, 8), (11, 10))):
                b = 0.55 + 0.45 * (0.5 + 0.5 * math.sin(2 * math.pi * f / n + i * 1.7))
                stamp(im, GLYPHS[i], gx, gy, G(lit, b))
        elif s == "B":
            for y in list(range(0, 4)) + list(range(12, 16)):
                for x in range(16):
                    if y in (3, 12) or (x + (4 if y > 8 else 0)) % 8 == 7:
                        im.putpixel((x, y), C(EDGE))
            rect(im, 0, 5, 15, 5, C(a, 0.55))
            rect(im, 0, 10, 15, 10, C(a, 0.55))
            sweep = f / n * 20 - 2
            for i, gx in enumerate((1, 6, 11)):
                b = 0.55 + 0.45 * math.exp(-((gx + 1 - sweep) ** 2) / 8)
                stamp(im, GLYPHS[i + 2], gx, 6, G(lit, b))
        else:
            L = len(path)
            for k, p in enumerate(path):
                d = (k - f * L / n) % L
                b = 0.5 + 0.5 * math.exp(-(min(d, L - d) ** 2) / 6)
                im.putpixel(p, G(lit, b))
        frames.append(im)
    return frames


# ---------- 3. conduit trim ----------
CONDUIT = {"A": (6, 6), "B": (2, 8), "C": (8, 8)}  # cross-section (height, depth)


def conduit(tier, s, n=8):
    a = TIERS[tier]
    lit = mix(a, WHITE, 0.45)
    frames = []
    for f in range(n):
        if s == "A":
            im = noise(STEEL, "cA")
            for x in range(16):
                for y in range(6, 10):
                    if x in (0, 15):
                        continue
                    k = (x - 2 * f) % 8
                    c = G(lit) if k in (0, 1) else G(a, 0.75) if k in (2, 7) else C(a, 0.3)
                    im.putpixel((x, y), c)
            rect(im, 0, 5, 15, 5, C(STEEL[3], 1.1))
        elif s == "B":
            im = noise(GRAPH, "cB")
            rect(im, 0, 4, 15, 4, C(STEEL[1]))
            rect(im, 0, 11, 15, 11, C(STEEL[1]))
            for x in range(16):
                k = (x - 2 * f) % 8
                for y in (7, 8):
                    im.putpixel((x, y), G(lit) if k < 2 else G(a, 0.8))
                for y in (6, 9):
                    im.putpixel((x, y), C(a, 0.3))
        else:
            im = noise(GRAPH, "cC")
            rect(im, 0, 4, 15, 4, C(EDGE))
            rect(im, 0, 11, 15, 11, C(EDGE))
            for k, x in enumerate((1, 5, 9, 13)):
                on = (k - f // 2) % 4 == 0
                for y in range(4, 12):
                    im.putpixel((x, y), G(lit) if on else C(a, 0.55))
        frames.append(im)
    return frames


def conduit_cap(tier, s):
    h, d = CONDUIT[s]
    return panel(d, h, C(STEEL[0]), glow_in(TIERS[tier], 0.5) if h > 2 else lambda *_: C(STEEL[0]))


# ---------- 4. crystal lights ----------
def light_boxes(s, tier):
    """Floor version, block-local texels: list of (x, y, z, w, h, d, top, side)."""
    g, st, gr = gem(tier), noise(STEEL, "st"), noise(GRAPH, "gr")
    band = strip(10, 2, {0: C(TIERS[tier], 0.9)}, "band")
    if s == "A":
        return [(5, 0, 5, 6, 1, 6, st, st), (7, 1, 7, 2, 6, 2, gr, gr), (6, 7, 6, 4, 5, 4, g, g), (7, 12, 7, 2, 2, 2, g, g)]
    if s == "B":
        f = facet(tier)
        band = strip(12, 2, {0: C(TIERS[tier], 0.9)}, "band")
        out = [(2, 0, 2, 12, 2, 12, noise(GRAPH, "pl"), band)]
        # (x, z, width, height, lean): tall centre shard, smaller ones leaning out
        for x, z, w, h, (lx, lz) in ((6, 6, 4, 12, (0, 0)), (3, 4, 3, 9, (-1, -1)), (9, 8, 3, 8, (1, 1)),
                                     (4, 10, 2, 6, (-1, 1)), (10, 3, 2, 7, (1, -1))):
            out += shard(x, 2, z, w, h, lx, lz, f)
        return out
    return [(4, 0, 4, 8, 1, 8, st, st), (4, 9, 4, 8, 1, 8, st, st)] + \
        [(x, 1, z, 1, 8, 1, st, st) for x in (4, 11) for z in (4, 11)] + \
        [(6, 2, 6, 4, 6, 4, g, g), (7, 10, 7, 2, 1, 2, st, st)]


def light_variant(boxes, mode):
    if mode == "floor":
        return boxes
    if mode == "ceiling":
        return [(x, 16 - y - h, z, w, h, d, t, sd) for (x, y, z, w, h, d, t, sd) in boxes]
    st = noise(STEEL, "st")  # wall: bracket out of the wall at z=0, the rest sits on it
    top = max(y + h for (x, y, z, w, h, d, *_ ) in boxes[1:])
    dy = 6 if top < 12 else 3
    return [(6, dy - 2, 0, 4, 2, 7, st, st)] + [(x, y + dy - 1, z - 4, w, h, d, t, sd) for (x, y, z, w, h, d, t, sd) in boxes[1:]]


# ---------- 5. rift lamps ----------
def lamp(tier, s, on, f=0, n=16):
    a = TIERS[tier]
    k = 0.85 + 0.15 * math.sin(2 * math.pi * f / n) if on else 0
    def inner(x, y, cx=7.5, cy=7.5, r=7):
        d = min(1.0, math.hypot(x - cx, y - cy) / r)
        return G(mix(a, WHITE, 0.5 * (1 - d)), k) if on else C(a, 0.22 + 0.06 * (1 - d))
    if s == "A":
        im = blank()
        ring(im, 0, 0, 15, 15, C(EDGE))
        ring(im, 1, 1, 14, 14, C(STEEL[1]))
        for y in range(2, 14):
            for x in range(2, 14):
                im.putpixel((x, y), inner(x, y))
        rect(im, 7, 2, 8, 13, C(STEEL[0]))
        rect(im, 2, 7, 13, 8, C(STEEL[0]))
        rect(im, 7, 7, 8, 8, C(STEEL[3]))
    elif s == "B":
        im = noise(GRAPH, "lB")
        ring(im, 0, 0, 15, 15, C(EDGE))
        bevel(im, 1, 1, 14, 14, GBASE)
        brackets(im, 2, 13, G(a, k) if on else C(a, 0.5))
        for y in range(16):
            for x in range(16):
                d = math.hypot(x - 7.5, y - 7.5)
                if d <= 4.2:
                    im.putpixel((x, y), inner(x, y, r=4.5))
                elif d <= 5.4:
                    im.putpixel((x, y), C(STEEL[1]))
    else:
        im = noise(GRAPH, "lC")
        ring(im, 0, 0, 15, 15, C(EDGE))
        for y in (0, 5, 10, 15):
            rect(im, 1, y, 14, y, C(STEEL[1]))
        for y0 in (2, 7, 12):
            for y in (y0, y0 + 1):
                for x in range(2, 14):
                    im.putpixel((x, y), inner(x, y, cy=y0 + 0.5, r=7))
            im.putpixel((1, y0), C(STEEL[0]))
            im.putpixel((14, y0 + 1), C(STEEL[0]))
    return im


# ---------- 6. crystal lanterns ----------
def lantern_boxes(s, tier):
    a = TIERS[tier]
    g, st, gr = gem(tier), noise(STEEL, "st"), noise(GRAPH, "gr")
    if s == "A":
        body = panel(6, 6, C(STEEL[2]), glow_in(a))
        return [(5, 0, 5, 6, 1, 6, st, st), (5, 1, 5, 6, 6, 6, body, body), (6, 7, 6, 4, 1, 4, st, st), (7, 8, 7, 2, 1, 2, g, g)]
    if s == "B":
        return [(4, 0, 4, 8, 1, 8, gr, gr), (4, 10, 4, 8, 1, 8, gr, gr)] + \
            [(x, 1, z, 1, 9, 1, st, st) for x in (4, 11) for z in (4, 11)] + \
            [(7, 3, 7, 2, 1, 2, g, g), (6, 4, 6, 4, 3, 4, g, g), (7, 7, 7, 2, 2, 2, g, g)]
    col = panel(4, 8, None, lambda i, j, w, h: G(mix(a, WHITE, 0.15 + 0.35 * (1 - abs(j - 3.5) / 4)))
                if i in (1, 2) else C(STEEL[0]))
    return [(5, 0, 5, 6, 2, 6, gr, gr), (6, 2, 6, 4, 8, 4, col, col), (5, 10, 5, 6, 2, 6, gr, gr), (7, 12, 7, 2, 2, 2, g, g)]


def hang(boxes):
    """Raise a floor lantern so it hangs from the block above on a chain."""
    top = max(y + h for (x, y, z, w, h, d, *_) in boxes)
    dy = 16 - top - 3
    ch = chain_tex()
    return [(x, y + dy, z, w, h, d, t, sd) for (x, y, z, w, h, d, t, sd) in boxes] + [(7, 16 - 3, 7, 1, 3, 1, ch, ch)]


# ---------- 7. crystal fences, gates, walls ----------
def fence_parts(s, tier):
    a = TIERS[tier]
    g, st, gr = gem(tier), noise(STEEL, "st"), noise(GRAPH, "gr")
    p = {}
    if s == "A":
        post = strip(4, 14, {2: C(a, 0.85), 3: C(a, 0.85)}, "post")
        p["post"] = [(6, 0, 6, 4, 14, 4, gr, post), (7, 14, 7, 2, 3, 2, g, g)]
        rail = strip(12, 3, {0: C(STEEL[1])}, "rail")
        p["rails"] = [(5, 3, 2, rail), (11, 3, 2, rail)]  # (y, h, d, tex)
        p["gate"] = [(0, 5, 7, 2, 10, 2, gr, gr), (14, 5, 7, 2, 10, 2, gr, gr), (2, 6, 7, 12, 2, 2, gr, rail),
                     (2, 12, 7, 12, 2, 2, gr, rail), (7, 8, 7, 2, 4, 2, g, g)]
    elif s == "B":
        p["post"] = [(6, 0, 6, 4, 15, 4, st, st), (7, 15, 7, 2, 1, 2, g, g)]
        beam = solid(G(mix(a, WHITE, 0.2)))
        p["rails"] = [(6, 1, 1, beam), (12, 1, 1, beam)]
        p["gate"] = [(0, 5, 7, 2, 10, 2, st, st), (14, 5, 7, 2, 10, 2, st, st), (2, 7, 7, 12, 1, 1, beam, beam),
                     (2, 10, 7, 12, 1, 1, beam, beam), (2, 13, 7, 12, 1, 1, beam, beam)]
    else:
        post = strip(6, 16, {5: C(a), 6: G(a), 7: C(a)}, "postC")
        p["post"] = [(5, 0, 5, 6, 16, 6, noise(GRAPH, "pc"), post), (6, 16, 6, 4, 2, 4, g, g)]
        pan = strip(10, 12, {0: C(STEEL[1]), 6: C(a, 0.85), 11: C(EDGE)}, "pan")
        p["rails"] = [(2, 12, 2, pan)]
        p["gate"] = [(0, 2, 7, 16, 12, 2, gr, strip(16, 12, {0: C(STEEL[1]), 6: G(a), 11: C(EDGE)}, "gate"))]
    return p


def wall_parts(s, tier):
    t = deco_set(tier, s)
    g = gem(tier)
    cap = {"A": [(6, 16, 6, 4, 3, 4, g, g)], "B": [(5, 16, 5, 6, 1, 6, noise(STEEL, "st"), noise(STEEL, "st")), (7, 17, 7, 2, 2, 2, g, g)],
           "C": [(5, 16, 5, 6, 2, 6, g, g)]}[s]
    return t, [(4, 0, 4, 8, 16, 8, t["polished"], t["bricks"])] + cap


# ---------- 8. trophy pedestal ----------
def plate(tier, n, glow_ring):
    a = TIERS[tier]
    im = noise(GRAPH, "plate")
    o = (16 - n) // 2
    ring(im, o, o, o + n - 1, o + n - 1, C(EDGE))
    bevel(im, o + 1, o + 1, o + n - 2, o + n - 2, GBASE)
    if glow_ring:
        ring(im, o + 3, o + 3, o + n - 4, o + n - 4, G(a) if glow_ring == "glow" else C(a, 0.85))
    return im


def pedestal_boxes(s, tier):
    a = TIERS[tier]
    gr = noise(GRAPH, "gr")
    if s == "A":
        col = strip(10, 10, {1: C(a, 0.85), 8: C(a, 0.85)}, "colA")
        top = plate(tier, 14, "glow")
        return [(1, 0, 1, 14, 2, 14, plate(tier, 14, None), gr), (3, 2, 3, 10, 10, 10, gr, col),
                (1, 12, 1, 14, 2, 14, top, strip(14, 2, {}, "t"))], 22
    if s == "B":
        side = strip(14, 6, {0: C(STEEL[1]), 3: G(a)}, "baseB")
        glass = lambda w, h: panel(w, h, C(STEEL[1]), lambda i, j, *_: (220, 235, 255, 70 if (i + j) % 7 == 0 else 28))
        return [(1, 0, 1, 14, 6, 14, plate(tier, 14, "trim"), side),
                (2, 6, 2, 12, 10, 12, glass(12, 12), glass(12, 10), "glass")], 11
    gauge = noise(GRAPH, "colC")
    for y in range(3, 13):
        for x in (7, 8):
            gauge.putpixel((x, y), G(mix(a, WHITE, 0.4 * (12 - y) / 10)))
    return [(2, 0, 2, 12, 3, 12, plate(tier, 12, None), gr), (5, 3, 5, 6, 10, 6, gr, gauge),
            (3, 13, 3, 10, 2, 10, plate(tier, 10, "glow"), gr)], 22


def sword(tier):
    a = TIERS[tier]
    im = blank()
    for k in range(10):
        x, y = 14 - k, 1 + k
        im.putpixel((x, y - 1), C(EDGE))
        im.putpixel((x, y), C(mix((215, 220, 230), a, 0.2)))
        im.putpixel((x - 1, y), G(a, 0.95))
        im.putpixel((x - 1, y + 1), C(mix((120, 125, 140), a, 0.3)))
    for x, y in ((2, 8), (3, 9), (4, 10), (5, 11), (6, 12), (7, 13)):
        im.putpixel((x, y), C(a, 0.8))
        im.putpixel((x + 1, y), C(a, 0.55))
    for x, y in ((3, 12), (2, 13)):
        im.putpixel((x, y), C((70, 50, 40)))
    rect(im, 0, 14, 1, 15, G(mix(a, WHITE, 0.3)))
    return im


def orb(tier):
    a = TIERS[tier]
    im = blank()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if d <= 5.2:
                hl = max(0.0, 1 - math.hypot(x - 5.5, y - 5.5) / 4)
                im.putpixel((x, y), G(mix(a, WHITE, 0.6 * hl), 0.7 + 0.3 * (1 - d / 5.2)))
            elif d <= 6.2:
                im.putpixel((x, y), C(a, 0.35))
    return im


# ---------- isometric renderer ----------
AMB = 0.8


class Scene:
    def __init__(self, S=3):
        self.S, self.boxes, self.bills = S, [], []

    def box(self, x, y, z, w, h, d, top, side=None, east=None, bias=0):
        self.boxes.append((x, y, z, w, h, d, top, side or top, east or side or top, bias))

    def parts(self, bx, by, bz, parts):
        for p in parts:
            x, y, z, w, h, d, t, sd = p[:8]
            self.box(bx * 16 + x, by * 16 + y, bz * 16 + z, w, h, d, t, sd, bias=1 if p[8:] == ("glass",) else 0)

    def block(self, bx, by, bz, top, side=None):
        self.box(bx * 16, by * 16, bz * 16, 16, 16, 16, top, side)

    def ground(self, nx, nz, texfn):
        for x in range(nx):
            for z in range(nz):
                t = texfn(x, z)
                self.block(x, -1, z, t)

    def bill(self, x, y, z, sprite):
        self.bills.append((x, y, z, sprite))

    def proj(self, x, y, z):
        return ((x - z) * self.S, (x + z) * self.S / 2 - y * self.S)

    def render(self, path, pad=14):
        pts = [self.proj(x + a, y + b, z + c) for (x, y, z, w, h, d, *_) in self.boxes
               for a in (0, w) for b in (0, h) for c in (0, d)]
        pts += [(p[0] + dx, p[1] + dy) for (x, y, z, sp) in self.bills for p in [self.proj(x, y, z)]
                for dx in (-8 * self.S, 8 * self.S) for dy in (-8 * self.S, 8 * self.S)]
        mx, my = min(p[0] for p in pts), min(p[1] for p in pts)
        W = int(max(p[0] for p in pts) - mx) + 2 * pad
        H = int(max(p[1] for p in pts) - my) + 2 * pad
        img = Image.new("RGB", (W, H), (9, 8, 14))
        glow = Image.new("RGB", (W, H), (0, 0, 0))
        dr, dg = ImageDraw.Draw(img, "RGBA"), ImageDraw.Draw(glow)

        def P(x, y, z):
            px, py = self.proj(x, y, z)
            return (px - mx + pad, py - my + pad)

        def face(tex, n, m, quad, f):
            u0 = (16 - n) // 2 if n <= 16 else 0
            v0 = (16 - m) // 2 if m <= 16 else 0
            for j in range(m):
                for i in range(n):
                    c = tex.getpixel(((u0 + i) % 16, (v0 + j) % 16))
                    if c[3] == 0:
                        continue
                    poly = [P(*q) for q in quad(i, j)]
                    if c[3] == 254:
                        dg.polygon(poly, fill=c[:3])
                        dr.polygon(poly, fill=c[:3], outline=c[:3])
                    elif c[3] == 255:
                        col = tuple(round(v * f * AMB) for v in c[:3])
                        dr.polygon(poly, fill=col, outline=col)
                    else:
                        dr.polygon(poly, fill=tuple(round(v * f) for v in c[:3]) + (c[3],))

        key = lambda b: b[0] + b[3] / 2 + b[2] + b[5] / 2 + (b[1] + b[4] / 2) * 0.5 + b[9] * 10000
        for (x, y, z, w, h, d, top, side, east, _) in sorted(self.boxes, key=key):
            face(top, w, d, lambda i, j: [(x + i, y + h, z + j), (x + i + 1, y + h, z + j),
                                          (x + i + 1, y + h, z + j + 1), (x + i, y + h, z + j + 1)], 1.0)
            face(side, w, h, lambda i, k: [(x + i, y + h - k, z + d), (x + i + 1, y + h - k, z + d),
                                           (x + i + 1, y + h - k - 1, z + d), (x + i, y + h - k - 1, z + d)], 0.8)
            face(east, d, h, lambda u, k: [(x + w, y + h - k, z + d - u), (x + w, y + h - k, z + d - u - 1),
                                           (x + w, y + h - k - 1, z + d - u - 1), (x + w, y + h - k - 1, z + d - u)], 0.62)
        for (x, y, z, sp) in self.bills:
            big = sp.resize((16 * self.S, 16 * self.S), Image.NEAREST)
            cx, cy = P(x, y, z)
            at = (int(cx - 8 * self.S), int(cy - 8 * self.S))
            em = Image.eval(big.getchannel("A"), lambda v: 255 if v == 254 else 0)
            glow.paste(big.convert("RGB"), at, em)
            solid_a = Image.eval(big.getchannel("A"), lambda v: 255 if v else 0)
            img.paste(big.convert("RGB"), at, solid_a)
        near = glow.filter(ImageFilter.GaussianBlur(2.5 * self.S)).point(lambda v: int(v * 0.55))
        far = glow.filter(ImageFilter.GaussianBlur(9 * self.S)).point(lambda v: int(v * 0.8))
        img = ImageChops.add(ImageChops.add(img, near), far)
        img.save(path, optimize=True)


# ---------- block definitions: textures, lineups, scenes ----------
def gtex(x, z):
    return noise(GROUND, "g%d" % ((x * 7 + z * 3) % 4))


BLOCKS = []  # filled below


def block(id_, page, title, blurb, opts):
    BLOCKS.append(dict(id=id_, page=page, title=title, blurb=blurb, opts=opts))


def bricks_lineup(sc, i, tier, s):
    t = deco_set(tier, s)
    x = i * 40
    sc.box(x, 0, 0, 16, 16, 16, t["polished"])
    sc.box(x, 16, 0, 16, 16, 16, t["chiseled"])
    sc.box(x + 16, 0, 0, 16, 16, 16, t["tiles"])
    sc.box(x, 0, 16, 16, 8, 16, t["bricks"])
    sc.box(x, 8, 16, 16, 8, 8, t["bricks"])
    sc.box(x + 16, 0, 16, 16, 8, 16, t["bricks"])


def bricks_scene(sc, tier, s):
    t = deco_set(tier, s)
    sc.ground(6, 4, lambda x, z: t["tiles"])
    for x in range(6):
        sc.block(x, 0, 0, t["polished"])
        for y in (1, 2):
            sc.block(x, y, 0, t["bricks"], t["chiseled"] if y == 1 and x in (1, 4) else t["bricks"])
    for x in (0, 1):
        sc.box(x * 16, 0, 16, 16, 8, 16, t["bricks"])
        sc.box(x * 16, 8, 16, 16, 8, 8, t["bricks"])
    sc.box(48, 0, 32, 16, 8, 16, t["polished"])
    sc.box(64, 0, 32, 16, 8, 16, t["polished"])
    sc.box(4, 0, 52, 8, 16, 8, t["polished"], t["bricks"])
    sc.box(12, 0, 53, 20, 14, 6, t["polished"], t["bricks"])
    sc.box(32, 0, 52, 8, 16, 8, t["polished"], t["bricks"])


block("bricks", "building", "Draconic building set",
      "Polished, brick, tile and chiseled blocks per tier, each with stairs, slabs and walls. Light 0. "
      "8 stone or deepslate around 1 tier ingot makes 8 polished; the rest from the stonecutter.",
      [("A", "Tier mortar", "Tier-coloured mortar and frame lines: the loudest tier look.", "A"),
       ("B", "Steel mortar", "Steel-grey joints; the tier shows only as small brackets, dots and gems. Calm for big builds.", "B"),
       ("C", "Dark joints", "Near-black joints with a tier underline on every brick; between A and B.", "C")])


def rune_lineup(sc, i, tier, s):
    fr = rune(tier, s)
    sc.box(i * 24, 0, 0, 16, 16, 16, fr[0])
    sc.box(i * 24, 16, 0, 16, 16, 16, fr[3])


def rune_scene(sc, tier, s):
    fr = rune(tier, s)
    sc.ground(5, 4, lambda x, z: fr[(x + z) % 8] if 1 <= x <= 2 and z >= 2 else gtex(x, z))
    for x in range(5):
        for y in (0, 1):
            sc.block(x, y, 0, fr[(x * 3 + y) % 8])
    for y in range(3):
        sc.block(4, y, 2, fr[(y * 2 + 1) % 8])


block("rune", "building", "Rift rune stone",
      "Dark stone with glowing runes, animated. Light 6. Stone + Rift crystal dust; stonecutter for the other cuts.",
      [("A", "Scattered runes", "Four runes over the face, each flickers on its own beat.", "A"),
       ("B", "Rune band", "Stone-brick top and bottom, a band of three runes with a slow light sweep.", "B"),
       ("C", "Rift veins", "Glowing cracks with a pulse running through them.", "C")])


def conduit_run(sc, tier, s, x0, z0, length, axis="x", y0=0, f=0):
    h, d = CONDUIT[s]
    side = conduit(tier, s)[f]
    cap = conduit_cap(tier, s)
    if axis == "x":
        sc.box(x0, y0, z0 - d // 2, length, h, d, side, side, cap)
    else:
        rot = side.rotate(90)
        sc.box(x0 - d // 2, y0, z0, d, h, length, rot, cap, side)


def conduit_lineup(sc, i, tier, s):
    sc.box(i * 40, -4, 0, 32, 4, 24, noise(GRAPH, "pl"), noise(GRAPH, "pl"))
    conduit_run(sc, tier, s, i * 40, 12, 32)


def conduit_scene(sc, tier, s):
    pol = deco_set(tier, "B")["polished"]
    sc.ground(6, 4, lambda x, z: pol)
    for x in range(6):
        for y in (0, 1):
            sc.block(x, y, 0, pol)
    lampt = lamp(tier, "A", True)
    sc.block(5, 0, 2, lampt)
    conduit_run(sc, tier, s, 0, 40, 80, f=0)
    conduit_run(sc, tier, s, 40, 16, 22, axis="z", f=3)
    h, d = CONDUIT[s]
    side = conduit(tier, s)[5].rotate(90)
    sc.box(40 - d // 2, 0, 16, d, 32, h if s != "B" else 2, conduit_cap(tier, s), side, side)


block("conduit", "building", "Energy conduit trim",
      "Thin line blocks that join up like walls or panes and show energy flowing, tier coloured. Light 7. "
      "Draconium ingot + glass + tier dust makes a stack.",
      [("A", "Glass pipe", "6x6 steel pipe, collars at every block joint, energy packets flow inside a glass window.", "A"),
       ("B", "Floor trim", "2 px high flat strip with a glowing centre line; place on floors, walls and ceilings.", "B"),
       ("C", "Ribbed cable", "8x8 graphite cable; tier rings light up one after another.", "C")])


def light_lineup(sc, i, tier, s):
    b = light_boxes(s, tier)
    sc.parts(i * 1.25, 0, 0, b)


def light_scene(sc, tier, s):
    t = deco_set(tier, "B")
    sc.ground(6, 4, lambda x, z: t["tiles"])
    for x in range(5):
        for y in (0, 1):
            sc.block(x, y, 0, t["bricks"])
    for y in range(3):
        sc.block(5, y, 2, t["polished"])
    sc.block(4, 2, 2, t["polished"])
    sc.block(3, 2, 2, t["polished"])
    b = light_boxes(s, tier)
    for x in (0, 2):
        sc.parts(x, 1, 1, light_variant(b, "wall"))
    for x, z in ((1, 2), (1, 3), (0, 3), (4, 3)):
        sc.parts(x, 0, z, b)
    sc.parts(4, 1, 2, light_variant(b, "ceiling"))
    sc.parts(3, 1, 2, light_variant(b, "ceiling"))


block("lights", "lights", "Crystal lights",
      "Small tier crystals that light up like torches: floor, wall and ceiling placement. Light 14, optional redstone off. "
      "Draconium dust + a tier crystal shard makes 4.",
      [("A", "Shard torch", "A crystal on a slim graphite stem with a steel foot; closest to a torch.", "A"),
       ("B", "Cluster", "Three crystals on a trimmed plate.", "B"),
       ("C", "Caged", "A crystal inside a small steel cage.", "C")])


def lamp_lineup(sc, i, tier, s):
    sc.box(i * 24, 0, 0, 16, 16, 16, lamp(tier, s, True))
    sc.box(i * 24, 16, 0, 16, 16, 16, lamp(tier, s, False))


def lamp_scene(sc, tier, s):
    pol = deco_set(tier, "B")
    sc.ground(6, 4, lambda x, z: pol["tiles"])
    on, off = lamp(tier, s, True), lamp(tier, s, False)
    for x in range(6):
        for y in range(3):
            lit = (x, y) in ((1, 1), (4, 1), (4, 2), (1, 2))
            sc.block(x, y, 0, on if lit and x > 2 else off if lit else pol["polished"])
    sc.block(1, 0, 2, off)
    sc.block(3, 0, 2, on)
    sc.block(5, 0, 2, on)
    sc.block(5, 1, 2, on)


block("lamps", "lights", "Rift lamps",
      "Full-block lamps that glow in the tier colour, on/off with redstone, with a slow pulse. Light 15. "
      "Redstone lamp + tier ingot. Left half of each scene is off, right half on.",
      [("A", "Lattice", "Steel frame, glowing glass split into four panes.", "A"),
       ("B", "Core", "Graphite block with a round glowing core and tier corner brackets.", "B"),
       ("C", "Bars", "Three light bars between steel ribs.", "C")])


def lantern_lineup(sc, i, tier, s):
    sc.parts(i * 1.25, 0, 0, lantern_boxes(s, tier))


def lantern_scene(sc, tier, s):
    t = deco_set(tier, "B")
    sc.ground(6, 4, lambda x, z: t["tiles"])
    for x in range(5):
        for y in (0, 1):
            sc.block(x, y, 0, t["bricks"])
    for y in range(3):
        sc.block(5, y, 2, t["polished"])
    sc.block(4, 2, 2, t["polished"])
    sc.block(3, 2, 2, t["polished"])
    b = lantern_boxes(s, tier)
    sc.parts(3, 1, 2, hang(b))
    sc.parts(4, 1, 2, hang(b))
    for x, z in ((1, 2), (0, 3), (2, 3)):
        sc.parts(x, 0, z, b)
    sc.parts(1, 2, 0, b)


block("lanterns", "lights", "Crystal lanterns",
      "Standing or hanging lanterns with a tier crystal inside. Light 15. Lantern + tier crystal shard.",
      [("A", "Cage lantern", "Vanilla-lantern size: glowing glass sides, steel cap.", "A"),
       ("B", "Floating crystal", "A crystal held between two plates by four posts.", "B"),
       ("C", "Pillar lantern", "Slim glass column with a crystal finial.", "C")])


def fence_row(sc, tier, s, z, xs, gate_x=None):
    p = fence_parts(s, tier)
    for x in xs:
        if x == gate_x:
            sc.parts(x, 0, z, p["gate"])
        else:
            sc.parts(x, 0, z, p["post"])
    for x in xs[:-1]:
        for (y, h, d, tex) in p["rails"]:
            a = x * 16 + (10 if x != gate_x else 16)
            b = (x + 1) * 16 + (6 if x + 1 != gate_x else 0)
            sc.box(a, y, z * 16 + 8 - d // 2, b - a, h, d, tex, tex, tex)


def wall_row(sc, tier, s, z, x0, x1, posts):
    t, post = wall_parts(s, tier)
    for x in posts:
        sc.parts(x, 0, z, post)
    sc.box(x0 * 16 + 12, 0, z * 16 + 5, (x1 - x0) * 16 - 8, 14, 6, t["polished"], t["bricks"], t["bricks"])


def fence_lineup(sc, i, tier, s):
    fence_row(sc, tier, s, 0, [i * 2, i * 2 + 1])


def fence_scene(sc, tier, s):
    sc.ground(7, 4, gtex)
    wall_row(sc, tier, s, 0, 0, 6, (0, 3, 6))
    fence_row(sc, tier, s, 2, list(range(7)), gate_x=3)


block("fences", "fences", "Crystal fences, gates and walls",
      "Graphite posts in the tier trim with small glowing crystals. Fence, fence gate and wall per tier. "
      "Light 7 (the crystals). Walls reuse the matching building-set bricks (A/B/C).",
      [("A", "Crystal caps", "Graphite posts with a tier band and a crystal on top; graphite rails with a steel edge.", "A"),
       ("B", "Energy rails", "Slim steel posts; the rails are thin glowing tier beams.", "B"),
       ("C", "Heavy panels", "Thick posts with a glowing inset band, solid panels with a tier stripe.", "C")])


def ped_place(sc, bx, bz, tier, s, item):
    boxes, iy = pedestal_boxes(s, tier)
    sc.parts(bx, 0, bz, boxes)
    sc.bill(bx * 16 + 8, iy, bz * 16 + 8, item)


def ped_lineup(sc, i, tier, s):
    ped_place(sc, i * 1.25, 0, tier, s, sword(tier))


def ped_scene(sc, tier, s):
    t = deco_set(tier, "B")
    sc.ground(5, 3, lambda x, z: t["polished"])
    for x in range(5):
        for y in (0, 1):
            sc.block(x, y, 0, t["bricks"], t["chiseled"] if (x, y) == (2, 1) else t["bricks"])
    ped_place(sc, 0, 1, tier, s, sword(tier))
    ped_place(sc, 2, 1, tier, s, orb(tier))
    ped_place(sc, 4, 1, tier, s, sword(tier))


block("pedestal", "fences", "Trophy pedestal",
      "Display plinth for gear and Guardian drops: shows one item, no function. Light 0-7. "
      "Polished block + glass + tier ingot.",
      [("A", "Column", "Square column, a glowing tier ring on the top plate, the item floats above.", "A"),
       ("B", "Glass case", "Low plinth with a glass case over the item.", "B"),
       ("C", "Spire", "Slim column with a glowing gauge line and a small top plate.", "C")])

RENDER = {"bricks": (bricks_lineup, bricks_scene), "rune": (rune_lineup, rune_scene),
          "conduit": (conduit_lineup, conduit_scene), "lights": (light_lineup, light_scene),
          "lamps": (lamp_lineup, lamp_scene), "lanterns": (lantern_lineup, lantern_scene),
          "fences": (fence_lineup, fence_scene), "pedestal": (ped_lineup, ped_scene)}


def tex_rows(bid, tier, s):
    """Rows shown in the texture table: label -> Image or list of frames."""
    a = TIERS[tier]
    if bid == "bricks":
        return deco_set(tier, s)
    if bid == "rune":
        return {"face (animated)": rune(tier, s)}
    if bid == "conduit":
        return {"run (animated)": conduit(tier, s), "end": conduit_cap(tier, s)}
    if bid == "lights":
        return {"crystal": gem(tier), "item": light_icon(tier, s)}
    if bid == "lamps":
        return {"on (pulse)": [lamp(tier, s, True, f) for f in range(16)], "off": lamp(tier, s, False)}
    if bid == "lanterns":
        b = lantern_boxes(s, tier)
        return {"body side": b[1][7] if s != "B" else gem(tier)}
    if bid == "fences":
        p = fence_parts(s, tier)
        return {"post side": p["post"][0][7], "rail": p["rails"][0][3]}
    boxes, _ = pedestal_boxes(s, tier)
    return {"top": boxes[-1][6] if s != "B" else boxes[0][6], "side": boxes[1][7] if s != "B" else boxes[0][7]}


def light_icon(tier, s):
    a = TIERS[tier]
    im = blank()
    if s == "A":
        rect(im, 7, 8, 8, 14, C(GBASE, 1.3))
        rect(im, 5, 14, 10, 15, C(STEEL[1]))
        for y in range(2, 8):
            w = 2 if y in (2, 7) else 3
            rect(im, 8 - w // 2 - 1, y, 7 + w // 2, y, G(a, 0.9 if y > 4 else 1))
        im.putpixel((7, 3), G(mix(a, WHITE, 0.6)))
    elif s == "B":
        rect(im, 1, 13, 14, 15, C(GBASE, 1.2))
        rect(im, 1, 14, 14, 14, C(a, 0.9))
        for cx, top, half, lean in ((7, 1, 2, 0), (4, 5, 1, -1), (11, 6, 1, 1), (2, 9, 1, -1), (13, 9, 1, 1)):
            for y in range(top, 13):
                t = min(1.0, (y - top) / 3)  # pointed: widens over the first 3 rows
                hw = max(0, round(half * t))
                sx = cx + round(lean * (1 - (y - top) / (13 - top)) * 2)
                for x in range(sx - hw, sx + hw + 1):
                    c = mix(a, WHITE, 0.5) if x < sx else a if x == sx else mix(a, (0, 0, 0), 0.35)
                    im.putpixel((x, y), G(c))
                im.putpixel((sx - hw - 1 if hw else sx, y), C(EDGE)) if hw and sx - hw - 1 >= 0 else None
    else:
        ring(im, 3, 2, 12, 14, C(STEEL[1]))
        rect(im, 4, 2, 11, 2, C(STEEL[3]))
        rect(im, 4, 14, 11, 14, C(STEEL[3]))
        rect(im, 6, 5, 9, 11, G(a, 0.9))
        im.putpixel((6, 6), G(mix(a, WHITE, 0.6)))
    return im


# ---------- output ----------
def save_tex(img_or_frames, name):
    path = os.path.join(IMG, name + ".png")
    if isinstance(img_or_frames, list):
        fr = img_or_frames
        strip_im = Image.new("RGBA", (16, 16 * len(fr)))
        for i, f in enumerate(fr):
            strip_im.paste(f, (0, 16 * i))
        strip_im.save(path)
        return '<span class="px anim" style="--n:%d;background-image:url(deco/%s.png)"></span>' % (len(fr), name)
    img_or_frames.save(path)
    return '<img class="px" src="deco/%s.png" alt="">' % name


PAGES = {"building": "Building blocks", "lights": "Lights", "fences": "Fences, walls and display"}

CSS = """
:root{--bg:#0f0d15;--panel:#1a1723;--line:#2d2838;--fg:#ece8f4;--dim:#b4aec4;--accent:#b46bff;color-scheme:dark}
*{box-sizing:border-box}
body{margin:0;background:var(--bg);color:var(--fg);font:15px/1.5 Inter,system-ui,sans-serif}
.wrap{max-width:1320px;margin:0 auto;padding:24px 16px 48px;display:grid;gap:28px}
h1{font:700 32px "Courier New",monospace;margin:0}h2{font:700 24px "Courier New",monospace;margin:0}
h3{margin:0;font-size:17px}p{margin:0;color:var(--dim);max-width:80ch}
nav{display:flex;gap:16px;flex-wrap:wrap}nav a{color:var(--accent)}nav a[aria-current]{color:var(--fg);text-decoration:none}
.bar{position:sticky;top:0;z-index:2;background:var(--panel);border:1px solid var(--line);padding:10px 14px;display:flex;gap:10px;align-items:center;flex-wrap:wrap}
.bar button{font:inherit;background:none;color:var(--fg);border:1px solid var(--line);padding:5px 12px;cursor:pointer}
.bar button[aria-pressed=true]{border-color:currentColor;font-weight:600}
section{display:grid;gap:14px;border-top:1px solid var(--line);padding-top:20px}
.opts{display:grid;grid-template-columns:repeat(auto-fit,minmax(380px,1fr));gap:16px}
article{background:var(--panel);border:1px solid var(--line);padding:14px;display:grid;gap:10px;align-content:start}
.tag{display:inline-block;background:var(--line);color:var(--fg);padding:0 8px;margin-right:6px;font-family:monospace}
table{border-collapse:collapse}td,th{padding:3px 6px 3px 0;font-size:12px;color:var(--dim);font-weight:400;text-align:left;vertical-align:middle}
.px{width:56px;height:56px;image-rendering:pixelated;display:block;background-size:100% calc(var(--n,1)*100%)}
.anim{animation:play calc(var(--n)*.14s) steps(var(--n)) infinite}
@keyframes play{from{background-position:0 0}to{background-position:0 calc(var(--n)*-56px)}}
.render{width:100%;height:auto;image-rendering:pixelated;background:#09080e;border:1px solid var(--line)}
.lbl{font-size:12px;text-transform:uppercase;letter-spacing:.08em;color:var(--dim)}
"""

JS = """
const T=['drake','wyvern','draconic','chaotic'];
function setTier(t){document.querySelectorAll('img.scene').forEach(i=>i.src='deco/'+i.dataset.b+'_'+i.dataset.o+'_scene_'+t+'.png');
document.querySelectorAll('.bar button').forEach(b=>b.setAttribute('aria-pressed',b.dataset.t===t));}
document.querySelectorAll('.bar button').forEach(b=>b.onclick=()=>setTier(b.dataset.t));
"""


def write_pages():
    os.makedirs(IMG, exist_ok=True)
    for page, ptitle in PAGES.items():
        nav = " ".join('<a href="deco-%s.html"%s>%s</a>' % (p, ' aria-current="page"' if p == page else "", t)
                       for p, t in PAGES.items())
        tierbtn = "".join('<button data-t="%s" aria-pressed="%s" style="color:#%02x%02x%02x">%s</button>'
                          % ((t, str(t == "draconic").lower()) + TIERS[t] + (t.title(),)) for t in TIERS)
        body = []
        for b in [b for b in BLOCKS if b["page"] == page]:
            lineup_fn, scene_fn = RENDER[b["id"]]
            arts = []
            for key, name, note, s in b["opts"]:
                stem = "%s_%s" % (b["id"], key)
                sc = Scene(S=4)
                for i, tier in enumerate(TIERS):
                    lineup_fn(sc, i, tier, s)
                sc.render(os.path.join(IMG, stem + "_lineup.png"))
                for tier in TIERS:
                    sc = Scene(S=4 if b["page"] != "building" else 3)
                    scene_fn(sc, tier, s)
                    sc.render(os.path.join(IMG, "%s_scene_%s.png" % (stem, tier)))
                rows = {}
                for tier in TIERS:
                    for label, t in tex_rows(b["id"], tier, s).items():
                        rows.setdefault(label, []).append(
                            save_tex(t, "%s_%s_%s" % (stem, label.split(" ")[0], tier)))
                table = "<table><tr><th></th>%s</tr>%s</table>" % (
                    "".join("<th>%s</th>" % t.title() for t in TIERS),
                    "".join("<tr><th>%s</th>%s</tr>" % (l, "".join("<td>%s</td>" % c for c in cs)) for l, cs in rows.items()))
                arts.append(
                    '<article><h3><span class="tag">%s</span>%s</h3><p>%s</p>'
                    '<span class="lbl">16x16 textures</span>%s'
                    '<span class="lbl">All four tiers</span><img class="render" src="deco/%s_lineup.png" alt="%s %s, four tiers">'
                    '<span class="lbl">In the world</span><img class="render scene" data-b="%s" data-o="%s" src="deco/%s_scene_draconic.png" alt="%s %s in a small scene">'
                    '</article>' % (key, name, note, table, stem, b["title"], name, b["id"], key, stem, b["title"], name))
            body.append('<section id="%s"><h2>%s</h2><p>%s</p><div class="opts">%s</div></section>'
                        % (b["id"], b["title"], b["blurb"], "".join(arts)))
        html = ('<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">'
                '<title>DA decorative blocks: %s</title><style>%s</style></head><body><div class="wrap">'
                '<header style="display:grid;gap:8px"><h1>Decorative blocks: %s</h1>'
                '<p>Mockups for issue #67. Two or three design options per block. Textures are 16x16, drawn by '
                'tools/make_deco_mockups.py (our own art). Pick one option per block, or mix parts (for example "lamps B, but with A\'s off state").</p>'
                '<nav>%s</nav></header><div class="bar"><span class="lbl">Scene tier</span>%s</div>%s</div><script>%s</script></body></html>'
                % (ptitle, CSS, ptitle, nav, tierbtn, "".join(body), JS))
        with open(os.path.join(DOCS, "deco-%s.html" % page), "w", encoding="utf-8", newline="\n") as f:
            f.write(html)


if __name__ == "__main__":
    write_pages()
    n = len([f for f in os.listdir(IMG) if f.endswith(".png")])
    assert n > 8 * 3 * 6, n  # every block x option has a lineup + 4 scenes + textures
    print("wrote %d images and %d pages" % (n, len(PAGES)))
