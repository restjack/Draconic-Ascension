"""DA's own 3D models for the Drake pickaxe, sword, bow and chestpiece (issue #180), drawn without a 3D editor.

Usage: python -I tools/make_drake_meshes.py

Each held model is a Minecraft JSON element model (cuboids, as Blockbench writes them) built from the part lists
below. The tools are laid out on the same diagonal as a 2D tool sprite (handle bottom left, head top right; the bow
like the vanilla bow), so the vanilla "handheld" and "bow" display numbers fit them. Glowing parts (gems, the handle
trace, the blade's fuller) use the vanilla element field "light_emission" (no shader).

All parts are textured from one 32 x 32 sheet of bevelled colour swatches in the Drake colours of
tools/make_drake_gear_art.py (option A: graphite metal, Drake-blue trim, light-blue gems). The worn chestpiece
(DrakeChestpieceModel in Java) has its own 64 x 64 texture, painted here box by box from the boxes in
drakegear/client/DrakeChestpieceLayout.java (DrakeMeshArtTest checks that every box there sits on painted pixels).

Writes under src/main/resources/assets/draconicascension/:
  models/item/drake_mesh/{pickaxe,sword,bow,bow_pulling_0,bow_pulling_1,bow_pulling_2,chestpiece}.json
  textures/item/drake_gear_parts.png         32 x 32 swatch sheet for the held models
  textures/entity/drake_chestpiece.png       64 x 64 worn chestpiece
and docs/mockups/drake-meshes/<item>.png: a plain-Python render of each model (front, as in the hotbar; and turned),
and worn.png (the worn chestpiece on a grey dummy, front and back). Nothing from Draconic Evolution is read.
"""
import importlib.util
import json
import math
import os

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, ".."))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "draconicascension")
MODELS = os.path.join(ASSETS, "models", "item", "drake_mesh")
PARTS_PNG = os.path.join(ASSETS, "textures", "item", "drake_gear_parts.png")
WORN_PNG = os.path.join(ASSETS, "textures", "entity", "drake_chestpiece.png")
MOCKUPS = os.path.join(ROOT, "docs", "mockups", "drake-meshes")

_spec = importlib.util.spec_from_file_location("drake_gear_art", os.path.join(HERE, "make_drake_gear_art.py"))
ART = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(ART)
PAL = ART.OPTIONS["A"]
mix, noise, png = ART.mix, ART.noise, ART.png

# ---------------------------------------------------------------------- swatch sheet
# 4 x 4 swatches of 8 x 8 pixels. name -> (slot, base colour, glows)
SWATCHES = {
    "metal_hi": (0, PAL["h"], False),
    "metal": (1, PAL["l"], False),
    "metal_dark": (2, PAL["m"], False),
    "grip": (3, PAL["k"], False),
    "trim": (4, PAL["B"], False),
    "trim_light": (5, PAL["c"], False),
    "trim_dark": (6, PAL["b"], False),
    "gem": (7, PAL["g"], True),
    "edge": (8, (196, 214, 232), False),  # blade and pick edges: pale steel with a blue cast
    "trace": (9, PAL["B"], True),
    "string": (10, ART.STRING, False),
    "shaft": (11, ART.SHAFT, False),
    "fletch": (12, ART.FLETCH, False),
    "tip": (13, ART.TIP, False),
    "outline": (14, PAL["o"], False),
    "metal_deep": (15, PAL["d"], False),
}
SHEET = 32
CELL = 8


def swatch_pixels(slot, base, glow, seed):
    """8 x 8 bevelled tile: light top-left rim, dark bottom-right rim, a soft vertical shade and a little grain."""
    out = {}
    for y in range(CELL):
        for x in range(CELL):
            if glow:  # bright core fading to the tier blue at the rim
                d = max(abs(x - 3.5), abs(y - 3.5)) / 3.5
                c = mix(PAL["G"], base, d * d)
            else:
                c = mix(base, (255, 255, 255), 0.10 * (1 - y / 7)) if y < 4 else mix(base, (0, 0, 0), 0.10 * (y - 3) / 4)
                if x == 0 or y == 0:
                    c = mix(c, (255, 255, 255), 0.22)
                elif x == CELL - 1 or y == CELL - 1:
                    c = mix(c, (0, 0, 0), 0.35)
                g = (noise(x, y, seed) - 0.5) * 0.10
                c = mix(c, (255, 255, 255) if g > 0 else (0, 0, 0), abs(g))
            out[(x, y)] = c
    return out


