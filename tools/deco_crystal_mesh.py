"""#224: the Decorative Crystal's shapes, as OBJ meshes for NeoForge's OBJ block model loader (a still, baked model).

Plain Python, no Pillow. Every shape is DA's own geometry, read or rebuilt from the block it comes from:
  rift       crystal.obj (Rift Crystal; also the Solar Crystal, Catalyst and Fusion Conductor crystal)
  field      crystal_half.obj (Field Crystal and Ward Crystal)
  weave      the Weave gem's round brilliant (weave/client/WeaveGemGeo.java: 8 segments, the same sizes)
  celestial  the Celestial Manipulator pendant's crystal parts (celestial/client/PendantModel.java)
  conductor  crystal.obj again, with the Fusion Conductor's own crystal texture
  chaos      the Chaos Summoning Crystal's prism and tip (models/block/chaos_summoning_crystal.json)

Units: block pixels while building (the floor model: the crystal stands up, x and z centred on 8), written in blocks
(0..1) as NeoForge's OBJ loader reads them. Each face gets a fixed shade (vertex colour "vc"), so the facets read apart
although the crystal glows (an emissive quad has no world shading). Faces are wound to face out (the chunk renderer
culls back faces). Keys and boxes must match deco/DecoCrystalLook.java (DecoCrystalFilesTest checks the boxes).
"""
import math
import os

HERE = os.path.dirname(os.path.abspath(__file__))
MODELS = os.path.join(HERE, "..", "src", "main", "resources", "assets", "draconicascension", "models", "block")

STYLES = ("rift", "field", "weave", "celestial", "conductor", "chaos")
# The tilted look leans the crystal this far (degrees) about the x axis through its foot (8, FOOT, 8), top to the north.
TILT = 22.5
FOOT = 3.0
# The fixed light for the facet shades (WeaveGemGeo lights its gem from one side the same way).
LIGHT = (0.35, 0.8, -0.5)
SHADE_MIN = 0.62


def _norm(v):
    n = math.sqrt(sum(c * c for c in v)) or 1.0
    return tuple(c / n for c in v)


def _sub(a, b):
    return tuple(x - y for x, y in zip(a, b))


def _newell(pts):
    nx = ny = nz = 0.0
    for i, p in enumerate(pts):
        q = pts[(i + 1) % len(pts)]
        nx += (p[1] - q[1]) * (p[2] + q[2])
        ny += (p[2] - q[2]) * (p[0] + q[0])
        nz += (p[0] - q[0]) * (p[1] + q[1])
    return _norm((nx, ny, nz))


def _mean(pts):
    return tuple(sum(p[i] for p in pts) / len(pts) for i in range(3))


class Mesh:
    """Faces (3 or 4 corners) with texture coordinates; each part's faces are turned to face away from its middle."""

    def __init__(self):
        self.faces = []  # (points, uvs)

    def part(self, faces):
        centre = _mean([p for pts, _ in faces for p in pts])
        for pts, uvs in faces:
            if sum(a * b for a, b in zip(_newell(pts), _sub(_mean(pts), centre))) < 0:
                pts, uvs = pts[::-1], uvs[::-1]
            self.faces.append((list(pts), list(uvs)))

    def map(self, f):
        out = Mesh()
        out.faces = [([f(p) for p in pts], uvs) for pts, uvs in self.faces]
        return out

    def bounds(self):
        pts = [p for pts, _ in self.faces for p in pts]
        return tuple(min(p[i] for p in pts) for i in range(3)), tuple(max(p[i] for p in pts) for i in range(3))


TRI_UV = [(0, 0), (1, 0), (0.5, 1)]
QUAD_UV = [(0, 0), (1, 0), (1, 1), (0, 1)]


def read_obj(name):
    """The faces of one of DA's crystal OBJ files (its own coordinates and texture corners)."""
    v, vt, faces = [], [], []
    with open(os.path.join(MODELS, name), encoding="utf-8") as f:
        for line in f:
            p = line.split()
            if not p:
                continue
            if p[0] == "v":
                v.append(tuple(float(x) for x in p[1:4]))
            elif p[0] == "vt":
                vt.append(tuple(float(x) for x in p[1:3]))
            elif p[0] == "f":
                idx = [c.split("/") for c in p[1:]]
                faces.append(([v[int(c[0]) - 1] for c in idx], [vt[int(c[1]) - 1] if len(c) > 1 and c[1] else (0, 0) for c in idx]))
    m = Mesh()
    m.part(faces)
    return m


