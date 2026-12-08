"""Crystal light, round 3: the 28 crystal forms from the owner's chart, each as a floating crystal on the IO mount.

Usage: python -I tools/make_deco_light_forms.py
Writes docs/mockups/deco-light-forms.html and docs/mockups/deco-forms/*.png.

A block model can only hold boxes, each turned on one axis by -45, -22.5, 22.5 or 45 degrees, so every form is built
from boxes: stacked layers (square, turned 45 for a diamond, both for an octagon, three for a 12-sided layer),
rectangles that turn as they rise (the tetrahedral forms), or thin plates (the open forms: pedion, pinacoid, dome,
sphenoid). Rendered with tools/make_deco_lights_v2.py, from the model elements the game would load.
"""
import os
import sys

from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import make_deco_lights_v2 as V  # noqa: E402

DOCS = V.DOCS
OUT = os.path.join(DOCS, "deco-forms")
CX = CZ = 8


def layer(y, h, wx, wz=None, turns=(0,)):
    """One horizontal slice: a wx-by-wz box at each of the given Y turns (0 = square, 45 = diamond, ...)."""
    wz = wx if wz is None else wz
    frm, to = (CX - wx / 2, y, CZ - wz / 2), (CX + wx / 2, y + h, CZ + wz / 2)
    return [V.box(frm, to, "crystal", True, ("y", a, (CX, 8, CZ)) if a else None) for a in turns]


def stack(y0, rows, turns=(0,), h=1.0):
    """Layers from the bottom up: each row a width, or (wx, wz), or (wx, wz, turns)."""
    out, y = [], y0
    for r in rows:
        if isinstance(r, (int, float)):
            out += layer(y, h, r, r, turns)
        else:
            out += layer(y, h, r[0], r[1], r[2] if len(r) > 2 else turns)
        y += h
    return out


def plate(cy, w, d, axis=None, angle=0, dx=0, dz=0, t=1):
    """A thin glowing plate (the open forms), optionally tilted on X or Z."""
    frm = (CX - w / 2 + dx, cy - t / 2, CZ - d / 2 + dz)
    to = (CX + w / 2 + dx, cy + t / 2, CZ + d / 2 + dz)
    return [V.box(frm, to, "crystal", True, (axis, angle, (CX + dx, cy, CZ + dz)) if axis else None)]


def blk(wx, wy, wz, cy=10, rot=None):
    return [V.box((CX - wx / 2, cy - wy / 2, CZ - wz / 2), (CX + wx / 2, cy + wy / 2, CZ + wz / 2), "crystal", True, rot)]


def flat(els):
    """One tone per face (the 5-band's middle column), shaded by the face's angle: for the flat-faced forms."""
    for e in els:
        for f in e["faces"].values():
            f.update(uv=[12, 2, 13, 12], texture="#crystal")
    return els


def cbox(wx, wy, wz, rot=None, cy=10):
    """A box centred on the crystal's middle, optionally turned (axis, angle) about that middle."""
    return V.box((CX - wx / 2, cy - wy / 2, CZ - wz / 2), (CX + wx / 2, cy + wy / 2, CZ + wz / 2), "crystal", True,
                 (rot[0], rot[1], (CX, cy, CZ)) if rot else None)


def prisms(R, L):
    """Three square prisms, each turned 45 degrees about its own axis (diamond ends of half-diagonal R), L long."""
    s = R * 2 ** 0.5
    return [cbox(L, s, s, ("x", 45)), cbox(s, s, L, ("z", 45)), cbox(s, L, s, ("y", 45))]


# Flat-faced round forms: unions of turned boxes, so the faces are flat planes, not stair steps.
def rhombic_dodecahedron():
    """The chart's (rhombic) dodecahedron: the three prisms 2R long. Their union keeps twelve rhombic faces and gives
    the six-sided outline of the chart's drawing."""
    return flat(prisms(3.5, 7))


def trapezohedron():
    """The dodecahedron's prisms plus a cube whose corners just show: the extra kite-shaped facets round it off."""
    return flat([cbox(5.6, 5.6, 5.6)] + prisms(3.5, 7))


def trisoctahedron():
    """Short, wide prisms: their ridges cross in six low points, an octahedron with raised faces."""
    return flat(prisms(4, 5))


def hexoctahedron():
    """The trapezohedron plus two upright boxes turned +-22.5 degrees: the most facets, the roundest. Lengths differ
    so no two faces lie in the same plane (no flicker in game)."""
    return flat([cbox(5.4, 5.4, 5.4)] + prisms(3.6, 7.2) + [cbox(4.4, 6.6, 4.4, ("y", 22.5)), cbox(4.4, 6.6, 4.4, ("y", -22.5))])


