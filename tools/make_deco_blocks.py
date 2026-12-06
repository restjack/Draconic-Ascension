"""Decorative blocks (issue #67): every asset and data file for the `decorative` feature.

Usage: python -I tools/make_deco_blocks.py
Writes, under src/main/resources:
  assets/draconicascension/textures/block/deco/*.png (+ .mcmeta for the animated ones)
  assets/draconicascension/models/block/deco/*.json, blockstates/*.json, items/*.json
  data/draconicascension/loot_table/blocks/*.json, data/draconicascension/recipe/deco/*.json
  data/minecraft/tags/block/{mineable/pickaxe,walls,fences,fence_gates,stairs,slabs}.json (entries added)
  data/minecraft/tags/item/{walls,fences,fence_gates,stairs,slabs}.json (entries added)
  assets/draconicascension/lang/en_us.json (names added)

The textures are the designs Eli picked from docs/mockups/deco-*.html (2026-12-06), drawn by the same functions as
tools/make_deco_mockups.py: building set C, rune stone C, energy trim B, crystal light B (cluster), rift lamp B,
crystal lantern C, crystal fence/gate/wall C, trophy pedestal C. All our own art.

Block ids must match dev.restjack.draconicascension.deco.Deco (DecoFilesTest checks every one).
"""
import json
import math
import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import make_deco_mockups as M  # noqa: E402

RES = os.path.join(HERE, "..", "src", "main", "resources")
A = os.path.join(RES, "assets", "draconicascension")
D = os.path.join(RES, "data")
MOD = "draconicascension"
TIERS = list(M.TIERS)
TEX = "block/deco/"
MATERIAL = {"drake": "draconicevolution:draconium_dust", "wyvern": "draconicevolution:draconium_ingot",
            "draconic": "draconicevolution:awakened_draconium_dust", "chaotic": "draconicevolution:small_chaos_frag"}


def ids(t):
    """Every block id of one tier, by family (same names as Deco.java)."""
    return {
        "polished": f"polished_{t}_stone", "bricks": f"{t}_stone_bricks", "tiles": f"{t}_stone_tiles",
        "chiseled": f"chiseled_{t}_stone",
        "polished_stairs": f"polished_{t}_stone_stairs", "polished_slab": f"polished_{t}_stone_slab",
        "brick_stairs": f"{t}_stone_brick_stairs", "brick_slab": f"{t}_stone_brick_slab",
        "tile_stairs": f"{t}_stone_tile_stairs", "tile_slab": f"{t}_stone_tile_slab",
        "wall": f"{t}_crystal_wall", "fence": f"{t}_crystal_fence", "gate": f"{t}_crystal_fence_gate",
        "rune": f"{t}_rift_rune_stone", "trim": f"{t}_energy_trim", "light": f"{t}_crystal_light",
        "inv_light": f"{t}_inverted_crystal_light", "lamp": f"{t}_rift_lamp", "inv_lamp": f"{t}_inverted_rift_lamp",
        "lantern": f"{t}_crystal_lantern", "pedestal": f"{t}_trophy_pedestal",
    }


def names(t):
    T = t.title()
    return {
        "polished": f"Polished {T} Stone", "bricks": f"{T} Stone Bricks", "tiles": f"{T} Stone Tiles",
        "chiseled": f"Chiseled {T} Stone", "polished_stairs": f"Polished {T} Stone Stairs",
        "polished_slab": f"Polished {T} Stone Slab", "brick_stairs": f"{T} Stone Brick Stairs",
        "brick_slab": f"{T} Stone Brick Slab", "tile_stairs": f"{T} Stone Tile Stairs", "tile_slab": f"{T} Stone Tile Slab",
        "wall": f"{T} Crystal Wall", "fence": f"{T} Crystal Fence", "gate": f"{T} Crystal Fence Gate",
        "rune": f"{T} Rift Rune Stone", "trim": f"{T} Energy Trim", "light": f"{T} Crystal Light",
        "inv_light": f"Inverted {T} Crystal Light", "lamp": f"{T} Rift Lamp", "inv_lamp": f"Inverted {T} Rift Lamp",
        "lantern": f"{T} Crystal Lantern", "pedestal": f"{T} Trophy Pedestal",
    }


# ---------------------------------------------------------------- writing helpers
written = []


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")
    written.append(path)


