"""Draw the Rift Vault screen's "Forged" skin (job 19, run 2f): our own pixels, drawn by code, no other mod's art.

Usage: python -I tools/make_vault_gui.py [out dir]
Default out dir: src/main/resources/assets/draconicascension/textures/gui/rift_vault

The look: dark forged-metal plates with fine grain and seams, a thick dark frame with an inner edge and glow in the
tier colour, tier-coloured corner brackets, riveted inset plates, recessed slot sockets with a faint hexagon, raised
metal buttons. Parts marked "tinted" are drawn in grey and coloured with the tier colour at draw time
(VaultSkin), so one file serves all four tiers. Nine-slice parts list their border in the comment; VaultSkin uses the
same numbers. Every random choice comes from a fixed seed, so running this again gives the same files.
Standard library only (no Pillow): a tiny RGBA image and a PNG writer are below.
"""
import math
import os
import random
import struct
import sys
import zlib


class Image:
    """Just enough of an RGBA image: new, putpixel, getpixel, save (PNG, 8-bit RGBA, no filter)."""

    def __init__(self, w, h, fill=(0, 0, 0, 0)):
        self.width, self.height = w, h
        self.px = [[tuple(fill)] * w for _ in range(h)]

    @staticmethod
    def new(mode, size, fill=(0, 0, 0, 0)):
        return Image(size[0], size[1], fill)

    def putpixel(self, xy, c):
        self.px[xy[1]][xy[0]] = tuple(c)

    def getpixel(self, xy):
        return self.px[xy[1]][xy[0]]

    def save(self, path):
        raw = b"".join(b"\x00" + bytes(v for p in row for v in p) for row in self.px)

        def chunk(t, d):
            return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)

        with open(path, "wb") as f:
            f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", self.width, self.height, 8, 6, 0, 0, 0))
                    + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))

OUT = "src/main/resources/assets/draconicascension/textures/gui/rift_vault"


def img(w, h):
    return Image.new("RGBA", (w, h), (0, 0, 0, 0))


def clamp(v):
    return max(0, min(255, int(round(v))))


def shade(c, f):
    return tuple(clamp(x * f) for x in c[:3]) + ((c[3],) if len(c) > 3 else (255,))


def put(im, x, y, c):
    if 0 <= x < im.width and 0 <= y < im.height:
        im.putpixel((x, y), c if len(c) == 4 else tuple(c) + (255,))


def metal(w, h, base, seed, grain=7, seams=()):
    """Forged metal: base colour, horizontal grain streaks, a little speckle, and darker seam lines at given rows."""
    r = random.Random(seed)
    im = img(w, h)
    streak = [r.uniform(-1, 1) for _ in range(h)]
    for y in range(h):
        for x in range(w):
            n = streak[y] * grain * 0.6 + r.uniform(-grain, grain) * 0.5
            c = tuple(clamp(v + n) for v in base)
            put(im, x, y, c + (255,))
    for sy in seams:
        for x in range(w):
            put(im, x, sy, shade(base, 0.55))
            put(im, x, sy + 1, shade(base, 1.25))
    return im


def bevel(im, x0, y0, x1, y1, light, dark):
    """A 1 px bevel: light top/left, dark bottom/right (raised); swap the colours for a recess."""
    for x in range(x0, x1 + 1):
        put(im, x, y0, light)
        put(im, x, y1, dark)
    for y in range(y0, y1 + 1):
        put(im, x0, y, light)
        put(im, x1, y, dark)


def rivet(im, x, y, light=(150, 150, 160), dark=(28, 28, 34)):
    put(im, x, y, light + (255,))
    put(im, x + 1, y, (100, 100, 110, 255))
    put(im, x, y + 1, (90, 90, 100, 255))
    put(im, x + 1, y + 1, dark + (255,))


# ------------------------------------------------------------------ frame, plates, corners

