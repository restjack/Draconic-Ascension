"""Decorative blocks (issue #67): every asset and data file for the `decorative` feature.

Usage: python -I tools/make_deco_blocks.py [--scale N]
--scale N (N > 1; #78): only the textures, drawn at N times the size by tools/deco_hd.py into the HD pack source
(src/hdpack for 32x, src/hdpack64 for 64x), then make_deco_connect.py --scale N cuts the joined pieces from them.
No Pillow needed then. Without it (16x):
Writes, under src/main/resources:
  assets/draconicascension/textures/block/deco/*.png (+ .mcmeta for the animated ones)
  assets/draconicascension/models/block/deco/*.json, blockstates/*.json, items/*.json
  data/draconicascension/loot_table/blocks/*.json, data/draconicascension/recipe/deco/*.json
  data/minecraft/tags/block/{mineable/pickaxe,impermeable,walls,fences,fence_gates,doors,trapdoors,stairs,slabs}.json (entries added)
  data/minecraft/tags/item/{walls,fences,fence_gates,doors,trapdoors,stairs,slabs}.json (entries added)
  assets/draconicascension/lang/en_us.json (missing names added; existing text is kept)

The textures are the designs the owner picked from docs/mockups/deco-*.html (2026-12-06), drawn by the same functions as
tools/make_deco_mockups.py: building set C, rune stone C, energy trim B, crystal light B (cluster), rift lamp B,
crystal lantern C, crystal fence/gate/wall C, trophy pedestal C. All our own art.

Block ids must match dev.restjack.draconicascension.deco.Deco (DecoFilesTest checks every one).
"""
import json
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import hdkit as H  # noqa: E402  (#78: --scale, and PIL imports work without Pillow)
from PIL import Image  # noqa: E402
import make_deco_mockups as M  # noqa: E402
import model_faces as MF  # noqa: E402
import make_deco_pillars as P  # noqa: E402  (#355)
import make_deco_glyphs as G  # noqa: E402  (#356)
import make_deco_statues as S  # noqa: E402  (#372)
import make_deco_pipes as PP  # noqa: E402  (#373)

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
        "polished_wall": f"polished_{t}_stone_wall", "brick_wall": f"{t}_stone_brick_wall",
        "tile_wall": f"{t}_stone_tile_wall", "chiseled_wall": f"chiseled_{t}_stone_wall",  # #354
        "pillar": f"{t}_stone_pillar", "capital": f"{t}_stone_capital",  # #355
        "base": f"{t}_stone_base",  # #364
        "glyph": f"{t}_stone_glyph_tile",  # #356
        "wall": f"{t}_crystal_wall", "fence": f"{t}_crystal_fence", "gate": f"{t}_crystal_fence_gate",
        "rune": f"{t}_rift_rune_stone", "trim": f"{t}_energy_trim", "pipe": f"{t}_decorative_pipe", "light": f"{t}_crystal_light",
        "inv_light": f"{t}_inverted_crystal_light", "lamp": f"{t}_rift_lamp", "inv_lamp": f"{t}_inverted_rift_lamp",
        "lantern": f"{t}_crystal_lantern", "pedestal": f"{t}_trophy_pedestal", "door": f"{t}_crystal_door",
        "trapdoor": f"{t}_crystal_trapdoor",
        "glass": f"{t}_crystal_glass", "tinted_glass": f"{t}_tinted_crystal_glass",  # #371
        "clear_glass": f"{t}_clear_crystal_glass",  # #378
        "bust": f"{t}_dragon_bust", "head": f"{t}_dragon_head",  # #372
    }


def names(t):
    T = t.title()
    return {
        "polished": f"Polished {T} Stone", "bricks": f"{T} Stone Bricks", "tiles": f"{T} Stone Tiles",
        "chiseled": f"Chiseled {T} Stone", "polished_stairs": f"Polished {T} Stone Stairs",
        "polished_slab": f"Polished {T} Stone Slab", "brick_stairs": f"{T} Stone Brick Stairs",
        "brick_slab": f"{T} Stone Brick Slab", "tile_stairs": f"{T} Stone Tile Stairs", "tile_slab": f"{T} Stone Tile Slab",
        "polished_wall": f"Polished {T} Stone Wall", "brick_wall": f"{T} Stone Brick Wall", "tile_wall": f"{T} Stone Tile Wall",
        "chiseled_wall": f"Chiseled {T} Stone Wall", "pillar": f"{T} Stone Pillar", "capital": f"{T} Stone Capital",
        "base": f"{T} Stone Base",
        "glyph": f"{T} Glyph Tile",
        "wall": f"{T} Crystal Wall", "fence": f"{T} Crystal Fence", "gate": f"{T} Crystal Fence Gate",
        "rune": f"{T} Rift Rune Stone", "trim": f"{T} Energy Trim", "pipe": f"{T} Decorative Pipe", "light": f"{T} Crystal Light",
        "inv_light": f"Inverted {T} Crystal Light", "lamp": f"{T} Rift Lamp", "inv_lamp": f"Inverted {T} Rift Lamp",
        "lantern": f"{T} Crystal Lantern", "pedestal": f"{T} Trophy Pedestal", "door": f"{T} Crystal Door",
        "trapdoor": f"{T} Crystal Trapdoor",
        "glass": f"{T} Crystal Glass", "tinted_glass": f"Tinted {T} Crystal Glass",
        "clear_glass": f"Clear {T} Crystal Glass",
        "bust": f"{T} Dragon Bust", "head": f"{T} Dragon Head",
    }


# ---------------------------------------------------------------- writing helpers
written = []


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")
    written.append(path)


