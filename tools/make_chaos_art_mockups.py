"""Issue #70 mockups: DA-owned art for the blocks and items still drawn with DE or vanilla textures.

Usage: python -I tools/make_chaos_art_mockups.py          (mockup sheets)
       python -I tools/make_chaos_art_mockups.py ship     (writes the picked textures into the assets)
       python -I tools/make_chaos_art_mockups.py ship --scale 2   (HD resource pack, #78: the picked block textures
                                                                  at 32x into src/hdpack; no Pillow needed)
Picked (2026-12): Chaos Crux B, Chaos Feeder A (existing deco textures, no new files), Chaos Summoning Crystal B,
module bases B. Fusion Conductor: on hold.
Writes docs/mockups/art-chaos/<sheet>.png; "ship" writes the picked textures (see ship()).

Two options per sheet:
  A  reuses DA's own art: the tiered steel / graphite blocks, the chaotic red, the deco crystal, DA's card look.
  B  new 16x art in Draconic Evolution's style (dark chaos crystal, infused stone, flat module chips), drawn here.
No Draconic Evolution, Brandon's Core or vanilla texture is read: A loads only draconicascension textures, B is drawn
from scratch. The 3/4 views use the isometric renderer from make_deco_mockups.py.
"""
import os
import math
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import hdkit as H  # noqa: E402  (also lets PIL imports work without Pillow)
from PIL import Image, ImageDraw, ImageFont  # noqa: E402

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from make_deco_mockups import Scene, C, G, mix, blank, noise, rect, ring, bevel, brackets, GRAPH, WHITE  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
TEX = os.path.join(HERE, "..", "src", "main", "resources", "assets", "draconicascension", "textures")
OUT = os.path.join(HERE, "..", "docs", "mockups", "art-chaos")

CH = (0xE9, 0x38, 0x51)  # DA chaotic accent
TIER = {"drake": (0x48, 0xB8, 0xFF), "wyvern": (0xA5, 0x64, 0xFF), "draconic": (0xFF, 0x9D, 0x3E), "chaotic": CH}
BLACK = (0, 0, 0)


def da(path):
    """A DA texture (first 16x16 frame)."""
    return Image.open(os.path.join(TEX, path)).convert("RGBA").crop((0, 0, 16, 16))


# ---------- option B: new art in DE's style ----------
def chaos_crystal():
    """Near-black crystal with dark red facet seams and a few hot glints (the shared Chaos texture of B)."""
    im = noise([(16, 9, 14), (21, 11, 18), (13, 7, 11), (26, 12, 20)], "cc")
    r = random.Random("ccg")
    for y in range(16):
        for x in range(16):
            if (x + 2 * y) % 9 == 0 or (2 * x - y) % 11 == 0:
                im.putpixel((x, y), C((58, 18, 32)))
    for _ in range(7):
        x, y = r.randrange(16), r.randrange(16)
        im.putpixel((x, y), C(CH))
        if x < 15: im.putpixel((x + 1, y), C((120, 26, 44)))
    for x, y in ((4, 3), (11, 9), (6, 12)):
        im.putpixel((x, y), C(mix(CH, WHITE, 0.6)))
    return im


DARK = [(34, 26, 36), (38, 29, 40), (30, 23, 32), (42, 32, 44)]


