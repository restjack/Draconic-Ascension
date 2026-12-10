"""Rift gadgets: screen icons, block textures and block/item models for the Compact Energy Core and Rift Magnet,
four tiers each (Drake, Wyvern, Draconic, Chaotic; Drake since #116 / #121).

Usage: python -I tools/make_gadget_assets.py [--force] [--json-only]
Writes under src/main/resources/assets/draconicascension/:
  textures/gui/gadget/<icon>.png        16x16 screen icons, same style as the Field Crystal's (tools/make_field_icons.py):
                                        a 12x12 pixel map at (2, 2) with a 1 px dark outline, so it reads on green and grey
  textures/block/rift_magnet_<side|top>_<tier>.png
  models/block/*.json, models/item/<tier>_compact_energy_core.json, blockstates/*.json, items/*.json

Files that already exist are SKIPPED (#159): the shipped models, item models and textures were edited by hand after
this script first ran (slab base, gadget frame, item models), so a plain run only fills in missing files, e.g. for a
new tier. The models it writes are a starting point, not the shipped look.
Checked with --force (#169): every icon and the Wyvern / Draconic / Chaotic magnet textures come out the same as the
shipped files; the Drake magnet textures differ by a few pixels (hand-made, kept); the models differ (hand-edited).
  --force       overwrite existing files too (loses the hand edits; check the diff)
  --json-only   write only the json files; needs no PIL (Pillow)
Textures and icons need PIL. Run tools/make_block_bases.py afterwards if a new slab block was added.
Set ICON_SHEET=path.png to also write a contact sheet of the icons on both button faces (not shipped; needs PIL).
HD resource pack (#78): --scale 2 draws only the Rift Magnet block textures at 32x into src/hdpack (always written, no
Pillow needed): bevelled frame, a shaded horseshoe with red / silver poles, lit indicator studs.
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import hdkit as H  # noqa: E402  (also lets PIL imports work without Pillow)

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)

ASSETS = os.path.join(HERE, "..", "src", "main", "resources", "assets", "draconicascension")
MOD = "draconicascension"

FORCE = "--force" in sys.argv
JSON_ONLY = "--json-only" in sys.argv
written, skipped = [], []


def pil():
    """PIL (Pillow) and the Field Crystal icon helper, loaded only when a picture is drawn."""
    from PIL import Image
    import make_field_icons as fi  # shared draw() + palette
    fi.PAL.update({
        "G": (0x7C, 0xFF, 0x4A), "g": (0x2E, 0x9A, 0x22),  # XP green
        "B": (0x4A, 0x9C, 0xFF), "b": (0x1E, 0x4E, 0xA0),  # oxygen / liquid blue
        "K": (0x9A, 0x5A, 0x2A), "k": (0x5A, 0x32, 0x16),  # bread / meat brown
    })
    return Image, fi


def should_write(path):
    """False (and noted) when the file exists and --force is not given."""
    if os.path.exists(path) and not FORCE:
        skipped.append(path)
        return False
    written.append(path)
    return True


def save_png(make, path):
    """Draws and saves a picture only when it will be written (make() returns the PIL image)."""
    if should_write(path):
        os.makedirs(os.path.dirname(path), exist_ok=True)
        make().save(path)

ICONS = {
    # Face takes power in: arrow into a block face
    "side_in": """
....OOOO....
....OYYO....
....OYYO....
....OYYO....
.OOOOYYOOOO.
..OYYYYYYO..
...OYYYYO...
....OYYO....
.....OO.....
............
MMMMMMMMMMMM
gggggggggggg""",
    # Face pushes power out: arrow away from the face
    "side_out": """
.....PP.....
....PWWP....
...PWWWWP...
..PWWWWWWP..
.PPPPWWPPPP.
....PWWP....
....PWWP....
....PWWP....
....PPPP....
............
MMMMMMMMMMMM
gggggggggggg""",
    # Face off: crossed-out face
    "side_off": """
............
..R......R..
...R....R...
....R..R....
.....RR.....
.....RR.....
....R..R....
...R....R...
..R......R..
............
gggggggggggg
gggggggggggg""",
    # All faces in: three small arrows in
    "all_in": """
