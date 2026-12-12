"""Crystal Laser Drill (#375): the four item textures, their item models and item definitions.

Usage: python -I tools/make_laser_drill.py [--scale 2|4] [--models-only] [--check] [--self-test]
--models-only: write only the JSON (item models, item definitions), not the PNGs.
--check: write nothing; list each JSON file that a run would change and exit 1 if there is one.
--self-test: check every _held model keeps a "display" block, then exit (0 = good).
--scale 2 / 4 (part 5b, run by tools/make_hd_pack.py): the icons and shafts for the HD packs (src/hdpack 32x,
src/hdpack64 64x), drawn natively at that size with tools/hdkit.py (anti-aliased shapes, never an upscale).
Plain Python (tools/pngio.py, no Pillow). DA's own art, drawn here pixel by pixel; no pixels from DE or any other pack.
Look A, "Rift emitter" (owner pick), first pass at 16x:
  textures/item/<tier>_laser_drill.png   16x16: a steel shaft held corner to corner, bottom left to top right, with a
                                         light top edge, a tier-coloured energy strip down the middle, a dark lower
                                         edge and two bright steel bands; at the head a tier crystal (light face
                                         up-left, dark face down-right, a white glint) held in two crossed steel rings.
                                         The Chaotic one is black steel with red cracks.
                                         #401: the Creative one is black steel with a rainbow strip and a white crystal.
  models/item/<tier>_laser_drill.json    handheld, like a tool
Part 5 (item renderer):
  textures/item/<tier>_laser_drill_shaft.png  the same shaft and bands with no crystal or rings, a steel prong at the
                                         top end: what the hand holds, the 3D head is drawn on it by the renderer
  models/item/<tier>_laser_drill_held.json    handheld, layer0 the shaft, and a "display" block that sets how the
                                         shaft sits in first person (#411: HELD_DISPLAY below is the one shared
                                         source; a display block already in the file is kept as it is, so a hand
                                         edit is never lost)
  items/<tier>_laser_drill.json          the flat icon in a GUI slot, on the ground and in a frame; in a hand (and on a
                                         head) the shaft plus the special renderer "draconicascension:laser_drill" (the
                                         turning crystal in its two spinning rings, client/LaserDrillItemRenderer)
"""
import json
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import pngio  # noqa: E402
import hdkit as H  # noqa: E402

ASSETS = os.path.join(HERE, "..", "src", "main", "resources", "assets", "draconicascension")
MOD = "draconicascension"

TIERS = {"drake": 0x3A7DFF, "wyvern": 0x9B4DFF, "draconic": 0xFF8A2A, "chaotic": 0xD0202A}
# #401: the Creative Laser Drill: Chaotic numbers (tier 3), white crystal and beam (LaserDrillLook.CREATIVE_RGB)
CREATIVE = 0xF4F7FF
DRILLS = dict(TIERS, creative=CREATIVE)
# its energy strip, butt to head
RAINBOW = [(0xFF, 0x4A, 0x4A), (0xFF, 0xC8, 0x3A), (0x4A, 0xE0, 0x6A), (0x48, 0x9A, 0xFF), (0xB0, 0x5A, 0xFF)]

STEEL = (0x9A, 0x9E, 0xAA)
STEEL_LIGHT = (0xC8, 0xCC, 0xD6)
STEEL_DARK = (0x44, 0x47, 0x52)
BLACK = (0x26, 0x24, 0x2A)
BLACK_LIGHT = (0x48, 0x44, 0x4C)
BLACK_DARK = (0x12, 0x10, 0x14)
GLINT = (0xFF, 0xFF, 0xFF)


def rgb(c):
    return (c >> 16 & 255, c >> 8 & 255, c & 255)


