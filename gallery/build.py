"""Builds the block gallery's data from the mod's assets.

    python gallery/build.py <Draconic-Ascension checkout>

Reads src/main/resources/assets/draconicascension (blockstates, items, models, lang) and writes
gallery/data.json plus a copy of every Draconic Ascension texture it uses under gallery/tex/.
Draconic Evolution's models and textures are never copied (its licence doesn't allow publishing them):
those parts are marked "de" and the page draws them as plain grey.
Run it again after blocks or items change, so the gallery stays complete.
"""
import json, os, re, shutil, sys

ROOT = os.path.abspath(sys.argv[1] if len(sys.argv) > 1 else "../Draconic-Ascension")
A = os.path.join(ROOT, "src/main/resources/assets/draconicascension")
OUT = os.path.dirname(os.path.abspath(__file__))
NS = "draconicascension"
TIERS = ["drake", "wyvern", "draconic", "chaotic", "creative"]
SKIP = {"dislocator_pedestal_portal"}  # internal block, never placed by a player

# feature page (block.html#slug) for each family; first match wins
PAGES = [
    ("creative_rift_void_crystal", "void-crystal"), ("rift_crystal", "rift-crystal"), ("field_crystal", "field-crystal"),
    ("ward_crystal", "ward-crystal"), ("rift_charger", "rift-charger"), ("rift_magnet", "rift-magnet"), ("rift_meter", "rift-meter"),
    ("crystal_catalyst", "crystal-catalyst"), ("fusion_conductor", "fusion-conductor"), ("compact_energy_core", "compact-core"),
    ("core_monitor", "core-monitor"), ("compact_generator", "compact-generator"), ("mob_grinder", "mob-grinder"),
    ("celestial_manipulator", "celestial-manipulator"), ("dislocator_pedestal", "dislocator-pedestal"), ("dislocator_tablet", "draconic-tablet"),
    ("chaos_crux", "chaos-crop"), ("chaos_feeder", "chaos-crop"), ("chaos_summoning_crystal", "guardian-respawn"),
    ("drake_bow", "drake-gear"), ("drake_pickaxe", "drake-gear"), ("drake_sword", "drake-gear"), ("drake_chestpiece", "drake-gear"),
    ("scythe", "draconic-scythe"), ("solar_crystal", "solar-crystal"),
    ("sensor", "not-yet"), ("injector_kit", "not-yet"), ("looting", "not-yet"), ("soulbound", "not-yet"),
    ("rift_vault", "vault"), ("stack_card", "vault"), ("void_card", "vault"), ("compacting_card", "vault"), ("push_pull_card", "vault"),
    ("remote_range_card", "vault"), ("rift_tablet", "vault"), ("rift_terminal", "vault"), ("rift_colour_key", "vault"),
    ("rift_link_card", "items"), ("rift_dimensional_upgrade", "items"),
]
# vanilla parents that carry elements, as (face -> texture variable)
CUBE = {
    "minecraft:block/cube_all": dict.fromkeys(["down", "up", "north", "south", "east", "west"], "#all"),
    "minecraft:block/cube_bottom_top": {"down": "#bottom", "up": "#top", "north": "#side", "south": "#side", "east": "#side", "west": "#side"},
    "minecraft:block/orientable": {"down": "#top", "up": "#top", "north": "#front", "south": "#side", "east": "#side", "west": "#side"},
    "minecraft:block/orientable_with_bottom": {"down": "#bottom", "up": "#top", "north": "#front", "south": "#side", "east": "#side", "west": "#side"},
    "minecraft:block/cube": {f: "#" + f for f in ["down", "up", "north", "south", "east", "west"]},
}

lang = json.load(open(os.path.join(A, "lang/en_us.json"), encoding="utf-8"))
used_tex = {}


def split(ref):
    ns, p = ref.split(":", 1) if ":" in ref else ("minecraft", ref)
    return ns, p


