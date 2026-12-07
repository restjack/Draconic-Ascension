"""Crystal Pendant mockup: a block-sized cuboid model of a hoop pendant, rendered spinning once per tier.

Writes docs/mockups/pendant/:
  pendant.obj/.mtl        the model (mockup only, not in the mod); smooth parts need an OBJ, not cuboid JSON
  pendant_spin.gif/.webp  all tiers side by side, one full turn
  sheet_<tier>.png        48-frame sprite sheets for pendant.html (drag to turn)
  textures/<tier>_*.png   the 16x textures the render uses

Design, bottom to top: smooth inverted square crystal pyramid, square metal plate, hexagonal collar with triangle
cut-outs, hexagonal prism crystal with a smooth rounded six-sided point, a 16-gon hoop of 22.5-degree segments rising from the plate corners, a small loop on top.
Art is drawn here from DA's tier accents (the same values make_block_bases.py samples); nothing is read from
Draconic Evolution or Brandon's Core.
"""
import colorsys
import math
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "docs", "mockups", "pendant")

TIERS = ["drake", "wyvern", "draconic", "chaotic", "creative"]
ACCENT = {"drake": (0x48, 0xB8, 0xFF), "wyvern": (0xA5, 0x64, 0xFF), "draconic": (0xFF, 0x9D, 0x3E),
          "chaotic": (0xE9, 0x38, 0x51), "creative": (0xFF, 0xFF, 0xFF)}
STEEL = (0x9A, 0x9A, 0xA2)
METAL = {"drake": (0x9C, 0xA8, 0xBA), "wyvern": (0x8C, 0x7C, 0xB0), "draconic": (0xC8, 0x9A, 0x58),
         "chaotic": (0x40, 0x3A, 0x48), "creative": (0xD8, 0xD8, 0xE2)}
FRAMES = 48


def mix(a, b, f):
    return tuple(a[i] * (1 - f) + b[i] * f for i in range(3))


def rainbow(k, phase=0.0):
    return tuple(v * 255 for v in colorsys.hsv_to_rgb((k + phase) % 1.0, 0.8, 1.0))


# ---------- textures: float RGBA (16,16,4); alpha 0 = hole, channel 4 (separate mask) = emissive ----------
def tex_metal(t, plate=False):
    rng = np.random.default_rng(7)
    m = METAL[t]
    img = np.zeros((16, 16, 4))
    for y in range(16):
        row = 1.0 + 0.06 * math.sin(y * 2.3) + rng.uniform(-0.03, 0.03)
        for x in range(16):
            img[y, x, :3] = [c * (row + rng.uniform(-0.03, 0.03)) for c in m]
    img[..., 3] = 1
    if plate:  # rim on the plate's own 8x8 footprint (texels 4..11), tier trim inset
        trim = ACCENT[t]
        for i in range(4, 12):
            img[4, i, :3] = img[i, 4, :3] = mix(m, (255, 255, 255), 0.35)
            img[11, i, :3] = img[i, 11, :3] = [c * 0.6 for c in m]
        for i in range(6, 10):
            for y, x in ((6, i), (9, i), (i, 6), (i, 9)):
                img[y, x, :3] = rainbow((x + y) / 14) if t == "creative" else trim
        img[8, 4:12, :3] = [mix(m, (255, 255, 255), 0.2)] * 8  # side faces sample row 8: a bright band
    return np.clip(img / 255 * [1, 1, 1, 255], 0, 1)


def tex_collar(t):
    """8x4 cut-out band, 2x-dense texels on each hexagonal collar face: two triangles between solid rims."""
    img = tex_metal(t)
    holes = ["........", "..#...#.", ".###.###", "........"]
    for y, row in enumerate(holes):
        for x, ch in enumerate(row):
            if ch == "#":
                img[y, x, 3] = 0
    img[0, :8, :3] *= 1.25
    img[3, :8, :3] *= 0.75
    return np.clip(img, 0, 1)


def tex_crystal(t, frame=0):
    rng = np.random.default_rng(3)
    img = np.ones((16, 16, 4))
    for y in range(16):
        for x in range(16):
            a = rainbow((x + y) / 20, frame / FRAMES) if t == "creative" else ACCENT[t]
            # smooth stone: soft top-to-bottom gradient, faint cloudiness, a few bright flecks
            c = mix(a, (255, 255, 255), 0.42 - 0.03 * y + rng.uniform(-0.05, 0.05))
            if rng.random() < 0.035:
                c = mix(a, (255, 255, 255), 0.8)
            img[y, x, :3] = [v / 255 for v in c]
    return img


