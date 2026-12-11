"""Launch Pads (#357): their textures at any scale, their models, block states and item models, and a preview sheet.

python -I tools/make_launch_pads.py            16x textures into the mod, plus the models, states and item models
python -I tools/make_launch_pads.py --scale N  the same textures at N x 16 into the HD pack source (2: src/hdpack, 4: src/hdpack64)
python -I tools/make_launch_pads.py --preview DIR   a preview sheet there instead (not shipped)

All DA's own art, drawn by script in the deco look (tools/deco_hd.py: the graphite grain, frame, bevel and tier
colours of the stone set, like the #355 and #356 scripts). No pixels from DE or any other pack; no Pillow.

Textures (textures/block/launch_pad/), per tier t (drake, wyvern, draconic, chaotic, creative):
  top_<t>_<deg>   the plate's top for each launch angle (LaunchMath.ANGLES: 90, 75, 60, 45, 30): a ring and a dot for
                  straight up, else 1 to 4 chevrons pointing the way it throws (north in the texture; the block state
                  turns the model), so a flatter, farther throw shows more chevrons
  side_<t>        the plate's edge (the model uses its bottom 4 rows): lit lip, graphite, a tier stripe, dark foot
  bottom          one shared underside
Creative uses the four tier colours in turn.
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import hdkit as H  # noqa: E402
import deco_hd as D  # noqa: E402

TIER_COLOURS = dict(D.TIERS)
ORDER = list(D.TIERS)  # drake, wyvern, draconic, chaotic
TIERS = ORDER + ["creative"]
ANGLES = (90, 75, 60, 45, 30)  # LaunchMath.ANGLES, same order
DEFAULT_ANGLE = 60  # LaunchMath.DEFAULT_ANGLE: the item model shows this one
GRAPH, GBASE, EDGE, WHITE = D.GRAPH, D.GBASE, D.EDGE, D.WHITE
C = D.C
MOD = "draconicascension"


def colour(t, i=0):
    """The accent of tier t; Creative takes the tier colours in turn (i picks one)."""
    return TIER_COLOURS[t] if t in TIER_COLOURS else TIER_COLOURS[ORDER[i % len(ORDER)]]


def chevrons(deg):
    """How many chevrons the top of an angle shows: 0 (ring) straight up, then 1 to 4 as the throw gets flatter."""
    return ANGLES.index(deg)


def top(t, deg, s):
    """The plate's top for one angle."""
    c = D.grain(H.Canvas(16, 16, s), GRAPH, "lpad" + t)
    D.frame(c, 0, 0, 15, 15, EDGE)
    D.bevel(c, 1, 1, 14, 14, GBASE)
    # the sunken launch field: a shade darker, its own thin inner frame
    c.shade_rect(3, 3, 12, 12, 0.82)
    if s > 1:
        c.bevel(3, 3, 12, 12, C(GBASE, 0.6), C(GBASE, 1.25))
    for i, (cx, cy) in enumerate(((2.0, 2.0), (13.0, 2.0), (13.0, 13.0), (2.0, 13.0))):  # tier studs in the corners
        if s == 1:
            c.put(int(cx), int(cy), C(colour(t, i), 0.75))
        else:
            c.gem(cx + 0.5, cy + 0.5, 0.7, C(colour(t, i), 0.85), glow=False)
    n = chevrons(deg)
    w = 1.0 if s == 1 else 1.2
    if n == 0:
        # straight up: a ring and a bright dot
        a = colour(t, 0)
        if s == 1:
            for X, Y in ((6, 4), (7, 4), (8, 4), (9, 5), (10, 6), (10, 7), (10, 8), (9, 9), (8, 10), (7, 10), (6, 10),
                         (5, 9), (4, 8), (4, 7), (4, 6), (5, 5)):
                c.put(X, Y, C(a, 0.95))
            c.put(7, 7, H.mix(a, WHITE, 0.45))
        else:
            if t == "creative":
                for i in range(4):
                    c.shape(lambda u, v, q=i: 2.9 ** 2 <= (u - 7.5) ** 2 + (v - 7.5) ** 2 <= 4.1 ** 2
                            and ((u >= 7.5) == (q in (1, 2))) and ((v >= 7.5) == (q in (2, 3))), C(colour(t, i), 0.95),
                            (3, 3, 12, 12))
            else:
                c.ring(7.5, 7.5, 2.9, 4.1, C(a, 0.95))
            c.disc(7.5, 7.5, 1.3, H.mix(colour(t, 0), WHITE, 0.45))
            c.disc(7.2, 7.2, 0.5, H.mix(colour(t, 0), WHITE, 0.8))
        return c
    ya = 7.5 - n  # the front chevron's tip; one-pixel lines on 16x pixel centres, 45 degrees
    for i in range(n):
        y = ya + 2 * i
        a = colour(t, i)
        col = H.mix(a, WHITE, 0.4) if i == 0 else C(a, 0.95 - 0.1 * i)
        if s == 1:
            for k in range(4):
                c.put(7 - k, int(y + k), col)
                c.put(7 + k, int(y + k), col)
        else:
            c.line(4.5, y + 3, 7.5, y, w, col)
            c.line(7.5, y, 10.5, y + 3, w, col)
            # a soft glow under the front chevron only
            if i == 0:
                c.line(5.2, y + 2.9, 7.5, y + 0.6, 0.35, H.mix(a, WHITE, 0.75))
                c.line(7.5, y + 0.6, 9.8, y + 2.9, 0.35, H.mix(a, WHITE, 0.75))
    return c