def frame(light=False):
    """32x32, nine-slice border 8: thick forged frame, dark centre fill (the window body)."""
    base = (196, 196, 204) if light else (38, 39, 46)
    im = metal(32, 32, base, 11 if not light else 12, grain=5, seams=(3, 27))
    outer = (20, 20, 24, 255) if not light else (70, 70, 78, 255)
    hi = shade(base, 1.45) if not light else (240, 240, 245, 255)
    lo = shade(base, 0.55)
    for i in range(32):
        put(im, i, 0, outer)
        put(im, i, 31, outer)
        put(im, 0, i, outer)
        put(im, 31, i, outer)
    bevel(im, 1, 1, 30, 30, hi, lo)
    # inner groove at 6 px where the edge glow sits
    bevel(im, 6, 6, 25, 25, lo, hi)
    # centre: a little darker and calmer than the frame
    body = (30, 31, 37) if not light else (178, 178, 186)
    r = random.Random(13)
    for y in range(8, 24):
        for x in range(8, 24):
            n = r.uniform(-2, 2)
            put(im, x, y, tuple(clamp(v + n) for v in body) + (255,))
    for (x, y) in ((2, 2), (28, 2), (2, 28), (28, 28)):
        rivet(im, x, y)
    return im


def frame_edge():
    """32x32, border 8, tinted: the inner tier-colour edge (bright line) and its glow inwards, transparent elsewhere."""
    im = img(32, 32)
    for i in range(6, 26):
        for (x, y) in ((i, 6), (i, 25), (6, i), (25, i)):
            put(im, x, y, (255, 255, 255, 230))
    for d, a in ((1, 110), (2, 60), (3, 28)):
        for i in range(6 + d, 26 - d):
            for (x, y) in ((i, 6 + d), (i, 25 - d), (6 + d, i), (25 - d, i)):
                put(im, x, y, (255, 255, 255, a))
    return im


def corner():
    """14x14, tinted: an L bracket with a bevel and one rivet hole (top-left; flipped for the other corners)."""
    im = img(14, 14)
    for y in range(14):
        for x in range(14):
            if (x < 4 and y < 14) or (y < 4 and x < 14):
                edge = x == 0 or y == 0
                put(im, x, y, (255, 255, 255, 255) if edge else (200, 200, 200, 255) if (x < 3 and y < 3) or x == 3 or y == 3 else (170, 170, 170, 255))
    for x in range(14):
        put(im, x, 3, (110, 110, 110, 255))
    for y in range(14):
        put(im, 3, y, (110, 110, 110, 255))
    put(im, 1, 1, (60, 60, 60, 255))
    put(im, 2, 2, (235, 235, 235, 255))
    return im


def plate(light=False):
    """24x24, nine-slice border 6: a riveted inset plate (recessed edge, four rivets, fine grain)."""
    base = (24, 25, 31) if not light else (160, 160, 168)
    im = metal(24, 24, base, 21 if not light else 22, grain=4)
    dark = (10, 10, 14, 255) if not light else (90, 90, 98, 255)
    hi = shade(base, 1.6) if not light else (220, 220, 226, 255)
    bevel(im, 0, 0, 23, 23, dark, hi)
    for (x, y) in ((2, 2), (20, 2), (2, 20), (20, 20)):
        rivet(im, x, y)
    return im


# ------------------------------------------------------------------ slots, buttons

def hexagon(im, cx, cy, rad, col):
    pts = [(cx + rad * math.cos(math.pi / 3 * i + math.pi / 6), cy + rad * math.sin(math.pi / 3 * i + math.pi / 6)) for i in range(6)]
    for i in range(6):
        (x0, y0), (x1, y1) = pts[i], pts[(i + 1) % 6]
        n = int(max(abs(x1 - x0), abs(y1 - y0))) + 1
        for t in range(n + 1):
            put(im, int(round(x0 + (x1 - x0) * t / n)), int(round(y0 + (y1 - y0) * t / n)), col)


def slot(light=False):
    """18x18: a recessed socket (dark top/left lip, light bottom/right), dark floor, a faint hexagon."""
    im = img(18, 18)
    floor = (20, 21, 26) if not light else (139, 139, 139)
    for y in range(18):
        for x in range(18):
            put(im, x, y, floor + (255,))
    bevel(im, 0, 0, 17, 17, (8, 8, 10, 255) if not light else (55, 55, 55, 255), (78, 80, 92, 255) if not light else (255, 255, 255, 255))
    hexagon(im, 8.5, 8.5, 6.2, (40, 42, 52, 255) if not light else (125, 125, 125, 255))
    return im


