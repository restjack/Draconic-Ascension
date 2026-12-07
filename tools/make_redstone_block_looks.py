"""Redstone Crystal (#80): five ideas for the two-way block's look.

    python tools/make_redstone_block_looks.py   -> docs/mockups/redstone-crystal/looks5.png

Mockup only (flat-shaded renders, Arial text); nothing here goes into the jar. Every look shows the same state:
Red, Lime, Light Blue and Yellow on, the rest off.
"""
import math
import os
import sys

from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from make_crystal_shapes import build, ring, OPTIONS  # noqa: E402
from make_redstone_crystal_mockup import (DYES, DYE, TIER, BASE, BASE_TOP, BASE_DARK, CRYSTAL, BG,  # noqa: E402
                                          font, box, mesh, draw3d, base_slab)

OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "docs/mockups/redstone-crystal/looks5.png")
ON = {"Red", "Lime", "Light Blue", "Yellow"}
GEM = OPTIONS["A"][2]


def lit(name):
    col = DYE[name]
    return col + (1,) if name in ON else tuple(int(v * .35) for v in col)


def cube(x, y, z, r, c):
    return box(x - r, y - r, z - r, x + r, y + r, z + r, dict(top=c, bottom=c, n=c, s=c, e=c, w=c))


def plain(c):
    return dict(top=c, bottom=c, n=c, s=c, e=c, w=c)


def look_ring():
    """1 Channel ring: floating gem, 16 gems round the base top (look B)."""
    polys = base_slab() + mesh(GEM, CRYSTAL + (1,), scale=.55, dy=.38)
    for i, (name, _) in enumerate(DYES):
        a = 2 * math.pi * i / 16
        polys += cube(.38 * math.cos(a), -.13, .38 * math.sin(a), .045, lit(name))
    return polys


def look_cluster():
    """2 Shard cluster: red core gem, a small shard per live channel leaning out from it."""
    polys = base_slab() + mesh(GEM, CRYSTAL + (1,), scale=.5, dy=.12)
    for k, name in enumerate(("Red", "Lime", "Light Blue", "Yellow", "Blue", "Orange")):
        a = 2 * math.pi * k / 6 + .3
        x, z = .3 * math.cos(a), .3 * math.sin(a)
        shard = lambda: build([ring(6, .07, 0), ring(6, .07, .14)], .3, -.02)
        polys += [([(px + x, py - .18, pz + z) for px, py, pz in pts], c) for pts, c in mesh(shard, lit(name), twist=a)]
    return polys


def look_cage():
    """3 Caged gem: gem held between base and a cap on four pillars; each pillar shows four channels."""
    polys = box(-.5, -.5, -.5, .5, -.36, .5, dict(top=BASE_TOP, bottom=BASE_DARK, n=BASE, s=BASE, e=BASE, w=BASE))
    polys += box(-.5, .42, -.5, .5, .5, .5, dict(top=BASE_TOP, bottom=BASE_DARK, n=BASE, s=BASE, e=BASE, w=BASE))
    polys += box(-.5, .38, -.5, .5, .42, .5, plain(TIER))
    polys += mesh(GEM, CRYSTAL + (1,), scale=.42, dy=0)
    names = [n for n, _ in DYES]
    for p, (x, z) in enumerate(((-.42, -.42), (.42, -.42), (.42, .42), (-.42, .42))):
        polys += box(x - .06, -.36, z - .06, x + .06, .38, z + .06, plain(BASE_DARK))
        for k in range(4):
            y = -.26 + k * .16
            c = lit(names[p * 4 + k])
            polys += box(x - .065, y, z - .065, x + .065, y + .1, z + .065, plain(c))
    return polys


def look_obelisk():
    """4 Obelisk: tall six-sided pillar, 16 thin bands up the side, gem tip on top."""
    polys = box(-.45, -.5, -.45, .45, -.38, .45, dict(top=BASE_TOP, bottom=BASE_DARK, n=BASE, s=BASE, e=BASE, w=BASE))
    polys += box(-.47, -.42, -.47, .47, -.39, .47, plain(TIER))
    for i, (name, _) in enumerate(DYES):
        y = -.38 + i * .0425
        polys += mesh(lambda yy=y: build([ring(6, .2, yy), ring(6, .2, yy + .0425)], yy + .0425, yy), lit(name))
    polys += mesh(lambda: build([ring(6, .18, .3), ring(6, .18, .4)], .78, .3), CRYSTAL + (1,))
    return polys


def look_orbit():
    """5 Orbit rings: gem in the middle, a ring of beads per live channel circling at a tilt."""
    polys = base_slab() + mesh(GEM, CRYSTAL + (1,), scale=.45, dy=.2)
    for k, name in enumerate(("Red", "Lime", "Light Blue", "Yellow")):
        tilt, spin = 1.1, k * math.pi / 4
        for j in range(12):
            a = 2 * math.pi * j / 12 + k * .4
            x, y, z = .42 * math.cos(a), 0, .42 * math.sin(a)
            y, z = z * math.sin(tilt), z * math.cos(tilt)
            x, z = x * math.cos(spin) - z * math.sin(spin), x * math.sin(spin) + z * math.cos(spin)
            polys += cube(x, y + .2, z, .03, lit(name))
    return polys


LOOKS = [
    (look_ring, "1  Channel ring", ["Gem floats over the base,", "16 small gems round the top.", "Lit gem = channel on.",
                                    "Shows all 16 at a glance."]),
    (look_cluster, "2  Shard cluster", ["Red core gem, one small shard", "per channel in use.",
                                        "Grows as you add channels.", "Reads well from far."]),
    (look_cage, "3  Caged gem", ["Gem held between base and", "cap on four pillars; each", "pillar shows four channels.",
                                 "Full block, heavy look."]),
    (look_obelisk, "4  Obelisk", ["Tall pillar, 16 thin bands", "up the side, gem tip on top.", "Lit band = channel on.",
                                  "Slim; fits in 1 block."]),
    (look_orbit, "5  Orbit rings", ["Gem in the middle, a bead", "ring per live channel, slowly", "turning at a tilt.",
                                    "Busiest; animated."]),
]


def main():
    pw, ph = 340, 470
    img = Image.new("RGBA", (pw * 5 + 40, ph + 80), BG + (255,))
    d = ImageDraw.Draw(img)
    d.text((20, 14), "Redstone Crystal (#80): five looks for the one two-way block", font=font(24, True), fill=(255, 210, 120))
    d.text((20, 46), "Same state in each: Red, Lime, Light Blue, Yellow on; the rest off. Our own shapes, no DE art.",
           font=font(15), fill=(185, 185, 195))
    for i, (fn, title, notes) in enumerate(LOOKS):
        x0 = 20 + i * pw
        d.rounded_rectangle((x0, 80, x0 + pw - 12, 80 + ph - 10), 10, fill=(32, 30, 40), outline=(60, 56, 72))
        pitch = -.3 if fn is look_cage else -.5
        img.alpha_composite(draw3d(fn(), (300, 300), pitch=pitch, glow=(0, .25, .45)), (x0 + 14, 110))
        d.text((x0 + 16, 420), title, font=font(20, True), fill=(240, 240, 240))
        for k, t in enumerate(notes):
            d.text((x0 + 16, 450 + k * 20), t, font=font(14), fill=(190, 190, 200))
    img.convert("RGB").save(OUT)
    print(OUT)


if __name__ == "__main__":
    main()
