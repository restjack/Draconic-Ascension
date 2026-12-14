"""Crystal Quarry (#511 part 1): its textures at any scale, its models, block states and item models.

python -I tools/make_quarry.py            16x textures into the mod, plus the models, states and item models
python -I tools/make_quarry.py --scale N  the same textures at N x 16 into the HD pack source (2: src/hdpack, 4: src/hdpack64)

All DA's own art, drawn by script in the deco look (tools/deco_hd.py: the graphite grain, frame, bevel and tier
colours of the stone set). No pixels from DE or any other pack; no Pillow.

Textures (textures/block/quarry/):
  casing          the shared Quarry Casing: a steel plate with a cross brace, four bolts and a violet rail
  crystal         the Quarry Crystal: a faceted violet crystal in a graphite collar
  top_<t>         the controller's top: a sunken bore ring in the tier colour round a dark shaft
  side_<t>        the controller's side: a gauge window with three dim bars, tier lines
  side_<t>_on     the same, lit (the multiblock is formed)
  bottom          one shared underside
for t in drake, wyvern, draconic, chaotic, creative.
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import hdkit as H  # noqa: E402
import deco_hd as D  # noqa: E402

TIER_COLOURS = dict(D.TIERS)
TIER_COLOURS["creative"] = (0xFF, 0x6F, 0xB0)  # the Creative pink (CreativeLook.RGB)
TIERS = ["drake", "wyvern", "draconic", "chaotic", "creative"]
GRAPH, GBASE, EDGE, WHITE = D.GRAPH, D.GBASE, D.EDGE, D.WHITE
C = D.C
MOD = "draconicascension"
FAMILY = "quarry"
VIOLET = (0x9A, 0x5C, 0xF0)


def base(s, seed):
    """Graphite with the deco frame and bevel."""
    c = D.grain(H.Canvas(16, 16, s), GRAPH, seed)
    D.frame(c, 0, 0, 15, 15, EDGE)
    D.bevel(c, 1, 1, 14, 14, GBASE)
    return c


def casing(s):
    """The shared casing: a steel plate, a cross brace corner to corner, four bolts, a violet rail across the middle."""
    c = base(s, "qcase")
    c.shade_rect(2, 2, 13, 13, 0.85)
    steel = (88, 86, 102)
    c.line(2.6, 2.6, 13.4, 13.4, 1.1, C(steel, 1.0))
    c.line(13.4, 2.6, 2.6, 13.4, 1.1, C(steel, 0.9))
    if s > 1:
        c.line(2.8, 2.4, 13.6, 13.2, 0.3, C(steel, 1.45))
    c.rect(2, 7.2, 13.9, 8.8, C(GBASE, 0.7))
    c.rect(2.4, 7.6, 13.6, 8.4, C(VIOLET, 0.8))
    if s > 1:
        c.line(2.6, 7.8, 13.4, 7.8, 0.25, H.mix(VIOLET, WHITE, 0.4))
    for cx, cy in ((3.0, 3.0), (13.0, 3.0), (3.0, 13.0), (13.0, 13.0)):
        c.bolt(cx, cy, 0.9, C(GBASE, 1.7))
    return c


def crystal(s):
    """The crystal: a faceted gem standing in a graphite collar."""
    c = base(s, "qcrys")
    c.shade_rect(2, 2, 13, 13, 0.55)
    a = VIOLET
    c.polygon([(8.0, 1.8), (12.4, 6.0), (10.8, 13.6), (5.2, 13.6), (3.6, 6.0)], C(a, 0.7))
    c.polygon([(8.0, 1.8), (12.4, 6.0), (8.0, 7.4)], C(a, 1.05))
    c.polygon([(8.0, 1.8), (8.0, 7.4), (3.6, 6.0)], C(a, 0.9))
    c.polygon([(8.0, 7.4), (10.8, 13.6), (5.2, 13.6)], C(a, 0.55))
    lit = H.mix(a, WHITE, 0.6)
    c.line(8.0, 2.6, 8.0, 6.8, 0.35, lit)
    c.line(5.0, 6.4, 7.4, 7.2, 0.3, lit)
    if s > 1:
        c.disc(7.0, 4.6, 0.45, H.rgba(WHITE, 220))
    c.rect(2, 13.2, 13.9, 13.9, C(GBASE, 0.8))
    return c


def top(t, s):
    """The controller's top: a sunken bore ring in the tier colour round a dark shaft, studs in the corners."""
    c = base(s, "qtop" + t)
    a = TIER_COLOURS[t]
    c.shade_rect(2, 2, 13, 13, 0.8)
    c.ring(8.0, 8.0, 3.6, 5.2, C(a, 0.75))
    c.disc(8.0, 8.0, 3.6, C(EDGE, 1.0))
    c.ring(8.0, 8.0, 1.4, 2.2, C(GBASE, 1.3))
    for k in range(4):  # four teeth of the bore
        x, y = ((8.0, 3.2), (12.8, 8.0), (8.0, 12.8), (3.2, 8.0))[k]
        c.disc(x, y, 0.7, H.mix(a, WHITE, 0.35))
    for cx, cy in ((1.5, 1.5), (14.5, 1.5), (14.5, 14.5), (1.5, 14.5)):
        c.gem(cx, cy, 0.65 if s > 1 else 0.55, C(a, 0.85), glow=False)
    return c


