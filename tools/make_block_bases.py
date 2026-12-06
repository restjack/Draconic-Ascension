"""Block bases (issue #66): one base (bottom face) style for every DA slab-shaped block, per tier.

Usage: python -I tools/make_block_bases.py   (run after make_gadget_assets.py, which rewrites the gadget models)
Set SHEET=path.png to also write a contact sheet (top, side, new base per block; not shipped).

Every base is drawn from the block's own side texture, so it keeps that block's metal and noise:
  - the side's plain metal as the fill, a 1 px dark rim and a light / dark bevel inside it
  - tier-coloured corner brackets, the same shape the tops use
  - a recessed centre plate with four bolts and a small tier-coloured gem
Writes textures/block/<family>_bottom_<tier>.png and points each model's "bottom" texture at it.
"""
import json
import os
import random
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "..", "src", "main", "resources", "assets", "draconicascension")
TEX = os.path.join(ASSETS, "textures", "block")
MODELS = os.path.join(ASSETS, "models", "block")
MOD = "draconicascension"

# Tier accents, sampled from the tops (charge_pad_top_<tier>, field_crystal_top_<tier>).
TIER = {
    "drake": (0x48, 0xB8, 0xFF),
    "wyvern": (0xA5, 0x64, 0xFF),
    "draconic": (0xFF, 0x9D, 0x3E),
    "chaotic": (0xE9, 0x38, 0x51),
    None: (0x9A, 0x9A, 0xA2),  # no tier (Catalyst, Creative): plain steel
}

# family: (side texture pattern, tiers, models using it as {tier: [model names]})
FAMILIES = {
    "crystal": ("field_crystal_side_{t}", ["drake", "wyvern", "draconic", "chaotic"],
                lambda t: [f"{t}_{k}" for k in ("field_crystal", "ward_crystal", "rift_crystal", "solar_crystal")]),
    "compact_core": ("orbit_core_side_{t}", ["wyvern", "draconic", "chaotic"], lambda t: [f"{t}_compact_energy_core"]),
    "rift_magnet": ("rift_magnet_side_{t}", ["wyvern", "draconic", "chaotic"], lambda t: [f"{t}_rift_magnet"]),
    "rift_charger": ("charge_pad_side_{t}", ["drake", "wyvern", "draconic", "chaotic"], lambda t: [f"{t}_rift_charger"]),
    "sensor": ("sensor_side_{t}", ["drake", "wyvern", "draconic", "chaotic"], lambda t: [f"{t}_sensor", f"{t}_sensor_on"]),
}
# No tier: the parent crystal model's default (Crystal Catalyst, Creative crystals inherit it).
NEUTRAL = ("crystal", "field_crystal_side_drake", ["field_crystal"])


def lum(c):
    return 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]


def shade(c, f):
    return tuple(max(0, min(255, round(v * f))) for v in c[:3]) + (255,)


def plain_metal(side):
    """The side's most common dark-to-mid pixels: its plain metal without trims or tier stripes."""
    px = [p for p in side.getdata() if p[3] == 255]
    px.sort(key=lum)
    body = px[len(px) // 5: len(px) * 3 // 4]  # drop the darkest outline and the bright trims
    sat = lambda c: max(c[:3]) - min(c[:3])
    calm = [p for p in body if sat(p) < 60] or body
    return calm


def draw(side_name, tier):
    side = Image.open(os.path.join(TEX, side_name + ".png")).convert("RGBA")
    metal = plain_metal(side)
    base = sorted(metal, key=lum)[len(metal) // 2]
    rnd = random.Random(side_name + str(tier))
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), tuple(rnd.choice(metal)[:3]) + (255,))
    dark, light, accent = shade(base, 0.45), shade(base, 1.35), TIER[tier] + (255,)
    dim = shade(accent, 0.6)
    put = im.putpixel
    for i in range(16):  # rim
        for p in ((i, 0), (i, 15), (0, i), (15, i)):
            put(p, dark)
    for i in range(1, 15):  # bevel: light top-left, dark bottom-right
        put((i, 1), light)
        put((1, i), light)
        put((i, 14), shade(base, 0.7))
        put((14, i), shade(base, 0.7))
    for cx, cy, dx, dy in ((2, 2, 1, 1), (13, 2, -1, 1), (2, 13, 1, -1), (13, 13, -1, -1)):  # corner brackets
        for k in range(3):
            put((cx + dx * k, cy), accent)
            put((cx, cy + dy * k), accent)
    for y in range(4, 12):  # recessed plate: dark rim, flat dark fill, lit lower-right lip
        for x in range(4, 12):
            edge = x in (4, 11) or y in (4, 11)
            put((x, y), dark if edge else shade(base, 0.7))
    for i in range(5, 12):
        put((i, 11), shade(base, 1.2))
        put((11, i), shade(base, 1.2))
    for p in ((6, 6), (7, 6), (8, 6), (9, 6), (6, 7), (6, 8), (6, 9)):  # gem setting
        put(p, shade(base, 0.5))
    for p in ((7, 7), (8, 7), (7, 8), (8, 8)):  # gem
        put(p, accent if p == (7, 7) else dim)
    return im


def set_bottom(model, tex):
    path = os.path.join(MODELS, model + ".json")
    if not os.path.exists(path):
        return False
    with open(path, encoding="utf-8") as f:
        data = json.load(f)
    data.setdefault("textures", {})["bottom"] = f"{MOD}:block/{tex}"
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")
    return True


def main():
    sheet = []
    for fam, (side_pat, tiers, models) in FAMILIES.items():
        for t in tiers:
            name = f"{fam}_bottom_{t}"
            side_name = side_pat.format(t=t)
            draw(side_name, t).save(os.path.join(TEX, name + ".png"))
            done = [m for m in models(t) if set_bottom(m, name)]
            sheet.append((side_name, name))
            print(f"{name}: {', '.join(done)}")
    fam, side_name, models = NEUTRAL
    name = f"{fam}_bottom"
    draw(side_name, None).save(os.path.join(TEX, name + ".png"))
    for m in models:
        set_bottom(m, name)
    sheet.append((side_name, name))
    print(f"{name}: {', '.join(models)} (inherited by the Catalyst and Creative crystals)")
    out = os.environ.get("SHEET")
    if out:
        s = 8
        img = Image.new("RGBA", (2 * (16 * s + 8), len(sheet) * (16 * s + 8)), (40, 40, 40, 255))
        for r, (a, b) in enumerate(sheet):
            for c, n in enumerate((a, b)):
                tile = Image.open(os.path.join(TEX, n + ".png")).convert("RGBA").resize((16 * s, 16 * s), Image.NEAREST)
                img.paste(tile, (c * (16 * s + 8), r * (16 * s + 8)))
        img.save(out)


if __name__ == "__main__":
    sys.exit(main())
