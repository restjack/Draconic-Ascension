"""Draw the shared ui/power, ui/auto and ui/stack action icons (first made for the Fusion Conductor, #114), and the
Celestial Manipulator's weather and time icons (#174, in place of Draconic Evolution's).

These are the real icons: the shared icon sheet (make_ui_icon_sheet.py, #115) keeps them and never overwrites them.

Usage: python -I tools/make_ui_action_icons.py
Writes into src/main/resources/assets/draconicascension/textures/gui/ui/: ui/power (lightning), ui/auto (play and
loop), ui/stack (an item stack), ui/fit (corner brackets: zoom to fit) and ui/follow (an eye: the 3D view follows the
pointed row); ui/weather_clear, _rain, _storm, ui/time_sunrise, _noon, _sunset, _moonrise,
_midnight, _moonset and ui/skip_days (drawn from circles and lines by sky_maps(), then outlined). 16 px button icons, light fill with a dark outline so they read on both themes and on
the green "on" fill. Names: STYLE-GUIDE section 2. Plain Python (no PIL), same PNG writer as make_ui_slot_icons.py.
"""
import os
import struct
import zlib

OUT = os.path.join("src", "main", "resources", "assets", "draconicascension", "textures", "gui", "ui")
PAL = {
    "o": (0x20, 0x20, 0x20, 0xFF),
    "Y": (0xFF, 0xD8, 0x40, 0xFF),
    "W": (0xE8, 0xE8, 0xE8, 0xFF),
    "w": (0xA8, 0xA8, 0xA8, 0xFF),
    # sky icons (#174)
    "O": (0xFF, 0x96, 0x30, 0xFF),  # evening sun
    "G": (0xD0, 0xD4, 0xDC, 0xFF),  # rain cloud
    "D": (0x80, 0x84, 0x94, 0xFF),  # storm cloud
    "B": (0x50, 0x9C, 0xF0, 0xFF),  # rain drops
    "M": (0xF4, 0xF0, 0xC8, 0xFF),  # moon
    "g": (0x6C, 0xB8, 0x48, 0xFF),  # ground line
    "R": (0xD8, 0x48, 0x48, 0xFF),  # calendar band
}

MAPS = {
    "power": """
................
.........ooo....
........oYYo....
.......oYYo.....
......oYYo......
.....oYYo.......
....oYYYoooo....
...oYYYYYYYo....
...ooooYYYo.....
......oYYo......
.....oYYo.......
....oYYo........
....oYo.........
...oYo..........
...oo...........
................""",
    "auto": """
................
.....oooooo.....
....oWWWWWWo....
...oWooooooWo...
..oWo......oWo..
..oWo.oo...oWo..
.oWo..oWo...oWo.
.oWo..oWWo..oWo.
.oWo..oWWo..oWo.
.oWo..oWo...oWo.
..oWo.oo...oWo..
..oWo......ooo..
...oWoooo.oWWWo.
....oWWWWo.oWo..
.....ooooo..o...
................""",
    "stack": """
................
................
......oooooooo..
......oWWWWWWo..
....oooooooooo..
....oWWWWWWo.o..
..oooooooooo.o..
..oWWWWWWWWo.o..
..oWwwwwwwWo.o..
..oWwwwwwwWo.o..
..oWwwwwwwWooo..
..oWwwwwwwWo....
..oWwwwwwwWo....
..oWWWWWWWWo....
..oooooooooo....
................""",
    "fit": """
................
.ooooo....ooooo.
.oWWWo....oWWWo.
.oWooo....oooWo.
.oWo........oWo.
.ooo..oooo..ooo.
......oWWo......
......oWWo......
......oWWo......
......oWWo......
.ooo..oooo..ooo.
.oWo........oWo.
.oWooo....oooWo.
.oWWWo....oWWWo.
.ooooo....ooooo.
................""",
    "follow": """
................
................
................
.....oooooo.....
...ooWWWWWWoo...
..oWWWWooWWWWo..
.oWWWWoYYoWWWWo.
oWWWWoYooYoWWWWo
oWWWWoYooYoWWWWo
.oWWWWoYYoWWWWo.
..oWWWWooWWWWo..
...ooWWWWWWoo...
.....oooooo.....
................
................
................""",
}


