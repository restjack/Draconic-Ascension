"""Stand-in for PIL.Image (see __init__.py): RGBA, RGB and L images, pure Python."""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))))
import pngio  # noqa: E402
from io import open as _io_open  # noqa: E402

NEAREST = 0
LANCZOS = BICUBIC = BILINEAR = 1
FLIP_LEFT_RIGHT, FLIP_TOP_BOTTOM, ROTATE_90, ROTATE_180, ROTATE_270 = range(5)
_BANDS = {"RGBA": 4, "RGB": 3, "L": 1}


def _norm(mode, c):
    """A colour (int or tuple) in the shape mode stores: tuple for RGB / RGBA, int for L."""
    n = _BANDS[mode]
    if n == 1:
        return c if isinstance(c, int) else c[0]
    if isinstance(c, int):
        c = (c, c, c)
    c = tuple(c)
    if n == 4 and len(c) == 3:
        return c + (255,)
    return c[:n]


def _to_mode(mode, src_mode, c):
    if mode == src_mode:
        return c
    if src_mode == "L":
        return c if mode == "L" else ((c, c, c, 255) if mode == "RGBA" else (c, c, c))
    if mode == "L":
        return (c[0] * 299 + c[1] * 587 + c[2] * 114 + 500) // 1000
    return _norm(mode, c[:3]) if mode == "RGB" else (c[:3] + ((c[3],) if len(c) > 3 else (255,)))


class _Access:
    def __init__(self, im):
        self.im = im

    def __getitem__(self, xy):
        return self.im.getpixel(xy)

    def __setitem__(self, xy, c):
        self.im.putpixel(xy, c)