def rift():
    """crystal.obj: 1.5 tall, so 8 px a unit makes it 12 px, from y 3 to 15."""
    return read_obj("crystal.obj").map(lambda p: (8 + p[0] * 8, 9 + p[1] * 8, 8 + p[2] * 8))


def field():
    """crystal_half.obj: 0.04 to 0.84 high, so 15 px a unit makes it 12 px; its flat foot at y 3."""
    return read_obj("crystal_half.obj").map(lambda p: (8 + p[0] * 15, 3 + (p[1] - 0.04) * 15, 8 + p[2] * 15))


def weave():
    """WeaveGemGeo's round brilliant at its own size (radius 4 px, crown 2 px, pavilion 4 px), girdle at y 9."""
    seg, r, crown, pav = 8, 4.0, 2.0, 4.0
    table = r * 0.55
    gy = 9.0
    faces = []
    for i in range(seg):
        a0, a1 = math.pi * 2 * i / seg, math.pi * 2 * (i + 1) / seg
        c0, s0, c1, s1 = math.cos(a0), math.sin(a0), math.cos(a1), math.sin(a1)
        t0, t1 = (8 + c0 * table, gy + crown, 8 + s0 * table), (8 + c1 * table, gy + crown, 8 + s1 * table)
        g0, g1 = (8 + c0 * r, gy, 8 + s0 * r), (8 + c1 * r, gy, 8 + s1 * r)
        faces.append(([(8, gy + crown, 8), t1, t0], TRI_UV))  # table wedge
        faces.append(([t0, t1, g1, g0], QUAD_UV))  # crown facet
        faces.append(([g0, g1, (8, gy - pav, 8)], TRI_UV))  # pavilion facet
    m = Mesh()
    m.part(faces)
    return m


def celestial():
    """The pendant's crystal (PendantModel): the inverted square pyramid, then the hex crystal with its rounded point.
    The metal plate and collar between them are left out, so the prism comes down to the pyramid. 12 px from y 3."""
    pyr_top, pyr_half = 3.5, 3.0
    prism_top, prism_r, round_y, round_r, height = 10.0, 2.0, 11.1, 1.35, 12.2
    k = 12.0 / height

    def at(x, y, z):
        return (8 + x * k, 3 + y * k, 8 + z * k)

    def hexp(r, i, y):
        a = (i % 6) * math.pi / 3
        return at(math.cos(a) * r, y, math.sin(a) * r)

    h = pyr_half
    base = [at(-h, pyr_top, -h), at(h, pyr_top, -h), at(h, pyr_top, h), at(-h, pyr_top, h)]
    pyramid = [([at(0, 0, 0), base[(i + 1) % 4], base[i]], TRI_UV) for i in range(4)]
    pyramid.append((list(base), QUAD_UV))  # the pyramid's top, round the prism's foot
    prism = []
    for i in range(6):
        prism.append(([hexp(prism_r, i, pyr_top), hexp(prism_r, i, prism_top), hexp(prism_r, i + 1, prism_top),
                       hexp(prism_r, i + 1, pyr_top)], QUAD_UV))
        prism.append(([hexp(prism_r, i, prism_top), hexp(round_r, i, round_y), hexp(round_r, i + 1, round_y),
                       hexp(prism_r, i + 1, prism_top)], QUAD_UV))
        prism.append(([hexp(round_r, i, round_y), at(0, height, 0), hexp(round_r, i + 1, round_y)], TRI_UV))
    m = Mesh()
    m.part(pyramid)
    m.part(prism)
    return m