def sky_maps():
    """The ten Celestial Manipulator icons (#174): shapes filled in colour, then a dark outline around every fill."""
    import math

    def grid():
        return [["."] * 16 for _ in range(16)]

    def put(g, x, y, c):
        if 0 <= x < 16 and 0 <= y < 16:
            g[y][x] = c

    def disc(g, cx, cy, r, c, keep=lambda x, y: True):
        for y in range(16):
            for x in range(16):
                if (x + 0.5 - cx) ** 2 + (y + 0.5 - cy) ** 2 <= r * r and keep(x, y):
                    g[y][x] = c

    def crescent(g, cx, cy, r, c, keep=lambda x, y: True, cut=(0.6, -0.35, 0.8)):
        # a disc with a smaller disc cut out up and to the right
        kx, ky, kr = cx + r * cut[0], cy + r * cut[1], r * cut[2]
        disc(g, cx, cy, r, c, lambda x, y: keep(x, y) and (x + 0.5 - kx) ** 2 + (y + 0.5 - ky) ** 2 > kr * kr)

    def rays(g, cx, cy, dist, c):
        for k in range(8):
            a = k * math.pi / 4
            put(g, int(math.floor(cx + dist * math.cos(a))), int(math.floor(cy + dist * math.sin(a))), c)

    def ground(g, y=13):
        for x in range(1, 15):
            g[y][x] = "g"

    def arrow(g, up, x=7, top=1, bottom=6):
        # white arrow: a solid three-row head and a two px wide shaft
        head = range(top, top + 3) if up else range(bottom, bottom - 3, -1)
        for i, y in enumerate(head):
            for dx in range(-i, 2 + i):
                put(g, x + dx, y, "W")
        for y in range(top, bottom + 1):
            put(g, x, y, "W")
            put(g, x + 1, y, "W")

    def cloud(g, c):
        for cx, cy, r in ((4.8, 7.6, 2.6), (8.6, 5.8, 3.4), (11.6, 7.8, 2.5)):
            disc(g, cx, cy, r, c)
        for y in range(7, 10):
            for x in range(3, 13):
                g[y][x] = c

    def outline(g):
        out = [row[:] for row in g]
        for y in range(16):
            for x in range(16):
                if g[y][x] != ".":
                    continue
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < 16 and 0 <= ny < 16 and g[ny][nx] not in ".o":
                        out[y][x] = "o"
                        break
        return out

    above = lambda x, y: y < 12
    maps = {}

    g = grid()
    disc(g, 8, 8, 3.3, "Y")
    rays(g, 8, 8, 6.2, "Y")
    maps["weather_clear"] = g

    g = grid()
    cloud(g, "G")
    for x, y in ((4, 12), (8, 12), (12, 12)):
        put(g, x, y, "B")
        put(g, x - 1, y + 1, "B")
    maps["weather_rain"] = g

    g = grid()
    cloud(g, "D")
    for x, y in ((9, 10), (8, 11), (7, 12), (8, 12), (9, 12), (8, 13), (7, 14)):
        put(g, x, y, "Y")
    maps["weather_storm"] = g

    for name, up, colour in (("time_sunrise", True, "Y"), ("time_sunset", False, "O")):
        g = grid()
        ground(g)
        disc(g, 8, 13, 4.6, colour, above)
        arrow(g, up, top=0, bottom=4)
        maps[name] = g

    g = grid()
    ground(g)
    disc(g, 8, 6.5, 2.8, "Y")
    rays(g, 8, 6.5, 5.3, "Y")
    maps["time_noon"] = g

    for name, up in (("time_moonrise", True), ("time_moonset", False)):
        g = grid()
        ground(g)
        crescent(g, 6, 9.5, 4.2, "M", above)
        arrow(g, up, x=11, top=1, bottom=6)
        maps[name] = g

    g = grid()
    ground(g)
    crescent(g, 7, 6.5, 4.2, "M")
    for x, y in ((13, 2), (13, 6)):
        put(g, x, y, "W")
    maps["time_midnight"] = g

    # skip days: a calendar page with "24" on it
    g = grid()
    for y in range(3, 14):
        for x in range(2, 14):
            g[y][x] = "R" if y < 6 else "W"
    g = outline(g)
    for x in (5, 10):
        for y in (1, 2, 3):
            g[y][x] = "o"
    digits = {"2": ["ooo", "..o", "ooo", "o..", "ooo"], "4": ["o.o", "o.o", "ooo", "..o", "..o"]}
    for i, d in enumerate("24"):
        for dy, row in enumerate(digits[d]):
            for dx, ch in enumerate(row):
                if ch == "o":
                    g[7 + dy][4 + i * 4 + dx] = "o"
    maps["skip_days"] = g

    return {k: ["".join(r) for r in (v if k == "skip_days" else outline(v))] for k, v in maps.items()}


def png(path, rows):
    h, w = len(rows), len(rows[0])
    raw = b"".join(b"\x00" + b"".join(bytes(PAL.get(c, (0, 0, 0, 0))) for c in row) for row in rows)

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n")
        f.write(chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)))
        f.write(chunk(b"IDAT", zlib.compress(raw, 9)))
        f.write(chunk(b"IEND", b""))


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, text in MAPS.items():
        rows = text.strip("\n").split("\n")
        assert len(rows) == 16 and all(len(r) == 16 for r in rows), name
        png(os.path.join(OUT, name + ".png"), rows)
        print("wrote", name)
    for name, rows in sky_maps().items():
        assert len(rows) == 16 and all(len(r) == 16 for r in rows), name
        png(os.path.join(OUT, name + ".png"), rows)
        print("wrote", name)


if __name__ == "__main__":
    main()
