"""Draw the HD screen icons (#195): smooth icons at twice the size they are drawn on screen, so at GUI scale 2 one
texel is one screen pixel (the 16 px icons blur when drawn at 10 or 12 GUI px).

Usage: python -I tools/make_hd_icons.py
Writes src/main/resources/assets/draconicascension/textures/gui/ui/hd/<name>.png. Own art, drawn from shapes with
Pillow at 8x and scaled down (smooth edges). Two kinds:
- glyphs (white on clear, tinted by the code to the text colour): arrow_down, arrow_up, funnel, gauge, dots, caret,
  close, pencil, and the 3D view's corner bar (reset, fit, neighbours, beams, follow);
- coloured icons with a dark outline (side column and Settings rows): alerts, network, info, theme, lock, lock_open.
Sizes (px): glyphs 16 (drawn at 8 GUI px), close 14 (7), corner bar 20 (10), side column and Settings 24 (12).
Newer HD sprites (#569: arrow_left, arrow_right, search, flow_arrow, rift_charge/hd/) are drawn without Pillow by
tools/make_hd_sprites.py.
"""
import math
import os

from PIL import Image, ImageDraw, ImageFilter

OUT = os.path.join("src", "main", "resources", "assets", "draconicascension", "textures", "gui", "ui", "hd")
SS = 8  # supersampling
WHITE = (255, 255, 255, 255)


def canvas(px):
    n = px * SS
    return Image.new("RGBA", (n, n), (0, 0, 0, 0)), n


def save(img, px, name):
    img.resize((px, px), Image.LANCZOS).save(os.path.join(OUT, name + ".png"))
    print("wrote", name)


def outlined(img, width):
    """A dark outline round every shape (coloured icons), so they read on light and dark buttons."""
    a = img.split()[3]
    grown = a.filter(ImageFilter.MaxFilter(width * 2 + 1))
    out = Image.new("RGBA", img.size, (24, 24, 30, 0))
    out.putalpha(grown)
    out.alpha_composite(img)
    return out


def u(n, f):
    """f (0..1 of the icon) in supersampled pixels."""
    return f * n


# ------------------------------------------------------------------ glyphs (white, tinted in code)

def arrow(down):
    img, n = canvas(16)
    d = ImageDraw.Draw(img)
    w = u(n, 0.16)
    if down:
        d.rectangle([u(n, .5) - w / 2, u(n, .1), u(n, .5) + w / 2, u(n, .6)], WHITE)
        d.polygon([(u(n, .16), u(n, .5)), (u(n, .84), u(n, .5)), (u(n, .5), u(n, .92))], WHITE)
    else:
        d.rectangle([u(n, .5) - w / 2, u(n, .4), u(n, .5) + w / 2, u(n, .9)], WHITE)
        d.polygon([(u(n, .16), u(n, .5)), (u(n, .84), u(n, .5)), (u(n, .5), u(n, .08))], WHITE)
    return img


def funnel():
    img, n = canvas(16)
    d = ImageDraw.Draw(img)
    d.polygon([(u(n, .06), u(n, .14)), (u(n, .94), u(n, .14)), (u(n, .6), u(n, .52)), (u(n, .6), u(n, .88)),
               (u(n, .4), u(n, .78)), (u(n, .4), u(n, .52))], WHITE)
    return img


def gauge():
    img, n = canvas(16)
    d = ImageDraw.Draw(img)
    w = u(n, .13)
    d.arc([u(n, .06), u(n, .16), u(n, .94), u(n, 1.04)], 180, 360, WHITE, int(w))
    cx, cy = u(n, .5), u(n, .6)
    a = math.radians(-50)
    d.line([(cx, cy), (cx + math.cos(a) * u(n, .36), cy + math.sin(a) * u(n, .36))], WHITE, int(w))
    d.ellipse([cx - w, cy - w, cx + w, cy + w], WHITE)
    return img


def dots():
    img, n = canvas(16)
    d = ImageDraw.Draw(img)
    r = u(n, .1)
    for fx in (.18, .5, .82):
        d.ellipse([u(n, fx) - r, u(n, .55) - r, u(n, fx) + r, u(n, .55) + r], WHITE)
    return img