.O...O...O..
.O...O...O..
OYO.OYO.OYO.
.Y...Y...Y..
............
.O...O...O..
.O...O...O..
OYO.OYO.OYO.
.Y...Y...Y..
............
MMMMMMMMMMMM
gggggggggggg""",
    "all_out": """
.P...P...P..
PWP.PWP.PWP.
.W...W...W..
.W...W...W..
............
.P...P...P..
PWP.PWP.PWP.
.W...W...W..
.W...W...W..
............
MMMMMMMMMMMM
gggggggggggg""",
    "all_off": """
R.R.R.R.R.R.
.R...R...R..
R.R.R.R.R.R.
............
R.R.R.R.R.R.
.R...R...R..
R.R.R.R.R.R.
............
............
............
gggggggggggg
gggggggggggg""",
    # Magnet on/off: power symbol in chaotic purple
    "power": """
.....WW.....
..P..WW..P..
.PP..WW..PP.
PP...WW...PP
P....WW....P
P....WW....P
P..........P
P..........P
PP........PP
.PP......PP.
..PPPPPPPP..
....PPPP....""",
    # Pull items: a horseshoe magnet with a cube
    "items": """
RRR....MMM..
RRR....MMM..
RR......MM..
RR......MM..
RR......MM..
.RR....MM...
..RRRRMM....
...RRMM.....
............
.....OOO....
.....OYO....
.....OOO....""",
    # Pull XP: green orb
    "xp": """
....gggg....
..ggGGGGgg..
.gGGWWGGGGg.
.gGWWGGGGGg.
gGGWGGGGGGGg
gGGGGGGGGGGg
gGGGGGGGGGGg
gGGGGGGGGGgg
.gGGGGGGGGg.
.ggGGGGGGgg.
..gggggggg..
....gggg....""",
    # Respect claims and wards: shield with a flag
    "claims": """
.MMMMMMMMMM.
MPPPPPPPPPPM
MPPPWWWWPPPM
MPPPWPPPPPPM
MPPPWWWPPPPM
MPPPWPPPPPPM
MPPPWPPPPPPM
.MPPWPPPPPM.
.MPPPPPPPPM.
..MPPPPPPM..
...MPPPPM...
....MMMM....""",
    # Show area: purple selection corners around the magnet
    "area": """
PPPP....PPPP
P..........P
P..........P
P....RR....P
....RMMR....
...RM..MR...
...RM..MR...
....M..M....
P..........P
P..........P
P..........P
PPPP....PPPP""",
    # Push buffer out of this face: chest with arrow
    "push": """
.....PP.....
....PWWP....
...PWWWWP...
.....WW.....
.....WW.....
KKKKKKKKKKKK
KkkkkkkkkkkK
KkkkkYYkkkkK
KKKKKYYKKKKK
KkkkkkkkkkkK
KkkkkkkkkkkK
KKKKKKKKKKKK""",
    # Add the typed entry
    "add": """
............
....GGGG....
....GggG....
....GggG....
GGGGGggGGGGG
GggggggggggG
GggggggggggG
GGGGGggGGGGG
....GggG....
....GggG....
....GGGG....
............""",
    # Add the item in your hand
    "hand": """
....OOO.....
...OYYYO....
...OYOYO....
...OOOOO....
.W.W.W.W....
.W.W.W.W....
.WWWWWWW.WW.
.WWWWWWWWW..
.WWWWWWWW...
..WWWWWW....
..WWWWWW....
............""",
    # Clear the filter
    "clear": """
....MMMM....
MMMMMMMMMMMM
............
.MMMMMMMMMM.
.M.M.M.M.MM.
.M.M.M.M.MM.
.M.M.M.M.MM.
.M.M.M.M.MM.
.M.M.M.M.MM.
.M.M.M.M.MM.
.MMMMMMMMMM.
............""",
    # Take all XP: orb with an arrow up
    "take_xp": """
