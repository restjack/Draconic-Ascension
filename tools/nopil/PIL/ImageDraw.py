"""Stand-in for PIL.ImageDraw (see __init__.py): point, line (1 px), rectangle, polygon fill."""


class ImageDraw:
    def __init__(self, im, mode=None):
        self.im = im

    def point(self, xy, fill=None):
        pts = xy if isinstance(xy[0], (tuple, list)) else [xy]
        for p in pts:
            self.im.putpixel(p, fill)

    def line(self, xy, fill=None, width=1):
        if width != 1:
            raise NotImplementedError("nopil: line width > 1 (install Pillow)")
        pts = [tuple(p) for p in xy] if isinstance(xy[0], (tuple, list)) else list(zip(xy[0::2], xy[1::2]))
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            x0, y0, x1, y1 = int(x0), int(y0), int(x1), int(y1)
            dx, dy = abs(x1 - x0), -abs(y1 - y0)
            sx, sy = (1 if x0 < x1 else -1), (1 if y0 < y1 else -1)
            err = dx + dy
            while True:
                self.im.putpixel((x0, y0), fill)
                if x0 == x1 and y0 == y1:
                    break
                e2 = 2 * err
                if e2 >= dy:
                    err += dy
                    x0 += sx
                if e2 <= dx:
                    err += dx
                    y0 += sy

    def rectangle(self, xy, fill=None, outline=None, width=1):
        if isinstance(xy[0], (tuple, list)):
            (x0, y0), (x1, y1) = xy
        else:
            x0, y0, x1, y1 = xy
        x0, y0, x1, y1 = int(x0), int(y0), int(x1), int(y1)
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                edge = x < x0 + width or x > x1 - width or y < y0 + width or y > y1 - width
                if outline is not None and edge:
                    self.im.putpixel((x, y), outline)
                elif fill is not None:
                    self.im.putpixel((x, y), fill)

    def polygon(self, xy, fill=None, outline=None, width=1):
        pts = [tuple(p) for p in xy] if isinstance(xy[0], (tuple, list)) else list(zip(xy[0::2], xy[1::2]))
        if fill is not None:
            ys = [p[1] for p in pts]
            for y in range(int(min(ys)), int(max(ys)) + 1):
                xs = []
                for (xa, ya), (xb, yb) in zip(pts, pts[1:] + pts[:1]):
                    if ya == yb:
                        continue
                    if min(ya, yb) <= y < max(ya, yb):
                        xs.append(xa + (y - ya) * (xb - xa) / (yb - ya))
                xs.sort()
                for a, b in zip(xs[0::2], xs[1::2]):
                    for x in range(int(round(a)), int(round(b)) + 1):
                        self.im.putpixel((x, y), fill)
        if outline is not None:
            self.line(pts + pts[:1], fill=outline)

    def __getattr__(self, name):
        raise NotImplementedError("nopil: ImageDraw." + name + " (install Pillow for this script)")


def Draw(im, mode=None):  # noqa: N802 - Pillow's name
    return ImageDraw(im, mode)
