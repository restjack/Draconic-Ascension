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
#
# Brandon's Core's dynamicTex TILES the middle of a nine-slice part (and the edge strips along their length). So every
# line and highlight must sit inside the border, and the middle must be one flat colour (or clear), or it repeats as a
# grid. The window body (a top-to-bottom gradient with faint plate seams) is drawn by code in VaultSkin.window.

def ring(im, d, col, size):
    """Paint the square ring d px in from the edge of a size x size image."""
    for i in range(d, size - d):
        for (x, y) in ((i, d), (i, size - 1 - d), (d, i), (size - 1 - d, i)):
            put(im, x, y, col)


def frame(light=False):
    """32x32, nine-slice border 8, clear middle: black outline, a 3 px forged rim (lit top/left), then a dark groove
    where the tier edge sits (frame_edge) and a soft inner shadow. The body behind is VaultSkin's gradient."""
    im = img(32, 32)
    edge = (13, 14, 18, 255) if not light else (55, 55, 60, 255)
    rim = (58, 56, 66) if not light else (150, 150, 158)
    ring(im, 0, edge, 32)
    ring(im, 1, shade(rim, 1.55), 32)
    ring(im, 2, rim + (255,), 32)
    ring(im, 3, shade(rim, 0.6), 32)
    ring(im, 4, (8, 8, 10, 255) if not light else (60, 60, 66, 255), 32)
    ring(im, 5, (0, 0, 0, 120 if not light else 60), 32)
    ring(im, 6, (0, 0, 0, 60 if not light else 30), 32)
    ring(im, 7, (0, 0, 0, 25 if not light else 12), 32)
    # lit top and left of the rim, dark bottom and right (raised)
    for i in range(1, 31):
        put(im, i, 31 - 1, shade(rim, 0.7))
        put(im, 31 - 1, i, shade(rim, 0.7))
    return im


def frame_edge():
    """32x32, border 8, tinted: the tier-colour line in the groove (4 px in) and a short glow inwards. Clear middle."""
    im = img(32, 32)
    ring(im, 4, (255, 255, 255, 255), 32)
    ring(im, 5, (255, 255, 255, 90), 32)
    ring(im, 6, (255, 255, 255, 30), 32)
    return im


def corner():
    """14x14, tinted: a forged corner cap cut on the diagonal (top-left; flipped for the others), bright at the tip,
    darker inwards, with a rivet. Drawn 3 px outside the window corner."""
    im = img(14, 14)
    def inside(x, y):
        # the mockup's shape: M0 0 h6 l8 8 v6 h-6 L0 6 z
        return x + 0.5 <= 14 and y + 0.5 <= 14 and (y + 0.5) - (x + 0.5) <= 6 and (x + 0.5) - (y + 0.5) <= 6
    for y in range(14):
        for x in range(14):
            if inside(x, y):
                t = (x + y) / 26.0
                v = clamp(255 - 200 * t)
                put(im, x, y, (v, v, v, 255))
    for y in range(14):
        for x in range(14):
            if inside(x, y) and not all(inside(x + dx, y + dy) and 0 <= x + dx < 14 and 0 <= y + dy < 14
                                        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                put(im, x, y, (40, 40, 40, 255))
    put(im, 3, 3, (30, 30, 30, 255))
    put(im, 4, 3, (90, 90, 90, 255))
    put(im, 3, 4, (90, 90, 90, 255))
    put(im, 4, 4, (255, 255, 255, 255))
    return im


def plate(light=False):
    """24x24, nine-slice border 6: a sunken see-through plate (dark wash over the body), black lip, lit bottom edge,
    four rivets. Flat middle so it tiles clean."""
    im = img(24, 24)
    wash = (0, 0, 0, 85) if not light else (255, 255, 255, 60)
    for y in range(24):
        for x in range(24):
            put(im, x, y, wash)
    ring(im, 0, (0, 0, 0, 170) if not light else (40, 40, 46, 150), 24)
    for i in range(1, 23):
        put(im, i, 1, (0, 0, 0, 150) if not light else (0, 0, 0, 70))      # inner top shadow
        put(im, 1, i, (0, 0, 0, 110) if not light else (0, 0, 0, 50))
        put(im, i, 23, (255, 255, 255, 30) if not light else (255, 255, 255, 140))  # lit lower lip
        put(im, 23, i, (255, 255, 255, 18) if not light else (255, 255, 255, 110))
    for (x, y) in ((3, 3), (19, 3), (3, 19), (19, 19)):
        put(im, x, y, (216, 210, 196, 255))
        put(im, x + 1, y, (150, 146, 136, 255))
        put(im, x, y + 1, (150, 146, 136, 255))
        put(im, x + 1, y + 1, (40, 38, 34, 255))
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
    """18x18: a rounded recessed socket. Shadow along the top and left, lit lower lip, a soft lighter middle and a
    barely-there hexagon."""
    im = img(18, 18)
    base = (44, 47, 58) if not light else (139, 139, 139)
    for y in range(18):
        for x in range(18):
            d = math.hypot(x - 8.5, y - 7.5) / 9.0
            put(im, x, y, shade(base, 1.12 - 0.14 * d))
    hexagon(im, 8.5, 8.5, 5.5, shade(base, 1.18))
    dark = (10, 10, 14, 255) if not light else (55, 55, 55, 255)
    for i in range(18):
        put(im, i, 0, dark)
        put(im, 0, i, dark)
        put(im, i, 17, shade(base, 1.7) if not light else (255, 255, 255, 255))
        put(im, 17, i, shade(base, 1.35) if not light else (230, 230, 230, 255))
    for i in range(1, 17):
        put(im, i, 1, shade(base, 0.55))
        put(im, 1, i, shade(base, 0.7))
        put(im, i, 2, shade(base, 0.8))
    for (x, y) in ((0, 0), (17, 0), (0, 17), (17, 17)):
        put(im, x, y, (0, 0, 0, 0))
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
    """18x18 forged stud: rounded, black outline, top-lit gradient face, lit top edge, dark bottom lip.
    hover: brighter face. on: a light grey face, tinted with the tier colour at draw time."""
    im = img(18, 18)
    top, bot = {"off": ((78, 74, 88), (36, 34, 42)), "hover": ((104, 100, 116), (50, 48, 58)),
                "on": ((255, 255, 255), (190, 190, 190))}[state]
    for y in range(1, 17):
        t = (y - 1) / 15.0
        c = tuple(clamp(a + (b - a) * t) for a, b in zip(top, bot))
        for x in range(1, 17):
            put(im, x, y, c + (255,))
    for i in range(18):
        put(im, i, 0, (6, 6, 8, 255))
        put(im, i, 17, (6, 6, 8, 255))
        put(im, 0, i, (6, 6, 8, 255))
        put(im, 17, i, (6, 6, 8, 255))
    for i in range(2, 16):
        put(im, i, 1, shade(top, 1.35))
        put(im, i, 16, shade(bot, 0.55))
        put(im, i, 15, shade(bot, 0.75))
    for (x, y) in ((0, 0), (17, 0), (0, 17), (17, 17)):
        put(im, x, y, (0, 0, 0, 0))
    for (x, y) in ((1, 1), (16, 1), (1, 16), (16, 16)):
        put(im, x, y, (6, 6, 8, 255))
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
    # the button icons are drawn at 24x24 by make_vault_icons.py
    for name in ("settings", "sort", "fill", "deposit", "restock", "pin", "search"):
        parts.pop("icon_" + name, None)
    for name, im in parts.items():
        im.save(os.path.join(out, name + ".png"))
    print(len(parts), "textures in", out)


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else OUT)