.....WW.....
....WWWW....
...WWWWWW...
.....WW.....
....gggg....
..ggGGGGgg..
.gGGWGGGGGg.
gGGWGGGGGGGg
gGGGGGGGGGGg
.gGGGGGGGGg.
..gggggggg..
....gggg....""",
    # Take one level: XP bar with a level mark
    "take_level": """
....GGGG....
.....GG.....
.....GG.....
....GGGG....
............
gggggggggggg
gGGGGGGG...g
gGGGGGGG...g
gggggggggggg
............
.W.W.W.W.W.W
............""",
    # Liquid XP available to pumps: green drop
    "liquid": """
.....gg.....
.....gg.....
....gGGg....
....gGGg....
...gGGGGg...
..gGWGGGGg..
..gWGGGGGg..
.gGWGGGGGGg.
.gGGGGGGGGg.
.gGGGGGGGGg.
..gGGGGGGg..
...gggggg...""",
    # Eject the buffer to you
    "eject": """
.....YY.....
....YOOY....
...YOOOOY...
.....OO.....
.....OO.....
MMMMMMMMMMMM
M..........M
M.OO.OO.OO.M
M.OY.OY.OY.M
M.OO.OO.OO.M
M..........M
MMMMMMMMMMMM""",
}

# Field Crystal toggles (#64) live with the Field Crystal's own icons.
FIELD_ICONS = {
    # Oxygen: bubbles
    "oxygen": """
.......bb...
......bWBb..
......bBBb..
.......bb...
..bbbb......
.bWWBBb.....
bWBBBBBb....
bBBBBBBb.bb.
bBBBBBBbbWBb
.bBBBBb.bBBb
..bbbb...bb.
............""",
    # Food: bread loaf with a drumstick
    "food": """