def slot_pin():
    """18x18, tinted: diagonal stripes over the slot (a pinned slot)."""
    im = img(18, 18)
    for y in range(1, 17):
        for x in range(1, 17):
            if (x + y) % 6 < 2:
                put(im, x, y, (255, 255, 255, 70))
    return im


def slot_lock():
    """8x8: a small padlock badge for a locked player slot."""
    im = img(8, 8)
    g, d, y = (230, 200, 90, 255), (60, 45, 10, 255), (180, 150, 50, 255)
    art = ["..dddd..", ".d....d.", ".d....d.", "dddddddd", "dggggggd", "dggddggd", "dgggyggd", "dddddddd"]
    for j, row in enumerate(art):
        for i, ch in enumerate(row):
            if ch == "d":
                put(im, i, j, d)
            elif ch == "g":
                put(im, i, j, g)
            elif ch == "y":
                put(im, i, j, y)
    return im


def button(state):
    """18x18 raised metal stud. hover: brighter rim. on: grey face to be tinted (lit in the tier colour)."""
    im = img(18, 18)
    face = {"off": (64, 66, 76), "hover": (84, 86, 98), "on": (200, 200, 200)}[state]
    r = random.Random(31)
    for y in range(1, 17):
        for x in range(1, 17):
            v = 1.15 - 0.3 * (y / 17)
            put(im, x, y, tuple(clamp(c * v + r.uniform(-3, 3)) for c in face) + (255,))
    for i in range(18):
        put(im, i, 0, (12, 12, 14, 255))
        put(im, i, 17, (12, 12, 14, 255))
        put(im, 0, i, (12, 12, 14, 255))
        put(im, 17, i, (12, 12, 14, 255))
    bevel(im, 1, 1, 16, 16, shade(face, 1.5), shade(face, 0.5))
    if state == "hover":
        bevel(im, 1, 1, 16, 16, (180, 180, 190, 255), (110, 110, 120, 255))
    return im


# ------------------------------------------------------------------ icons (12x12, light grey on transparent, dark outline)

ICONS = {
    "settings": """
.....XX.....
..X.XXXX.X..
.XXXXXXXXXX.
..XXX..XXX..
.XXX....XXX.
XXX......XXX
XXX......XXX
.XXX....XXX.
..XXX..XXX..
.XXXXXXXXXX.
..X.XXXX.X..
.....XX.....""",
    "sort": """
..X.........
.XXX........
XXXXX.......
..X.....X...
..X.....X...
..X.....X...
..X.....X...
..X.....X...
..X...XXXXX.
..X....XXX..
..X.....X...
............""",
    "fill": """
.....XX.....
....XXXX....
...XXXXXX...
..XXXXXXXX..
.....XX.....
.....XX.....
.....XX.....
............
XXXXXXXXXXXX
X..........X
X..........X
XXXXXXXXXXXX""",
    "deposit": """
.....XX.....
.....XX.....
.....XX.....
.....XX.....
..XXXXXXXX..
...XXXXXX...
....XXXX....
.....XX.....
............
XXXXXXXXXXXX
X..........X
XXXXXXXXXXXX""",
    "restock": """
XXXXXXXXXXXX
X..........X
XXXXXXXXXXXX
............
.....XX.....
....XXXX....
...XXXXXX...
..XXXXXXXX..
.....XX.....
.....XX.....
.....XX.....
.....XX.....""",
    "pin": """
....XXXX....
...XXXXXX...
...XXXXXX...
....XXXX....
....XXXX....
..XXXXXXXX..
.XXXXXXXXXX.
.....XX.....
.....XX.....
.....XX.....
.....X......
............""",
    "ping": """
............
..X......X..
.X..X..X..X.
X..X....X..X
X.X..XX..X.X
X.X.XXXX.X.X
X.X.XXXX.X.X
X.X..XX..X.X
X..X....X..X
.X..X..X..X.
..X......X..
............""",
    "copy": """
XXXXXXX.....
X.....X.....
X.XXXXXXXX..
X.X......X..
X.X......X..
X.X......X..
XXX......X..
..X......X..
..X......X..
..XXXXXXXX..
............
............""",
    "paste": """
...XXXXXX...
.XXX....XXX.
.X.XXXXXX.X.
.X........X.
.X.XXXXXX.X.
.X........X.
.X.XXXXX..X.
.X........X.
.X.XXXXXX.X.
.X........X.
.XXXXXXXXXX.
............""",
    "reset": """
....XXXX....
..XX....XX..
.X........X.
X..........X
X...........
X...........
X......XXXX.
X.......XXX.
.X.....X.XX.
..XX..X...X.
....XX......
............""",
}