def save_png(img, name, frames=None, frametime=3, interpolate=False):
    path = os.path.join(A, "textures", TEX, name + ".png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    if frames:
        strip = Image.new("RGBA", (16, 16 * len(frames)))
        for i, f in enumerate(frames):
            strip.paste(f, (0, 16 * i))
        img = strip
        with open(path + ".mcmeta", "w", encoding="utf-8", newline="\n") as f:
            anim = {"frametime": frametime}
            if interpolate:
                anim["interpolate"] = True  # the game blends each frame into the next: a smooth fade
            json.dump({"animation": anim}, f, indent=2)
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
        data["elements"] = MF.fix_overlaps(elements)  # no coplanar faces that flicker (ModelOverlapTest)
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
        stone_wall(i[fam + "_wall"], full)
    stone_wall(i["chiseled_wall"], tex["chiseled"])  # #354: one texture on every face, so the same for the sides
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
        shaped(i[fam + "_wall"], ["XXX", "XXX"], {"X": b}, i[fam + "_wall"], 6)  # #354
        cut(i[base], i[fam + "_wall"])
    shaped(i["chiseled_wall"], ["XXX", "XXX"], {"X": f"{MOD}:{i['chiseled']}"}, i["chiseled_wall"], 6)
    cut(i["chiseled"], i["chiseled_wall"])
    # #354: 6 bricks in two rows make the plain Stone Brick Wall now, so the Crystal Wall takes an Amethyst Shard
    shaped(i["wall"], ["XAX", "XXX"], {"X": f"{MOD}:{i['bricks']}", "A": "minecraft:amethyst_shard"}, i["wall"], 6)
    cut(i["bricks"], i["wall"])
    for k in ("bricks", "tiles", "chiseled", "polished_stairs", "brick_stairs", "tile_stairs", "brick_wall", "tile_wall", "chiseled_wall", "wall"):
        cut(i["polished"], i[k])
    for k in ("polished_slab", "brick_slab", "tile_slab"):
        cut(i["polished"], i[k], 2)


def pillars(t):
    """#355: the Stone Pillar (any axis; a run gets a cap at each end) and the Stone Capital (a full block whose look
    flares out past it on each open side); #364: the Stone Base, the capital upside down. Textures and elements from
    tools/make_deco_pillars.py."""
    i = ids(t)
    tex = {}
    for k, c in P.textures(t, 1).items():
        path = os.path.join(A, "textures", TEX, f"{k}_{t}.png")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        c.save(path)
        written.append(path)
        tex[k] = f"{MOD}:{TEX}{k}_{t}"
    pid = i["pillar"]
    texs = {"side": tex["pillar_side"], "cap": tex["pillar_cap"], "end": tex["pillar_end"], "particle": tex["pillar_side"]}
    ms = {part: model(f"{pid}_{part}", texs, P.pillar_elements(part)) for part in PILLAR_PARTS}
    # the standing model turned like a log, so its top (+y) ends at the positive end of the axis (east, south)
    turn = {"x": {"x": 90, "y": 90}, "y": {}, "z": {"x": 270}}
    blockstate(pid, {"variants": {f"axis={axis},part={part}": {"model": ms[part], **turn[axis]}
                                  for axis in ("x", "y", "z") for part in PILLAR_PARTS}})
    item(pid, ms["single"])
    loot(pid)
    tag("block", "mineable/pickaxe", pid)

    cid = i["capital"]
    ctex = {"side": tex["capital_side"], "top": tex["capital_top"], "end": tex["pillar_end"], "particle": tex["capital_side"]}
    flared(cid, ctex, False, P.BANDS)
    # #364: the base, the capital upside down (its own sides, the same top and pillar end)
    bid = i["base"]
    flared(bid, {**ctex, "side": tex["base_side"], "particle": tex["base_side"]}, True, P.BASE_BANDS)

    polished, slab = f"{MOD}:{i['polished']}", f"{MOD}:{i['polished_slab']}"
    shaped(pid, ["P", "P"], {"P": polished}, pid, 2)
    cut(i["polished"], pid)
    shaped(cid, ["SSS", " P "], {"S": slab, "P": f"{MOD}:{pid}"}, cid, 2)
    cut(i["polished"], cid)
    shaped(bid, [" P ", "SSS"], {"S": slab, "P": f"{MOD}:{pid}"}, bid, 2)  # #364: the capital's recipe upside down
    cut(i["polished"], bid)


def flared(id_, tex, base, bands):
    """#355 / #364: a capital or base: the full-block core always, the overhang on each open side (false), a corner
    where two open sides meet; the item shows every part."""
    core = model(id_, tex, P.core(base))
    side = model(id_ + "_overhang", tex, P.overhang("north", bands))
    corner = model(id_ + "_corner", tex, P.corner("north", "west", bands))
    full = model(id_ + "_inventory", tex, P.core(base) + [e for s_ in P.SIDES for e in P.overhang(s_, bands)]
                 + [e for a, b in P.CORNERS for e in P.corner(a, b, bands)])
    turn_y = {"north": 0, "east": 90, "south": 180, "west": 270}
    parts = [{"apply": {"model": core}}]
    for s_ in P.SIDES:
        parts.append({"when": {s_: "false"}, "apply": {"model": side, **({"y": turn_y[s_]} if turn_y[s_] else {})}})
    for (a, b), y in zip(P.CORNERS, (0, 90, 180, 270)):  # the north-west corner turned to each corner
        parts.append({"when": {a: "false", b: "false"}, "apply": {"model": corner, **({"y": y} if y else {})}})
    blockstate(id_, {"multipart": parts})
    item(id_, full)
    loot(id_)
    tag("block", "mineable/pickaxe", id_)


PILLAR_PARTS = ("single", "bottom", "middle", "top")  # StonePillarBlock.Part


def glyphs(t):
    """#356: the Glyph Tile: a full floor block (Polished Stone sides) whose top shows one of six carved runes. A glow
    overlay (tint index 0, light 15, no shade) over the rune shows while it gets a signal (power 1-15) or is stepped on;
    the client tints it darker for a weak signal (GlyphTileBlock.glowTint). Textures from tools/make_deco_glyphs.py."""
    i = ids(t)
    gid = i["glyph"]
    G.save_tier(t, 1)
    polished = f"{MOD}:{TEX}polished_{t}"
    lit = {"OR": [{"pressed": "true"}, {"power": "|".join(str(p) for p in range(1, 16))}]}
    parts = []
    for r, rune in enumerate(G.RUNES):
        base = model(f"{gid}_{rune}", {"top": f"{MOD}:{TEX}glyph_{rune}_{t}", "side": polished, "bottom": polished,
                                       "particle": polished}, parent="minecraft:block/cube_bottom_top")
        glow = model(f"{gid}_{rune}_glow", {"glow": f"{MOD}:{TEX}glyph_glow_{rune}_{t}", "particle": polished},
                     [{"from": [0, 0, 0], "to": [16, 16, 16], "shade": False, "light_emission": 15,
                       "faces": {"up": {"uv": [0, 0, 16, 16], "texture": "#glow", "cullface": "up", "tintindex": 0}}}],
                     extra={"ambientocclusion": False})
        parts.append({"when": {"rune": str(r)}, "apply": {"model": base}})
        parts.append({"when": {"AND": [{"rune": str(r)}, lit]}, "apply": {"model": glow}})
        if r == 0:
            item(gid, base)
    blockstate(gid, {"multipart": parts})
    loot(gid)
    tag("block", "mineable/pickaxe", gid)
    shaped(gid, [" P ", "PRP", " P "], {"P": f"{MOD}:{i['polished']}", "R": "minecraft:redstone"}, gid, 4)


def stone_wall(id_, texture):
    """#354: a plain wall of one building set: vanilla's wall models and states with the set's own texture."""
    post = model(id_ + "_post", {"wall": texture}, parent="minecraft:block/template_wall_post")
    side = model(id_ + "_side", {"wall": texture}, parent="minecraft:block/template_wall_side")
    tall = model(id_ + "_side_tall", {"wall": texture}, parent="minecraft:block/template_wall_side_tall")
    inv = model(id_ + "_inventory", {"wall": texture}, parent="minecraft:block/wall_inventory")
    van = json.load(open(VANILLA["stone_brick_wall"]))
    for part in van["multipart"]:
        part["apply"]["model"] = {"minecraft:block/stone_brick_wall_post": post, "minecraft:block/stone_brick_wall_side": side,
                                  "minecraft:block/stone_brick_wall_side_tall": tall}[part["apply"]["model"]]
    blockstate(id_, van)
    item(id_, inv)
    loot(id_)
    tag("block", "mineable/pickaxe", id_), tag("block", "walls", id_), tag("item", "walls", id_)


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
    trim_corners(i, texs)
    inv = model(i + "_inventory", texs, [el((4, 0, 0), (12, 2, 16), "#base"), el((7, 2, 0), (9, 2.25, 16), "#flow", emit=15, faces=glow_faces)])
    item(i, inv)
    loot(i)
    tag("block", "mineable/pickaxe", i)
    shaped(i, ["GMG", "SRS"], {"G": "minecraft:glass_pane", "M": MATERIAL[t], "S": f"{MOD}:{ids(t)['polished_slab']}",
                               "R": "minecraft:redstone"}, i, 16)


def elu(frm, to, tex, uvs, emit=0):
    """One model element with the given UV per face ({face: [u1, v1, u2, v2]}); faces left out are not drawn."""
    e = {"from": list(frm), "to": list(to), "faces": {f: {"uv": [round(v, 3) for v in uv], "texture": tex} for f, uv in uvs.items()}}
    if emit:
        e["light_emission"] = emit
    return e


# The floor model's side -> (x, z) of a point given for the south side: south is +z; the others turn it about the centre
TURN = {"south": lambda x, z: (x, z), "north": lambda x, z: (16 - x, 16 - z),
        "east": lambda x, z: (z, 16 - x), "west": lambda x, z: (16 - z, x)}
# The face a south-side face becomes on the other sides (same turn)
FACE_TURN = {"south": {}, "north": {"north": "south", "south": "north", "west": "east", "east": "west"},
             "east": {"south": "east", "east": "north", "north": "west", "west": "south"},
             "west": {"south": "west", "west": "north", "north": "east", "east": "south"}}


def turned(side, els):
    """Elements drawn for the south side, turned onto `side` about the block's up axis. Side faces keep their UVs (they
    turn with their face); top and bottom faces take the turned spot of the texture, which is the same design because the
    trim's plate and flow are plus-shaped."""
    out = []
    for e in els:
        (x1, z1), (x2, z2) = TURN[side](e["from"][0], e["from"][2]), TURN[side](e["to"][0], e["to"][2])
        n = {"from": [round(min(x1, x2), 4), e["from"][1], round(min(z1, z2), 4)],
             "to": [round(max(x1, x2), 4), e["to"][1], round(max(z1, z2), 4)],
             "faces": {FACE_TURN[side].get(f, f): face for f, face in e["faces"].items()}}
        for f in ("up", "down"):  # top and bottom: the same spot of the plus-shaped (turn-symmetric) texture, turned
            if f in n["faces"]:
                u1, v1, u2, v2 = n["faces"][f]["uv"]
                pts = [TURN[side](u, v if f == "up" else 16 - v) for u, v in ((u1, v1), (u2, v2))]
                us = [p[0] for p in pts]
                vs = [p[1] if f == "up" else 16 - p[1] for p in pts]
                n["faces"][f] = dict(n["faces"][f], uv=[round(min(us), 3), round(min(vs), 3), round(max(us), 3), round(max(vs), 3)])
        if "light_emission" in e:
            n["light_emission"] = e["light_emission"]
        out.append(n)
    return out


def trim_bend():
    """#295: the inside-corner bend for the south side of the floor model: the 8 px plate climbs the wall at that side
    from the arm (2 px) to the top of the block, the glowing line runs up its face. The plate reuses the trim plate's
    arm rows (12..15 and 0..3, no centre node), the line the flow's outer half (packets run away from the floor)."""
    els = []
    for y1, y2, v in ((2, 6, 12), (6, 10, 0), (10, 14, 12), (14, 16, 0)):
        vb = v + (y2 - y1)
        uvs = {"north": [4, v, 12, vb], "south": [4, v, 12, vb], "west": [14, v, 16, vb], "east": [0, v, 2, vb]}
        if y2 == 16:
            uvs["up"] = [4, 14, 12, 16]
        els.append(elu((4, y1, 14), (12, y2, 16), "#base", uvs))
    for y1, y2 in ((2.25, 9.125), (9.125, 16)):
        els.append(elu((7, y1, 13.75), (9, y2, 14), "#flow", {"north": [7, 16, 9, 9.125], "west": [7, 16, 7.25, 9.125],
                                                              "east": [8.75, 16, 9, 9.125]}, emit=15))
    return els


def trim_cap():
    """#312: the outside-corner cap for the south side of the floor model: the plate and its line carry on 2 px past
    the block edge, over the end of the trim on the block's side, and the line turns down its outer face to meet that
    trim's line. Only one trim of the corner draws it (TrimJoin.cap)."""
    return [elu((4, 0, 16), (12, 2, 18), "#base", {"up": [4, 12, 12, 14], "south": [4, 14, 12, 16], "west": [14, 14, 16, 16],
                                                   "east": [0, 14, 2, 16]}),
            elu((7, 2, 16), (9, 2.25, 18.25), "#flow", {"up": [7, 13.75, 9, 16], "south": [7, 15.75, 9, 16],
                                                        "west": [13.75, 15.75, 16, 16], "east": [0, 15.75, 2.25, 16]}, emit=15),
            elu((7, 0, 18), (9, 2, 18.25), "#flow", {"south": [7, 14, 9, 16], "west": [7, 14, 7.25, 16],
                                                     "east": [8.75, 14, 9, 16]}, emit=15)]


def trim_corners(i, texs):
    """The corner pieces TrimCornerModel adds (turned per facing like the multipart): per floor-model side the bend
    (#295) and the cap (#312). The plain arm it adds with them is the multipart's own arm model."""
    for side in ("north", "south", "west", "east"):
        model(f"{i}_bend_{side}", texs, turned(side, trim_bend()))
        model(f"{i}_cap_{side}", texs, turned(side, trim_cap()))


# ---------------------------------------------------------------- crystal light shapes (round 3, 2026-12-06)
# One crystal light per tier (and its hidden old inverted twin, #129) with a `shape` block state property: 8 designs (A-H, from
# docs/mockups/deco-lights-v2.html) and the 28 crystal forms (docs/mockups/deco-light-forms.html). The owner picked
# "build them all", sneak + use to pick a shape; cube is the default. Keys must match deco/LightShapes.java.
def light_shapes():
    import make_deco_lights_v2 as V
    import make_deco_light_forms as F
    keys = ["socket_spire", "caged_crystal", "flush_lens", "floating_crystal", "shard_ring", "io_octahedron", "io_prism", "io_cluster"]
    out = [(k, f"{d[0]}: {d[1]}", d[2]) for k, d in zip(keys, V.DESIGNS)]
    for n, (name, _blurb, make) in enumerate(F.FORMS, 1):
        out.append((name.replace(" ", "_"), f"{n}. {name.title()}", (lambda m=make: V.io_mount() + m())))
    return out


SHAPES = None
DEFAULT_SHAPE = "cube"


def _round(v):
    if isinstance(v, float):
        r = round(v, 3)
        return int(r) if r == int(r) else r
    if isinstance(v, list):
        return [_round(x) for x in v]
    if isinstance(v, dict):
        return {k: _round(x) for k, x in v.items()}
    return v


def shape_models():
    """Shared parent models, two per shape: lit (crystal elements emit light 15) and off. Textures are variables."""
    global SHAPES
    SHAPES = light_shapes()
    for key, _name, make in SHAPES:
        els = MF.fix_overlaps(_round(make()))
        for state in ("", "_off"):
            out = []
            for e in els:
                e = json.loads(json.dumps(e))
                if state:
                    e.pop("light_emission", None)
                out.append(e)
            write_json(os.path.join(A, "models", TEX, "light", key + state + ".json"),
                       {"parent": "minecraft:block/block", "ambientocclusion": False, "textures": {"particle": "#crystal"}, "elements": out})


def light(t):
    import make_deco_lights_v2 as V
    if SHAPES is None:
        shape_models()
    rainbow = t == RAINBOW
    i = (RAINBOW_IDS if rainbow else ids(t))["light"]
    tex = {}
    for state, lit in (("", True), ("_off", False)):
        imgs = V.textures(TIERS[0] if rainbow else t, lit)  # rainbow: only its metal (no tier colour) is used
        tex[state] = {k: save_png(imgs[k], f"light/{k}_{t}{state}") for k in ("crystal", "crystal_top", "accent", "plinth")}             if not rainbow else rainbow_textures(V, state, lit)
        tex[state]["metal"] = save_png(imgs["metal"], "light/metal")
        tex[state]["graphite"] = save_png(M.noise(M.GRAPH, "pl"), "graphite")
    children = {}
    for key, _name, _make in SHAPES:
        for state in ("", "_off"):
            children[key + state] = model(f"light/{t}/{key}{state}", dict(tex[state]), parent=f"{MOD}:{TEX}light/{key}{state}")

    def states():
        # #129: lit or dark by the redstone mode and the signal (powered), see LightMode
        variants = {}
        for n, (key, _name, _make) in enumerate(SHAPES):
            for facing, rot in FACING_ROT.items():
                lit = {"model": children[key], **rot}
                off = {"model": children[key + "_off"], **rot}
                for k, m in mode_states(f"facing={facing}", lit, off, "powered").items():
                    variants[k + f",shape={n}"] = m
        return {"variants": variants}

    def item_def(id_, dark):
        cases = [{"when": str(n), "model": {"type": "minecraft:model", "model": children[key + ("_off" if dark else "")]}}
                 for n, (key, _name, _make) in enumerate(SHAPES)]
        write_json(os.path.join(A, "items", id_ + ".json"), {"model": {
            "type": "minecraft:select", "property": "minecraft:block_state", "block_state_property": "shape", "cases": cases,
            "fallback": {"type": "minecraft:model", "model": children[DEFAULT_SHAPE + ("_off" if dark else "")]}}})

    blockstate(i, states())
    item_def(i, False)
    shape_loot(i)
    mode_loot(i, "without_signal")
    tag("block", "mineable/pickaxe", i)
    if rainbow:  # one light of each tier makes four rainbow ones
        shapeless(i, [f"{MOD}:{ids(x)['light']}" for x in TIERS], i, 4)
    else:
        shaped(i, [" A ", "AMA", " S "], {"A": "minecraft:amethyst_shard", "M": MATERIAL[t], "S": f"{MOD}:{ids(t)['polished_slab']}"}, i, 4)
    # the old inverted light (#129): a hidden block of the same class, With signal; its item keeps the dark look.
    # #552: placed ones become the plain light on chunk load, so its blockstate is one look (the dark cube), not 1,000+
    v = (RAINBOW_IDS if rainbow else ids(t))["inv_light"]
    blockstate(v, retired_state(children[DEFAULT_SHAPE + "_off"]))
    hidden(v, None)
    item_def(v, True)
    shape_loot(v)


RAINBOW = "rainbow"
RAINBOW_IDS = {"light": "rainbow_crystal_light", "inv_light": "rainbow_inverted_crystal_light"}  # DecoIds.rainbowIds()
HUES = 12        # frames: one per 30 degrees of hue
HUE_TICKS = 80   # four seconds per frame, blended (interpolate): a 48 second cycle, slow enough to barely notice


def rainbow_textures(V, state, lit):
    """The light textures, once per hue, as interpolated animations: the colour fades from one hue into the next."""
    import colorsys
    frames = {k: [] for k in ("crystal", "crystal_top", "accent", "plinth")}
    for n in range(HUES):
        M.TIERS[RAINBOW] = tuple(round(c * 255) for c in colorsys.hsv_to_rgb(n / HUES, 0.7, 1.0))
        imgs = V.textures(RAINBOW, lit)
        for k in frames:
            frames[k].append(imgs[k])
    del M.TIERS[RAINBOW]
    return {k: save_png(None, f"light/{k}_{RAINBOW}{state}", frames=f, frametime=HUE_TICKS, interpolate=True) for k, f in frames.items()}


def shape_loot(id_):
    """Like loot(), but the dropped item keeps the light's shape (copy_state into the block_state component)."""
    loot(id_)
    path = os.path.join(D, MOD, "loot_table", "blocks", id_ + ".json")
    with open(path, encoding="utf-8") as f:
        data = json.load(f)
    data["pools"][0]["entries"][0]["functions"] = [{"function": "minecraft:copy_state", "block": f"{MOD}:{id_}", "properties": ["shape"]}]
    write_json(path, data)


def retired_state(model_ref):
    """#552: the blockstate of a retired hidden block that LoadMigrations swaps on chunk load: one look for every state."""
    return {"variants": {"": {"model": model_ref}}}


def hidden(v, item_model):
    """Files of an old inverted block, hidden since #129: item (unless None: written by the caller), loot, tag. No recipe."""
    if item_model:
        item(v, item_model)
    loot(v)
    tag("block", "mineable/pickaxe", v)


MODES = ("always_on", "with_signal", "without_signal")  # LightMode / RedstoneControl.LIGHT


def mode_states(keys, lit, off, signal):
    """#129: blockstate variants for every redstone mode; `keys` are the other properties, `signal` the "gets a signal" one."""
    out = {}
    pre = keys + "," if keys else ""
    out[f"{pre}mode=always_on"] = lit
    for m in ("with_signal", "without_signal"):
        for s in ("false", "true"):
            out[f"{pre}mode={m},{signal}={s}"] = lit if (s == "true") == (m == "with_signal") else off
    return out


def mode_item(id_, default, lit, off):
    """#222: the item shows the look it places with no signal: its own mode (block_state component), else `default`."""
    look = {m: {"type": "minecraft:model", "model": off if m == "with_signal" else lit} for m in MODES}
    write_json(os.path.join(A, "items", id_ + ".json"), {"model": {
        "type": "minecraft:select", "property": "minecraft:block_state", "block_state_property": "mode",
        "cases": [{"when": m, "model": look[m]} for m in MODES], "fallback": look[default]}})


def mode_loot(id_, default):
    """#129: the dropped item keeps a redstone mode that is not the block's default (so plain ones still stack)."""
    path = os.path.join(D, MOD, "loot_table", "blocks", id_ + ".json")
    with open(path, encoding="utf-8") as f:
        data = json.load(f)
    entry = data["pools"][0]["entries"][0]
    entry["functions"] = entry.get("functions", []) + [{
        "function": "minecraft:copy_state", "block": f"{MOD}:{id_}", "properties": ["mode"],
        "conditions": [{"condition": "minecraft:inverted", "term": {
            "condition": "minecraft:block_state_property", "block": f"{MOD}:{id_}", "properties": {"mode": default}}}]}]
    write_json(path, data)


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
    states = {"variants": mode_states("", {"model": lit}, {"model": unlit}, "lit")}  # LIT still means "gets a signal"
    blockstate(i, states)
    mode_item(i, "with_signal", lit, unlit)  # placed with no signal it is off, unless the item keeps another mode
    loot(i)
    mode_loot(i, "with_signal")
    tag("block", "mineable/pickaxe", i)
    shapeless(i, ["minecraft:redstone_lamp", MATERIAL[t]], i)
    # the old inverted lamp (#129): a hidden block of the same class, Without signal; its item keeps the lit look
    v = ids(t)["inv_lamp"]
    blockstate(v, retired_state(lit))  # #552: one look (lit, as it was with no signal); make_deco_connect writes the same
    hidden(v, None)
    mode_item(v, "without_signal", lit, unlit)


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

    def els(dy, emit=15):
        return [el((5, dy, 5), (11, dy + 2, 11), "#metal", oy=-dy), el((6, dy + 2, 6), (10, dy + 10, 10), "#glass", emit=emit, oy=-dy),
                el((5, dy + 10, 5), (11, dy + 12, 11), "#metal", oy=-dy), el((7, dy + 12, 7), (9, dy + 14, 9), "#gem", emit=emit, oy=-dy)]
    texs = {"metal": gr, "glass": col, "gem": g, "chain": chain, "particle": gr}
    chain_el = [el((7.5, 15, 7.5), (8.5, 16, 8.5), "#chain")]
    standing = model(i, texs, els(0))
    hanging = model(i + "_hanging", texs, els(1) + chain_el)
    # #129: dark while its redstone mode says off: the same model, nothing emits light
    standing_off = model(i + "_off", texs, els(0, None))
    hanging_off = model(i + "_hanging_off", texs, els(1, None) + chain_el)
    variants = {}
    for h, m, off in (("false", standing, standing_off), ("true", hanging, hanging_off)):
        variants.update(mode_states(f"hanging={h}", {"model": m}, {"model": off}, "powered"))
    blockstate(i, {"variants": variants})
    item(i, standing)
    loot(i)
    mode_loot(i, "always_on")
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
            el((2, 2 + dy, 7), (14, 14 + dy, 9), "#gate", oy=-dy),  # between the end posts: no shared top face
            el((-0.01, 2 + dy, 6.99), (2, 14 + dy, 9.01), "#top", oy=-dy), el((14, 2 + dy, 6.99), (16.01, 14 + dy, 9.01), "#top", oy=-dy)])
        ms["open" + wall_] = model(gate + wall_ + "_open", texs, [
            el((0, 2 + dy, 7), (2, 14 + dy, 16), "#gate", oy=-dy), el((14, 2 + dy, 7), (16, 14 + dy, 16), "#gate", oy=-dy)])
    for wall_, dy in (("", 0), ("_wall", -3)):  # #311: the pieces of a stack of gates
        for piece in ("bottom", "middle", "top"):
            ms[f"closed{wall_}_{piece}"] = model(f"{gate}{wall_}_{piece}", texs, gate_stack(piece, dy, False))
            ms[f"open{wall_}_{piece}"] = model(f"{gate}{wall_}_open_{piece}", texs, gate_stack(piece, dy, True))
    van = json.load(open(VANILLA["oak_fence_gate"]))
    variants = {}
    for key, v in van["variants"].items():
        m = v["model"].split("/")[-1].replace("oak_fence_gate", "")
        base = ("open" if m.endswith("_open") else "closed") + ("_wall" if "_wall" in m else "")
        for down in ("false", "true"):
            for up in ("false", "true"):
                piece = {("false", "false"): "", ("false", "true"): "_bottom", ("true", "true"): "_middle", ("true", "false"): "_top"}[(down, up)]
                variants[f"{key},down={down},up={up}"] = dict(v, model=ms[base + piece])
    blockstate(gate, {"variants": variants})
    item(gate, ms["closed"])
    loot(gate)
    tag("block", "mineable/pickaxe", gate), tag("block", "fence_gates", gate), tag("item", "fence_gates", gate)

    P = f"{MOD}:{i['polished']}"
    shaped(fence, ["SAS", "SAS"], {"S": P, "A": "minecraft:amethyst_shard"}, fence, 3)
    shaped(gate, ["ASA", "ASA"], {"S": P, "A": "minecraft:amethyst_shard"}, gate)