def crux_b():
    top = noise(DARK, "ct")
    ring(top, 0, 0, 15, 15, C((14, 10, 16)))
    bevel(top, 1, 1, 14, 14, (40, 30, 42))
    ring(top, 4, 4, 11, 11, C((14, 10, 16)))
    cc = chaos_crystal()
    for y in range(5, 11):
        for x in range(5, 11):
            top.putpixel((x, y), cc.getpixel((x, y)))
    for (x, y) in ((7, 6), (8, 6), (6, 7), (9, 7), (6, 8), (9, 8), (7, 9), (8, 9)):
        top.putpixel((x, y), G(CH))
    for (x, y) in ((7, 7), (8, 7), (7, 8), (8, 8)):
        top.putpixel((x, y), G(mix(CH, WHITE, 0.55)))
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        top.putpixel((x, y), G(CH, 0.9))
    for k in range(5, 11):  # circuit traces from the gem to the edge
        for x, y in ((k, 2), (k, 13), (2, k), (13, k)):
            top.putpixel((x, y), C((96, 24, 40)))
    side = noise(DARK, "cs")
    ring(side, 0, 0, 15, 15, C((14, 10, 16)))
    bevel(side, 1, 1, 14, 14, (40, 30, 42))
    for x in (4, 7, 8, 11):  # vertical chaos-flow channels
        for y in range(3, 13):
            side.putpixel((x, y), G(CH, 0.55 + 0.45 * ((y + x) % 3 == 0)) if x in (7, 8) else C((14, 10, 16)))
    for x in (7, 8):
        side.putpixel((x, 2), G(mix(CH, WHITE, 0.5)))
    bot = noise(DARK, "cb")
    ring(bot, 0, 0, 15, 15, C((14, 10, 16)))
    bevel(bot, 1, 1, 14, 14, (40, 30, 42))
    for x, y in ((3, 3), (12, 3), (3, 12), (12, 12)):
        bot.putpixel((x, y), C((90, 80, 96)))
    rect(bot, 6, 6, 9, 9, C((20, 14, 22)))
    return {"top": top, "side": side, "bottom": bot}


def infused_stone():
    """Feeder body: dark violet-black stone, red veins (static, unlike DE's animated infused obsidian)."""
    im = noise([(24, 16, 30), (28, 19, 35), (20, 13, 25), (32, 22, 40), (26, 17, 32)], "is")
    veins = [(1, 3), (2, 3), (3, 4), (4, 4), (5, 5), (5, 6), (6, 7), (10, 1), (10, 2), (11, 3), (12, 3), (13, 4),
             (8, 10), (9, 11), (9, 12), (10, 12), (11, 13), (2, 11), (3, 12), (3, 13), (13, 9), (14, 9), (14, 10)]
    for i, (x, y) in enumerate(veins):
        im.putpixel((x, y), G(CH, 0.7 if i % 3 else 1.0))
    return im


def obsidian_base():
    im = noise([(20, 15, 27), (24, 18, 32), (17, 12, 22), (30, 23, 40)], "ob")
    for x, y in ((3, 5), (9, 3), (12, 10), (6, 12), (14, 6)):
        im.putpixel((x, y), C((62, 48, 80)))
    for x in range(4, 12):  # red rim on the 2 px tall sides (rows 14-15 in the model) and the top's edge
        im.putpixel((x, 14), C((120, 26, 44)))
        im.putpixel((x, 4), C((120, 26, 44)))
        im.putpixel((x, 11), C((120, 26, 44)))
    for y in range(4, 12):
        im.putpixel((4, y), C((120, 26, 44)))
        im.putpixel((11, y), C((120, 26, 44)))
    return im


def framed(im):
    """Feeder panel (B): the chaos crystal inside a steel rim at the 10x10 face the model shows (uv 3-13)."""
    im = im.copy()
    ring(im, 3, 3, 12, 12, C((92, 80, 100)))
    return im


