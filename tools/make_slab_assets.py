"""Field Crystal + Crystal Catalyst slab textures and block models (the 2026-11-27 Draconic restyle).

Usage: python -I tools/make_slab_assets.py
Reads DE's Core Monitor side texture (dark machined metal, light rim, purple strip) from the Draconic fork and writes:
  textures/block/field_crystal_side_<tier>.png   strip recoloured to the tier
  textures/block/field_crystal_top_<tier>.png    strip removed, dark socket, one pip per tier in the corners
  textures/block/field_crystal_bottom.png        strip removed
  textures/block/crystal_catalyst_side.png       DE purple strip kept
  textures/block/crystal_catalyst_top.png        socket, no pips
  models/block/field_crystal.json (+ one child per tier) and models/block/crystal_catalyst.json
The renderers add the crystal on top; see FieldCrystalModel / CatalystModel.

HD resource pack (#78): python -I tools/make_slab_assets.py --scale 2 draws the same five kinds of texture at 32x into
src/hdpack WITHOUT reading the DE texture: DA's own brushed steel in the same layout and colours (light rim top / left,
dark rim bottom / right, tier strip on row 12, socket and pips on the top). Textures only; no Pillow needed.
The *_hd functions are shared by the other scripts' HD paths (bases, solar, weave, rift, machines).
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import hdkit as H  # noqa: E402  (also lets PIL imports work without Pillow)
from PIL import Image  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "..", "src", "main", "resources", "assets", "draconicascension")
# DE checkout beside this repo (override with DE_DIR); the texture is read locally, never copied into this repo.
DE_DIR = os.environ.get("DE_DIR", os.path.join(HERE, "..", "..", "Draconic-Evolution"))
DE_SIDE = os.path.join(DE_DIR, "src", "main", "resources", "assets", "draconicevolution", "textures", "block",
                       "core_monitor", "core_monitor_side.png")

PURPLE = (0x88, 0x00, 0xFF)
# DE tier colours: Draconium silver, Wyvern purple, Draconic orange, Chaotic red
TIERS = {"drake": (0xC9, 0xCE, 0xD8), "wyvern": PURPLE, "draconic": (0xFF, 0x6A, 0x00), "chaotic": (0xE0, 0x14, 0x3C)}
STRIP_ROW = 12
RIM, RECESS, SCREEN = (0x6C, 0x6C, 0x78), (0x26, 0x26, 0x2E), (0x0B, 0x07, 0x10)
PIPS = [(2, 2), (13, 2), (13, 13), (2, 13)]


def recolour(img, frm, to):
    out = img.copy()
    px = out.load()
    for y in range(16):
        for x in range(16):
            if px[x, y][:3] == frm:
                px[x, y] = to + (255,)
    return out


def no_strip(img):
    out = img.copy()
    out.paste(img.crop((0, STRIP_ROW - 1, 16, STRIP_ROW)), (0, STRIP_ROW))
    return out


def top(img, pips, colour):
    out = no_strip(img)
    px = out.load()
    for y in range(4, 12):
        for x in range(4, 12):
            px[x, y] = (RECESS if x in (4, 11) or y in (4, 11) else SCREEN) + (255,)
    for x, y in [(4, 4), (11, 4), (4, 11), (11, 11)]:
        px[x, y] = RIM + (255,)
    for x, y in PIPS[:pips]:
        px[x, y] = colour + (255,)
    return out


def slab_model(textures):
    side = {"uv": [0, 11, 16, 16], "texture": "#side"}
    return {
        "parent": "minecraft:block/block",
        "textures": dict(textures, particle="#side"),
        "elements": [{
            "from": [0, 0, 0], "to": [16, 5, 16],
            "faces": {
                "north": dict(side, cullface="north"), "south": dict(side, cullface="south"),
                "east": dict(side, cullface="east"), "west": dict(side, cullface="west"),
                "up": {"uv": [0, 0, 16, 16], "texture": "#top"},
                "down": {"uv": [0, 0, 16, 16], "texture": "#bottom", "cullface": "down"},
            },
        }],
    }


def save_json(path, data):
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


# ------------------------------------------------------------------ HD (#78): own art, the DE texture is not read
STEEL = (58, 58, 68)  # the 16x slab's plain metal, rim and edge colours (colours only, no pixels copied)
RIM_LIGHT, RIM_DARK = (108, 108, 120), (38, 38, 46)


def steel_hd(s, seed, base=STEEL):
    """DA slab steel: brushed grain, a faint machined cross-hatch and darker edges, light rim top / left."""
    c = H.Canvas(16, 16, s)
    c.metal(base, seed=seed, amp=0.06, streak=0.04)

    def hatch(u, v, old):
        k = 0.97 if int((u + v) * s) % 6 == 0 else 1.0  # fine machining marks (every 3 logical px at 32x)
        edge = min(u, v, 16 - u, 16 - v)
        return H.shade(old, k * (0.9 + 0.1 * min(1.0, edge / 3)))
    c.fn(hatch)
    c.rect(0, 0, 15, 0, RIM_LIGHT)
    c.rect(0, 0, 0, 15, RIM_LIGHT)
    c.rect(15, 1, 15, 15, RIM_DARK)
    c.rect(1, 15, 15, 15, RIM_DARK)
    if s > 1:  # a brighter outer line on the light rim and a softer inner one: a rounded edge, not a flat band
        c.bevel(0, 0, 15, 15, H.mix(RIM_LIGHT, (255, 255, 255), 0.25), H.shade(RIM_DARK, 0.8))
        c.bevel(1, 1, 14, 14, H.shade(RIM_LIGHT, 0.8), H.shade(base, 0.85))
    return c


def strip_hd(c, colour, row=STRIP_ROW, x0=2, x1=13):
    """The tier strip: a lit bar with a bright top line, a dark lower line and soft ends."""
    c.rect(x0, row, x1, row, colour)
    if c.s > 1:
        X0, X1 = c.span(x0, x1)
        Y0, Y1 = c.span(row, row)
        for X in range(X0, X1):
            c.put(X, Y0, H.mix(colour, (255, 255, 255), 0.4))
            c.put(X, Y1 - 1, H.shade(colour, 0.7))
        for Y in range(Y0, Y1):
            c.put(X0, Y, H.shade(colour, 0.8))
            c.put(X1 - 1, Y, H.shade(colour, 0.8))
        for X in range(X0, X1):  # thin shadow groove above and below the strip
            c.put(X, Y0 - 1, H.shade(c.get(X, Y0 - 1), 0.75))
            c.put(X, Y1, H.shade(c.get(X, Y1), 0.85))
    return c


def side_hd(colour, s, seed="slab-side"):
    return strip_hd(steel_hd(s, seed), colour) if colour else steel_hd(s, seed)


def top_hd(pips, colour, s):
    """The slab top: socket 4..11 (dark recess, lit lower-right lip, bolts in the corners) and up to four pips."""
    c = steel_hd(s, "slab-top")
    c.rect(4, 4, 11, 11, RECESS)

    def screen(u, v, old):
        d = min(u - 5, v - 5, 11 - u, 11 - v)
        return H.mix(SCREEN, (30, 26, 40), max(0.0, 0.5 - d) * 0.8)  # a faint inner shadow glow at the walls
    c.fn(screen, 5, 5, 10, 10)
    if s > 1:
        c.bevel(4, 4, 11, 11, H.shade(RECESS, 0.6), H.shade(RIM, 0.9))  # recess: dark top-left, lit bottom-right lip
    for x, y in ((4.5, 4.5), (11.5, 4.5), (4.5, 11.5), (11.5, 11.5)):
        c.bolt(x, y, 0.55, RIM)
    for x, y in PIPS[:pips]:
        c.gem(x + 0.5, y + 0.5, 0.75, colour)
    return c


def hd(scale):
    """Slab textures at scale (2 = 32x) into the HD pack source (#78). Drawn from scratch; DE's texture is not read."""
    tex = H.tex_dir(scale, "block")
    # field_crystal_bottom is no longer shipped (crystal_bottom_<tier> from make_block_bases.py replaced it)
    for i, (name, colour) in enumerate(TIERS.items()):
        side_hd(colour, scale).save(os.path.join(tex, f"field_crystal_side_{name}.png"))
        top_hd(i + 1, colour, scale).save(os.path.join(tex, f"field_crystal_top_{name}.png"))
    side_hd(PURPLE, scale).save(os.path.join(tex, "crystal_catalyst_side.png"))
    top_hd(0, PURPLE, scale).save(os.path.join(tex, "crystal_catalyst_top.png"))


def main():
    scale = H.scale_arg()
    if scale > 1:
        return hd(scale)
    base = Image.open(DE_SIDE).convert("RGBA")
    tex = os.path.join(ASSETS, "textures", "block")
    models = os.path.join(ASSETS, "models", "block")
    no_strip(base).save(os.path.join(tex, "field_crystal_bottom.png"))
    for i, (name, colour) in enumerate(TIERS.items()):
        recolour(base, PURPLE, colour).save(os.path.join(tex, f"field_crystal_side_{name}.png"))
        top(base, i + 1, colour).save(os.path.join(tex, f"field_crystal_top_{name}.png"))
        save_json(os.path.join(models, f"{name}_field_crystal.json"), {
            "parent": "draconicascension:block/field_crystal",
            "textures": {"side": f"draconicascension:block/field_crystal_side_{name}", "top": f"draconicascension:block/field_crystal_top_{name}"}})
    base.save(os.path.join(tex, "crystal_catalyst_side.png"))
    top(base, 0, PURPLE).save(os.path.join(tex, "crystal_catalyst_top.png"))
    save_json(os.path.join(models, "field_crystal.json"), slab_model({
        "side": "draconicascension:block/field_crystal_side_drake", "top": "draconicascension:block/field_crystal_top_drake",
        "bottom": "draconicascension:block/field_crystal_bottom"}))
    save_json(os.path.join(models, "crystal_catalyst.json"), {
        "parent": "draconicascension:block/field_crystal",
        "textures": {"side": "draconicascension:block/crystal_catalyst_side", "top": "draconicascension:block/crystal_catalyst_top"}})

    # self-check: tier strip is where the side face's UV window sees it, and the top has the right pip count
    s = Image.open(os.path.join(tex, "field_crystal_side_draconic.png")).convert("RGB")
    assert 11 <= STRIP_ROW < 16 and s.getpixel((8, STRIP_ROW)) == TIERS["draconic"]
    t = Image.open(os.path.join(tex, "field_crystal_top_chaotic.png")).convert("RGB")
    assert sum(t.getpixel(p) == TIERS["chaotic"] for p in PIPS) == 4
    print("ok")


if __name__ == "__main__":
    main()
