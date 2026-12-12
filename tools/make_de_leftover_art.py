"""DA's own art for the last Draconic Evolution textures, models and crystal shader on DA blocks (issue #70 leftovers).

Usage: python -I tools/make_de_leftover_art.py
       python -I tools/make_de_leftover_art.py --scale 2   (HD resource pack, #78: the textures at twice the size
                                                           into src/hdpack, drawn again with finer detail; no OBJ, no preview)

Writes (every pixel and vertex is drawn here from shapes and colour maths; no DE, Brandon's Core or vanilla file is read):
  assets/draconicascension/textures/block/rift_beam.png                 32x32  Rift crystal beams (was DE's energy_beam_highlight)
  assets/draconicascension/textures/block/fusion_conductor_crystal.png  32x32  Fusion Conductor crystal (was DE's energy-crystal shader)
  assets/draconicascension/textures/block/compact_core_shell.png        64x32  Compact Core swirl shell (was DE's core shader + overlay)
  assets/draconicascension/models/block/compact_core_sphere.obj                Compact Core sphere mesh (was DE's energy_core_model.obj)
  docs/mockups/art-de-leftovers/preview.png                                    the textures above, 8x, on a dark sheet

Not written any more: compact_core_inner.png (16x, 32x and 64x). #441 (owner picked mockup E) replaced the pale
plasma with a nebula swirl drawn for that issue; core_inner() below is the old plasma, kept for reference only.
Not written any more: rift_rim.png (16x, 32x and 64x). #441 (owner picked mockup B, "Circuit rail") replaced the violet
panel with a graphite rail and a glowing cyan channel drawn for that issue; rift_rim() below is the old panel, kept for
reference only.

Texture shapes follow the renderers:
  rift_rim: every band face of RiftModel.ring maps the whole 0..1 square.
  rift_beam: RiftBeamFX draws the beam across u 0.5..1 (middle at 0.75) scrolling along v, and the end glow from the
    corner square u, v 0..0.53. It is drawn with an additive blend, so black is "nothing".
  fusion_conductor_crystal: crystal.obj maps every triangle as (0,0) (1,0) (0.5,1); CCL flips v on load.
  compact_core_*: the sphere is a plain longitude / latitude grid, u round the equator, v pole to pole. Both are pale
    (the renderer tints them: cyan, or orange for Chaotic).
"""
import math
import os
import struct
import sys
import zlib

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import hdkit as H  # noqa: E402  (scale option and HD pack paths, #78)

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "draconicascension")
TEX = os.path.join(ASSETS, "textures", "block")


# ---------------------------------------------------------------------- PNG (plain zlib/struct, no Pillow)

def png_bytes(w, h, px):
    """px: list of rows, each a list of (r, g, b, a)."""
    raw = bytearray()
    for y in range(h):
        raw.append(0)
        for x in range(w):
            raw.extend(clamp4(px[y][x]))

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b""))


def clamp4(c):
    return tuple(max(0, min(255, int(round(v)))) for v in c)


def write_png(path, px):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(png_bytes(len(px[0]), len(px), px))


def blank(w, h, c=(0, 0, 0, 0)):
    return [[c for _ in range(w)] for _ in range(h)]


def hash01(*k):
    n = 2166136261
    for v in k:
        n = ((n ^ (v & 0xFFFFFFFF)) * 16777619) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65536


def smooth(t):
    t = max(0.0, min(1.0, t))
    return t * t * (3 - 2 * t)


def value_noise(x, y, cell, wrap_x, seed):
    """Smooth value noise; wraps every wrap_x cells along x so a sphere's seam does not show."""
    gx, gy = x / cell, y / cell
    x0, y0 = int(math.floor(gx)), int(math.floor(gy))
    fx, fy = smooth(gx - x0), smooth(gy - y0)

    def g(i, j):
        return hash01(seed, i % wrap_x, j)

    a = g(x0, y0) + (g(x0 + 1, y0) - g(x0, y0)) * fx
    b = g(x0, y0 + 1) + (g(x0 + 1, y0 + 1) - g(x0, y0 + 1)) * fx
    return a + (b - a) * fy


