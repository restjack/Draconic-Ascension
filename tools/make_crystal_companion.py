"""Crystal Companion (#613): the creature's texture, its glow texture, and the item's icon, model and definition.

Usage: python -I tools/make_crystal_companion.py [--scale N]
--scale 2 or 4 draws only the Companion Charger's block faces at that size into the HD pack source (make_hd_pack.py).
Plain Python (tools/pngio.py: zlib and struct, no Pillow). DA's own art, drawn here pixel by pixel.

The creature has one texture pair per tier (part 5), all on the same 64x64 layout as CompanionModel (each box's usual
cube unwrap at its texOffs; keep the BOXES table and the model in step); the body is dark stone on every tier:
  Draconium  purple to blue-violet shards with cyan tips, cyan eyes and chest heart
  Wyvern     magenta shards, pink eyes and heart, gold-bronze trim bands (brow, collar, legs)
  Draconic   orange-gold shards, gold eyes and heart, darker gold trim bands
  Chaos      red shards, red eyes and heart, glowing red cracks in the stone
  textures/entity/crystal_companion/<tier>.png       the creature
  textures/entity/crystal_companion/<tier>_glow.png  the glow layer: eyes, heart and shards (and Chaos's cracks), full bright
  textures/entity/crystal_companion/<tier>_no_collar.png  #671: the stone where the collar band is (the collar switched off)
  textures/item/crystal_companion.png, models/item/crystal_companion.json, items/crystal_companion.json
Part 6: textures/entity/crystal_companion/dye.png and dye_glow.png (the crystals in grey, tinted by a dye in game), a
collar band for Draconium and Chaos, and textures/item/companion_whistle.png with its model and definition.
Part 3 (the death and regrowth loop):
  textures/item/companion_core.png, companion_seed.png (with their item models and definitions)
  textures/block/companion_charger_{side,top,bottom}.png, models/block/companion_charger.json, the blockstate, the
  charger's item model and definition: a dark steel block with blue light strips and a heart window, from the concept
  picture docs/mockups/crystal-companion/concept-shatter-regrow.webp.
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import hdkit  # noqa: E402
import pngio  # noqa: E402

ASSETS = os.path.join(HERE, "..", "src", "main", "resources", "assets", "draconicascension")
MOD = "draconicascension"
W = H = 64

# name: (u, v, width, height, depth), as CompanionModel's texOffs and addBox sizes
BOXES = {
    "body": (0, 0, 6, 6, 10),
    "head": (0, 16, 6, 6, 6),
    "snout": (24, 16, 4, 3, 3),
    "ear": (38, 16, 2, 2, 1),
    "leg": (0, 28, 2, 6, 2),
    "tail": (8, 28, 2, 2, 6),
    "shard_big": (44, 0, 2, 4, 2),
    "shard_small": (52, 0, 2, 3, 2),
    "leg_shard": (44, 8, 1, 2, 1),
}

STONE = [(34, 29, 46), (41, 35, 55), (48, 41, 64), (28, 24, 38), (55, 47, 72)]
CRYSTAL = [(96, 58, 178), (118, 82, 214), (126, 116, 236), (122, 170, 250), (168, 232, 255)]  # base to tip
CYAN = (96, 238, 255)
CYAN_LIGHT = (200, 252, 255)
NOSE = (16, 13, 22)

# part 5: the tiers' colours. crystal: base to tip; eye and eye_light: eyes and heart; trim: the bands (two shades) or
# None; cracks: glowing cracks in the stone (base colour, glow colour) or None. Part 6: collar: a band round the neck
# (two shades) for the tiers without trim bands, so every tier has a collar in its colour
TIERS = {
    "draconium": {"crystal": CRYSTAL, "eye": CYAN, "eye_light": CYAN_LIGHT, "trim": None, "cracks": None,
                  "collar": [(58, 40, 112), (104, 78, 190)]},
    "wyvern": {"crystal": [(118, 28, 132), (164, 48, 186), (206, 78, 222), (236, 128, 242), (255, 200, 255)],
               "eye": (255, 112, 236), "eye_light": (255, 214, 250), "trim": [(150, 104, 44), (214, 164, 78)], "cracks": None},
    "draconic": {"crystal": [(168, 78, 10), (212, 118, 18), (240, 160, 30), (255, 200, 62), (255, 238, 150)],
                 "eye": (255, 206, 72), "eye_light": (255, 244, 200), "trim": [(124, 84, 30), (184, 134, 52)], "cracks": None},
    "chaos": {"crystal": [(104, 10, 16), (156, 20, 26), (208, 36, 40), (240, 82, 70), (255, 172, 152)],
              "eye": (255, 64, 52), "eye_light": (255, 196, 186), "trim": None, "cracks": ((150, 22, 20), (255, 62, 40)),
              "collar": [(84, 14, 16), (164, 34, 30)]},
}

# part 6: the dye masks are drawn with grey crystals (and grey eyes and heart for the glow), so a dye colour tints them
GREY = [(118, 118, 122), (148, 148, 152), (182, 182, 186), (218, 218, 222), (250, 250, 252)]
DYE_PALETTE = {"crystal": GREY, "eye": (236, 236, 240), "eye_light": (255, 255, 255), "trim": None, "cracks": None}


def noise(x, y, salt=0):
    """A fixed 0..1 value per pixel, the same every run."""
    n = (x * 374761393 + y * 668265263 + salt * 2147483647) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def stone(x, y):
    r = noise(x, y)
    if r < 0.12:
        return STONE[3]
    if r < 0.55:
        return STONE[0]
    if r < 0.85:
        return STONE[1]
    if r < 0.96:
        return STONE[2]
    return STONE[4]


def faces(name):
    """Face name -> (x0, y0, w, h) for box {name}. Rows run top to bottom; on the west face the front is the right
    column, on the east face the left one."""
    u, v, w, h, d = BOXES[name]
    return {
        "up": (u + d, v, w, d), "down": (u + d + w, v, w, d),
        "west": (u, v + d, d, h), "north": (u + d, v + d, w, h),
        "east": (u + d + w, v + d, d, h), "south": (u + d + w + d, v + d, w, h),
    }


def fill(px, rect, colour_at):
    x0, y0, w, h = rect
    for y in range(h):
        for x in range(w):
            c = colour_at(x, y, w, h)
            if c is not None:
                px[(x0 + x, y0 + y)] = c


def paint_stone(px, name):
    for rect in faces(name).values():
        fill(px, rect, lambda x, y, w, h, r=rect: stone(r[0] + x, r[1] + y))


def crystal_row(y, h, crystal=CRYSTAL):
    """Crystal colour for row y of h on a shard's side, tip (row 0) to base."""
    t = 1 - y / max(1, h - 1)
    return crystal[min(len(crystal) - 1, int(t * (len(crystal) - 1) + 0.5))]