class Image:
    def __init__(self, mode, size, data):
        if mode not in _BANDS:
            raise NotImplementedError("nopil: mode " + mode)
        self.mode, self.size = mode, tuple(size)
        self.width, self.height = self.size
        self.data = data

    # -- pixels
    def load(self):
        return _Access(self)

    def getpixel(self, xy):
        x, y = int(xy[0]), int(xy[1])
        return self.data[y * self.width + x]

    def putpixel(self, xy, c):
        x, y = int(xy[0]), int(xy[1])
        if 0 <= x < self.width and 0 <= y < self.height:
            self.data[y * self.width + x] = _norm(self.mode, c)

    def getdata(self):
        return list(self.data)

    get_flattened_data = getdata

    def putdata(self, seq):
        seq = list(seq)
        self.data[:len(seq)] = [_norm(self.mode, c) for c in seq]

    # -- whole image
    def copy(self):
        return Image(self.mode, self.size, list(self.data))

    def convert(self, mode):
        return Image(mode, self.size, [_to_mode(mode, self.mode, c) for c in self.data])

    def crop(self, box):
        x0, y0, x1, y1 = (int(v) for v in box)
        out = new(self.mode, (x1 - x0, y1 - y0))
        for y in range(y0, y1):
            for x in range(x0, x1):
                if 0 <= x < self.width and 0 <= y < self.height:
                    out.data[(y - y0) * out.width + x - x0] = self.data[y * self.width + x]
        return out

    def paste(self, src, box=None, mask=None):
        if box is None:
            box = (0, 0)
        if not isinstance(src, Image):  # a colour into a box
            x0, y0, x1, y1 = box if len(box) == 4 else (box[0], box[1], self.width, self.height)
            src = new(self.mode, (x1 - x0, y1 - y0), src)
            box = (x0, y0)
        x0, y0 = int(box[0]), int(box[1])
        if mask is not None:
            mask = mask.getchannel("A") if mask.mode == "RGBA" else mask.convert("L")
        s = src.convert(self.mode) if src.mode != self.mode else src
        for y in range(s.height):
            ty = y0 + y
            if not 0 <= ty < self.height:
                continue
            for x in range(s.width):
                tx = x0 + x
                if not 0 <= tx < self.width:
                    continue
                c = s.data[y * s.width + x]
                if mask is not None:
                    a = mask.data[y * mask.width + x]
                    if a == 0:
                        continue
                    if a < 255:
                        d = self.data[ty * self.width + tx]
                        if self.mode == "L":
                            c = (c * a + d * (255 - a) + 127) // 255
                        else:
                            c = tuple((c[i] * a + d[i] * (255 - a) + 127) // 255 for i in range(len(c)))
                self.data[ty * self.width + tx] = c

    def alpha_composite(self, src, dest=(0, 0), source=(0, 0)):
        if source != (0, 0):
            src = src.crop((source[0], source[1], src.width, src.height))
        x0, y0 = dest
        for y in range(src.height):
            for x in range(src.width):
                tx, ty = x0 + x, y0 + y
                if 0 <= tx < self.width and 0 <= ty < self.height:
                    self.data[ty * self.width + tx] = _over(self.data[ty * self.width + tx], src.data[y * src.width + x])

    def resize(self, size, resample=NEAREST):
        if resample != NEAREST:
            raise NotImplementedError("nopil: resize supports NEAREST only (install Pillow)")
        w, h = size
        out = new(self.mode, size)
        for y in range(h):
            sy = min(self.height - 1, int((y + 0.5) * self.height / h))
            for x in range(w):
                sx = min(self.width - 1, int((x + 0.5) * self.width / w))
                out.data[y * w + x] = self.data[sy * self.width + sx]
        return out

    def transpose(self, how):
        w, h = self.size
        if how == FLIP_LEFT_RIGHT:
            return Image(self.mode, self.size, [self.data[y * w + w - 1 - x] for y in range(h) for x in range(w)])
        if how == FLIP_TOP_BOTTOM:
            return Image(self.mode, self.size, [self.data[(h - 1 - y) * w + x] for y in range(h) for x in range(w)])
        if how == ROTATE_180:
            return Image(self.mode, self.size, list(reversed(self.data)))
        if how == ROTATE_90:  # counter-clockwise, as Pillow
            return Image(self.mode, (h, w), [self.data[x * w + w - 1 - y] for y in range(w) for x in range(h)])
        if how == ROTATE_270:
            return Image(self.mode, (h, w), [self.data[(h - 1 - x) * w + y] for y in range(w) for x in range(h)])
        raise NotImplementedError("nopil: transpose %r" % how)

    def split(self):
        n = _BANDS[self.mode]
        if n == 1:
            return (self.copy(),)
        return tuple(Image("L", self.size, [c[i] for c in self.data]) for i in range(n))

    def getchannel(self, ch):
        i = "RGBA".index(ch) if isinstance(ch, str) else ch
        return self.split()[i]

    def putalpha(self, a):
        if self.mode != "RGBA":
            raise NotImplementedError("nopil: putalpha on RGBA only")
        if isinstance(a, int):
            self.data = [c[:3] + (a,) for c in self.data]
        else:
            al = a.convert("L").data
            self.data = [c[:3] + (al[i],) for i, c in enumerate(self.data)]

    def point(self, f):
        if self.mode != "L":
            raise NotImplementedError("nopil: point on L images only")
        lut = list(f) if not callable(f) else [f(i) for i in range(256)]
        self.data = self.data  # keep the type checkers quiet
        return Image("L", self.size, [max(0, min(255, int(lut[v]))) for v in self.data])

    def getbbox(self):
        xs, ys = [], []
        for i, c in enumerate(self.data):
            a = c if self.mode == "L" else (c[3] if self.mode == "RGBA" else max(c))
            if a:
                xs.append(i % self.width)
                ys.append(i // self.width)
        return (min(xs), min(ys), max(xs) + 1, max(ys) + 1) if xs else None

    def save(self, fp, format=None, **kw):
        rgba = self.convert("RGBA").data
        if hasattr(fp, "write"):
            fp.write(pngio.png_bytes(self.width, self.height, rgba))
        else:
            pngio.write_png(str(fp), self.width, self.height, rgba)

    def __getattr__(self, name):
        raise NotImplementedError("nopil: Image." + name + " (install Pillow for this script)")


def _over(d, s):
    sa = s[3]
    if sa == 255:
        return s
    if sa == 0:
        return d
    da = d[3] * (255 - sa) // 255
    oa = sa + da
    return tuple((s[i] * sa + d[i] * da + oa // 2) // oa for i in range(3)) + (oa,)


def new(mode, size, color=0):
    if color is None or color == 0:
        c = 0 if mode == "L" else (0,) * _BANDS[mode]  # Pillow: 0 = every band zero (transparent for RGBA)
    else:
        c = _norm(mode, color)
    return Image(mode, size, [c] * (size[0] * size[1]))


def open(fp, mode="r"):  # noqa: A001 - Pillow's name
    w, h, px = pngio.read_png(str(fp))
    with _io_open(str(fp), "rb") as f:
        ctype = f.read(26)[25]
    im = Image("RGBA", (w, h), px)
    return im.convert({0: "L", 2: "RGB"}.get(ctype, "RGBA"))


def merge(mode, bands):
    if mode == "L":
        return bands[0].copy()
    data = list(zip(*[b.data for b in bands]))
    return Image(mode, bands[0].size, [tuple(c) for c in data])


def alpha_composite(a, b):
    out = a.copy()
    out.alpha_composite(b)
    return out


def eval(im, f):  # noqa: A001 - Pillow's name
    return im.point(f)


def __getattr__(name):
    raise NotImplementedError("nopil: Image." + name + " (install Pillow for this script)")