# #311: rows of the gate texture (fence_gate_<tier>): a light frame line on row 2, the tier strip on row 8, a dark frame
# line on row 13; rows 9..12 are plain panel. A single gate shows rows 2..13 from y 2 to 14.
GATE_FILL = (9, 13)


def gate_rows(piece, dy):
    """The (y1, y2, v at the top) runs of one gate of a stack, bottom to top, in the gate's own block (dy: -3 in a
    wall). The bottom gate drops its top frame line and reaches the block's top; the top gate drops its bottom line
    and reaches down to the block's bottom; a middle one drops both. The gap is filled with plain panel rows, so the
    stack reads as one gate with no frame line between."""
    lo, hi = 2 + dy, 14 + dy
    body = {"bottom": (lo, hi - 1, 3), "top": (lo + 1, hi, 2), "middle": (lo + 1, hi - 1, 3)}[piece]
    runs = []
    if piece in ("top", "middle"):
        runs += fill_rows(0, body[0])
    runs.append(body)
    if piece in ("bottom", "middle"):
        runs += fill_rows(body[1], 16)
    return runs


def fill_rows(y1, y2):
    """Plain panel rows from y1 to y2, at most 4 at a time (no stretched pixels)."""
    out = []
    while y2 - y1 > 0:
        h = min(GATE_FILL[1] - GATE_FILL[0], y2 - y1)
        out.append((y1, y1 + h, GATE_FILL[0]))
        y1 += h
    return out


