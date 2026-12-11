"""Crystal Laser Drill (#375): the four item textures, their item models and item definitions.

Usage: python -I tools/make_laser_drill.py
Plain Python (tools/pngio.py, no Pillow). DA's own art, drawn here pixel by pixel; no pixels from DE or any other pack.
Look A, "Rift emitter" (owner pick), first pass at 16x:
  textures/item/<tier>_laser_drill.png   16x16: a steel shaft held corner to corner, bottom left to top right, with a
                                         light top edge, a tier-coloured energy strip down the middle, a dark lower
                                         edge and two bright steel bands; at the head a tier crystal (light face
                                         up-left, dark face down-right, a white glint) held in two crossed steel rings.
                                         The Chaotic one is black steel with red cracks.
  models/item/<tier>_laser_drill.json    handheld, like a tool
Part 5 (item renderer):
  textures/item/<tier>_laser_drill_shaft.png  the same shaft and bands with no crystal or rings, a steel prong at the
                                         top end: what the hand holds, the 3D head is drawn on it by the renderer
  models/item/<tier>_laser_drill_held.json    handheld, layer0 the shaft
  items/<tier>_laser_drill.json          the flat icon in a GUI slot, on the ground and in a frame; in a hand (and on a
                                         head) the shaft plus the special renderer "draconicascension:laser_drill" (the
                                         turning crystal in its two spinning rings, client/LaserDrillItemRenderer)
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

TIERS = {"drake": 0x3A7DFF, "wyvern": 0x9B4DFF, "draconic": 0xFF8A2A, "chaotic": 0xD0202A}

STEEL = (0x9A, 0x9E, 0xAA)
STEEL_LIGHT = (0xC8, 0xCC, 0xD6)
STEEL_DARK = (0x44, 0x47, 0x52)
BLACK = (0x26, 0x24, 0x2A)
BLACK_LIGHT = (0x48, 0x44, 0x4C)
BLACK_DARK = (0x12, 0x10, 0x14)
GLINT = (0xFF, 0xFF, 0xFF)


def rgb(c):
    return (c >> 16 & 255, c >> 8 & 255, c & 255)


def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def draw(tier, colour, head=True):
    base = rgb(colour)
    light = mix(base, (255, 255, 255), 0.45)
    dark = mix(base, (0, 0, 0), 0.45)
    chaotic = tier == "chaotic"
    s, sl, sd = (BLACK, BLACK_LIGHT, BLACK_DARK) if chaotic else (STEEL, STEEL_LIGHT, STEEL_DARK)
    px = {}
    # shaft from (1, 14) up to (8, 7): light edge above, energy strip, dark edge below
    for t in range(8):
        x, y = 1 + t, 14 - t
        px[(x, y - 1)] = sl
        px[(x, y)] = base if 1 <= t <= 6 else s
        px[(x + 1, y)] = sd
    for t in (2, 5):  # steel bands across the strip
        x, y = 1 + t, 14 - t
        px[(x, y)] = sl
        px[(x + 1, y)] = s
    if chaotic:  # red cracks in the black steel
        px[(2, 12)] = dark
        px[(6, 9)] = base
        px[(8, 6)] = dark
    if not head:  # part 5: the shaft alone, with a prong the renderer's rings sit on
        px[(9, 6)] = sl
        px[(10, 6)] = sd
        return {p: c for p, c in px.items() if 0 <= p[0] < 16 and 0 <= p[1] < 16}
    # two crossed rings round the head, centre (11.5, 4.5)
    cx, cy = 11.5, 4.5
    for x in range(16):
        for y in range(16):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            ring1 = 3.0 <= math.hypot(dx, dy) <= 4.0
            ring2 = abs(math.hypot(dx / 0.45, dy) - 3.5) <= 0.5
            if ring1 or ring2:
                px[(x, y)] = sd if dy > 0.5 else s
    # the crystal: a small diamond in the middle of the rings
    for (x, y) in ((11, 3), (12, 3), (10, 4), (11, 4), (12, 4), (13, 4), (11, 5), (12, 5), (11, 2), (12, 6)):
        px[(x, y)] = base
    for (x, y) in ((11, 2), (10, 4), (11, 3)):
        px[(x, y)] = light
    for (x, y) in ((12, 6), (13, 4), (12, 5)):
        px[(x, y)] = dark
    px[(11, 3)] = GLINT
    return {p: c for p, c in px.items() if 0 <= p[0] < 16 and 0 <= p[1] < 16}


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def main():
    for tier, colour in TIERS.items():
        name = f"{tier}_laser_drill"
        pngio.write_png(os.path.join(ASSETS, "textures", "item", name + ".png"), 16, 16, draw(tier, colour))
        write_json(os.path.join(ASSETS, "models", "item", name + ".json"),
                   {"parent": "minecraft:item/handheld", "textures": {"layer0": f"{MOD}:item/{name}"}})
        pngio.write_png(os.path.join(ASSETS, "textures", "item", name + "_shaft.png"), 16, 16, draw(tier, colour, head=False))
        write_json(os.path.join(ASSETS, "models", "item", name + "_held.json"),
                   {"parent": "minecraft:item/handheld", "textures": {"layer0": f"{MOD}:item/{name}_shaft"}})
        write_json(os.path.join(ASSETS, "items", name + ".json"), item_definition(name, tier))
    print("Crystal Laser Drill: 4 icons, 4 shafts, their models and item definitions written")


def item_definition(name, tier):
    """Flat icon in a GUI slot, on the ground and in a frame; in hand the shaft and the renderer's 3D head."""
    held = f"{MOD}:item/{name}_held"
    return {"model": {
        "type": "minecraft:select",
        "property": "minecraft:display_context",
        "cases": [{"when": ["gui", "ground", "fixed"], "model": {"type": "minecraft:model", "model": f"{MOD}:item/{name}"}}],
        "fallback": {"type": "minecraft:composite", "models": [
            {"type": "minecraft:model", "model": held},
            {"type": "minecraft:special", "base": held, "model": {"type": f"{MOD}:laser_drill", "tier": list(TIERS).index(tier)}}]}}}


if __name__ == "__main__":
    main()
