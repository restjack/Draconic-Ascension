"""Shield Gauntlet (#500; Drake #602): the four item textures, their item models and item definitions.

Usage: python -I tools/make_shield_gauntlet.py
Plain Python (tools/pngio.py, no Pillow). DA's own art, drawn here pixel by pixel from the Chaos Lance's steel and the
house tier colours; no pixels from DE or any other pack.
Writes under src/main/resources/assets/draconicascension/:
  textures/item/<tier>_shield_gauntlet.png   16x16: the back of an armoured glove, fingers up. Steel fingers and plate
                                             (the Chaos Lance's metal), a thumb on the left, a tier-coloured crystal
                                             set in the back of the hand (light face up-left, dark face down-right,
                                             a white glint) and a tier-coloured cuff at the wrist
  models/item/<tier>_shield_gauntlet.json    a flat item (minecraft:item/generated)
  items/<tier>_shield_gauntlet.json
  textures/misc/shield_hex.png               #506: 64x64 white energy grid for the dome (ShieldDomes): hex lines with a
                                             soft glow, brighter corners, a faint fill; alpha only, tinted in game by
                                             the tier colour. Tiles both ways (2 hexes across, 2 rows down)
Tier colours: the house tier colours (ui/TierColours.java): Wyvern purple, Draconic orange, Chaotic red; Drake (#602)
the deco Drake blue 0x48B8FF (tools/deco_hd.py, as the Drake Repair Station, Enchanter and Disenchanter).
"""
import json
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import pngio  # noqa: E402

ASSETS = os.path.join(HERE, "..", "src", "main", "resources", "assets", "draconicascension")
MOD = "draconicascension"

TIERS = {"drake": 0x48B8FF, "wyvern": 0x9B4DFF, "draconic": 0xFF8A2A, "chaotic": 0xD0202A}

# the Chaos Lance's steel (tools/make_chaos_lance.py)
METAL = (0x8E, 0x90, 0x9C)
METAL_DARK = (0x3C, 0x3E, 0x48)
METAL_LIGHT = (0xC4, 0xC6, 0xD0)
OUTLINE = (0x1C, 0x1C, 0x24)
GLINT = (0xFF, 0xFF, 0xFF)

# o outline, l / m / d steel light / mid / dark, T / t / k tier light / tier / tier dark, w glint, . clear
GRID = [
    "................",
    "....oooooooo....",
    "...olmlmlmlmo...",
    "...olmlmlmlmo...",
    "...olmlmlmlmo...",
    ".oooddddddddo...",
    "olmolmmTtmmdo...",
    "olmolmTwttmdo...",
    "olmolmtttkmdo...",
    "olmolmmtkmmdo...",
    ".oo.olmmmmmdo...",
    "...oddddddddo...",
    "..oTTTTTTTTTTo..",
    "..otttttttttto..",
    "..okkkkkkkkkko..",
    "..oooooooooooo..",
]


def rgb(c):
    return (c >> 16 & 255, c >> 8 & 255, c & 255)


def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def draw(colour):
    base = rgb(colour)
    pal = {"o": OUTLINE, "l": METAL_LIGHT, "m": METAL, "d": METAL_DARK, "t": base,
           "T": mix(base, (255, 255, 255), 0.45), "k": mix(base, (0, 0, 0), 0.45), "w": GLINT}
    px = {}
    for y, row in enumerate(GRID):
        assert len(row) == 16, row
        for x, ch in enumerate(row):
            if ch != ".":
                px[(x, y)] = pal[ch]
    return px


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


HEX_W = HEX_H = 64
SQ3 = math.sqrt(3)


def hex_edge(x, y):
    """Distance (hex units, side 1) from the point to the nearest hex edge, and to the nearest corner. Pointy-top hexes;
    the texture's 64 px across are 2 hexes (period sqrt(3) each) and its 64 px down 2 rows (period 3)."""
    X = x / (HEX_W / 2) * SQ3
    Y = y / HEX_H * 3
    q = SQ3 / 3 * X - Y / 3
    r = 2 / 3 * Y
    cx, cz = q, r
    cy = -cx - cz
    rx, ry, rz = round(cx), round(cy), round(cz)
    dx, dy, dz = abs(rx - cx), abs(ry - cy), abs(rz - cz)
    if dx > dy and dx > dz:
        rx = -ry - rz
    elif dy > dz:
        ry = -rx - rz
    else:
        rz = -rx - ry
    mx, my = SQ3 * (rx + rz / 2), 1.5 * rz
    ox, oy = X - mx, Y - my
    proj = max(abs(ox), abs(0.5 * ox + SQ3 / 2 * oy), abs(-0.5 * ox + SQ3 / 2 * oy))
    edge = SQ3 / 2 - proj
    corner = min(math.hypot(ox - math.cos(a) , oy - math.sin(a)) for a in [math.pi / 6 + k * math.pi / 3 for k in range(6)])
    return edge, corner


def hex_texture():
    """The dome's energy grid: alpha 255 on the lines, a glow fading over 3 px, corners brighter, 20 inside."""
    unit = HEX_W / 2 / SQ3  # px per hex unit across
    px = []
    for y in range(HEX_H):
        for x in range(HEX_W):
            total = 0.0
            for sy in range(4):
                for sx in range(4):
                    e, c = hex_edge(x + (sx + 0.5) / 4, y + (sy + 0.5) / 4)
                    e *= unit
                    c *= unit
                    a = 1.0 if e < 0.8 else max(0.0, 0.55 * (1 - (e - 0.8) / 3.0))
                    if c < 2.5:
                        a = 1.0
                    total += max(a, 0.08)
            px.append((255, 255, 255, round(255 * total / 16)))
    return px


def main():
    pngio.write_png(os.path.join(ASSETS, "textures", "misc", "shield_hex.png"), HEX_W, HEX_H, hex_texture())
    assert len(GRID) == 16
    for tier, colour in TIERS.items():
        name = f"{tier}_shield_gauntlet"
        pngio.write_png(os.path.join(ASSETS, "textures", "item", name + ".png"), 16, 16, draw(colour))
        write_json(os.path.join(ASSETS, "models", "item", name + ".json"),
                   {"parent": "minecraft:item/generated", "textures": {"layer0": f"{MOD}:item/{name}"}})
        write_json(os.path.join(ASSETS, "items", name + ".json"),
                   {"model": {"type": "minecraft:model", "model": f"{MOD}:item/{name}"}})
    print(f"Shield Gauntlet: {len(TIERS)} textures, models and item definitions written, and the dome's grid")


if __name__ == "__main__":
    main()