def ice_crystal():
    """Conductor particle (B): pale ice facets."""
    im = blank()
    pal = [(214, 236, 246), (170, 210, 232), (120, 170, 206), (240, 250, 255)]
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), C(pal[((x + y) // 3 + (x - y) // 5) % 3]))
    for x, y in ((3, 4), (10, 2), (12, 11), (5, 12)):
        im.putpixel((x, y), C(pal[3]))
    ring(im, 0, 0, 15, 15, C((88, 130, 168)))
    return im


def steel_band():
    """Conductor ring (B): brushed light steel, dark rim rows."""
    im = blank()
    r = random.Random("sb")
    for y in range(16):
        base = 150 + (6 if y % 4 == 1 else 0) - (10 if y % 4 == 3 else 0)
        for x in range(16):
            v = base + r.randint(-5, 5)
            im.putpixel((x, y), C((v, v, v + 8)))
    for x in range(16):
        im.putpixel((x, 0), C((200, 202, 212)))
        im.putpixel((x, 15), C((80, 80, 90)))
    return im


def beam():
    """Injector / arc beam: white core, ice-blue falloff, transparent edges; 16 wide, scrolls vertically."""
    im = blank()
    for x in range(16):
        d = abs(x - 7.5) / 7.5
        a = max(0, round(255 * (1 - d) ** 1.6))
        c = mix((255, 255, 255), (120, 200, 255), min(1, d * 1.6))
        for y in range(16):
            k = 1.0 - 0.15 * ((y // 2) % 2)
            im.putpixel((x, y), tuple(round(v * k) for v in c) + (a,))
    return im


def module_b(tier):
    """Flat module chip: tier fill, dark outline with cut corners, top-left light / bottom-right dark bevel, pins."""
    a = TIER[tier]
    im = blank()
    rect(im, 1, 1, 14, 14, C(a, 0.72))
    rect(im, 3, 3, 12, 12, C(a, 0.6))
    for i in range(1, 15):
        im.putpixel((i, 1), C(mix(a, WHITE, 0.35)))
        im.putpixel((1, i), C(mix(a, WHITE, 0.35)))
        im.putpixel((i, 14), C(a, 0.42))
        im.putpixel((14, i), C(a, 0.42))
    for i in range(1, 15):
        for x, y in ((i, 0), (i, 15), (0, i), (15, i)):
            im.putpixel((x, y), C((18, 14, 24)))
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        im.putpixel((x, y), C((18, 14, 24)))
    for x in (4, 7, 10):  # contact pins under the chip
        im.putpixel((x, 15), C((220, 190, 90)))
        im.putpixel((x + 1, 15), C((220, 190, 90)))
    return im


# ---------- option A: DA's own art ----------
def crux_top_a():
    """field_crystal_top_chaotic with its hole lit by a chaos core."""
    im = da("block/field_crystal_top_chaotic.png")
    for (x, y) in ((7, 6), (8, 6), (6, 7), (9, 7), (6, 8), (9, 8), (7, 9), (8, 9)):
        im.putpixel((x, y), G(CH, 0.8))
    for (x, y) in ((7, 7), (8, 7), (7, 8), (8, 8)):
        im.putpixel((x, y), G(mix(CH, WHITE, 0.5)))
    return im


def module_a(tier):
    """DA card look: steel plate, tier corner brackets and a tier rim, like crystal_bottom_<tier>."""
    a = TIER[tier]
    im = noise([(70, 70, 78), (74, 74, 82), (66, 66, 74)], "ma")
    ring(im, 0, 0, 15, 15, C((26, 26, 32)))
    bevel(im, 1, 1, 14, 14, (70, 70, 78))
    brackets(im, 2, 13, C(a), 4)
    return im


OPTIONS = {
    "chaos_crux": {
        "A": lambda: {"top": crux_top_a(), "side": da("block/field_crystal_side_chaotic.png"),
                      "bottom": da("block/crystal_bottom_chaotic.png")},
        "B": crux_b,
    },
    "chaos_feeder": {
        "A": lambda: {"body": da("block/deco/polished_chaotic.png"), "panel": da("block/deco/crystal_chaotic.png")},
        "B": lambda: {"body": infused_stone(), "panel": framed(chaos_crystal())},
    },
    "chaos_summoning_crystal": {
        "A": lambda: {"crystal": da("block/deco/crystal_chaotic.png"), "base": da("block/deco/graphite_dark.png")},
        "B": lambda: {"crystal": chaos_crystal(), "base": obsidian_base()},
    },
    "fusion_conductor": {
        "A": lambda: {"particle": da("block/crystal_catalyst_top.png"), "ring": da("block/crystal_catalyst_side.png"),
                      "beam": beam()},
        "B": lambda: {"particle": ice_crystal(), "ring": steel_band(), "beam": beam()},
    },
}

NOTES = {
    "chaos_crux": {"A": "top: field crystal top, core lit red (new, derived) | side, bottom: existing DA textures as-is",
                   "B": "all new: dark chaos plating, glowing gem + circuit traces, red flow channels"},
    "chaos_feeder": {"A": "existing DA deco textures as-is: polished chaotic body, chaotic crystal panels",
                     "B": "new: violet-black infused stone with red veins (static), new chaos crystal panels"},
    "chaos_summoning_crystal": {"A": "existing DA deco textures as-is: chaotic crystal, dark graphite base",
                                "B": "new: chaos crystal (shared with Feeder B / Crux B), obsidian-like base, red rim"},
    "fusion_conductor": {"A": "particle + ring: DA catalyst steel as-is | beam: new (same in A and B)",
                         "B": "new: ice-crystal particle, brushed light-steel ring band | beam: new"},
}


# ---------- 3/4 views ----------
def scene(block, t):
    sc = Scene(S=8)
    if block == "chaos_crux":
        sc.box(0, 0, 0, 16, 16, 16, t["top"], t["side"])
    elif block == "chaos_feeder":
        sc.box(0, 0, 0, 16, 16, 16, t["body"])
        sc.box(3, 3, 16, 10, 10, 1, t["panel"], t["panel"])   # south panel
        sc.box(16, 3, 3, 1, 10, 10, t["panel"], t["panel"])   # east panel
    elif block == "chaos_summoning_crystal":
        sc.box(4, 0, 4, 8, 2, 8, t["base"])
        sc.box(6, 2, 6, 4, 11, 4, t["crystal"])
        sc.box(7, 13, 7, 2, 2, 2, t["crystal"])
    elif block == "fusion_conductor":  # ring band (flattened) round the crystal, over a core-frame stub
        for x, z, w, d in ((2, 2, 12, 1), (2, 13, 12, 1), (2, 3, 1, 10), (13, 3, 1, 10)):
            sc.box(x, 7, z, w, 2, d, t["ring"])
        sc.box(6, 4, 6, 4, 8, 4, t["particle"])
    path = os.path.join(OUT, "_tmp.png")
    sc.render(path)
    im = Image.open(path).convert("RGB")
    os.remove(path)
    return im


# ---------- sheets ----------
try:
    FONT, BIG = ImageFont.load_default(16), ImageFont.load_default(24)
except TypeError:
    FONT = BIG = ImageFont.load_default()
BG, FG, DIM = (22, 20, 28), (230, 228, 236), (150, 146, 160)
Z = 8  # face zoom


def sheet(block, title):
    rows = []
    for opt in ("A", "B"):
        faces = OPTIONS[block][opt]()
        view = scene(block, faces)
        s = 260 / max(view.size)
        view = view.resize((round(view.width * s), round(view.height * s)), Image.NEAREST)
        rows.append((opt, faces, view))
    W = 40 + max(len(f) for _, f, _ in rows) * (16 * Z + 24) + 300
    H = 70 + len(rows) * 330
    im = Image.new("RGB", (W, H), BG)
    dr = ImageDraw.Draw(im)
    dr.text((20, 18), title, fill=FG, font=BIG)
    for r, (opt, faces, view) in enumerate(rows):
        y = 70 + r * 330
        label = "Option A: reuse DA art" if opt == "A" else "Option B: new art, DE style"
        dr.text((20, y), label, fill=FG, font=FONT)
        dr.text((20, y + 22), NOTES[block][opt], fill=DIM, font=FONT)
        x = 20
        for k, f in faces.items():
            big = f.resize((16 * Z, 16 * Z), Image.NEAREST)
            im.paste((40, 38, 48), (x - 2, y + 54, x + 16 * Z + 2, y + 56 + 16 * Z))
            im.paste(big, (x, y + 56), big)
            dr.text((x, y + 64 + 16 * Z), k, fill=DIM, font=FONT)
            x += 16 * Z + 24
        im.paste(view, (W - 280, y + 50))
    im.save(os.path.join(OUT, f"{block}.png"), optimize=True)


def modules_sheet():
    layers = {t: da(f"module/{t}_looting.png") for t in TIER}
    soul = da("module/wyvern_soulbound.png")
    cols = [(t, layers[t]) for t in TIER] + [("wyvern", soul)]
    names = ["drake looting", "wyvern looting", "draconic looting", "chaotic looting", "wyvern soulbound"]
    W, H = 40 + 5 * (16 * Z + 24), 70 + 2 * 460
    im = Image.new("RGB", (W, H), BG)
    dr = ImageDraw.Draw(im)
    dr.text((20, 18), "Module icons: base chip (layer0) under DA's existing icons (layer1)", fill=FG, font=BIG)
    for r, (opt, fn, note) in enumerate((
            ("A", module_a, "Option A: reuse DA art - steel plate, tier corner brackets (the crystal-base / card look)"),
            ("B", module_b, "Option B: new art, DE style - flat tier chip, bevel, cut corners, gold pins"))):
        y = 70 + r * 460
        dr.text((20, y), note, fill=FG, font=FONT)
        for i, ((tier, top), name) in enumerate(zip(cols, names)):
            base = fn(tier)
            comp = Image.alpha_composite(base, top)
            x = 20 + i * (16 * Z + 24)
            for row, src in enumerate((base, comp)):
                big = src.resize((16 * Z, 16 * Z), Image.NEAREST)
                yy = y + 30 + row * (16 * Z + 16)
                im.paste((40, 38, 48), (x - 2, yy - 2, x + 16 * Z + 2, yy + 16 * Z + 2))
                im.paste(big, (x, yy), big)
            slot = Image.new("RGBA", (36, 36), (139, 139, 139, 255))  # inventory-slot scale (2x)
            slot.alpha_composite(comp.resize((32, 32), Image.NEAREST), (2, 2))
            im.paste(slot.convert("RGB"), (x, y + 30 + 2 * (16 * Z + 16)))
            dr.text((x, y + 72 + 2 * (16 * Z + 16)), name, fill=DIM, font=FONT)
    im.save(os.path.join(OUT, "module_icons.png"), optimize=True)


def ship():
    out = {"block/chaos_crystal": chaos_crystal(), "block/chaos_summoning_base": obsidian_base()}
    out.update({f"block/chaos_crux_{k}": v for k, v in crux_b().items()})
    out.update({f"module/base_{t}": module_b(t) for t in TIER})
    for name, im in out.items():
        a = im.getchannel("A").point(lambda v: 255 if v else 0)  # mockup glow marker (254) off: plain opaque
        im.putalpha(a)
        im.save(os.path.join(TEX, name + ".png"))
        print("wrote", name)


# ------------------------------------------------------------------ HD (#78): the shipped block textures at scale s
EDGE = (14, 10, 16)


def dark_panel_hd(s, seed, pal=DARK):
    c = H.Canvas(16, 16, s)
    c.noise_pick(pal, seed)
    c.fn(lambda u, v, old: H.shade(old, 1 + (H.hash01(seed, "g", int(u * s), int(v * s)) - 0.5) * 0.08))
    c.frame(0, 0, 15, 15, EDGE)
    c.bevel(1, 1, 14, 14, H.shade((40, 30, 42), 1.35), H.shade((40, 30, 42), 0.6), width=s)
    if s > 1:
        c.bevel(1, 1, 14, 14, H.shade((40, 30, 42), 1.7), H.shade((40, 30, 42), 0.45))
    return c


def chaos_crystal_hd(s):
    c = H.Canvas(16, 16, s)
    c.noise_pick([(16, 9, 14), (21, 11, 18), (13, 7, 11), (26, 12, 20)], "cc")

    def seam(u, v, old):  # the facet seams as thin lines with a faint red edge
        a = ((u - 0.5) + 2 * (v - 0.5)) % 9
        b = ((2 * (u - 0.5) - (v - 0.5)) % 11)
        d = min(a, 9 - a, b, 11 - b)
        if d < 0.35:
            return (58, 18, 32)
        if d < 0.8:
            return H.mix(old, (40, 12, 22), 0.6)
        return None
    c.fn(seam)
    r = random.Random("ccg")
    for _ in range(7):
        x, y = r.randrange(16), r.randrange(16)
        c.line(x + 0.5, y + 0.5, min(15.5, x + 1.5), y + 0.5, 0.7, (120, 26, 44))
        c.disc(x + 0.5, y + 0.5, 0.5, CH)
    for x, y in ((4, 3), (11, 9), (6, 12)):
        c.gem(x + 0.5, y + 0.5, 0.6, mix(CH, WHITE, 0.6))
    return c


def crux_hd(s):
    top = dark_panel_hd(s, "ct")
    top.frame(4, 4, 11, 11, EDGE)
    cc = chaos_crystal_hd(s)
    for Y in range(*top.span(5, 10)):
        for X in range(*top.span(5, 10)):
            top.put(X, Y, cc.get(X, Y))
    for k in range(5, 11):  # circuit traces from the gem to the edge
        for x, y in ((k, 2), (k, 13), (2, k), (13, k)):
            top.rect(x, y, x, y, (96, 24, 40))
    top.ring(8, 8, 1.3, 2.1, CH)
    top.gem(8, 8, 1.15, mix(CH, WHITE, 0.4))
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        top.gem(x + 0.5, y + 0.5, 0.6, H.shade(CH, 0.9)[:3])
    side = dark_panel_hd(s, "cs")
    for x in (4, 11):
        side.rect(x, 3, x, 12, EDGE)
    side.fn(lambda u, v, old: H.shade(CH, 0.55 + 0.45 * (0.5 + 0.5 * math.sin((v + u) * 2.1))), 7, 3, 8, 12)
    side.fn(lambda u, v, old: H.mix(old, WHITE, 0.35) if abs(u - 8) < 0.5 / s + 0.01 else None, 7, 3, 8, 12)
    side.rect(7, 2, 8, 2, mix(CH, WHITE, 0.5))
    bot = dark_panel_hd(s, "cb")
    for x, y in ((3, 3), (12, 3), (3, 12), (12, 12)):
        bot.bolt(x + 0.5, y + 0.5, 0.65, (90, 80, 96))
    bot.rect(6, 6, 9, 9, (20, 14, 22))
    bot.bevel(6, 6, 9, 9, (12, 8, 14), (48, 38, 52))
    return {"top": top, "side": side, "bottom": bot}


def obsidian_base_hd(s):
    c = H.Canvas(16, 16, s)
    c.noise_pick([(20, 15, 27), (24, 18, 32), (17, 12, 22), (30, 23, 40)], "ob")
    for x, y in ((3, 5), (9, 3), (12, 10), (6, 12), (14, 6)):  # glassy flecks
        c.line(x + 0.2, y + 0.8, x + 0.9, y + 0.2, 0.45, (62, 48, 80))
    red = (120, 26, 44)
    for y in (4, 11, 14):
        c.rect(4, y, 11, y, red)
    c.rect(4, 4, 4, 11, red)
    c.rect(11, 4, 11, 11, red)
    if s > 1:
        for y in (4, 14):
            c.rect(4, y, 11, y + 0.5 - 0.5 / s, H.mix(red, (255, 120, 140), 0.35))
    return c


def ship_hd(scale):
    out = {"chaos_crystal": chaos_crystal_hd(scale), "chaos_summoning_base": obsidian_base_hd(scale)}
    out.update({f"chaos_crux_{k}": v for k, v in crux_hd(scale).items()})
    for name, c in out.items():
        c.save(H.tex_dir(scale, "block", name + ".png"))


if __name__ == "__main__" and sys.argv[1:2] == ["ship"] and H.scale_arg() > 1:
    ship_hd(H.scale_arg())
elif __name__ == "__main__" and sys.argv[1:] == ["ship"]:
    ship()
elif __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    sheet("chaos_crux", "Chaos Crux")
    sheet("chaos_feeder", "Chaos Feeder")
    sheet("chaos_summoning_crystal", "Chaos Summoning Crystal")
    sheet("fusion_conductor", "Fusion Conductor (renderer-drawn: particle, ring, beam)")
    modules_sheet()
    print("wrote", os.path.abspath(OUT))