def sheet():
    px = {}
    for name, (slot, base, glow) in SWATCHES.items():
        sx, sy = slot % 4 * CELL, slot // 4 * CELL
        for (x, y), c in swatch_pixels(slot, base, glow, slot + 1).items():
            px[(sx + x, sy + y)] = c
    return px


def uv(name):
    slot = SWATCHES[name][0]
    s = 16 / SHEET * CELL  # one swatch in model uv units (0..16)
    u, v = slot % 4 * s, slot // 4 * s
    return [u + 0.25, v + 0.25, u + s - 0.25, v + s - 0.25]  # a hair inside, so no neighbour bleeds in at mip levels


# ---------------------------------------------------------------------- parts
# A part: centre (x, y, z), size (x, y, z), turn about z in degrees (counter-clockwise as seen from the front), swatch.

def box(c, s, sw, turn=0.0):
    return {"c": list(c), "s": list(s), "turn": turn, "sw": sw}


def bar(p1, p2, thick, depth, sw, z=8.0, extra=0.0):
    """A bar in the front plane from p1 to p2 (x, y), thick across, depth front to back, extra length at each end."""
    dx, dy = p2[0] - p1[0], p2[1] - p1[1]
    length = math.hypot(dx, dy) + 2 * extra
    return box(((p1[0] + p2[0]) / 2, (p1[1] + p2[1]) / 2, z), (thick, length, depth), sw, math.degrees(math.atan2(-dx, dy)))


def pickaxe():
    P = [
        box((8, -1.5, 8), (2.5, 1.6, 2.5), "metal_deep"),
        box((8, -2.5, 8), (1.4, 0.6, 1.4), "trim"),
        box((8, 5.5, 8), (1.5, 13, 1.5), "grip"),
        box((8, 0.6, 8), (2, 0.8, 2), "metal"),
        box((8, 3.6, 8), (2, 0.8, 2), "metal"),
        box((8, 7.2, 8), (0.5, 7.5, 1.7), "trace"),
        box((8, 12.4, 8), (2.4, 1.4, 2.4), "trim"),
        box((8, 14.6, 8), (4, 3.2, 3), "metal"),
        box((4.2, 14.9, 8), (4, 2, 2.2), "metal_hi"),
        box((11.8, 14.9, 8), (4, 2, 2.2), "metal_hi"),
        box((4.2, 15.95, 8), (4, 0.3, 1.6), "trim"),
        box((11.8, 15.95, 8), (4, 0.3, 1.6), "trim"),
        box((1.4, 13.9, 8), (2.6, 1.6, 1.6), "edge", 28),
        box((14.6, 13.9, 8), (2.6, 1.6, 1.6), "edge", -28),
        box((0.3, 12.9, 8), (1.2, 1.0, 1.0), "trim_light", 40),
        box((15.7, 12.9, 8), (1.2, 1.0, 1.0), "trim_light", -40),
        box((8, 14.6, 8), (1.6, 1.6, 3.5), "gem", 45),
        box((8, 16.45, 8), (3, 0.5, 2.4), "trim"),
    ]
    return turned(P, -45)


def sword():
    P = [
        box((8, -2.1, 8), (2.4, 1.6, 2.4), "trim"),
        box((8, -2.1, 8), (1.0, 1.0, 2.8), "gem", 45),
        box((8, 1.5, 8), (1.5, 5.6, 1.5), "grip"),
        box((8, 0.4, 8), (1.9, 0.7, 1.9), "metal"),
        box((8, 2.6, 8), (1.9, 0.7, 1.9), "metal"),
        box((8, 5.0, 8), (7, 1.6, 2.6), "metal"),
        box((4.1, 5.6, 8), (1.4, 2.6, 2.2), "trim"),
        box((11.9, 5.6, 8), (1.4, 2.6, 2.2), "trim"),
        box((8, 5.1, 8), (1.7, 1.7, 3.1), "gem", 45),
        box((8, 12.0, 8), (2.4, 12.4, 1.2), "metal"),
        box((6.55, 11.6, 8), (0.7, 11.6, 0.8), "edge"),
        box((9.45, 11.6, 8), (0.7, 11.6, 0.8), "edge"),
        box((8, 11.4, 8), (0.6, 9.6, 1.4), "trace"),
        box((8, 18.1, 8), (2.1, 2.1, 0.9), "edge", 45),
    ]
    return turned(P, -45)