def caret():
    img, n = canvas(16)
    d = ImageDraw.Draw(img)
    d.polygon([(u(n, .2), u(n, .38)), (u(n, .8), u(n, .38)), (u(n, .5), u(n, .72))], WHITE)
    return img


def close():
    img, n = canvas(14)
    d = ImageDraw.Draw(img)
    w = int(u(n, .16))
    d.line([(u(n, .18), u(n, .18)), (u(n, .82), u(n, .82))], WHITE, w)
    d.line([(u(n, .82), u(n, .18)), (u(n, .18), u(n, .82))], WHITE, w)
    return img


def pencil():
    img, n = canvas(16)
    d = ImageDraw.Draw(img)
    # a pencil from bottom left to top right: body, tip
    a = math.radians(-45)
    ca, sa = math.cos(a), math.sin(a)

    def p(x, y):  # along, across -> point
        cx, cy = u(n, .5), u(n, .5)
        return (cx + x * ca - y * sa, cy + x * sa + y * ca)

    L, H = u(n, .42), u(n, .13)
    d.polygon([p(-L + u(n, .16), -H), p(L, -H), p(L, H), p(-L + u(n, .16), H)], WHITE)
    d.polygon([p(-L + u(n, .16), -H), p(-L + u(n, .16), H), p(-L - u(n, .04), 0)], WHITE)
    d.line([p(L - u(n, .14), -H), p(L - u(n, .14), H)], (0, 0, 0, 0), int(u(n, .05)))
    return img


def corner(name):
    img, n = canvas(20)
    d = ImageDraw.Draw(img)
    w = int(u(n, .11))
    if name == "reset":  # an open circle with an arrow head
        d.arc([u(n, .14), u(n, .14), u(n, .86), u(n, .86)], 40, 330, WHITE, w)
        d.polygon([(u(n, .62), u(n, .08)), (u(n, .95), u(n, .2)), (u(n, .66), u(n, .42))], WHITE)
    elif name == "fit":  # four corners
        L = u(n, .3)
        for sx, sy in ((0, 0), (1, 0), (0, 1), (1, 1)):
            x = u(n, .1) if sx == 0 else u(n, .9)
            y = u(n, .1) if sy == 0 else u(n, .9)
            dx = L if sx == 0 else -L
            dy = L if sy == 0 else -L
            d.line([(x, y), (x + dx, y)], WHITE, w)
            d.line([(x, y), (x, y + dy)], WHITE, w)
    elif name == "neighbours":  # a cube in the middle, four small ones round it
        s = u(n, .2)
        d.rectangle([u(n, .5) - s, u(n, .5) - s, u(n, .5) + s, u(n, .5) + s], WHITE)
        t = u(n, .09)
        for fx, fy in ((.5, .1), (.5, .9), (.1, .5), (.9, .5)):
            d.rectangle([u(n, fx) - t, u(n, fy) - t, u(n, fx) + t, u(n, fy) + t], WHITE)
    elif name == "beams":  # a dashed line with an arrow head
        for k in range(3):
            x0 = u(n, .06 + k * .22)
            d.line([(x0, u(n, .5)), (x0 + u(n, .13), u(n, .5))], WHITE, w)
        d.polygon([(u(n, .7), u(n, .26)), (u(n, .96), u(n, .5)), (u(n, .7), u(n, .74))], WHITE)
    elif name == "follow":  # an eye
        d.ellipse([u(n, .04), u(n, .26), u(n, .96), u(n, .74)], None, WHITE, w)
        r = u(n, .15)
        d.ellipse([u(n, .5) - r, u(n, .5) - r, u(n, .5) + r, u(n, .5) + r], WHITE)
    return img


# ------------------------------------------------------------------ coloured icons (side column, Settings)

def alerts():
    img, n = canvas(24)
    d = ImageDraw.Draw(img)
    d.polygon([(u(n, .5), u(n, .1)), (u(n, .93), u(n, .86)), (u(n, .07), u(n, .86))], (255, 204, 64, 255))
    w = u(n, .09)
    d.rounded_rectangle([u(n, .5) - w / 2, u(n, .34), u(n, .5) + w / 2, u(n, .6)], w / 2, (40, 32, 16, 255))
    d.ellipse([u(n, .5) - w * .6, u(n, .66), u(n, .5) + w * .6, u(n, .66) + w * 1.2], (40, 32, 16, 255))
    return outlined(img, SS)


