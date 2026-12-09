"""Draw the DA 1.6.0 item textures: Fusion Injector Upgrade Kits (one per target tier) and the Soulbound module; and
the Soul Spawner Kits (#16, placeholder: a cage with the soul inside, on the tier's slab, under the tier's arrow).

Usage: python -I tools/make_kit_icons.py            (everything)
       python -I tools/make_kit_icons.py spawner    (only the Soul Spawner Kits)
Writes into src/main/resources/assets/draconicascension/textures/{item, module}. Uses Pillow when it is there, else a
small PNG writer of its own (standard library only), so it runs offline.

Same method as make_rift_charge_icons.py: a 12x12 map at (2, 2) on a 16x16 canvas, then every empty pixel touching a
coloured one (4-neighbour) gets the dark outline. Kits: a small injector (DE's pedestal look) with an arrow in the colour
of the tier it makes (Wyvern purple, Draconic orange, Chaotic red). Soulbound: a soul flame over a heart-shaped shield.
"""
import os
import struct
import sys
import zlib

try:
    from PIL import Image
except ImportError:  # no Pillow: write_png below does the same pixels
    Image = None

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

SPAWNER_KIT = """
.....AA.....
....AaaA....
...AaAAaA...
.....aA.....
............
..MMMMMMMM..
..MgKgKgKM..
..MKsSsKgM..
..MgSsSgKM..
..MKgKgKgM..
..MMMMMMMM..
..aAAAAAAa.."""


def write_png(pixels, path):
    """pixels: 16 rows of 16 (r, g, b, a) tuples. A plain 8-bit RGBA PNG."""
    raw = b"".join(b"\x00" + b"".join(bytes(px) for px in row) for row in pixels)

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xffffffff)

    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0)) \
        + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b"")
    with open(path, "wb") as f:
        f.write(png)


def draw(rows, pal, path):
    img = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
    grid = [r for r in rows.strip("\n").split("\n")]
    for y, row in enumerate(grid):
        for x, c in enumerate(row):
            if c != ".":
                img[y + 2][x + 2] = hex_rgba(pal[c])
    out = [list(r) for r in img]
    for y in range(16):
        for x in range(16):
            if img[y][x][3]: continue
            if any(0 <= x + dx < 16 and 0 <= y + dy < 16 and img[y + dy][x + dx][3]
                   for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                out[y][x] = hex_rgba(OUTLINE)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    if Image is not None:
        pic = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        for y in range(16):
            for x in range(16):
                pic.putpixel((x, y), out[y][x])
        pic.save(path)
    else:
        write_png(out, path)
    print("wrote", path)


def hex_rgba(h):
    h = h.lstrip("#")
    return int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255


def main():
    root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "draconicascension", "textures")
    for tier, (light, dark) in TIER.items():
        draw(SPAWNER_KIT, {**BASE, "A": light, "a": dark, "s": "#7ff0ff", "S": "#2aa8c8"},
             os.path.join(root, "item", f"{tier}_soul_spawner_kit.png"))
    if sys.argv[1:] == ["spawner"]:
        return
    for tier, (light, dark) in TIER.items():
        draw(KIT, {**BASE, "A": light, "a": dark}, os.path.join(root, "item", f"{tier}_injector_kit.png"))
    draw(SOUL, {**BASE, "T": "#7ff0ff", "t": "#2aa8c8", "S": "#d8b8ff", "s": "#7a4ac8"}, os.path.join(root, "module", "wyvern_soulbound.png"))


if __name__ == "__main__":
    main()