BOW_GRIP_X = 9.0
BOW_UPPER = [(9.2, 10.4), (8.9, 13.6), (8.1, 16.4), (6.9, 18.4)]
BOW_STRING_X = 6.5


def bow(pull=None):
    """pull None: idle; 0, 1, 2: the three pull stages (string drawn back, an arrow on it)."""
    lower = [(x, 16 - y) for x, y in BOW_UPPER]
    P = [
        box((BOW_GRIP_X, 8, 8), (1.9, 4.4, 1.9), "grip"),
        box((BOW_GRIP_X, 10.45, 8), (2.3, 0.6, 2.3), "trim"),
        box((BOW_GRIP_X, 5.55, 8), (2.3, 0.6, 2.3), "trim"),
        box((BOW_GRIP_X + 1.05, 8, 8), (0.6, 1.6, 1.6), "gem", 45),
    ]
    for pts in (BOW_UPPER, lower):
        for i in range(len(pts) - 1):
            thick = 1.5 - 0.2 * i
            P.append(bar(pts[i], pts[i + 1], thick, thick, "metal" if i < 2 else "metal_hi", extra=0.25))
            # depth steps a little per segment, so the joints of two trims never share a front face (z-fighting)
            P.append(bar((pts[i][0] + 0.75, pts[i][1]), (pts[i + 1][0] + 0.75, pts[i + 1][1]), 0.35, 0.9 + 0.06 * i, "trim"))
        tip = pts[-1]
        P.append(box((tip[0], tip[1], 8), (1.4, 1.4, 1.4), "trim_light", 45))
    top, bottom = BOW_UPPER[-1], lower[-1]
    if pull is None:
        P.append(bar((BOW_STRING_X, bottom[1]), (BOW_STRING_X, top[1]), 0.3, 0.3, "string"))
    else:
        nock = (BOW_STRING_X - (1.6, 3.0, 4.2)[pull], 8)
        P.append(bar((BOW_STRING_X, top[1]), nock, 0.3, 0.3, "string"))
        P.append(bar(nock, (BOW_STRING_X, bottom[1]), 0.3, 0.34, "string"))  # deeper: the halves overlap at the nock
        head = (nock[0] + 14.5, 8)
        P.append(bar(nock, head, 0.5, 0.5, "shaft"))
        P.append(box((head[0] + 0.3, 8, 8), (1.4, 1.4, 0.6), "tip", 45))
        P.append(bar((nock[0] + 0.4, 8.55), (nock[0] + 3.0, 8.55), 0.4, 0.22, "fletch"))
        P.append(bar((nock[0] + 0.4, 7.45), (nock[0] + 3.0, 7.45), 0.4, 0.22, "fletch"))
    # built with the belly to +x; the vanilla bow sprite has the belly top left and the string bottom right
    return turned(mirrored(P), -45)


def chestpiece():
    """The item on the ground, in a frame and in the hand: a small chestplate facing south (the front)."""
    P = [
        box((8, 8.2, 8), (8, 10.4, 4.2), "metal"),
        box((8, 9.6, 10.3), (6, 5.6, 0.6), "metal_hi"),
        box((8, 13.6, 8), (5.2, 0.8, 4.4), "metal_deep"),
        box((8, 3.4, 8), (8.4, 1.4, 4.6), "metal_deep"),
        box((8, 3.4, 10.4), (1.6, 1.2, 0.4), "trim"),
        box((2.7, 12.2, 8), (3.2, 3.2, 5.2), "metal_hi"),
        box((13.3, 12.2, 8), (3.2, 3.2, 5.2), "metal_hi"),
        box((2.7, 13.95, 8), (3.4, 0.4, 5.4), "trim"),
        box((13.3, 13.95, 8), (3.4, 0.4, 5.4), "trim"),
        box((8, 11.4, 10.75), (1.9, 1.9, 0.9), "gem", 45),
        box((5.1, 6.2, 10.5), (0.8, 2.2, 0.8), "gem"),
        box((10.9, 6.2, 10.5), (0.8, 2.2, 0.8), "gem"),
        box((8, 8, 5.75), (1, 6, 0.5), "trace"),
    ]
    for y in (7.0, 9.0):  # two chevrons, a V each
        P.append(box((6.6, y + 0.75, 10.75), (3.4, 0.8, 0.5), "trim", -28))
        P.append(box((9.4, y + 0.75, 10.75), (3.4, 0.8, 0.56), "trim", 28))  # a hair deeper: the arms meet in the V
    return P


