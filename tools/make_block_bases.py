"""Block bases (issue #66): one base (bottom face) style for every DA slab-shaped block, per tier.

The Compact Energy Core, Rift Charger, Rift Magnet and Draconic Sensor now sit on the crystals' slab (Ward Crystal look),
so they use crystal_bottom_<tier> through their models and are not listed here.

Usage: python -I tools/make_block_bases.py   (run after make_gadget_assets.py if it wrote new gadget models)
Set SHEET=path.png to also write a contact sheet (top, side, new base per block; not shipped).

Every base is drawn from the block's own side texture, so it keeps that block's metal and noise:
  - the side's plain metal as the fill, a 1 px dark rim and a light / dark bevel inside it
  - tier-coloured corner brackets, the same shape the tops use
  - a recessed centre plate with four bolts and a small tier-coloured gem
Writes textures/block/<family>_bottom_<tier>.png and points each model's "bottom" texture at it.

HD resource pack (#78): --scale 2 draws the crystal bases at 32x into src/hdpack (textures only, models untouched), on
the HD slab steel from make_slab_assets.py, with real bevels, round bolts and a cut gem. No Pillow needed. The Vault
sheets' bases are redrawn at HD with the rest of each Vault sheet by make_hd_handdrawn.py.
"""
import json
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import hdkit as H  # noqa: E402  (also lets PIL imports work without Pillow)
from PIL import Image  # noqa: E402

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


