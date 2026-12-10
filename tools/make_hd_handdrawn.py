"""HD versions (#78) of the DA block textures that were drawn by hand at 16x and have no 16x script.

Usage: python -I tools/make_hd_handdrawn.py --scale 2|4   (run by tools/make_hd_pack.py; no Pillow needed)
       python -I tools/make_hd_handdrawn.py --preview     (side-by-side sheets in docs/mockups/hd-handdrawn/)
HD only: the 16x files are never rewritten. Every drawer reads its own 16x file pixel by pixel (DA's own art, never a DE
or pack file) for the layout, the colours and the parts, and draws them again at the real size with real detail: fresh
grain in each region's own palette, bevels, lit tier strips, round rings and bolts. Nothing is a nearest-neighbour
upscale. Models and renderers read these textures by 16x UVs, so every part stays on its 16x pixels (times the scale).

  pedestal/column_<tier>, column_gauge_<tier>   Advanced Dislocator Pedestal column: grain rows, dark grooves, lit tier
                                                strips with segment joints (row 4 is the model's trim), light slots or
                                                the gauge window (cols 6-9, rows 5-10; the renderer fills it)
  pedestal/foot                                 dark stone grain with a lit top / left rim and a dark bottom / right one
  pedestal/plate_side_<tier>                    dark grain, the tier strip on row 1 (the model reads rows 0.5 to 2)
  pedestal/top_<tier>                           tier frame, four lit corner pads, a glowing ring round a dark core and
                                                the faint purple flecks
  pedestal_halo                                 the soft glow of make_crystal_shapes.py, worked out per real pixel
                                                (white, glow in the alpha: #219)
  rift_vault/<tier>, <tier>_particle            the Vault's 64 x 64 chest-style sheet and its particle texture: every
                                                colour region of the 16x sheet redrawn with brushed grain on the steel
                                                and a lit / shaded edge (only inside its own model face), single dark
                                                rivet pixels as round bolts; alpha stays 0 / 255
  rift_vault/<tier>_double                      cut from the HD single by make_vault_gui.double_block's rule
The Core Monitor (core_monitor/*) is drawn at every scale by make_slab_assets.py.
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import deco_hd as D  # noqa: E402  (grain helpers of the deco HD textures)
import hdkit as H  # noqa: E402
import pngio  # noqa: E402

SRC = os.path.join(H.MOD_ASSETS, "textures", "block")
TIERS = ("drake", "wyvern", "draconic", "chaotic")
WHITE = (255, 255, 255)


def src(name):
    """A 16x texture as a scale-1 Canvas."""
    return H.load(os.path.join(SRC, name + ".png"))


def pal(c16, x0, y0, x1, y1, skip=()):
    """The colours of a 16x box (inclusive), without the `skip` ones: the palette fresh grain picks from."""
    out = [c16.get(x, y) for y in range(y0, y1 + 1) for x in range(x0, x1 + 1)]
    out = [c for c in out if c[:3] not in [k[:3] for k in skip]]
    return out or [c16.get(x0, y0)]


def lum(c):
    return 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]


def rounded(c, x0, y0, x1, y1, r, col):
    """Anti-aliased rounded rectangle, logical edges [x0, x1] x [y0, y1] (floats)."""
    def inside(u, v):
        dx = max(x0 + r - u, 0, u - (x1 - r))
        dy = max(y0 + r - v, 0, v - (y1 - r))
        return x0 <= u <= x1 and y0 <= v <= y1 and dx * dx + dy * dy <= r * r
    c.shape(inside, col, (x0, y0, x1, y1))


# ------------------------------------------------------------------ Advanced Dislocator Pedestal

def tier_strip(c, row, acc, hi, joints=True):
    """A lit tier strip on one logical row: bright top line, darker lower edge, lighter lens at every 4th pixel (the
    16x one has its light pixel at x = 0, 4, 8, 12)."""
    Y0, Y1 = c.span(row, row)
    f = H.fine(c.s)
    for Y in range(Y0, Y1):
        j = Y - Y0
        for X in range(c.W):
            u = (X + 0.5) / c.s
            col = acc
            if joints:
                d = abs(((u - 0.5) % 4.0) - 0.0)
                d = min(d, 4.0 - d)
                col = H.mix(acc, hi, max(0.0, 1 - d / 0.85))
            if j < f:
                col = H.mix(col, WHITE, 0.3)
            elif j >= c.s - f:
                col = H.shade(col, 0.78)
            c.put(X, Y, col)


def glow_rows(c, row, acc, below):
    """Faint glow of a tier strip on the first fine rows of the band next to it."""
    Y0, Y1 = c.span(row, row)
    f = H.fine(c.s)
    rows = range(Y1, Y1 + f) if below else range(Y0 - f, Y0)
    for Y in rows:
        for X in range(c.W):
            c.blend(X, Y, acc, 0.22)


def column(tier, s, gauge=False):
    name = f"pedestal/column_{'gauge_' if gauge else ''}{tier}"
    c16 = src(name)
    acc, hi = c16.get(1, 4), c16.get(0, 4)
    c = H.Canvas(16, 16, s)
    win = (0x0E, 0x0B, 0x12)
    marks = [] if gauge else [(x, y) for y in range(16) for x in range(16) if lum(c16.get(x, y)) > 105
                              and c16.get(x, y)[:3] not in (acc[:3], hi[:3])]
    skip = [acc, hi, win] + [c16.get(x, y) for x, y in marks]
    for y in range(16):  # fresh grain, row by row, in each row's own 16x palette (keeps the 16x row shading)
        if y in (4, 11):
            continue
        D.grain(c, pal(c16, 0, y, 15, y, skip), f"{name}-{y}", box=(0, y, 15, y), mix_=0.35)
    for y in (3, 12):  # the dark grooves: a shadow line on the side away from the strip
        X0, X1 = c.span(0, 15)
        Y0, Y1 = c.span(y, y)
        Y = Y0 if y == 3 else Y1 - 1
        for X in range(X0, X1):
            c.put(X, Y, H.shade(c.get(X, Y), 0.8))
    tier_strip(c, 4, acc, hi)
    tier_strip(c, 11, acc, hi)
    glow_rows(c, 4, acc, below=True)
    glow_rows(c, 11, acc, below=False)
    body = pal(c16, 0, 5, 15, 6, skip)[0]
    for x, y in marks:  # the little light slots (each is 1 x 2 at 16x)
        if (x, y - 1) in marks:
            continue
        h = 2 if (x, y + 1) in marks else 1
        mark = c16.get(x, y)
        rounded(c, x - 0.12, y - 0.1, x + 1.12, y + h + 0.1, 0.35, H.shade(body, 0.6))
        rounded(c, x + 0.02, y + 0.04, x + 0.98, y + h - 0.04, 0.3, mark)
        rounded(c, x + 0.1, y + 0.12, x + 0.6, y + h * 0.5, 0.2, H.mix(mark, WHITE, 0.3))
    if gauge:  # the gauge window: a dark recess, shadowed top / left, a lit lip bottom / right
        def window(u, v, old):
            return H.mix(win, acc, 0.06 * (v - 5) / 6)
        c.fn(window, 6, 5, 9, 10)
        f = H.fine(s)
        c.bevel(6, 5, 9, 10, H.shade(win, 0.5), H.mix(win, body, 0.45), width=f)
        X0, X1 = c.span(6, 9)
        Y0, Y1 = c.span(5, 10)
        for X in range(X0 - f, X1 + f):  # a dark seam round the window, on the steel
            for Y in (Y0 - 1, Y1):
                c.put(X, Y, H.shade(c.get(X, Y), 0.7))
        for Y in range(Y0, Y1):
            for X in (X0 - 1, X1):
                c.put(X, Y, H.shade(c.get(X, Y), 0.7))
    return c


def foot(s):
    c16 = src("pedestal/foot")
    c = H.Canvas(16, 16, s)
    D.grain(c, pal(c16, 1, 1, 14, 14), "foot", box=(1, 1, 14, 14), mix_=0.4)
    D.grain(c, pal(c16, 0, 0, 15, 0)[:15], "foot-top", box=(0, 0, 15, 0), mix_=0.4)
    D.grain(c, pal(c16, 0, 1, 0, 14), "foot-left", box=(0, 1, 0, 14), mix_=0.4)
    D.grain(c, pal(c16, 15, 0, 15, 15), "foot-right", box=(15, 0, 15, 15), mix_=0.4)
    D.grain(c, pal(c16, 0, 15, 15, 15), "foot-bottom", box=(0, 15, 15, 15), mix_=0.4)
    f = H.fine(s)
    light, dark = H.mix(c16.get(0, 1), WHITE, 0.12), H.shade(c16.get(15, 15), 0.8)
    c.bevel(0, 0, 15, 15, light, dark, width=f)  # a crisp outer edge on the lit / dark rims
    X0, X1 = c.span(1, 14)
    for k in range(f):  # soft shadow under the lit rim, inside the face
        for X in range(X0, X1):
            c.put(X, X0 + k, H.shade(c.get(X, X0 + k), 0.85))
            c.put(X0 + k, X, H.shade(c.get(X0 + k, X), 0.85))
    return c


def plate_side(tier, s):
    name = f"pedestal/plate_side_{tier}"
    c16 = src(name)
    acc = c16.get(0, 1)
    c = H.Canvas(16, 16, s)
    for y0, y1 in ((0, 0), (2, 2), (3, 3), (4, 15)):
        D.grain(c, pal(c16, 0, y0, 15, y1), f"{name}-{y0}", box=(0, y0, 15, y1), mix_=0.35)
    tier_strip(c, 1, acc, H.mix(acc, WHITE, 0.25), joints=False)
    glow_rows(c, 1, acc, below=False)
    glow_rows(c, 1, acc, below=True)
    return c


def top(tier, s):
    name = f"pedestal/top_{tier}"
    c16 = src(name)
    frame_c, pad, ring, core = c16.get(0, 0), c16.get(2, 2), c16.get(7, 4), c16.get(7, 7)
    fill = pal(c16, 1, 1, 14, 14, (frame_c, pad, ring, core))
    base = sorted(fill, key=lum)[len(fill) // 2]
    flecks = [(x, y) for y in range(1, 15) for x in range(1, 15) if c16.get(x, y) in fill
              and c16.get(x, y)[2] > c16.get(x, y)[1] + 20 and lum(c16.get(x, y)) > lum(base) + 6]
    dim = [k for k in fill if (k[0], k[1], k[2]) not in [c16.get(x, y)[:3] for x, y in flecks]]
    c = H.Canvas(16, 16, s)
    D.grain(c, dim, name, box=(1, 1, 14, 14), mix_=0.45)
    f = H.fine(s)
    # the tier frame: a lit outer line, the frame colour, a dark inner line into the recess
    c.frame(0, 0, 15, 15, frame_c)
    c.bevel(0, 0, 15, 15, H.mix(frame_c, WHITE, 0.3), H.shade(frame_c, 0.65), width=f)
    X0, X1 = c.span(1, 14)
    for k in range(f):
        for X in range(X0, X1):
            c.put(X, X0 + k, H.shade(c.get(X, X0 + k), 0.7))
            c.put(X0 + k, X, H.shade(c.get(X0 + k, X), 0.7))
    for x, y in flecks:  # faint purple sparks where the 16x one has them
        col = c16.get(x, y)
        c.disc(x + 0.5, y + 0.5, 0.7, H.rgba(col, 40))
        c.disc(x + 0.5, y + 0.5, 0.42, col)
    for x, y in ((2, 2), (12, 2), (2, 12), (12, 12)):  # the four lit corner pads (2 x 2 at 16x)
        rounded(c, x - 0.15, y - 0.15, x + 2.15, y + 2.15, 0.3, H.rgba(pad, 25))
        rounded(c, x, y, x + 2, y + 2, 0.2, H.shade(pad, 0.7))
        rounded(c, x + 0.15, y + 0.15, x + 1.85, y + 1.85, 0.15, pad)
        rounded(c, x + 0.3, y + 0.28, x + 1.15, y + 0.8, 0.15, H.mix(pad, WHITE, 0.45))
    # the ring (an 8 x 8 octagon at 16x: outer edge 4 px from the centre, the dark core inside)
    c.disc(8, 8, 4.4, H.rgba(ring, 25))
    c.ring(8, 8, 2.85, 4.0, H.shade(ring, 0.6))
    c.ring(8, 8, 3.0, 3.85, ring)
    c.shape(lambda u, v: 3.15 <= math.hypot(u - 8, v - 8) <= 3.6 and (u - 8) + (v - 8) < -1.2,
            H.mix(ring, WHITE, 0.4), (4, 4, 12, 12))  # light on the upper-left of the ring

    def core_fn(u, v, old):
        r = math.hypot(u - 8, v - 8)
        if r > 2.9:
            return None
        return H.mix(core, ring, max(0.0, (r - 2.0) / 0.9) * 0.25)
    c.fn(core_fn, 5, 5, 10, 10)
    c.disc(7.2, 7.2, 0.45, H.rgba(H.mix(ring, WHITE, 0.6), 150))
    return c


# ------------------------------------------------------------------ Pedestal halo

def halo(s):
    """make_crystal_shapes.write_textures' halo (32 x 32, white) per real pixel; the glow is in the alpha, as the 16x
    one (#219: soft alpha, so the eyes type blends it as a glow, not a disc); see-through outside the 16x outline."""
    c16 = src("pedestal_halo")
    c = H.Canvas(32, 32, s)
    for Y in range(c.H):
        for X in range(c.W):
            u, v = (X + 0.5) / s, (Y + 0.5) / s
            r = math.hypot(u - 16, v - 16) / 15.5
            glow = max(0.0, 1 - r) ** 1.6 + 0.45 * math.exp(-((r - .78) / .07) ** 2)
            g = int(255 * min(1.0, glow))
            inside = c16.get(X // s, Y // s)[3] > 0  # the same see-through outline as the 16x one
            c.px[Y * c.W + X] = (255, 255, 255, max(g, 1)) if inside else (0, 0, 0, 0)
    return c


# ------------------------------------------------------------------ Vault sheets

def box_faces(U, V, w, h, d):
    """The six face rectangles (x, y, w, h) of a ModelPart box at texOffs(U, V) (vanilla's cube UV layout)."""
    return [(U + d, V, w, d), (U + d + w, V, w, d), (U, V + d, d, h), (U + d, V + d, w, h),
            (U + d + w, V + d, d, h), (U + 2 * d + w, V + d, w, h)]


# VaultLook: lid texOffs(0, 0) 14x5x14, latch (0, 0) 4x4x1, base (0, 19) 14x10x14, gems (0, 43) (8, 43), inlay (16, 43)
VAULT_FACES = (box_faces(0, 0, 14, 5, 14) + box_faces(0, 0, 4, 4, 1) + box_faces(0, 19, 14, 10, 14)
               + box_faces(0, 43, 2, 2, 1) + box_faces(8, 43, 2, 2, 1) + box_faces(16, 43, 2, 2, 1))


def regions(c16, s, faces, seed):
    """Redraw a flat-colour 16x sheet at scale s, region by region: each logical pixel keeps its colour, steel gets
    brushed grain at the real size, each colour region a lit top / left edge and (if two or more pixels deep) a shaded
    bottom / right one, only against other colours of the same model face. A lone darker pixel inside a region (the
    16x rivets) becomes a round bolt. Alpha stays exactly the 16x alpha (0 or 255)."""
    w, h = c16.lw, c16.lh
    face = [-1] * (w * h)
    for i, (fx, fy, fw, fh) in enumerate(faces):
        for y in range(fy, fy + fh):
            for x in range(fx, fx + fw):
                if 0 <= x < w and 0 <= y < h:
                    face[y * w + x] = i

    def col(x, y):
        return c16.px[y * w + x]

    def same(x, y, nx, ny):
        if not (0 <= nx < w and 0 <= ny < h):
            return False
        return face[ny * w + nx] == face[y * w + x] and col(nx, ny) == col(x, y)

    def run(x, y, dx, dy):
        n = 1
        for sgn in (1, -1):
            k = 1
            while same(x, y, x + sgn * dx * k, y + sgn * dy * k):
                n += 1
                k += 1
        return n

    c = H.Canvas(w, h, s)
    f = H.fine(s)
    bolts = []
    for y in range(h):
        for x in range(w):
            p = col(x, y)
            if p[3] == 0:
                continue
            nb = [(x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)]
            ring = [col(a, b) if 0 <= a < w and 0 <= b < h and face[b * w + a] == face[y * w + x] else None
                    for a, b in nb]
            if ring[0] is not None and all(r == ring[0] for r in ring) and ring[0][3] == 255 \
                    and lum(p) < lum(ring[0]) and max(ring[0][:3]) - min(ring[0][:3]) < 40:
                bolts.append((x, y, p))  # a lone dark pixel in plain steel: a rivet
                p = ring[0]
            neutral = max(p[:3]) - min(p[:3]) < 40
            edge_t, edge_l = not same(x, y, x, y - 1), not same(x, y, x - 1, y)
            edge_b = not same(x, y, x, y + 1) and run(x, y, 0, 1) > 1
            edge_r = not same(x, y, x + 1, y) and run(x, y, 1, 0) > 1
            X0, Y0 = x * s, y * s
            for j in range(s):
                streak = (H.hash01(seed, "row", (Y0 + j) // f) - 0.5) * 0.05
                for i in range(s):
                    X, Y = X0 + i, Y0 + j
                    g = (H.hash01(seed, X // f, Y // f) - 0.5) * (0.12 if neutral else 0.05)
                    q = H.shade(p, 1 + g + (streak if neutral else 0))
                    if (edge_t and j < f) or (edge_l and i < f):
                        q = H.mix(q, WHITE, 0.12 if lum(p) > 60 else 0.08)
                    elif (edge_b and j >= s - f) or (edge_r and i >= s - f):
                        q = H.shade(q, 0.72)
                    c.px[Y * c.W + X] = q
    for x, y, p in bolts:
        c.disc(x + 0.5, y + 0.5, 0.42, p)
        c.disc(x + 0.38, y + 0.38, 0.16, H.mix(col(x + 1, y), WHITE, 0.25))
    for k, q in enumerate(c.px):  # the cut-out stays cut-out
        a = c16.px[(k // c.W // s) * w + (k % c.W) // s][3]
        c.px[k] = q[:3] + (a,)
    return c


def widen(cols, seam):
    """make_vault_gui.widen on column indices: a 14 wide face to 15, the seam side's border dropped."""
    if seam == "end":
        return cols[0:12] + cols[6:9]
    return cols[5:8] + cols[2:14]


def double_hd(single):
    """make_vault_gui.double_block on a Canvas of any scale: the same cuts, by whole logical columns."""
    s = single.s
    out = H.Canvas(128, 64, s)
    for ox, partner_max in ((0, True), (64, False)):
        for Y in range(single.H):
            out.px[Y * out.W + ox * s:Y * out.W + (ox + 64) * s] = single.px[Y * single.W:(Y + 1) * single.W]
        for (U, V, h) in ((0, 0, 5), (0, 19, 10)):
            d, w = 14, 14
            src_ = {"DOWN": (U + d, V, w, d), "UP": (U + d + w, V, w, d), "WEST": (U, V + d, d, h),
                    "NORTH": (U + d, V + d, w, h), "EAST": (U + d + w, V + d, d, h), "SOUTH": (U + 2 * d + w, V + d, w, h)}
            dst = {"DOWN": (U + 14, V), "UP": (U + 29, V), "WEST": (U, V + 14), "NORTH": (U + 14, V + 14),
                   "EAST": (U + 29, V + 14), "SOUTH": (U + 43, V + 14)}
            seam = {"DOWN": "end", "UP": "end", "NORTH": "end", "SOUTH": "start"} if partner_max else \
                {"DOWN": "start", "UP": "start", "NORTH": "start", "SOUTH": "end"}
            faces = {}
            for fn, (sx, sy, fw, fh) in src_.items():  # read every face first, as double_block does
                faces[fn] = [[single.px[(sy * s + Y) * single.W + sx * s:(sy * s + Y) * single.W + (sx + fw) * s]
                              for Y in range(fh * s)], fw]
            for fn, (rows, fw) in faces.items():
                dx, dy = dst[fn]
                cols = widen(list(range(fw)), seam[fn]) if fn in seam else list(range(fw))
                for Y, row in enumerate(rows):
                    for ci, sc in enumerate(cols):
                        base = (dy * s + Y) * out.W + (ox + dx + ci) * s
                        out.px[base:base + s] = row[sc * s:(sc + 1) * s]
    return out


def vault(tier, s):
    return regions(src(f"rift_vault/{tier}"), s, VAULT_FACES, "vault-" + tier)


def vault_particle(tier, s):
    return regions(src(f"rift_vault/{tier}_particle"), s, [(0, 0, 16, 16)], "vault-particle-" + tier)


# ------------------------------------------------------------------ all of them

def textures(s):
    """{path under textures/block: Canvas} for one scale."""
    out = {}
    for t in TIERS:
        out[f"pedestal/column_{t}"] = column(t, s)
        out[f"pedestal/column_gauge_{t}"] = column(t, s, gauge=True)
        out[f"pedestal/plate_side_{t}"] = plate_side(t, s)
        out[f"pedestal/top_{t}"] = top(t, s)
        single = vault(t, s)
        out[f"rift_vault/{t}"] = single
        out[f"rift_vault/{t}_double"] = double_hd(single)
        out[f"rift_vault/{t}_particle"] = vault_particle(t, s)
    out["pedestal/foot"] = foot(s)
    out["pedestal_halo"] = halo(s)
    return out


def check(s, made):
    """Same size as the 16x source times s, and the same alpha shape (a pixel is see-through where its 16x one is)."""
    for name, c in made.items():
        w, h, px = pngio.read_png(os.path.join(SRC, name + ".png"))
        assert (c.W, c.H) == (w * s, h * s), name
        for Y in range(c.H):
            for X in range(c.W):
                assert (c.px[Y * c.W + X][3] == 0) == (px[(Y // s) * w + X // s][3] == 0), (name, X, Y)


def self_test():
    """double_hd at scale 1 gives the shipped 16x double sheets exactly (the same cut rule as double_block)."""
    for t in TIERS:
        d = double_hd(src(f"rift_vault/{t}"))
        assert d.px == src(f"rift_vault/{t}_double").px, f"double_hd differs from rift_vault/{t}_double"


def preview():
    """docs/mockups/hd-handdrawn/<group>.png: each texture as 16x, 32x and 64x side by side, all shown at the same size
    (Z screen pixels per 16x pixel: the 16x one scaled up Z times, the 64x one Z / 4 times)."""
    import make_slab_assets as SL
    zoom = {"pedestal": 8, "small": 8, "vault": 4, "vault_double": 4}
    groups = {
        "pedestal": [f"pedestal/{k}_{t}" for t in ("drake", "chaotic") for k in ("column", "column_gauge",
                                                                                  "plate_side", "top")]
        + ["pedestal/foot", "pedestal/top_wyvern", "pedestal/top_draconic"],
        "vault": [f"rift_vault/{t}" for t in TIERS],
        "vault_double": ["rift_vault/drake_double", "rift_vault/chaotic_double"],
        "small": ["pedestal_halo"] + [f"rift_vault/{t}_particle" for t in TIERS]
        + ["core_monitor/core_monitor_side", "core_monitor/core_monitor_front"],
    }
    made = {s: textures(s) for s in (2, 4)}
    for s in (2, 4):
        made[s]["core_monitor/core_monitor_side"] = SL.core_monitor_side(s)
        made[s]["core_monitor/core_monitor_front"] = SL.core_monitor_front(s)
    out_dir = os.path.join(H.ROOT, "docs", "mockups", "hd-handdrawn")
    bg1, bg2, gap = (40, 40, 48, 255), (58, 58, 68, 255), 8
    for group, names in groups.items():
        cells = []
        for n in names:
            w, h, px = pngio.read_png(os.path.join(SRC, n + ".png"))
            cells.append([(w, h, px, 1), (made[2][n].W, made[2][n].H, made[2][n].px, 2),
                          (made[4][n].W, made[4][n].H, made[4][n].px, 4)])
        Z = zoom[group]
        rowh = [max(h * Z // k for w, h, _, k in row) for row in cells]
        width = gap + 3 * (max(w * Z for w, h, _, _ in (row[0] for row in cells)) + gap)
        height = gap + sum(r + gap for r in rowh)
        sheet = [bg1 if ((x // 8 + y // 8) % 2) else bg2 for y in range(height) for x in range(width)]
        colw = (width - gap) // 3
        y0 = gap
        for row, rh in zip(cells, rowh):
            for i, (w, h, px, k) in enumerate(row):
                z = Z // k
                x0 = gap + i * colw
                for Y in range(h * z):
                    for X in range(w * z):
                        p = px[(Y // z) * w + X // z]
                        a = p[3] / 255
                        j = (y0 + Y) * width + x0 + X
                        b = sheet[j]
                        sheet[j] = tuple(int(p[q] * a + b[q] * (1 - a)) for q in range(3)) + (255,)
            y0 += rh + gap
        pngio.write_png(os.path.join(out_dir, group + ".png"), width, height, sheet)
        print("wrote", os.path.relpath(os.path.join(out_dir, group + ".png"), H.ROOT))


def main():
    if "--preview" in sys.argv:
        return preview()
    scale = H.scale_arg()
    if scale < 2:
        raise SystemExit("HD only: pass --scale 2 or 4 (the 16x files are hand-made and are never rewritten)")
    self_test()
    made = textures(scale)
    check(scale, made)
    out = H.tex_dir(scale, "block")
    for name, c in made.items():
        c.save(os.path.join(out, name + ".png"))
    print(f"{len(made)} hand-drawn textures at {16 * scale}x")


if __name__ == "__main__":
    main()