def mirrored(parts):
    return [dict(p, c=[16 - p["c"][0], p["c"][1], p["c"][2]], turn=-p["turn"]) for p in parts]


def rot2(x, y, deg):
    a = math.radians(deg)
    return x * math.cos(a) - y * math.sin(a), x * math.sin(a) + y * math.cos(a)


def turned(parts, deg):
    """Turn the whole model about the block centre (8, 8) in the front plane."""
    out = []
    for p in parts:
        x, y = rot2(p["c"][0] - 8, p["c"][1] - 8, deg)
        out.append(dict(p, c=[x + 8, y + 8, p["c"][2]], turn=p["turn"] + deg))
    return out


# ---------------------------------------------------------------------- model json

def r3(v):
    return [round(a, 4) for a in v]


def element(p):
    c, s = p["c"], p["s"]
    el = {"from": r3([c[i] - s[i] / 2 for i in range(3)]), "to": r3([c[i] + s[i] / 2 for i in range(3)])}
    turn = round(p["turn"], 4)
    if turn % 360:
        el["rotation"] = {"origin": r3(c), "x": 0, "y": 0, "z": turn}
    if SWATCHES[p["sw"]][2]:
        el["light_emission"] = 15
    el["faces"] = {f: {"uv": uv(p["sw"]), "texture": "#parts"} for f in ("north", "east", "south", "west", "up", "down")}
    return el


HANDHELD = {
    "thirdperson_righthand": {"rotation": [0, -90, 55], "translation": [0, 4, 0.5], "scale": [0.85, 0.85, 0.85]},
    "thirdperson_lefthand": {"rotation": [0, 90, -55], "translation": [0, 4, 0.5], "scale": [0.85, 0.85, 0.85]},
    "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
    "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [1, 1, 1]},
    "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
}
BOW = dict(HANDHELD, **{
    "thirdperson_righthand": {"rotation": [-80, 260, -40], "translation": [-1, -2, 2.5], "scale": [0.9, 0.9, 0.9]},
    "thirdperson_lefthand": {"rotation": [-80, -280, 40], "translation": [-1, -2, 2.5], "scale": [0.9, 0.9, 0.9]},
})
CHEST = {  # like a block, a little larger in the hand
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.3, 0.3, 0.3]},
    "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.6, 0.6, 0.6]},
    "head": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
    "thirdperson_righthand": {"rotation": [75, 225, 0], "translation": [0, 2.5, 0], "scale": [0.42, 0.42, 0.42]},
    "thirdperson_lefthand": {"rotation": [75, 225, 0], "translation": [0, 2.5, 0], "scale": [0.42, 0.42, 0.42]},
    "firstperson_righthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.45, 0.45, 0.45]},
    "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.45, 0.45, 0.45]},
}


def model(parts, display):
    return {
        "credit": "Draconic Ascension, tools/make_drake_meshes.py (#180)",
        "texture_size": [SHEET, SHEET],
        "gui_light": "front",
        "textures": {"parts": "draconicascension:item/drake_gear_parts", "particle": "draconicascension:item/drake_gear_parts"},
        "elements": [element(p) for p in parts],
        "display": display,
    }


ITEMS = {
    "pickaxe": (pickaxe, HANDHELD),
    "sword": (sword, HANDHELD),
    "bow": (lambda: bow(None), BOW),
    "bow_pulling_0": (lambda: bow(0), BOW),
    "bow_pulling_1": (lambda: bow(1), BOW),
    "bow_pulling_2": (lambda: bow(2), BOW),
    "chestpiece": (chestpiece, CHEST),
}