# ---------- model ----------
def box(f, t, tex, rot=None, uv=None):
    e = {"from": list(f), "to": list(t), "tex": tex}
    if rot:
        e["rotation"] = rot
    if uv:
        e["uv"] = uv
    return e


def ring(r, y, n=6, start=30):
    return [np.array([8 + r * math.cos(math.radians(start + 360 * k / n)), y,
                      8 + r * math.sin(math.radians(start + 360 * k / n))]) for k in range(n)]


def poly(pts, tex, uv=None, u0=None, v0=None):
    """A flat polygon; its first edge runs along the texture's u. Auto UV: 1 texel per unit, v running downhill."""
    pts = [np.array(p, float) for p in pts]
    if uv is None:
        e1 = (pts[1] - pts[0]) / np.linalg.norm(pts[1] - pts[0])
        n = np.cross(pts[1] - pts[0], pts[2] - pts[0])
        e2 = np.cross(n / np.linalg.norm(n), e1)
        e2 = -e2 if e2[1] > 0 else e2
        uv = [(u0 + (p - pts[0]) @ e1, v0 + (p - pts[0]) @ e2) for p in pts]
    return {"pts": pts, "uv": uv, "tex": tex}


def build_model(loop=True):
    """Cuboids (plate, hoop, loop) and polygons (smooth pyramid, hex collar, hex crystal with rounded point)."""
    els, polys = [], []
    # Inverted square pyramid: smooth faces from the plate's underside (y=7) to a sharp tip at y=0.
    base = [(4.5, 7, 4.5), (11.5, 7, 4.5), (11.5, 7, 11.5), (4.5, 7, 11.5)]
    for i in range(4):
        polys.append(poly([base[i], base[(i + 1) % 4], (8, 0, 8)], "crystal", u0=4.5, v0=8))
    els.append(box((4, 7, 4), (12, 8, 12), "plate"))
    # Hexagonal collar with triangle cut-outs (2x-dense texels), both sides drawn.
    top, bot = ring(2.0, 9.6), ring(2.0, 8)
    for i in range(6):
        j = (i + 1) % 6
        polys.append(poly([top[i], top[j], bot[j], bot[i]], "collar", uv=[(0, 0), (8, 0), (8, 4), (0, 4)]))
    # Hexagonal prism crystal with a smooth, rounded six-sided point.
    rings = [ring(1.5, 8), ring(1.5, 12.3), ring(1.1, 12.95), ring(0.6, 13.45)]
    side = 1.5  # hexagon side = circumradius
    for lo, hi in zip(rings, rings[1:]):
        for i in range(6):
            j = (i + 1) % 6
            polys.append(poly([hi[i], hi[j], lo[j], lo[i]], "crystal", u0=8 - side / 2, v0=16 - hi[0][1]))
    for i in range(6):
        j = (i + 1) % 6
        polys.append(poly([rings[-1][i], rings[-1][j], (8, 13.8, 8)], "crystal", u0=8 - side / 2, v0=16 - 13.45))
    # Hoop: 16-gon in the x/y plane through the plate's top corners (4,8) and (12,8).
    cy = 10.4
    r = math.hypot(4, cy - 8)
    seg = 2 * r * math.sin(math.radians(11.25)) + 0.15
    for k in range(-2, 11):
        th = k * 22.5
        cx_, cy_ = 8 + r * math.cos(math.radians(th)), cy + r * math.sin(math.radians(th))
        phi = (th + 90) % 180
        phi = phi - 180 if phi > 90 else phi  # tangent angle in (-90, 90]
        if abs(phi) <= 45:
            f, to, ang = (cx_ - seg / 2, cy_ - 0.25, 7.75), (cx_ + seg / 2, cy_ + 0.25, 8.25), phi
        else:
            f, to, ang = (cx_ - 0.25, cy_ - seg / 2, 7.75), (cx_ + 0.25, cy_ + seg / 2, 8.25), phi - 90 * np.sign(phi)
        rot = {"origin": [round(cx_, 4), round(cy_, 4), 8], "axis": "z", "angle": float(ang)} if ang else None
        els.append(box([round(v, 4) for v in f], [round(v, 4) for v in to], "metal", rot))
    top = cy + r - 0.1  # bail loop, perpendicular to the hoop
    for f, to in (((7.85, top, 7.4), (8.15, top + 0.3, 8.6)), ((7.85, top + 0.7, 7.4), (8.15, top + 1.0, 8.6)),
                  ((7.85, top, 7.4), (8.15, top + 1.0, 7.7)), ((7.85, top, 8.3), (8.15, top + 1.0, 8.6))):
        if loop:
            els.append(box([round(v, 4) for v in f], [round(v, 4) for v in to], "metal"))
    for e in els[1:]:  # everything after the plate is the hoop (and loop): the part that can spin on its own
        e["ring"] = True
    return els, polys



