"""More HD screen sprites (#569), in plain Python (pngio, no Pillow): the same two kinds as tools/make_hd_icons.py, which
needs Pillow and so is not re-run (its files stay as they are).

Usage: python -I tools/make_hd_sprites.py
Own art, drawn from shapes: each texel is sampled several times (smooth edges, like the HD glyphs), coordinates in GUI
pixels (one GUI pixel = 2 texels: sharp at GUI scale 2).

- Glyphs (white on clear, tinted by the code to the text colour; listed in ui/GlyphSprites), in textures/gui/ui/hd/:
  arrow_left, arrow_right (page buttons), search (search box), 16 px drawn at 8; flow_arrow (Fusion Conductor input to
  output), 32 px drawn at 16.
- The Rift Charger's own icons redrawn in the flat HD style (coloured art with a dark outline, like ui/hd/info), in
  textures/gui/rift_charge/hd/: 24 px drawn at 12 on a 16 px button; slot_charge_big / slot_discharge_big 32 px drawn
  at 16 as the empty-slot hint. The old 16 px pixel art in rift_charge/ stays (keep-art rule); RiftUi.HD lists the
  names that have a redraw.
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import pngio  # noqa: E402

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
GUI = os.path.join(ROOT, "src", "main", "resources", "assets", "draconicascension", "textures", "gui")
UI_HD = os.path.join(GUI, "ui", "hd")
CHARGE_HD = os.path.join(GUI, "rift_charge", "hd")
SS = 4  # sub-samples a side per texel
WHITE = (255, 255, 255)
OUTLINE = (24, 24, 30)


# ------------------------------------------------------------------ shapes (GUI px, y down)

def _seg_dist2(px, py, ax, ay, bx, by):
    dx, dy = bx - ax, by - ay
    ll = dx * dx + dy * dy
    t = 0.0 if ll == 0 else max(0.0, min(1.0, ((px - ax) * dx + (py - ay) * dy) / ll))
    qx, qy = ax + t * dx - px, ay + t * dy - py
    return qx * qx + qy * qy


def line(points, w):
    r2 = (w / 2) ** 2
    segs = list(zip(points, points[1:]))
    return lambda x, y: any(_seg_dist2(x, y, a[0], a[1], b[0], b[1]) <= r2 for a, b in segs)


def poly(points):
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


def rrect(x0, y0, x1, y1, r):
    """A rounded rectangle."""
    def inside(x, y):
        if not (x0 <= x <= x1 and y0 <= y <= y1):
            return False
        cx = min(max(x, x0 + r), x1 - r)
        cy = min(max(y, y0 + r), y1 - r)
        return (x - cx) ** 2 + (y - cy) ** 2 <= r * r
    return inside


def disc(cx, cy, r):
    return lambda x, y: (x - cx) ** 2 + (y - cy) ** 2 <= r * r


def ring(cx, cy, r_out, r_in):
    return lambda x, y: r_in * r_in <= (x - cx) ** 2 + (y - cy) ** 2 <= r_out * r_out


def union(*shapes):
    return lambda x, y: any(s(x, y) for s in shapes)


def minus(shape, *holes):
    return lambda x, y: shape(x, y) and not any(h(x, y) for h in holes)


def moved(shape, dx, dy, k=1.0):
    """The shape scaled by k about the origin, then moved by (dx, dy)."""
    return lambda x, y: shape((x - dx) / k, (y - dy) / k)


# ------------------------------------------------------------------ rendering

def render(layers, size_gui, px, outline=False):
    """layers: [(shape, rgb)] bottom first, in GUI px over a size_gui box; px texels a side. Returns RGBA pixels."""
    k = px / size_gui
    out = []
    offs = [(math.cos(a) * 0.5, math.sin(a) * 0.5) for a in (i * math.pi / 6 for i in range(12))] if outline else []
    for ty in range(px):
        for tx in range(px):
            r = g = b = a = 0.0
            n = SS * SS
            for sy in range(SS):
                y = (ty + (sy + 0.5) / SS) / k
                for sx in range(SS):
                    x = (tx + (sx + 0.5) / SS) / k
                    col = None
                    for shape, c in layers:
                        if shape(x, y):
                            col = c
                    if col is None and outline:
                        for ox, oy in offs:
                            if any(s(x + ox, y + oy) for s, _ in layers):
                                col = OUTLINE
                                break
                    if col is not None:
                        r += col[0]
                        g += col[1]
                        b += col[2]
                        a += 1
            if a == 0:
                out.append((0, 0, 0, 0))
            else:
                out.append((int(round(r / a)), int(round(g / a)), int(round(b / a)), int(round(a * 255 / n))))
    return out


def save(folder, name, px, pixels):
    path = os.path.join(folder, name + ".png")
    pngio.write_png(path, px, px, pixels)
    print("wrote", os.path.relpath(path, ROOT))


# ------------------------------------------------------------------ glyphs (8 GUI px; white)

def arrow_h(right):
    """Same build as make_hd_icons.py's arrow_up / arrow_down, turned a quarter."""
    w = 8 * 0.16
    if right:
        return union(rect(8 * .1, 4 - w / 2, 8 * .6, 4 + w / 2), poly([(8 * .5, 8 * .16), (8 * .5, 8 * .84), (8 * .92, 4)]))
    return union(rect(8 * .4, 4 - w / 2, 8 * .9, 4 + w / 2), poly([(8 * .5, 8 * .16), (8 * .5, 8 * .84), (8 * .08, 4)]))