# ---------------------------------------------------------------------- worn chestpiece texture
# The boxes come from DrakeChestpieceLayout.java (one source for place, size and texture spot); this list only says
# which swatch paints each one. Chevron steps all share one 1 x 1 x 1 patch.
LAYOUT_JAVA = os.path.join(ROOT, "src", "main", "java", "dev", "restjack", "draconicascension", "drakegear", "client",
                           "DrakeChestpieceLayout.java")
WORN_SWATCH = {
    "shell": "metal", "belt": "metal_deep", "chest_plate": "metal_hi", "back_plate": "metal", "core_gem": "gem",
    "crystal_right": "gem", "crystal_left": "gem", "chevron": "trim", "spine": "trace", "buckle": "trim",
    "pauldron_right": "metal_hi", "pauldron_left": "metal_hi", "pauldron_trim_right": "trim",
    "pauldron_trim_left": "trim", "sleeve_right": "metal_deep", "sleeve_left": "metal_deep",
}


def worn_boxes():
    """[(name, bone, glow, u, v, x, y, z, w, h, d, grow)] read from the Java layout."""
    import re
    num = r"\s*(-?[\d.]+)F?\s*"
    pat = re.compile(r'(solid|glow)\("(\w+)", Bone\.(\w+),' + ",".join([num] * 9) + r"\)")
    out = []
    with open(LAYOUT_JAVA, encoding="utf-8") as f:
        for m in pat.finditer(f.read()):
            v = [float(a) for a in m.groups()[3:]]
            out.append((m.group(2), m.group(3), m.group(1) == "glow", int(v[0]), int(v[1]), v[2], v[3], v[4],
                        int(v[5]), int(v[6]), int(v[7]), v[8]))
    if not out:
        raise SystemExit("no boxes found in " + LAYOUT_JAVA)
    return out


def worn_swatch(name):
    return WORN_SWATCH["chevron" if name.startswith("chevron") else name]


def face_rects(u, v, w, h, d):
    """Minecraft's box unwrap: up, down, then the four sides (east, north/front, west, south/back)."""
    return [(u + d, v, w, d), (u + d + w, v, w, d), (u, v + d, d, h), (u + d, v + d, w, h),
            (u + d + w, v + d, d, h), (u + d + w + d, v + d, w, h)]


def worn_texture():
    px = {}
    for i, b in enumerate(worn_boxes()):
        u, v, w, h, d, sw = b[3], b[4], b[8], b[9], b[10], worn_swatch(b[0])
        slot, base, glow = SWATCHES[sw]
        tile = swatch_pixels(slot, base, glow, 40 + i)
        for fx, fy, fw, fh in face_rects(u, v, w, h, d):
            for y in range(fh):
                for x in range(fw):
                    # stretch the 8 x 8 tile over the face so every face keeps its bevel
                    tx = 0 if fw == 1 else round(x * (CELL - 1) / (fw - 1))
                    ty = 0 if fh == 1 else round(y * (CELL - 1) / (fh - 1))
                    if fw == 1 or fh == 1:
                        tx, ty = (3 if fw == 1 else tx), (3 if fh == 1 else ty)
                    px[(fx + x, fy + y)] = tile[(tx, ty)]
    return px


# ---------------------------------------------------------------------- preview (plain Python, no Pillow)

def corners(el):
    f, t = el["from"], el["to"]
    pts = {}
    for ix, x in enumerate((f[0], t[0])):
        for iy, y in enumerate((f[1], t[1])):
            for iz, z in enumerate((f[2], t[2])):
                p = [x, y, z]
                r = el.get("rotation")
                if r:
                    o = r["origin"]
                    rx, ry = rot2(p[0] - o[0], p[1] - o[1], r["z"])
                    p = [rx + o[0], ry + o[1], p[2]]
                pts[(ix, iy, iz)] = p
    return pts


# each face: four corner keys from its top-left going clockwise as seen from outside, and its outward normal key
FACES = {
    "south": [(0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1)],
    "north": [(1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0)],
    "east": [(1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1)],
    "west": [(0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0)],
    "up": [(0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)],
    "down": [(0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0)],
}


def view(yaw, pitch):
    def f(p):
        x, z = rot2(p[0] - 8, p[2] - 8, yaw)
        y, z = rot2(p[1] - 8, z, pitch)
        return x, y, z
    return f