def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def draw(tier, colour, head=True):
    base = rgb(colour)
    light = mix(base, (255, 255, 255), 0.45)
    dark = mix(base, (0, 0, 0), 0.45)
    chaotic = tier == "chaotic"
    creative = tier == "creative"
    s, sl, sd = (BLACK, BLACK_LIGHT, BLACK_DARK) if chaotic or creative else (STEEL, STEEL_LIGHT, STEEL_DARK)
    px = {}
    # shaft from (1, 14) up to (8, 7): light edge above, energy strip, dark edge below
    for t in range(8):
        x, y = 1 + t, 14 - t
        px[(x, y - 1)] = sl
        strip = RAINBOW[{1: 0, 2: 1, 3: 1, 4: 2, 5: 3, 6: 3}.get(t, 0)] if creative else base
        px[(x, y)] = strip if 1 <= t <= 6 else s
        px[(x + 1, y)] = sd
    for t in (2, 5):  # steel bands across the strip
        x, y = 1 + t, 14 - t
        px[(x, y)] = sl
        px[(x + 1, y)] = s
    if chaotic:  # red cracks in the black steel
        px[(2, 12)] = dark
        px[(6, 9)] = base
        px[(8, 6)] = dark
    if not head:  # part 5: the shaft alone, with a prong the renderer's rings sit on
        px[(9, 6)] = sl
        px[(10, 6)] = sd
        return {p: c for p, c in px.items() if 0 <= p[0] < 16 and 0 <= p[1] < 16}
    # two crossed rings round the head, centre (11.5, 4.5)
    cx, cy = 11.5, 4.5
    for x in range(16):
        for y in range(16):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            ring1 = 3.0 <= math.hypot(dx, dy) <= 4.0
            ring2 = abs(math.hypot(dx / 0.45, dy) - 3.5) <= 0.5
            if ring1 or ring2:
                px[(x, y)] = sd if dy > 0.5 else s
    # the crystal: a small diamond in the middle of the rings
    for (x, y) in ((11, 3), (12, 3), (10, 4), (11, 4), (12, 4), (13, 4), (11, 5), (12, 5), (11, 2), (12, 6)):
        px[(x, y)] = base
    for (x, y) in ((11, 2), (10, 4), (11, 3)):
        px[(x, y)] = light
    for (x, y) in ((12, 6), (13, 4), (12, 5)):
        px[(x, y)] = dark
    px[(11, 3)] = GLINT
    return {p: c for p, c in px.items() if 0 <= p[0] < 16 and 0 <= p[1] < 16}


# ------------------------------------------------------------------ part 5b: HD (32x, 64x), same look, drawn with hdkit

SHAFT_A, SHAFT_B = (1.6, 14.4), (9.3, 6.7)   # logical points: the butt (bottom left) and the head end (top right)
HEAD = (11.5, 4.5)
SQ = math.sqrt(0.5)
DIR = (SQ, -SQ)    # along the shaft, towards the head
NRM = (-SQ, -SQ)   # across it, towards the lit upper-left edge


def _along(u, v):
    """(t along the shaft in logical pixels from the butt, o across it: + towards the lit edge)."""
    du, dv = u - SHAFT_A[0], v - SHAFT_A[1]
    return du * DIR[0] + dv * DIR[1], du * NRM[0] + dv * NRM[1]


def _length():
    return math.hypot(SHAFT_B[0] - SHAFT_A[0], SHAFT_B[1] - SHAFT_A[1])


def _across(t0, t1, o0, o1):
    L = _length()

    def inside(u, v):
        t, o = _along(u, v)
        return t0 * L <= t <= t1 * L and o0 <= o <= o1
    return inside


def _ellipse_ring(cx, cy, a, b, ang, w):
    """Inside test of an elliptic band: semi-axes a (along ang) and b, band width w (logical)."""
    ca, sa = math.cos(ang), math.sin(ang)

    def inside(u, v):
        x, y = u - cx, v - cy
        p, q = x * ca + y * sa, -x * sa + y * ca
        r = math.hypot(p / a, q / b)
        return abs(r - 1) * min(a, b) <= w / 2
    return inside