def paint_shard(px, glow, name, crystal=CRYSTAL):
    f = faces(name)
    for side in ("west", "north", "east", "south"):
        rect = f[side]
        def side_colour(x, y, w, h):
            c = crystal_row(y, h, crystal)
            if x == 0:  # a darker edge gives the shard its facets
                c = tuple(int(v * 0.8) for v in c)
            return c
        fill(px, rect, side_colour)
        fill(glow, rect, lambda x, y, w, h: crystal_row(y, h, crystal) + ((150 if y == 0 else 95),))
    fill(px, f["up"], lambda x, y, w, h: crystal[-1])
    fill(glow, f["up"], lambda x, y, w, h: crystal[-1] + (170,))
    fill(px, f["down"], lambda x, y, w, h: crystal[0])


def paint_cracks(px, glow, cracks):
    """Chaos: thin glowing cracks in the stone of the body, head and legs: a zig-zag line per face, picked by noise."""
    base, light = cracks
    for name in ("body", "head", "leg", "tail"):
        for side, (x0, y0, w, h) in faces(name).items():
            if side == "down":
                continue
            x = int(noise(x0, y0, 11) * w)
            for y in range(h):
                if noise(x0 + x, y0 + y, 13) < 0.8:
                    px[(x0 + x, y0 + y)] = base
                    glow[(x0 + x, y0 + y)] = light + (210,)
                x = max(0, min(w - 1, x + (1 if noise(x0, y0 + y, 17) < 0.5 else -1)))


