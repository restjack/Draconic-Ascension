"""Chrono Burst Module (#513): its item icon, item model and item definition.

Usage: python -I tools/make_chrono_burst_module.py
Plain Python (tools/pngio.py, no Pillow). DA's own art, drawn here pixel by pixel; no pixels from DE or any other pack.
A small module card for the Shield Gauntlet: a dark frame with gold contacts, and on it the Chrono Crystal's light
blue clock face with its hand, crossed by a bright burst streak.
  textures/item/chrono_burst_module.png, models/item/chrono_burst_module.json, items/chrono_burst_module.json
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import pngio  # noqa: E402

ASSETS = os.path.join(HERE, "..", "src", "main", "resources", "assets", "draconicascension")
MOD = "draconicascension"
NAME = "chrono_burst_module"

ART = """
................
.KKKKKKKKKKKKKK.
.KffffffffffffK.
.KfddddbbddddfK.
.KfddbcccbbddfK.
.KfdbccHcccbdfK.
.KfbcccHccWWbfK.
.KfbcccHcWWcbfK.
.KfbccccWWccbfK.
.KfbcccWWccccfK.
.KfdbcWWcccbdfK.
.KfddbbccbbddfK.
.KfddddbbddddfK.
.KffffffffffffK.
.KgKgKgKgKgKgKK.
................
"""

COLOURS = {
    "K": (16, 12, 24, 255),     # outline
    "f": (58, 44, 86, 255),     # frame, DA purple
    "d": (30, 24, 46, 255),     # card, dark
    "b": (60, 130, 170, 255),   # clock rim
    "c": (120, 210, 240, 255),  # clock face, Chrono light blue
    "H": (24, 40, 70, 255),     # clock hand
    "W": (240, 255, 255, 255),  # burst streak
    "g": (230, 180, 60, 255),   # gold contacts
}


def main():
    rows = [r for r in ART.strip("\n").split("\n")]
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), "16x16"
    px = [COLOURS.get(c) if c != "." else (0, 0, 0, 0) for r in rows for c in r]
    pngio.write_png(os.path.join(ASSETS, "textures", "item", NAME + ".png"), 16, 16, px)
    model = {"parent": "minecraft:item/generated", "textures": {"layer0": MOD + ":item/" + NAME}}
    with open(os.path.join(ASSETS, "models", "item", NAME + ".json"), "w", newline="\n") as f:
        f.write(json.dumps(model, indent=2) + "\n")
    item = {"model": {"type": "minecraft:model", "model": MOD + ":item/" + NAME}}
    with open(os.path.join(ASSETS, "items", NAME + ".json"), "w", newline="\n") as f:
        f.write(json.dumps(item, indent=2) + "\n")


if __name__ == "__main__":
    main()
