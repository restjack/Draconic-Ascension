"""Drake gear art (issue #4 art pass): inventory icons and the skins of the held / worn 3D models, our own pixels.

Usage: python -I tools/make_drake_gear_art.py [--mockup] [path to a Draconic Evolution jar or checkout]

Replaces the first-pass Drake art: the icons were Draconic's Wyvern 2D icons recoloured (tools/make_redesign_items.py,
D3), the 3D skins were hand-made noise placeholders with no script. Everything here is drawn from shapes and colour
maths; no Draconic Evolution or pack pixels are read.

Draconic draws the held tools and the worn chestpiece with its own 3D models (DrakeGearClient bakes them at tier 0)
and reads the skin from textures/item/equipment/draconium_<tool>.png (its spelling "chestpeice"). The only thing we take
from Draconic is WHERE each model part sits on that 32x32 skin: the UV coordinates in its .obj files (geometry, not
art). The script reads them from the Draconic jar in libs/ (or a checkout) to paint each part its own way; without
one it falls back to painting every part of a skin with the body metal.

Pixels the models' base parts use (Draconic's ToolRenderBase: basePart + materialPart below Chaotic):
  pickaxe: handle, head        sword: handle, handle_bauble, hilt, blade_core
  bow: bow_handle, bow_arm     chestpiece: base_model, chevrons (also what the player wears)
The gem, trace and blade parts are drawn by Draconic's shaders in its Draconium colour; their texture
(shader_fallback_draconium.png) only shows with shaders off, so it is a plain Drake-blue energy swirl.

Writes under src/main/resources/assets/:
  draconicascension/textures/item/drake_{pickaxe,sword,bow,chestpiece}.png, drake_bow_pulling_{0,1,2}.png   16x16
  draconicevolution/textures/item/equipment/draconium_{pickaxe,sword,bow,chestpeice}.png, shader_fallback_draconium.png
With --mockup it writes docs/mockups/drake-gear-art.html instead (options A, B and C side by side).
"""
import base64
import glob
import math
import os
import struct
import sys
import zipfile
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, ".."))
DA_ITEM = os.path.join(ROOT, "src", "main", "resources", "assets", "draconicascension", "textures", "item")
DE_EQUIP = os.path.join(ROOT, "src", "main", "resources", "assets", "draconicevolution", "textures", "item", "equipment")
MOCKUP = os.path.join(ROOT, "docs", "mockups", "drake-gear-art.html")

DRAKE = (37, 167, 252)  # DA's Drake tier colour (tools/make_redesign_items.py, the vault, crystals)

# Colour schemes. Keys: body metal h/l/m/d (highlight to dark), trim c/B/b (light to dark), gem G/g, grip k/n,
# outline o, bow string s, arrow a (shaft) f (fletching) w (tip).
OPTIONS = {
    "A": dict(name="Graphite and Drake blue", pick=True,
              note="Dark graphite metal (Netherite's weight) with Drake-blue trims, edges and gem. Reads as a Netherite "
                   "piece that took a Draconium Core; Wyvern's all-purple body stays the next step up.",
              h=(150, 160, 178), l=(104, 112, 130), m=(70, 76, 92), d=(42, 46, 58),
              c=(170, 222, 255), B=DRAKE, b=(16, 92, 168), G=(200, 240, 255), g=(56, 190, 255),
              k=(58, 48, 52), n=(36, 30, 34), o=(14, 14, 20)),
    "B": dict(name="Drake-blue metal", pick=False,
              note="The whole body in Drake blue with silver trims. Brightest, but close to the Rift Crystal and vault "
                   "blues and loses the Netherite link.",
              h=(170, 222, 255), l=(90, 180, 250), m=(37, 130, 220), d=(16, 72, 140),
              c=(236, 240, 246), B=(184, 190, 204), b=(112, 118, 134), G=(255, 255, 255), g=(150, 230, 255),
              k=(40, 46, 62), n=(24, 28, 40), o=(8, 16, 34)),
    "C": dict(name="Navy with glow lines", pick=False,
              note="Near-black navy body with thin cyan lines, like a powered circuit. Strong in the dark, flat and "
                   "hard to read at 16x16 in a bright inventory.",
              h=(60, 74, 104), l=(42, 52, 78), m=(28, 34, 54), d=(16, 20, 34),
              c=(190, 250, 255), B=(80, 220, 255), b=(30, 120, 170), G=(220, 255, 255), g=(80, 230, 255),
              k=(34, 30, 40), n=(20, 18, 26), o=(6, 8, 14)),
}
STRING, SHAFT, FLETCH, TIP = (226, 226, 232), (122, 92, 60), (236, 236, 236), (190, 196, 206)