def paint_trim(px, trim):
    """Wyvern and Draconic: gold-bronze bands on the brow, round the collar and round each leg above the paw."""
    dark, light = trim
    x0, y0, w, h = faces("head")["north"]
    for c in range(w):
        px[(x0 + c, y0)] = light if c in (0, w - 1) else dark
    for side, col in (("west", BOXES["body"][4] - 2), ("east", 1)):
        x0, y0, w, h = faces("body")[side]
        for y in range(h):
            px[(x0 + col, y0 + y)] = light if y in (0, h - 1) else dark
    x0, y0, w, h = faces("body")["up"]
    for c in range(w):
        px[(x0 + c, y0 + 1)] = dark
    for side in ("west", "north", "east", "south"):
        x0, y0, w, h = faces("leg")[side]
        for x in range(w):
            px[(x0 + x, y0 + 3)] = light if x == 0 else dark


def paint_collar(px, collar):
    """Part 6: the collar alone (the trim bands' neck part) for Draconium and Chaos: a band round the front of the body."""
    dark, light = collar
    for side, col in (("west", BOXES["body"][4] - 2), ("east", 1)):
        x0, y0, w, h = faces("body")[side]
        for y in range(h):
            px[(x0 + col, y0 + y)] = light if y in (0, h - 1) else dark
    x0, y0, w, h = faces("body")["up"]
    for c in range(w):
        px[(x0 + c, y0 + 1)] = dark


def draw_creature(tier="draconium", pal=None):
    pal = pal or TIERS[tier]
    crystal, eye, eye_light = pal["crystal"], pal["eye"], pal["eye_light"]
    px, glow = {}, {}
    for name in ("body", "head", "snout", "ear", "leg", "tail"):
        paint_stone(px, name)
    if pal["cracks"]:
        paint_cracks(px, glow, pal["cracks"])

    # chest heart on the body's front, below where the head hangs (rows 3 to 5)
    heart = [".X..X.", ".XXXX.", "..XX.."]
    x0, y0, w, h = faces("body")["north"]
    for r, row in enumerate(heart):
        for c, ch in enumerate(row):
            if ch == "X":
                col = eye_light if (r == 1 and c in (2, 3)) else eye
                px[(x0 + c, y0 + 3 + r)] = col
                glow[(x0 + c, y0 + 3 + r)] = col + (255,)
    # a faint crystal seam along the spine (top face, middle columns)
    x0, y0, w, h = faces("body")["up"]
    for y in range(h):
        if noise(y, 7, 3) < 0.5:
            px[(x0 + 2 + (y % 2), y0 + y)] = crystal[1]

    # eyes: the head's front, row 1, two pixels each side; one on each side face at the front edge
    x0, y0, w, h = faces("head")["north"]
    for c in (0, 1, 4, 5):
        px[(x0 + c, y0 + 1)] = eye
        glow[(x0 + c, y0 + 1)] = eye + (255,)
    for c in range(6):
        px[(x0 + c, y0 + 0)] = STONE[3]  # brow
    for side, col in (("west", 5), ("east", 0)):
        x0, y0, w, h = faces("head")[side]
        px[(x0 + col, y0 + 1)] = eye
        glow[(x0 + col, y0 + 1)] = eye + (255,)
    # nose: the snout's front, top middle
    x0, y0, w, h = faces("snout")["north"]
    px[(x0 + 1, y0)] = NOSE
    px[(x0 + 2, y0)] = NOSE
    # ears: lighter inside
    x0, y0, w, h = faces("ear")["north"]
    fill(px, (x0, y0, w, h), lambda x, y, w, h: STONE[2] if y == 1 else STONE[1])

    # paws: the legs' two lowest rows are crystal, like the sheet's
    for side in ("west", "north", "east", "south"):
        x0, y0, w, h = faces("leg")[side]
        for y in (4, 5):
            for x in range(w):
                px[(x0 + x, y0 + y)] = crystal[1] if (x + y) % 2 else crystal[2]
    x0, y0, w, h = faces("leg")["down"]
    fill(px, (x0, y0, w, h), lambda x, y, w, h: crystal[1])

    # tail: crystal towards the tip (west face: tip on the left; east face: tip on the right)
    for side, tip_left in (("west", True), ("east", False), ("up", True), ("down", True)):
        x0, y0, w, h = faces("tail")[side]
        for y in range(h):
            for x in range(w):
                # 0 at the tip; on the top and bottom faces the rows run along the tail, tip first
                along = y if side in ("up", "down") else (x if tip_left else w - 1 - x)
                if along < 2:
                    px[(x0 + x, y0 + y)] = crystal[2 if along == 0 else 1]
    x0, y0, w, h = faces("tail")["south"]
    fill(px, (x0, y0, w, h), lambda x, y, w, h: crystal[3])
    if pal["trim"]:
        paint_trim(px, pal["trim"])
    if pal.get("collar"):
        paint_collar(px, pal["collar"])

    for name in ("shard_big", "shard_small", "leg_shard"):
        paint_shard(px, glow, name, crystal)
    return px, glow


