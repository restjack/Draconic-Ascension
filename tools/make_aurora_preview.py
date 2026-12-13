"""Preview pictures of DA's crystal shader (issue #174), one per crystal, drawn without the game.

Usage: python -I tools/make_aurora_preview.py

Runs the maths of the first look of src/main/resources/assets/draconicascension/shaders/core/aurora_crystal.fsh (the
owner's approved mockup, issue #174 comment of 2026-12-08: two light ribbons). Not updated for #441: the shader now
draws "Caustic veins", so these pictures show the old ribbons. Drawn on DA's own crystal meshes (models/block/crystal.obj and
crystal_half.obj), ray cast in plain Python (no numpy, no Pillow), and writes:

  docs/mockups/art-de-leftovers/aurora-<crystal>.png   one per crystal: every tier (or colour) left to right; top row
                                                       at 0 s, bottom row 1.5 s later (the ribbons have drifted up)

Crystals and colours are the renderers' own (the numbers the Java code passes as the tier colour):
  ward      WardModel.ROSE
  field     FieldCrystalModel.CRYSTAL, tiers Drake .. Chaotic
  solar     SolarModel.TIER, tiers Drake .. Chaotic
  rift      RiftModel.TIER_COLOUR * 0.8, Drake .. Chaotic, Creative, then the Rift Void's violet
  catalyst  CatalystModel.GREEN (the Crystal Network Monitor)
  fusion    RenderTileFusionConductor.ICE

This is a still preview: in game the crystal also turns, the view is from any side, and the blend is the game's.
"""
import math
import os
import struct
import zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MODELS = os.path.join(ROOT, "src", "main", "resources", "assets", "draconicascension", "models", "block")
OUT = os.path.join(ROOT, "docs", "mockups", "art-de-leftovers")

TILE_W, TILE_H, GAP = 96, 150, 6
BG = (16, 14, 22)
ROW_TIMES = (0.0, 1.5)


def rgb(hex_colour, k=1.0):
    return tuple(((hex_colour >> s) & 255) / 255.0 * k for s in (16, 8, 0))


CRYSTALS = {
    "ward": ("crystal_half.obj", [(0.7, 0.05, 0.35)]),
    "field": ("crystal_half.obj", [(0.0, 0.45, 0.42), (0.0, 0.55, 0.52), (0.0, 0.62, 0.58), (0.04, 0.72, 0.66)]),
    "solar": ("crystal.obj", [(0.55, 0.7, 0.95), (0.55, 0.15, 0.95), (1.0, 0.5, 0.08), (0.9, 0.06, 0.12)]),
    "rift": ("crystal.obj", [rgb(c, 0.8) for c in (0x00CCFF, 0xCC1AFF, 0xFFB333, 0xFF1F1F, 0xFF6FB0, 0x5A2A9A)]),
    "catalyst": ("crystal.obj", [(0.12, 0.62, 0.22)]),
    "fusion": ("crystal.obj", [(0.55, 0.8, 1.0)]),
}


# ---------------------------------------------------------------------- vector helpers

def sub(a, b): return (a[0] - b[0], a[1] - b[1], a[2] - b[2])
def add(a, b): return (a[0] + b[0], a[1] + b[1], a[2] + b[2])
def mul(a, k): return (a[0] * k, a[1] * k, a[2] * k)
def dot(a, b): return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
def cross(a, b): return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])


def norm(a):
    l = math.sqrt(dot(a, a)) or 1.0
    return (a[0] / l, a[1] / l, a[2] / l)


def fract(x):
    return x - math.floor(x)


def mix(a, b, k):
    return tuple(x + (y - x) * k for x, y in zip(a, b))


# ---------------------------------------------------------------------- mesh: convex crystal as face planes

def load_planes(name):
    verts, faces = [], []
    with open(os.path.join(MODELS, name), encoding="utf-8") as f:
        for line in f:
            p = line.split()
            if not p:
                continue
            if p[0] == "v":
                verts.append(tuple(float(x) for x in p[1:4]))
            elif p[0] == "f":
                faces.append([int(x.split("/")[0]) - 1 for x in p[1:]])
    centre = mul(tuple(sum(v[i] for v in verts) for i in range(3)), 1.0 / len(verts))
    planes = []
    for face in faces:
        a, b, c = verts[face[0]], verts[face[1]], verts[face[2]]
        n = norm(cross(sub(b, a), sub(c, a)))
        if dot(n, n) < 0.5:
            continue
        if dot(n, sub(a, centre)) < 0:
            n = mul(n, -1)
        d = dot(n, a)
        if not any(dot(n, q[0]) > 0.9999 and abs(q[1] - d) < 1e-4 for q in planes):
            planes.append((n, d))
    ys = [v[1] for v in verts]
    return planes, min(ys), max(ys), max(math.hypot(v[0], v[2]) for v in verts)


