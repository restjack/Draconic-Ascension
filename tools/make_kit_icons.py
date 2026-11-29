"""Draw the DA 1.6.0 item textures: Fusion Injector Upgrade Kits (one per target tier) and the Soulbound module.

Usage: python -I tools/make_kit_icons.py
Writes into src/main/resources/assets/draconicascension/textures/{item, module}.

Same method as make_rift_charge_icons.py: a 12x12 map at (2, 2) on a 16x16 canvas, then every empty pixel touching a
coloured one (4-neighbour) gets the dark outline. Kits: a small injector (DE's pedestal look) with an arrow in the colour
of the tier it makes (Wyvern purple, Draconic orange, Chaotic red). Soulbound: a soul flame over a heart-shaped shield.
"""
import os
from PIL import Image

OUTLINE = "#140c1c"
BASE = {"M": "#b8b8c6", "g": "#60606c", "W": "#f2f2f6", "K": "#26262c"}
TIER = {"wyvern": ("#a850ff", "#5a2a9a"), "draconic": ("#ff9a1f", "#a85a10"), "chaotic": ("#e82a2a", "#6a1010")}

KIT = """
.....AA.....
....AaaA....
...AaAAaA...
.....aA.....
.....aA.....
............
..MMMMMMMM..
..MWggggWM..
...MggggM...
...MKKKKM...
..MMMMMMMM..
..gggggggg.."""

SOUL = """
.....TT.....
....TtT.....
....TttT....
...TtWtT....
...TtWWtT...
..SS.TT.SS..
.SssS..SssS.
.SsssSSsssS.
..SssssssS..
...SssssS...
....SssS....
.....SS....."""


def draw(rows, pal, path):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    grid = [r for r in rows.strip("\n").split("\n")]
    for y, row in enumerate(grid):
        for x, c in enumerate(row):
            if c != ".":
                img.putpixel((x + 2, y + 2), hex_rgba(pal[c]))
    out = img.copy()
    for y in range(16):
        for x in range(16):
            if img.getpixel((x, y))[3]: continue
            if any(0 <= x + dx < 16 and 0 <= y + dy < 16 and img.getpixel((x + dx, y + dy))[3]
                   for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                out.putpixel((x, y), hex_rgba(OUTLINE))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    out.save(path)
    print("wrote", path)


def hex_rgba(h):
    h = h.lstrip("#")
    return int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255


def main():
    root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "draconicascension", "textures")
    for tier, (light, dark) in TIER.items():
        draw(KIT, {**BASE, "A": light, "a": dark}, os.path.join(root, "item", f"{tier}_injector_kit.png"))
    draw(SOUL, {**BASE, "T": "#7ff0ff", "t": "#2aa8c8", "S": "#d8b8ff", "s": "#7a4ac8"}, os.path.join(root, "module", "wyvern_soulbound.png"))


if __name__ == "__main__":
    main()
