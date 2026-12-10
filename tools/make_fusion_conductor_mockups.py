"""Fusion Conductor (issue #70): ten DA texture sets for what RenderTileFusionConductor borrows today
(ring band, injector / arc beam, break particle), each shown on a whole-conductor mockup.

Usage: python -I tools/make_fusion_conductor_mockups.py          (mockup sheets)
       python -I tools/make_fusion_conductor_mockups.py ship     (the picked set into the assets)
       python -I tools/make_fusion_conductor_mockups.py ship --scale 2   (HD resource pack, #78: the picked set at 32x
                                                                         into src/hdpack; no Pillow needed)
The owner picked set 6, Runes, in game (2026-12); the other nine stay as mockups only.
Writes docs/mockups/art-chaos/fusion/<n>_<name>.png and overview.png.
The sheets are mockups; only "ship" writes assets. Every texture is drawn here from scratch; no DE, Brandon's Core or vanilla file is read.

Texture shapes follow the renderer: ring 16x16 (wrapped round the band), beam 32x32 with the beam across u 0-0.53
(columns 0-16) scrolling along v, particle 16x16. The crystal (DE's model + shader, untouched) is a stand-in sketch.
"""
import math
import math
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import hdkit as H  # noqa: E402  (also lets PIL imports work without Pillow)
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "docs", "mockups", "art-chaos", "fusion")
W = (255, 255, 255)
DRAKE, WYVERN, DRACONIC, CHAOTIC = (0x48, 0xB8, 0xFF), (0xA5, 0x64, 0xFF), (0xFF, 0x9D, 0x3E), (0xE9, 0x38, 0x51)


def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def sc(c, f):
    return tuple(max(0, min(255, round(v * f))) for v in c[:3])


def tex():
    return Image.new("RGBA", (16, 16), (0, 0, 0, 0))


# ---------- texture builders ----------
def band(base, seed, rim_hi=1.3, rim_lo=0.55, brush=6, rows=None):
    """Ring band: brushed metal rows, light top rim, dark bottom rim; rows = {y: colour} overrides."""
    im, r = tex(), random.Random(seed)
    for y in range(16):
        f = 1.0 + (0.05 if y % 4 == 1 else 0) - (0.07 if y % 4 == 3 else 0)
        for x in range(16):
            im.putpixel((x, y), sc(base, f + r.randint(-brush, brush) / 100) + (255,))
    for x in range(16):
        im.putpixel((x, 0), sc(base, rim_hi) + (255,))
        im.putpixel((x, 15), sc(base, rim_lo) + (255,))
    for y, c in (rows or {}).items():
        for x in range(16):
            im.putpixel((x, y), c + (255,))
    return im