# ---------------------------------------------------------------------- textures

def rift_rim(s=1):
    """Dark violet panel: brushed rows, light top bevel, dark bottom bevel, a small glowing rune slot in the middle.

    Old art, not written any more (#441: the owner picked the "Circuit rail" rim, drawn for that issue). Kept for reference.
    """
    if s > 1:
        return rift_rim_hd(s)
    base = (0x4E, 0x34, 0x7A)
    px = blank(16, 16)
    for y in range(16):
        for x in range(16):
            f = 1.0 + (0.06 if y % 3 == 0 else 0) + (hash01(7, x, y) - 0.5) * 0.12
            px[y][x] = tuple(c * f for c in base) + (255,)
    for i in range(16):
        px[0][i] = (0x9A, 0x7C, 0xD0, 255)
        px[1][i] = (0x72, 0x55, 0xA8, 255)
        px[14][i] = (0x34, 0x22, 0x55, 255)
        px[15][i] = (0x22, 0x16, 0x3A, 255)
    # rune slot: a short bright line with a dot each side
    for x in range(5, 11):
        px[7][x] = (0xD8, 0xB0, 0xFF, 255)
        px[8][x] = (0x8E, 0x5C, 0xD8, 255)
    for x in (3, 12):
        px[7][x] = (0xC0, 0x98, 0xF0, 255)
    return px


def rift_rim_hd(s):
    """rift_rim() at scale s (#78): finer brushing, a two-step bevel, a rune slot with a soft glow."""
    base = (0x4E, 0x34, 0x7A)
    c = H.Canvas(16, 16, s)
    c.fn(lambda u, v, old: H.shade(base, 1.0 + (0.06 if int(v * s) % 3 == 0 else 0)
                                   + (hash01(7, int(u * s), int(v * s)) - 0.5) * 0.12))
    c.rect(0, 0, 15, 0, (0x9A, 0x7C, 0xD0))
    c.rect(0, 1, 15, 1, (0x72, 0x55, 0xA8))
    c.rect(0, 14, 15, 14, (0x34, 0x22, 0x55))
    c.rect(0, 15, 15, 15, (0x22, 0x16, 0x3A))
    c.rect(0, 0, 15, 0.5 - 0.5 / s, (0xB8, 0xA0, 0xE4))  # bright top edge line
    c.rect(0, 15.5, 15, 15, (0x18, 0x10, 0x2A))
    c.shape(lambda u, v: abs(v - 8) < 1.6 and 4 < u < 12, (0xA0, 0x70, 0xF0, 50), (3, 6, 13, 10))  # glow
    c.rect(5, 7, 10, 7, (0xD8, 0xB0, 0xFF))
    c.rect(5, 8, 10, 8, (0x8E, 0x5C, 0xD8))
    c.rect(5, 7, 10, 7 - 0.5 + 0.5 / s, (0xF4, 0xE4, 0xFF))
    for x in (3, 12):
        c.disc(x + 0.5, 7.6, 0.6, (0xC0, 0x98, 0xF0))
        c.disc(x + 0.35, 7.45, 0.25, (0xF0, 0xE0, 0xFF))
    return [c.px[y * c.W:(y + 1) * c.W] for y in range(c.H)]


