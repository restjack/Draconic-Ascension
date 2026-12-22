"""Crystal Companion (#613): the creature's texture, its glow texture, and the item's icon, model and definition.

Usage: python -I tools/make_crystal_companion.py
Plain Python (tools/pngio.py: zlib and struct, no Pillow). DA's own art, drawn here pixel by pixel.

The creature is the first tier (Draconium): a dark stone body, purple to blue-violet crystal shards with cyan tips, cyan
eyes and a cyan chest heart. The 64x64 layout matches CompanionModel (each box's usual cube unwrap at its texOffs):
keep the BOXES table and the model in step.
  textures/entity/crystal_companion/draconium.png       the creature
  textures/entity/crystal_companion/draconium_glow.png  the glow layer: eyes, heart and shards only, full bright
  textures/item/crystal_companion.png, models/item/crystal_companion.json, items/crystal_companion.json
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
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


def crystal_row(y, h):
    """Crystal colour for row y of h on a shard's side, tip (row 0) to base."""
    t = 1 - y / max(1, h - 1)
    return CRYSTAL[min(len(CRYSTAL) - 1, int(t * (len(CRYSTAL) - 1) + 0.5))]


def paint_shard(px, glow, name):
    f = faces(name)
    for side in ("west", "north", "east", "south"):
        rect = f[side]
        def side_colour(x, y, w, h):
            c = crystal_row(y, h)
            if x == 0:  # a darker edge gives the shard its facets
                c = tuple(int(v * 0.8) for v in c)
            return c
        fill(px, rect, side_colour)
        fill(glow, rect, lambda x, y, w, h: crystal_row(y, h) + ((150 if y == 0 else 95),))
    fill(px, f["up"], lambda x, y, w, h: CRYSTAL[-1])
    fill(glow, f["up"], lambda x, y, w, h: CRYSTAL[-1] + (170,))
    fill(px, f["down"], lambda x, y, w, h: CRYSTAL[0])


def draw_creature():
    px, glow = {}, {}
    for name in ("body", "head", "snout", "ear", "leg", "tail"):
        paint_stone(px, name)

    # chest heart on the body's front, below where the head hangs (rows 3 to 5)
    heart = [".X..X.", ".XXXX.", "..XX.."]
    x0, y0, w, h = faces("body")["north"]
    for r, row in enumerate(heart):
        for c, ch in enumerate(row):
            if ch == "X":
                col = CYAN_LIGHT if (r == 1 and c in (2, 3)) else CYAN
                px[(x0 + c, y0 + 3 + r)] = col
                glow[(x0 + c, y0 + 3 + r)] = col + (255,)
    # a faint crystal seam along the spine (top face, middle columns)
    x0, y0, w, h = faces("body")["up"]
    for y in range(h):
        if noise(y, 7, 3) < 0.5:
            px[(x0 + 2 + (y % 2), y0 + y)] = CRYSTAL[1]

    # eyes: the head's front, row 1, two pixels each side; one on each side face at the front edge
    x0, y0, w, h = faces("head")["north"]
    for c in (0, 1, 4, 5):
        px[(x0 + c, y0 + 1)] = CYAN
        glow[(x0 + c, y0 + 1)] = CYAN + (255,)
    for c in range(6):
        px[(x0 + c, y0 + 0)] = STONE[3]  # brow
    for side, col in (("west", 5), ("east", 0)):
        x0, y0, w, h = faces("head")[side]
        px[(x0 + col, y0 + 1)] = CYAN
        glow[(x0 + col, y0 + 1)] = CYAN + (255,)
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
                px[(x0 + x, y0 + y)] = CRYSTAL[1] if (x + y) % 2 else CRYSTAL[2]
    x0, y0, w, h = faces("leg")["down"]
    fill(px, (x0, y0, w, h), lambda x, y, w, h: CRYSTAL[1])

    # tail: crystal towards the tip (west face: tip on the left; east face: tip on the right)
    for side, tip_left in (("west", True), ("east", False), ("up", True), ("down", True)):
        x0, y0, w, h = faces("tail")[side]
        for y in range(h):
            for x in range(w):
                # 0 at the tip; on the top and bottom faces the rows run along the tail, tip first
                along = y if side in ("up", "down") else (x if tip_left else w - 1 - x)
                if along < 2:
                    px[(x0 + x, y0 + y)] = CRYSTAL[2 if along == 0 else 1]
    x0, y0, w, h = faces("tail")["south"]
    fill(px, (x0, y0, w, h), lambda x, y, w, h: CRYSTAL[3])

    for name in ("shard_big", "shard_small", "leg_shard"):
        paint_shard(px, glow, name)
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


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def main():
    px, glow = draw_creature()
    tex = os.path.join(ASSETS, "textures", "entity", "crystal_companion")
    pngio.write_png(os.path.join(tex, "draconium.png"), W, H, px)
    pngio.write_png(os.path.join(tex, "draconium_glow.png"), W, H, glow)
    pngio.write_png(os.path.join(ASSETS, "textures", "item", "crystal_companion.png"), 16, 16, draw_icon())
    write_json(os.path.join(ASSETS, "models", "item", "crystal_companion.json"),
               {"parent": "minecraft:item/generated", "textures": {"layer0": MOD + ":item/crystal_companion"}})
    write_json(os.path.join(ASSETS, "items", "crystal_companion.json"),
               {"model": {"type": "minecraft:model", "model": MOD + ":item/crystal_companion"}})
    print("wrote the Crystal Companion textures, item model and item definition")


if __name__ == "__main__":
    main()