def beam(core, edge, falloff=1.6, bands=0.15, width=8.0):
    """Beam profile across columns 0-16 (u 0-0.53 of 32 px), white-hot core fading to the edge colour."""
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    for x in range(17):
        d = min(1.0, abs(x - 8) / width)
        a = max(0, round(255 * (1 - d) ** falloff))
        c = mix(core, edge, min(1, d * 1.7))
        for y in range(32):
            k = 1.0 - bands * ((y // 3) % 2)
            im.putpixel((x, y), sc(c, k) + (a,))
    return im


def facets(pal, seed, rim=None, sparks=()):
    """Particle: diagonal facets from a 3-colour palette, optional rim and spark pixels."""
    im, r = tex(), random.Random(seed)
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), pal[((x + y) // 3 + (x - y) // 5) % 3] + (255,))
    for _ in range(5):
        im.putpixel((r.randrange(16), r.randrange(16)), mix(pal[0], W, 0.6) + (255,))
    for (x, y), c in sparks:
        im.putpixel((x, y), c + (255,))
    if rim:
        for i in range(16):
            for p in ((i, 0), (i, 15), (0, i), (15, i)):
                im.putpixel(p, rim + (255,))
    return im


def put(im, pts, c):
    for p in pts:
        im.putpixel(p, c + (255,))
    return im


def set1():  # current look, own pixels
    return ("Classic Storm", "today's look redrawn: light steel ring, ice-blue beam, ice particle",
            band((160, 162, 172), "1"), beam(W, (120, 200, 255)),
            facets([(214, 236, 246), (170, 210, 232), (120, 170, 206)], "1", rim=(88, 130, 168)))


def set2():
    ring = band((96, 108, 130), "2", rows={7: sc(DRAKE, 0.9), 8: sc(DRAKE, 0.7)})
    return ("Draconium", "blue-grey draconium steel with a drake-blue inlay, blue beam",
            ring, beam(W, DRAKE), facets([(150, 200, 240), (90, 150, 210), (50, 100, 160)], "2", rim=(30, 60, 110)))


def set3():
    ring = band((255, 170, 70), "3", rim_hi=1.15, rim_lo=0.5, brush=8)
    for x in range(0, 16, 4):
        put(ring, [(x, 6), (x + 1, 7), (x, 8), (x + 1, 9)], (255, 235, 150))
    return ("Awakened", "molten orange-gold awakened metal with flame flecks, amber beam",
            ring, beam((255, 245, 210), DRACONIC), facets([(255, 210, 90), (255, 150, 40), (200, 90, 20)], "3", rim=(120, 40, 10)))


def set4():
    ring = band((40, 26, 34), "4", rim_hi=1.6, rim_lo=0.6)
    for x in range(16):
        if x % 5 != 4:
            ring.putpixel((x, 8), CHAOTIC + (255,))
    put(ring, [(2, 5), (9, 11), (13, 4)], (255, 140, 150))
    return ("Chaos", "black chaos plating with a broken red seam, red beam with a hot core",
            ring, beam((255, 220, 225), CHAOTIC, falloff=1.2),
            facets([(30, 14, 22), (20, 9, 15), (58, 18, 32)], "4", sparks=[((4, 3), CHAOTIC), ((11, 9), CHAOTIC), ((6, 12), (255, 150, 160))]))


def set5():
    ring = band((70, 70, 80), "5")
    for x in range(16):
        c = (DRAKE, WYVERN, DRACONIC, CHAOTIC)[x // 4]
        ring.putpixel((x, 7), c + (255,))
        ring.putpixel((x, 8), sc(c, 0.7) + (255,))
    p = tex()
    for i, c in enumerate((DRAKE, WYVERN, DRACONIC, CHAOTIC)):
        x0, y0 = (i % 2) * 8, (i // 2) * 8
        for y in range(8):
            for x in range(8):
                edge = x in (0, 7) or y in (0, 7)
                p.putpixel((x0 + x, y0 + y), (sc(c, 0.55) if edge else mix(c, W, 0.15 * ((x + y) % 3 == 0))) + (255,))
    return ("Tier Bands", "steel ring with drake / wyvern / draconic / chaotic quarters, white beam",
            ring, beam(W, (200, 200, 255), falloff=2.0), p)


def set6():
    ring = band((44, 39, 60), "6", rim_hi=1.5)
    glyphs = [[(1, 5), (1, 6), (1, 7), (1, 8), (1, 9), (2, 7), (3, 5), (3, 9)],
              [(6, 5), (7, 6), (8, 7), (7, 8), (6, 9), (8, 5), (8, 9)],
              [(11, 5), (12, 5), (13, 5), (12, 6), (12, 7), (12, 8), (11, 9), (13, 9)]]
    for g in glyphs:
        put(ring, g, (110, 235, 255))
    return ("Runes", "dark graphite ring with glowing cyan runes (DA rune-stone look), cyan beam",
            ring, beam((230, 255, 255), (60, 220, 255)), facets([(44, 39, 60), (36, 32, 50), (47, 42, 63)], "6",
                                                                   sparks=[((4, 4), (110, 235, 255)), ((5, 4), (110, 235, 255)), ((10, 11), (110, 235, 255)), ((11, 11), (110, 235, 255))]))


def set7():
    ring = band((205, 160, 70), "7", rim_hi=1.25, rim_lo=0.5)
    for x in (1, 5, 9, 13):
        put(ring, [(x, 7), (x + 1, 7), (x, 8), (x + 1, 8)], (120, 85, 30))
        ring.putpixel((x, 7), (255, 230, 150, 255))
    return ("Brass Engine", "polished brass with rivets, warm white beam: a machine part look",
            ring, beam((255, 250, 235), (255, 200, 120)), facets([(230, 190, 100), (190, 140, 60), (140, 95, 35)], "7", rim=(90, 60, 20)))


def set8():
    ring = band((54, 58, 70), "8")
    zig = [(x, 6 + (x % 4 if x % 4 < 2 else 4 - x % 4)) for x in range(16)]
    put(ring, zig, (255, 230, 90))
    put(ring, [(x, y + 1) for x, y in zig], (180, 140, 30))
    return ("Lightning", "dark slate ring with a yellow zigzag, electric yellow-white beam",
            ring, beam(W, (255, 225, 80), falloff=1.3),
            facets([(70, 74, 88), (54, 58, 70), (40, 44, 54)], "8", sparks=[((x, 7 + (x % 2)), (255, 230, 90)) for x in range(2, 14)]))


def set9():
    ring = band((24, 28, 60), "9", rim_hi=2.0, brush=3)
    r = random.Random("stars")
    for _ in range(9):
        ring.putpixel((r.randrange(16), r.randrange(2, 14)), (235, 240, 255, 255))
    put(ring, [(4, 7), (11, 9)], (150, 180, 255))
    return ("Celestial", "midnight ring full of stars (the Celestial Manipulator's sky), pale lilac beam",
            ring, beam(W, (170, 150, 255)),
            facets([(30, 34, 72), (22, 26, 56), (40, 44, 90)], "9", sparks=[((3, 4), W), ((10, 2), W), ((12, 11), W), ((6, 13), (170, 190, 255))]))


def set10():
    ring = band((235, 238, 245), "10", rim_hi=1.0, rim_lo=0.7, brush=2)
    for x in range(16):
        ring.putpixel((x, 4), (170, 225, 245, 255))
        ring.putpixel((x, 11), (170, 225, 245, 255))
    put(ring, [(3, 7), (3, 8), (11, 7), (11, 8)], (90, 200, 240))
    return ("Frost Porcelain", "white enamel ring with ice-blue piping, matching the ice crystal; ice beam",
            ring, beam(W, (150, 225, 255), falloff=2.0),
            facets([(245, 248, 252), (215, 235, 245), (170, 215, 235)], "10", rim=(150, 200, 225)))


SETS = [set1, set2, set3, set4, set5, set6, set7, set8, set9, set10]


# ---------- whole-conductor render ----------
S = 480
CX, CY = 240, 210


def P(a, r, y, tilt=0.3):
    return (CX + math.cos(a) * r, y + math.sin(a) * r * tilt)


def draw_ring(dr, ring, front):
    """Band: top surface (4 radial strips) and wall (4 strips), texture wrapped 4 times round."""
    N, Ro, Ri, h = 72, 150, 128, 14
    for i in range(N):
        a0, a1 = i * 2 * math.pi / N, (i + 1) * 2 * math.pi / N
        if (math.sin((a0 + a1) / 2) > 0) != front:
            continue
        u = (i * 64 // N) % 16
        r_wall = Ro if front else Ri
        shade = 0.72 if front else 0.5
        for k in range(4):  # wall below the top surface
            y0, y1 = CY + k * h / 4, CY + (k + 1) * h / 4
            c = sc(ring.getpixel((u, 8 + k * 2)), shade)
            q = [P(a0, r_wall, y0), P(a1, r_wall, y0), P(a1, r_wall, y1), P(a0, r_wall, y1)]
            dr.polygon(q, fill=c, outline=c)
        for k in range(4):  # top surface, outer to inner
            ra, rb = Ro - (Ro - Ri) * k / 4, Ro - (Ro - Ri) * (k + 1) / 4
            c = ring.getpixel((u, k * 2))[:3]
            q = [P(a0, ra, CY), P(a1, ra, CY), P(a1, rb, CY), P(a0, rb, CY)]
            dr.polygon(q, fill=c, outline=c)


def crystal(img, glow):
    """Stand-in for DE's crystal (model + shader, not changed): an inverted ice bipyramid."""
    dr, dg = ImageDraw.Draw(img), ImageDraw.Draw(glow)
    top, wl, wr, mid, tip = (CX, CY - 125), (CX - 46, CY - 55), (CX + 46, CY - 55), (CX + 6, CY - 40), (CX, CY + 80)
    dr.polygon([top, wl, mid], fill=(232, 246, 240))
    dr.polygon([top, mid, wr], fill=(196, 222, 214))
    dr.polygon([wl, mid, tip], fill=(176, 206, 198))
    dr.polygon([mid, wr, tip], fill=(140, 176, 170))
    dg.polygon([top, wl, tip, wr], fill=(34, 44, 42))


def line_beam(glow, a, b, prof, width):
    """Additive beam from a to b: one stroke per profile column, coloured by it and weighted by its alpha."""
    dg = ImageDraw.Draw(glow)
    dx, dy = b[0] - a[0], b[1] - a[1]
    n = math.hypot(dx, dy) or 1
    px, py = -dy / n, dx / n
    for col in range(17):
        r, g, bl, al = prof.getpixel((col, 0))
        if not al:
            continue
        o = (col - 8) / 8 * width
        c = tuple(round(v * al / 255) for v in (r, g, bl))
        dg.line([(a[0] + px * o, a[1] + py * o), (b[0] + px * o, b[1] + py * o)], fill=c, width=2)


def iso_block(dr, x, y, s, top, side):
    """A plain iso cube (core frame / injector stand-ins, not DE art): top diamond at (x, y), half-width s."""
    t = [(x, y - s / 2), (x + s, y), (x, y + s / 2), (x - s, y)]
    dr.polygon(t, fill=top)
    dr.polygon([t[3], t[2], (t[2][0], t[2][1] + s), (t[3][0], t[3][1] + s)], fill=side)
    dr.polygon([t[2], t[1], (t[1][0], t[1][1] + s), (t[2][0], t[2][1] + s)], fill=sc(side, 0.75))
    return t


def render(ring, prof, particle):
    img = Image.new("RGB", (S, S), (14, 12, 20))
    glow = Image.new("RGB", (S, S), (0, 0, 0))
    dr = ImageDraw.Draw(img)
    corners = iso_block(dr, CX, 400, 120, (58, 56, 66), (42, 40, 50))  # fusion core below (stand-in)
    inj = [iso_block(dr, 52, 360, 28, (78, 76, 86), (52, 50, 60))[2], iso_block(dr, 428, 360, 28, (78, 76, 86), (52, 50, 60))[2]]
    draw_ring(dr, ring, front=False)
    crystal(img, glow)
    draw_ring(dr, ring, front=True)
    for t in inj:  # injector beams
        line_beam(glow, (CX + (t[0] - CX) * 0.12, CY + 10), (t[0], t[1] - 14), prof, 6)
    r = random.Random(7)
    for c in (corners[3], corners[1]):  # two crafting arcs to the frame corners
        prev, tip = (CX, CY + 80), c
        for k in range(1, 9):
            t = k / 8
            p = (CX + (tip[0] - CX) * t, CY + 80 + (tip[1] - CY - 80) * t)
            if k < 8:
                amp = math.sin(math.pi * t) * 26
                p = (p[0] + r.uniform(-amp, amp), p[1] + r.uniform(-amp, amp) * 0.5)
            line_beam(glow, prev, p, prof, 4)
            prev = p
    for (x, y) in ((150, 452), (330, 446), (288, 466)):  # a few break particles (4x4 bits of the particle)
        bit = particle.crop(((x * 3) % 12, (y * 5) % 12, (x * 3) % 12 + 4, (y * 5) % 12 + 4)).resize((16, 16), Image.NEAREST)
        img.paste(bit.convert("RGB"), (x, y), bit)
    near = glow.filter(ImageFilter.GaussianBlur(3))
    far = glow.filter(ImageFilter.GaussianBlur(14)).point(lambda v: int(v * 0.7))
    return ImageChops.add(ImageChops.add(img, glow), ImageChops.add(near, far))


try:
    FONT, BIG = ImageFont.load_default(16), ImageFont.load_default(26)
except TypeError:
    FONT = BIG = ImageFont.load_default()
BG, FG, DIM = (22, 20, 28), (230, 228, 236), (150, 146, 160)


def swatch(im, t, x, y, z, label, dr):
    big = t.resize((t.width * z, t.height * z), Image.NEAREST)
    im.paste((40, 38, 48), (x - 2, y - 2, x + big.width + 2, y + big.height + 2))
    im.paste(big, (x, y), big)
    dr.text((x, y + big.height + 6), label, fill=DIM, font=FONT)


def main():
    os.makedirs(OUT, exist_ok=True)
    thumbs = []
    for n, fn in enumerate(SETS, 1):
        name, blurb, ring, prof, particle = fn()
        slug = f"{n:02d}_{name.lower().replace(' ', '_')}"
        view = render(ring, prof, particle)
        sheet = Image.new("RGB", (S + 300, S + 110), BG)
        dr = ImageDraw.Draw(sheet)
        dr.text((20, 16), f"{n}. {name}", fill=FG, font=BIG)
        dr.text((20, 48), blurb, fill=DIM, font=FONT)
        sheet.paste(view, (0, 70))
        swatch(sheet, ring, S + 30, 90, 8, "ring", dr)
        swatch(sheet, prof.crop((0, 0, 17, 16)), S + 30, 250, 8, "beam (u 0-0.53)", dr)
        swatch(sheet, particle, S + 30, 410, 8, "particle", dr)
        sheet.save(os.path.join(OUT, f"{slug}.png"), optimize=True)
        thumbs.append((n, name, view.resize((S // 2, S // 2), Image.LANCZOS), ring, prof, particle))
    tw = S // 2
    ov = Image.new("RGB", (5 * (tw + 16) + 16, 60 + 2 * (tw + 90)), BG)
    dr = ImageDraw.Draw(ov)
    dr.text((16, 14), "Fusion Conductor: 10 DA texture sets (ring, beam, particle)", fill=FG, font=BIG)
    for i, (n, name, th, ring, prof, particle) in enumerate(thumbs):
        x, y = 16 + (i % 5) * (tw + 16), 60 + (i // 5) * (tw + 90)
        ov.paste(th, (x, y))
        dr.text((x + 6, y + 4), str(n), fill=FG, font=BIG)
        dr.text((x, y + tw + 6), f"{n}. {name}", fill=FG, font=FONT)
        for j, t in enumerate((ring, prof.crop((0, 0, 16, 16)), particle)):
            big = t.resize((48, 48), Image.NEAREST)
            ov.paste((40, 38, 48), (x + j * 56 - 1, y + tw + 29, x + j * 56 + 49, y + tw + 79))
            ov.paste(big, (x + j * 56, y + tw + 30), big)
    ov.save(os.path.join(OUT, "overview.png"), optimize=True)
    print("wrote", os.path.abspath(OUT))


def ship():
    """The picked set (6, Runes) as textures/block/fusion_conductor_{ring,beam,particle}.png."""
    assets = os.path.join(HERE, "..", "src", "main", "resources", "assets", "draconicascension", "textures", "block")
    _, _, ring, prof, particle = set6()
    for k, t in (("ring", ring), ("beam", prof), ("particle", particle)):
        t.save(os.path.join(assets, f"fusion_conductor_{k}.png"))
    print("shipped Runes")


# ------------------------------------------------------------------ HD (#78): set 6 (Runes) at scale s
RUNE = (110, 235, 255)
# the three set6() glyphs as strokes between logical pixel centres (the same pixels, joined)
RUNE_STROKES = [[((1, 5), (1, 9)), ((1, 7), (2, 7)), ((2, 7), (3, 5)), ((2, 7), (3, 9))],
                [((6, 5), (8, 7)), ((8, 7), (6, 9)), ((8, 5), (8, 5)), ((8, 9), (8, 9))],
                [((11, 5), (13, 5)), ((12, 5), (12, 9)), ((11, 9), (13, 9))]]


def ring_hd(s):
    base = (44, 39, 60)
    c = H.Canvas(16, 16, s)
    c.fn(lambda u, v, old: H.shade(base, 1.0 + (0.05 if int(v) % 4 == 1 else 0) - (0.07 if int(v) % 4 == 3 else 0)
                                   + (H.hash01("fc-ring", int(u * s), int(v * s)) - 0.5) * 0.12))
    c.rect(0, 0, 15, 0, sc(base, 1.5))
    c.rect(0, 15, 15, 15, sc(base, 0.55))
    c.rect(0, 0, 15, 0.5 - 0.5 / s, sc(base, 1.9))
    for glyph in RUNE_STROKES:
        for (a, b) in glyph:  # soft glow, then the bright stroke, then a white-hot core line
            c.line(a[0] + 0.5, a[1] + 0.5, b[0] + 0.5, b[1] + 0.5, 1.9, RUNE + (60,))
    for glyph in RUNE_STROKES:
        for (a, b) in glyph:
            c.line(a[0] + 0.5, a[1] + 0.5, b[0] + 0.5, b[1] + 0.5, 0.95, RUNE + (255,))
            c.line(a[0] + 0.5, a[1] + 0.5, b[0] + 0.5, b[1] + 0.5, 0.35, mix(RUNE, W, 0.6) + (255,))
    return c


def beam_hd(s, core=(230, 255, 255), edge=(60, 220, 255), falloff=1.6, bands=0.15, width=8.0):
    """beam() at scale s: the same profile over u 0-0.53, smooth across, with finer bands along v."""
    c = H.Canvas(32, 32, s)

    def f(u, v, old):
        if u >= 17:
            return None
        d = min(1.0, abs(u - 0.5 - 8) / width)
        a = max(0, round(255 * (1 - d) ** falloff))
        col = mix(core, edge, min(1, d * 1.7))
        k = 1.0 - bands * (0.5 + 0.5 * math.cos(math.pi * v / 3))  # the 3 px bands, smoothed
        return sc(col, k) + (a,)
    c.fn(f)
    return c


def particle_hd(s):
    pal = [(44, 39, 60), (36, 32, 50), (47, 42, 63)]
    c = H.Canvas(16, 16, s)
    c.fn(lambda u, v, old: H.shade(pal[(int(u + v) // 3 + int(u - v) // 5) % 3],
                                   1 + (H.hash01("fc-p", int(u * s), int(v * s)) - 0.5) * 0.1))
    r = random.Random("6")
    for _ in range(5):  # the same glints as facets()
        c.disc(r.randrange(16) + 0.5, r.randrange(16) + 0.5, 0.45, mix(pal[0], W, 0.6))
    for (x, y) in ((4.5, 4), (10.5, 11)):  # the two spark pairs, as short glowing dashes
        c.line(x - 0.4, y + 0.5, x + 1.4, y + 0.5, 1.2, RUNE + (90,))
        c.line(x - 0.2, y + 0.5, x + 1.2, y + 0.5, 0.6, mix(RUNE, W, 0.3) + (255,))
    return c


def ship_hd(scale):
    out = H.tex_dir(scale, "block")
    ring_hd(scale).save(os.path.join(out, "fusion_conductor_ring.png"))
    beam_hd(scale).save(os.path.join(out, "fusion_conductor_beam.png"))
    particle_hd(scale).save(os.path.join(out, "fusion_conductor_particle.png"))


if __name__ == "__main__" and sys.argv[1:2] == ["ship"] and H.scale_arg() > 1:
    ship_hd(H.scale_arg())
elif __name__ == "__main__" and sys.argv[1:] == ["ship"]:
    ship()
elif __name__ == "__main__":
    main()