def search():
    return union(ring(3.2, 3.2, 2.7, 1.55), line([(5.1, 5.1), (6.9, 6.9)], 1.6))


def flow_arrow():
    """16 GUI px: a wide flat arrow from the input grid to the output, a soft notch at its tail."""
    return poly([(1, 5.6), (8.6, 5.6), (8.6, 2.4), (15, 8), (8.6, 13.6), (8.6, 10.4), (1, 10.4), (3, 8)])


# ------------------------------------------------------------------ Rift Charger icons (12 GUI px; coloured)

PURPLE, PURPLE_L = (150, 90, 220), (196, 150, 245)
PINK = (236, 110, 190)
CYAN, CYAN_D = (90, 220, 230), (40, 150, 170)
GOLD, GOLD_D = (246, 196, 64), (196, 140, 30)
STEEL, STEEL_L, STEEL_D = (150, 156, 172), (206, 210, 222), (96, 100, 116)
ORANGE = (250, 150, 40)
GREEN = (90, 210, 100)
RED = (232, 64, 64)
PAPER = (244, 244, 250)
BLUE = (80, 140, 240)


def armor():
    body = poly([(3.2, 1.2), (4.8, 1.2), (6, 2.4), (7.2, 1.2), (8.8, 1.2), (11.2, 3.4), (9.8, 5.4), (9, 4.8),
                 (9, 10.8), (3, 10.8), (3, 4.8), (2.2, 5.4), (0.8, 3.4)])
    return [(body, PURPLE), (poly([(4.2, 4.6), (7.8, 4.6), (7.8, 9.8), (4.2, 9.8)]), PURPLE_L),
            (line([(4.9, 1.6), (6, 3.2), (7.1, 1.6)], 0.9), PURPLE_L)]


def curios():
    return [(ring(6, 4.2, 3.4, 2.1), CYAN), (line([(6, 7.4), (6, 8.2)], 1), GOLD_D),
            (poly([(6, 7.6), (8.2, 9.6), (6, 11.6), (3.8, 9.6)]), PINK), (disc(5.4, 9.1, 0.6), PAPER)]


def offhand():
    shield = poly([(1.8, 1.4), (10.2, 1.4), (10.2, 5.4), (6, 11.2), (1.8, 5.4)])
    return [(shield, STEEL), (poly([(5, 1.4), (7, 1.4), (7, 10.2), (6, 11.2), (5, 10.2)]), BLUE),
            (rect(1.8, 4.2, 10.2, 5.6), BLUE)]


def hotbar():
    out = [(rrect(0.6, 3.4, 11.4, 8.6, 1), STEEL_D)]
    for i in range(3):
        x = 1.6 + i * 3.3
        out.append((rect(x, 4.4, x + 2.6, 7.6), STEEL_L if i != 1 else GOLD))
    return out


def main_inv():
    out = [(rrect(0.6, 1.2, 11.4, 10.8, 1), STEEL_D)]
    for row in range(3):
        for col in range(3):
            x, y = 1.6 + col * 3.3, 2.2 + row * 2.9
            out.append((rect(x, y, x + 2.6, y + 2.0), STEEL_L))
    return out


def battery_shape(x0, y0, x1, y1):
    cx = (x0 + x1) / 2
    return union(rrect(x0, y0 + 1, x1, y1, 0.8), rect(cx - 1.1, y0, cx + 1.1, y0 + 1.2))


