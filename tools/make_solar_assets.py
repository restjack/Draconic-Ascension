"""Solar Crystal assets (DA 1.5.0, owner's design 2026-11-29).

Usage: python -I tools/make_solar_assets.py
Writes, for each tier (drake, wyvern, draconic, chaotic):
  textures/block/solar_crystal_top_<tier>.png   the Field Crystal slab top with four photovoltaic cell quadrants in the
                                                tier colour around a dark socket (posts and gimbal stand on it)
  models/block/<tier>_solar_crystal.json         Field Crystal slab, tier side strip, solar top
  blockstates/, items/ (block model + the solar_crystal special renderer), loot_table/blocks/, recipe/solar_crystal/
The renderer adds the gimbal, the cored crystal and the corner gems; see SolarModel.
"""
import json
import os
from PIL import Image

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


def main():
    base = Image.open(os.path.join(ASSETS, "textures", "block", "field_crystal_bottom.png")).convert("RGBA")
    for i, (tier, colour) in enumerate(TIERS.items()):
        name = f"{tier}_solar_crystal"
        solar_top(base, colour).save(os.path.join(ASSETS, "textures", "block", f"solar_crystal_top_{tier}.png"))
        save_json(os.path.join(ASSETS, "models", "block", f"{name}.json"), {
            "parent": "draconicascension:block/field_crystal",
            "textures": {"side": f"draconicascension:block/field_crystal_side_{tier}", "top": f"draconicascension:block/solar_crystal_top_{tier}"}})
        save_json(os.path.join(ASSETS, "blockstates", f"{name}.json"), {"variants": {"": {"model": f"draconicascension:block/{name}"}}})
        save_json(os.path.join(ASSETS, "items", f"{name}.json"), {"model": {"type": "minecraft:composite", "models": [
            {"type": "minecraft:model", "model": f"draconicascension:block/{name}"},
            {"type": "minecraft:special", "base": f"draconicascension:block/{name}", "model": {"type": "draconicascension:solar_crystal", "tier": i}}]}})
        save_json(os.path.join(DATA, "loot_table", "blocks", f"{name}.json"), {
            "neoforge:conditions": COND, "type": "minecraft:block",
            "pools": [{"bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:survives_explosion"}],
                       "entries": [{"type": "minecraft:item", "name": f"draconicascension:{name}"}], "rolls": 1.0}],
            "random_sequence": f"draconicascension:blocks/{name}"})
        catalyst = DE + "basic_relay_crystal" if i == 0 else f"draconicascension:{list(TIERS)[i - 1]}_solar_crystal"
        save_json(os.path.join(DATA, "recipe", "solar_crystal", f"{name}.json"), {
            "neoforge:conditions": COND, "type": "draconicevolution:fusion_crafting", "catalyst": catalyst,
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