def draw_hd(tier, colour, s, head=True):
    """The Look A icon (or the shaft alone) at scale s: the same parts as draw(), as anti-aliased shapes."""
    base = H.rgba(rgb(colour))
    light, dark = H.mix(base, (255, 255, 255, 255), 0.45), H.shade(base, 0.55)
    chaotic = tier == "chaotic"
    creative = tier == "creative"
    st, sl, sd = ((BLACK, BLACK_LIGHT, BLACK_DARK) if chaotic or creative else (STEEL, STEEL_LIGHT, STEEL_DARK))
    st, sl, sd = H.rgba(st), H.rgba(sl), H.rgba(sd)
    c = H.Canvas(16, 16, s)
    box = (0, 0, 16, 16)
    w = 1.3  # half width of the shaft
    c.shape(_across(0, 1, -w, w), st, box)
    c.shape(_across(0, 1, w - 0.45, w), sl, box)          # lit upper edge
    c.shape(_across(0, 1, -w, -w + 0.45), sd, box)        # dark lower edge
    # brushed grain on the steel, lighter along the lit side
    L = _length()

    def grain(u, v, old):
        t, o = _along(u, v)
        if not (0 <= t <= L and -w <= o <= w) or old[3] == 0:
            return None
        g = (H.hash01("ld", tier, int(u * s), int(v * s)) - 0.5) * 0.08
        return H.shade(old, 1 + g + 0.06 * o / w)
    c.fn(grain)
    # the energy strip down the middle, brighter in its centre line
    if creative:  # #401: a rainbow strip, one colour after the other from the butt to the head
        n = len(RAINBOW)
        for k, col in enumerate(RAINBOW):
            t0, t1 = 0.12 + 0.78 * k / n, 0.12 + 0.78 * (k + 1) / n
            b = H.rgba(col)
            c.shape(_across(t0, t1, -0.42, 0.42), H.shade(b, 0.55), box)
            c.shape(_across(t0, t1, -0.26, 0.26), b, box)
            c.shape(_across(t0, t1, -0.08, 0.08), H.mix(b, (255, 255, 255, 255), 0.45), box)
    else:
        c.shape(_across(0.12, 0.9, -0.42, 0.42), dark, box)
        c.shape(_across(0.12, 0.9, -0.26, 0.26), base, box)
        c.shape(_across(0.12, 0.9, -0.08, 0.08), light, box)
    for t in (0.3, 0.64):  # two bright steel bands across the strip
        c.shape(_across(t, t + 0.07, -w - 0.1, w + 0.1), sl, box)
        c.shape(_across(t + 0.045, t + 0.07, -w - 0.1, w + 0.1), sd, box)
    c.shape(_across(0, 0.035, -w, w), sd, box)  # the butt's end cap
    if chaotic:  # red cracks in the black steel
        for (x0, y0, x1, y1) in ((2.2, 12.2, 3.4, 12.9), (5.6, 9.9, 6.3, 8.9), (7.8, 6.6, 8.9, 7.4), (4.0, 11.6, 4.6, 10.6)):
            c.line(x0, y0, x1, y1, 0.32, H.rgba(rgb(colour), 230))
    if not head:  # part 5: the shaft alone with a prong; the renderer draws the head
        c.line(SHAFT_B[0] - 0.3, SHAFT_B[1] + 0.3, 10.0, 6.0, 0.9, sl)
        c.line(SHAFT_B[0] - 0.1, SHAFT_B[1] + 0.5, 10.1, 6.2, 0.35, sd)
        return c
    cx, cy = HEAD
    # the ring seen edge-on (its plane holds the shaft line): a thin ellipse along the shaft, back half first
    edge = _ellipse_ring(cx, cy, 3.7, 1.25, -math.pi / 4, 0.7)
    c.shape(lambda u, v: edge(u, v) and (u - cx) + (v - cy) < 0, sd, (cx - 4, cy - 4, cx + 4, cy + 4))
    # the ring facing us: a circle band, lit top left, dark bottom right
    c.shape(lambda u, v: 3.05 <= math.hypot(u - cx, v - cy) <= 3.95, st, (cx - 4, cy - 4, cx + 4, cy + 4))
    c.fn(lambda u, v, old: H.mix(old, sl, 0.6) if old[3] and 3.05 <= math.hypot(u - cx, v - cy) <= 3.95 and (u - cx) + (v - cy) < -2.5 else
         (H.mix(old, sd, 0.6) if old[3] and 3.05 <= math.hypot(u - cx, v - cy) <= 3.95 and (u - cx) + (v - cy) > 2.5 else None),
         int(cx - 4), int(cy - 4), int(cx + 4), int(cy + 4))
    # the crystal: a glow, then a long diamond along the shaft, its lit face up left
    c.disc(cx, cy, 2.6, H.rgba(rgb(colour), 60))
    tip, side = 2.3, 1.25
    p_top = (cx + DIR[0] * tip, cy + DIR[1] * tip)
    p_bot = (cx - DIR[0] * tip, cy - DIR[1] * tip)
    p_l = (cx + NRM[0] * side, cy + NRM[1] * side)
    p_r = (cx - NRM[0] * side, cy - NRM[1] * side)
    c.polygon([p_top, p_l, p_bot], light)
    c.polygon([p_top, p_r, p_bot], dark)
    c.polygon([p_top, (cx + NRM[0] * side * 0.35, cy + NRM[1] * side * 0.35), p_bot, (cx - NRM[0] * side * 0.25, cy - NRM[1] * side * 0.25)], base)
    c.line(p_top[0], p_top[1], p_bot[0], p_bot[1], 0.12, H.mix(base, (255, 255, 255, 255), 0.25))
    c.disc(cx + NRM[0] * 0.55 + DIR[0] * 0.8, cy + NRM[1] * 0.55 + DIR[1] * 0.8, 0.32, (255, 255, 255, 240))  # glint
    # the edge-on ring's front half over the crystal
    c.shape(lambda u, v: edge(u, v) and (u - cx) + (v - cy) >= 0, sl, (cx - 4, cy - 4, cx + 4, cy + 4))
    return c