def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def noise(x, y, seed=0):
    """Small fixed hash in [0, 1): the same pixels every run."""
    n = (x * 374761393 + y * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65536


# ---------------------------------------------------------------------- PNG

def png_bytes(w, h, px):
    """px: dict (x, y) -> (r, g, b[, a]); everything else transparent."""
    raw = bytearray()
    for y in range(h):
        raw.append(0)
        for x in range(w):
            c = px.get((x, y))
            raw.extend((0, 0, 0, 0) if c is None else (tuple(c) + (255,))[:4])

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b""))


def png(path, w, h, px):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(png_bytes(w, h, px))


# ---------------------------------------------------------------------- 16x16 icons
# Each icon is a dict (x, y) -> palette key; the dark outline is added round the filled pixels.

def put(m, x, y, k):
    if 0 < x < 15 and 0 < y < 15:
        m[(x, y)] = k


def pickaxe():
    m = {}
    cx, cy, r = 2.5, 13.5, 11.0  # head: a thick arc round the handle's foot, like every pickaxe icon
    for y in range(16):
        for x in range(16):
            dx, dy = x + .5 - cx, y + .5 - cy
            d, a = math.hypot(dx, dy), math.degrees(math.atan2(-dy, dx))
            if 12 <= a <= 82 and r - 2.3 < d < r + .6:
                end = min(a - 12, 82 - a)
                k = "B" if end < 6 else ("h" if d > r - .2 else ("l" if d > r - 1.2 else "m"))
                if end < 6 and d > r - .3:
                    k = "c"
                put(m, x, y, k)
    for i, x in enumerate(range(2, 10)):  # handle, x + y = 14, a grip stripe every other pixel
        put(m, x, 14 - x, "k" if i % 2 else "n")
        put(m, x + 1, 14 - x, "n" if i % 2 else "k")
    put(m, 1, 13, "B")
    put(m, 2, 13, "b")
    for (x, y), k in {(9, 4): "G", (10, 4): "g", (9, 5): "g", (10, 5): "b", (8, 5): "B", (9, 6): "B"}.items():
        put(m, x, y, k)  # the core gem where the handle meets the head
    return m


def sword():
    m = {}
    for x in range(6, 15):  # blade on x + y = 15, blue fuller, light top edge, dark lower edge
        y = 15 - x
        put(m, x, y, "B" if x < 13 else "c")
        put(m, x - 1, y, "h")
        put(m, x, y + 1, "m")
    put(m, 14, 1, "h")
    for x, y, k in ((2, 9, "b"), (3, 10, "B"), (4, 11, "g"), (5, 12, "B"), (6, 13, "b"), (3, 9, "c"), (6, 12, "d")):
        put(m, x, y, k)  # cross-guard with the gem
    for x, y, k in ((3, 12, "k"), (2, 13, "n"), (1, 14, "B")):  # grip and pommel
        put(m, x, y, k)
    put(m, 4, 12, "d")
    return m


def bow(pull):
    """pull 0 = at rest, 1-3 = the three drawing frames (the string comes back towards the bottom left)."""
    m = {}
    cx, cy, r = 3.5, 11.5, 9.4  # limbs: an arc through (2, 2), (10, 4) and (13, 13), bulging up-right
    for y in range(16):
        for x in range(16):
            dx, dy = x + .5 - cx, y + .5 - cy
            d, a = math.hypot(dx, dy), math.degrees(math.atan2(-dy, dx))
            if -10 <= a <= 100 and r - 1.7 < d < r + .4:
                mid = abs(a - 45)
                k = "n" if mid < 7 else ("k" if mid < 12 else ("B" if mid > 44 else ("l" if d > r - .7 else "m")))
                put(m, x, y, k)
    put(m, 10, 5, "g")  # gem on the grip
    a, b = (2, 2), (12, 13)  # limb tips; the string runs between them through the nock point
    nock = (7 - pull, 8 + pull) if pull else None
    pts = [a, nock, b] if nock else [a, b]
    for p, q in zip(pts, pts[1:]):
        n = max(abs(q[0] - p[0]), abs(q[1] - p[1]))
        for i in range(n + 1):
            x, y = round(p[0] + (q[0] - p[0]) * i / n), round(p[1] + (q[1] - p[1]) * i / n)
            if (x, y) not in m:
                put(m, x, y, "s")
    for p in (a, b):
        put(m, p[0], p[1], "c")
    if nock:  # the arrow lies on x + y = 15 from the nock to past the grip
        tip = 11 + (1 if pull > 1 else 0)
        for x in range(nock[0], tip + 1):
            put(m, x, 15 - x, "a")
        put(m, tip, 15 - tip, "w")
        put(m, tip + 1, 14 - tip, "w")
        put(m, nock[0], 15 - nock[0], "f")
        put(m, nock[0] - 1, 16 - nock[0], "f")
    return m


