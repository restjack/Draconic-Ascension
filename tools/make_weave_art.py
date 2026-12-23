"""Crystal Weave art (#80): DA's own 16x textures, block models, blockstates and item definitions for the Weave Relay and
Weave I/O, look 1 (owner 2026-12-06, docs/mockups/redstone-crystal/hd-look1.html).

Usage: python -I tools/make_weave_art.py

- Slab: DA's crystal tier slab (field_crystal_side / top, crystal_bottom), as the other DA crystals.
- Emitter: steel plate 6 x 1.5 x 6 px on the slab centre, tier stripe round its side, top with a dark disc, a red ring
  and eight spokes (weave_emitter_side_<tier>, weave_emitter_top; the top texture is squeezed onto the 6 x 6 face).
- I/O top: the slab top with 16 dark sockets round the edge (weave_io_top_<tier>); WeaveRenderer draws the jewels in
  them, the floating diamond and the beams.
- Items: the block model plus a static red diamond (weave_gem), since block entity renderers don't draw in inventories.
No Draconic Evolution or Brandon's Core texture or model is read.

HD resource pack (#78): --scale 2 draws the four kinds of block texture at 32x into src/hdpack (textures only): smooth
disc, ring and spokes, round sockets on the HD slab top, a cut gem. No Pillow needed.
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import hdkit as H  # noqa: E402  (also lets PIL imports work without Pillow)
from PIL import Image  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "..", "src", "main", "resources", "assets", "draconicascension")
TEX = os.path.join(ASSETS, "textures", "block")
TIERS = ["drake", "wyvern", "draconic", "chaotic"]
STRIPE = {t: Image.open(os.path.join(TEX, f"field_crystal_side_{t}.png")).convert("RGB").getpixel((5, 12)) for t in TIERS}
STEEL, STEEL_LIGHT, STEEL_DARK = (120, 122, 134), (168, 170, 182), (72, 73, 84)
DISC, RED, RED_DARK = (22, 18, 26), (226, 34, 48), (120, 14, 24)
# jewel centres along each edge (px), 1.5 px in from the edge: must match WeaveRenderer.jewels
ALONG = [3, 6, 9, 12]


def save(im, name):
    im.save(os.path.join(TEX, name + ".png"))


def emitter_side(tier):
    im = Image.new("RGBA", (16, 16), STEEL + (255,))
    for x in range(16):
        im.putpixel((x, 6), STEEL_LIGHT + (255,))
        im.putpixel((x, 7), STRIPE[tier] + (255,))
        im.putpixel((x, 8), STRIPE[tier] + (255,))
        im.putpixel((x, 9), STEEL_DARK + (255,))
    return im


def emitter_top():
    im = Image.new("RGBA", (16, 16), STEEL + (255,))
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            r = math.hypot(dx, dy)
            if x in (0, 15) or y in (0, 15):
                c = STEEL_LIGHT if x == 0 or y == 0 else STEEL_DARK
            elif r < 2:
                c = RED
            elif r < 5.2:
                a = (math.degrees(math.atan2(dy, dx)) + 360) % 45
                c = RED_DARK if a < 8 or a > 37 else DISC  # eight spokes
            elif r < 6.4:
                c = RED
            elif r < 7.2:
                c = DISC
            else:
                continue
            im.putpixel((x, y), c + (255,))
    return im


def io_top(tier):
    im = Image.open(os.path.join(TEX, f"field_crystal_top_{tier}.png")).convert("RGBA")
    for u in ALONG:
        for (x, y) in [(u, 1), (14, u), (15 - u, 14), (1, 15 - u)]:
            im.putpixel((x, y), (16, 14, 20, 255))
    return im


def gem():
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            band = (x + y) % 6
            c = (255, 90, 100) if band == 0 else (210, 24, 40) if band < 3 else (150, 12, 26)
            im.putpixel((x, y), c + (255,))
    return im


def face(tex, uv=None, cull=None):
    f = {"texture": tex}
    if uv:
        f["uv"] = uv
    if cull:
        f["cullface"] = cull
    return f


def elements(top):
    slab = {"from": [0, 0, 0], "to": [16, 5, 16], "faces": {
        d: face("#wside", [0, 11, 16, 16], d) for d in ("north", "south", "east", "west")}}
    slab["faces"]["up"] = face(top)
    slab["faces"]["down"] = face("#bottom", None, "down")
    emitter = {"from": [5, 5, 5], "to": [11, 6.5, 11], "faces": {
        d: face("#eside", [5, 6.5, 11, 8]) for d in ("north", "south", "east", "west")}}
    emitter["faces"]["up"] = face("#etop", [0, 0, 16, 16])
    return [slab, emitter]


def gem_elements():
    # a static diamond for the item: crown (two boxes, one turned 45 degrees) over a stepped pavilion
    def box(f, t, rot=False):
        e = {"from": f, "to": t, "faces": {d: face("#gem") for d in ("north", "south", "east", "west", "up", "down")}}
        if rot:
            e["rotation"] = {"angle": 45, "axis": "y", "origin": [8, 8, 8]}
        return e
    return [box([5, 12.5, 5], [11, 14, 11]), box([5.4, 12.7, 5.4], [10.6, 14.4, 10.6], True),
            box([6.2, 10.8, 6.2], [9.8, 12.5, 9.8], True), box([7.2, 9.5, 7.2], [8.8, 10.8, 8.8])]


DISPLAY = {"gui": {"rotation": [30, 225, 0], "translation": [0, 1, 0], "scale": [0.75, 0.75, 0.75]}}


def model(tier, io, item):
    tex = {"particle": "#wside", "wside": f"draconicascension:block/field_crystal_side_{tier}",
           "wtop": f"draconicascension:block/{'weave_io_top' if io else 'field_crystal_top'}_{tier}",
           "bottom": f"draconicascension:block/crystal_bottom_{tier}",
           "eside": f"draconicascension:block/weave_emitter_side_{tier}", "etop": "draconicascension:block/weave_emitter_top"}
    els = elements("#wtop")
    if item:
        tex["gem"] = "draconicascension:block/weave_gem"
        els += gem_elements()
    return {"parent": "minecraft:block/block", "textures": tex, "display": DISPLAY, "elements": els}


def write(rel, data):
    path = os.path.join(ASSETS, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


# ------------------------------------------------------------------ HD (#78)
def emitter_side_hd(colour, s):
    c = H.Canvas(16, 16, s)
    c.metal(STEEL, "weave-side", amp=0.05)
    c.rect(0, 6, 15, 6, STEEL_LIGHT)
    c.rect(0, 7, 15, 8, colour)
    c.rect(0, 9, 15, 9, STEEL_DARK)
    if s > 1:
        Y0, Y1 = c.span(7, 8)
        for X in range(c.W):
            c.put(X, Y0, H.mix(colour, (255, 255, 255), 0.4))
            c.put(X, Y1 - 1, H.shade(colour, 0.7))
            c.put(X, c.span(6, 6)[0], H.mix(STEEL_LIGHT, (255, 255, 255), 0.3))
    return c


def emitter_top_hd(s):
    c = H.Canvas(16, 16, s)
    c.metal(STEEL, "weave-top", amp=0.05)
    c.bevel(0, 0, 15, 15, STEEL_LIGHT, STEEL_DARK, width=s)
    cx = cy = 8.0
    c.disc(cx, cy, 7.2, DISC)
    c.ring(cx, cy, 5.2, 6.4, RED)
    c.ring(cx, cy, 5.9, 6.4, H.shade(RED, 0.75))  # the ring's shaded outer half
    c.disc(cx, cy, 5.2, DISC)
    for k in range(8):  # eight spokes
        a = math.radians(k * 45)
        c.line(cx + 2.2 * math.cos(a), cy + 2.2 * math.sin(a), cx + 5.0 * math.cos(a), cy + 5.0 * math.sin(a), 0.9, RED_DARK)
    c.disc(cx, cy, 2.0, RED)
    c.disc(cx - 0.4, cy - 0.4, 0.9, H.mix(RED, (255, 255, 255), 0.45))
    return c


def io_top_hd(tier, s):
    import make_slab_assets as SL
    c = SL.top_hd(TIERS.index(tier) + 1, SL.TIERS[tier], s)
    for u in ALONG:
        for (x, y) in [(u, 1), (14, u), (15 - u, 14), (1, 15 - u)]:
            c.disc(x + 0.5, y + 0.5, 0.62, (16, 14, 20, 255))
            c.ring(x + 0.5, y + 0.5, 0.5, 0.72, (88, 88, 100, 200))  # a lit socket edge
    return c


def gem_hd(s):
    c = H.Canvas(16, 16, s)

    def band(u, v, old):
        t = ((u + v) % 6) / 6  # the 16x bands, with a soft facet edge
        if t < 1 / 6:
            return H.mix((210, 24, 40), (255, 90, 100), 1 - abs(t * 6 - 0.5) * 1.2)
        return (210, 24, 40) if t < 0.5 else (150, 12, 26)
    c.fn(band)
    return c


def hd(scale):
    """The Weave block textures at scale (2 = 32x) into the HD pack source (#78)."""
    import make_slab_assets as SL
    tex = H.tex_dir(scale, "block")
    emitter_top_hd(scale).save(os.path.join(tex, "weave_emitter_top.png"))
    gem_hd(scale).save(os.path.join(tex, "weave_gem.png"))
    for tier in TIERS:
        emitter_side_hd(SL.TIERS[tier], scale).save(os.path.join(tex, f"weave_emitter_side_{tier}.png"))
        io_top_hd(tier, scale).save(os.path.join(tex, f"weave_io_top_{tier}.png"))


def main():
    scale = H.scale_arg()
    if scale > 1:
        return hd(scale)
    save(emitter_top(), "weave_emitter_top")
    save(gem(), "weave_gem")
    for tier in TIERS:
        save(emitter_side(tier), f"weave_emitter_side_{tier}")
        save(io_top(tier), f"weave_io_top_{tier}")
        for io in (False, True):
            name = f"{tier}_weave_{'io' if io else 'relay'}"
            write(f"models/block/{name}.json", model(tier, io, False))
            write(f"models/block/{name}_item.json", model(tier, io, True))
            write(f"blockstates/{name}.json", {"variants": {"": {"model": f"draconicascension:block/{name}"}}})
            write(f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"draconicascension:block/{name}_item"}})
    # cards: one steel card, a gem in the card's colour (redstone red, item amber #69, fluid blue #69)
    for kind, colour, dark in (("redstone", RED, RED_DARK), ("item", (232, 168, 48), (150, 100, 20)), ("fluid", (70, 140, 235), (30, 70, 150))):
        name = f"weave_{kind}_card"
        write(f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"draconicascension:item/{name}"}})
        write(f"models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"draconicascension:item/{name}"}})
        card = Image.new("RGBA", (16, 16))
        for y in range(3, 13):
            for x in range(2, 14):
                edge = x in (2, 13) or y in (3, 12)
                card.putpixel((x, y), (STEEL_DARK if edge else STEEL) + (255,))
        for x in range(4, 8):  # contacts
            card.putpixel((x, 11), (200, 170, 60, 255))
        for (x, y) in [(10, 5), (9, 6), (10, 6), (11, 6), (10, 7), (9, 5), (11, 5)]:  # little diamond
            card.putpixel((x, y), colour + (255,))
        card.putpixel((10, 8), dark + (255,))
        os.makedirs(os.path.join(ASSETS, "textures", "item"), exist_ok=True)
        card.save(os.path.join(ASSETS, "textures", "item", f"{name}.png"))
    import make_weave_sunk  # #668: the blockstates written above get their "sink" variants back
    make_weave_sunk.main()

if __name__ == "__main__":
    main()