def hit(planes, o, d):
    """Entry point and face normal of the ray o + t d into the convex mesh, or None."""
    t_in, t_out, n_in = -1e9, 1e9, None
    for n, dist in planes:
        nd = dot(n, d)
        no = dot(n, o)
        if abs(nd) < 1e-9:
            if no > dist:
                return None
            continue
        t = (dist - no) / nd
        if nd < 0:
            if t > t_in:
                t_in, n_in = t, n
        elif t < t_out:
            t_out = t
    if n_in is None or t_in > t_out:
        return None
    return add(o, mul(d, t_in)), n_in


# ---------------------------------------------------------------------- the shader (same maths as aurora_crystal.fsh)

LIGHT = norm((0.4, 0.7, 0.6))


def aurora(p, n, to_eye, t, bc, far=0.0):
    sharp = 1.0 - 0.55 * max(0.0, min(1.0, far))
    ang = math.atan2(p[2], p[0])
    wave = math.sin(ang * 3.0 + t * 1.2 + p[1] * 4.0) * 0.12 + math.sin(ang * 5.0 - t * 0.8) * 0.05
    x1 = fract(p[1] * 1.1 + wave - t * 0.22) - 0.5
    a1 = math.exp(-x1 * x1 * 90.0 * sharp)
    x2 = fract(p[1] * 1.1 + wave * 1.6 - t * 0.22 + 0.33) - 0.5
    a2 = math.exp(-x2 * x2 * 140.0 * sharp)
    second = mix(bc, (bc[2], bc[0], bc[1]), 0.45)
    c = [bc[i] * 0.14 + bc[i] * a1 * 1.7 + second[i] * a2 * 1.3 + a1 * a1 * 0.35 for i in range(3)]
    rim = (1.0 - abs(dot(n, to_eye))) ** 2
    lit = 0.55 + 0.45 * max(dot(n, LIGHT), 0.0)
    c = [c[i] * lit + bc[i] * rim * 0.9 for i in range(3)]
    alpha = max(0.0, min(1.0, 0.82 + 0.18 * max(a1, a2) + 0.3 * rim))
    return [min(1.0, v) for v in c], alpha


# ---------------------------------------------------------------------- render

def tile(planes, y0, y1, radius, bc, t):
    """One crystal, seen from slightly above, orthographic, fitted in the tile."""
    elev = math.radians(18)
    view = norm((0.35, -math.sin(elev), -math.cos(elev)))  # looking at the crystal, a little from the right
    right = norm(cross(view, (0, 1, 0)))
    up = cross(right, view)
    centre = (0.0, (y0 + y1) / 2, 0.0)
    scale = min((TILE_W - 16) / (2 * radius), (TILE_H - 16) / (y1 - y0))
    to_eye = mul(view, -1)
    px = []
    for j in range(TILE_H):
        row = []
        for i in range(TILE_W):
            u = (i + 0.5 - TILE_W / 2) / scale
            v = (TILE_H / 2 - j - 0.5) / scale
            o = add(add(centre, mul(right, u)), add(mul(up, v), mul(view, -5.0)))
            h = hit(planes, o, view)
            if h is None:
                row.append(BG)
                continue
            c, a = aurora(h[0], h[1], to_eye, t, bc)
            row.append(tuple(BG[k] * (1 - a) + c[k] * 255 * a for k in range(3)))
        px.append(row)
    return px


def sheet(name):
    obj, colours = CRYSTALS[name]
    planes, y0, y1, radius = load_planes(obj)
    w = len(colours) * (TILE_W + GAP) + GAP
    h = len(ROW_TIMES) * (TILE_H + GAP) + GAP
    img = [[BG for _ in range(w)] for _ in range(h)]
    for r, t in enumerate(ROW_TIMES):
        for k, bc in enumerate(colours):
            part = tile(planes, y0, y1, radius, bc, t)
            ox, oy = GAP + k * (TILE_W + GAP), GAP + r * (TILE_H + GAP)
            for j in range(TILE_H):
                img[oy + j][ox:ox + TILE_W] = part[j]
    return img


def write_png(path, px):
    h, w = len(px), len(px[0])
    raw = bytearray()
    for row in px:
        raw.append(0)
        for c in row:
            raw.extend(max(0, min(255, int(round(v)))) for v in c)

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0))
                + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b""))


def main():
    for name in CRYSTALS:
        path = os.path.join(OUT, "aurora-%s.png" % name)
        write_png(path, sheet(name))
        print("wrote", os.path.relpath(path, ROOT))


if __name__ == "__main__":
    main()