def network():
    img, n = canvas(24)
    d = ImageDraw.Draw(img)
    pts = [(.5, .2), (.18, .78), (.82, .78)]
    for a, b in ((0, 1), (0, 2), (1, 2)):
        d.line([(u(n, pts[a][0]), u(n, pts[a][1])), (u(n, pts[b][0]), u(n, pts[b][1]))], (150, 220, 255, 255), int(u(n, .08)))
    r = u(n, .14)
    for (fx, fy), col in zip(pts, ((230, 70, 90, 255), (80, 200, 255, 255), (170, 120, 255, 255))):
        d.ellipse([u(n, fx) - r, u(n, fy) - r, u(n, fx) + r, u(n, fy) + r], col)
    return outlined(img, SS)


def info():
    img, n = canvas(24)
    d = ImageDraw.Draw(img)
    d.ellipse([u(n, .08), u(n, .08), u(n, .92), u(n, .92)], (70, 140, 240, 255))
    w = u(n, .13)
    d.rounded_rectangle([u(n, .5) - w / 2, u(n, .42), u(n, .5) + w / 2, u(n, .76)], w / 3, WHITE)
    d.ellipse([u(n, .5) - w * .65, u(n, .2), u(n, .5) + w * .65, u(n, .2) + w * 1.3], WHITE)
    return outlined(img, SS)


def theme():
    img, n = canvas(24)
    d = ImageDraw.Draw(img)
    d.pieslice([u(n, .08), u(n, .08), u(n, .92), u(n, .92)], 90, 270, (250, 250, 250, 255))
    d.pieslice([u(n, .08), u(n, .08), u(n, .92), u(n, .92)], 270, 90, (50, 52, 64, 255))
    return outlined(img, SS)


def lock(open_):
    img, n = canvas(24)
    d = ImageDraw.Draw(img)
    gold, dark = (232, 186, 70, 255), (90, 70, 30, 255)
    w = int(u(n, .1))
    if open_:
        d.arc([u(n, .44), u(n, .06), u(n, .86), u(n, .56)], 180, 360, (200, 204, 214, 255), w)
        d.line([(u(n, .86), u(n, .3)), (u(n, .86), u(n, .44))], (200, 204, 214, 255), w)
    else:
        d.arc([u(n, .26), u(n, .06), u(n, .74), u(n, .6)], 180, 360, (200, 204, 214, 255), w)
        d.line([(u(n, .26), u(n, .32)), (u(n, .26), u(n, .46))], (200, 204, 214, 255), w)
        d.line([(u(n, .74), u(n, .32)), (u(n, .74), u(n, .46))], (200, 204, 214, 255), w)
    d.rounded_rectangle([u(n, .14), u(n, .44), u(n, .86), u(n, .92)], u(n, .08), gold)
    d.ellipse([u(n, .43), u(n, .56), u(n, .57), u(n, .7)], dark)
    d.rectangle([u(n, .475), u(n, .64), u(n, .525), u(n, .8)], dark)
    return outlined(img, SS)


def main():
    os.makedirs(OUT, exist_ok=True)
    save(arrow(True), 16, "arrow_down")
    save(arrow(False), 16, "arrow_up")
    save(funnel(), 16, "funnel")
    save(gauge(), 16, "gauge")
    save(dots(), 16, "dots")
    save(caret(), 16, "caret")
    save(pencil(), 16, "pencil")
    save(close(), 14, "close")
    for c in ("reset", "fit", "neighbours", "beams", "follow"):
        save(corner(c), 20, "corner_" + c)
    save(alerts(), 24, "alerts")
    save(network(), 24, "network")
    save(info(), 24, "info")
    save(theme(), 24, "theme")
    save(lock(False), 24, "lock")
    save(lock(True), 24, "lock_open")


if __name__ == "__main__":
    main()
