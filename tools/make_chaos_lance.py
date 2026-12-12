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
#428: creative_chaos_lance, the Creative Chaos Lance: a white crystal (LanceMath.CREATIVE_RGB, the Creative Laser Drill's
white), a black steel shaft and a rainbow grip, pommel and guard (the Creative drill's rainbow strip colours).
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
# #428: the Creative Chaos Lance's crystal and beam (LanceMath.CREATIVE_RGB)
CREATIVE = 0xF4F7FF
LANCES = dict(TIERS, creative=CREATIVE)
# the Creative Laser Drill's rainbow (tools/make_laser_drill.py), pommel to guard
RAINBOW = [(0xFF, 0x4A, 0x4A), (0xFF, 0xC8, 0x3A), (0x4A, 0xE0, 0x6A), (0x48, 0x9A, 0xFF), (0xB0, 0x5A, 0xFF)]
# #428: black steel (the Chaotic drill's) for the Creative lance's shaft
BLACK = (0x26, 0x24, 0x2A)
BLACK_DARK = (0x12, 0x10, 0x14)
# the white crystal's shaded face: a cool blue-grey, so the white tip still has a shape
ICE_DARK = (0x8C, 0x9C, 0xC8)

METAL = (0x8E, 0x90, 0x9C)
METAL_DARK = (0x3C, 0x3E, 0x48)
GRIP = (0x4A, 0x3A, 0x44)
GRIP_DARK = (0x2A, 0x20, 0x28)
GLINT = (0xFF, 0xFF, 0xFF)


def rgb(c):
    return (c >> 16 & 255, c >> 8 & 255, c & 255)


def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def draw(colour, creative=False):
    base = rgb(colour)
    light = mix(base, (255, 255, 255), 0.45)
    dark = ICE_DARK if creative else mix(base, (0, 0, 0), 0.45)
    metal, metal_dark = (BLACK, BLACK_DARK) if creative else (METAL, METAL_DARK)
    px = {}
    # shaft: (2, 13) up to (8, 7), one pixel a row, with a dark edge on its right; a wrapped grip near the bottom
    # (#428: the Creative grip is three rainbow wraps)
    for t in range(7):
        x, y = 2 + t, 13 - t
        grip = 1 <= t <= 3
        if creative and grip:
            px[(x, y)] = RAINBOW[t]
            px[(x + 1, y)] = mix(RAINBOW[t], (0, 0, 0), 0.45)
            continue
        px[(x, y)] = GRIP if grip else metal
        px[(x + 1, y)] = GRIP_DARK if grip else metal_dark
    px[(9, 6)] = metal  # the collar the crystal sits in
    # pommel (#428: red on the Creative lance, the rainbow's first colour)
    pommel = RAINBOW[0] if creative else base
    px[(1, 14)] = pommel
    px[(2, 14)] = mix(pommel, (0, 0, 0), 0.45)
    px[(1, 15)] = mix(pommel, (0, 0, 0), 0.45)
    # cross guard, across the shaft below the collar (#428: the rainbow's blue and violet on the Creative lance)
    gl, gr = (RAINBOW[3], RAINBOW[4]) if creative else (base, base)
    px[(7, 6)] = gl
    px[(6, 5)] = mix(gl, (0, 0, 0), 0.45)
    px[(9, 8)] = gr
    px[(10, 9)] = mix(gr, (0, 0, 0), 0.45)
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
    for tier, colour in LANCES.items():
        name = f"{tier}_chaos_lance"
        pngio.write_png(os.path.join(ASSETS, "textures", "item", name + ".png"), 16, 16, draw(colour, tier == "creative"))
        write_json(os.path.join(ASSETS, "models", "item", name + ".json"),
                   {"parent": "minecraft:item/handheld", "textures": {"layer0": f"{MOD}:item/{name}"}})
        write_json(os.path.join(ASSETS, "items", name + ".json"),
                   {"model": {"type": "minecraft:model", "model": f"{MOD}:item/{name}"}})
    print(f"Chaos Lance: {len(LANCES)} textures, models and item definitions written")


if __name__ == "__main__":
    main()