def save_png(img, name, frames=None, frametime=3):
    path = os.path.join(A, "textures", TEX, name + ".png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    if frames:
        strip = Image.new("RGBA", (16, 16 * len(frames)))
        for i, f in enumerate(frames):
            strip.paste(f, (0, 16 * i))
        img = strip
        with open(path + ".mcmeta", "w", encoding="utf-8", newline="\n") as f:
            json.dump({"animation": {"frametime": frametime}}, f, indent=2)
            f.write("\n")
    # alpha 254 marks emissive pixels in the mockup drawings; in game they are plain opaque pixels
    img = img.copy()
    img.putdata([(r, g, b, 255 if a == 254 else a) for (r, g, b, a) in img.get_flattened_data()])
    img.save(path)
    return f"{MOD}:{TEX}{name}"


def only_glow(img):
    """Keep the emissive (alpha 254) pixels, clear the rest: an overlay for a light_emission element."""
    out = img.copy()
    out.putdata([(r, g, b, 255) if a == 254 else (0, 0, 0, 0) for (r, g, b, a) in img.get_flattened_data()])
    return out


def no_glow(img, dim=None):
    """The emissive pixels replaced (by `dim` or a darkened copy): an unlit look."""
    out = img.copy()
    out.putdata([((dim or (r // 4, g // 4, b // 4)) + (255,)) if a == 254 else (r, g, b, a) for (r, g, b, a) in img.get_flattened_data()])
    return out


FACES = ("down", "up", "north", "south", "west", "east")


def uv_of(f, frm, to, oy=0):
    """Vanilla's default UV for a face, worked out from the element's box (y moved by oy first), kept in 0..16."""
    x1, y1, z1 = frm[0], frm[1] + oy, frm[2]
    x2, y2, z2 = to[0], to[1] + oy, to[2]
    uv = {"up": (x1, z1, x2, z2), "down": (x1, 16 - z2, x2, 16 - z1), "north": (16 - x2, 16 - y2, 16 - x1, 16 - y1),
          "south": (x1, 16 - y2, x2, 16 - y1), "west": (z1, 16 - y2, z2, 16 - y1), "east": (16 - z2, 16 - y2, 16 - z1, 16 - y1)}[f]
    c = [min(16, max(0, v)) for v in uv]
    for a, b in ((0, 2), (1, 3)):
        if c[a] == c[b]:  # a box fully outside 0..16 on that axis: show a 1 px strip
            c[a], c[b] = (c[a] - 1, c[b]) if c[a] > 0 else (c[a], c[b] + 1)
    return [round(v, 3) for v in c]


def el(frm, to, tex, emit=0, faces=FACES, cull=False, oy=0):
    """One model element with explicit UVs (vanilla's default mapping, see uv_of)."""
    e = {"from": list(frm), "to": list(to), "faces": {}}
    for f in faces:
        face = {"uv": uv_of(f, frm, to, oy), "texture": tex}
        if cull and ((f == "down" and frm[1] == 0) or (f == "up" and to[1] == 16) or (f == "north" and frm[2] == 0)
                     or (f == "south" and to[2] == 16) or (f == "west" and frm[0] == 0) or (f == "east" and to[0] == 16)):
            face["cullface"] = f
        e["faces"][f] = face
    if emit:
        e["light_emission"] = emit
    return e


def model(name, textures, elements=None, parent="minecraft:block/block", extra=None):
    data = {"parent": parent, "textures": textures}
    if elements is not None:
        data["elements"] = elements
    if extra:
        data.update(extra)
    write_json(os.path.join(A, "models", TEX, name + ".json"), data)
    return f"{MOD}:{TEX}{name}"


def blockstate(id_, data):
    write_json(os.path.join(A, "blockstates", id_ + ".json"), data)


def item(id_, model_ref):
    write_json(os.path.join(A, "items", id_ + ".json"), {"model": {"type": "minecraft:model", "model": model_ref}})


def loot(id_, slab=False):
    entry = {"type": "minecraft:item", "name": f"{MOD}:{id_}"}
    if slab:
        entry["functions"] = [{"function": "minecraft:set_count", "add": False, "count": 2.0,
                               "conditions": [{"condition": "minecraft:block_state_property", "block": f"{MOD}:{id_}",
                                               "properties": {"type": "double"}}]},
                              {"function": "minecraft:explosion_decay"}]
    pool = {"bonus_rolls": 0.0, "entries": [entry], "rolls": 1.0}
    if not slab:
        pool["conditions"] = [{"condition": "minecraft:survives_explosion"}]
    write_json(os.path.join(D, MOD, "loot_table", "blocks", id_ + ".json"),
               {"type": "minecraft:block", "pools": [pool], "random_sequence": f"{MOD}:blocks/{id_}"})


CONDITIONS = [{"type": "neoforge:mod_loaded", "modid": "draconicevolution"}, {"type": f"{MOD}:config", "key": "decorative"}]


def recipe(name, data):
    write_json(os.path.join(D, MOD, "recipe", "deco", name + ".json"), {"neoforge:conditions": CONDITIONS, **data})


def shaped(name, pattern, key, result, count=1):
    recipe(name, {"type": "minecraft:crafting_shaped", "category": "building", "pattern": pattern, "key": key,
                  "result": {"count": count, "id": f"{MOD}:{result}"}})


def shapeless(name, ingredients, result, count=1):
    recipe(name, {"type": "minecraft:crafting_shapeless", "category": "building", "ingredients": ingredients,
                  "result": {"count": count, "id": f"{MOD}:{result}"}})


def cut(src, result, count=1):
    recipe(f"{result}_from_{src}_stonecutting", {"type": "minecraft:stonecutting", "ingredient": f"{MOD}:{src}",
                                                  "result": {"count": count, "id": f"{MOD}:{result}"}})


TAGS = {}


def tag(kind, name, id_):
    TAGS.setdefault((kind, name), []).append(f"{MOD}:{id_}")


# ---------------------------------------------------------------- rotations for the six attach faces
# Floor models face UP. Blockstate x then y turns them onto the other faces (vanilla lever / amethyst cluster).
FACING_ROT = {"up": {}, "down": {"x": 180}, "north": {"x": 90}, "south": {"x": 90, "y": 180},
              "east": {"x": 90, "y": 90}, "west": {"x": 90, "y": 270}}
VEC = {"up": (0, 1, 0), "down": (0, -1, 0), "north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0)}


def rotate(v, rot):
    """Where a model-space direction ends up after a blockstate's x then y rotation (vanilla: x=90 turns up to north,
    y=90 turns north to east)."""
    x, y, z = v
    for _ in range(rot.get("x", 0) // 90):
        y, z = z, -y
    for _ in range(rot.get("y", 0) // 90):
        x, z = -z, x
    return next(k for k, w in VEC.items() if w == (x, y, z))


def _check_rotate():
    assert rotate((0, 1, 0), FACING_ROT["north"]) == "north", rotate((0, 1, 0), FACING_ROT["north"])
    assert rotate((0, 1, 0), FACING_ROT["east"]) == "east"
    assert rotate((0, 1, 0), FACING_ROT["down"]) == "down"
    assert rotate((0, 0, -1), {"y": 90}) == "east"


# ---------------------------------------------------------------- the families
def building(t):
    i, n = ids(t), names(t)
    tex = {k: save_png(v, f"{k}_{t}") for k, v in M.deco_set(t, "C").items()}
    for fam in ("polished", "bricks", "tiles", "chiseled"):
        m = model(i[fam], {"all": tex[fam]}, parent="minecraft:block/cube_all")
        blockstate(i[fam], {"variants": {"": {"model": m}}})
        item(i[fam], m)
        loot(i[fam])
        tag("block", "mineable/pickaxe", i[fam])
    for fam, base in (("polished", "polished"), ("brick", "bricks"), ("tile", "tiles")):
        st, sl, full = i[fam + "_stairs"], i[fam + "_slab"], tex[base]
        sides = {"bottom": full, "top": full, "side": full}
        ms = {s: model(st + s, sides, parent=f"minecraft:block/{p}")
              for s, p in (("", "stairs"), ("_inner", "inner_stairs"), ("_outer", "outer_stairs"))}
        van = json.load(open(VANILLA["oak_stairs"]))
        for v in van["variants"].values():
            v["model"] = ms[{"minecraft:block/oak_stairs": "", "minecraft:block/oak_stairs_inner": "_inner",
                             "minecraft:block/oak_stairs_outer": "_outer"}[v["model"]]]
        blockstate(st, van)
        item(st, ms[""])
        loot(st)
        bottom = model(sl, sides, parent="minecraft:block/slab")
        top = model(sl + "_top", sides, parent="minecraft:block/slab_top")
        blockstate(sl, {"variants": {"type=bottom": {"model": bottom}, "type=top": {"model": top},
                                     "type=double": {"model": f"{MOD}:{TEX}{i[base]}"}}})
        item(sl, bottom)
        loot(sl, slab=True)
        for k in (st, sl):
            tag("block", "mineable/pickaxe", k)
        tag("block", "stairs", st), tag("item", "stairs", st), tag("block", "slabs", sl), tag("item", "slabs", sl)
    # crystal wall: the bricks, a glowing crystal on each post
    g = save_png(M.gem(t), f"crystal_{t}")
    wall = i["wall"]
    post = model(wall + "_post", {"wall": tex["bricks"], "particle": tex["bricks"], "gem": g},
                 [el((4, 0, 4), (12, 16, 12), "#wall", cull=True), el((5, 16, 5), (11, 18, 11), "#gem", emit=15)])
    side = model(wall + "_side", {"wall": tex["bricks"]}, parent="minecraft:block/template_wall_side")
    tall = model(wall + "_side_tall", {"wall": tex["bricks"]}, parent="minecraft:block/template_wall_side_tall")
    inv = model(wall + "_inventory", {"wall": tex["bricks"]}, parent="minecraft:block/wall_inventory")
    van = json.load(open(VANILLA["stone_brick_wall"]))
    for part in van["multipart"]:
        part["apply"]["model"] = {"minecraft:block/stone_brick_wall_post": post, "minecraft:block/stone_brick_wall_side": side,
                                  "minecraft:block/stone_brick_wall_side_tall": tall}[part["apply"]["model"]]
    blockstate(wall, van)
    item(wall, inv)
    loot(wall)
    tag("block", "mineable/pickaxe", wall), tag("block", "walls", wall), tag("item", "walls", wall)

    mat = MATERIAL[t]
    shaped(i["polished"], ["DDD", "DMD", "DDD"], {"D": "minecraft:cobbled_deepslate", "M": mat}, i["polished"], 8)
    shaped(i["bricks"], ["PP", "PP"], {"P": f"{MOD}:{i['polished']}"}, i["bricks"], 4)
    shaped(i["tiles"], ["BB", "BB"], {"B": f"{MOD}:{i['bricks']}"}, i["tiles"], 4)
    shaped(i["chiseled"], ["S", "S"], {"S": f"{MOD}:{i['polished_slab']}"}, i["chiseled"])
    for fam, base in (("polished", "polished"), ("brick", "bricks"), ("tile", "tiles")):
        b = f"{MOD}:{i[base]}"
        shaped(i[fam + "_stairs"], ["X  ", "XX ", "XXX"], {"X": b}, i[fam + "_stairs"], 4)
        shaped(i[fam + "_slab"], ["XXX"], {"X": b}, i[fam + "_slab"], 6)
        cut(i[base], i[fam + "_stairs"])
        cut(i[base], i[fam + "_slab"], 2)
    shaped(i["wall"], ["XXX", "XXX"], {"X": f"{MOD}:{i['bricks']}"}, i["wall"], 6)
    cut(i["bricks"], i["wall"])
    for k in ("bricks", "tiles", "chiseled", "polished_stairs", "brick_stairs", "tile_stairs", "wall"):
        cut(i["polished"], i[k])
    for k in ("polished_slab", "brick_slab", "tile_slab"):
        cut(i["polished"], i[k], 2)


def rune(t):
    i = ids(t)["rune"]
    frames = M.rune(t, "C", n=16)
    base = save_png(M.noise(M.STONE, "runeC"), f"rune_stone_{t}")
    veins = save_png(None, f"rune_veins_{t}", frames=[only_glow(f) for f in frames], frametime=2)
    m = model(i, {"stone": base, "veins": veins, "particle": base},
              [el((0, 0, 0), (16, 16, 16), "#stone", cull=True), el((0, 0, 0), (16, 16, 16), "#veins", emit=15, cull=True)])
    blockstate(i, {"variants": {"": {"model": m}}})
    item(i, m)
    loot(i)
    tag("block", "mineable/pickaxe", i)
    shaped(i, ["SSS", "SES", "SSS"], {"S": f"{MOD}:{ids(t)['polished']}", "E": "minecraft:ender_pearl"}, i, 8)


def trim_textures(t, n=8):
    """The trim's plate (a plus of two 8 px bands, so every node and arm samples its own part with plain UVs)
    and its flow: the glowing centre lines, packets running out from the middle."""
    a = M.TIERS[t]
    lit = M.mix(a, M.WHITE, 0.45)
    base = M.noise(M.GRAPH, "cB")
    for y in range(16):
        for x in range(16):
            inx, inz = 4 <= y <= 11, 4 <= x <= 11
            if not (inx or inz):
                continue
            edge = (inx and not inz and y in (4, 11)) or (inz and not inx and x in (4, 11))
            if edge:
                base.putpixel((x, y), M.C(M.STEEL[1]))
            elif (inx and y in (6, 9)) or (inz and x in (6, 9)):
                base.putpixel((x, y), M.C(a, 0.3))
    frames = []
    for f in range(n):
        im = M.blank()
        for y in range(16):
            for x in range(16):
                for along, across in ((x, y), (y, x)):
                    if across in (7, 8):
                        k = (abs(along - 7.5) - 2 * f) % 8
                        im.putpixel((x, y), M.C(lit) if k < 2 else M.C(a, 0.85))
        frames.append(im)
    return base, frames


def trim(t):
    """Floor version faces UP: a 2 px plate. A centre node and up to four arms; multipart turns it onto any face."""
    i = ids(t)["trim"]
    base_img, frames = trim_textures(t)
    base = save_png(base_img, f"trim_{t}")
    flow = save_png(None, f"trim_flow_{t}", frames=frames, frametime=2)
    texs = {"base": base, "flow": flow, "particle": base}
    glow_faces = ("up", "north", "south", "east", "west")
    node = model(i + "_node", texs, [el((4, 0, 4), (12, 2, 12), "#base"), el((7, 2, 7), (9, 2.25, 9), "#flow", emit=15, faces=glow_faces)])
    arms = {}
    for d, (frm, to, gfrm, gto) in {
        "north": ((4, 0, 0), (12, 2, 4), (7, 2, 0), (9, 2.25, 7)),
        "south": ((4, 0, 12), (12, 2, 16), (7, 2, 9), (9, 2.25, 16)),
        "west": ((0, 0, 4), (4, 2, 12), (0, 2, 7), (7, 2.25, 9)),
        "east": ((12, 0, 4), (16, 2, 12), (9, 2, 7), (16, 2.25, 9)),
    }.items():
        arms[d] = model(f"{i}_arm_{d}", texs, [el(frm, to, "#base"), el(gfrm, gto, "#flow", emit=15, faces=glow_faces)])
    parts = []
    for facing, rot in FACING_ROT.items():
        parts.append({"when": {"facing": facing}, "apply": {"model": node, **rot}})
        for local, m in arms.items():
            world = rotate(VEC[local], rot)
            parts.append({"when": {"facing": facing, world: "true"}, "apply": {"model": m, **rot}})
    blockstate(i, {"multipart": parts})
    inv = model(i + "_inventory", texs, [el((4, 0, 0), (12, 2, 16), "#base"), el((7, 2, 0), (9, 2.25, 16), "#flow", emit=15, faces=glow_faces)])
    item(i, inv)
    loot(i)
    tag("block", "mineable/pickaxe", i)
    shaped(i, ["GMG", "SRS"], {"G": "minecraft:glass_pane", "M": MATERIAL[t], "S": f"{MOD}:{ids(t)['polished_slab']}",
                               "R": "minecraft:redstone"}, i, 16)


def light(t):
    i = ids(t)["light"]
    a = M.TIERS[t]
    facet = M.facet(t)
    crystal = crystal_tex(t)
    lit = save_png(crystal, f"cluster_{t}")
    # the unlit cluster: same facets at a third of the brightness
    off_img = crystal.copy()
    off_img.putdata([(r // 3 + 10, g // 3 + 10, b // 3 + 14, 255) for (r, g, b, _a) in crystal.get_flattened_data()])
    off = save_png(off_img, f"cluster_off_{t}")
    side = M.noise(M.GRAPH, "pl")
    M.rect(side, 0, 14, 15, 14, M.C(a, 0.9))  # a plate side samples rows 14-15 (y 0-2)
    band = save_png(side, f"cluster_plate_{t}")
    plate = save_png(M.noise(M.GRAPH, "pl"), "graphite")
    models = {}
    for state, tex, emit in (("lit", lit, 15), ("off", off, 0)):
        els = [el((2, 0, 2), (14, 2, 14), "#plate_side", faces=("north", "south", "east", "west")),
               el((2, 0, 2), (14, 2, 14), "#plate", faces=("up", "down"))]
        for x, z, w, h, (lx, lz) in ((6, 6, 4, 12, (0, 0)), (3, 4, 3, 9, (-1, -1)), (9, 8, 3, 8, (1, 1)),
                                     (4, 10, 2, 6, (-1, 1)), (10, 3, 2, 7, (1, -1))):
            for (bx, by, bz, bw, bh, bd, *_r) in M.shard(x, 2, z, w, h, lx, lz, facet):
                els.append(crystal_el((bx, by, bz), (bx + bw, by + bh, bz + bd), emit))
        models[state] = model(f"{i}_{state}" if state == "off" else i,
                              {"crystal": tex, "plate": plate, "plate_side": band, "particle": tex}, els)
    variants = {}
    for facing, rot in FACING_ROT.items():
        for powered in ("false", "true"):
            variants[f"facing={facing},powered={powered},waterlogged=false"] = {"model": models["lit" if powered == "false" else "off"], **rot}
            variants[f"facing={facing},powered={powered},waterlogged=true"] = {"model": models["lit" if powered == "false" else "off"], **rot}
    blockstate(i, {"variants": variants})
    item(i, models["lit"])
    loot(i)
    tag("block", "mineable/pickaxe", i)
    shaped(i, [" A ", "AMA", " S "], {"A": "minecraft:amethyst_shard", "M": MATERIAL[t], "S": f"{MOD}:{ids(t)['polished_slab']}"}, i, 4)
    # the inverted light: same models, dark until it gets a signal; its item shows the dark look to tell them apart
    v = ids(t)["inv_light"]
    blockstate(v, {"variants": {k: {**m, "model": models["off" if m["model"] == models["lit"] else "lit"]} for k, m in variants.items()}})
    inverted(v, models["off"], i)  # placed with no signal it is dark


def inverted(v, item_model, plain):
    """Files of an inverted block: item, loot, tag, and recipes both ways (plain + redstone torch, and back)."""
    item(v, item_model)
    loot(v)
    tag("block", "mineable/pickaxe", v)
    shapeless(v, [f"{MOD}:{plain}", "minecraft:redstone_torch"], v)
    shapeless(f"{plain}_from_{v}", [f"{MOD}:{v}"], plain)


# crystal texture: a column band per face width (1-4 px), so every face of a shard reads as one facet with a light
# left edge and a dark right edge; rows brighten towards the top; columns 12-15 are the pale tops.
CRYSTAL_COLS = {1: (0, ["m"]), 2: (1, ["l", "d"]), 3: (3, ["l", "m", "d"]), 4: (6, ["l", "m", "m", "d"])}


def crystal_tex(t):
    a = M.TIERS[t]
    tone = {"l": M.mix(a, M.WHITE, 0.3), "m": a, "d": M.mix(a, (0, 0, 0), 0.3)}
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        k = 1.0 - 0.3 * max(0, y - 2) / 13  # 1 at the top rows, 0.7 at the bottom
        for start, cols in CRYSTAL_COLS.values():
            for j, c in enumerate(cols):
                im.putpixel((start + j, y), M.C(tone[c], k))
        for x in range(12, 16):
            im.putpixel((x, y), M.C(M.mix(a, M.WHITE, 0.4)))
    return im


def crystal_el(frm, to, emit):
    """A shard box: sides take the band for their width at their real height, top and bottom the pale tip colour."""
    e = el(frm, to, "#crystal", emit=emit)
    w = to[0] - frm[0]
    start = CRYSTAL_COLS[w][0]
    for f, face in e["faces"].items():
        face["uv"] = [12, 0, 16, 4] if f in ("up", "down") else [start, 16 - to[1], start + w, 16 - frm[1]]
    return e


def lamp(t):
    i = ids(t)["lamp"]
    on_frames = [M.lamp(t, "B", True, f) for f in range(16)]
    base = save_png(no_glow(on_frames[0], dim=(24, 20, 32)), f"lamp_base_{t}")
    glow = save_png(None, f"lamp_glow_{t}", frames=[only_glow(f) for f in on_frames], frametime=3)
    off = save_png(M.lamp(t, "B", False), f"lamp_off_{t}")
    lit = model(i + "_on", {"base": base, "glow": glow, "particle": base},
                [el((0, 0, 0), (16, 16, 16), "#base", cull=True), el((0, 0, 0), (16, 16, 16), "#glow", emit=15, cull=True)])
    unlit = model(i, {"all": off}, parent="minecraft:block/cube_all")
    blockstate(i, {"variants": {"lit=false": {"model": unlit}, "lit=true": {"model": lit}}})
    item(i, unlit)  # placed with no signal it is off
    loot(i)
    tag("block", "mineable/pickaxe", i)
    shapeless(i, ["minecraft:redstone_lamp", MATERIAL[t]], i)
    # the inverted lamp: lit while it gets no signal (LIT still means "powered", so the models swap)
    v = ids(t)["inv_lamp"]
    blockstate(v, {"variants": {"lit=false": {"model": lit}, "lit=true": {"model": unlit}}})
    inverted(v, lit, i)  # placed with no signal it is on


def lantern(t):
    i = ids(t)["lantern"]
    a = M.TIERS[t]
    glass = M.blank()
    for y in range(16):
        for x in range(16):
            glow = M.mix(a, M.WHITE, 0.15 + 0.35 * (1 - abs(y - 9.5) / 5))
            glass.putpixel((x, y), M.C(glow) if x % 4 in (1, 2) else M.C(M.STEEL[0]))
    col = save_png(glass, f"lantern_glass_{t}")
    g = save_png(M.gem(t), f"crystal_{t}")
    gr = save_png(M.noise(M.GRAPH, "gr"), "graphite_dark")
    chain = save_png(M.chain_tex(), "chain")

    def els(dy):
        return [el((5, dy, 5), (11, dy + 2, 11), "#metal", oy=-dy), el((6, dy + 2, 6), (10, dy + 10, 10), "#glass", emit=15, oy=-dy),
                el((5, dy + 10, 5), (11, dy + 12, 11), "#metal", oy=-dy), el((7, dy + 12, 7), (9, dy + 14, 9), "#gem", emit=15, oy=-dy)]
    texs = {"metal": gr, "glass": col, "gem": g, "chain": chain, "particle": gr}
    standing = model(i, texs, els(0))
    hanging = model(i + "_hanging", texs, els(1) + [el((7.5, 15, 7.5), (8.5, 16, 8.5), "#chain")])
    variants = {}
    for h, m in (("false", standing), ("true", hanging)):
        for w in ("false", "true"):
            variants[f"hanging={h},waterlogged={w}"] = {"model": m}
    blockstate(i, {"variants": variants})
    item(i, standing)
    loot(i)
    tag("block", "mineable/pickaxe", i)
    shapeless(i, ["minecraft:lantern", "minecraft:amethyst_shard", MATERIAL[t]], i)


def fences(t):
    i = ids(t)
    a = M.TIERS[t]
    p = M.fence_parts("C", t)
    post_tex = save_png(no_glow(p["post"][0][7], dim=M.C(a, 0.8)[:3]), f"fence_post_{t}")
    band = M.blank()
    M.rect(band, 0, 6, 15, 6, M.C(M.mix(a, M.WHITE, 0.3)))
    band_tex = save_png(band, f"fence_band_{t}")
    pan = save_png(p["rails"][0][3], f"fence_panel_{t}")
    gate_tex = save_png(no_glow(p["gate"][0][7], dim=M.C(a, 0.85)[:3]), f"fence_gate_{t}")
    g = save_png(M.gem(t), f"crystal_{t}")
    top = save_png(M.noise(M.GRAPH, "pc"), "graphite_post")
    texs = {"post": post_tex, "top": top, "band": band_tex, "panel": pan, "gem": g, "gate": gate_tex, "particle": post_tex}
    post_els = [el((5, 0, 5), (11, 16, 11), "#post", faces=("north", "south", "east", "west"), cull=True),
                el((5, 0, 5), (11, 16, 11), "#top", faces=("up", "down"), cull=True),
                el((4.9, 9, 4.9), (11.1, 10, 11.1), "#band", emit=15, faces=("north", "south", "east", "west")),
                el((6, 16, 6), (10, 18, 10), "#gem", emit=15)]
    fence = i["fence"]
    post = model(fence + "_post", texs, post_els)
    side = model(fence + "_side", texs, [el((7, 2, 0), (9, 14, 5), "#panel", cull=True)])
    inv = model(fence + "_inventory", texs, [
        el((5, 0, 5), (11, 16, 11), "#post", faces=("north", "south", "east", "west")), el((5, 0, 5), (11, 16, 11), "#top", faces=("up", "down")),
        el((6, 16, 6), (10, 18, 10), "#gem", emit=15), el((7, 2, 0), (9, 14, 5), "#panel"), el((7, 2, 11), (9, 14, 16), "#panel")],
        extra={"display": {"gui": {"rotation": [30, 135, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]}}})
    van = json.load(open(VANILLA["oak_fence"]))
    for part in van["multipart"]:
        part["apply"]["model"] = post if part["apply"]["model"].endswith("post") else side
    blockstate(fence, van)
    item(fence, inv)
    loot(fence)
    tag("block", "mineable/pickaxe", fence), tag("block", "fences", fence), tag("item", "fences", fence)

    gate = i["gate"]
    ms = {}
    for wall_, dy in (("", 0), ("_wall", -3)):
        ms["closed" + wall_] = model(gate + wall_, texs, [
            el((0, 2 + dy, 7), (16, 14 + dy, 9), "#gate", oy=-dy),
            el((-0.01, 2 + dy, 6.99), (2, 14 + dy, 9.01), "#top", oy=-dy), el((14, 2 + dy, 6.99), (16.01, 14 + dy, 9.01), "#top", oy=-dy)])
        ms["open" + wall_] = model(gate + wall_ + "_open", texs, [
            el((0, 2 + dy, 7), (2, 14 + dy, 16), "#gate", oy=-dy), el((14, 2 + dy, 7), (16, 14 + dy, 16), "#gate", oy=-dy)])
    van = json.load(open(VANILLA["oak_fence_gate"]))
    for v in van["variants"].values():
        m = v["model"].split("/")[-1].replace("oak_fence_gate", "")
        v["model"] = ms[("open" if m.endswith("_open") else "closed") + ("_wall" if "_wall" in m else "")]
    blockstate(gate, van)
    item(gate, ms["closed"])
    loot(gate)
    tag("block", "mineable/pickaxe", gate), tag("block", "fence_gates", gate), tag("item", "fence_gates", gate)

    P = f"{MOD}:{i['polished']}"
    shaped(fence, ["SAS", "SAS"], {"S": P, "A": "minecraft:amethyst_shard"}, fence, 3)
    shaped(gate, ["ASA", "ASA"], {"S": P, "A": "minecraft:amethyst_shard"}, gate)


def pedestal(t):
    i = ids(t)["pedestal"]
    a = M.TIERS[t]
    foot = save_png(M.plate(t, 12, None), f"pedestal_foot_{t}")
    topt = save_png(no_glow(M.plate(t, 10, "glow"), dim=M.C(a, 0.6)[:3]), f"pedestal_top_{t}")
    ring = save_png(only_glow(M.plate(t, 10, "glow")), f"pedestal_ring_{t}")
    gauge = M.blank()
    for y in range(4, 13):
        for x in (7, 8):
            gauge.putpixel((x, y), M.C(M.mix(a, M.WHITE, 0.4 * (12 - y) / 8)))
    gauge_t = save_png(gauge, f"pedestal_gauge_{t}")
    gr = save_png(M.noise(M.GRAPH, "gr"), "graphite_dark")
    texs = {"foot": foot, "top": topt, "ring": ring, "gauge": gauge_t, "metal": gr, "particle": foot}
    els = [el((2, 0, 2), (14, 3, 14), "#metal", faces=("north", "south", "east", "west", "down"), cull=True),
           el((2, 0, 2), (14, 3, 14), "#foot", faces=("up",)),
           el((5, 3, 5), (11, 13, 11), "#metal", faces=("north", "south", "east", "west")),
           el((4.95, 3, 4.95), (11.05, 13, 11.05), "#gauge", emit=15, faces=("north", "south", "east", "west")),
           el((3, 13, 3), (13, 15, 13), "#metal", faces=("north", "south", "east", "west", "down")),
           el((3, 13, 3), (13, 15, 13), "#top", faces=("up",)),
           el((3, 15.01, 3), (13, 15.01, 13), "#ring", emit=15, faces=("up",))]
    m = model(i, texs, els)
    blockstate(i, {"variants": {"": {"model": m}}})
    item(i, m)
    loot(i)
    tag("block", "mineable/pickaxe", i)
    shaped(i, [" M ", " C ", "SSS"], {"M": MATERIAL[t], "C": f"{MOD}:{ids(t)['chiseled']}",
                                      "S": f"{MOD}:{ids(t)['polished_slab']}"}, i)


# ---------------------------------------------------------------- vanilla templates (blockstate shapes we copy)
VANILLA = {}


def load_vanilla():
    """The vanilla blockstates we rename models in, read from the game jar moddev unpacked (not shipped, not copied)."""
    import zipfile
    jar = os.path.join(HERE, "..", "build", "moddev", "artifacts")
    jar = next(os.path.join(jar, f) for f in os.listdir(jar) if f.startswith("minecraft-patched") and f.endswith(
        ".jar") and "sources" not in f and "merged" not in f)
    out = os.path.join(HERE, "..", "build", "deco-vanilla")
    os.makedirs(out, exist_ok=True)
    with zipfile.ZipFile(jar) as z:
        for n in ("oak_stairs", "stone_brick_wall", "oak_fence", "oak_fence_gate"):
            p = os.path.join(out, n + ".json")
            with open(p, "wb") as f:
                f.write(z.read(f"assets/minecraft/blockstates/{n}.json"))
            VANILLA[n] = p


def write_tags():
    for (kind, name), values in TAGS.items():
        path = os.path.join(D, "minecraft", "tags", kind, name + ".json")
        data = {"values": []}
        if os.path.exists(path):
            with open(path, encoding="utf-8") as f:
                data = json.load(f)
        have = {v["id"] if isinstance(v, dict) else v for v in data["values"]}
        for v in values:
            if v not in have:
                data["values"].append({"id": v, "required": False})
        write_json(path, data)


def write_lang():
    path = os.path.join(A, "lang", "en_us.json")
    with open(path, encoding="utf-8") as f:
        text = f.read()
    lang = json.loads(text)
    assert json.dumps(lang, indent=2, ensure_ascii=False) + "\n" == text, "en_us.json layout changed: update write_lang"
    for t in TIERS:
        for fam, id_ in ids(t).items():
            lang[f"block.{MOD}.{id_}"] = names(t)[fam]
    lang[f"tooltip.{MOD}.deco.light"] = "Glows like a torch. A redstone signal turns it off."
    lang[f"tooltip.{MOD}.deco.lamp"] = "Lights up with a redstone signal."
    lang[f"tooltip.{MOD}.deco.inv_light"] = "Dark until it gets a redstone signal, then glows like a torch."
    lang[f"tooltip.{MOD}.deco.inv_lamp"] = "Lit until it gets a redstone signal, which turns it off."
    lang[f"tooltip.{MOD}.deco.trim"] = "Place on floors, walls or ceilings. Joins up with the trim next to it."
    lang[f"tooltip.{MOD}.deco.pedestal"] = "Use with an item to show it. Use with an empty hand to take it back."
    # JEI Information pages, one per family (compat/JeiInfo.family: the building set shares "deco_stone")
    info = {
        "deco_stone": "Decorative stone in the four tier colours. Polished stone is the base: make bricks, tiles, chiseled stone, stairs and slabs from it in the crafting grid or the stonecutter.",
        "crystal_wall": "A decorative wall with a glowing crystal on each post. Gives light 7.",
        "crystal_fence": "A heavy stone fence with glowing crystal bands. Gives light 7.",
        "crystal_fence_gate": "A stone fence gate. Opens and closes like a wooden one.",
        "rift_rune_stone": "Stone with glowing Rift veins and a slow pulse. Gives light 6.",
        "energy_trim": "A thin glowing strip for floors, walls and ceilings. Strips on the same face join up. You can walk through it.",
        "crystal_light": "A crystal cluster that glows like a torch (light 14). Place it on any face. A redstone signal turns it off.",
        "rift_lamp": "Works like a Redstone Lamp: light 15 while it gets a redstone signal.",
        "inverted_crystal_light": "A Crystal Light the other way round: dark until it gets a redstone signal, then light 14. Craft a Crystal Light with a Redstone Torch; craft it alone to turn it back.",
        "inverted_rift_lamp": "A Rift Lamp the other way round: light 15 until it gets a redstone signal. Craft a Rift Lamp with a Redstone Torch; craft it alone to turn it back.",
        "crystal_lantern": "A crystal lantern (light 15). Stands on a block or hangs under one.",
        "trophy_pedestal": "Shows one item floating over it. Use it with an item to put the item on, with an empty hand to take it back. A comparator reads 15 while it holds something.",
    }
    for fam, text in info.items():
        lang[f"jei.{MOD}.info.{fam}"] = text
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write(json.dumps(lang, indent=2, ensure_ascii=False) + "\n")


if __name__ == "__main__":
    _check_rotate()
    load_vanilla()
    for t in TIERS:
        building(t)
        rune(t)
        trim(t)
        light(t)
        lamp(t)
        lantern(t)
        fences(t)
        pedestal(t)
    write_tags()
    write_lang()
    print("wrote %d files" % len(written))