def battery(level=0.7, fill=ORANGE, x0=3, y0=0.8, x1=9, y1=11.2):
    top = y1 - 0.9 - (y1 - y0 - 2.8) * level
    return [(battery_shape(x0, y0, x1, y1), STEEL), (rect(x0 + 0.9, y0 + 1.9, x1 - 0.9, y1 - 0.9), STEEL_D),
            (rect(x0 + 0.9, top, x1 - 0.9, y1 - 0.9), fill)]


def skip_battery():
    return battery()


GROUPS = {"armor": armor, "curios": curios, "held": offhand, "main": main_inv}


def order(group):
    """The group's icon small at the top left, a gold arrow, the charger slot it goes to first at the bottom right."""
    mini = [(moved(s, 0.2, 0.2, 0.55), c) for s, c in GROUPS[group]()]
    slot = [(rrect(6.4, 6.4, 11.4, 11.4, 0.8), STEEL_D), (rect(7.4, 7.4, 10.4, 10.4), PURPLE if group == "main" else STEEL_L)]
    arrow = [(union(rect(6.6, 2.4, 8.8, 3.6), poly([(8.4, 0.8), (11.4, 3), (8.4, 5.2)])), GOLD)]
    return mini + slot + arrow


def below():
    return battery(0.45, ORANGE, 1, 0.8, 7, 11.2) + [(poly([(7.6, 6.6), (11.4, 3.6), (11.4, 9.6)]), RED)]


def revoke():
    card = [(rrect(0.8, 2.4, 11.2, 9.6, 1), STEEL_L), (rect(0.8, 4, 11.2, 5.2), STEEL_D), (rect(2, 6.6, 6, 7.6), STEEL)]
    x = line([(3.2, 1.6), (8.8, 10.4)], 1.7), line([(8.8, 1.6), (3.2, 10.4)], 1.7)
    return card + [(x[0], RED), (x[1], RED)]


def page():
    out = [(rrect(1.6, 0.8, 10.4, 11.2, 1), PURPLE), (rect(2.6, 1.8, 9.4, 10.2), PAPER)]
    for i in range(4):
        y = 3 + i * 1.9
        out += [(rect(3.4, y, 4.4, y + 1), PINK), (rect(5.2, y, 8.6, y + 1), STEEL)]
    return out


def bolt(dx, dy, k=1.0):
    return moved(poly([(3.4, 0), (0.6, 4.4), (2.6, 4.4), (1.6, 8), (4.6, 3.2), (2.6, 3.2)]), dx, dy, k)


def slot_charge(down):
    """Charge (up arrow) or discharge (down arrow) the item in the slot: a battery with a bolt, the arrow beside it."""
    out = [(battery_shape(0.8, 0.8, 7, 11.2), STEEL), (rect(1.7, 2.7, 6.1, 10.3), STEEL_D), (bolt(1.6, 2.4, 1.05), GOLD)]
    if down:
        out.append((union(rect(8.6, 2, 10.4, 7), poly([(7.2, 6.4), (11.8, 6.4), (9.5, 10.4)])), ORANGE))
    else:
        out.append((union(rect(8.6, 5, 10.4, 10), poly([(7.2, 5.6), (11.8, 5.6), (9.5, 1.6)])), GREEN))
    return out


def main():
    save(UI_HD, "arrow_left", 16, render([(arrow_h(False), WHITE)], 8, 16))
    save(UI_HD, "arrow_right", 16, render([(arrow_h(True), WHITE)], 8, 16))
    save(UI_HD, "search", 16, render([(search(), WHITE)], 8, 16))
    save(UI_HD, "flow_arrow", 32, render([(flow_arrow(), WHITE)], 16, 32))

    icons = {"g_armor": armor(), "g_curios": curios(), "g_offhand": offhand(), "g_hotbar": hotbar(), "g_main": main_inv(),
             "battery": skip_battery(), "below": below(), "revoke": revoke(), "page": page(),
             "slot_charge": slot_charge(False), "slot_discharge": slot_charge(True)}
    for g in ("armor", "curios", "held", "main"):
        icons["order_" + g] = order(g)
    for name, layers in icons.items():
        save(CHARGE_HD, name, 24, render(layers, 12, 24, outline=True))
    for name in ("slot_charge", "slot_discharge"):
        save(CHARGE_HD, name + "_big", 32, render(icons[name], 12, 32, outline=True))


if __name__ == "__main__":
    main()