def render(models, tex, size, views, bg=(28, 26, 36)):
    """models: list of model dicts drawn side by side, one row per view. Returns a pixel dict and its size."""
    W, H = size * len(models), size * len(views)
    img = {(x, y): bg for x in range(W) for y in range(H)}
    for row, (yaw, pitch) in enumerate(views):
        V = view(yaw, pitch)
        light = (0.35, 0.55, 0.75)
        for col, m in enumerate(models):
            zbuf = {}
            scale = size / 22.0
            ox, oy = col * size + size / 2, row * size + size / 2
            for el in m["elements"]:
                pts = corners(el)
                glow = el.get("light_emission", 0) > 0
                u1, v1, u2, v2 = el["faces"]["north"]["uv"]
                for keys in FACES.values():
                    P = [V(pts[k]) for k in keys]
                    e1 = [P[1][i] - P[0][i] for i in range(3)]
                    e2 = [P[3][i] - P[0][i] for i in range(3)]
                    n = (e1[1] * e2[2] - e1[2] * e2[1], e1[2] * e2[0] - e1[0] * e2[2], e1[0] * e2[1] - e1[1] * e2[0])
                    ln = math.sqrt(sum(a * a for a in n)) or 1
                    n = [a / ln for a in n]
                    if n[2] < 0:  # facing away from the viewer (+z is toward the viewer)
                        n = [-a for a in n]
                    shade = 1.0 if glow else 0.45 + 0.55 * max(0.0, sum(n[i] * light[i] for i in range(3)))
                    S = [(ox + p[0] * scale, oy - p[1] * scale, p[2]) for p in P]
                    UV = [(u1, v1), (u2, v1), (u2, v2), (u1, v2)]
                    for tri in ((0, 1, 2), (0, 2, 3)):
                        raster(img, zbuf, [S[i] for i in tri], [UV[i] for i in tri], tex, shade, W, H)
    return img, W, H


def raster(img, zbuf, s, uvs, tex, shade, W, H):
    (x0, y0, z0), (x1, y1, z1), (x2, y2, z2) = s
    area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0)
    if abs(area) < 1e-9:
        return
    for y in range(max(0, int(min(y0, y1, y2))), min(H, int(max(y0, y1, y2)) + 1)):
        for x in range(max(0, int(min(x0, x1, x2))), min(W, int(max(x0, x1, x2)) + 1)):
            px, py = x + 0.5, y + 0.5
            w0 = ((x1 - px) * (y2 - py) - (x2 - px) * (y1 - py)) / area
            w1 = ((x2 - px) * (y0 - py) - (x0 - px) * (y2 - py)) / area
            w2 = 1 - w0 - w1
            if w0 < 0 or w1 < 0 or w2 < 0:
                continue
            z = w0 * z0 + w1 * z1 + w2 * z2
            if zbuf.get((x, y), -1e9) >= z:
                continue
            zbuf[(x, y)] = z
            u = w0 * uvs[0][0] + w1 * uvs[1][0] + w2 * uvs[2][0]
            v = w0 * uvs[0][1] + w1 * uvs[1][1] + w2 * uvs[2][1]
            c = tex.get((min(SHEET - 1, int(u / 16 * SHEET)), min(SHEET - 1, int(v / 16 * SHEET))), (255, 0, 255))
            img[(x, y)] = tuple(min(255, round(a * shade)) for a in c[:3])


def box_quads(x0, y0, z0, x1, y1, z1, to_view):
    """The six faces of an axis-aligned box as four view-space points each."""
    pts = {(i, j, k): to_view((x0, x1)[i], (y0, y1)[j], (z0, z1)[k]) for i in (0, 1) for j in (0, 1) for k in (0, 1)}
    return [[pts[k] for k in keys] for keys in FACES.values()]


DUMMY = [((-4, -8, -4), (8, 8, 8), (0, 0)), ((-4, 0, -2), (8, 12, 4), (0, 0)), ((-3, -2, -2), (4, 12, 4), (-5, 2)),
         ((-1, -2, -2), (4, 12, 4), (5, 2)), ((-2, 0, -2), (4, 12, 4), (-1.9, 12)), ((-2, 0, -2), (4, 12, 4), (1.9, 12))]
