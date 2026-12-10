"""Resolution-aware drawing kit for DA's block textures (#78): the same script draws the 16x texture for the mod and a
higher-resolution one for the optional HD resource pack.

How a script uses it:
    import hdkit as H
    scale = H.scale_arg()                       # --scale N on the command line (default 1 = the mod's 16x)
    out = H.tex_dir(scale)                       # mod assets at scale 1, the HD pack source (src/hdpack) above 1
    c = H.Canvas(16, 16, scale)                  # sizes and coordinates in 16x pixels ("logical" pixels)
    c.metal((70, 74, 86), seed="tank")           # brushed steel, grain at the real resolution
    c.bevel(0, 0, 15, 15, light, dark)           # 1 real pixel bevel lines round a logical box
    c.bolt(1.5, 1.5, 0.9, accent)                # round, lit bolt (one plain pixel at scale 1)
    c.save(os.path.join(out, "tank", "drake_side.png"))

Logical coordinates: pixel x covers [x, x + 1), so the centre of the 16x pixel (1, 1) is (1.5, 1.5). Box helpers take
inclusive logical pixel ranges, like the 16x scripts' loops. Everything is deterministic (no global random state).

Importing this module also makes `from PIL import Image` work without Pillow: if Pillow is missing, tools/nopil (a small
stand-in covering what the block scripts use) is put on sys.path. Real Pillow always wins when installed.
"""
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
if HERE not in sys.path:
    sys.path.insert(0, HERE)
try:  # noqa: SIM105 - only checks whether Pillow is there
    import PIL  # noqa: F401
except ImportError:
    sys.path.append(os.path.join(HERE, "nopil"))

import pngio  # noqa: E402

ROOT = os.path.normpath(os.path.join(HERE, ".."))
MOD = "draconicascension"
MOD_ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", MOD)
HD_PACK = os.path.join(ROOT, "src", "hdpack")
HD_ASSETS = os.path.join(HD_PACK, "assets", MOD)
PACK_SCALE = 2  # the shipped HD pack: 32x (see docs/plans/hd-resource-pack.md)
PACK_SCALES = (2, 4)  # the packs make_hd_pack.py builds: 32x (src/hdpack) and 64x (src/hdpack64)


def pack_dir(scale):
    """The HD pack source for a scale: src/hdpack for 32x (the first pack), src/hdpack<16 * scale> for the others."""
    return HD_PACK if scale == PACK_SCALE else os.path.join(ROOT, "src", f"hdpack{16 * scale}")


def scale_arg(argv=None, default=1):
    """--scale N (or --scale=N) from the command line; 1 = the mod's 16x textures."""
    argv = sys.argv[1:] if argv is None else argv
    for i, a in enumerate(argv):
        if a == "--scale" and i + 1 < len(argv):
            return _check(int(argv[i + 1]))
        if a.startswith("--scale="):
            return _check(int(a.split("=", 1)[1]))
    return default


def _check(s):
    if s < 1 or s > 8:
        raise SystemExit("--scale must be 1 (16x) to 8 (128x)")
    return s