def side(t, s):
    """The plate's edge; rows 12-15 show: lit lip, graphite, the tier stripe, dark foot. Rows above: plain graphite."""
    c = D.grain(H.Canvas(16, 16, s), GRAPH, "lpads" + t)
    D.row(c, 0, 15, 12, C(GBASE, 1.3), 1.15, 0.95)
    if t == "creative":
        for i in range(4):
            D.row(c, i * 4, i * 4 + 3, 14, colour(t, i), 1.25, 0.8)
    else:
        D.row(c, 0, 15, 14, colour(t), 1.25, 0.8)
    D.row(c, 0, 15, 15, EDGE, 1.2, 0.9)
    return c


def bottom(s):
    c = D.grain(H.Canvas(16, 16, s), GRAPH, "lpadb")
    D.frame(c, 0, 0, 15, 15, EDGE)
    return c


def tex_dir(scale):
    return H.tex_dir(scale, "block", "launch_pad")


def save_textures(scale):
    d = tex_dir(scale)
    os.makedirs(d, exist_ok=True)
    n = 0
    for t in TIERS:
        for deg in ANGLES:
            top(t, deg, scale).save(os.path.join(d, f"top_{t}_{deg}.png"))
            n += 1
        side(t, scale).save(os.path.join(d, f"side_{t}.png"))
        n += 1
    bottom(scale).save(os.path.join(d, "bottom.png"))
    return n + 1


# ---------------------------------------------------------------- models, block states, item models (16x run only)
def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def model(t, deg):
    side_tex = f"{MOD}:block/launch_pad/side_{t}"
    faces = {"down": {"uv": [0, 0, 16, 16], "texture": "#bottom", "cullface": "down"},
             "up": {"uv": [0, 0, 16, 16], "texture": "#top"}}
    for f in ("north", "south", "west", "east"):
        faces[f] = {"uv": [0, 12, 16, 16], "texture": "#side", "cullface": f}
    return {"parent": "minecraft:block/block",
            "textures": {"particle": "#side", "top": f"{MOD}:block/launch_pad/top_{t}_{deg}", "side": side_tex,
                         "bottom": f"{MOD}:block/launch_pad/bottom"},
            "elements": [{"from": [0, 0, 0], "to": [16, 4, 16], "faces": faces}]}