# ---------- software renderer (orthographic, z-buffer, nearest texels) ----------
def rotmat(axis, deg):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    return {"x": np.array([[1, 0, 0], [0, c, -s], [0, s, c]]), "y": np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]]),
            "z": np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])}[axis]


def faces(e):
    (x1, y1, z1), (x2, y2, z2) = e["from"], e["to"]
    o = lambda *p: np.array(p, float)
    # (origin corner, U edge, V edge, outward normal, auto uv rect) per Minecraft's auto-UV rule
    fs = [(o(x2, y2, z1), o(x1 - x2, 0, 0), o(0, y1 - y2, 0), o(0, 0, -1), (16 - x2, 16 - y2, 16 - x1, 16 - y1)),
          (o(x1, y2, z2), o(x2 - x1, 0, 0), o(0, y1 - y2, 0), o(0, 0, 1), (x1, 16 - y2, x2, 16 - y1)),
          (o(x1, y2, z1), o(0, 0, z2 - z1), o(0, y1 - y2, 0), o(-1, 0, 0), (z1, 16 - y2, z2, 16 - y1)),
          (o(x2, y2, z2), o(0, 0, z1 - z2), o(0, y1 - y2, 0), o(1, 0, 0), (16 - z2, 16 - y2, 16 - z1, 16 - y1)),
          (o(x1, y2, z1), o(x2 - x1, 0, 0), o(0, 0, z2 - z1), o(0, 1, 0), (x1, z1, x2, z2)),
          (o(x1, y1, z2), o(x2 - x1, 0, 0), o(0, 0, z1 - z2), o(0, -1, 0), (x1, 16 - z2, x2, 16 - z1))]
    out = []
    for i, (O, U, V, n, uv) in enumerate(fs):
        if e.get("uv") and i < 4:
            uv = e["uv"]
        if "rotation" in e:
            R, c = rotmat(e["rotation"]["axis"], e["rotation"]["angle"]), np.array(e["rotation"]["origin"], float)
            O, U, V, n = R @ (O - c) + c, R @ U, R @ V, R @ n
        out.append((O, U, V, n, uv))
    return out


def triangles(els, polys):
    """Everything as (points[3], uvs[3], outward normal, tex)."""
    out = []
    for e in els:
        for O, U, V, n, (u0, v0, u1, v1) in faces(e):
            ring = e.get("ring", False)
            out.append(([O, O + U, O + V], [(u0, v0), (u1, v0), (u0, v1)], n, e["tex"], ring))
            out.append(([O + U + V, O + V, O + U], [(u1, v1), (u0, v1), (u1, v0)], n, e["tex"], ring))
    for pl in polys:
        p, uv = pl["pts"], pl["uv"]
        n = np.cross(p[1] - p[0], p[2] - p[0])
        n /= np.linalg.norm(n)
        c = sum(p) / len(p)
        if n @ (c - np.array([8, c[1], 8])) < 0:
            n = -n
        for k in range(1, len(p) - 1):
            out.append(([p[0], p[k], p[k + 1]], [uv[0], uv[k], uv[k + 1]], n, pl["tex"], False))
    return out


LIGHT = np.array([-0.45, 0.8, 0.4]) / np.linalg.norm([-0.45, 0.8, 0.4])


