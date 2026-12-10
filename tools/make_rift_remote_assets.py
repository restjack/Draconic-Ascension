"""Vault Tablet and Vault Terminal (job 19, part 2): item textures, the terminal's block textures and models.

Usage: python -I tools/make_rift_remote_assets.py
Reuses tools/make_tablet_icons.py's slab and PNG writer (our own pixels, no Draconic Evolution art). Writes under
src/main/resources/assets/draconicascension/:
  textures/item/<tier>_rift_tablet.png       the tablet slab, a teal rift screen with a vault grid, three inlay dots
  textures/block/rift_terminal_front.png      the terminal's screen: a list of channel rows with colour dots
  textures/block/rift_terminal_side.png       its metal frame
  models/item/<tier>_rift_tablet.json, items/<tier>_rift_tablet.json, blockstates/rift_terminal.json,
  models/block/rift_terminal.json, items/rift_terminal.json
"""
import importlib.util
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import hdkit as H  # noqa: E402  HD resource pack (#78): --scale 2 draws the terminal's block textures at 32x

HERE = os.path.dirname(os.path.abspath(__file__))
_spec = importlib.util.spec_from_file_location("tablet_icons", os.path.join(HERE, "make_tablet_icons.py"))
T = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(T)

ASSETS, MOD = T.ASSETS, T.MOD
INLAYS = [(0xE0, 0x40, 0x40), (0x60, 0xC0, 0x40), (0x40, 0x80, 0xE0)]