def chaos():
    """The Chaos Summoning Crystal's 4 px prism (y 2 to 13) and 2 px tip (13 to 15), both turned 45 degrees, scaled to 12
    px from y 3. Its base slab is the Decorative Crystal's own base."""
    k = 12.0 / 13.0

    def box(x1, y1, z1, x2, y2, z2):
        c = math.cos(math.radians(45)), math.sin(math.radians(45))

        def at(x, y, z):
            dx, dz = x - 8, z - 8
            rx, rz = dx * c[0] + dz * c[1], -dx * c[1] + dz * c[0]
            return (8 + rx * k, 3 + (y - 2) * k, 8 + rz * k)

        corners = {}
        for xi, x in enumerate((x1, x2)):
            for yi, y in enumerate((y1, y2)):
                for zi, z in enumerate((z1, z2)):
                    corners[(xi, yi, zi)] = at(x, y, z)
        quads = [[(0, 0, 0), (1, 0, 0), (1, 0, 1), (0, 0, 1)], [(0, 1, 0), (0, 1, 1), (1, 1, 1), (1, 1, 0)],
                 [(0, 0, 0), (0, 1, 0), (1, 1, 0), (1, 0, 0)], [(0, 0, 1), (1, 0, 1), (1, 1, 1), (0, 1, 1)],
                 [(0, 0, 0), (0, 0, 1), (0, 1, 1), (0, 1, 0)], [(1, 0, 0), (1, 1, 0), (1, 1, 1), (1, 0, 1)]]
        return [([corners[q] for q in quad], QUAD_UV) for quad in quads]

    m = Mesh()
    m.part(box(6, 2, 6, 10, 13, 10))
    m.part(box(7, 13, 7, 9, 15, 9))
    return m


SHAPES = {"rift": rift, "field": field, "weave": weave, "celestial": celestial, "conductor": rift, "chaos": chaos}


def tilt(p, deg=TILT):
    """Leans a point about the x axis through the crystal's foot (8, FOOT, 8): the top goes north (-z)."""
    a = math.radians(deg)
    dy, dz = p[1] - FOOT, p[2] - 8
    return (p[0], FOOT + dy * math.cos(a) + dz * math.sin(a), 8 - dy * math.sin(a) + dz * math.cos(a))


def mesh(style, tilted=False):
    m = SHAPES[style]()
    return m.map(tilt) if tilted else m


def shade(n):
    lx, ly, lz = _norm(LIGHT)
    return SHADE_MIN + (1 - SHADE_MIN) * max(0.0, n[0] * lx + n[1] * ly + n[2] * lz)


def _f(x):
    s = "%.5f" % x
    return "0.00000" if s == "-0.00000" else s


def obj_text(style, tilted):
    m = mesh(style, tilted)
    v, vt, vn, vc, fs = [], [], [], [], []

    def index(lst, item):
        if item not in lst:
            lst.append(item)
        return lst.index(item) + 1

    for pts, uvs in m.faces:
        n = _newell(pts)
        ni = index(vn, tuple(_f(c) for c in n))
        ci = index(vc, _f(shade(n)))
        corners = []
        for p, uv in zip(pts, uvs):
            vi = index(v, tuple(_f(c / 16.0) for c in p))
            ti = index(vt, tuple(_f(c) for c in uv))
            corners.append(f"{vi}/{ti}/{ni}/{ci}")
        fs.append("f " + " ".join(corners))
    lines = [f"# Draconic Ascension Decorative Crystal (#224): {style}{' tilted' if tilted else ''}; made by tools/deco_crystal_mesh.py",
             "# vc (NeoForge: vertex colour) is a fixed shade per face; the tier colour is the material's Kd",
             "mtllib drake.mtl", "o Crystal", "usemtl crystal"]
    lines += ["v " + " ".join(p) for p in v]
    lines += ["vt " + " ".join(t) for t in vt]
    lines += ["vn " + " ".join(n) for n in vn]
    lines += [f"vc {c} {c} {c} 1" for c in vc]
    lines += fs
    return "\n".join(lines) + "\n"


def mtl_text(tier, rgb):
    r, g, b = (c / 255.0 for c in rgb)
    return (f"# Draconic Ascension Decorative Crystal (#224): the {tier} colour; made by tools/deco_crystal_mesh.py\n"
            "# Ka 1 = light emission 15 on the crystal's faces (NeoForge's emissive_ambient); the texture is the model's #crystal\n"
            f"newmtl crystal\nKa 1 1 1\nKd {r:.4f} {g:.4f} {b:.4f}\nmap_Kd #crystal\n")