def rift_beam(s=1):
    """Right half: soft beam across u 0.5..1 with brighter streaks along v. Corner 0..0.53: round end glow."""
    n = 32 * s
    px = blank(n, n, (0, 0, 0, 255))
    for y in range(n):
        for x in range(n // 2, n):
            u = (x + 0.5) / n
            d = abs(u - 0.75) / 0.25          # 0 middle .. 1 edge
            core = (1 - smooth(d)) ** 1.6
            streak = 0.75 + 0.25 * math.sin(2 * math.pi * (y / n) * 2 + hash01(3, x) * 6.28)
            v = 255 * core * streak
            px[y][x] = (v, v, v, 255)
    c = 0.265 * n
    for y in range(17 * s):
        for x in range(17 * s):
            r = math.hypot(x + 0.5 - c, y + 0.5 - c) / c
            v = 255 * (1 - smooth(r)) ** 1.4
            px[y][x] = (v, v, v, 255)
    return px


def fusion_crystal(s=1):
    """Ice-white facet: soft translucent fill, bright edges, a thin chevron glyph near the middle, faint frost speckle.

    crystal.obj gives every triangle (0,0) (1,0) (0.5,1); CCL's OBJParser flips v, so in the image the base runs
    along the bottom row and the point is at the top middle. Drawn base-up below, then flipped."""
    n = 32 * s
    px = blank(n, n)
    ice, edge, glyph = (0xD8, 0xF0, 0xFF), (0xFF, 0xFF, 0xFF), (0x9C, 0xE8, 0xFF)
    for y in range(n):
        for x in range(n):
            u, v = (x + 0.5) / n, (y + 0.5) / n
            # distance to the triangle's three sides, in texture units (inside > 0)
            half = 0.5 * (1 - v)              # half width of the triangle at this v
            d_side = half - abs(u - 0.5)
            d_top = v
            d = min(d_side * 0.9, d_top)
            frost = (hash01(11, x, y) - 0.5) * 18
            if s > 1:  # finer frost: a soft sparkle grain at the real resolution
                frost += (hash01(13, x, y) > 0.97) * 30
            if d <= 0.06:
                a = 235
                c = edge
            else:
                t = smooth((d - 0.06) / 0.25)
                a = 200 - 70 * t
                c = tuple(ice[i] + (edge[i] - ice[i]) * (1 - t) * 0.5 + frost for i in range(3))
            px[y][x] = c + (a,)
    if s > 1:
        return fusion_glyph_hd(px, n, s, glyph)[::-1]
    # chevron glyph: a "V" opening upward, centre of the facet
    for i in range(7):
        for (gx, gy) in ((12 + i, 10 + i // 2), (19 - i, 10 + i // 2)):
            if 0 <= gx < n and 0 <= gy < n:
                px[gy][gx] = glyph + (255,)
    for gx in range(14, 18):
        px[18][gx] = glyph + (230,)
    return px[::-1]


def fusion_glyph_hd(px, n, s, glyph):
    """The chevron at scale s: two smooth strokes and the bar, anti-aliased (same place as the 16x pixels)."""
    c = H.Canvas(n // s, n // s, s)
    c.px = [p for row in px for p in row]
    c.line(12.5, 10.25, 18.5, 13.25, 1.0, glyph + (255,))
    c.line(19.5, 10.25, 13.5, 13.25, 1.0, glyph + (255,))
    c.line(14.5, 18.5, 17.5, 18.5, 1.0, glyph + (230,))
    return [c.px[y * c.W:(y + 1) * c.W] for y in range(c.H)]


def core_inner(s=1):
    """Pale plasma: two octaves of wrapping noise with bright vein lines where the noise crosses its middle."""
    w, h = 64 * s, 32 * s
    px = blank(w, h)
    for y in range(h):
        for x in range(w):
            a = value_noise(x, y, 8 * s, w // (8 * s), 21)
            b = value_noise(x, y, 4 * s, w // (4 * s), 22)
            m = 0.65 * a + 0.35 * b
            if s > 1:  # a third, finer octave: detail the 16x texture has no room for
                m = 0.9 * m + 0.1 * value_noise(x, y, 2 * s // 2 or 1, w // (2 * s // 2 or 1), 23)
            # vein half-width in noise units; at 64x a little wider so the lines keep their 32x weight on screen (#78)
            vein = 1 - smooth(abs(m - 0.5) / (0.06 if H.fine(s) == 1 else 0.06 + 0.012 * H.fine(s)))
            g = 150 + 80 * m + 60 * vein
            px[y][x] = (g, g, g, 255)
    return px


def core_shell(scale=1):
    """White swirl bands with see-through gaps, and a few bright sparks; alpha carries the pattern."""
    w, h = 64 * scale, 32 * scale
    px = blank(w, h)
    for y in range(h):
        for x in range(w):
            u, v = x / w, y / h
            s = math.sin(2 * math.pi * (3 * u + 1.5 * v) + 2.2 * math.sin(2 * math.pi * v))
            band = smooth((s - 0.1) / 0.8)
            spark = 1 if hash01(31, x // scale, y // scale) > 0.985 and (x % scale, y % scale) == (0, 0) else 0
            a = 30 + 150 * band + 70 * spark
            g = 205 + 50 * max(band, spark)
            px[y][x] = (g, g, g, a)
    return px


# ---------------------------------------------------------------------- sphere

def sphere_obj(lon=24, lat=12):
    """UV sphere of radius 1, quads only (pole rows as quads with two equal corners), wound counter-clockwise from outside."""
    lines = ["# Draconic Ascension Compact Core sphere; made by tools/make_de_leftover_art.py", "o Sphere"]
    vi = {}
    verts, uvs = [], []
    for j in range(lat + 1):
        th = math.pi * j / lat
        for i in range(lon + 1):
            ph = 2 * math.pi * i / lon
            verts.append((math.sin(th) * math.cos(ph), math.cos(th), math.sin(th) * math.sin(ph)))
            uvs.append((i / lon, 1 - j / lat))
            vi[(i, j)] = len(verts)
    for v in verts:
        lines.append("v %.5f %.5f %.5f" % v)
    for t in uvs:
        lines.append("vt %.5f %.5f" % t)
    for v in verts:
        lines.append("vn %.5f %.5f %.5f" % v)
    for j in range(lat):
        for i in range(lon):
            a, b, c, d = vi[(i, j)], vi[(i + 1, j)], vi[(i + 1, j + 1)], vi[(i, j + 1)]
            # outward CCW (checked: every face normal points away from the centre)
            lines.append("f " + " ".join("%d/%d/%d" % (k, k, k) for k in (a, b, c, d)))
    return "\n".join(lines) + "\n"


# ---------------------------------------------------------------------- preview sheet

def preview(textures):
    scale, pad = 8, 16
    w = pad + sum(len(t[0]) * scale + pad for t in textures)
    h = pad * 2 + max(len(t) for t in textures) * scale
    sheet = blank(w, h, (0x1A, 0x1C, 0x22, 255))
    ox = pad
    for t in textures:
        for y in range(len(t) * scale):
            for x in range(len(t[0]) * scale):
                r, g, b, a = clamp4(t[y // scale][x // scale])
                check = 0x30 if ((x // 8 + y // 8) % 2) else 0x26
                k = a / 255
                sheet[pad + y][ox + x] = (r * k + check * (1 - k), g * k + check * (1 - k), b * k + check * (1 - k), 255)
        ox += len(t[0]) * scale + pad
    return sheet


def hd(scale):
    """The textures at scale (2 = 32x) into the HD pack source (#78)."""
    tex = H.tex_dir(scale, "block")
    for name, f in (("rift_beam", rift_beam), ("fusion_conductor_crystal", fusion_crystal),
                    ("compact_core_shell", core_shell)):  # not compact_core_inner or rift_rim since #441 (see the top)
        write_png(os.path.join(tex, name + ".png"), f(scale))


def main():
    scale = H.scale_arg()
    if scale > 1:
        return hd(scale)
    made = {
        "rift_beam": rift_beam(),
        "fusion_conductor_crystal": fusion_crystal(),
        "compact_core_shell": core_shell(),
    }
    for name, px in made.items():
        write_png(os.path.join(TEX, name + ".png"), px)
    obj = os.path.join(ASSETS, "models", "block", "compact_core_sphere.obj")
    with open(obj, "w", newline="\n") as f:
        f.write(sphere_obj())
    write_png(os.path.join(ROOT, "docs", "mockups", "art-de-leftovers", "preview.png"), preview(list(made.values())))
    print("wrote", ", ".join(made), "+ compact_core_sphere.obj + preview.png")


if __name__ == "__main__":
    main()