def write_models():
    a = H.MOD_ASSETS
    for t in TIERS:
        for deg in ANGLES:
            write_json(os.path.join(a, "models", "block", "launch_pad", f"{t}_{deg}.json"), model(t, deg))
        variants = {}
        for i, deg in enumerate(ANGLES):
            for f, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
                v = {"model": f"{MOD}:block/launch_pad/{t}_{deg}"}
                if y:
                    v["y"] = y
                variants[f"angle={i},facing={f}"] = v
        write_json(os.path.join(a, "blockstates", f"{t}_launch_pad.json"), {"variants": variants})
        write_json(os.path.join(a, "items", f"{t}_launch_pad.json"),
                   {"model": {"type": "minecraft:model", "model": f"{MOD}:block/launch_pad/{t}_{DEFAULT_ANGLE}"}})


# ---------------------------------------------------------------- preview sheet (for the hub; not shipped)
def iso(t, deg, s, scale_px=3):
    """A rough tilted view of the pad: its top squashed to half height over its edge, for the sheet only."""
    tp, sd = top(t, deg, s), side(t, s)
    W = 16 * s * scale_px
    out = H.Canvas(16 * scale_px, 16 * scale_px, s, (0, 0, 0, 0))
    th = W // 2  # top drawn at half height
    eh = 4 * s * scale_px // 2
    oy = (out.H - th - eh) // 2
    for Y in range(th):
        for X in range(W):
            sx, sy = X * tp.W // W, Y * tp.H // th
            out.put(X, oy + Y, tp.get(sx, sy))
    for Y in range(eh):
        for X in range(W):
            sx, sy = X * sd.W // W, 12 * s + Y * 4 * s // eh
            out.put(X, oy + th + Y, H.shade(sd.get(sx, sy), 0.8))
    return out


def preview(out_dir, s=4):
    """Per tier a row: the five angle tops (90 to 30 degrees) and the edge at 64 px; then per tier the 60 degree top at
    16x, 32x and 64x (each shown 64 px), and a tilted view of each tier's pad."""
    gap, cell = 4, 16 * s
    rows = [[top(t, deg, s) for deg in ANGLES] + [side(t, s)] for t in TIERS]
    sizes = []
    for t in TIERS:
        row_ = []
        for k in (1, 2, 4):
            c = top(t, DEFAULT_ANGLE, k)
            up = H.Canvas(16, 16, s)
            for Y in range(up.H):
                for X in range(up.W):
                    up.put(X, Y, c.get(X * c.W // up.W, Y * c.H // up.H))
            row_.append(up)
        sizes.append(row_)
    tilted = [iso(t, DEFAULT_ANGLE, 2, 2) for t in TIERS]
    cols = max(len(rows[0]), len(sizes[0]))
    W = gap + cols * (cell + gap) + (tilted[0].W + gap)
    Hh = gap + (len(rows) + len(sizes)) * (cell + gap)
    sheet = H.Canvas(W, Hh, 1, (20, 18, 28, 255))

    def put(c, ox, oy):
        for Y in range(c.H):
            for X in range(c.W):
                p = c.get(X, Y)
                if p[3]:
                    sheet.put(ox + X, oy + Y, p)
    for j, row_ in enumerate(rows + sizes):
        for i, c in enumerate(row_):
            put(c, gap + i * (cell + gap), gap + j * (cell + gap))
    for j, c in enumerate(tilted):
        put(c, gap + cols * (cell + gap), gap + j * (cell + gap))
    os.makedirs(out_dir, exist_ok=True)
    path = os.path.join(out_dir, "launch_pads_preview.png")
    sheet.save(path)
    return path


if __name__ == "__main__":
    if "--preview" in sys.argv:
        print(preview(sys.argv[sys.argv.index("--preview") + 1]))
    else:
        sc = H.scale_arg()
        print("launch pad textures at scale %d: %d" % (sc, save_textures(sc)))
        if sc == 1:
            write_models()
            print("models, block states and item models written")