ICON = """
................
.......cc.......
......cCCc......
..p...cCCc...p..
..pp..bCCb..pp..
...pp.bbbb.pp...
....KSSSSSSK....
...KSsSSSSsSK...
...KSShhhhSSK...
...KSShHHhSSK...
...KSSShhSSSK...
...KsSSSSSSsK...
....KSSSSSSK....
.....KKKKKK.....
................
................
"""

ICON_COLOURS = {
    "K": (16, 13, 22),       # outline
    "S": STONE[1],           # stone
    "s": STONE[2],           # stone highlight
    "p": CRYSTAL[1],         # side shards
    "b": CRYSTAL[0],         # crown base
    "C": CRYSTAL[3],         # crown
    "c": CRYSTAL[4],         # crown tip
    "h": CYAN,               # heart
    "H": CYAN_LIGHT,         # heart light
}


def draw_icon():
    rows = [r for r in ICON.strip("\n").split("\n")]
    out = {}
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in ICON_COLOURS:
                out[(x, y)] = ICON_COLOURS[ch]
    return out


# ---- part 3: the core, the seed and the Companion Charger ----

CORE_ICON = """
................
................
...KKK....KKK...
..KhhhK..KhhhK..
.KhHHhhKKhhhhhK.
.KhHHhhhhhhhhdK.
.KhHhhhhhhhhhdK.
.KhhhhhhhhhhhdK.
..KhhhhhhhhhdK..
...KhhhhhhhdK...
....KhhhhhdK....
.....KhhhdK.....
......KhdK......
.......KK.......
................
................
"""

SEED_ICON = """
................
.......cc.......
......cCCc......
......cCCc......
....p.bCCb.p....
....pp.bb.pp....
.....pp..pp.....
...KK.KbbK.KK...
..KhhKhhhhKhhK..
..KhHhhhhhhhdK..
..KhHhhhhhhhdK..
...KhhhhhhhdK...
....KhhhhhdK....
.....KhhhdK.....
......KhdK......
.......KK.......
"""

CORE_COLOURS = {
    "K": (16, 13, 22),       # outline
    "h": (64, 196, 222),     # heart, a little dimmer than the creature's (dormant)
    "H": (190, 246, 255),    # heart light
    "d": (36, 120, 150),     # heart shade
    "p": CRYSTAL[1],         # sprout leaves
    "b": CRYSTAL[0],         # sprout base
    "C": CRYSTAL[3],         # sprout
    "c": CRYSTAL[4],         # sprout tip
}

STEEL = [(34, 36, 44), (44, 47, 57), (56, 60, 72), (24, 25, 31), (70, 75, 89)]  # base, mid, light, dark, edge
STRIP = [(40, 150, 255), (120, 210, 255)]  # blue light strip, its bright core


def icon(rows, colours):
    out = {}
    for y, row in enumerate([r for r in rows.strip("\n").split("\n")]):
        for x, ch in enumerate(row):
            if ch in colours:
                out[(x, y)] = colours[ch]
    return out


def steel(x, y, salt):
    r = noise(x, y, salt)
    return STEEL[3] if r < 0.08 else STEEL[0] if r < 0.6 else STEEL[1]