BONE_OFFSET = {"BODY": (0, 0), "RIGHT_ARM": (-5, 2), "LEFT_ARM": (5, 2)}


def worn_preview(tex, size=300):
    """The worn chestpiece on a grey dummy in its rest pose: front, back and a three-quarter view."""
    grey = {(x, y): (112, 112, 120) for x in range(SHEET) for y in range(SHEET)}
    views = [(1, 0), (-1, 0), (1, 35)]  # (front or back, turn in degrees)
    W, H = size * len(views), size
    img = {(x, y): (28, 26, 36) for x in range(W) for y in range(H)}
    light = (0.35, 0.55, 0.75)
    for col, (side, turn) in enumerate(views):
        def to_view(x, y, z, side=side, turn=turn):
            vx, vy, vz = (x, -y, -z) if side > 0 else (-x, -y, z)  # model space: y down, the front is -z
            vx, vz = rot2(vx, vz, turn)
            return vx, vy, vz
        zbuf = {}
        scale = size / 40.0
        ox, oy = col * size + size / 2, size / 2 - 8 * scale
        boxes = [(o[0] + p[0], o[1] + p[1], p[2], o[0] + p[0] + s_[0], o[1] + p[1] + s_[1], p[2] + s_[2], grey, (0, 0, 16, 16), False)
                 for p, s_, o in DUMMY]
        for name, bone, glow, u, v, x, y, z, w, h, d, grow in worn_boxes():
            bx, by = BONE_OFFSET[bone]
            boxes.append((bx + x - grow, by + y - grow, z - grow, bx + x + w + grow, by + y + h + grow, z + d + grow,
                          tex, uv(worn_swatch(name)), glow))
        for x0, y0, z0, x1, y1, z1, t, (u1, v1, u2, v2), glow in boxes:
            for P in box_quads(x0, y0, z0, x1, y1, z1, to_view):
                e1 = [P[1][i] - P[0][i] for i in range(3)]
                e2 = [P[3][i] - P[0][i] for i in range(3)]
                n = (e1[1] * e2[2] - e1[2] * e2[1], e1[2] * e2[0] - e1[0] * e2[2], e1[0] * e2[1] - e1[1] * e2[0])
                ln = math.sqrt(sum(a * a for a in n)) or 1
                n = [a / ln for a in n]
                if n[2] < 0:
                    n = [-a for a in n]
                shade = 1.0 if glow else 0.45 + 0.55 * max(0.0, sum(n[i] * light[i] for i in range(3)))
                S = [(ox + p[0] * scale, oy - p[1] * scale, p[2]) for p in P]
                UV = [(u1, v1), (u2, v1), (u2, v2), (u1, v2)]
                for tri in ((0, 1, 2), (0, 2, 3)):
                    raster(img, zbuf, [S[i] for i in tri], [UV[i] for i in tri], t, shade, W, H)
    return img, W, H


def main():
    tex = sheet()
    png(PARTS_PNG, SHEET, SHEET, tex)
    png(WORN_PNG, 64, 64, worn_texture())
    os.makedirs(MODELS, exist_ok=True)
    built = {}
    for name, (make, display) in ITEMS.items():
        m = model(make(), display)
        built[name] = m
        with open(os.path.join(MODELS, name + ".json"), "w", newline="\n") as f:
            json.dump(m, f, indent=1)
            f.write("\n")
    os.makedirs(MOCKUPS, exist_ok=True)
    views = [(0, 0), (35, 22)]  # front (as in the hotbar), then turned to show the depth
    for group, names in (("pickaxe", ["pickaxe"]), ("sword", ["sword"]), ("chestpiece", ["chestpiece"]),
                         ("bow", ["bow", "bow_pulling_0", "bow_pulling_1", "bow_pulling_2"])):
        img, W, H = render([built[n] for n in names], tex, 220, views)
        png(os.path.join(MOCKUPS, group + ".png"), W, H, img)
    img, W, H = worn_preview(tex)
    png(os.path.join(MOCKUPS, "worn.png"), W, H, img)
    print("wrote", len(ITEMS), "models, 2 textures and previews in", os.path.relpath(MOCKUPS, ROOT))


if __name__ == "__main__":
    main()
