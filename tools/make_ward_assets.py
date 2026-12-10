"""Ward Crystal data files (DA 1.2.0): block / item models, blockstates, loot tables, fusion recipes, pickaxe tag.

Usage: python -I tools/make_ward_assets.py
The block model is the Field Crystal slab with the same per-tier textures (the spec mockup uses exactly those); the
renderer adds the rose crystal, rings and dome. It does not write lang (#309): Ward text lives only in en_us.json.
"""
import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, "..", "src", "main", "resources")
A = os.path.join(RES, "assets", "draconicascension")
D = os.path.join(RES, "data", "draconicascension")
TIERS = ["drake", "wyvern", "draconic", "chaotic"]
COND = [{"type": "neoforge:mod_loaded", "modid": "draconicevolution"}]


def save(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2, ensure_ascii=False)
        f.write("\n")


for i, t in enumerate(TIERS):
    name = f"{t}_ward_crystal"
    save(os.path.join(A, "models", "block", name + ".json"), {
        "parent": "draconicascension:block/field_crystal",
        "textures": {"side": f"draconicascension:block/field_crystal_side_{t}", "top": f"draconicascension:block/field_crystal_top_{t}"}})
    save(os.path.join(A, "blockstates", name + ".json"), {"variants": {"": {"model": f"draconicascension:block/{name}"}}})
    save(os.path.join(A, "items", name + ".json"), {"model": {"type": "minecraft:composite", "models": [
        {"type": "minecraft:model", "model": f"draconicascension:block/{name}"},
        {"type": "minecraft:special", "base": f"draconicascension:block/{name}", "model": {"type": "draconicascension:ward_crystal"}}]}})
    save(os.path.join(D, "loot_table", "blocks", name + ".json"), {
        "neoforge:conditions": COND, "type": "minecraft:block",
        "pools": [{"bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:survives_explosion"}],
                   "entries": [{"type": "minecraft:item", "name": f"draconicascension:{name}"}], "rolls": 1.0}],
        "random_sequence": f"draconicascension:blocks/{name}"})

# Fusion recipes from the spec (every tier; the tier below is the catalyst, Drake starts from a Drake Relay Crystal)
FUSION = [
    ("drake", "draconicevolution:basic_relay_crystal", "draconium", 1_000_000,
     [("draconicevolution:draconium_core", 2), ("minecraft:ender_eye", 2), ("minecraft:crying_obsidian", 2)]),
    ("wyvern", "draconicascension:drake_ward_crystal", "wyvern", 16_000_000,
     [("draconicevolution:wyvern_core", 2), ("draconicevolution:wyvern_energy_core", 2), ("minecraft:shulker_shell", 2)]),
    ("draconic", "draconicascension:wyvern_ward_crystal", "draconic", 128_000_000,
     [("draconicevolution:awakened_core", 2), ("draconicevolution:draconic_energy_core", 2), ("minecraft:nether_star", 2)]),
    ("chaotic", "draconicascension:draconic_ward_crystal", "chaotic", 1_000_000_000,
     [("draconicevolution:chaotic_core", 2), ("draconicevolution:chaos_shard", 2), ("draconicevolution:draconic_energy_core", 2),
      ("draconicevolution:dragon_heart", 1)]),
]
for t, cat, tech, energy, inj in FUSION:
    ingredients = []
    # alternate the kinds round the core, like DE's own recipes
    pool = [x for x, n in inj for _ in range(n)]
    order = sorted(range(len(pool)), key=lambda k: (k % 2, k))
    for k in order:
        ingredients.append({"consume": True, "ingredient": pool[k]})
    save(os.path.join(D, "recipe", "ward_crystal", f"{t}_ward_crystal.json"), {
        "neoforge:conditions": COND, "type": "draconicevolution:fusion_crafting", "catalyst": cat, "ingredients": ingredients,
        "result": {"count": 1, "id": f"draconicascension:{t}_ward_crystal"}, "techLevel": tech, "totalEnergy": energy})

# pickaxe tag
tag_path = os.path.join(RES, "data", "minecraft", "tags", "block", "mineable", "pickaxe.json")
tag = json.load(open(tag_path, encoding="utf-8"))
ids = {v["id"] for v in tag["values"]}
for t in TIERS:
    i = f"draconicascension:{t}_ward_crystal"
    if i not in ids:
        tag["values"].append({"id": i, "required": False})
save(tag_path, tag)

# Lang: none. en_us.json is the only place for Ward text (#309). This script used to write its own copy, which went stale
# (old OP words, old share.* keys) and put old text back on every run.
print("ward assets written (lang not touched)")