def chestpiece():
    half = {  # left half (x 1-7), mirrored; V-shaped chevrons and the core gem in the middle
        1: {2: "B", 3: "b"},
        2: {1: "d", 2: "B", 3: "m", 4: "d"},
        3: {1: "d", 2: "m", 3: "l", 4: "m", 5: "d", 6: "m", 7: "m"},
        4: {1: "d", 2: "m", 3: "h", 4: "l", 5: "m", 6: "l", 7: "b"},
        5: {1: "d", 2: "m", 3: "l", 4: "l", 5: "m", 6: "m", 7: "B"},
        6: {3: "d", 4: "m", 5: "l", 6: "B", 7: "G"},
        7: {3: "d", 4: "m", 5: "m", 6: "B", 7: "g"},
        8: {3: "d", 4: "l", 5: "m", 6: "m", 7: "b"},
        9: {3: "d", 4: "B", 5: "l", 6: "m", 7: "m"},
        10: {3: "d", 4: "m", 5: "B", 6: "l", 7: "m"},
        11: {3: "d", 4: "m", 5: "m", 6: "B", 7: "l"},
        12: {4: "d", 5: "m", 6: "m", 7: "B"},
        13: {4: "d", 5: "d", 6: "m", 7: "m"},
    }
    m = {}
    for y, row in half.items():
        for x, k in row.items():
            put(m, x, y, k)
            put(m, 15 - x, y, {"G": "g", "g": "b"}.get(k, k) if x == 7 else k)
    return m


def render_icon(shape, pal):
    px = {}
    for (x, y), k in shape.items():
        px[(x, y)] = {"s": STRING, "a": SHAFT, "f": FLETCH, "w": TIP}.get(k) or pal[k]
    for (x, y) in list(shape):
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            p = (x + dx, y + dy)
            if p not in shape and 0 <= p[0] < 16 and 0 <= p[1] < 16 and shape[(x, y)] != "s":
                px[p] = pal["o"]
    return px


ICONS = {"drake_pickaxe": lambda: pickaxe(), "drake_sword": lambda: sword(), "drake_bow": lambda: bow(0),
         "drake_bow_pulling_0": lambda: bow(1), "drake_bow_pulling_1": lambda: bow(2), "drake_bow_pulling_2": lambda: bow(3),
         "drake_chestpiece": lambda: chestpiece()}


# ---------------------------------------------------------------------- 32x32 model skins

PARTS = {  # skin file -> (obj name, [(group, style)]), painted in this order
    "draconium_pickaxe": ("pickaxe", [("head", "metal"), ("handle", "grip")]),
    "draconium_sword": ("sword", [("blade_core", "metal"), ("hilt", "trim"), ("handle", "grip"), ("handle_bauble", "trim")]),
    "draconium_bow": ("bow", [("bow_arm", "metal"), ("bow_handle", "grip")]),
    "draconium_chestpeice": ("chestpeice", [("base_model", "metal"), ("chevrons", "trim")]),
}


def find_de(arg):
    if arg:
        return arg
    jars = sorted(glob.glob(os.path.join(ROOT, "libs", "Draconic-Evolution-*.jar")))
    if jars:
        return jars[-1]
    sib = os.path.join(ROOT, "..", "Draconic-Evolution")
    return sib if os.path.isdir(sib) else None


def read_obj(de, name):
    rel = f"assets/draconicevolution/models/item/equipment/{name}.obj"
    if de is None:
        return None
    if os.path.isfile(de):
        with zipfile.ZipFile(de) as z:
            return z.read(rel).decode("utf-8", "replace")
    path = os.path.join(de, "src", "main", "resources", *rel.split("/"))
    with open(path, encoding="utf-8") as f:
        return f.read()


