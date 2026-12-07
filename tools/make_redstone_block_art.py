"""Redstone Crystal (#80): five looks for the two-way block, drawn the way the #70 machine art was.

    python -I tools/make_redstone_block_art.py   -> docs/mockups/redstone-crystal/art/look-<n>.png + overview.png

Every look is a Minecraft block model (elements, 16x textures) on DA's crystal tier slab, rendered with the machine-art
renderer (tools/make_machine_art.py). Sheets: one row per tier (idle, signals on, back view, textures).
Channel lights: a tier only has so many colours (Drake 4, Wyvern 8, Draconic and Chaotic 16); slots it lacks are blank
steel. "Signals on" lights Red, Lime, Light Blue and Yellow. Mockup only; nothing here goes into the jar.
"""
import os
import sys

from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from make_machine_art import (TIERS, ACCENT, STRIPE, C, E, rect, hline, vline, a_metal, a_rim, el, box, slab,  # noqa: E402
                              a_slab_tex, render, font, tex_strip)

OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "docs", "mockups", "redstone-crystal", "art")

# Slot order: the four colours the example uses first, then the rest of the dyes.
SLOTS = [("Red", (220, 40, 35)), ("Lime", (128, 199, 31)), ("Light Blue", (58, 179, 218)), ("Yellow", (254, 216, 61)),
         ("Orange", (249, 128, 29)), ("Magenta", (199, 78, 189)), ("Cyan", (22, 156, 156)), ("Purple", (137, 50, 184)),
         ("Blue", (60, 68, 170)), ("Pink", (243, 139, 170)), ("Green", (94, 124, 22)), ("Brown", (131, 84, 50)),
         ("White", (240, 240, 240)), ("Light Gray", (157, 157, 151)), ("Gray", (90, 98, 102)), ("Black", (40, 40, 46))]
COLOURS = {"drake": 4, "wyvern": 8, "draconic": 16, "chaotic": 16}
LIVE = {"Red", "Lime", "Light Blue", "Yellow"}
GEM = (220, 40, 35)


def slot_px(t, i, on):
    """Pixel colour for channel slot i: lit (emissive), dim, or None when the tier has no such colour."""
    if i >= COLOURS[t]:
        return None
    name, col = SLOTS[i]
    return E(col) if on and name in LIVE else C(col, 0.32)