SEARCH = """
..XXXX...
.X....X..
X......X.
X......X.
X......X.
.X....X..
..XXXXXX.
.......XX
........X"""


def icon(art, light=(230, 230, 236), outline=(16, 16, 20)):
    rows = [r for r in art.strip("\n").split("\n")]
    h, w = len(rows), len(rows[0])
    im = img(w, h)
    on = {(x, y) for y, r in enumerate(rows) for x, ch in enumerate(r) if ch == "X"}
    for (x, y) in on:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            if (x + dx, y + dy) not in on:
                put(im, x + dx, y + dy, outline + (255,))
    for (x, y) in on:
        put(im, x, y, light + (255,))
    return im


# ------------------------------------------------------------------ small parts

def flat_box(w, h, fill, rim_light, rim_dark, radius=0):
    im = img(w, h)
    for y in range(h):
        for x in range(w):
            if radius and ((x < radius or x >= w - radius) and (y < radius or y >= h - radius)):
                cx = radius - 0.5 if x < radius else w - radius - 0.5
                cy = radius - 0.5 if y < radius else h - radius - 0.5
                if (x - cx) ** 2 + (y - cy) ** 2 > radius ** 2:
                    continue
            put(im, x, y, fill)
    for x in range(w):
        if im.getpixel((x, 0))[3]:
            put(im, x, 0, rim_dark)
        if im.getpixel((x, h - 1))[3]:
            put(im, x, h - 1, rim_light)
    for y in range(h):
        if im.getpixel((0, y))[3]:
            put(im, 0, y, rim_dark)
        if im.getpixel((w - 1, y))[3]:
            put(im, w - 1, y, rim_light)
    return im


def switch(on):
    """20x10, house style (STYLE-CHECK): off = grey track, knob left, red corner; on = green track, knob right."""
    im = img(20, 10)
    if True:
        oy = 0
        track = (60, 160, 70, 255) if on else (70, 72, 80, 255)
        for y in range(1, 9):
            for x in range(1, 19):
                if (x in (1, 18)) and (y in (1, 8)):
                    continue
                put(im, x, oy + y, track)
        for x in range(2, 18):
            put(im, x, oy + 1, shade(track, 0.6))
        kx = 11 if on else 2
        for y in range(2, 8):
            for x in range(kx, kx + 7):
                put(im, x, oy + y, (235, 235, 240, 255) if on else (190, 190, 196, 255))
        bevel(im, kx, oy + 2, kx + 6, oy + 7, (255, 255, 255, 255), (120, 120, 128, 255))
        if not on:
            for (x, y) in ((16, 6), (17, 6), (16, 7), (17, 7)):
                put(im, x, oy + y, (208, 48, 48, 255))
    return im