def gate_stack(piece, dy, open_):
    """#311: one gate of a stack (bottom, middle or top), closed or open, from the gate texture's own rows (UVs only)."""
    runs = gate_rows(piece, dy)
    top_free, bottom_free = piece == "bottom" or piece == "middle", piece == "top" or piece == "middle"
    els = []

    def panel(x1, z1, x2, z2):
        for n, (y1, y2, v) in enumerate(runs):
            vb = v + (y2 - y1)
            uvs = {"north": [16 - x2, v, 16 - x1, vb], "south": [x1, v, x2, vb], "west": [z1, v, z2, vb], "east": [16 - z2, v, 16 - z1, vb]}
            if n == len(runs) - 1 and not top_free:
                uvs["up"] = [x1, z1, x2, z2]
            if n == 0 and not bottom_free:
                uvs["down"] = [x1, 16 - z2, x2, 16 - z1]
            els.append(elu((x1, y1, z1), (x2, y2, z2), "#gate", uvs))

    if open_:
        panel(0, 7, 2, 16)
        panel(14, 7, 16, 16)
    else:
        panel(2, 7, 14, 9)
        y1 = 0 if bottom_free else 2 + dy
        y2 = 16 if top_free else 14 + dy
        faces = tuple(f for f in FACES if not (f == "up" and top_free) and not (f == "down" and bottom_free))
        els.append(el((-0.01, y1, 6.99), (2, y2, 9.01), "#top", faces=faces, oy=-dy))
        els.append(el((14, y1, 6.99), (16.01, y2, 9.01), "#top", faces=faces, oy=-dy))
    return els


