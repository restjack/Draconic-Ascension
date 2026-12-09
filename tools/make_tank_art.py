"""Rift Tank art (#11): DA's own 16x16 textures, no Draconic Evolution files used.

Writes textures/block/tank/<tier>_side.png and <tier>_top.png (a metal frame in the tier colour round a clear window;
the fluid column is drawn behind it by TankRenderer) and the two card icons in textures/item/.
Run from the repo root: python tools/make_tank_art.py
"""
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/draconicascension/textures"
TIERS = {  # frame light, frame mid, frame dark, accent
    "drake": ((176, 184, 196), (120, 128, 142), (64, 70, 82), (90, 160, 220)),
    "wyvern": ((178, 132, 220), (118, 72, 168), (58, 30, 92), (200, 120, 255)),
    "draconic": ((255, 190, 96), (214, 120, 32), (110, 56, 14), (255, 220, 120)),
    "chaotic": ((220, 70, 70), (130, 24, 30), (50, 8, 12), (255, 90, 60)),
}


def frame(light, mid, dark, accent, top):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for x in range(16):
        for y in range(16):
            edge = x in (0, 15) or y in (0, 15)
            rim = x in (1, 14) or y in (1, 14)
            if edge:
                px[x, y] = dark + (255,)
            elif rim:
                px[x, y] = (light if x == 1 or y == 1 else mid) + (255,)
            elif top and 5 <= x <= 10 and 5 <= y <= 10:
                px[x, y] = mid + (255,)  # top plate under the key jewels
            elif top:
                px[x, y] = (dark[0] + 20, dark[1] + 20, dark[2] + 20, 255)
            else:
                # clear window with a faint glass sheen on the diagonal
                px[x, y] = (230, 240, 255, 70) if x + y in (7, 8, 20) else (210, 225, 240, 28)
    for c in ((1, 1), (14, 1), (1, 14), (14, 14)):  # rivets
        px[c] = accent + (255,)
    return img


def card(body, mark, drop):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for x in range(2, 14):
        for y in range(3, 13):
            px[x, y] = (body if 3 <= x <= 12 and 4 <= y <= 11 else tuple(c // 2 for c in body)) + (255,)
    for x in range(4, 8):  # contact strip
        px[x, 5] = (214, 170, 60, 255)
    for (x, y) in drop:
        px[x, y] = mark + (255,)
    return img


def main():
    out = ROOT / "block/tank"
    out.mkdir(parents=True, exist_ok=True)
    for name, (light, mid, dark, accent) in TIERS.items():
        frame(light, mid, dark, accent, False).save(out / f"{name}_side.png")
        frame(light, mid, dark, accent, True).save(out / f"{name}_top.png")
    drop = [(10, 6), (9, 7), (10, 7), (11, 7), (9, 8), (10, 8), (11, 8), (10, 9)]
    funnel = [(8, 7), (9, 7), (10, 7), (11, 7), (12, 7), (9, 8), (10, 8), (11, 8), (10, 9), (10, 10)]
    card((60, 90, 130), (90, 180, 255), funnel).save(ROOT / "item/fluid_filter_card.png")
    card((70, 70, 80), (90, 180, 255), drop).save(ROOT / "item/bucket_card.png")


if __name__ == "__main__":
    main()
