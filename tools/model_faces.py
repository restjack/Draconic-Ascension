"""Coplanar face overlaps in block models (z-fighting), and a fix that nudges one face back.

Two element faces z-fight when they lie in the same plane, face the same way and overlap without being the very same
quad: the game draws both at nearly the same depth and flickers between them. (The very same quad twice is an overlay,
like a glow layer over its base or vanilla's grass side: drawn in order, it doesn't flicker.) Used by tools/make_deco_blocks.py (fix_overlaps on every model it writes) and
mirrored by the Java test ModelOverlapTest, so it can't come back.
"""
import math

EPS_PLANE = 1e-3
NUDGE = 0.1  # a tenth of a texel: invisible, but far enough apart for the depth buffer

NORMAL = {"up": (0, 1, 0), "down": (0, -1, 0), "north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0)}


def _corners(f, a, b):
    x1, y1, z1 = a
    x2, y2, z2 = b
    return {
        "up": [(x1, y2, z1), (x2, y2, z1), (x2, y2, z2), (x1, y2, z2)],
        "down": [(x1, y1, z1), (x2, y1, z1), (x2, y1, z2), (x1, y1, z2)],
        "north": [(x1, y1, z1), (x2, y1, z1), (x2, y2, z1), (x1, y2, z1)],
        "south": [(x1, y1, z2), (x2, y1, z2), (x2, y2, z2), (x1, y2, z2)],
        "west": [(x1, y1, z1), (x1, y1, z2), (x1, y2, z2), (x1, y2, z1)],
        "east": [(x2, y1, z1), (x2, y1, z2), (x2, y2, z2), (x2, y2, z1)],
    }[f]


def _rot(p, r):
    if not r:
        return p
    a = math.radians(r["angle"])
    c, s = math.cos(a), math.sin(a)
    o = r["origin"]
    x, y, z = p[0] - o[0], p[1] - o[1], p[2] - o[2]
    if r["axis"] == "x":
        y, z = y * c - z * s, y * s + z * c
    elif r["axis"] == "y":
        x, z = x * c + z * s, -x * s + z * c
    else:
        x, y = x * c - y * s, x * s + y * c
    return (x + o[0], y + o[1], z + o[2])


def _vrot(v, r):
    if not r:
        return v
    p = _rot((v[0] + r["origin"][0], v[1] + r["origin"][1], v[2] + r["origin"][2]), r)
    return (p[0] - r["origin"][0], p[1] - r["origin"][1], p[2] - r["origin"][2])


def faces(elements):
    """(element index, face name, normal, plane offset, polygon) for every face."""
    out = []
    for i, e in enumerate(elements):
        r = e.get("rotation")
        for f in e.get("faces", {}):
            n = _vrot(NORMAL[f], r)
            poly = [_rot(p, r) for p in _corners(f, e["from"], e["to"])]
            d = sum(n[k] * poly[0][k] for k in range(3))
            out.append((i, f, n, d, poly))
    return out


def _basis(n):
    a = (1, 0, 0) if abs(n[0]) < 0.9 else (0, 1, 0)
    u = (n[1] * a[2] - n[2] * a[1], n[2] * a[0] - n[0] * a[2], n[0] * a[1] - n[1] * a[0])
    lu = math.sqrt(sum(c * c for c in u))
    u = tuple(c / lu for c in u)
    v = (n[1] * u[2] - n[2] * u[1], n[2] * u[0] - n[0] * u[2], n[0] * u[1] - n[1] * u[0])
    return u, v


def _area(poly):
    return abs(sum(poly[i][0] * poly[i - 1][1] - poly[i - 1][0] * poly[i][1] for i in range(len(poly)))) / 2


def _ccw(poly):
    s = sum(poly[i][0] * poly[i - 1][1] - poly[i - 1][0] * poly[i][1] for i in range(len(poly)))
    return poly if s < 0 else poly[::-1]  # the shoelace sum above is negative for counter-clockwise


def _clip(subject, clip):
    """Sutherland-Hodgman: subject polygon clipped by a convex counter-clockwise clip polygon."""
    out = subject
    for i in range(len(clip)):
        a, b = clip[i - 1], clip[i]
        inp, out = out, []
        if not inp:
            break
        def inside(p):
            return (b[0] - a[0]) * (p[1] - a[1]) - (b[1] - a[1]) * (p[0] - a[0]) >= -1e-9
        for j in range(len(inp)):
            p, q = inp[j - 1], inp[j]
            if inside(q):
                if not inside(p):
                    out.append(_cross(p, q, a, b))
                out.append(q)
            elif inside(p):
                out.append(_cross(p, q, a, b))
    return out


def _cross(p, q, a, b):
    x1, y1, x2, y2 = p[0], p[1], q[0], q[1]
    x3, y3, x4, y4 = a[0], a[1], b[0], b[1]
    den = (x1 - x2) * (y3 - y4) - (y1 - y2) * (x3 - x4)
    if abs(den) < 1e-12:
        return q
    t = ((x1 - x3) * (y3 - y4) - (y1 - y3) * (x3 - x4)) / den
    return (x1 + t * (x2 - x1), y1 + t * (y2 - y1))


def overlaps(elements, min_area=1e-3):
    """Pairs ((i, face), (j, face), area) of same-way coplanar faces of different elements that overlap."""
    fs = faces(elements)
    out = []
    for a in range(len(fs)):
        for b in range(a + 1, len(fs)):
            i, fa, na, da, pa = fs[a]
            j, fb, nb, db, pb = fs[b]
            if i == j or sum(na[k] * nb[k] for k in range(3)) < 1 - 1e-6 or abs(da - db) > EPS_PLANE:
                continue
            if _same(pa, pb):
                continue  # an exact overlay (a glow layer over its base, like vanilla's grass side): drawn in order, no flicker
            u, v = _basis(na)
            p2 = _ccw([(sum(p[k] * u[k] for k in range(3)), sum(p[k] * v[k] for k in range(3))) for p in pa])
            q2 = _ccw([(sum(p[k] * u[k] for k in range(3)), sum(p[k] * v[k] for k in range(3))) for p in pb])
            inter = _clip(p2, q2)
            if len(inter) >= 3 and _area(inter) > min_area:
                out.append(((i, fa), (j, fb), _area(inter)))
    return out


def _same(pa, pb):
    key = lambda poly: sorted(tuple(round(c, 3) for c in p) for p in poly)
    return key(pa) == key(pb)


AXIS = {"up": (1, 1), "down": (1, -1), "north": (2, -1), "south": (2, 1), "west": (0, -1), "east": (0, 1)}


def fix_overlaps(elements):
    """Nudge the second face of each overlapping pair NUDGE units back into its element, until none are left."""
    for _ in range(200):
        found = overlaps(elements)
        if not found:
            return elements
        (_i, _fa), (j, fb), _area = found[0]
        axis, sign = AXIS[fb]
        e = elements[j]
        if sign > 0:
            e["to"][axis] = round(e["to"][axis] - NUDGE, 4)
        else:
            e["from"][axis] = round(e["from"][axis] + NUDGE, 4)
    raise RuntimeError("could not separate coplanar faces")