def uv_groups(obj_text):
    """group -> list of UV polygons (pixel space on a 32x32 skin, y down)."""
    vt, groups, g = [], {}, None
    for line in obj_text.splitlines():
        p = line.split()
        if not p:
            continue
        if p[0] == "vt":
            vt.append((float(p[1]), float(p[2])))
        elif p[0] == "g":
            g = p[1]
        elif p[0] == "f":
            groups.setdefault(g, []).append([(vt[int(v.split("/")[1]) - 1][0] * 32, (1 - vt[int(v.split("/")[1]) - 1][1]) * 32) for v in p[1:]])
    return groups


def inside(x, y, poly):
    c = False
    for i in range(len(poly)):
        (x1, y1), (x2, y2) = poly[i], poly[(i + 1) % len(poly)]
        if (y1 > y) != (y2 > y) and x < (x2 - x1) * (y - y1) / (y2 - y1) + x1:
            c = not c
    return c


def mask(polys):
    """Pixels of the 32x32 skin that a part's faces cover (4x4 samples a pixel)."""
    out = set()
    for poly in polys:
        xs, ys = [p[0] for p in poly], [p[1] for p in poly]
        for y in range(max(0, int(min(ys)) - 1), min(32, int(max(ys)) + 2)):
            for x in range(max(0, int(min(xs)) - 1), min(32, int(max(xs)) + 2)):
                if any(inside(x + (i + .5) / 4, y + (j + .5) / 4, poly) for i in range(4) for j in range(4)):
                    out.add((x, y))
    return out