SQ, DI, OCT, DODEC = (0,), (45,), (0, 45), (0, 22.5, -22.5)
OCT2 = (22.5, -22.5)  # an octagon turned half a step

FORMS = [
    ("pedion", "a single face: one tilted plate", lambda: plate(10, 6, 6, "x", 22.5)),
    ("pinacoid", "two parallel faces: two plates", lambda: plate(7, 6, 6) + plate(13, 6, 6)),
    ("dome", "two faces meeting at a ridge, mirrored across a plane", lambda: plate(10, 6, 4, "x", 22.5, dz=-1.5) + plate(10, 6, 4, "x", -22.5, dz=1.5)),
    ("sphenoid", "two faces related by a 2-fold turn", lambda: plate(9, 6, 4, "x", 22.5) + plate(11, 4, 6, "z", -22.5)),
    ("ditrigonal prism", "an open prism with alternating wide and narrow sides", lambda: layer(6, 8, 5, 5, SQ) + layer(6, 8, 4, 4, DI)),
    ("hexagonal prism", "an open six-sided prism", lambda: layer(6, 8, 5, 5, OCT)),
    ("tetragonal pyramid", "a square pyramid", lambda: stack(6, [6, 5, 4, 3, 2, 1], SQ, 1.5)),
    ("ditetragonal pyramid", "an eight-sided pyramid", lambda: stack(6, [6, 5, 4, 3, 2, 1], OCT, 1.5)),
    ("hexagonal dipyramid", "two six-sided pyramids base to base", lambda: stack(5.5, [1, 2, 3, 4, 5, 4, 3, 2, 1], OCT)),
    ("trigonal trapezohedron", "a twisted double point", lambda: stack(5.5, [(1, 1, SQ), (2, 2, OCT2), (3, 3, DI), (4, 4, OCT2), (4, 4, SQ), (3, 3, OCT2), (2, 2, DI), (1, 1, OCT2)])),
    ("hexagonal scalenohedron", "a tall, sharp double point", lambda: stack(5, [1, 2, 3, 4, 3, 2, 1], OCT, 1.5)),
    ("rhombohedron", "a cube leaning on an edge", lambda: blk(4, 4, 4, 10, ("x", 45, (8, 10, 8))) + blk(4, 4, 4, 10, ("z", 22.5, (8, 10, 8)))),
    ("tetragonal disphenoid", "a wedge that turns as it rises", lambda: stack(5.5, [(6, 1), (5, 2), (4, 3), (3, 4), (2, 5), (1, 6)], SQ, 1.5)),
    ("cube", "a cube", lambda: blk(5, 5, 5, 10)),
    ("octahedron", "two square pyramids base to base", lambda: stack(5.5, [1, 2, 3, 4, 5, 4, 3, 2, 1], SQ)),
    ("dodecahedron", "twelve rhombic faces: three crossed diamond prisms", rhombic_dodecahedron),
    ("tetrahexahedron", "a cube with a low pyramid on every face", lambda: blk(4, 4, 4, 10) + blk(2, 6, 2) + blk(6, 2, 2) + blk(2, 2, 6)),
    ("trapezohedron", "24 kite faces: a round gem, flat faces", trapezohedron),
    ("trisoctahedron", "an octahedron with a low pyramid on each face, flat faces", trisoctahedron),
    ("hexoctahedron", "48 faces: the roundest, flat faces", hexoctahedron),
    ("tetrahedron", "four triangle faces", lambda: stack(7, [(5, 1), (4, 2), (3, 3), (2, 4), (1, 5)], SQ, 1.2)),
    ("tristetrahedron", "a tetrahedron with three faces on each face", lambda: stack(6.5, [(6, 2), (5, 3), (4, 4), (3, 5), (2, 6)], SQ, 1.4)),
    ("deltahedron", "a rounded tetrahedron of kite faces", lambda: stack(6.5, [(5, 2, OCT2), (5, 3), (4, 4, OCT2), (3, 5), (2, 5, OCT2)], SQ, 1.4)),
    ("hextetrahedron", "a tetrahedron with six faces on each face", lambda: stack(6.5, [(6, 2), (5, 3, OCT2), (4, 4), (3, 5, OCT2), (2, 6)], SQ, 1.4)),
    ("gyroid", "24 faces in a twist", lambda: stack(6, [(3, 3, SQ), (5, 5, (22.5,)), (6, 6, DI), (6, 6, (-22.5,)), (5, 5, SQ), (3, 3, (22.5,))], SQ, 1.3)),
    ("pyritohedron", "twelve five-sided faces, like pyrite", lambda: blk(6, 4, 5) + blk(5, 6, 4) + blk(4, 5, 6)),
    ("diploid", "24 faces, pyrite's rounder form", lambda: blk(6, 3, 5) + blk(5, 6, 3) + blk(3, 5, 6) + blk(4, 4, 4, 10, ("y", 45, (8, 10, 8)))),
    ("tetartoid", "a twisted tetrahedral form", lambda: stack(6.5, [(5, 2, (22.5,)), (4, 4, SQ), (2, 5, (-22.5,)), (1, 3, (22.5,))], SQ, 1.6)),
]