def render(tris, texs, yaw, scale, size, pitch=24, ring_yaw=None):
    """ring_yaw: spin the hoop on its own while the body stays at yaw."""
    W, H = size
    S = 2  # supersample
    w, h = W * S, H * S
    col = np.zeros((h, w, 3))
    emis = np.zeros((h, w, 3))
    depth = np.full((h, w), -1e9)
    tilt = rotmat("x", pitch)
    ys, xs = np.mgrid[0:h, 0:w] + 0.5
    for pts, uvs, n, key, ring in tris:
        spin = rotmat("y", ring_yaw if ring and ring_yaw is not None else yaw)
        M = tilt @ spin
        tex = texs[key]
        holes = key == "collar"
        emissive = key == "crystal"
        nw, nv = spin @ n, M @ n
        if nv[2] <= 1e-6 and not holes:
            continue
        P = [M @ (q - np.array([8, 8, 8.0])) for q in pts]
        scr = [np.array([w / 2 + q[0] * scale * S, h * 0.56 - q[1] * scale * S]) for q in P]
        a, b, c = scr[0], scr[1] - scr[0], scr[2] - scr[0]
        det = b[0] * c[1] - b[1] * c[0]
        if abs(det) < 1e-6:
            continue
        x0, x1 = int(max(0, min(q[0] for q in scr))), int(min(w, max(q[0] for q in scr) + 1))
        y0, y1 = int(max(0, min(q[1] for q in scr))), int(min(h, max(q[1] for q in scr) + 1))
        if x0 >= x1 or y0 >= y1:
            continue
        qx, qy = xs[y0:y1, x0:x1] - a[0], ys[y0:y1, x0:x1] - a[1]
        s_ = (qx * c[1] - qy * c[0]) / det
        t_ = (b[0] * qy - b[1] * qx) / det
        eps = 2e-3
        inside = (s_ >= -eps) & (t_ >= -eps) & (s_ + t_ <= 1 + eps)
        z = P[0][2] + s_ * (P[1][2] - P[0][2]) + t_ * (P[2][2] - P[0][2])
        uv0, uv1, uv2 = (np.array(q, float) for q in uvs)
        u = np.clip(np.floor(uv0[0] + s_ * (uv1[0] - uv0[0]) + t_ * (uv2[0] - uv0[0])), 0, 15).astype(int)
        v = np.clip(np.floor(uv0[1] + s_ * (uv1[1] - uv0[1]) + t_ * (uv2[1] - uv0[1])), 0, 15).astype(int)
        texel = tex[v, u]
        m = inside & (texel[..., 3] > 0.5) & (z > depth[y0:y1, x0:x1])
        lit = max(0, nw @ LIGHT)
        shade = (0.68 + 0.32 * lit) if emissive else (0.5 + 0.55 * lit)
        if nv[2] <= 0:
            shade *= 0.55  # inside of the collar
        depth[y0:y1, x0:x1][m] = z[m]
        col[y0:y1, x0:x1][m] = (texel[..., :3] * shade)[m]
        emis[y0:y1, x0:x1][m] = texel[..., :3][m] if emissive else 0
    alpha = (depth > -1e9).astype(float)
    img = Image.fromarray((np.dstack([col, alpha]) * 255).astype(np.uint8), "RGBA").resize((W, H), Image.BOX)
    glow = Image.fromarray((emis * 255).astype(np.uint8)).resize((W, H), Image.BOX)
    return img, glow


def write_obj(tris, path):
    """Wavefront OBJ (+ .mtl, draconic textures as the example); NeoForge's obj loader can use it as a block model."""
    lines = ["# Draconic Ascension crystal pendant mockup (not in the mod). Units: 1/16 block.",
             f"mtllib {os.path.basename(path)[:-4]}.mtl"]
    vi = 1
    for key in ("crystal", "plate", "collar", "metal"):
        lines.append(f"usemtl {key}")
        for pts, uvs, n, k, _ in tris:
            if k != key:
                continue
            for q, (u, v) in zip(pts, uvs):
                lines.append(f"v {q[0] / 16:.5f} {q[1] / 16:.5f} {q[2] / 16:.5f}")
                lines.append(f"vt {u / 16:.5f} {1 - v / 16:.5f}")
            lines.append(f"f {vi}/{vi} {vi + 1}/{vi + 1} {vi + 2}/{vi + 2}")
            vi += 3
    with open(path, "w") as f:
        f.write("\n".join(lines) + "\n")
    with open(path[:-4] + ".mtl", "w") as f:
        f.write("".join(f"newmtl {k}\nmap_Kd textures/draconic_{k}.png\n" for k in ("crystal", "plate", "collar", "metal")))