def paint(style, cells, pal, px, seed):
    """Fill one part: a top-lit gradient, fine brushed grain, and a 1 px rim round the part's UV island."""
    if not cells:
        return
    ys = [y for _, y in cells]
    y0, y1 = min(ys), max(ys)
    for (x, y) in cells:
        t = (y - y0) / max(1, y1 - y0)
        edge = any((x + dx, y + dy) not in cells for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        grain = noise(x // 2, y, seed) * .18 - .09
        if style == "metal":
            base = mix(pal["l"], pal["d"], min(1, max(0, t * .9 + grain)))
            col = mix(pal["B"], pal["b"], .4) if edge else base
            if not edge and noise(x, y, seed + 11) > .94:
                col = mix(base, pal["h"], .5)  # a few specks of shine
        elif style == "trim":
            col = pal["b"] if edge else mix(pal["c"], pal["B"], min(1, max(0, t + grain)))
        else:  # grip: wrapped bands
            col = pal["o"] if edge else (pal["k"] if (y // 2) % 2 else pal["n"])
            col = mix(col, pal["B"], .25) if (y // 2) % 4 == 0 and not edge else col
        px[(x, y)] = col


def skin(name, pal, de):
    obj, parts = PARTS[name]
    px = {(x, y): mix(pal["m"], pal["d"], noise(x, y, 7) * .3) for y in range(32) for x in range(32)}  # no gaps: mipmaps
    text = read_obj(de, obj)
    if text is None:
        paint("metal", set(px), pal, px, 1)
        return px
    groups = uv_groups(text)
    for i, (group, style) in enumerate(parts):
        paint(style, mask(groups.get(group, [])), pal, px, i + 1)
    return px


def fallback(pal):
    """shader_fallback_draconium: a soft diagonal swirl of Drake blues (only seen with Draconic's shaders off)."""
    px = {}
    for y in range(32):
        for x in range(32):
            t = .5 + .5 * math.sin((x + y) / 32 * 2 * math.pi * 1.5 + math.sin(y / 32 * 2 * math.pi) * 1.2)
            px[(x, y)] = mix(pal["b"], pal["c"], t * .8 + noise(x, y, 3) * .1)
    return px


# ---------------------------------------------------------------------- outputs

def build(key, de):
    pal = OPTIONS[key]
    for name, shape in ICONS.items():
        png(os.path.join(DA_ITEM, name + ".png"), 16, 16, render_icon(shape(), pal))
    for name in PARTS:
        png(os.path.join(DE_EQUIP, name + ".png"), 32, 32, skin(name, pal, de))
    png(os.path.join(DE_EQUIP, "shader_fallback_draconium.png"), 32, 32, fallback(pal))


def scaled(px, w, h, s, bg=None):
    out = {}
    for y in range(h * s):
        for x in range(w * s):
            c = px.get((x // s, y // s), bg)
            if c is not None:
                out[(x, y)] = c
    return out


def uri(px, w, h, s, bg=None):
    return "data:image/png;base64," + base64.b64encode(png_bytes(w * s, h * s, scaled(px, w, h, s, bg))).decode()


def mockup(de):
    cards = []
    for key, pal in OPTIONS.items():
        icons = "".join(f'<figure><img src="{uri(render_icon(f(), pal), 16, 16, 6)}" alt="{n}"><figcaption>{n[6:]}</figcaption></figure>'
                        for n, f in ICONS.items())
        small = "".join(f'<img src="{uri(render_icon(f(), pal), 16, 16, 2)}" alt="">' for n, f in ICONS.items() if "pulling" not in n)
        skins = "".join(f'<figure><img src="{uri(skin(n, pal, de), 32, 32, 4)}" alt="{n}"><figcaption>{n[10:]}</figcaption></figure>'
                        for n in PARTS)
        skins += f'<figure><img src="{uri(fallback(pal), 32, 32, 4)}" alt="fallback"><figcaption>shader fallback</figcaption></figure>'
        pick = ' <span class="pick">Picked</span>' if pal["pick"] else ""
        cards.append(f'<section class="card{" picked" if pal["pick"] else ""}"><h2>Option {key}: {pal["name"]}{pick}</h2>'
                     f'<p>{pal["note"]}</p><h3>Inventory icons (6x)</h3><div class="row">{icons}</div>'
                     f'<h3>At GUI size (2x) on a slot</h3><div class="row slots">{small}</div>'
                     f'<h3>3D model skins (4x, 32x32; Draconic\'s models read these)</h3><div class="row">{skins}</div></section>')
    html = f"""<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>Drake gear art</title>
<style>
:root {{ --bg: #f4f4f7; --card: #ffffff; --ink: #1b1d24; --muted: #5b6070; --line: #d9dbe3; --accent: #2591e0; --slot: #8b8b8b; }}
@media (prefers-color-scheme: dark) {{ :root {{ --bg: #15161b; --card: #1f2128; --ink: #ecedf2; --muted: #a3a7b4; --line: #343744; --accent: #5ab8ff; }} }}
body {{ margin: 0; padding: 24px 16px; background: var(--bg); color: var(--ink); font: 15px/1.5 system-ui, sans-serif; }}
main {{ max-width: 1040px; margin: 0 auto; }}
.card {{ background: var(--card); border: 1px solid var(--line); border-radius: 10px; padding: 16px; margin: 16px 0; }}
.card.picked {{ border: 2px solid var(--accent); }}
.pick {{ background: var(--accent); color: #fff; border-radius: 6px; padding: 2px 8px; font-size: 13px; margin-left: 8px; }}
h3 {{ font-size: 14px; color: var(--muted); margin: 14px 0 6px; }}
.row {{ display: flex; flex-wrap: wrap; gap: 12px; align-items: flex-end; }}
figure {{ margin: 0; text-align: center; font-size: 12px; color: var(--muted); }}
img {{ image-rendering: pixelated; display: block; background: #3a3c46; border-radius: 4px; max-width: 100%; }}
.slots {{ background: var(--slot); padding: 8px; border-radius: 4px; gap: 4px; width: max-content; }}
.slots img {{ background: #8b8b8b; border: 2px solid #555; border-radius: 0; }}
</style></head><body><main>
<h1>Drake gear art (issue #4)</h1>
<p>Our own art for the Drake Pickaxe, Sword, Bow and Chestpiece, made by <code>tools/make_drake_gear_art.py</code>.
It replaces the first pass: icons recoloured from Draconic's Wyvern icons, and noise placeholder skins.
The same shapes in three colour schemes. Draconic's 3D models (held in hand and worn) read the 32x32 skins; the
gem, trace and blade edge are drawn by Draconic's shaders, so only the metal, grip and trim parts are painted.</p>
{"".join(cards)}
<p>Picked: option A (build server, 2026-12-05, needs the owner review). Change the pick in the script's OPTIONS and run it again.</p>
</main></body></html>
"""
    os.makedirs(os.path.dirname(MOCKUP), exist_ok=True)
    with open(MOCKUP, "w", encoding="utf-8", newline="\n") as f:
        f.write(html)


def main(argv):
    args = [a for a in argv if not a.startswith("--")]
    de = find_de(args[0] if args else None)
    if de is None:
        print("no Draconic Evolution jar or checkout found: skins painted without part shapes")
    if "--mockup" in argv:
        mockup(de)
        print("wrote", os.path.relpath(MOCKUP, ROOT))
        return
    build(next(k for k, v in OPTIONS.items() if v["pick"]), de)
    print("wrote", len(ICONS), "icons and", len(PARTS) + 1, "model skins")


if __name__ == "__main__":
    main(sys.argv[1:])