def main_hd(scale):
    for tier, colour in DRILLS.items():
        name = f"{tier}_laser_drill"
        draw_hd(tier, colour, scale).save(H.tex_dir(scale, "item", name + ".png"))
        draw_hd(tier, colour, scale, head=False).save(H.tex_dir(scale, "item", name + "_shaft.png"))
    print(f"Crystal Laser Drill HD ({16 * scale}x): 5 icons, 5 shafts")


# #411: how the held shaft sits in first person (set by hand in #375 part 5; the Creative one copies the Chaotic one).
# The one shared source for the _held models' "display" block. A display block already in a file wins over this.
HELD_DISPLAY = {
    "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 2.18, 0.76], "scale": [0.51, 0.51, 0.51]},
    "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 2.18, 0.76], "scale": [0.51, 0.51, 0.51]},
}


def json_text(data):
    """indent 2 like json.dump, but a list of plain numbers stays on one line ([0, -90, 25]), as in the hand-edited models."""
    def out(v, ind):
        pad = "  " * (ind + 1)
        if isinstance(v, dict):
            if not v:
                return "{}"
            items = [f"{pad}{json.dumps(k)}: {out(x, ind + 1)}" for k, x in v.items()]
            return "{\n" + ",\n".join(items) + "\n" + "  " * ind + "}"
        if isinstance(v, list):
            if all(isinstance(x, (int, float)) and not isinstance(x, bool) for x in v):
                return "[" + ", ".join(json.dumps(x) for x in v) + "]"
            if not v:
                return "[]"
            return "[\n" + ",\n".join(pad + out(x, ind + 1) for x in v) + "\n" + "  " * ind + "]"
        return json.dumps(v)
    return out(data, 0) + "\n"


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", newline="\n") as f:
        f.write(json_text(data))


def read_json(path):
    try:
        with open(path, encoding="utf-8") as f:
            return json.load(f)
    except (OSError, ValueError):
        return None


def held_model(name, path):
    """The _held model: the shaft, plus the display block already in the file, else the shared HELD_DISPLAY."""
    old = read_json(path)
    display = old.get("display") if isinstance(old, dict) and old.get("display") else HELD_DISPLAY
    return {"parent": "minecraft:item/handheld", "textures": {"layer0": f"{MOD}:item/{name}_shaft"},
            "display": display}