............
...KKKKKK...
..KYYYYYYK..
.KYKYKYKYYK.
.KYYYYYYYYK.
.KkkkkkkkkK.
..KKKKKKKK..
.......MM...
......MWWM..
.....MRRWM..
....MRRRM...
.....MMM....""",
}

# Tier colours, Drake first (the DA scale: 0 Drake .. 3 Chaotic). Drake blue 0x28AAFF as in #121.
TIER_RGB = {"drake": (0x28, 0xAA, 0xFF), "wyvern": (0x88, 0x00, 0xFF), "draconic": (0xFF, 0x6A, 0x00),
            "chaotic": (0xE0, 0x14, 0x3C)}
TIERS = list(TIER_RGB)


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def frame(px, rim_light=(0x6C, 0x6C, 0x78)):
    """Dark machined frame: outer dark edge, light rim, metal body with a bevel."""
    for y in range(16):
        for x in range(16):
            edge = x in (0, 15) or y in (0, 15)
            rim = x in (1, 14) or y in (1, 14)
            if edge:
                c = (0x16, 0x16, 0x1C)
            elif rim:
                c = rim_light if x + y < 16 else (0x40, 0x40, 0x4A)
            else:
                c = (0x2E, 0x2E, 0x36) if (x + y) % 5 else (0x34, 0x34, 0x3E)
            px[x, y] = c + (255,)


def magnet_texture(tier, part):
    Image, _ = pil()
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    frame(px)
    col = TIER_RGB[tier]
    if part == "top":
        # horseshoe in tier colour, red/silver poles
        for y in range(4, 12):
            for x in range(4, 12):
                ring = 2.5 <= ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5 <= 4.0
                if ring and y <= 8:
                    px[x, y] = col + (255,)
                if ring and y > 8:
                    px[x, y] = ((0xE8, 0x2A, 0x2A) if x < 8 else (0xC0, 0xC0, 0xCC)) + (255,)
    elif part == "side":
        for x in range(2, 14):
            px[x, 5] = col + (255,)
            px[x, 6] = mix(col, (0, 0, 0), 0.4) + (255,)
        for x in (4, 8, 11):
            px[x, 10] = mix(col, (0xFF, 0xFF, 0xFF), 0.5) + (255,)
    return img


def magnet_texture_hd(tier, part, s):
    """magnet_texture() at scale s (#78): same layout, real detail."""
    c = H.Canvas(16, 16, s)
    body = (0x2E, 0x2E, 0x36)
    c.metal(body, "magnet-" + part, amp=0.06)
    c.fn(lambda u, v, old: H.shade(old, 1.12) if int((u + v) * s) % (5 * s) == 0 else None, 2, 2, 13, 13)
    rim_l, rim_d = (0x6C, 0x6C, 0x78), (0x40, 0x40, 0x4A)
    for (x0, y0, x1, y1) in ((1, 1, 14, 1), (1, 2, 1, 14), (2, 14, 14, 14), (14, 2, 14, 13)):
        c.fn(lambda u, v, old: H.shade(rim_l if u + v < 16 else rim_d, 1 + (H.hash01("mr", int(u * s), int(v * s)) - .5) * .1),
             x0, y0, x1, y1)
    c.frame(0, 0, 15, 15, (0x16, 0x16, 0x1C))
    if s > 1:
        c.bevel(1, 1, 14, 14, H.mix(rim_l, (255, 255, 255), 0.3), H.shade(rim_d, 0.8))
        c.bevel(2, 2, 13, 13, H.shade(body, 0.7), H.shade(body, 1.3))
    col = TIER_RGB[tier]
    if part == "top":
        cx = cy = 8.0
        arc = lambda u, v: 2.5 <= ((u - cx) ** 2 + (v - cy) ** 2) ** 0.5 <= 4.4
        c.shape(lambda u, v: arc(u, v) and v <= 9.0, H.shade(col, 0.6), (3, 3, 13, 13))  # horseshoe shadow edge
        c.shape(lambda u, v: 2.8 <= ((u - cx) ** 2 + (v - cy) ** 2) ** 0.5 <= 4.1 and v <= 9.0, col, (3, 3, 13, 13))
        c.shape(lambda u, v: 3.2 <= ((u - cx + .3) ** 2 + (v - cy + .3) ** 2) ** 0.5 <= 3.6 and v <= 8.0,
                H.mix(col, (255, 255, 255), 0.45), (3, 3, 13, 13))
        for x0, pole in ((cx - 4.4, (0xE8, 0x2A, 0x2A)), (cx + 2.5, (0xC0, 0xC0, 0xCC))):  # the two poles
            c.shape(lambda u, v, x0=x0: x0 <= u <= x0 + 1.9 and 9.0 < v <= 11.8, H.shade(pole, 0.65), (3, 8, 13, 13))
            c.shape(lambda u, v, x0=x0: x0 + 0.25 <= u <= x0 + 1.65 and 9.0 < v <= 11.5, pole, (3, 8, 13, 13))
            c.shape(lambda u, v, x0=x0: x0 + 0.35 <= u <= x0 + 0.8 and 9.2 < v <= 11.3, H.mix(pole, (255, 255, 255), .5),
                    (3, 8, 13, 13))
    else:
        c.rect(2, 5, 13, 5, col)
        c.rect(2, 6, 13, 6, mix(col, (0, 0, 0), 0.4))
        if s > 1:
            X0, X1 = c.span(2, 13)
            for X in range(X0, X1):
                c.put(X, c.span(5, 5)[0], H.mix(col, (255, 255, 255), 0.4))
        for x in (4, 8, 11):
            c.gem(x + 0.5, 10.5, 0.6, mix(col, (0xFF, 0xFF, 0xFF), 0.5))
    return c


def hd(scale):
    """Rift Magnet block textures at scale (2 = 32x) into the HD pack source (#78)."""
    for tier in TIERS:
        for part in ("side", "top"):
            magnet_texture_hd(tier, part, scale).save(H.tex_dir(scale, "block", f"rift_magnet_{part}_{tier}.png"))


def write_json(path, data):
    if not should_write(path):
        return
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def magnet_model(tier):
    t = f"{MOD}:block/rift_magnet_"
    face = lambda tex, uv=None: {"texture": tex, **({"uv": uv} if uv else {})}
    base = {"from": [1, 0, 1], "to": [15, 10, 15], "faces": {
        "down": face("#bottom"), "up": face("#top"),
        **{d: face("#side", [1, 6, 15, 16]) for d in ("north", "south", "east", "west")}}}
    head = {"from": [4, 10, 4], "to": [12, 14, 12], "faces": {
        "up": face("#top", [4, 4, 12, 12]),
        **{d: face("#side", [4, 2, 12, 6]) for d in ("north", "south", "east", "west")}}}
    return {"parent": "minecraft:block/block", "textures": {
        "particle": t + "side_" + tier, "side": t + "side_" + tier, "top": t + "top_" + tier,
        "bottom": f"{MOD}:block/crystal_bottom_{tier}"},  # the crystals' slab base (#66), like the shipped models
        "elements": [base, head]}


def core_model(tier):
    """The Ward Crystal's slab and base."""
    return {"parent": f"{MOD}:block/field_crystal", "textures": {
        "side": f"{MOD}:block/field_crystal_side_{tier}", "top": f"{MOD}:block/field_crystal_top_{tier}",
        "bottom": f"{MOD}:block/crystal_bottom_{tier}", "particle": "#side"}}


def main():
    scale = H.scale_arg()
    if scale > 1:
        return hd(scale)
    if not JSON_ONLY:
        Image, fi = pil()
        gui = os.path.join(ASSETS, "textures", "gui", "gadget")
        for name, art in ICONS.items():
            assert len(fi.grid(art)) == 12 and len(fi.grid(art)[0]) == 12, name
            save_png(lambda art=art: fi.draw(art, 16, 2, True), os.path.join(gui, name + ".png"))
        field = os.path.join(ASSETS, "textures", "gui", "field_crystal")
        for name, art in FIELD_ICONS.items():
            assert len(fi.grid(art)) == 12 and len(fi.grid(art)[0]) == 12, name
            save_png(lambda art=art: fi.draw(art, 16, 2, True), os.path.join(field, name + ".png"))
        blocks = os.path.join(ASSETS, "textures", "block")
        for tier in TIERS:
            for part in ("side", "top"):
                save_png(lambda tier=tier, part=part: magnet_texture(tier, part),
                         os.path.join(blocks, f"rift_magnet_{part}_{tier}.png"))

    for tier in TIERS:
        core, magnet = f"{tier}_compact_energy_core", f"{tier}_rift_magnet"
        for name, model in ((core, core_model(tier)), (magnet, magnet_model(tier))):
            write_json(os.path.join(ASSETS, "models", "block", name + ".json"), model)
            write_json(os.path.join(ASSETS, "blockstates", name + ".json"), {"variants": {"": {"model": f"{MOD}:block/{name}"}}})
        # The cores have their own item models (since #116); the magnets show the block model.
        write_json(os.path.join(ASSETS, "models", "item", core + ".json"), {"parent": f"{MOD}:block/{core}"})
        write_json(os.path.join(ASSETS, "items", core + ".json"), {"model": {"type": "minecraft:model", "model": f"{MOD}:item/{core}"}})
        write_json(os.path.join(ASSETS, "items", magnet + ".json"), {"model": {"type": "minecraft:model", "model": f"{MOD}:block/{magnet}"}})

    sheet_path = os.environ.get("ICON_SHEET")
    if sheet_path and not JSON_ONLY:
        names = [("gadget", n) for n in ICONS] + [("field_crystal", n) for n in FIELD_ICONS]
        sheet = Image.new("RGBA", (len(names) * 144 + 8, 2 * 144 + 8), (0x2A, 0x2A, 0x2A, 255))
        for i, (d, n) in enumerate(names):
            icon = Image.open(os.path.join(ASSETS, "textures", "gui", d, n + ".png"))
            for j, bg in enumerate(((0x40, 0xC0, 0x40, 255), (0x6A, 0x6A, 0x6A, 255))):
                tile = Image.new("RGBA", (16, 16), bg)
                tile.alpha_composite(icon)
                sheet.paste(tile.resize((128, 128), Image.NEAREST), (i * 144 + 8, j * 144 + 8))
        sheet.save(sheet_path)
    print("wrote", len(written), "files, skipped", len(skipped), "that exist" + ("" if FORCE else " (use --force to overwrite)"))
    for path in written:
        print("  wrote", os.path.relpath(path, ASSETS))


if __name__ == "__main__":
    main()