# ---------- textures ----------
def gem(on):
    """Faceted redstone gem: diagonal facet lines, light top-left edge. Emissive while any channel is on."""
    im = Image.new("RGBA", (16, 16))
    f = E if on else (lambda c, k=1.0: C(c, k * 0.5))
    for y in range(16):
        for x in range(16):
            k = 1.0 + 0.18 * (((x + y) // 4) % 2) - 0.12 * (((x - y) // 5) % 2)
            im.putpixel((x, y), f(GEM, k))
    rect(im, 3, 2, 4, 13, f((255, 120, 110)))
    vline(im, 11, 4, 12, f((170, 20, 20)))
    hline(im, 0, 15, 0, f((255, 170, 160)))
    vline(im, 0, 0, 15, f((255, 170, 160)))
    hline(im, 0, 15, 15, f((120, 10, 10)))
    vline(im, 15, 0, 15, f((120, 10, 10)))
    return im


def steel(t, pips=True):
    im = a_metal()
    a_rim(im)
    if pips:
        for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
            im.putpixel((x, y), C(STRIPE[t]))
    return im


def pip(t, i, on):
    """A channel jewel's texture: the colour with a dark rim; blank steel when the tier lacks that colour."""
    c = slot_px(t, i, on)
    if c is None:
        return steel(t, pips=False)
    im = Image.new("RGBA", (16, 16), c)
    lit = c[3] == 254
    edge = E(c, 1.25) if lit else C(c, 1.3)
    hline(im, 0, 15, 0, edge)
    vline(im, 0, 0, 15, edge)
    hline(im, 0, 15, 15, C(c, 0.55))
    vline(im, 15, 0, 15, C(c, 0.55))
    return im


def banded(t, slots, on, rows=(3, 5, 7, 9)):
    """Steel post with one channel band per row (full width, so any UV region of it shows them)."""
    im = a_metal()
    for r, i in zip(rows, slots):
        c = slot_px(t, i, on)
        hline(im, 0, 15, r, c if c else C((0x26, 0x26, 0x2E)))
    return im


def windowed(t, slots, on):
    """Obelisk side: four 3x3 windows in u 4..12, rows 2..11 (where every face's auto UV lands)."""
    im = a_metal()
    rect(im, 4, 2, 11, 10, C((0x26, 0x26, 0x2E)))
    for (x, y), i in zip(((5, 3), (8, 3), (5, 7), (8, 7)), slots):
        c = slot_px(t, i, on) or C((0x6C, 0x6C, 0x78))
        rect(im, x, y, x + 2, y + 2, c)
    hline(im, 0, 15, 13, C(STRIPE[t]))
    return im


# ---------- models ----------
def tex_base(t, on):
    return dict(a_slab_tex(t), gem=gem(on), steel=steel(t))


def gem_column(x0, y0, x1, y1, tip=True):
    els = [box([x0, y0, x0], [x1, y1, x1], "gem")]
    if tip:
        els.append(box([x0 + 1, y1, x0 + 1], [x1 - 1, y1 + 1, x1 - 1], "gem"))
    return els


def look_ring(t, on):
    """1 Channel ring: 16 jewels round the slab top (the 5x5 grid's edge), gem floating over a steel emitter."""
    tx = tex_base(t, on)
    els = [slab(), box([5, 5, 5], [11, 6, 11], "steel")]
    edge = [(i, 0) for i in range(5)] + [(4, j) for j in range(1, 5)] + [(i, 4) for i in range(3, -1, -1)] + [(0, j) for j in range(3, 0, -1)]
    for n, (i, j) in enumerate(edge):
        tx[f"p{n}"] = pip(t, n, on)
        x, z = 1 + i * 2.9, 1 + j * 2.9
        els.append(box([x, 5, z], [x + 2, 6, z + 2], f"p{n}"))
    els += gem_column(6, 8, 10, 14)
    return els, tx, ["gem", "steel", "p0", "p1", "p4", "wside"]


def look_cluster(t, on):
    """2 Shard cluster: core gem, one small shard per channel in use (here four), leaning out of the slab corners."""
    tx = tex_base(t, on)
    els = [slab()] + gem_column(6, 5, 10, 13)
    for n, (x, z, h) in enumerate(((2, 2, 6), (12, 2, 4), (12, 12, 7), (2, 12, 5))):
        tx[f"p{n}"] = pip(t, n, on)
        els += [box([x, 5, z], [x + 2, 5 + h, z + 2], f"p{n}"), box([x + 0.5, 5 + h, z + 0.5], [x + 1.5, 6 + h, z + 1.5], f"p{n}")]
    return els, tx, ["gem", "p0", "p1", "p2", "p3", "wside"]


def look_cage(t, on):
    """3 Caged gem: four steel posts with four channel bands each, a top ring, the gem held in the middle."""
    tx = tex_base(t, on)
    els = [slab()]
    for p, (x, z) in enumerate(((1, 1), (13, 1), (13, 13), (1, 13))):
        tx[f"post{p}"] = banded(t, range(p * 4, p * 4 + 4), on)
        els.append(box([x, 5, z], [x + 2, 14, z + 2], f"post{p}"))
    els += [box([1, 14, 1], [15, 16, 3], "steel"), box([1, 14, 13], [15, 16, 15], "steel"),
            box([1, 14, 3], [3, 16, 13], "steel"), box([13, 14, 3], [15, 16, 13], "steel"),
            box([7, 5, 7], [9, 7, 9], "steel")]
    els += gem_column(6, 7, 10, 12, tip=False)
    return els, tx, ["gem", "steel", "post0", "post1", "post2", "post3"]


def look_obelisk(t, on):
    """4 Obelisk: steel pillar, four channel windows on each side (16 in all), gem cap."""
    tx = tex_base(t, on)
    faces = {}
    for k, f in enumerate(("north", "west", "south", "east")):
        tx[f"side_{f}"] = windowed(t, range(k * 4, k * 4 + 4), on)
        faces[f] = f"side_{f}"
    faces["up"] = "steel"
    els = [slab(), el([4, 5, 4], [12, 14, 12], faces)] + gem_column(6, 14, 10, 15)
    return els, tx, ["gem", "side_north", "side_west", "side_south", "side_east"]


def look_fins(t, on):
    """5 Fins: the gem with four thin steel fins round it, each fin showing four channel bands."""
    tx = tex_base(t, on)
    els = [slab()] + gem_column(6, 5, 10, 14)
    fins = (([7.5, 5, 1], [8.5, 13, 5.5]), ([10.5, 5, 7.5], [15, 13, 8.5]), ([7.5, 5, 10.5], [8.5, 13, 15]), ([1, 5, 7.5], [5.5, 13, 8.5]))
    for k, (a, b) in enumerate(fins):
        tx[f"fin{k}"] = banded(t, range(k * 4, k * 4 + 4), on, rows=(4, 6, 8, 10))
        els.append(box(a, b, f"fin{k}"))
    return els, tx, ["gem", "fin0", "fin1", "fin2", "fin3"]


LOOKS = [
    (look_ring, "1 Channel ring", "Gem floats over a steel emitter; 16 jewels round the slab top, lit = channel on. All 16 readable from above."),
    (look_cluster, "2 Shard cluster", "Core gem with one shard per channel in use (grows as you add colours). Easiest to read from far; hides unused colours."),
    (look_cage, "3 Caged gem", "Celestial-style cage: four posts with four channel bands each, top ring, gem held in the middle."),
    (look_obelisk, "4 Obelisk", "Steel pillar with four channel windows per side (16), gem cap. Slim; each side shows its own four colours."),
    (look_fins, "5 Fins", "Gem with four thin fins, four channel bands on each. Light, open look; bands read from any side."),
]


def sheet(n, fn, title, blurb):
    rows = []
    for t in TIERS:
        ims = [render(*fn(t, False)[:2]), render(*fn(t, True)[:2]), render(*fn(t, True)[:2], front_left=False)]
        els, tx, keys = fn(t, True)
        rows.append((t, ims, tex_strip(tx, keys)))
    cw = max(im.width for r in rows for im in r[1])
    ch = max(im.height for r in rows for im in r[1])
    sw = max(r[2].width for r in rows)
    W = 140 + 3 * cw + 30 + sw + 20
    out = Image.new("RGB", (W, 130 + len(rows) * (ch + 10)), (14, 13, 18))
    d = ImageDraw.Draw(out)
    d.text((20, 18), f"Redstone Crystal - look {title} (issue #80)", fill=(235, 235, 240), font=font(28))
    d.text((20, 58), blurb, fill=(170, 170, 185), font=font(15))
    d.text((20, 80), "Drake 4 colours, Wyvern 8, Draconic and Chaotic 16 (blank steel = slot the tier lacks). "
                     "Signals on: Red, Lime, Light Blue, Yellow.", fill=(130, 130, 145), font=font(13))
    for k, h in enumerate(("idle", "signals on", "back")):
        d.text((140 + k * cw + cw // 2 - 25, 104), h, fill=(120, 120, 135), font=font(13))
    y = 125
    for t, ims, strip in rows:
        d.text((20, y + ch // 2 - 10), f"{t} ({COLOURS[t]})", fill=ACCENT[t], font=font(18))
        for k, im in enumerate(ims):
            out.paste(im, (140 + k * cw + (cw - im.width) // 2, y + ch - im.height))
        out.paste(strip, (140 + 3 * cw + 30, y + (ch - strip.height) // 2))
        y += ch + 10
    out.save(os.path.join(OUT, f"look-{n}.png"), optimize=True)


def overview():
    """All five looks: one row each, the four tiers with signals on, and the Draconic one idle."""
    rows = [(title, [render(*fn(t, True)[:2], S=8) for t in TIERS] + [render(*fn("draconic", False)[:2], S=8)])
            for fn, title, _ in LOOKS]
    cw = max(im.width for r in rows for im in r[1])
    ch = max(im.height for r in rows for im in r[1])
    W = 220 + 5 * cw + 20
    out = Image.new("RGB", (W, 100 + len(rows) * (ch + 12)), (14, 13, 18))
    d = ImageDraw.Draw(out)
    d.text((20, 16), "Redstone Crystal - five looks (issue #80)", fill=(235, 235, 240), font=font(28))
    for k, h in enumerate([f"{t} ({COLOURS[t]})" for t in TIERS] + ["draconic idle"]):
        d.text((220 + k * cw + cw // 2 - 45, 64), h, fill=ACCENT.get(h.split()[0], (150, 150, 165)), font=font(15))
    y = 90
    for title, ims in rows:
        d.text((20, y + ch // 2 - 12), title, fill=(235, 235, 240), font=font(20))
        for k, im in enumerate(ims):
            out.paste(im, (220 + k * cw + (cw - im.width) // 2, y + ch - im.height))
        y += ch + 12
    out.save(os.path.join(OUT, "overview.png"), optimize=True)


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    for n, (fn, title, blurb) in enumerate(LOOKS, 1):
        sheet(n, fn, title, blurb)
    overview()
    print(OUT)