# #298: Crystal Doors. No new textures: the frame is graphite_post, the panel and the tier strip are rows of the gate
# texture (fence_gate_<tier>, see GATE_FILL above), the handle is the tier crystal. The HD packs already have all three.
DOOR_PANEL = (9, 4)  # (v, rows): the plain panel rows of the gate texture
DOOR_STRIP, DOOR_DARK, DOOR_LIGHT = 8, 13, 2  # the strip row, the dark (bottom) and light (top) frame line rows
DOOR_ROWS = {  # (y1, y2, v) panel runs of each half, bottom to top; the strip sits where the halves meet
    "bottom": [(2, 3, DOOR_DARK), (3, 7, 9), (7, 11, 9), (11, 15, 9), (15, 16, DOOR_STRIP)],
    "top": [(0, 1, DOOR_STRIP), (1, 5, 9), (5, 9, 9), (9, 13, 9), (13, 14, DOOR_LIGHT)],
    # #349: one block with a rail at both ends (a trapdoor): a short door, the strip (2 px) across the middle
    "whole": [(2, 3, DOOR_DARK), (3, 7, 9), (7, 8, DOOR_STRIP), (8, 9, DOOR_STRIP), (9, 13, 9), (13, 14, DOOR_LIGHT)],
}


def door_face(half, flip, x1=0.0, x2=3.0, inset=0.5):
    """#298: the frame, panel and strip elements of one door half: a slab from x1 to x2 across the whole block (z 0 to
    16), as vanilla's door models. Frame: 2 px graphite stiles at both z edges and a 2 px rail at the bottom (lower half)
    or top (upper half); the panel between is set `inset` px back on both sides. flip mirrors the panel's u, like
    vanilla's right / left_open door models. Kept apart from the door so the Crystal Trapdoors can reuse it.
    half "whole" (#349): one block framed at both ends, the Crystal Trapdoor's panel."""
    ends = {"bottom": ("down",), "top": ("up",), "whole": ("down", "up")}[half]  # the outer ends; where halves meet is left out
    els = []
    for z1, z2 in ((0, 2), (14, 16)):
        faces = tuple(f for f in FACES if f in ends or f not in ("up", "down"))
        els.append(el((x1, 0, z1), (x2, 16, z2), "#frame", faces=faces, cull=True))
    for edge in ends:
        lower = edge == "down"
        ry = (0, 2) if lower else (14, 16)
        els.append(el((x1, ry[0], 2), (x2, ry[1], 14), "#frame", faces=(edge, "up" if lower else "down", "west", "east"), cull=True))
    for y1, y2, v in DOOR_ROWS[half]:
        vb = v + (y2 - y1)
        normal, mirrored = [2, v, 14, vb], [14, v, 2, vb]
        els.append(elu((x1 + inset, y1, 2), (x2 - inset, y2, 14), "#gate",
                       {"west": mirrored if flip else normal, "east": normal if flip else mirrored}))
    return els


def door_handle(flip, x1=0.0, x2=3.0):
    """The glowing tier crystal handle, through the door, on the side away from the hinge (lower half)."""
    z = 4 if flip else 11
    return [el((x1 - 0.5, 11, z), (x2 + 0.5, 13, z + 1), "#gem", emit=15)]


def doors(t):
    """#298: a Crystal Door per tier: vanilla's iron door blockstate with our models, the door loot (lower half only)."""
    i = ids(t)["door"]
    texs = {"frame": f"{MOD}:{TEX}graphite_post", "gate": f"{MOD}:{TEX}fence_gate_{t}", "gem": f"{MOD}:{TEX}crystal_{t}",
            "particle": f"{MOD}:{TEX}graphite_post"}
    no_ao = {"ambientocclusion": False}
    ms = {}
    for half in ("bottom", "top"):
        for side, flip in (("a", False), ("b", True)):
            els = door_face(half, flip) + (door_handle(flip) if half == "bottom" else [])
            ms[(half, side)] = model(f"{i}_{half}_{side}", texs, els, extra=no_ao)
    item_els = [dict(e, **{"from": [e["from"][0] + 6.5, e["from"][1] + dy, e["from"][2]], "to": [e["to"][0] + 6.5, e["to"][1] + dy, e["to"][2]]})
                for half, dy in (("bottom", 0), ("top", 16)) for e in door_face(half, False) + (door_handle(False) if half == "bottom" else [])]
    for e in item_els:  # the item shows the whole door: no face is culled
        for f in e["faces"].values():
            f.pop("cullface", None)
    item_model = model(f"{i}_item", texs, item_els, extra={"display": {
        "gui": {"rotation": [0, 90, 0], "translation": [0, -4, 0], "scale": [0.5, 0.5, 0.5]},
        "fixed": {"rotation": [0, 90, 0], "translation": [0, -4, 0], "scale": [0.5, 0.5, 0.5]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 1, 0], "scale": [0.25, 0.25, 0.25]},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 0, 0], "scale": [0.3, 0.3, 0.3]},
        "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, -2, 0], "scale": [0.3, 0.3, 0.3]},
        "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, -2, 0], "scale": [0.3, 0.3, 0.3]}}})
    van = json.load(open(VANILLA["iron_door"]))
    variants = {}
    for key, v in van["variants"].items():
        m = v["model"].split("/")[-1].replace("iron_door_", "")  # e.g. bottom_left_open
        half = m.split("_")[0]
        side = "a" if m.endswith("_left") or m.endswith("_right_open") else "b"
        variants[key] = dict(v, model=ms[(half, side)])
    blockstate(i, {"variants": variants})
    item(i, item_model)
    door_loot(i)
    tag("block", "mineable/pickaxe", i), tag("block", "doors", i), tag("item", "doors", i)
    P = f"{MOD}:{ids(t)['polished']}"
    shaped(i, ["SS", "SA", "SS"], {"S": P, "A": "minecraft:amethyst_shard"}, i, 3)


