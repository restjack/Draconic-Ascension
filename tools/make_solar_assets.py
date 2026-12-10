"""Solar Crystal assets (DA 1.5.0, owner's design 2026-11-29).

Usage: python -I tools/make_solar_assets.py
Writes, for each tier (drake, wyvern, draconic, chaotic):
  textures/block/solar_crystal_top_<tier>.png   the Field Crystal slab top with four photovoltaic cell quadrants in the
                                                tier colour around a dark socket (posts and gimbal stand on it)
  models/block/<tier>_solar_crystal.json         Field Crystal slab, tier side strip, solar top
  blockstates/, items/ (block model + the solar_crystal special renderer), loot_table/blocks/, recipe/solar_crystal/
The renderer adds the gimbal, the cored crystal and the corner gems; see SolarModel.

The base is DA's slab steel from make_slab_assets.py (it used to read field_crystal_bottom.png, no longer shipped; #216).
HD resource pack (#78): --scale 2 draws the solar tops at 32x into src/hdpack (textures only) on the HD slab steel from
make_slab_assets.py: cells with a fine busbar grid and a diagonal sheen, a bevelled cross and socket. No Pillow needed.
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import hdkit as H  # noqa: E402  (also lets PIL imports work without Pillow)
from PIL import Image  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, "..", "src", "main", "resources")
ASSETS = os.path.join(RES, "assets", "draconicascension")
DATA = os.path.join(RES, "data", "draconicascension")

# Same tier colours as make_slab_assets.py
TIERS = {"drake": (0xC9, 0xCE, 0xD8), "wyvern": (0x88, 0x00, 0xFF), "draconic": (0xFF, 0x6A, 0x00), "chaotic": (0xE0, 0x14, 0x3C)}
RIM, RECESS, SCREEN = (0x6C, 0x6C, 0x78), (0x26, 0x26, 0x2E), (0x0B, 0x07, 0x10)
TECH = ["draconium", "wyvern", "draconic", "chaotic"]
ENERGY = [1_000_000, 16_000_000, 128_000_000, 1_000_000_000]
DE = "draconicevolution:"
# Fusion: lower tier as catalyst (Drake from a Drake Relay Crystal), sunlight things around it.
INGREDIENTS = [
    [DE + "draconium_core", "minecraft:daylight_detector", "minecraft:glowstone", DE + "draconium_core", "minecraft:daylight_detector", "minecraft:glowstone"],
    [DE + "wyvern_core", DE + "wyvern_energy_core", "minecraft:daylight_detector", DE + "wyvern_core", DE + "wyvern_energy_core", "minecraft:daylight_detector"],
    [DE + "awakened_core", DE + "draconic_energy_core", "minecraft:sunflower", DE + "awakened_core", DE + "draconic_energy_core", "minecraft:sunflower"],
    [DE + "chaotic_core", DE + "chaos_shard", DE + "draconic_energy_core", "minecraft:nether_star", DE + "chaotic_core", DE + "chaos_shard", DE + "draconic_energy_core"],
]
COND = [{"type": "neoforge:mod_loaded", "modid": "draconicevolution"}]
RECIPE_COND = COND + [{"type": "draconicascension:config", "key": "solarCrystal"}]  # the solarCrystal feature switch


def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c)


def solar_top(base, colour):
    """Rim kept; inside (2..13): four 5x5 cell blocks in the tier colour, a 2 px cross between them, dark socket."""
    out = base.copy()
    px = out.load()
    dark, mid, light = shade(colour, 0.28), shade(colour, 0.45), shade(colour, 0.75)
    for y in range(2, 14):
        for x in range(2, 14):
            if x in (7, 8) or y in (7, 8):
                px[x, y] = RIM + (255,)
            elif (x + y) % 4 == 0:
                px[x, y] = light + (255,)
            elif x in (2, 9) or y in (2, 9):
                px[x, y] = mid + (255,)
            else:
                px[x, y] = dark + (255,)
    for y in range(6, 10):
        for x in range(6, 10):
            px[x, y] = (RECESS if x in (6, 9) or y in (6, 9) else SCREEN) + (255,)
    return out


def save_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def solar_top_hd(colour, s):
    """solar_top() at scale s (#78): the same quadrants, cross and socket with real cell detail."""
    import make_slab_assets as SL
    c = SL.steel_hd(s, "solar")
    dark, mid, light = shade(colour, 0.28), shade(colour, 0.45), shade(colour, 0.75)

    def cell(u, v, old):
        qx, qy = (u - 2) % 7, (v - 2) % 7  # position inside a 5 x 5 quadrant (quadrants at 2 and 9)
        if qx < 0.5 or qy < 0.5 or qx > 4.5 or qy > 4.5:
            return H.rgba(mid)  # quadrant frame
        sheen = 0.5 + 0.5 * math.cos((u + v) * math.pi / 2)  # the 16x diagonal lines, as a soft sheen
        col = H.mix(dark, light, 0.12 + 0.7 * sheen ** 8)
        if abs(qx % 1.0 - 0.5) < 0.5 / s * 0.9 or abs(qy % 2.0 - 1.0) < 0.5 / s * 0.9:
            col = H.mix(col, mid, 0.6)  # fine busbar grid
        return col
    c.fn(cell, 2, 2, 13, 13)
    c.rect(7, 2, 8, 13, RIM)  # the cross between the quadrants
    c.rect(2, 7, 13, 8, RIM)
    c.metal(RIM, "solar-cross", amp=0.05, box=(7, 2, 8, 13))
    c.metal(RIM, "solar-cross2", amp=0.05, box=(2, 7, 13, 8))
    for q in (2, 9):
        for r in (2, 9):
            c.bevel(q, r, q + 4, r + 4, H.shade(mid, 0.7), H.shade(light, 1.1))  # cells sit a little lower
    c.rect(6, 6, 9, 9, RECESS)
    c.rect(7, 7, 8, 8, SCREEN)
    c.bevel(6, 6, 9, 9, H.shade(RECESS, 0.6), H.shade(RIM, 0.9))
    return c


def hd(scale):
    """Solar tops at scale (2 = 32x) into the HD pack source (#78)."""
    for tier, colour in TIERS.items():
        solar_top_hd(colour, scale).save(H.tex_dir(scale, "block", f"solar_crystal_top_{tier}.png"))


def main():
    scale = H.scale_arg()
    if scale > 1:
        return hd(scale)
    import make_slab_assets as SL
    base = SL.to_image(SL.steel_hd(1, "slab-top"))  # DA's own slab steel with its rim, no strip (#216)
    for i, (tier, colour) in enumerate(TIERS.items()):
        name = f"{tier}_solar_crystal"
        solar_top(base, colour).save(os.path.join(ASSETS, "textures", "block", f"solar_crystal_top_{tier}.png"))
        save_json(os.path.join(ASSETS, "models", "block", f"{name}.json"), {
            "parent": "draconicascension:block/field_crystal",
            "textures": {"side": f"draconicascension:block/field_crystal_side_{tier}", "top": f"draconicascension:block/solar_crystal_top_{tier}",
                         "bottom": f"draconicascension:block/crystal_bottom_{tier}"}})  # make_block_bases.py
        save_json(os.path.join(ASSETS, "blockstates", f"{name}.json"), {"variants": {"": {"model": f"draconicascension:block/{name}"}}})
        save_json(os.path.join(ASSETS, "items", f"{name}.json"), {"model": {"type": "minecraft:composite", "models": [
            {"type": "minecraft:model", "model": f"draconicascension:block/{name}"},
            {"type": "minecraft:special", "base": f"draconicascension:block/{name}", "model": {"type": "draconicascension:solar_crystal", "tier": i}}]}})
        save_json(os.path.join(DATA, "loot_table", "blocks", f"{name}.json"), {
            "neoforge:conditions": COND, "type": "minecraft:block",
            "pools": [{"bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:survives_explosion"}],
                       "entries": [{"type": "minecraft:item", "functions": [{  # keeps the crystal's settings
                           "function": "minecraft:copy_components", "include": ["draconicascension:solar_crystal_settings"],
                           "source": "block_entity"}], "name": f"draconicascension:{name}"}], "rolls": 1.0}],
            "random_sequence": f"draconicascension:blocks/{name}"})
        catalyst = DE + "basic_relay_crystal" if i == 0 else f"draconicascension:{list(TIERS)[i - 1]}_solar_crystal"
        save_json(os.path.join(DATA, "recipe", "solar_crystal", f"{name}.json"), {
            "neoforge:conditions": RECIPE_COND, "type": "draconicevolution:fusion_crafting", "catalyst": catalyst,
            "ingredients": [{"consume": True, "ingredient": x} for x in INGREDIENTS[i]],
            "result": {"count": 1, "id": f"draconicascension:{name}"}, "techLevel": TECH[i], "totalEnergy": ENERGY[i]})

    # self-check: cells carry the tier colour family, the socket is dark, the rim is untouched
    t = Image.open(os.path.join(ASSETS, "textures", "block", "solar_crystal_top_draconic.png")).convert("RGB")
    assert t.getpixel((3, 3))[0] > t.getpixel((3, 3))[2], "draconic cells should be orange"
    assert t.getpixel((7, 7)) == SCREEN and t.getpixel((7, 2)) == RIM
    assert t.getpixel((0, 0)) == base.convert("RGB").getpixel((0, 0))
    print("ok")


if __name__ == "__main__":
    main()
