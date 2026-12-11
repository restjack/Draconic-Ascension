"""Weave Design Card art (#318): DA's own Weave item card (weave_item_card.png, from make_weave_art.py) recoloured.

Usage: python -I tools/make_weave_design_card.py

- weave_design_card_blank: the steel card with its contacts, the gem taken off (a blank card).
- weave_design_card: the same card with a violet gem and three thin grid lines (a written design).
Plain Python through tools/pngio.py, no Pillow. Writes the two textures, the item models and the item definition
(the written look when the card has the draconicascension:weave_design component).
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
GRID = (150, 152, 166, 255)
VIOLET, VIOLET_DARK = (176, 96, 230, 255), (96, 40, 140, 255)
GEM = [(10, 5), (9, 6), (10, 6), (11, 6), (10, 7), (9, 5), (11, 5)]


def main():
    w, h, px = pngio.read_png(os.path.join(ITEM_TEX, "weave_item_card.png"))
    blank = list(px)
    for (x, y) in GEM + [(10, 8)]:
        blank[y * w + x] = STEEL  # the gem off: plain steel
    written = list(blank)
    for y in (5, 7, 9):  # grid lines of a drawn design
        for x in range(4, 8):
            written[y * w + x] = GRID
    for (x, y) in GEM:
        written[y * w + x] = VIOLET
    written[8 * w + 10] = VIOLET_DARK
    pngio.write_png(os.path.join(ITEM_TEX, "weave_design_card_blank.png"), w, h, blank)
    pngio.write_png(os.path.join(ITEM_TEX, "weave_design_card.png"), w, h, written)
    for name in ("weave_design_card", "weave_design_card_blank"):
        write(f"models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"draconicascension:item/{name}"}})
    write("items/weave_design_card.json", {"model": {
        "type": "minecraft:condition", "property": "minecraft:has_component", "component": "draconicascension:weave_design",
        "on_true": {"type": "minecraft:model", "model": "draconicascension:item/weave_design_card"},
        "on_false": {"type": "minecraft:model", "model": "draconicascension:item/weave_design_card_blank"}}})


def write(rel, data):
    path = os.path.join(ASSETS, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


if __name__ == "__main__":
    main()
