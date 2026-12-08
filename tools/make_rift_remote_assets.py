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


def main():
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
