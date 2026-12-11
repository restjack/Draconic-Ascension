"""Soul Spawner upgrade card icons (#313): DA's own art, made from DA's Push / Pull vault card (no Draconic files).

Reads textures/item/push_pull_card.png, recolours its top band to each card's colour, wipes the symbol to the card
face and draws the card's own symbol in the band's dark shade. Plain Python (tools/pngio.py), no Pillow.
Run from the repo root: python tools/make_spawner_cards.py
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import pngio  # noqa: E402

ITEMS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/draconicascension/textures/item"
BASE = ITEMS / "push_pull_card.png"

# The base card's band (light, mid) and symbol colours: replaced per card.
BAND_LIGHT, BAND_MID, SYMBOL = (72, 206, 103), (60, 170, 86), (50, 143, 72)
# The symbol area: rows 5..11, columns 3..12 (the card face between the band and the contacts).
SX, SY, SW, SH = 3, 5, 10, 7

CARDS = {  # id: (band colour, symbol rows, "#" = symbol pixel)
    "speed": ((250, 200, 60), [
        ".#...#....",
        "..#...#...",
        "...#...#..",
        "....#...#.",
        "...#...#..",
        "..#...#...",
        ".#...#....",
    ]),
    "count": ((232, 88, 88), [
        "....##....",
        "....##....",
        ".########.",
        ".########.",
        "....##....",
        "....##....",
        "..........",
    ]),
    "range": ((70, 208, 190), [
        "##......##",
        "#........#",
        "...####...",
        "...#..#...",
        "...####...",
        "#........#",
        "##......##",
    ]),
    "no_player": ((196, 120, 232), [
        "#...##....",
        ".#..##....",
        "..#####...",
        "...###....",
        "...##.#...",
        "...#.#.#..",
        "...#..#.#.",
    ]),
    "light": ((250, 240, 170), [
        "....#.....",
        ".#.###.#..",
        "..#####...",
        ".#######..",
        "..#####...",
        ".#.###.#..",
        "....#.....",
    ]),
}


def shade(c, f):
    return tuple(max(0, min(255, round(v * f))) for v in c[:3]) + (255,)


def card(px, colour, rows):
    out = list(px)
    light, mid = shade(colour, 1.0), shade(colour, 0.82)
    dark = shade(colour, 0.6) if sum(colour) < 600 else shade(colour, 0.45)  # a pale band needs a darker symbol
    for i, c in enumerate(out):
        rgb = c[:3]
        if rgb == BAND_LIGHT:
            out[i] = light
        elif rgb == BAND_MID:
            out[i] = mid
    for y in range(SY, SY + SH):
        face = out[y * 16 + SX] if out[y * 16 + SX][:3] != SYMBOL else out[y * 16 + SX + SW - 1]
        for x in range(SX, SX + SW):
            if out[y * 16 + x][:3] == SYMBOL:
                out[y * 16 + x] = face
            if rows[y - SY][x - SX] == "#":
                out[y * 16 + x] = dark
    return out


def main():
    w, h, px = pngio.read_png(str(BASE))
    assert (w, h) == (16, 16), (w, h)
    for name, (colour, rows) in CARDS.items():
        assert len(rows) == SH and all(len(r) == SW for r in rows), name
        path = ITEMS / f"spawner_{name}_card.png"
        pngio.write_png(str(path), 16, 16, card(px, colour, rows))
        print("wrote", path.name)


if __name__ == "__main__":
    main()