def texture(ref):
    """Site path of a DA texture (copied), or None for anyone else's."""
    ns, p = split(ref)
    if ns != NS:
        return None
    src = os.path.join(A, "textures", p + ".png")
    if not os.path.exists(src):
        return None
    if p not in used_tex:
        frames = 1
        if os.path.exists(src + ".mcmeta"):
            import struct
            with open(src, "rb") as f:
                w, h = struct.unpack(">II", f.read(24)[16:24])
            frames = max(1, h // w)
        used_tex[p] = frames
    return {"src": "gallery/tex/" + p + ".png", "frames": used_tex[p]}


def model(ref):
    """{"elements": [...]} with textures resolved, or {"de": ref} for a Draconic Evolution model."""
    ns, p = split(ref)
    if ns != NS:
        return {"de": ref}
    texs, els, cur = {}, None, ref
    while cur:
        ns, p = split(cur)
        if ns != NS:
            if els is None and cur in CUBE:
                els = [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": {f: {"texture": v} for f, v in CUBE[cur].items()}}]
            break
        m = json.load(open(os.path.join(A, "models", p + ".json"), encoding="utf-8"))
        for k, v in m.get("textures", {}).items():
            texs.setdefault(k, v)
        if els is None and m.get("elements"):
            els = m["elements"]
        cur = m.get("parent")

    def var(v, depth=0):
        while v.startswith("#") and depth < 9:
            v = texs.get(v[1:], ""); depth += 1
        return v

    out = []
    for e in els or []:
        faces = {}
        for f, d in e.get("faces", {}).items():
            ref2 = var(d["texture"])
            faces[f] = {"uv": d.get("uv"), "rot": d.get("rotation", 0), "tex": texture(ref2) if ref2 else None, "de": bool(ref2) and split(ref2)[0] != NS}
        out.append({"from": e["from"], "to": e["to"], "rot": e.get("rotation"), "faces": faces})
    return {"elements": out}


def item_models(node, acc):
    """Every model an item shows in the inventory (gui case of a select, the not-in-use branch of a condition)."""
    t = node.get("type", "").split(":")[-1]
    if t == "model":
        acc.append(("model", node["model"]))
    elif t == "composite":
        for m in node["models"]:
            item_models(m, acc)
    elif t == "special":
        acc.append(("special", node["model"]["type"], node["model"].get("tier"), node.get("base")))
    elif t == "select":
        cases = node.get("cases", [])
        gui = [c for c in cases if "gui" in (c["when"] if isinstance(c["when"], list) else [c["when"]])]
        pick = gui[0]["model"] if gui else (node.get("fallback") or (cases[0]["model"] if cases else None))
        if pick:
            item_models(pick, acc)
    elif t == "condition":
        item_models(node["on_false"], acc)
    elif t == "range_dispatch":
        if node.get("fallback"):
            item_models(node["fallback"], acc)
    return acc


def flat(ref):
    """An item/generated or item/handheld model: its layer textures, bottom first."""
    ns, p = split(ref)
    if ns != NS:
        return None
    texs, cur = {}, ref
    while cur:
        ns, p = split(cur)
        if ns != NS:
            break
        m = json.load(open(os.path.join(A, "models", p + ".json"), encoding="utf-8"))
        for k, v in m.get("textures", {}).items():
            texs.setdefault(k, v)
        if m.get("elements"):
            return None
        cur = m.get("parent")
    if cur not in ("minecraft:item/generated", "minecraft:item/handheld"):
        return None
    layers = [texs[k] for k in sorted((k for k in texs if re.fullmatch(r"layer\d+", k)), key=lambda k: int(k[5:]))]
    return [{"tex": texture(l), "de": split(l)[0] != NS} for l in layers]


def blockstate_models(bid):
    j = json.load(open(os.path.join(A, "blockstates", bid + ".json"), encoding="utf-8"))
    seen = []
    def add(a, when):
        for x in a if isinstance(a, list) else [a]:
            # the default look: facing north/unset, inactive, unpowered
            if any(str(v) in ("true", "on") for k, v in (when or {}).items() if k != "facing"):
                continue
            if (when or {}).get("facing", "north") not in ("north",) and "facing" in (when or {}):
                continue
            if x["model"] not in seen:
                seen.append(x["model"])
    if "variants" in j:
        for k, v in j["variants"].items():
            when = dict(p.split("=") for p in k.split(",") if "=" in p)
            add(v, when)
            if seen:
                break
    else:
        for part in j["multipart"]:
            when = part.get("when", {})
            if "OR" in when or "AND" in when:
                continue
            add(part["apply"], {k: v for k, v in when.items()})
    return seen


def name(i):
    return lang.get(f"block.{NS}.{i}") or lang.get(f"item.{NS}.{i}") or i.replace("_", " ").title()


def family(i):
    if page(i) == "drake-gear":
        return "drake_gear", "drake"
    for t in TIERS:
        if i.startswith(t + "_"):
            return i[len(t) + 1:], t
        if i.startswith("item_" + t + "_"):
            return "item_" + i[len("item_" + t + "_"):], t
    return i, None


def page(i):
    return next((s for k, s in PAGES if k in i), None)


blocks = sorted(f[:-5] for f in os.listdir(os.path.join(A, "blockstates")) if f.endswith(".json") and f[:-5] not in SKIP)
items = sorted(f[:-5] for f in os.listdir(os.path.join(A, "items")) if f.endswith(".json") and f[:-5] not in SKIP)

entries = {}
for i in items:
    acc = item_models(json.load(open(os.path.join(A, "items", i + ".json"), encoding="utf-8"))["model"], [])
    e = {"id": i, "name": name(i), "block": i in blocks, "parts": [], "flat": None, "notes": []}
    if i in blocks:
        for ref in blockstate_models(i):
            e["parts"].append(model(ref))
    for a in acc:
        if a[0] == "special":
            if a[1].endswith("rift_vault"):
                e["vault"] = {"tier": TIERS[a[2]], "tex": texture(f"{NS}:block/rift_vault/{TIERS[a[2]]}")}
            else:
                e["notes"].append("plus a part drawn by its renderer (see the feature page)")
        elif not e["block"]:
            fl = flat(a[1])
            if fl is not None:
                e["flat"] = fl
            else:
                e["parts"].append(model(a[1]))
    if e["block"] and not e.get("vault") and not any(p.get("elements") for p in e["parts"]) and not any("de" in p for p in e["parts"]):
        e["notes"] = ["drawn entirely by its renderer: see the feature page"]
    if any("de" in p for p in e["parts"]) or any(f["de"] for p in e["parts"] for el in p.get("elements", []) for f in el["faces"].values()) \
            or any(l["de"] for l in e["flat"] or []):
        e["notes"].append("grey: Draconic Evolution's model or texture, not shown here")
    entries[i] = e
missing = [b for b in blocks if b not in entries]
assert not missing, missing

rows = {}
for i, e in entries.items():
    fam, tier = family(i)
    r = rows.setdefault(fam, {"family": fam, "page": page(i), "block": e["block"], "tiers": []})
    e["tier"] = tier
    r["tiers"].append(e)
for r in rows.values():
    r["tiers"].sort(key=lambda e: TIERS.index(e["tier"]) if e["tier"] in TIERS else -1)
    r["name"] = "Drake gear" if r["family"] == "drake_gear" else re.sub(r"^(Drake|Wyvern|Draconic|Chaotic|Creative) ", "", r["tiers"][-1]["name"]) if len(r["tiers"]) > 1 else r["tiers"][0]["name"]

order = [s for _, s in PAGES]
data = {"source": "assets/draconicascension of the mod", "blocks": len(blocks), "items": len(items),
        "rows": sorted(rows.values(), key=lambda r: (not r["block"], order.index(r["page"]) if r["page"] in order else 99, r["family"]))}

shutil.rmtree(os.path.join(OUT, "tex"), ignore_errors=True)
for p in used_tex:
    d = os.path.join(OUT, "tex", p + ".png")
    os.makedirs(os.path.dirname(d), exist_ok=True)
    shutil.copyfile(os.path.join(A, "textures", p + ".png"), d)
with open(os.path.join(OUT, "data.json"), "w", encoding="utf-8", newline="\n") as f:
    json.dump(data, f, separators=(",", ":"))
print(f"{len(blocks)} blocks, {len(items)} items, {len(rows)} rows, {len(used_tex)} textures")
for r in data["rows"]:
    print(f"  {r['page'] or '-':22} {r['family']:28} {' '.join(e['tier'] or '-' for e in r['tiers'])}")