def side(t, s, on):
    """The controller's side: a gauge window with three bars (lit when formed), tier lines, four bolts."""
    c = base(s, "qside" + t)
    a = TIER_COLOURS[t]
    c.shade_rect(4, 3, 11, 12, 0.55)
    if s > 1:
        c.bevel(4, 3, 11, 12, C(GBASE, 0.5), C(GBASE, 1.3))
    for i, y in enumerate((9.6, 7.0, 4.4)):
        f = (0.7 + 0.12 * i) if on else 0.35
        c.rect(5.4, y, 10.6, y + 1.2, C(a, f))
        if on and s > 1:
            c.line(5.5, y + 0.2, 10.5, y + 0.2, 0.3, H.mix(a, WHITE, 0.45))
    for cx, cy in ((2.6, 2.6), (13.4, 2.6), (2.6, 13.4), (13.4, 13.4)):
        c.bolt(cx, cy, 0.8, C(GBASE, 1.7))
    c.line(2.6, 5.2, 2.6, 10.8, 0.6, C(a, 0.8 if on else 0.45))
    c.line(13.4, 5.2, 13.4, 10.8, 0.6, C(a, 0.8 if on else 0.45))
    return c


def bottom(s):
    c = D.grain(H.Canvas(16, 16, s), GRAPH, "qbot")
    D.frame(c, 0, 0, 15, 15, EDGE)
    return c


def save_textures(scale):
    d = H.tex_dir(scale, "block", FAMILY)
    os.makedirs(d, exist_ok=True)
    casing(scale).save(os.path.join(d, "casing.png"))
    crystal(scale).save(os.path.join(d, "crystal.png"))
    bottom(scale).save(os.path.join(d, "bottom.png"))
    n = 3
    for t in TIERS:
        top(t, scale).save(os.path.join(d, f"top_{t}.png"))
        side(t, scale, False).save(os.path.join(d, f"side_{t}.png"))
        side(t, scale, True).save(os.path.join(d, f"side_{t}_on.png"))
        n += 3
    return n


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def write_models():
    a = H.MOD_ASSETS
    for part in ("casing", "crystal"):
        m = f"{MOD}:block/{FAMILY}/{part}"
        write_json(os.path.join(a, "models", "block", FAMILY, f"{part}.json"),
                   {"parent": "minecraft:block/cube_all", "textures": {"all": f"{MOD}:block/{FAMILY}/{part}"}})
        write_json(os.path.join(a, "blockstates", f"quarry_{part}.json"), {"variants": {"": {"model": m}}})
        write_json(os.path.join(a, "items", f"quarry_{part}.json"), {"model": {"type": "minecraft:model", "model": m}})
    for t in TIERS:
        for on in (False, True):
            name = f"{t}_controller" + ("_on" if on else "")
            side_tex = f"{MOD}:block/{FAMILY}/side_{t}" + ("_on" if on else "")
            write_json(os.path.join(a, "models", "block", FAMILY, f"{name}.json"),
                       {"parent": "minecraft:block/cube_bottom_top",
                        "textures": {"top": f"{MOD}:block/{FAMILY}/top_{t}", "side": side_tex,
                                     "bottom": f"{MOD}:block/{FAMILY}/bottom", "particle": side_tex}})
        m = f"{MOD}:block/{FAMILY}/{t}_controller"
        write_json(os.path.join(a, "blockstates", f"{t}_quarry_controller.json"),
                   {"variants": {"formed=false": {"model": m}, "formed=true": {"model": m + "_on"}}})
        write_json(os.path.join(a, "items", f"{t}_quarry_controller.json"), {"model": {"type": "minecraft:model", "model": m}})


if __name__ == "__main__":
    sc = H.scale_arg()
    print("quarry textures at scale %d: %d" % (sc, save_textures(sc)))
    if sc == 1:
        write_models()
        print("models, block states and item models written")