def fine(scale):
    """Real pixels per "fine" step (grain cell, bevel line) at a scale: 1 up to 32x, half a logical pixel above.
    So 64x draws the same grain and line weights as 32x instead of one-real-pixel static and hairlines (#78)."""
    return max(1, scale // 2)


def assets_dir(scale):
    """Where a script writes: the mod's assets at scale 1, the HD pack source above 1."""
    return MOD_ASSETS if scale == 1 else os.path.join(pack_dir(scale), "assets", MOD)


def tex_dir(scale, *sub):
    return os.path.join(assets_dir(scale), "textures", *sub)


# ------------------------------------------------------------------ colour helpers

def clamp(v):
    return 0 if v < 0 else 255 if v > 255 else int(round(v))


def rgba(c, a=255):
    return (c[0], c[1], c[2], c[3] if len(c) > 3 else a)


def shade(c, f, a=None):
    """c times f, clamped; keeps c's alpha unless a is given."""
    out = (clamp(c[0] * f), clamp(c[1] * f), clamp(c[2] * f))
    return out + ((a if a is not None else (c[3] if len(c) > 3 else 255)),)


def mix(a, b, t):
    """a to b by t (0..1), alpha too when both have it."""
    n = 4 if len(a) > 3 and len(b) > 3 else 3
    out = tuple(clamp(a[i] + (b[i] - a[i]) * t) for i in range(n))
    return out if n == 4 else out + (255,)


def over(dst, src):
    """src alpha-composited over dst (both RGBA)."""
    sa = src[3] / 255
    if sa >= 1:
        return src
    if sa <= 0:
        return dst
    da = dst[3] / 255
    oa = sa + da * (1 - sa)
    if oa <= 0:
        return (0, 0, 0, 0)
    return tuple(clamp((src[i] * sa + dst[i] * da * (1 - sa)) / oa) for i in range(3)) + (clamp(oa * 255),)


def hash01(*keys):
    """Fixed hash of ints / strings to [0, 1): the same value every run, on every machine."""
    n = 0x811C9DC5
    for k in keys:
        if isinstance(k, str):
            for ch in k.encode():
                n = ((n ^ ch) * 0x01000193) & 0xFFFFFFFF
        else:
            n = ((n ^ (int(k) & 0xFFFFFFFF)) * 0x01000193) & 0xFFFFFFFF
            n = ((n ^ (n >> 15)) * 0x2C1B3C6D) & 0xFFFFFFFF
    n ^= n >> 13
    n = (n * 0x297A2D39) & 0xFFFFFFFF
    n ^= n >> 16
    return (n & 0xFFFFFF) / 0x1000000


# ------------------------------------------------------------------ canvas

class Canvas:
    """A texture of w x h logical (16x) pixels at scale s: real size (w * s) x (h * s)."""

    def __init__(self, w, h, s=1, fill=(0, 0, 0, 0)):
        self.lw, self.lh, self.s = w, h, s
        self.W, self.H = w * s, h * s
        self.px = [rgba(fill)] * (self.W * self.H)

    # -- real pixels
    def get(self, X, Y):
        return self.px[Y * self.W + X]

    def put(self, X, Y, c):
        if 0 <= X < self.W and 0 <= Y < self.H:
            self.px[Y * self.W + X] = rgba(c)

    def blend(self, X, Y, c, a=1.0):
        """c over the pixel with coverage a (0..1)."""
        if 0 <= X < self.W and 0 <= Y < self.H and a > 0:
            c = rgba(c)
            src = c[:3] + (clamp(c[3] * min(1.0, a)),)
            i = Y * self.W + X
            self.px[i] = over(self.px[i], src)

    def span(self, x0, x1):
        """Real pixel range [X0, X1) covering logical pixels x0..x1 inclusive (floats allowed)."""
        return int(round(x0 * self.s)), int(round((x1 + 1) * self.s))

    def centre(self, X, Y):
        """Logical coordinates of a real pixel's centre."""
        return (X + 0.5) / self.s, (Y + 0.5) / self.s

    # -- shapes in logical pixels
    def rect(self, x0, y0, x1, y1, c):
        X0, X1 = self.span(x0, x1)
        Y0, Y1 = self.span(y0, y1)
        c = rgba(c)
        for Y in range(max(0, Y0), min(self.H, Y1)):
            for X in range(max(0, X0), min(self.W, X1)):
                self.px[Y * self.W + X] = c

    def shade_rect(self, x0, y0, x1, y1, f):
        X0, X1 = self.span(x0, x1)
        Y0, Y1 = self.span(y0, y1)
        for Y in range(max(0, Y0), min(self.H, Y1)):
            for X in range(max(0, X0), min(self.W, X1)):
                self.px[Y * self.W + X] = shade(self.px[Y * self.W + X], f)

    def frame(self, x0, y0, x1, y1, c, width=None):
        """Outline of a logical box, `width` real pixels thick (default: one logical pixel)."""
        X0, X1 = self.span(x0, x1)
        Y0, Y1 = self.span(y0, y1)
        w = self.s if width is None else width
        for Y in range(Y0, Y1):
            for X in range(X0, X1):
                if X < X0 + w or X >= X1 - w or Y < Y0 + w or Y >= Y1 - w:
                    self.put(X, Y, c)

    def bevel(self, x0, y0, x1, y1, light, dark, width=None):
        """Light top / left and dark bottom / right lines, `width` real pixels (default fine(s): 1 up to 32x), on the
        inside of a logical box."""
        width = fine(self.s) if width is None else width
        X0, X1 = self.span(x0, x1)
        Y0, Y1 = self.span(y0, y1)
        for k in range(width):
            for X in range(X0 + k, X1 - k):
                self.put(X, Y0 + k, light)
                self.put(X, Y1 - 1 - k, dark)
            for Y in range(Y0 + k + 1, Y1 - k - 1):
                self.put(X0 + k, Y, light)
                self.put(X1 - 1 - k, Y, dark)

    def hline(self, x0, x1, y, c):
        self.rect(x0, y, x1, y, c)

    def fn(self, f, x0=0, y0=0, x1=None, y1=None):
        """px = f(u, v, old) for every real pixel in a logical box; (u, v) = logical centre. f may return None (keep)."""
        x1 = self.lw - 1 if x1 is None else x1
        y1 = self.lh - 1 if y1 is None else y1
        X0, X1 = self.span(x0, x1)
        Y0, Y1 = self.span(y0, y1)
        for Y in range(max(0, Y0), min(self.H, Y1)):
            for X in range(max(0, X0), min(self.W, X1)):
                u, v = (X + 0.5) / self.s, (Y + 0.5) / self.s
                c = f(u, v, self.px[Y * self.W + X])
                if c is not None:
                    self.px[Y * self.W + X] = rgba(c)

    def coverage(self, X, Y, inside, n=4):
        """Share of a real pixel (n x n samples) for which inside(u, v) is true."""
        hit = 0
        for j in range(n):
            for i in range(n):
                if inside((X + (i + 0.5) / n) / self.s, (Y + (j + 0.5) / n) / self.s):
                    hit += 1
        return hit / (n * n)

    def shape(self, inside, c, box, n=4):
        """Fill an anti-aliased shape: inside(u, v) in logical units, box = logical (x0, y0, x1, y1) to scan."""
        X0, Y0 = int(math.floor(box[0] * self.s)), int(math.floor(box[1] * self.s))
        X1, Y1 = int(math.ceil(box[2] * self.s)), int(math.ceil(box[3] * self.s))
        for Y in range(max(0, Y0), min(self.H, Y1)):
            for X in range(max(0, X0), min(self.W, X1)):
                a = self.coverage(X, Y, inside, n)
                if a:
                    self.blend(X, Y, c, a)

    def disc(self, cx, cy, r, c):
        self.shape(lambda u, v: (u - cx) ** 2 + (v - cy) ** 2 <= r * r, c, (cx - r, cy - r, cx + r, cy + r))

    def ring(self, cx, cy, r0, r1, c):
        self.shape(lambda u, v: r0 * r0 <= (u - cx) ** 2 + (v - cy) ** 2 <= r1 * r1, c,
                   (cx - r1, cy - r1, cx + r1, cy + r1))

    def line(self, x0, y0, x1, y1, width, c):
        """Anti-aliased straight line between logical points, `width` logical pixels wide."""
        dx, dy = x1 - x0, y1 - y0
        ln2 = dx * dx + dy * dy or 1e-9
        h = width / 2

        def inside(u, v):
            t = max(0.0, min(1.0, ((u - x0) * dx + (v - y0) * dy) / ln2))
            px, py = x0 + t * dx - u, y0 + t * dy - v
            return px * px + py * py <= h * h
        self.shape(inside, c, (min(x0, x1) - h, min(y0, y1) - h, max(x0, x1) + h, max(y0, y1) + h))

    def polygon(self, pts, c):
        """Anti-aliased filled polygon, logical points."""
        def inside(u, v):
            odd = False
            j = len(pts) - 1
            for i in range(len(pts)):
                xi, yi = pts[i]
                xj, yj = pts[j]
                if (yi > v) != (yj > v) and u < (xj - xi) * (v - yi) / (yj - yi) + xi:
                    odd = not odd
                j = i
            return odd
        xs, ys = [p[0] for p in pts], [p[1] for p in pts]
        self.shape(inside, c, (min(xs), min(ys), max(xs), max(ys)))

    # -- textures
    def metal(self, base, seed, amp=0.07, streak=0.05, box=None):
        """Brushed metal: fine grain per real pixel (per fine(s) block above 32x) plus faint horizontal brush lines."""
        x0, y0, x1, y1 = box or (0, 0, self.lw - 1, self.lh - 1)
        X0, X1 = self.span(x0, x1)
        Y0, Y1 = self.span(y0, y1)
        f = fine(self.s)
        for Y in range(Y0, Y1):
            row = (hash01(seed, "row", Y // f) - 0.5) * 2 * streak
            for X in range(X0, X1):
                g = (hash01(seed, X // f, Y // f) - 0.5) * 2 * amp
                self.put(X, Y, shade(base, 1 + g + row))

    def noise_pick(self, palette, seed, box=None, cell=None):
        """Each `cell` x `cell` block of real pixels (default fine(s)) takes a colour from palette (fixed hash): stone /
        graphite grain."""
        cell = fine(self.s) if cell is None else cell
        x0, y0, x1, y1 = box or (0, 0, self.lw - 1, self.lh - 1)
        X0, X1 = self.span(x0, x1)
        Y0, Y1 = self.span(y0, y1)
        for Y in range(Y0, Y1):
            for X in range(X0, X1):
                k = int(hash01(seed, X // cell, Y // cell) * len(palette))
                self.put(X, Y, rgba(palette[k]))

    def bolt(self, cx, cy, r, base):
        """A round bolt head: dark rim, lit top-left, a bright glint. One plain pixel at scale 1."""
        if self.s == 1:
            self.put(int(cx), int(cy), base)
            return
        self.disc(cx, cy, r, shade(base, 0.45))
        self.disc(cx - r * 0.08, cy - r * 0.08, r * 0.78, base)
        self.disc(cx - r * 0.3, cy - r * 0.3, r * 0.38, mix(base, (255, 255, 255), 0.45))
        self.disc(cx + r * 0.25, cy + r * 0.3, r * 0.3, shade(base, 0.75))

    def gem(self, cx, cy, r, colour, glow=True):
        """A round cut gem: dark edge, colour body, a lighter centre and a white glint (soft halo if glow)."""
        if glow and self.s > 1:
            self.disc(cx, cy, r * 1.45, rgba(colour, 70))
        self.disc(cx, cy, r, shade(colour, 0.55))
        self.disc(cx, cy, r * 0.8, colour)
        self.disc(cx + r * 0.1, cy + r * 0.1, r * 0.45, mix(colour, (255, 255, 255), 0.35))
        if self.s > 1:
            self.disc(cx - r * 0.35, cy - r * 0.35, max(0.5 / self.s, r * 0.22), (255, 255, 255, 230))

    def paste(self, other, x, y):
        """Another Canvas (same scale) at logical (x, y), alpha-composited."""
        X0, Y0 = int(round(x * self.s)), int(round(y * self.s))
        for Y in range(other.H):
            for X in range(other.W):
                c = other.px[Y * other.W + X]
                if c[3]:
                    self.blend(X0 + X, Y0 + Y, c)

    def copy(self):
        c = Canvas(self.lw, self.lh, self.s)
        c.px = list(self.px)
        return c

    def save(self, path):
        pngio.write_png(path, self.W, self.H, self.px)
        return path


def strip(frames):
    """Stack equal-size canvases top to bottom (an animation strip)."""
    f0 = frames[0]
    out = Canvas(f0.lw, f0.lh * len(frames), f0.s)
    for i, f in enumerate(frames):
        out.px[i * f0.W * f0.H:(i + 1) * f0.W * f0.H] = f.px
    return out


def load(path, s=1):
    """A PNG as a Canvas; its logical size is the real size divided by s."""
    w, h, px = pngio.read_png(path)
    c = Canvas(w // s, h // s, s)
    c.W, c.H, c.px = w, h, px
    return c
