"""Weave Logic Card art (#670): DA's own Weave redstone card (weave_redstone_card.png, from make_weave_art.py) with a
small gate drawn on it: two input wires that meet in a gate body, and one output wire to a cyan gem.

Usage: python -I tools/make_weave_logic_card.py

Plain Python through tools/pngio.py, no Pillow. Writes the texture, the item model and the item definition.
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import pngio  # noqa: E402

ASSETS = os.path.join(HERE, "..", "src", "main", "resources", "assets", "draconicascension")
ITEM_TEX = os.path.join(ASSETS, "textures", "item")
STEEL = (120, 122, 134, 255)
WIRE = (200, 170, 60, 255)
BODY = (230, 230, 236, 255)
CYAN, CYAN_DARK = (70, 210, 230, 255), (20, 110, 130, 255)
OLD_GEM = [(9, 5), (10, 5), (11, 5), (9, 6), (10, 6), (11, 6), (10, 7), (10, 8)]


def main():
    w, h, px = pngio.read_png(os.path.join(ITEM_TEX, "weave_redstone_card.png"))
    out = list(px)
    for (x, y) in OLD_GEM + [(x, 11) for x in range(4, 8)]:
        out[y * w + x] = STEEL  # the red gem and the gold contacts off
    for x in (3, 4):  # inputs A and B
        out[6 * w + x] = WIRE
        out[9 * w + x] = WIRE
    for y in range(5, 11):  # the gate body
        out[y * w + 5] = BODY
    for y in (6, 7, 8, 9):
        out[y * w + 6] = BODY
    for y in (7, 8):
        out[y * w + 7] = BODY
    out[7 * w + 8] = WIRE  # the output wire
    out[8 * w + 8] = WIRE
    for (x, y) in [(10, 6), (9, 7), (10, 7), (11, 7), (10, 8)]:
        out[y * w + x] = CYAN
    out[9 * w + 10] = CYAN_DARK
    pngio.write_png(os.path.join(ITEM_TEX, "weave_logic_card.png"), w, h, out)
    write("models/item/weave_logic_card.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "draconicascension:item/weave_logic_card"}})
    write("items/weave_logic_card.json", {"model": {"type": "minecraft:model", "model": "draconicascension:item/weave_logic_card"}})


def write(rel, data):
    path = os.path.join(ASSETS, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


if __name__ == "__main__":
    main()
