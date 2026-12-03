"""Item art from the 2026-12-02 redesign picks (mockups/redesign-5.html): D3 + S4.

D3: Drake gear inventory icons = Draconic's own Wyvern 2D icons with the purples moved to Drake blue
    (the 3D held model is Draconic's, see DrakeGearClient). Source: the DE fork's 2d_item_models pack.
S4: "Rift Edge" scythes. 16x16 icon per tier with an animated rune shimmer (8 frames), plus a held model
    built from the icon pixels (blade 1px, handle 2px thick, runes glow).

Run from the repo root:  python tools/make_redesign_items.py [path to Draconic-Evolution checkout]
"""
import colorsys, json, math, sys
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/draconicascension"
DE = Path(sys.argv[1] if len(sys.argv) > 1 else "E:/Modding/Draconic-Evolution")
DE2D = DE / "src/main/resources/2d_item_models/assets/draconicevolution/textures/item/tools"

TIERS = {  # c, lite, dark: same as the mockup and the rest of DA's tier art
    "drake": ((37, 167, 252), (170, 222, 255), (6, 30, 64)),
    "wyvern": ((148, 72, 255), (215, 182, 255), (38, 12, 78)),
    "draconic": ((255, 138, 32), (255, 214, 150), (78, 30, 0)),
    "chaotic": ((226, 28, 58), (255, 140, 150), (24, 2, 8)),
}
RIFT, RIFTL, OUTLINE = (255, 95, 174), (255, 190, 225), (16, 12, 22)


