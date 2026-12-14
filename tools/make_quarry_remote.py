"""Quarry Remote (#511 part 5): its item icon, item model and item definition.

Usage: python -I tools/make_quarry_remote.py
Plain Python (tools/pngio.py, no Pillow). DA's own art, drawn here pixel by pixel; no pixels from DE or any other pack.
A small hand-held remote: a dark purple body with a lit green screen (a little bar graph), two buttons, and a short
antenna tipped with an orange quarry crystal, the colour the frame's pylons fill to.
  textures/item/quarry_remote.png, models/item/quarry_remote.json, items/quarry_remote.json
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import pngio  # noqa: E402

ASSETS = os.path.join(HERE, "..", "src", "main", "resources", "assets", "draconicascension")
MOD = "draconicascension"

ART = """
...........oO...
...........Oo...
...........kk...
...........kk...
....KKKKKKKkkK..
...KbbbbbbbbbbK.
...KbssssssssbK.
...KbsGgGGgGsbK.
...KbsGgGGggsbK.
...KbsgggGggsbK.
...KbssssssssbK.
...KbbbbbbbbbbK.
...KbrrbbbbccbK.
...KbrrbbbbccbK.
...KbbbbbbbbbbK.
....KKKKKKKKKK..
"""

COLOURS = {
    "K": (20, 12, 28, 255),     # outline
    "b": (74, 44, 112, 255),    # body, DA purple
    "k": (52, 40, 64, 255),     # antenna
    "s": (18, 40, 30, 255),     # screen frame
    "g": (40, 120, 70, 255),    # screen, dim
    "G": (110, 240, 140, 255),  # screen, lit bars
    "r": (230, 70, 60, 255),    # stop button
    "c": (90, 210, 255, 255),   # info button
    "o": (255, 138, 26, 255),   # crystal, orange
    "O": (255, 214, 140, 255),  # crystal, light
}


def main():
    rows = [r for r in ART.strip("\n").split("\n")]
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), "16x16"
    px = [COLOURS.get(c) if c != "." else (0, 0, 0, 0) for r in rows for c in r]
    pngio.write_png(os.path.join(ASSETS, "textures", "item", "quarry_remote.png"), 16, 16, px)
    model = {"parent": "minecraft:item/handheld", "textures": {"layer0": MOD + ":item/quarry_remote"}}
    with open(os.path.join(ASSETS, "models", "item", "quarry_remote.json"), "w", newline="\n") as f:
        f.write(json.dumps(model, indent=2) + "\n")
    item = {"model": {"type": "minecraft:model", "model": MOD + ":item/quarry_remote"}}
    with open(os.path.join(ASSETS, "items", "quarry_remote.json"), "w", newline="\n") as f:
        f.write(json.dumps(item, indent=2) + "\n")


if __name__ == "__main__":
    main()
