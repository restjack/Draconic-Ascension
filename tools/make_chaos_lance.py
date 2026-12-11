"""Chaos Lance (#374): the four item textures, their item models and item definitions.

Usage: python -I tools/make_chaos_lance.py
Plain Python (tools/pngio.py, no Pillow). DA's own art, drawn here pixel by pixel; no pixels from DE or any other pack.
Writes under src/main/resources/assets/draconicascension/:
  textures/item/<tier>_chaos_lance.png   16x16: a lance held corner to corner, bottom left to top right. A graphite
                                         shaft with a dark edge, a wrapped grip, a tier-coloured pommel and cross guard,
                                         and a long crystal tip in the tier colour (light face up-left, dark face
                                         down-right, a white glint near the point)
  models/item/<tier>_chaos_lance.json    handheld, like a tool
  items/<tier>_chaos_lance.json
Tier colours: the house tier colours (ui/TierColours.java): Drake blue, Wyvern purple, Draconic orange, Chaotic red.
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import pngio  # noqa: E402

ASSETS = os.path.join(HERE, "..", "src", "main", "resources", "assets", "draconicascension")
MOD = "draconicascension"

TIERS = {"drake": 0x3A7DFF, "wyvern": 0x9B4DFF, "draconic": 0xFF8A2A, "chaotic": 0xD0202A}

METAL = (0x8E, 0x90, 0x9C)
METAL_DARK = (0x3C, 0x3E, 0x48)
GRIP = (0x4A, 0x3A, 0x44)
GRIP_DARK = (0x2A, 0x20, 0x28)
GLINT = (0xFF, 0xFF, 0xFF)


def rgb(c):
    return (c >> 16 & 255, c >> 8 & 255, c & 255)


def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def draw(colour):
    base = rgb(colour)
    light = mix(base, (255, 255, 255), 0.45)
    dark = mix(base, (0, 0, 0), 0.45)
    px = {}
    # shaft: (2, 13) up to (8, 7), one pixel a row, with a dark edge on its right; a wrapped grip near the bottom
    for t in range(7):
        x, y = 2 + t, 13 - t
        grip = 1 <= t <= 3
        px[(x, y)] = GRIP if grip else METAL
        px[(x + 1, y)] = GRIP_DARK if grip else METAL_DARK
    px[(9, 6)] = METAL  # the collar the crystal sits in
    # pommel
    px[(1, 14)] = base
    px[(2, 14)] = dark
    px[(1, 15)] = dark
    # cross guard, across the shaft below the collar
    px[(7, 6)] = base
    px[(6, 5)] = dark
    px[(9, 8)] = base
    px[(10, 9)] = dark
    # crystal tip: a centre line from (10, 5) to (14, 1), its light face to the left, its dark face below
    for k in range(5):
        x, y = 10 + k, 5 - k
        px[(x, y)] = base
        px[(x - 1, y)] = light
        px[(x, y + 1)] = dark
    px[(14, 1)] = GLINT
    px[(15, 0)] = light
    return {p: c for p, c in px.items() if 0 <= p[0] < 16 and 0 <= p[1] < 16}


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def main():
    for tier, colour in TIERS.items():
        name = f"{tier}_chaos_lance"
        pngio.write_png(os.path.join(ASSETS, "textures", "item", name + ".png"), 16, 16, draw(colour))
        write_json(os.path.join(ASSETS, "models", "item", name + ".json"),
                   {"parent": "minecraft:item/handheld", "textures": {"layer0": f"{MOD}:item/{name}"}})
        write_json(os.path.join(ASSETS, "items", name + ".json"),
                   {"model": {"type": "minecraft:model", "model": f"{MOD}:item/{name}"}})
    print("Chaos Lance: 4 textures, models and item definitions written")


if __name__ == "__main__":
    main()