def draw(side_name, tier, side=None, n=16, accent=None):
    """An n x n base (16 for blocks, 14 for the vault's chest-style base)."""
    side = side or Image.open(os.path.join(TEX, side_name + ".png")).convert("RGBA")
    metal = plain_metal(side)
    base = sorted(metal, key=lum)[len(metal) // 2]
    rnd = random.Random(side_name + str(tier))
    im = Image.new("RGBA", (n, n))
    for y in range(n):
        for x in range(n):
            im.putpixel((x, y), tuple(rnd.choice(metal)[:3]) + (255,))
    dark, light = shade(base, 0.45), shade(base, 1.35)
    accent = (accent or TIER[tier])[:3] + (255,)
    e = n - 1  # far edge
    m = (n - 8) // 2  # plate origin: an 8 x 8 plate in the middle
    dim = shade(accent, 0.6)
    put = im.putpixel
    for i in range(n):  # rim
        for p in ((i, 0), (i, e), (0, i), (e, i)):
            put(p, dark)
    for i in range(1, e):  # bevel: light top-left, dark bottom-right
        put((i, 1), light)
        put((1, i), light)
        put((i, e - 1), shade(base, 0.7))
        put((e - 1, i), shade(base, 0.7))
    for cx, cy, dx, dy in ((2, 2, 1, 1), (e - 2, 2, -1, 1), (2, e - 2, 1, -1), (e - 2, e - 2, -1, -1)):  # corner brackets
        for k in range(3):
            put((cx + dx * k, cy), accent)
            put((cx, cy + dy * k), accent)
    a, b = m, m + 7
    for y in range(a, b + 1):  # recessed plate: dark rim, flat dark fill, lit lower-right lip
        for x in range(a, b + 1):
            edge = x in (a, b) or y in (a, b)
            put((x, y), dark if edge else shade(base, 0.7))
    for i in range(a + 1, b + 1):
        put((i, b), shade(base, 1.2))
        put((b, i), shade(base, 1.2))
    for p in [(a + 2 + k, a + 2) for k in range(4)] + [(a + 2, a + 3 + k) for k in range(3)]:  # gem setting
        put(p, shade(base, 0.5))
    g = a + 3
    for p in ((g, g), (g + 1, g), (g, g + 1), (g + 1, g + 1)):  # gem
        put(p, accent if p == (g, g) else dim)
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


def vault_bases(sheet):
    """Vaults use a 64x64 chest-style sheet (VaultLook): the base box is texOffs(0, 19), 14x10x14, so its bottom
    face is the 14x14 square at (14, 19). Drawn from the base's own front face (14, 33, 14x10) and its trim colour,
    then the double sheets are rebuilt from the singles with make_vault_gui.double_block."""
    from collections import Counter
    sys.path.insert(0, HERE)
    import make_vault_gui as mvg
    vdir = os.path.join(TEX, "rift_vault")
    for t in ("drake", "wyvern", "draconic", "chaotic"):
        path = os.path.join(vdir, t + ".png")
        sheet_im = Image.open(path).convert("RGBA")
        front = sheet_im.crop((14, 33, 28, 43))
        trim = Counter(p[:3] for p in front.getdata() if p[3] == 255 and max(p[:3]) - min(p[:3]) > 80).most_common(1)
        accent = trim[0][0] if trim else TIER[t]
        sheet_im.paste(draw(f"rift_vault/{t}", t, side=front, n=14, accent=accent), (14, 19))
        sheet_im.save(path)
        mvg.double_block(mvg.load_png(path)).save(os.path.join(vdir, t + "_double.png"))
        print(f"rift_vault/{t}: base at (14, 19), trim #{'%02X%02X%02X' % accent}, double rebuilt")


def draw_hd(tier, s):
    """draw() at scale s for the crystal slab (#78): same layout, drawn on DA's HD slab steel."""
    import make_slab_assets as SL
    base = SL.STEEL
    c = SL.steel_hd(s, "base-" + str(tier))
    dark, light = H.shade(base, 0.45), H.shade(base, 1.35)
    accent = TIER[tier]
    c.frame(0, 0, 15, 15, dark)  # rim
    c.bevel(1, 1, 14, 14, light, H.shade(base, 0.7), width=s)  # bevel: light top-left, dark bottom-right
    if s > 1:
        c.bevel(1, 1, 14, 14, H.mix(light, (255, 255, 255), 0.3), H.shade(base, 0.55))
    for cx, cy, dx, dy in ((2, 2, 1, 1), (13, 2, -1, 1), (2, 13, 1, -1), (13, 13, -1, -1)):  # corner brackets
        x0, x1 = sorted((cx, cx + dx * 2))
        y0, y1 = sorted((cy, cy + dy * 2))
        c.rect(x0, cy, x1, cy, accent)
        c.rect(cx, y0, cx, y1, accent)
        if s > 1:  # a lit edge on each bracket arm
            X0, X1 = c.span(x0, x1)
            for X in range(X0, X1):
                c.put(X, c.span(cy, cy)[0], H.mix(accent, (255, 255, 255), 0.35))
    a, b = 4, 11
    c.frame(a, a, b, b, dark)  # recessed plate: dark rim, flat dark fill, lit lower-right lip
    c.metal(H.shade(base, 0.7), seed="base-plate", amp=0.05, box=(a + 1, a + 1, b - 1, b - 1))
    c.rect(a + 1, b, b, b, H.shade(base, 1.2))
    c.rect(b, a + 1, b, b, H.shade(base, 1.2))
    if s > 1:
        c.bevel(a + 1, a + 1, b - 1, b - 1, H.shade(base, 0.5), H.shade(base, 0.85))  # inner shadow of the recess
        for x, y in ((a + 1.5, a + 1.5), (b - 0.5, a + 1.5), (a + 1.5, b - 0.5), (b - 0.5, b - 0.5)):
            c.bolt(x, y, 0.42, H.shade(base, 1.25))
    # a round setting and a cut gem (the 16x one is an L-shaped setting and a 2 x 2 gem)
    c.ring(a + 4, a + 4, 1.05, 1.5, H.shade(base, 0.45))
    c.gem(a + 4, a + 4, 1.0, accent)
    return c


def hd(scale):
    """Crystal bases at scale (2 = 32x) into the HD pack source (#78)."""
    tex = H.tex_dir(scale, "block")
    for fam, (side_pat, tiers, models) in FAMILIES.items():
        for t in tiers:
            draw_hd(t, scale).save(os.path.join(tex, f"{fam}_bottom_{t}.png"))
    draw_hd(None, scale).save(os.path.join(tex, f"{NEUTRAL[0]}_bottom.png"))


def main():
    scale = H.scale_arg()
    if scale > 1:
        return hd(scale)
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
    vault_bases(sheet)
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