HEART_WINDOW = [  # 8 wide, 7 tall, drawn at (4, 5)
    "KKKKKKKK",
    "KhhKKhhK",
    "KhHhhhdK",
    "KhhhhhdK",
    "KKhhhdKK",
    "KKKhdKKK",
    "KKKKKKKK",
]
TOP_GLOW = ((6, 6), (9, 6), (6, 9), (9, 9), (7, 7), (8, 8), (7, 8), (8, 7))
TOP_CORNERS = ((1, 1), (14, 1), (1, 14), (14, 14), (2, 1), (1, 2), (13, 1), (14, 2), (1, 13), (2, 14), (14, 13), (13, 14))


def charger_layout(face, x, y):
    """The colour of logical pixel (x, y) of a charger face (16 x 16), or None for plain steel."""
    if x == 0 or y == 0:
        return STEEL[4]
    if x == 15 or y == 15:
        return STEEL[3]
    if face == "side":
        if 4 <= x < 12 and 5 <= y < 12:
            ch = HEART_WINDOW[y - 5][x - 4]
            return CORE_COLOURS[ch] if ch != "K" else (12, 10, 18)
        if y == 1:
            return STEEL[2]
        if y == 14:
            return STEEL[3]
        if 3 <= y <= 12 and x in (2, 13):
            return STRIP[1] if 5 <= y <= 10 else STRIP[0]
        if 3 <= y <= 12 and x in (1, 14):
            return STEEL[3]
    elif face == "top":
        if (x, y) in TOP_CORNERS:
            return STRIP[0]
        if 3 <= x <= 12 and 3 <= y <= 12:
            if x in (3, 12) or y in (3, 12):
                return STEEL[3]
            if (x, y) in TOP_GLOW:
                return CRYSTAL[3]
            return CRYSTAL[1] if (x + y) % 3 == 0 else CRYSTAL[0]
    elif face == "bottom" and (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
        return STEEL[4]
    return None


def draw_charger(scale=1):
    """The charger's side, top and bottom at 16 * scale pixels: the same layout at every size; the steel grain and the
    light strips' bright middle are drawn per real pixel, so an HD face is drawn, not blown up."""
    n = 16 * scale
    out = []
    for salt, face in enumerate(("side", "top", "bottom"), 1):
        px = {}
        for ry in range(n):
            for rx in range(n):
                x, y = rx // scale, ry // scale
                c = charger_layout(face, x, y)
                if c is None:
                    c = steel(rx, ry, salt)
                elif scale > 1 and c in STRIP and face == "side" and rx % scale in (scale // 2 - 1, scale // 2):
                    c = (200, 240, 255)  # the strip's bright core line
                px[(rx, ry)] = c
        out.append(px)
    return out


def collar_pixels():
    """#671: the texture pixels of the collar band (the neck part of the trim bands has the same ones)."""
    out = []
    for side, col in (("west", BOXES["body"][4] - 2), ("east", 1)):
        x0, y0, w, h = faces("body")[side]
        out += [(x0 + col, y0 + y) for y in range(h)]
    x0, y0, w, h = faces("body")["up"]
    out += [(x0 + c, y0 + 1) for c in range(w)]
    return out


def draw_no_collar(tier):
    """#671: the collar switched off on the companion's screen: the stone (and a Chaos companion's cracks) where the
    collar band is, drawn over the tier's texture."""
    base, _ = draw_creature(tier, dict(TIERS[tier], collar=None, trim=None))
    return {p: base[p] for p in collar_pixels() if p in base}


def draw_dye_masks():
    """Part 6: the dye masks, one pair for every tier (the layout is the same): the crystal pixels of the creature in grey
    (drawn over the tier's texture, tinted with the dye) and the whole glow layer in grey (drawn in place of the tier's
    glow, tinted). A crystal pixel is one where a draw with grey crystals differs from Draconium's."""
    plain = dict(TIERS["draconium"], collar=None)
    base, _ = draw_creature("draconium", plain)
    grey, _ = draw_creature("draconium", dict(plain, crystal=GREY))
    _, grey_glow = draw_creature("draconium", dict(DYE_PALETTE, crystal=GREY))
    mask = {k: v for k, v in grey.items() if base.get(k) != v}
    return mask, grey_glow


WHISTLE_ICON = """
................
................
...........cc...
..........cCCc..
.........cCCCc..
........KsSSCc..
.......KsSSSK...
......KsSSSK....
.....KsShSK.....
....KsSSSK......
...KsSSSK.......
..KSSSSK........
..KSSSK.........
...KKK..........
................
................
"""


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def main():
    scale = hdkit.scale_arg()
    if scale > 1:
        # the HD pack (make_hd_pack.py): only the charger's block faces; the creature and items stay 16x
        for face, px_ in zip(("side", "top", "bottom"), draw_charger(scale)):
            pngio.write_png(os.path.join(hdkit.tex_dir(scale, "block"), "companion_charger_" + face + ".png"), 16 * scale, 16 * scale, px_)
        print("wrote the Companion Charger textures at scale %d" % scale)
        return
    tex = os.path.join(ASSETS, "textures", "entity", "crystal_companion")
    for tier in TIERS:
        px, glow = draw_creature(tier)
        pngio.write_png(os.path.join(tex, tier + ".png"), W, H, px)
        pngio.write_png(os.path.join(tex, tier + "_glow.png"), W, H, glow)
        pngio.write_png(os.path.join(tex, tier + "_no_collar.png"), W, H, draw_no_collar(tier))
    pngio.write_png(os.path.join(ASSETS, "textures", "item", "crystal_companion.png"), 16, 16, draw_icon())
    write_json(os.path.join(ASSETS, "models", "item", "crystal_companion.json"),
               {"parent": "minecraft:item/generated", "textures": {"layer0": MOD + ":item/crystal_companion"}})
    write_json(os.path.join(ASSETS, "items", "crystal_companion.json"),
               {"model": {"type": "minecraft:model", "model": MOD + ":item/crystal_companion"}})
    for name, rows in (("companion_core", CORE_ICON), ("companion_seed", SEED_ICON)):
        pngio.write_png(os.path.join(ASSETS, "textures", "item", name + ".png"), 16, 16, icon(rows, CORE_COLOURS))
        write_json(os.path.join(ASSETS, "models", "item", name + ".json"),
                   {"parent": "minecraft:item/generated", "textures": {"layer0": MOD + ":item/" + name}})
        write_json(os.path.join(ASSETS, "items", name + ".json"),
                   {"model": {"type": "minecraft:model", "model": MOD + ":item/" + name}})
    mask, glow_mask = draw_dye_masks()
    pngio.write_png(os.path.join(tex, "dye.png"), W, H, mask)
    pngio.write_png(os.path.join(tex, "dye_glow.png"), W, H, glow_mask)
    whistle = dict(CORE_COLOURS, S=STONE[1], s=STONE[2], h=CYAN)
    pngio.write_png(os.path.join(ASSETS, "textures", "item", "companion_whistle.png"), 16, 16, icon(WHISTLE_ICON, whistle))
    write_json(os.path.join(ASSETS, "models", "item", "companion_whistle.json"),
               {"parent": "minecraft:item/handheld", "textures": {"layer0": MOD + ":item/companion_whistle"}})
    write_json(os.path.join(ASSETS, "items", "companion_whistle.json"),
               {"model": {"type": "minecraft:model", "model": MOD + ":item/companion_whistle"}})
    side, top, bottom = draw_charger()
    for face, px_ in (("side", side), ("top", top), ("bottom", bottom)):
        pngio.write_png(os.path.join(ASSETS, "textures", "block", "companion_charger_" + face + ".png"), 16, 16, px_)
    write_json(os.path.join(ASSETS, "models", "block", "companion_charger.json"),
               {"parent": "minecraft:block/cube_bottom_top", "textures": {
                   "top": MOD + ":block/companion_charger_top", "bottom": MOD + ":block/companion_charger_bottom",
                   "side": MOD + ":block/companion_charger_side"}})
    write_json(os.path.join(ASSETS, "blockstates", "companion_charger.json"),
               {"variants": {"": {"model": MOD + ":block/companion_charger"}}})
    write_json(os.path.join(ASSETS, "items", "companion_charger.json"),
               {"model": {"type": "minecraft:model", "model": MOD + ":block/companion_charger"}})
    print("wrote the Crystal Companion textures, models and item definitions, and the Companion Charger's")


if __name__ == "__main__":
    main()