def trapdoors(t):
    """#349: a Crystal Trapdoor per tier, in the door's look: door_face's "whole" panel (frame at both ends, the strip across
    the middle) and a glowing crystal knob in the middle, poking out of both faces. One model, drawn open for facing north
    (a 3 px slab against the south side, like vanilla's open trapdoor); the blockstate turns it shut (x 270 bottom, x 90
    top) and to the facing (y), so every state is the same art. Vanilla's iron trapdoor states and plain loot."""
    i = ids(t)["trapdoor"]
    texs = {"frame": f"{MOD}:{TEX}graphite_post", "gate": f"{MOD}:{TEX}fence_gate_{t}", "gem": f"{MOD}:{TEX}crystal_{t}",
            "particle": f"{MOD}:{TEX}graphite_post"}
    # drawn as a door slab (x 0 to 3), then turned so x 0..3 becomes z 13..16; the cullfaces turn with their faces
    els = turned("east", door_face("whole", False) + [el((-0.5, 7, 7), (3.5, 9, 9), "#gem", emit=15)])
    for e in els:
        for f in e["faces"].values():
            if "cullface" in f:
                f["cullface"] = FACE_TURN["east"].get(f["cullface"], f["cullface"])
    m = model(i, texs, els, extra={"ambientocclusion": False})
    item_els = [dict(e, faces={k: {a: b for a, b in f.items() if a != "cullface"} for k, f in e["faces"].items()}) for e in els]
    flat = [90, 0, 0]  # the item shows it shut, like vanilla's trapdoor item: the open model turned flat (NeoForge right_rotation)
    item_model = model(f"{i}_item", texs, item_els, extra={"ambientocclusion": False, "display": {
        "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625], "right_rotation": flat},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25], "right_rotation": flat},
        "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5], "right_rotation": flat},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 2], "scale": [0.375, 0.375, 0.375], "right_rotation": flat},
        "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 4.2, 0], "scale": [0.4, 0.4, 0.4], "right_rotation": flat},
        "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 4.2, 0], "scale": [0.4, 0.4, 0.4], "right_rotation": flat}}})
    van = json.load(open(VANILLA["iron_trapdoor"]))
    variants = {}
    for key, v in van["variants"].items():
        st = dict(kv.split("=") for kv in key.split(","))
        rot = {"x": 0 if st["open"] == "true" else (270 if st["half"] == "bottom" else 90),
               "y": {"north": 0, "east": 90, "south": 180, "west": 270}[st["facing"]]}
        variants[key] = {"model": m, **{k: r for k, r in rot.items() if r}}
    blockstate(i, {"variants": variants})
    item(i, item_model)
    loot(i)
    tag("block", "mineable/pickaxe", i), tag("block", "trapdoors", i), tag("item", "trapdoors", i)
    P = f"{MOD}:{ids(t)['polished']}"
    shaped(i, ["SAS", "SSS"], {"S": P, "A": "minecraft:amethyst_shard"}, i, 2)


def glass(t):
    """#371: Crystal Glass and Tinted Crystal Glass. The textures, the joined blockstate and its quarter models come from
    make_deco_connect.glass (it runs at the end); here the item model (the lone block), item, loot, tags and recipes.
    8 vanilla Glass round the tier part make 8; 8 Crystal Glass round a vanilla Tinted Glass make 8 tinted.
    #378: Clear Crystal Glass (no streaks): the stonecutter turns 1 Crystal Glass into 1 clear, and back."""
    i = ids(t)
    for fam, tex in (("glass", f"crystal_glass_{t}"), ("tinted_glass", f"tinted_crystal_glass_{t}"),
                     ("clear_glass", f"clear_crystal_glass_{t}")):
        m = model(i[fam], {"all": f"{MOD}:{TEX}{tex}"}, parent="minecraft:block/cube_all")
        item(i[fam], m)
        loot(i[fam])
        tag("block", "mineable/pickaxe", i[fam]), tag("block", "impermeable", i[fam])
    shaped(i["glass"], ["GGG", "GMG", "GGG"], {"G": "minecraft:glass", "M": MATERIAL[t]}, i["glass"], 8)
    shaped(i["tinted_glass"], ["GGG", "GTG", "GGG"], {"G": f"{MOD}:{i['glass']}", "T": "minecraft:tinted_glass"}, i["tinted_glass"], 8)
    cut(i["glass"], i["clear_glass"])  # #378
    cut(i["clear_glass"], i["glass"])


def statues(t):
    """#372: the Dragon Bust (standing) and Dragon Head (on a wall plaque): DA's own carved dragon, textures and
    elements from tools/make_deco_statues.py, the plinth and plaque in the tier's Polished Stone with the capital's framed
    top. Four facings (the snout's side; the models face north), each closed and open (#377: the jaw moves while it
    gets a signal). Drops itself. 4 Polished Stone, the tier part and a Bone Block make a head; a head on 3 Polished
    Stone Slabs makes a bust."""
    i = ids(t)
    for k, c in S.textures(t, 1).items():
        path = os.path.join(A, "textures", TEX, f"{k}_{t}.png")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        c.save(path)
        written.append(path)
    if t == TIERS[0]:
        path = os.path.join(A, "textures", TEX, "dragon_tooth.png")
        S.tooth(1).save(path)
        written.append(path)
    texs = {"scales": f"{MOD}:{TEX}dragon_scales_{t}", "horn": f"{MOD}:{TEX}dragon_horn_{t}", "eye": f"{MOD}:{TEX}dragon_eye_{t}",
            "snout": f"{MOD}:{TEX}dragon_snout_{t}", "tooth": f"{MOD}:{TEX}dragon_tooth", "plinth": f"{MOD}:{TEX}polished_{t}",
            "plinth_top": f"{MOD}:{TEX}capital_top_{t}", "particle": f"{MOD}:{TEX}dragon_scales_{t}"}
    turn_y = {"north": 0, "east": 90, "south": 180, "west": 270}
    for kind in S.KINDS:
        id_ = i[kind]
        m = model(id_, texs, S.elements(t, kind))
        m_open = model(id_ + "_open", texs, S.elements(t, kind, open_=True))  # #377: the jaw open, while powered
        blockstate(id_, {"variants": {f"facing={f},open={o}": {"model": m_open if o == "true" else m, **({"y": y} if y else {})}
                                      for f, y in turn_y.items() for o in ("false", "true")}})
        # #377: the item is closed; a Trophy Pedestal with a signal draws it with open=true (block_state component)
        write_json(os.path.join(A, "items", id_ + ".json"), {"model": {
            "type": "minecraft:select", "property": "minecraft:block_state", "block_state_property": "open",
            "cases": [{"when": "true", "model": {"type": "minecraft:model", "model": m_open}}],
            "fallback": {"type": "minecraft:model", "model": m}}})
        loot(id_)
        tag("block", "mineable/pickaxe", id_)
    polished, slab = f"{MOD}:{i['polished']}", f"{MOD}:{i['polished_slab']}"
    shaped(i["head"], [" M ", "PBP", " P "], {"M": MATERIAL[t], "P": polished, "B": "minecraft:bone_block"}, i["head"])
    shaped(i["bust"], [" H ", "SSS"], {"H": f"{MOD}:{i['head']}", "S": slab}, i["bust"])


def pipes(t):
    """#373: the Decorative Pipe: an energy-pipe look that carries nothing. Textures, elements and the multipart
    blockstate from tools/make_deco_pipes.py: a straight middle or a joint collar, an arm per linked side and a flange
    per machine side. Drops itself. 4 Iron Ingots, a Glass Pane and the tier part make 8."""
    i = ids(t)["pipe"]
    for k, c in PP.textures(t, 1).items():
        path = os.path.join(A, "textures", TEX, f"{k}_{t}.png")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        c.save(path)
        written.append(path)
    texs = {"pipe": f"{MOD}:{TEX}pipe_{t}", "pipe_v": f"{MOD}:{TEX}pipe_v_{t}", "joint": f"{MOD}:{TEX}pipe_joint_{t}",
            "flange": f"{MOD}:{TEX}pipe_flange_{t}", "glow": f"{MOD}:{TEX}pipe_glow_{t}", "particle": f"{MOD}:{TEX}pipe_{t}"}
    refs = {k: model(f"{i}_{k}", texs, els) for k, els in PP.model_elements().items()}
    parts = {f"core_{ax}": refs[f"core_{'xyz'[ax]}"] for ax in range(3)}
    parts.update({k: v for k, v in refs.items() if not k.startswith("core_")})
    blockstate(i, {"multipart": PP.multipart(parts)})
    item(i, refs["inventory"])
    loot(i)
    tag("block", "mineable/pickaxe", i)
    shaped(i, ["IGI", "IMI"], {"I": "minecraft:iron_ingot", "G": "minecraft:glass_pane", "M": MATERIAL[t]}, i, 8)


def door_loot(id_):
    """Vanilla's door loot: only the lower half drops, so breaking either half drops one door."""
    entry = {"type": "minecraft:item", "name": f"{MOD}:{id_}", "conditions": [{"condition": "minecraft:block_state_property",
             "block": f"{MOD}:{id_}", "properties": {"half": "lower"}}]}
    pool = {"bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:survives_explosion"}], "entries": [entry], "rolls": 1.0}
    write_json(os.path.join(D, MOD, "loot_table", "blocks", id_ + ".json"),
               {"type": "minecraft:block", "pools": [pool], "random_sequence": f"{MOD}:blocks/{id_}"})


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


# ---------------------------------------------------------------- #224: the Decorative Crystal
# One block, decorative_crystal; style, tier, facing, base, tilt, light and motion are block properties (deco/DecoCrystalBlock).
# #361: the crystal is drawn by the real DA block's own look code (deco/client/DecoLooks, a block entity renderer), so
# the blockstate holds only the base (the deco look: graphite, polished stone, a glowing tier band), and a floating
# crystal gets a part with no faces that only names its break particle. The item is the base plus a special renderer
# (draconicascension:decorative_crystal) that draws the style's Still look; in the GUI (#367) only the crystal, fitted
# to the icon ("fit": true). The Chaos style's prism and tip are the
# Chaos Summoning Crystal's own two elements (block/deco/crystal/chaos, a standalone model). No new textures.
CRYSTAL_ID = "decorative_crystal"  # DecoCrystal.ID
CRYSTAL_STYLES = ("rift", "field", "weave", "celestial", "conductor", "chaos", "ward", "solar", "catalyst")  # DecoCrystalLook.STYLES
CRYSTAL_PROPS = ["style", "tier", "base", "tilted", "light", "motion"]  # copied to the dropped item (not facing)


def deco_crystal():
    i = CRYSTAL_ID
    base = {}
    for t in TIERS:
        tex = {"side": f"{MOD}:{TEX}graphite_post", "top": f"{MOD}:{TEX}polished_{t}", "gem": f"{MOD}:{TEX}crystal_{t}",
               "particle": f"{MOD}:{TEX}graphite_post"}
        els = [el((4, 0, 4), (12, 2, 12), "#side", faces=("down", "north", "south", "west", "east"), cull=True),
               el((4, 0, 4), (12, 2, 12), "#top", faces=("up",)),
               el((5.5, 2, 5.5), (10.5, 3, 10.5), "#gem", emit=10, faces=("up", "north", "south", "west", "east"))]
        base[t] = model(f"crystal/base_{t}", tex, els)
    parts = []
    for t in TIERS:
        for facing, rot in FACING_ROT.items():
            parts.append({"when": {"base": "true", "tier": t, "facing": facing}, "apply": {"model": base[t], **rot}})
    for t in TIERS:
        path = os.path.join(A, "models", TEX, "crystal", f"particle_{t}.json")
        write_json(path, {"textures": {"particle": f"{MOD}:{TEX}crystal_{t}"}})
        parts.append({"when": {"base": "false", "tier": t}, "apply": {"model": f"{MOD}:{TEX}crystal/particle_{t}"}})
    blockstate(i, {"multipart": parts})
    with open(os.path.join(A, "models", "block", "chaos_summoning_crystal.json"), encoding="utf-8") as f:
        chaos = json.load(f)
    write_json(os.path.join(A, "models", TEX, "crystal", "chaos.json"), {
        "parent": "minecraft:block/block", "textures": {"crystal": chaos["textures"]["crystal"], "particle": chaos["textures"]["crystal"]},
        "elements": [e for e in chaos["elements"] if e["from"][1] >= 2]})

    def look(t):
        # #367: in the GUI (slots, the picker's buttons) the crystal alone, fitted to the icon; elsewhere base + crystal
        placed = {"type": "minecraft:composite", "models": [{"type": "minecraft:model", "model": base[t]},
                                                            {"type": "minecraft:special", "base": base[t],
                                                             "model": {"type": f"{MOD}:{i}"}}]}
        icon = {"type": "minecraft:special", "base": base[t], "model": {"type": f"{MOD}:{i}", "fit": True}}
        return {"type": "minecraft:select", "property": "minecraft:display_context",
                "cases": [{"when": "gui", "model": icon}], "fallback": placed}

    write_json(os.path.join(A, "items", i + ".json"), {"model": {
        "type": "minecraft:select", "property": "minecraft:block_state", "block_state_property": "tier",
        "cases": [{"when": t, "model": look(t)} for t in TIERS], "fallback": look(TIERS[0])}})
    loot(i)
    path = os.path.join(D, MOD, "loot_table", "blocks", i + ".json")
    with open(path, encoding="utf-8") as f:
        data = json.load(f)
    data["pools"][0]["entries"][0]["functions"] = [{"function": "minecraft:copy_state", "block": f"{MOD}:{i}", "properties": CRYSTAL_PROPS}]
    write_json(path, data)
    tag("block", "mineable/pickaxe", i)
    # cheap, like the other deco blocks: 2 Amethyst Shards on 1 Polished Drake Stone make 2 (the picker sets the tier)
    shaped(i, ["A", "A", "S"], {"A": "minecraft:amethyst_shard", "S": f"{MOD}:{ids('drake')['polished']}"}, i, 2)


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
        for n in ("oak_stairs", "stone_brick_wall", "oak_fence", "oak_fence_gate", "iron_door", "iron_trapdoor"):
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
    kept = dict(lang)
    assert json.dumps(lang, indent=2, ensure_ascii=False) + "\n" == text, "en_us.json layout changed: update write_lang"
    for t in TIERS:
        for fam, id_ in ids(t).items():
            lang[f"block.{MOD}.{id_}"] = names(t)[fam]
    lang[f"block.{MOD}.{RAINBOW_IDS['light']}"] = "Rainbow Crystal Light"
    lang[f"block.{MOD}.{RAINBOW_IDS['inv_light']}"] = "Inverted Rainbow Crystal Light"
    lang[f"tooltip.{MOD}.deco.light"] = "Glows like a torch. Place it on floors, walls or ceilings."
    lang[f"tooltip.{MOD}.deco.lamp"] = "Light 15, like a Redstone Lamp."
    lang[f"tooltip.{MOD}.deco.inv_light"] = "Old item: places a Crystal Light."
    lang[f"tooltip.{MOD}.deco.shape"] = "Shape: %s"
    lang[f"tooltip.{MOD}.deco.light.sneak"] = "pick a shape and redstone mode"
    lang[f"tooltip.{MOD}.deco.mode.sneak"] = "next redstone mode (empty hand)"
    lang[f"config.jade.plugin_{MOD}.light_mode"] = "Light redstone mode"
    lang[f"screen.{MOD}.light_shape.mode.info"] = "What a redstone signal does to this light."
    lang[f"config.jade.plugin_{MOD}.light_shape"] = "Crystal light shape"
    lang[f"screen.{MOD}.light_shape"] = "Crystal Light Shape"
    lang[f"screen.{MOD}.light_shape.hint"] = "Click a shape. Sneak + use a placed light with an empty hand to change it."
    for key, label, _make in SHAPES:
        lang[f"shape.{MOD}.light.{key}"] = label.split(": ", 1)[1] if ": " in label else label.split(". ", 1)[1]
    lang[f"tooltip.{MOD}.deco.inv_lamp"] = "Old item: places a Rift Lamp."
    lang[f"tooltip.{MOD}.deco.trim"] = "Place on floors, walls or ceilings. Joins up with the trim next to it, round corners too."
    lang[f"tooltip.{MOD}.deco.pedestal"] = "Use with an item to show it. Use with an empty hand to take it back."
    lang[f"tooltip.{MOD}.deco.pipe"] = "Decoration only: carries no energy, items or fluids. Joins the same pipe and shows a flange on DA machines."  # #373
    lang[f"tooltip.{MOD}.deco.statue"] = "Decoration. A redstone signal moves its jaw. Put it on a Trophy Pedestal and it sits on the top."  # #372
    # #356: the Glyph Tile
    lang[f"tooltip.{MOD}.deco.glyph"] = "A floor tile. Its rune glows with a redstone signal. A player or mob on it gives a signal, like a pressure plate."
    lang[f"tooltip.{MOD}.deco.glyph.next"] = "next rune (empty hand)"
    lang[f"tooltip.{MOD}.deco.glyph.back"] = "rune before (empty hands)"
    lang[f"msg.{MOD}.glyph.rune"] = "Rune: %s"
    for key, name in zip(G.RUNES, ("Ember", "Claw", "Wings", "Eye", "Crown", "Star")):
        lang[f"rune.{MOD}.glyph.{key}"] = name
    # JEI Information pages, one per family (compat/JeiInfo.family: the building set shares "deco_stone")
    info = {
        "deco_stone": "Decorative stone in the four tier colours. Polished stone is the base: make bricks, tiles, chiseled stone, stairs, slabs, walls, pillars, capitals and bases from it in the crafting grid or the stonecutter. Polished stone next to the same polished stone joins into one big panel. Pillars stand or lie on any axis; a run of them gets a cap at each end. A capital is the wide carved top of a standing pillar, a base its wide foot: the pillar ends there with no cap of its own. A Glyph Tile (4 Polished Stone round Redstone Dust make 4) is a floor tile with a carved rune: use it with an empty hand for the next of six runes, sneak + use for the one before. The rune glows with a redstone signal, dim for a weak one and full at 15, with a slow pulse; a player or mob standing on it gives a signal like a stone pressure plate and lights it too.",
        "crystal_wall": "A decorative wall with a glowing crystal on each post. Gives light 7.",
        "crystal_fence": "A heavy stone fence with glowing crystal bands. Joins the DA stone and crystal walls. Gives light 7.",
        "crystal_fence_gate": "A stone fence gate. Opens and closes like a wooden one. Two gates of the same tier stacked in a doorway join into one tall gate that opens and closes as one.",
        "crystal_door": "A stone door, 2 blocks high, with a glowing crystal handle. Opens and closes by hand or by redstone, both halves together. Villagers and zombies can't open it.",
        "crystal_glass": "Glass with a crystal frame in the tier colour. Glass next to the same glass joins: the frame runs round the outside of the group, so a window or wall of it shows one big frame. 8 Glass round the tier part make 8.",
        "clear_crystal_glass": "Crystal Glass with plain clear glass and no streaks. Joins the same clear glass into one big frame. The stonecutter turns Crystal Glass into Clear Crystal Glass and back, one for one.",
        "tinted_crystal_glass": "Crystal Glass with dark, smoky glass. You can see through it, but it stops light, like Tinted Glass. Joins the same tinted glass into one big frame. 8 Crystal Glass round a Tinted Glass make 8.",
        "crystal_trapdoor": "A stone trapdoor with a glowing crystal in the middle. Place it in the top or bottom half of a block. Opens and closes by hand or by redstone.",
        "rift_rune_stone": "Stone with glowing Rift veins and a slow pulse. Gives light 6. Rune stone next to the same rune stone joins into one framed panel.",
        "energy_trim": "A thin glowing strip for floors, walls and ceilings. Strips on the same face join up, and a strip that meets one on the next wall or over a block edge bends round the corner. You can walk through it. Gives light 7.",
        "decorative_pipe": "Decoration only: it looks like an energy pipe in the tier colours, but carries no energy, items or fluids. Pipes of the same tier join up into straight runs, corners, T pieces and crosses, in any direction. Next to a Compact Generator, Compact Energy Core, Mob Grinder or Soul Spawner it shows a flange against the machine. 4 Iron Ingots, a Glass Pane and the tier part make 8.",
        "crystal_light": "A crystal that glows like a torch (light 14). Place it on any face. 36 shapes and a redstone mode: sneak + use it in your hand, or sneak + use a placed light with an empty hand. The mode starts as Without signal (a signal turns it off); With signal and Always on are the others.",
        "rift_lamp": "Works like a Redstone Lamp: light 15 while it gets a redstone signal. Sneak + use with an empty hand to change the redstone mode: With signal (at first), Without signal or Always on. Lamps next to the same lamp join into one big lamp.",
        "crystal_lantern": "A crystal lantern (light 15). Stands on a block or hangs under one. Lanterns of the same tier stack into a taller pillar. Sneak + use with an empty hand to change the redstone mode: Always on (at first), With signal or Without signal.",
        "trophy_pedestal": "Shows one item floating over it. Use it with an item to put the item on, with an empty hand to take it back. A comparator reads 15 while it holds something. A Dragon Bust or Dragon Head sits on the top instead, facing you.",
        "dragon_bust": "A carved dragon bust on a stone plinth, in the tier colours, with glowing eyes. The horns grow with the tier. It faces you when you place it. Put it on a Trophy Pedestal and it sits on the top, facing you. Give it a redstone signal and its jaw opens and shuts, with one quiet growl; the Statue growl option turns the sound off. On a Trophy Pedestal, give the pedestal the signal. A Dragon Head on 3 Polished Stone Slabs makes one.",
        "dragon_head": "A carved dragon head on a stone plaque, to hang on a wall: place it on the side of a block. The horns grow with the tier. Put it on a Trophy Pedestal and it sits on the top. Give it a redstone signal and its jaw opens and shuts, with one quiet growl; the Statue growl option turns the sound off. On a Trophy Pedestal, give the pedestal the signal. 4 Polished Stone, the tier part and a Bone Block make one.",
    }
    for fam, text in info.items():
        lang[f"jei.{MOD}.info.{fam}"] = text
    crystal_lang(lang)
    # #152: only add missing keys; text already in en_us.json was hand-edited since and wins
    lang.update(kept)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write(json.dumps(lang, indent=2, ensure_ascii=False) + "\n")


def crystal_lang(lang):
    """#224: the Decorative Crystal's name, choices, picker and JEI page."""
    lang[f"block.{MOD}.{CRYSTAL_ID}"] = "Decorative Crystal"
    lang[f"jei.{MOD}.info.{CRYSTAL_ID}"] = ("The crystal of a DA block, as decoration, drawn just like the real one: the Rift, Field, Ward, Solar and "
                                            "Network Monitor crystals, the Weave gem, the Celestial pendant, the Fusion Crystal or the Chaos crystal, in any "
                                            "tier colour, with its rings. Place it on any face. Sneak + use it in your hand, or sneak + use a placed one "
                                            "with an empty hand, to pick the style, tier, base, tilt, light and look: Animated (it moves and shimmers "
                                            "like the real crystal) or Still. Breaking it gives back only the Decorative Crystal.")
    lang[f"tooltip.{MOD}.deco.deco_crystal"] = "Decoration. Place it on floors, walls or ceilings."
    lang[f"tooltip.{MOD}.deco_crystal.style"] = "%s, %s"
    lang[f"tooltip.{MOD}.deco_crystal.sneak"] = "pick the style, tier and options"
    styles = {"rift": ("Rift Crystal", "The Rift Crystal's crystal and its two rings."),
              "field": ("Field Crystal", "The Field Crystal's half crystal and its ring."),
              "weave": ("Weave Gem", "The Weave I/O's round gem."), "celestial": ("Celestial Crystal", "The Celestial Manipulator's pendant."),
              "conductor": ("Fusion Crystal", "The Fusion Conductor's crystal and its rune ring."),
              "chaos": ("Chaos Crystal", "The Chaos Summoning Crystal's prism. Its own colour in every tier."),
              "ward": ("Ward Crystal", "The Ward Crystal's half crystal and its two turning rings."),
              "solar": ("Solar Crystal", "The Solar Crystal's core, shell and gimbal rings."),
              "catalyst": ("Monitor Crystal", "The Crystal Network Monitor's crystal and its network map.")}
    for k, (name, info) in styles.items():
        lang[f"deco_crystal.{MOD}.style.{k}"] = name
        lang[f"screen.{MOD}.deco_crystal.style.info.{k}"] = info
    for t in TIERS:
        lang[f"deco_crystal.{MOD}.tier.{t}"] = t.title()
    for k, name in (("still", "Still"), ("spin", "Animated"), ("bob", "Animated")):  # #361: bob is only in old saves
        lang[f"deco_crystal.{MOD}.motion.{k}"] = name
    s = f"screen.{MOD}.deco_crystal"
    lang[s] = "Decorative Crystal"
    lang[s + ".current"] = "%s, %s"
    lang[s + ".tier.info"] = "The crystal's colour."
    lang[s + ".picked.style"] = "Style: %s"
    lang[s + ".picked.tier"] = "Tier: %s"
    lang[s + ".click_cell"] = "Click a style, a tier or an option"
    lang[s + ".hint"] = "Sneak + use a placed crystal with an empty hand to change it."
    lang[s + ".base.true"] = "On"
    lang[s + ".base.false"] = "Off"
    lang[s + ".tilt.false"] = "Straight"
    lang[s + ".tilt.true"] = "Leaning"
    for what, (label, info) in {2: ("Base: %s", "A small stand under the crystal, or none: it floats."),
                                3: ("Tilt: %s", "Straight up from the face it stands on, or leaning."),
                                4: ("Light: %s", "The light it gives: 0, 5, 10 or 15. The crystal glows either way."),
                                5: ("Look: %s", "Animated: it moves and shimmers like the real crystal (plain far away). "
                                                "Still: one frozen frame, plain, cheaper for a big hall.")}.items():
        lang[f"{s}.button.{what}"] = label
        lang[f"{s}.button.{what}.info"] = info


def hd(scale):
    """#78: the HD pack's deco textures (textures only; models and data stay the 16x run's job)."""
    import deco_hd
    import make_deco_connect
    print("deco textures at scale %d: %d" % (scale, deco_hd.write_all(scale)))
    make_deco_connect.main(scale)


if __name__ == "__main__" and H.scale_arg() > 1:
    hd(H.scale_arg())
elif __name__ == "__main__":
    _check_rotate()
    load_vanilla()
    for t in TIERS:
        building(t)
        pillars(t)  # #355
        glyphs(t)  # #356
        rune(t)
        trim(t)
        pipes(t)  # #373
        light(t)
        lamp(t)
        lantern(t)
        fences(t)
        doors(t)  # #298
        trapdoors(t)  # #349
        glass(t)  # #371
        pedestal(t)
        statues(t)  # #372
    light(RAINBOW)
    deco_crystal()  # #224
    write_tags()
    write_lang()
    print("wrote %d files" % len(written))
    import make_deco_connect  # #71: the joined looks replace the plain blockstates of the lamp, rune stone, polished stone, lantern
    make_deco_connect.main()
