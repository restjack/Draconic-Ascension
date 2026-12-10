"""Rift Tank art (#11): DA's own 16x16 textures, no Draconic Evolution files used.

Writes textures/block/tank/<tier>_side.png and <tier>_top.png (a metal frame in the tier colour round a clear window;
the fluid column is drawn behind it by TankRenderer) and the two card icons in textures/item/.
Run from the repo root: python tools/make_tank_art.py
HD resource pack (#78): python tools/make_tank_art.py --scale 2 draws the block textures again at 32x into src/hdpack
(finer bevels, round rivets, glass sheen), with no Pillow needed.
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import hdkit as H  # noqa: E402  (also lets PIL imports work without Pillow)
from PIL import Image  # noqa: E402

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


def frame_hd(light, mid, dark, accent, top, s):
    """frame() at scale s: same layout, drawn with real detail (#78)."""
    c = H.Canvas(16, 16, s)
    if top:
        c.metal(tuple(min(255, v + 20) for v in dark), seed="tank-top", amp=0.08)
        c.metal(mid, seed="tank-plate", amp=0.06, box=(5, 5, 10, 10))
        c.bevel(5, 5, 10, 10, H.mix(mid, light, 0.6), H.shade(mid, 0.6))
        for x, y in ((5.6, 5.6), (10.4, 5.6), (5.6, 10.4), (10.4, 10.4)):
            c.bolt(x, y, 0.38, H.mix(mid, light, 0.3))
    else:
        def glass(u, v, old):
            d = min(u - 2, v - 2, 14 - u, 14 - v)  # distance to the frame
            a = 28 + max(0, 18 - d * 9)  # a little frost where the glass meets the frame
            return (210, 225, 240, int(a))
        c.fn(glass, 2, 2, 13, 13)
        for off, a in ((7.5, 120), (8.4, 70), (20.5, 110)):  # the 16x sheen diagonals, as thin streaks
            c.shape(lambda u, v, off=off: abs(u + v - off - 1) < 0.32, (236, 244, 255, a), (2, 2, 14, 14))
    # rim: light top / left, mid bottom / right, brushed, with a highlight line and an inner shadow line
    c.metal(light, seed="tank-rim-l", amp=0.05, box=(1, 1, 14, 1))
    c.metal(light, seed="tank-rim-l2", amp=0.05, box=(1, 2, 1, 14))
    c.metal(mid, seed="tank-rim-m", amp=0.05, box=(2, 14, 14, 14))
    c.metal(mid, seed="tank-rim-m2", amp=0.05, box=(14, 2, 14, 13))
    c.bevel(1, 1, 14, 14, H.mix(light, (255, 255, 255), 0.35), H.shade(mid, 0.7))
    c.bevel(2, 2, 13, 13, H.shade(dark, 0.8), H.shade(light, 1.1))  # the window's own lip
    c.metal(dark, seed="tank-edge", amp=0.08, box=(0, 0, 15, 0))
    c.metal(dark, seed="tank-edge2", amp=0.08, box=(0, 15, 15, 15))
    c.metal(dark, seed="tank-edge3", amp=0.08, box=(0, 1, 0, 14))
    c.metal(dark, seed="tank-edge4", amp=0.08, box=(15, 1, 15, 14))
    c.frame(0, 0, 15, 15, H.shade(dark, 0.7), width=1)
    for x, y in ((1.5, 1.5), (14.5, 1.5), (1.5, 14.5), (14.5, 14.5)):  # rivets
        c.bolt(x, y, 0.85, accent)
    return c


def hd(scale):
    """The block textures at scale (2 = 32x) into the HD pack source (#78)."""
    out = H.tex_dir(scale, "block", "tank")
    for name, (light, mid, dark, accent) in TIERS.items():
        frame_hd(light, mid, dark, accent, False, scale).save(f"{out}/{name}_side.png")
        frame_hd(light, mid, dark, accent, True, scale).save(f"{out}/{name}_top.png")


def main():
    scale = H.scale_arg()
    if scale > 1:
        return hd(scale)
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