def iso_single(edge=False):
    """64x64: the vault seen from the front-right and above, with the lid line, the latch and the three inlay pockets.

    edge=True gives only the outline (tinted at draw time with the tier colour); edge=False the shaded body.
    VaultAutomationView draws the arrows by code from the same geometry (VaultLayout.Iso)."""
    im = img(64, 64)
    s = 22.0
    cx, cy = 32.0, 34.0
    ex, ez, ey = (0.866, 0.5), (-0.866, 0.5), (0.0, -1.0)

    def P(x, y, z):
        return (cx + (x * ex[0] + z * ez[0] + y * ey[0]) * s, cy + (x * ex[1] + z * ez[1] + y * ey[1]) * s)

    def fill_poly(pts, col):
        ys = [p[1] for p in pts]
        for y in range(int(min(ys)), int(max(ys)) + 1):
            xs = []
            for i in range(len(pts)):
                (x0, y0), (x1, y1) = pts[i], pts[(i + 1) % len(pts)]
                if (y0 <= y + 0.5 < y1) or (y1 <= y + 0.5 < y0):
                    xs.append(x0 + (y + 0.5 - y0) * (x1 - x0) / (y1 - y0))
            xs.sort()
            for a, b in zip(xs[::2], xs[1::2]):
                for x in range(int(round(a)), int(round(b))):
                    put(im, x, y, col)

    def line(p0, p1, col):
        n = int(max(abs(p1[0] - p0[0]), abs(p1[1] - p0[1]))) + 1
        for t in range(n + 1):
            put(im, int(round(p0[0] + (p1[0] - p0[0]) * t / n)), int(round(p0[1] + (p1[1] - p0[1]) * t / n)), col)

    w = 0.5
    top = [P(-w, .5, -.5), P(w, .5, -.5), P(w, .5, .5), P(-w, .5, .5)]
    front = [P(-w, .5, .5), P(w, .5, .5), P(w, -.5, .5), P(-w, -.5, .5)]
    right = [P(w, .5, .5), P(w, .5, -.5), P(w, -.5, -.5), P(w, -.5, .5)]
    if not edge:
        fill_poly(top, (88, 90, 104, 255))
        fill_poly(front, (58, 60, 72, 255))
        fill_poly(right, (42, 44, 54, 255))
        # lid line, then on the front: the three inlay pockets on the lid's edge and the latch under it
        line(P(-w, .12, .5), P(w, .12, .5), (24, 24, 30, 255))
        line(P(w, .12, .5), P(w, .12, -.5), (24, 24, 30, 255))
        for x in (-.25, 0, .25):
            fill_poly([P(x - .07, .36, .5), P(x + .07, .36, .5), P(x + .07, .22, .5), P(x - .07, .22, .5)], (20, 20, 26, 255))
        fill_poly([P(-.08, .1, .5), P(.08, .1, .5), P(.08, -.14, .5), P(-.08, -.14, .5)], (150, 150, 160, 255))
    else:
        for poly in (top, front, right):
            for i in range(len(poly)):
                line(poly[i], poly[(i + 1) % len(poly)], (255, 255, 255, 255))
    return im


def main(out):
    os.makedirs(out, exist_ok=True)
    parts = {
        "frame": frame(), "frame_light": frame(light=True), "frame_edge": frame_edge(), "corner": corner(),
        "plate": plate(), "plate_light": plate(light=True), "slot": slot(), "slot_light": slot(light=True),
        "slot_pin": slot_pin(), "slot_lock": slot_lock(),
        "button": button("off"), "button_hover": button("hover"), "button_on": button("on"),
        "fill_bar": flat_box(16, 4, (8, 8, 12, 200), (90, 90, 100, 255), (4, 4, 6, 255)),
        "search_box": flat_box(16, 16, (10, 10, 14, 220), (255, 255, 255, 255), (255, 255, 255, 255), radius=3),
        "toast": flat_box(16, 16, (14, 14, 18, 235), (255, 255, 255, 255), (255, 255, 255, 255), radius=4),
        "menu": flat_box(16, 16, (20, 20, 26, 245), (90, 92, 104, 255), (6, 6, 8, 255)),
        "segment": flat_box(12, 12, (40, 42, 50, 255), (90, 92, 104, 255), (10, 10, 12, 255)),
        "segment_on": flat_box(12, 12, (200, 200, 200, 255), (255, 255, 255, 255), (110, 110, 110, 255)),
        "switch_off": switch(False), "switch_on": switch(True),
        "chip": flat_box(12, 10, (44, 46, 58, 255), (120, 122, 136, 255), (12, 12, 16, 255), radius=3),
        "scroll_track": flat_box(6, 16, (12, 12, 16, 230), (70, 72, 84, 255), (4, 4, 6, 255)),
        "scroll_thumb": flat_box(6, 12, (200, 200, 200, 255), (255, 255, 255, 255), (100, 100, 100, 255)),
        "head_frame": flat_box(10, 10, (0, 0, 0, 0), (230, 230, 236, 255), (40, 40, 46, 255)),
        "iso_single": iso_single(), "iso_single_edge": iso_single(edge=True),
        "icon_search": icon(SEARCH),
    }
    for name, art in ICONS.items():
        parts["icon_" + name] = icon(art)
    for name, im in parts.items():
        im.save(os.path.join(out, name + ".png"))
    print(len(parts), "textures in", out)


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else OUT)