def font(n):
    try:
        return ImageFont.truetype("arial.ttf", n)
    except OSError:
        return ImageFont.load_default()


def close(els, t="chaotic", size=300):
    c = V.Canvas(size, size, size * 0.56, size / 2, size * 0.36)
    c.model(els, V.textures(t, True), light=0.9)
    return c.image()


def main():
    os.makedirs(OUT, exist_ok=True)
    rows, gallery = [], []
    for i, (name, blurb, make) in enumerate(FORMS, 1):
        els = V.io_mount() + make()
        key = f"{i:02d}"
        close(els).save(os.path.join(OUT, f"form-{key}-close.png"))
        V.OUT = OUT
        V.sheet(f"f{key}", name, lambda e=els: e)  # writes light-f{key}-tiers/scene/close.png
        n_el = len(els)
        gallery.append((key, name))
        rows.append(f"""<details><summary><b>{i}. {name}</b> <span>{blurb}. {n_el} model elements.</span></summary>
<div class="row"><img src="deco-forms/light-f{key}-tiers.png" width="920" alt="{name}, all tiers">
<img src="deco-forms/light-f{key}-scene.png" width="900" alt="{name}, in a room"></div></details>""")
        print(name, n_el, "elements")
    cards = "\n".join(f'<figure><img src="deco-forms/form-{k}-close.png" width="200" alt="{n}"><figcaption>{int(k)}. {n}</figcaption></figure>'
                      for k, n in gallery)
    html = f"""<!DOCTYPE html>
<html lang="en"><head><meta charset="utf-8"><title>Crystal light: 28 crystal forms</title>
<style>
body{{background:#16141e;color:#d8d4e6;font:15px/1.5 system-ui,sans-serif;margin:0;padding:24px 32px}}
h1{{font-size:24px;margin:0 0 4px}} p{{max-width:860px;color:#aaa4bd}}
.grid{{display:flex;flex-wrap:wrap;gap:10px}} figure{{margin:0;background:#1d1a27;border-radius:8px;padding:6px;text-align:center;width:200px}}
figcaption{{font-size:13px;color:#c9c3da}} img{{image-rendering:pixelated;border-radius:6px}}
details{{margin:8px 0;background:#1d1a27;border-radius:8px;padding:8px 12px}} summary{{cursor:pointer}} summary span{{color:#9a94ad}}
.row{{display:flex;flex-wrap:wrap;gap:12px;margin-top:10px}}
</style></head><body>
<h1>Crystal light: the 28 crystal forms</h1>
<p>Every form from the crystal-forms chart, as the floating crystal on the IO mount (design F/G/H). Minecraft block
models are made of boxes, each turned on one axis only, so each form is built from boxes: stacked layers, layers
that twist, or thin plates for the open forms (pedion, pinacoid, dome, sphenoid). Rendered from the model elements the
game would load. Shown in Chaotic; open a form for all four tiers, lit and off, on a wall, and in a room.</p>
<div class="grid">{cards}</div>
<h1 style="margin-top:28px;font-size:20px">Each form</h1>
{''.join(rows)}
</body></html>
"""
    with open(os.path.join(DOCS, "deco-light-forms.html"), "w", encoding="utf-8", newline="\n") as f:
        f.write(html)
    # overview sheets for the owner: all forms in each tier
    for t in V.TIERS:
        cols, cell = 7, 220
        sheet = Image.new("RGB", (cols * cell, 4 * (cell + 24)), V.BG)
        d = ImageDraw.Draw(sheet)
        for i, (name, _b, make) in enumerate(FORMS):
            x, y = (i % cols) * cell, (i // cols) * (cell + 24)
            sheet.paste(close(V.io_mount() + make(), t, cell), (x, y + 24))
            d.text((x + 8, y + 4), f"{i + 1}. {name}", fill=(220, 216, 232), font=font(15))
        sheet.save(os.path.join(OUT, f"overview-{t}.png"))


if __name__ == "__main__":
    main()