def rift_tablet(rim):
    px = T.tablet(rim)
    # the screen turns teal (the rift vault's colour) with a 3x2 grid of slots
    for y in range(2, 11):
        for x in range(4, 12):
            r, g, b, a = px[(x, y)]
            px[(x, y)] = (r // 3, min(255, b), min(255, (b + g) // 2), a)
    for gy in (4, 7):
        for gx in (5, 7, 9):
            px[(gx, gy)] = (0x9A, 0xF4, 0xF0, 255)
            px[(gx + 1, gy)] = (0x5A, 0xC0, 0xC8, 255)
    # three inlay dots on the button row, like a vault's front
    for i, x in enumerate((5, 8, 10)):
        px[(x, 12)] = INLAYS[i] + (255,)
    return px


def terminal_front():
    px = {}
    frame, dark = (0x3A, 0x36, 0x44), (0x10, 0x0E, 0x18)
    for y in range(16):
        for x in range(16):
            edge = x in (0, 15) or y in (0, 15)
            px[(x, y)] = (frame if edge else dark) + (255,)
    # rim highlight
    for x in range(1, 15):
        px[(x, 1)] = (0x5A, 0x54, 0x68, 255)
    # four rows: colour dots, a name bar, a fill bar
    for row in range(4):
        y = 3 + row * 3
        for i in range(3):
            px[(2 + i, y)] = INLAYS[(row + i) % 3] + (255,)
        for x in range(6, 11 + (row % 2) * 2):
            px[(x, y)] = (0x9A, 0xF4, 0xF0, 255)
        for x in range(6, 14):
            px[(x, y + 1)] = ((0x4F, 0xC0, 0xB8) if x < 8 + row * 2 else (0x22, 0x30, 0x34)) + (255,)
    return px


def terminal_side():
    px = {}
    for y in range(16):
        for x in range(16):
            v = 0x3A + (6 if (x + y) % 7 == 0 else 0)
            px[(x, y)] = (v, v - 4, v + 10, 255)
    return px


def terminal_front_hd(s):
    """terminal_front() at scale s (#78): a glassy screen with row text, round status lights and fill bars."""
    c = H.Canvas(16, 16, s)
    frame, dark = (0x3A, 0x36, 0x44), (0x10, 0x0E, 0x18)
    c.metal(frame, "term-frame", amp=0.06)
    c.fn(lambda u, v, old: H.mix(dark, (0x1C, 0x22, 0x2C), max(0.0, 1 - v / 9) * 0.5), 1, 1, 14, 14)  # screen glow
    c.rect(1, 1, 14, 1, (0x5A, 0x54, 0x68))
    if s > 1:
        c.bevel(0, 0, 15, 15, H.shade(frame, 1.4), H.shade(frame, 0.6))
        c.bevel(1, 2, 14, 14, H.shade(dark, 0.6), H.shade(frame, 0.9))
    for row in range(4):
        y = 3 + row * 3
        for i in range(3):
            c.gem(2.5 + i, y + 0.5, 0.42, INLAYS[(row + i) % 3], glow=False)
        x1 = 10 + (row % 2) * 2
        if s > 1:  # the name as tiny letters (2 px wide, 1 px apart, a gap between words) instead of a solid bar
            X0, X1 = c.span(6, x1)
            Y0, Y1 = c.span(y, y)
            for X in range(X0, X1):
                ch = (X - X0) // 3
                if (X - X0) % 3 == 2 or H.hash01("word", row, ch) < 0.18:
                    continue
                for Y in range(Y0, Y1):
                    if Y == Y0 and H.hash01("glyph", row, ch, X) < 0.35:
                        continue  # some letters are short: reads as text, not a bar
                    c.put(X, Y, (0x9A, 0xF4, 0xF0))
        else:
            c.rect(6, y, x1, y, (0x9A, 0xF4, 0xF0))
        c.rect(6, y + 1, 13, y + 1, (0x22, 0x30, 0x34))
        fill = 8 + row * 2
        c.rect(6, y + 1.25, fill - 1, y + 0.75, (0x4F, 0xC0, 0xB8))
        c.rect(6, y + 1.25, fill - 1, y + 0.25 + 0.5 / s, (0x8A, 0xE8, 0xE0))
    return c


def terminal_side_hd(s):
    c = H.Canvas(16, 16, s)
    c.fn(lambda u, v, old: (lambda k: (k, k - 4, k + 10))(0x3A + (6 if int(u + v) % 7 == 0 else 0)
                                                          + int((H.hash01("ts", int(u * s), int(v * s)) - 0.5) * 6)))
    if s > 1:
        c.bevel(0, 0, 15, 15, (0x4E, 0x4A, 0x5C), (0x2A, 0x26, 0x34))
        for x, y in ((1.5, 1.5), (14.5, 1.5), (1.5, 14.5), (14.5, 14.5)):
            c.bolt(x, y, 0.6, (0x5A, 0x54, 0x68))
    return c


def hd(scale):
    """The Vault Terminal's block textures at scale (2 = 32x) into the HD pack source (#78)."""
    terminal_front_hd(scale).save(H.tex_dir(scale, "block", "rift_terminal_front.png"))
    terminal_side_hd(scale).save(H.tex_dir(scale, "block", "rift_terminal_side.png"))


def main():
    scale = H.scale_arg()
    if scale > 1:
        return hd(scale)
    for tier, rim in T.TIER_RIM.items():
        name = f"{tier}_rift_tablet"
        T.png(os.path.join(ASSETS, "textures", "item", name + ".png"), 16, 16, rift_tablet(rim))
        T.write_json(os.path.join(ASSETS, "models", "item", name + ".json"),
                     {"parent": "minecraft:item/handheld", "textures": {"layer0": f"{MOD}:item/{name}"}})
        T.write_json(os.path.join(ASSETS, "items", name + ".json"), {"model": {"type": "minecraft:model", "model": f"{MOD}:item/{name}"}})
    T.png(os.path.join(ASSETS, "textures", "block", "rift_terminal_front.png"), 16, 16, terminal_front())
    T.png(os.path.join(ASSETS, "textures", "block", "rift_terminal_side.png"), 16, 16, terminal_side())
    side, front = f"{MOD}:block/rift_terminal_side", f"{MOD}:block/rift_terminal_front"
    # facing north: the screen looks north, the panel sits against the south side of the block
    faces = {d: {"texture": "#side", "uv": uv} for d, uv in
             {"south": [1, 1, 15, 15], "east": [0, 1, 3, 15], "west": [13, 1, 16, 15], "up": [1, 13, 15, 16], "down": [1, 0, 15, 3]}.items()}
    faces["north"] = {"texture": "#front", "uv": [0, 0, 16, 16]}
    T.write_json(os.path.join(ASSETS, "models", "block", "rift_terminal.json"), {
        "parent": "minecraft:block/block",
        "textures": {"particle": side, "side": side, "front": front},
        "elements": [{"from": [1, 1, 13], "to": [15, 15, 16], "faces": faces}],
        "display": {"gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]}}})
    T.write_json(os.path.join(ASSETS, "blockstates", "rift_terminal.json"), {"variants": {
        f"facing={f}": {"model": f"{MOD}:block/rift_terminal", **({"y": y} if y else {})}
        for f, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
    T.write_json(os.path.join(ASSETS, "items", "rift_terminal.json"), {"model": {"type": "minecraft:model", "model": f"{MOD}:block/rift_terminal"}})
    print("wrote 4 Vault Tablet textures and the Vault Terminal's textures and models")


if __name__ == "__main__":
    main()