def json_files():
    """(path, data) for every JSON file this script writes."""
    files = []
    for tier in DRILLS:
        name = f"{tier}_laser_drill"
        files.append((os.path.join(ASSETS, "models", "item", name + ".json"),
                      {"parent": "minecraft:item/handheld", "textures": {"layer0": f"{MOD}:item/{name}"}}))
        held = os.path.join(ASSETS, "models", "item", name + "_held.json")
        files.append((held, held_model(name, held)))
        files.append((os.path.join(ASSETS, "items", name + ".json"), item_definition(name, tier)))
    return files


def self_test():
    """#411: fail if a _held model would lose its display block, on disk or in what a run writes."""
    bad = []
    for tier in DRILLS:
        name = f"{tier}_laser_drill"
        path = os.path.join(ASSETS, "models", "item", name + "_held.json")
        old = read_json(path)
        new = held_model(name, path)
        if not new.get("display"):
            bad.append(f"{name}_held: a run would write no display block")
        if isinstance(old, dict) and old.get("display") and new["display"] != old["display"]:
            bad.append(f"{name}_held: a run would change its display block")
        if not (isinstance(old, dict) and old.get("display")):
            bad.append(f"{name}_held: the file on disk has no display block")
    # a new file (or one with no display block) gets the shared one
    if held_model("drake_laser_drill", os.path.join(HERE, "no-such-file.json"))["display"] != HELD_DISPLAY:
        bad.append("the shared HELD_DISPLAY is not used for a new file")
    for b in bad:
        print("FAIL:", b)
    print("make_laser_drill self-test:", "FAILED" if bad else f"ok ({len(DRILLS)} held models keep their display)")
    return 1 if bad else 0


def check():
    """Write nothing; list each JSON file a run would change."""
    changed = []
    for path, data in json_files():
        try:
            with open(path, encoding="utf-8", newline="") as f:
                same = f.read() == json_text(data)
        except OSError:
            same = False
        if not same:
            changed.append(os.path.relpath(path, os.path.join(HERE, "..")))
    for p in changed:
        print("would change:", p)
    print("make_laser_drill check:", f"{len(changed)} JSON file(s) would change" if changed else "no JSON changes")
    return 1 if changed else 0


def main(models_only=False):
    if not models_only:
        for tier, colour in DRILLS.items():
            name = f"{tier}_laser_drill"
            pngio.write_png(os.path.join(ASSETS, "textures", "item", name + ".png"), 16, 16, draw(tier, colour))
            pngio.write_png(os.path.join(ASSETS, "textures", "item", name + "_shaft.png"), 16, 16,
                            draw(tier, colour, head=False))
    for path, data in json_files():
        write_json(path, data)
    print("Crystal Laser Drill: " + ("" if models_only else "5 icons, 5 shafts, ")
          + "their models and item definitions written")


def item_definition(name, tier):
    """Flat icon in a GUI slot, on the ground and in a frame; in hand the shaft and the renderer's 3D head."""
    held = f"{MOD}:item/{name}_held"
    special = {"type": f"{MOD}:laser_drill", "tier": 3, "creative": True} if tier == "creative" \
        else {"type": f"{MOD}:laser_drill", "tier": list(TIERS).index(tier)}
    return {"model": {
        "type": "minecraft:select",
        "property": "minecraft:display_context",
        "cases": [{"when": ["gui", "ground", "fixed"], "model": {"type": "minecraft:model", "model": f"{MOD}:item/{name}"}}],
        "fallback": {"type": "minecraft:composite", "models": [
            {"type": "minecraft:model", "model": held},
            {"type": "minecraft:special", "base": held, "model": special}]}}}


if __name__ == "__main__":
    if "--self-test" in sys.argv:
        sys.exit(self_test())
    if "--check" in sys.argv:
        sys.exit(check())
    if H.scale_arg() > 1:
        main_hd(H.scale_arg())
    else:
        main(models_only="--models-only" in sys.argv)