def mix(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


# ---------------- D3: Drake icons ----------------
def drake_icons():
    for piece in ("pickaxe", "sword", "bow", "chestpiece"):
        im = Image.open(DE2D / f"wyvern_{piece}.png").convert("RGBA")
        px = im.load()
        for y in range(im.height):
            for x in range(im.width):
                r, g, b, a = px[x, y]
                h, l, s = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
                if a and s > .2 and 240 < h * 360 < 320:
                    nr, ng, nb = colorsys.hls_to_rgb(203 / 360, min(.85, l * 1.45 + .04), min(1, s * 1.2))
                    px[x, y] = (round(nr * 255), round(ng * 255), round(nb * 255), a)
        im.save(ASSETS / f"textures/item/drake_{piece}.png")


# ---------------- S4: Rift Edge scythes ----------------
HANDLE, HANDLE_D = (92, 62, 48), (58, 38, 30)
BLADE = dict(cx=12.5, cy=9.5, r=9.5, w=3.6, a0=-2.95, a1=-1.4)
H0, H1, GEM, RUNES = (13, 2), (2, 14), (12, 2), [(9, 4), (7, 5), (5, 4)]


def scythe_pixels(tier):
    """{(x,y): (rgb, kind)} kind: blade | edge | handle | gem | rune"""
    c, lite, dark = TIERS[tier]
    steel, mid, dk = mix((200, 206, 222), lite, .25), mix((120, 124, 150), c, .35), mix((60, 58, 80), dark, .3)
    m = {}
    for i in range(14):
        x, y = H0[0] + (H1[0] - H0[0]) * i / 13, H0[1] + (H1[1] - H0[1]) * i / 13
        m[(round(x), round(y))] = (c if i % 3 == 0 else (HANDLE_D if i % 2 else HANDLE), "handle")
    b = BLADE
    for y in range(16):
        for x in range(16):
            dx, dy = x + .5 - b["cx"], y + .5 - b["cy"]
            r, a = math.hypot(dx, dy), math.atan2(dy, dx)
            if not b["a0"] <= a <= b["a1"]:
                continue
            q = (a - b["a0"]) / (b["a1"] - b["a0"])
            th = b["w"] * min(1, (1 - q) * 2.2)
            if b["r"] - th < r <= b["r"] + .5:
                m[(x, y)] = (steel, "edge") if r > b["r"] - .9 else ((mid if r > b["r"] - th * .55 else dk), "blade")
    gx, gy = GEM
    m[(gx, gy)], m[(gx + 1, gy)], m[(gx, gy + 1)], m[(gx + 1, gy + 1)] = (lite, "gem"), (c, "gem"), (c, "gem"), (dark, "gem")
    for x, y in RUNES:
        if (x, y) in m:
            m[(x, y)] = (RIFT, "rune")
    for y in range(16):  # outline where empty touches filled
        for x in range(16):
            if (x, y) not in m and any((x + a, y + b2) in m and m[(x + a, y + b2)][1] != "outline" for a, b2 in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                m[(x, y)] = (OUTLINE, "outline")
    return m


FRAMES = 8


def scythe_texture(tier, m):
    im = Image.new("RGBA", (16, 16 * FRAMES))
    edge = sorted((p for p, (_, k) in m.items() if k == "edge"), key=lambda p: (p[0], p[1]))
    for f in range(FRAMES):
        glint = edge[int(f / FRAMES * len(edge))] if edge else None
        for (x, y), (col, kind) in m.items():
            if kind == "rune":
                col = mix(RIFT, RIFTL, .5 + .5 * math.sin(f / FRAMES * 2 * math.pi + x))
            elif kind == "edge" and glint and abs(x - glint[0]) + abs(y - glint[1]) <= 1:
                col = mix(col, (255, 255, 255), .7 if (x, y) == glint else .35)
            im.putpixel((x, y + 16 * f), col + (255,))
    im.save(ASSETS / f"textures/item/{tier}_scythe.png")
    (ASSETS / f"textures/item/{tier}_scythe.png.mcmeta").write_text(
        json.dumps({"animation": {"frametime": 3, "interpolate": True}}, indent=2) + "\n", newline="\n")


def held_model(tier, m):
    """Pixel elements: one per horizontal run of the same kind group. Handle 2px thick, rest 1px, runes glow."""
    tex = f"draconicascension:item/{tier}_scythe"
    group = lambda k: "handle" if k in ("handle", "gem") else ("rune" if k == "rune" else "blade")
    elements = []
    for y in range(16):
        x = 0
        while x < 16:
            if (x, y) not in m:
                x += 1
                continue
            g, x0 = group(m[(x, y)][1]), x
            while x < 16 and (x, y) in m and group(m[(x, y)][1]) == g:
                x += 1
            z0, z1 = (7, 9) if g == "handle" else (7.5, 8.5)
            uv = [x0, y, x, y + 1]
            el = {"from": [x0, 15 - y, z0], "to": [x, 16 - y, z1],
                  "faces": {"north": {"uv": [x, y, x0, y + 1], "texture": "#0"}, "south": {"uv": uv, "texture": "#0"},
                            "up": {"uv": uv, "texture": "#0"}, "down": {"uv": uv, "texture": "#0"},
                            "west": {"uv": [x0, y, x0 + 1, y + 1], "texture": "#0"}, "east": {"uv": [x - 1, y, x, y + 1], "texture": "#0"}}}
            if g == "rune":
                el["light_emission"] = 15
                el["shade"] = False
            elements.append(el)
    model = {
        "texture_size": [16, 16], "textures": {"0": tex, "particle": tex}, "elements": elements,
        "display": {  # vanilla handheld, scaled up: it is a big two-hand weapon
            "thirdperson_righthand": {"rotation": [0, -90, 55], "translation": [0, 5, 1], "scale": [1.1, 1.1, 1.1]},
            "thirdperson_lefthand": {"rotation": [0, 90, -55], "translation": [0, 5, 1], "scale": [1.1, 1.1, 1.1]},
            "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.6, 0.6, 0.6]},
            "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 3.2, 1.13], "scale": [0.6, 0.6, 0.6]},
            "ground": {"translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
            "fixed": {"rotation": [0, 180, 0], "scale": [1, 1, 1]},
        },
    }
    (ASSETS / f"models/item/{tier}_scythe_held.json").write_text(json.dumps(model, indent=1) + "\n", newline="\n")
    item = {"model": {"type": "minecraft:select", "property": "minecraft:display_context",
                      "cases": [{"when": ["gui", "ground", "fixed"], "model": {"type": "minecraft:model", "model": f"draconicascension:item/{tier}_scythe"}}],
                      "fallback": {"type": "minecraft:model", "model": f"draconicascension:item/{tier}_scythe_held"}}}
    (ASSETS / f"items/{tier}_scythe.json").write_text(json.dumps(item, indent=2) + "\n", newline="\n")


if __name__ == "__main__":
    drake_icons()
    for t in TIERS:
        px = scythe_pixels(t)
        scythe_texture(t, px)
        held_model(t, px)
    print("done")
