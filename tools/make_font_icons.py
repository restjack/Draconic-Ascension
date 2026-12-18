"""Draw the icon characters of DA's screen fonts (#568): tick, hourglass, cross, stars, house, arrows ... as white
glyph sheets for a Minecraft `bitmap` font provider, so they are drawn crisp beside the smooth (Roboto) and the pixel
font instead of falling back to the game's thin 16 px Unifont glyphs.

Usage: python -I tools/make_font_icons.py
Writes src/main/resources/assets/draconicascension/textures/font/icons_<8 * N>.png for GUI scale N = 1 to 6: the same
art in 8 N px cells, so at GUI scale N one texel is one screen pixel (font/ui_N.json and font/pixel_N.json; scale 2
is font/ui.json and font/pixel.json), and puts the bitmap provider that maps the characters to them first in each
of those font files (FontIconsTest checks every icon character used on a screen is in it).

Own art, plain Python (pngio, no Pillow): each glyph is a few shapes in logical units (one unit = one GUI pixel; the
glyph box is `width` x 7 above the baseline, like a capital letter of the pixel font), filled by sampling every texel
several times (smooth edges, like the HD glyphs of tools/make_hd_icons.py). Scale 1 is hand-set pixel art
(PIXELS), like the pixel font's letters. White on clear: the game tints a glyph to the text colour.

Width: the game gives a bitmap glyph the advance round(last used column / N) + 1. Each glyph has a fixed logical
width; when its art leaves the last column of that width empty at some scale, the script puts one alpha-1 texel there
(invisible) so the advance, and so every text width, is the same at every GUI scale.
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import pngio  # noqa: E402

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "draconicascension")
OUT = os.path.join(ASSETS, "textures", "font")
FONTS = os.path.join(ASSETS, "font")
SCALES = (1, 2, 3, 4, 5, 6)
COLS = 16  # glyphs per sheet row

HEAVY = 1.45  # tick, cross: a bold stroke, as the heavy check mark and heavy X
LINE = 1.1  # arrows, outlines: about Roboto Medium's stem


# ------------------------------------------------------------------ shapes (logical units, y down, baseline y = 7)

def _seg_dist2(px, py, ax, ay, bx, by):
    dx, dy = bx - ax, by - ay
    ll = dx * dx + dy * dy
    t = 0.0 if ll == 0 else max(0.0, min(1.0, ((px - ax) * dx + (py - ay) * dy) / ll))
    qx, qy = ax + t * dx - px, ay + t * dy - py
    return qx * qx + qy * qy


def line(points, w):
    """A stroke of width w along the points (round joins and ends)."""
    r2 = (w / 2) ** 2
    segs = list(zip(points, points[1:]))
    return lambda x, y: any(_seg_dist2(x, y, a[0], a[1], b[0], b[1]) <= r2 for a, b in segs)


def poly(points):
    """A filled polygon (even-odd)."""
    def inside(x, y):
        c = False
        n = len(points)
        for i in range(n):
            x1, y1 = points[i]
            x2, y2 = points[(i + 1) % n]
            if (y1 > y) != (y2 > y) and x < x1 + (y - y1) * (x2 - x1) / (y2 - y1):
                c = not c
        return c
    return inside


def rect(x0, y0, x1, y1):
    return lambda x, y: x0 <= x <= x1 and y0 <= y <= y1


def disc(cx, cy, r):
    return lambda x, y: (x - cx) ** 2 + (y - cy) ** 2 <= r * r


def ring(cx, cy, r_out, r_in, gap=None):
    """A ring; gap = (from, to) in degrees (0 = right, 90 = down) left open."""
    def inside(x, y):
        d2 = (x - cx) ** 2 + (y - cy) ** 2
        if not r_in * r_in <= d2 <= r_out * r_out:
            return False
        if gap is None:
            return True
        a = math.degrees(math.atan2(y - cy, x - cx)) % 360
        lo, hi = gap[0] % 360, gap[1] % 360
        return not (lo <= a <= hi if lo <= hi else (a >= lo or a <= hi))
    return inside


def star_points(cx, cy, r_out, r_in):
    pts = []
    for i in range(10):
        a = math.radians(-90 + 36 * i)
        r = r_out if i % 2 == 0 else r_in
        pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    return pts


def minus(shape, *holes):
    return lambda x, y: shape(x, y) and not any(h(x, y) for h in holes)


def union(*shapes):
    return lambda x, y: any(s(x, y) for s in shapes)


# ------------------------------------------------------------------ the glyphs: (characters, logical width, shape)

def tick():
    return line([(0.75, 3.9), (2.6, 5.8), (6.25, 1.15)], HEAVY)


def hourglass():
    return union(rect(0, 0, 6, 1), rect(0, 6, 6, 7),
                 poly([(0.6, 1), (5.4, 1), (3.35, 3.5), (5.4, 6), (0.6, 6), (2.65, 3.5)]))


def cross(w):
    m = w / 2 + 0.15
    return union(line([(m, m + 0.5), (6 - m, 6.5 - m)], w), line([(6 - m, m + 0.5), (m, 6.5 - m)], w))


def ring_glyph():
    return ring(3.5, 3.5, 3.4, 2.15)


def star():
    return poly(star_points(3.5, 3.85, 3.75, 1.55))


def star_outline():
    pts = star_points(3.5, 3.85, 3.25, 1.4)
    return line(pts + [pts[0]], 0.95)


def house():
    roof = poly([(-0.2, 3.6), (3.5, -0.05), (7.2, 3.6)])
    body = rect(1, 3, 6, 7)
    door = rect(2.9, 4.6, 4.1, 7.1)
    return minus(union(roof, body), door)


def cycle():
    # a clockwise ring open at the top right, the head at the top end of the arc pointing right
    arc = ring(3.5, 3.75, 3.2, 2.05, gap=(-80, -15))
    head = poly([(3.0, -0.25), (6.05, 1.15), (3.0, 3.4)])
    return union(arc, head)


def arrow_h(right, w=7.0, shaft=LINE):
    hy = 3.5
    if right:
        return union(rect(0.3, hy - shaft / 2, w - 2.5, hy + shaft / 2),
                     poly([(w - 3.4, hy - 3.2), (w, hy), (w - 3.4, hy + 3.2)]))
    return union(rect(2.5, hy - shaft / 2, w - 0.3, hy + shaft / 2),
                 poly([(3.4, hy - 3.2), (0, hy), (3.4, hy + 3.2)]))


def arrow_both():
    hy = 3.5
    return union(rect(2, hy - LINE / 2, 6, hy + LINE / 2),
                 poly([(2.8, hy - 2.8), (0, hy), (2.8, hy + 2.8)]),
                 poly([(5.2, hy - 2.8), (8, hy), (5.2, hy + 2.8)]))


def arrow_v(down, w=5.0, shaft=LINE):
    cx = w / 2
    if down:
        return union(rect(cx - shaft / 2, 0, cx + shaft / 2, 4),
                     poly([(0, 3.6), (w, 3.6), (cx, 7)]))
    return union(rect(cx - shaft / 2, 3, cx + shaft / 2, 7),
                 poly([(0, 3.4), (w, 3.4), (cx, 0)]))


def triangle(kind):
    if kind == "left":
        return poly([(4, 0.4), (0, 3.5), (4, 6.6)])
    if kind == "right":
        return poly([(0, 0.4), (4, 3.5), (0, 6.6)])
    if kind == "up":
        return poly([(0, 6), (2.5, 1.6), (5, 6)])
    return poly([(0, 2.6), (5, 2.6), (2.5, 6)])  # small down (dropdown caret)


def square():
    return rect(0, 1.5, 5, 6.5)


def diamond(outline):
    pts = [(3, 0.5), (6, 3.5), (3, 6.5), (0, 3.5)]
    if not outline:
        return poly(pts)
    q = [(3, 1.0), (5.5, 3.5), (3, 6.0), (0.5, 3.5)]
    return line(q + [q[0]], 1.0)


def search():
    return union(ring(2.75, 2.75, 2.75, 1.6), line([(4.5, 4.5), (6.3, 6.3)], 1.5))


def pencil():
    # bottom left to top right: tip, body, a cut before the end cap
    a = math.radians(-45)
    ca, sa = math.cos(a), math.sin(a)

    def p(u, v):
        return (3.5 + u * ca - v * sa, 3.5 + u * sa + v * ca)
    L, H = 3.9, 1.05
    body = poly([p(-L + 1.6, -H), p(L, -H), p(L, H), p(-L + 1.6, H)])
    tip = poly([p(-L + 1.6, -H), p(-L + 1.6, H), p(-L, 0)])
    cut = poly([p(L - 1.5, -H - 1), p(L - 1.0, -H - 1), p(L - 1.0, H + 1), p(L - 1.5, H + 1)])
    return minus(union(body, tip), cut)


def dot():
    return disc(1, 4.25, 1.15)


# Order = sheet order (row by row). Several characters can share one drawing (✔ and ✓).
GLYPHS = [
    ("✔✓", 7, tick()),            # working, active, on, picked
    ("⌛", 6, hourglass()),        # waiting, warning
    ("✖", 6, cross(HEAVY)),       # stopped, problem, off
    ("✕", 6, cross(LINE)),        # remove, no side
    ("○", 7, ring_glyph()),       # standby
    ("★", 7, star()),             # favourite, pinned
    ("☆", 7, star_outline()),     # not pinned
    ("⌂", 7, house()),            # home point
    ("⟳", 7, cycle()),            # ready, refreshing
    ("→", 7, arrow_h(True)),      # A→Z, Off → In, craft arrow
    ("←", 7, arrow_h(False)),
    ("↔", 8, arrow_both()),       # paired pedestal, both ways
    ("↑", 5, arrow_v(False)),     # sort direction
    ("↓", 5, arrow_v(True)),
    ("⬆", 6, arrow_v(False, 6.0, 2.0)),  # Weave Out
    ("⬇", 6, arrow_v(True, 6.0, 2.0)),   # Weave In
    ("◀", 4, triangle("left")),   # page buttons
    ("▶", 4, triangle("right")),
    ("▲", 5, triangle("up")),     # sorted column
    ("▾", 5, triangle("down")),   # dropdown
    ("■", 5, square()),           # legend key
    ("◆", 6, diamond(False)),     # Solar link corners
    ("◇", 6, diamond(True)),
    ("⌕", 7, search()),           # search box
    ("✎", 7, pencil()),           # rename
    ("•", 2, dot()),              # changed, used (same width as the game's bullet)
]


# GUI scale 1: hand-set pixel art (8 px cells, like the pixel font's letters), rows from the top; '#' = on. Same width
# as the drawing above. Shapes sampled at 8 px blur into blobs, so scale 1 does not use them.
PIXELS = {
    "✔": ["......#", ".....##", "#...##.", "##.##..", ".###...", "..#...."],
    "⌛": ["######", ".####.", "..##..", "..##..", ".#..#.", ".####.", "######"],
    "✖": ["", "##..##", ".####.", "..##..", ".####.", "##..##"],
    "✕": ["", "#....#", ".#..#.", "..##..", "..##..", ".#..#.", "#....#"],
    "○": ["..###..", ".#...#.", "#.....#", "#.....#", "#.....#", ".#...#.", "..###.."],
    "★": ["...#...", "..###..", "#######", ".#####.", "..###..", ".##.##.", "##...##"],
    "☆": ["...#...", "..#.#..", "##...##", "#.....#", ".#...#.", ".#.#.#.", "##...##"],
    "⌂": ["...#...", "..###..", ".#####.", "#######", ".##.##.", ".##.##.", ".##.##."],
    "⟳": ["..###..", ".#...#.", "#...###", "#....#.", "#......", ".#...#.", "..###.."],
    "→": ["", "....#..", "....##.", "#######", "....##.", "....#.."],
    "←": ["", "..#....", ".##....", "#######", ".##....", "..#...."],
    "↔": ["", "..#..#..", ".##..##.", "########", ".##..##.", "..#..#.."],
    "↑": ["..#..", ".###.", "#####", "..#..", "..#..", "..#..", "..#.."],
    "↓": ["..#..", "..#..", "..#..", "..#..", "#####", ".###.", "..#.."],
    "⬆": ["..##..", ".####.", "######", "..##..", "..##..", "..##..", "..##.."],
    "⬇": ["..##..", "..##..", "..##..", "..##..", "######", ".####.", "..##.."],
    "◀": ["...#", "..##", ".###", "####", ".###", "..##", "...#"],
    "▶": ["#...", "##..", "###.", "####", "###.", "##..", "#..."],
    "▲": ["", "", "", "..#..", ".###.", "#####"],
    "▾": ["", "", "", "#####", ".###.", "..#.."],
    "■": ["", "", "#####", "#####", "#####", "#####", "#####"],
    "◆": ["", "..##..", ".####.", "######", "######", ".####.", "..##.."],
    "◇": ["", "..##..", ".#..#.", "#....#", "#....#", ".#..#.", "..##.."],
    "⌕": [".###...", "#...#..", "#...#..", "#...#..", ".####..", "....##.", ".....##"],
    "✎": [".....##", "....###", "...###.", "..###..", ".###...", ".##....", "#......"],
    "•": ["", "", "", "##", "##"],
}
PIXELS["✓"] = PIXELS["✔"]


def cells():
    """(character, width, shape) per sheet cell."""
    out = []
    for chars, w, shape in GLYPHS:
        for ch in chars:
            out.append((ch, w, shape))
    return out


def chars_rows():
    cs = [c[0] for c in cells()]
    rows = []
    for i in range(0, len(cs), COLS):
        row = cs[i:i + COLS]
        rows.append("".join(row) + "\u0000" * (COLS - len(row)))
    return rows


def render(shape, w, n, ch=None):
    """The glyph at scale n: alpha per texel of its 8n x 8n cell."""
    size = 8 * n
    if n == 1:
        return pixel_art(PIXELS[ch], w)
    ss = max(4, 16 // n)  # sub-samples a side
    a = [[0] * size for _ in range(size)]
    for py in range(size):
        for px in range(w * n):
            hit = 0
            for sy in range(ss):
                y = (py + (sy + 0.5) / ss) / n
                for sx in range(ss):
                    x = (px + (sx + 0.5) / ss) / n
                    if shape(x, y):
                        hit += 1
            a[py][px] = int(round(hit * 255 / (ss * ss)))
    last = w * n - 1
    if not any(a[y][last] for y in range(size)):
        a[0][last] = 1  # width marker: same advance at every scale (see the module doc)
    for y in range(size):
        for x in range(w * n, size):
            if a[y][x]:
                raise SystemExit(f"glyph wider than {w}")
    return a


def pixel_art(rows, w):
    a = [[0] * 8 for _ in range(8)]
    for y, row in enumerate(rows):
        if len(row) not in (0, w):
            raise SystemExit(f"pixel row {row!r} is not {w} wide")
        for x, c in enumerate(row):
            if c == "#":
                a[y][x] = 255
    if not any(a[y][w - 1] for y in range(8)):
        a[0][w - 1] = 1
    return a


def provider_line(n):
    rows = ", ".join('"' + "".join(f"\\u{ord(c):04x}" for c in r) + '"' for r in chars_rows())
    return (f'    {{ "type": "bitmap", "file": "draconicascension:font/icons_{8 * n}.png", "height": 8, "ascent": 7, '
            f'"chars": [{rows}] }},')


def write_fonts():
    """Puts the bitmap provider first in font/ui*.json (smooth) and font/pixel*.json (pixel), one per GUI scale."""
    for n in SCALES:
        for kind in ("ui", "pixel"):
            name = f"{kind}.json" if n == 2 else f"{kind}_{n}.json"
            path = os.path.join(FONTS, name)
            if os.path.exists(path):
                with open(path, encoding="utf-8") as f:
                    lines = [ln for ln in f.read().split("\n") if '"type": "bitmap"' not in ln]
            elif kind == "pixel":
                lines = ["{", '  "providers": [', '    { "type": "reference", "id": "minecraft:default" }', "  ]", "}", ""]
            else:
                raise SystemExit("missing " + path)
            at = next(i for i, ln in enumerate(lines) if '"providers"' in ln) + 1
            lines.insert(at, provider_line(n))
            with open(path, "w", encoding="utf-8", newline="\n") as f:
                f.write("\n".join(lines))
            print("wrote", os.path.relpath(path, ROOT))


def main():
    os.makedirs(OUT, exist_ok=True)
    cs = cells()
    rows = (len(cs) + COLS - 1) // COLS
    for n in SCALES:
        size = 8 * n
        W, H = COLS * size, rows * size
        px = [(255, 255, 255, 0)] * (W * H)
        for i, (ch, w, shape) in enumerate(cs):
            ox, oy = (i % COLS) * size, (i // COLS) * size
            a = render(shape, w, n, ch)
            for y in range(size):
                for x in range(size):
                    if a[y][x]:
                        px[(oy + y) * W + ox + x] = (255, 255, 255, a[y][x])
        path = os.path.join(OUT, f"icons_{size}.png")
        pngio.write_png(path, W, H, px)
        print("wrote", os.path.relpath(path, ROOT))
    write_fonts()


if __name__ == "__main__":
    main()
