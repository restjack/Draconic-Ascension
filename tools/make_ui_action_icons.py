"""Draw the shared ui/power, ui/auto and ui/stack action icons (first made for the Fusion Conductor, #114).

These are the real icons: the shared icon sheet (make_ui_icon_sheet.py, #115) keeps them and never overwrites them.

Usage: python -I tools/make_ui_action_icons.py
Writes into src/main/resources/assets/draconicascension/textures/gui/ui/: ui/power (lightning), ui/auto (play and
loop), ui/stack (an item stack). 16 px button icons, light fill with a dark outline so they read on both themes and on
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
}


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


if __name__ == "__main__":
    main()