def compose(img, glow, bg=(22, 20, 28)):
    base = Image.new("RGB", img.size, bg)
    g = np.asarray(glow, float)
    halo = (np.asarray(glow.filter(ImageFilter.GaussianBlur(4)), float) * 0.55
            + np.asarray(glow.filter(ImageFilter.GaussianBlur(16)), float) * 0.45)
    base = np.asarray(base, float) + halo * 0.6
    a = np.asarray(img, float)
    out = base * (1 - a[..., 3:] / 255) + a[..., :3] * (a[..., 3:] / 255) + g * 0.08
    return Image.fromarray(np.clip(out, 0, 255).astype(np.uint8))


def textures(t, frame=0):
    return {"metal": tex_metal(t), "plate": tex_metal(t, plate=True), "collar": tex_collar(t),
            "crystal": tex_crystal(t, frame)}


# name: (label, bail loop, only the hoop spins)
VARIANTS = {"full": ("With loop", True, False), "noloop": ("No loop", False, False),
            "ring": ("No loop, ring spins", False, True)}
BODY_YAW = 30  # where the body rests while only the ring turns


def main():
    os.makedirs(os.path.join(OUT, "textures"), exist_ok=True)
    for old in ["pendant.json", "pendant_spin.gif", "pendant_spin.webp"] + [f"sheet_{t}.png" for t in TIERS]:
        if os.path.exists(os.path.join(OUT, old)):
            os.remove(os.path.join(OUT, old))  # earlier names, superseded
    font = ImageFont.load_default(16) if hasattr(ImageFont, "load_default") else None
    cell, big = (240, 300), (360, 440)
    for name, (label, loop, ring_only) in VARIANTS.items():
        els, polys = build_model(loop)
        assert len(els) == 1 + 13 + 4 * loop and len(polys) == 4 + 6 + 18 + 6, (len(els), len(polys))
        tris = triangles(els, polys)
        write_obj(tris, os.path.join(OUT, f"pendant_{name}.obj"))

        def frame(t, fr, scale, size):
            a = fr * 360 / FRAMES
            img, glow = render(tris, textures(t, fr), BODY_YAW if ring_only else a, scale, size,
                               ring_yaw=a + BODY_YAW if ring_only else None)
            return compose(img, glow)

        strip = []
        for fr in range(FRAMES):
            row = Image.new("RGB", (cell[0] * len(TIERS), cell[1] + 28), (22, 20, 28))
            for i, t in enumerate(TIERS):
                row.paste(frame(t, fr, 13, cell), (i * cell[0], 0))
                ImageDraw.Draw(row).text(
                    (i * cell[0] + cell[0] / 2, cell[1] + 12), t.capitalize(), anchor="mm", font=font,
                    fill=tuple(round(v) for v in (mix(ACCENT[t], (255, 255, 255), 0.3) if t != "creative" else rainbow(fr / FRAMES))))
            strip.append(row)
            print(f"{name} frame {fr + 1}/{FRAMES}", end="\r")
        for ext, kw in (("gif", {}), ("webp", {"quality": 90})):
            strip[0].save(os.path.join(OUT, f"pendant_spin_{name}.{ext}"), save_all=True, append_images=strip[1:],
                          duration=60, loop=0, **kw)

        # Per-tier sprite sheets for pendant.html, 8 x 6 frames, larger.
        for t in TIERS:
            sheet = Image.new("RGB", (big[0] * 8, big[1] * 6))
            for fr in range(FRAMES):
                sheet.paste(frame(t, fr, 20, big), ((fr % 8) * big[0], (fr // 8) * big[1]))
            sheet.save(os.path.join(OUT, f"sheet_{name}_{t}.png"), optimize=True)
    for t in TIERS:
        for k, v in textures(t).items():
            Image.fromarray((v * 255).astype(np.uint8), "RGBA").save(os.path.join(OUT, "textures", f"{t}_{k}.png"))
    if os.path.exists(os.path.join(OUT, "pendant.obj")):
        os.remove(os.path.join(OUT, "pendant.obj"))
    print("\ndone")


if __name__ == "__main__":
    main()
