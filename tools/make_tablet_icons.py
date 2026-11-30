"""Draconic Tablet (job 07): item textures and screen icons, drawn here (no Draconic Evolution pixels).

Usage: python -I tools/make_tablet_icons.py
Plain Python (zlib PNG writer), no PIL needed. Writes under src/main/resources/assets/draconicascension/:
  textures/item/<tier>_dislocator_tablet.png   16x16: a dark slab with a tier-coloured rim and a purple swirl screen
  textures/gui/gadget/<icon>.png                16x16 screen icons in the gadget style (tools/make_gadget_assets.py):
                                                a 12x12 pixel map at (2, 2) with a 1 px dark outline
  models/item/<tier>_dislocator_tablet.json, items/<tier>_dislocator_tablet.json
"""
import json
import math
import os
import struct
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "..", "src", "main", "resources", "assets", "draconicascension")
MOD = "draconicascension"

# the Field Crystal / gadget icon palette (tools/make_field_icons.py)
PAL = {
    "T": (0x4F, 0xF0, 0xE0), "t": (0x1E, 0x9C, 0x94),
    "O": (0xFF, 0x9A, 0x1F), "Y": (0xFF, 0xE0, 0x66),
    "R": (0xE8, 0x2A, 0x2A), "r": (0x6A, 0x10, 0x10),
    "P": (0xA8, 0x50, 0xFF), "p": (0x5A, 0x2A, 0x9A),
    "W": (0xF2, 0xF2, 0xF6), "M": (0xB8, 0xB8, 0xC6), "g": (0x60, 0x60, 0x6C),
    "G": (0x7C, 0xFF, 0x4A), "e": (0x2E, 0x9A, 0x22),
    "B": (0x4A, 0x9C, 0xFF), "b": (0x1E, 0x4E, 0xA0),
}
OUTLINE = (0x14, 0x14, 0x1A)

ICONS = {
    # Capture this spot: a camera-like frame with a pin in it
    "capture": """
...MMMM.....
MMMMMMMMMMMM
M..........M
M...PPPP...M
M..PWWWWP..M
M..PWPPWP..M
M..PWPPWP..M
M..PWWWWP..M
M...PPPP...M
M..........M
MMMMMMMMMMMM
............""",
    # Home: a house
    "home": """
.....OO.....
....OYYO....
...OYYYYO...
..OYYYYYYO..
.OOOOOOOOOO.
..MMMMMMMM..
..M......M..
..M.TT...M..
..M.TT.bbM..
..M.TT.bbM..
..M.TT...M..
..MMMMMMMM..""",
    # Party portal: two figures before a portal
    "party": """
..PPPPPPPP..
..PppppppP..
..PpPPPPpP..
..PpP..PpP..
..PpP..PpP..
..PpPPPPpP..
.YY.PppP.YY.
.YY.PPPP.YY.
YYYY....YYYY
YYYY....YYYY
YYYY....YYYY
.YY......YY.""",
    # Sync: two arrows in a circle
    "sync": """
....TTTT....
..TT....TT..
.T.......TT.
T.......TTTT
T........TT.
............
............
.tt........t
tttt.......t
.tt.......t.
..tt....tt..
....tttt....""",
    # Active: a check mark
    "active": """
............
..........GG
.........GGG
........GGG.
.......GGG..
GG....GGG...
GGG..GGG....
.GGGGGG.....
..GGGG......
...GG.......
............
............""",
    # The tablet: a slab with a screen
    "tablet": """
.gggggggggg.
gMMMMMMMMMMg
gMppppppppMg
gMpPPPPPPpMg
gMpPWWWWPpMg
gMpPWPPWPpMg
gMpPWWWWPpMg
gMpPPPPPPpMg
gMppppppppMg
gMMMMMMMMMMg
gMMMMWWMMMMg
.gggggggggg.""",
    # Hotkeys: two key caps
    "keys": """
............
MMMMM..MMMMM
MWWWM..MWWWM
MWYWM..MWWWM
MWWWM..MWYWM
MMMMM..MMMMM
............
MMMMMMMMMMMM
MWWWWWWWWWWM
MWWWYYYYWWWM
MWWWWWWWWWWM
MMMMMMMMMMMM""",
}

