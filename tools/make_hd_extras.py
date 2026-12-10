"""HD versions (#78) of the simple DA block textures that no 16x script draws (they were made by hand).

Usage: python -I tools/make_hd_extras.py --scale 2      (run by tools/make_hd_pack.py; no Pillow needed)
Writes into src/hdpack only; the 16x files are never touched. Each texture keeps its 16x look: the colours are read from
DA's own 16x file (never a DE or pack file), the detail is drawn at the higher size.
  gadget_frame, gadget_tier_<tier>   Compact Energy Core item frame / tier plate: fine grain in the 16x palette
  sensor_eye, sensor_eye_on          Draconic Sensor eye: smooth socket ring, graded iris, pupil with a glint
  crystal_far                        far-away crystal: pale grain at the real resolution
  field_crystal_white                plain white (tinted by the renderer)
The bigger hand-drawn ones (pedestal/*, pedestal_halo, rift_vault/*) are in make_hd_handdrawn.py; core_monitor/* in
make_slab_assets.py.
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import hdkit as H  # noqa: E402
import pngio  # noqa: E402

SRC = os.path.join(H.MOD_ASSETS, "textures", "block")
TIERS = ("drake", "wyvern", "draconic", "chaotic")


def palette(name):
    """Distinct colours of a DA 16x texture, darkest first."""
    _, _, px = pngio.read_png(os.path.join(SRC, name + ".png"))
    return sorted(set(px), key=lambda c: c[0] * 0.3 + c[1] * 0.59 + c[2] * 0.11)


def grain(name, s, seed):
    """The texture's own palette as fine grain: each real pixel picks a colour, biased by a soft 16x-scale wave."""
    w, h = pngio.size_of(os.path.join(SRC, name + ".png"))
    pal = palette(name)
    c = H.Canvas(w, h, s)

    def f(u, v, old):
        wave = 0.5 + 0.25 * math.sin(u * 0.9 + v * 0.4) + 0.25 * (H.hash01(seed, int(u), int(v)) - 0.5)
        k = 0.6 * wave + 0.4 * H.hash01(seed, int(u * s), int(v * s))
        return pal[min(len(pal) - 1, int(k * len(pal)))]
    c.fn(f)
    return c


def sensor_eye(on, s):
    bg, ring, dark = (52, 46, 70), (78, 70, 100), (20, 16, 28)
    iris_out, iris_in = ((117, 27, 18), (237, 55, 37)) if on else ((32, 27, 36), (65, 55, 74))
    pupil = (255, 190, 150) if on else (110, 100, 120)
    c = H.Canvas(16, 16, s, bg)
    c.metal(bg, "eye-bg", amp=0.05)
    c.disc(8, 8, 7.9, ring)
    c.ring(8, 8, 7.2, 7.9, H.mix(ring, (255, 255, 255), 0.15))
    c.disc(8, 8, 6.6, dark)

    def iris(u, v, old):
        r = math.hypot(u - 8, v - 8)
        if r > 5.2:
            return None
        t = max(0.0, min(1.0, (5.2 - r) / 3.4))
        streak = 0.08 * math.sin(math.atan2(v - 8, u - 8) * 9)  # fine radial fibres
        return H.shade(H.mix(iris_out, iris_in, t), 1 + streak)
    c.fn(iris, 2, 2, 13, 13)
    c.disc(8, 8, 1.9, pupil)
    c.disc(8, 8, 1.2, H.mix(pupil, (255, 255, 255), 0.3))
    c.disc(7.0, 7.0, 0.55, (255, 255, 255, 220))
    return c


def hd(scale):
    out = H.tex_dir(scale, "block")
    grain("gadget_frame", scale, "frame").save(os.path.join(out, "gadget_frame.png"))
    for t in TIERS:
        grain(f"gadget_tier_{t}", scale, "tier" + t).save(os.path.join(out, f"gadget_tier_{t}.png"))
    sensor_eye(False, scale).save(os.path.join(out, "sensor_eye.png"))
    sensor_eye(True, scale).save(os.path.join(out, "sensor_eye_on.png"))
    grain("crystal_far", scale, "far").save(os.path.join(out, "crystal_far.png"))
    H.Canvas(16, 16, scale, (255, 255, 255)).save(os.path.join(out, "field_crystal_white.png"))


if __name__ == "__main__":
    scale = H.scale_arg()
    if scale < 2:
        raise SystemExit("HD only: pass --scale 2 (the 16x files are hand-made and are never rewritten)")
    hd(scale)