TIER_RIM = {"drake": (0x5F, 0xB0, 0xFF), "wyvern": (0xA6, 0x4D, 0xFF), "draconic": (0xFF, 0x8A, 0x1E), "chaotic": (0xFF, 0x33, 0x55)}


# ---------------------------------------------------------------------- PNG

def png(path, w, h, px):
    """px: dict (x, y) -> (r, g, b, a); everything else transparent."""
    raw = bytearray()
    for y in range(h):
        raw.append(0)
        for x in range(w):
            raw.extend(px.get((x, y), (0, 0, 0, 0)))

    def chunk(kind, data):
        c = struct.pack(">I", len(data)) + kind + data
        return c + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    data = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
    data += chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(data)


def grid(art):
    rows = art.strip("\n").split("\n")
    assert len(rows) == 12 and all(len(r) == 12 for r in rows), "icons are 12x12"
    return rows


def icon(art):
    px = {}
    for y, row in enumerate(grid(art)):
        for x, c in enumerate(row):
            if c != ".":
                px[(x + 2, y + 2)] = PAL[c] + (255,)
    for (x, y) in list(px):
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            p = (x + dx, y + dy)
            if p not in px and 0 <= p[0] < 16 and 0 <= p[1] < 16:
                px[p] = OUTLINE + (255,)
    return px


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def tablet(rim):
    """A 12x15 slab (x 2-13, y 0-15) with a 1 px dark edge, a tier-coloured rim, a dark screen with a purple swirl."""
    px = {}
    edge, body = (0x16, 0x14, 0x1E), (0x2C, 0x28, 0x36)
    rim_dark = mix(rim, (0, 0, 0), 0.45)
    for y in range(0, 16):
        for x in range(2, 14):
            outer = x in (2, 13) or y in (0, 15)
            corner = (x in (2, 13)) and (y in (0, 15))
            if corner:
                continue
            if outer:
                px[(x, y)] = edge + (255,)
            elif x in (3, 12) or y in (1, 14):
                px[(x, y)] = (rim if (x + y) % 5 else mix(rim, (255, 255, 255), 0.35)) + (255,)
            else:
                px[(x, y)] = body + (255,)
    # the screen: x 4-11, y 2-10, a swirl around (7.5, 6)
    for y in range(2, 11):
        for x in range(4, 12):
            dx, dy = x - 7.5, (y - 6.0) * 1.1
            r = math.hypot(dx, dy)
            a = math.atan2(dy, dx)
            swirl = (math.sin(a * 2 + r * 1.6) + 1) / 2
            base = mix((0x1A, 0x08, 0x2E), (0xB0, 0x50, 0xFF), swirl * max(0.0, 1 - r / 5.2))
            if r < 1.2:
                base = mix(base, (0xF0, 0xD8, 0xFF), 0.6)
            px[(x, y)] = base + (255,)
    # a button row under the screen, in the rim colour
    for x in (5, 7, 8, 10):
        px[(x, 12)] = rim_dark + (255,)
    px[(7, 12)] = rim + (255,)
    px[(8, 12)] = rim + (255,)
    return px


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def main():
    gui = os.path.join(ASSETS, "textures", "gui", "gadget")
    for name, art in ICONS.items():
        png(os.path.join(gui, name + ".png"), 16, 16, icon(art))
    for tier, rim in TIER_RIM.items():
        name = f"{tier}_dislocator_tablet"
        png(os.path.join(ASSETS, "textures", "item", name + ".png"), 16, 16, tablet(rim))
        write_json(os.path.join(ASSETS, "models", "item", name + ".json"),
                   {"parent": "minecraft:item/handheld", "textures": {"layer0": f"{MOD}:item/{name}"}})
        write_json(os.path.join(ASSETS, "items", name + ".json"), {"model": {"type": "minecraft:model", "model": f"{MOD}:item/{name}"}})
    print("wrote", len(ICONS), "icons and", len(TIER_RIM), "tablet textures")


if __name__ == "__main__":
    main()
