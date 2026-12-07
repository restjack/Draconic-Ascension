"""Redstone Crystal (#80), option 1 mockup: the crystal links straight to redstone blocks with the Crystal Binder
(like DE's Wireless Energy Crystal links to machines). Thin beams in the channel colour: bright when on, dim when off.

    python tools/make_redstone_links_mockup.py   -> docs/mockups/redstone-crystal/option1-links.png

Mockup only (flat-shaded renders, Arial text); nothing here goes into the jar.
"""
import math
import os
import sys

from PIL import Image, ImageDraw, ImageFilter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from make_redstone_crystal_mockup import DYE, DYES, BG, box, look_b, font  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "docs/mockups/redstone-crystal/option1-links.png")

STONE, STONE_TOP = (118, 118, 118), (135, 135, 135)
WOOD, WOOD_TOP = (150, 110, 60), (170, 130, 75)
IRON = (200, 200, 205)


def cols(side, top=None, bottom=None):
    return dict(top=top or side, bottom=bottom or side, n=side, s=side, e=side, w=side)


def move(polys, dx, dy, dz):
    return [([(x + dx, y + dy, z + dz) for x, y, z in pts], c) for pts, c in polys]


def rod(p0, p1, r, colour, sides=4):
    """A thin prism from p0 to p1 (beams, lever sticks)."""
    d = [p1[i] - p0[i] for i in range(3)]
    ln = math.sqrt(sum(x * x for x in d)) or 1
    d = [x / ln for x in d]
    a = (0, 1, 0) if abs(d[1]) < .9 else (1, 0, 0)
    u = (d[1] * a[2] - d[2] * a[1], d[2] * a[0] - d[0] * a[2], d[0] * a[1] - d[1] * a[0])
    ul = math.sqrt(sum(x * x for x in u))
    u = [x / ul for x in u]
    v = (d[1] * u[2] - d[2] * u[1], d[2] * u[0] - d[0] * u[2], d[0] * u[1] - d[1] * u[0])
    ring = lambda p: [tuple(p[i] + r * (math.cos(2 * math.pi * k / sides) * u[i] + math.sin(2 * math.pi * k / sides) * v[i]) for i in range(3))
                      for k in range(sides)]
    a0, a1 = ring(p0), ring(p1)
    polys = []
    for k in range(sides):
        j = (k + 1) % sides
        polys.append(([a0[k], a0[j], a1[j], a1[k]], colour))
        polys.append(([a0[k], a1[k], a1[j], a0[j]], colour))  # both windings: thin, seen from anywhere
    return polys


def stone_block(x, z):
    return box(x - .5, -.5, z - .5, x + .5, .5, z + .5, cols(STONE, STONE_TOP))


def lever(x, z, on):
    polys = stone_block(x, z) + box(x - .12, .5, z - .2, x + .12, .6, z + .2, cols((95, 95, 95)))
    tip = (x, 1.05, z + (.28 if on else -.28))
    polys += rod((x, .6, z), tip, .035, WOOD)
    polys += box(tip[0] - .05, tip[1] - .05, tip[2] - .05, tip[0] + .05, tip[1] + .05, tip[2] + .05,
                 cols((230, 40, 30) + ((1,) if on else ())))
    return polys


def daylight(x, z):
    return box(x - .5, -.5, z - .5, x + .5, -.125, z + .5, cols((160, 140, 110), top=(205, 215, 230)))


def plate(x, z):
    return stone_block(x, z) + box(x - .44, .5, z - .44, x + .44, .56, z + .44, cols((150, 150, 150)))


def lamp(x, z, on):
    c = (255, 210, 120, 1) if on else (110, 80, 50)
    return box(x - .5, -.5, z - .5, x + .5, .5, z + .5, cols(c))


def door(x, z, open_):
    if open_:
        return box(x - .5, -.5, z - .5, x - .31, 1.5, z + .5, cols(IRON))
    return box(x - .5, -.5, z - .5, x + .5, 1.5, z - .31, cols(IRON))


def piston(x, z, out):
    polys = box(x - .5, -.5, z - .5, x + .5, .5 - (0 if not out else .25), z + .5, cols((120, 115, 105), top=WOOD_TOP))
    if out:
        polys += box(x - .12, .25, z - .12, x + .12, 1.25, z + .12, cols(WOOD))
        polys += box(x - .5, 1.25, z - .5, x + .5, 1.5, z + .5, cols(WOOD, top=WOOD_TOP))
    return polys


def hub(x, z, live):
    """Look B: floating crystal over the base, 16 gems round the top; lit gems = live colours."""
    k = 1.6   # hubs drawn a bit larger than a block so they read at this distance
    return move([([(px * k, (py + .5) * k - .5, pz * k) for px, py, pz in pts], c) for pts, c in look_b_live(live)], x, 0, z)


def look_b_live(live):
    polys = look_b()
    # look_b lights a fixed set; recolour the gem boxes for this hub's live colours
    out, gem = [], 0
    names = [n for n, _ in DYES]
    for pts, c in polys:
        ys = [p[1] for p in pts]
        if min(ys) >= -.181 and max(ys) <= -.119 and len(pts) == 4:   # a gem face
            name = names[min(15, gem // 6)]
            col = DYE[name]
            c = col + (1,) if name in live else tuple(int(v * .3) for v in col)
            gem += 1
        out.append((pts, c))
    return out


def render(polys, size, yaw, pitch, scale, centre):
    cy, sy, cp, sp = math.cos(yaw), math.sin(yaw), math.cos(pitch), math.sin(pitch)

    def tf(p):
        x, y, z = p[0] - centre[0], p[1] - centre[1], p[2] - centre[2]
        x, z = x * cy - z * sy, x * sy + z * cy
        y, z = y * cp - z * sp, y * sp + z * cp
        return x, y, z

    def proj(p):
        x, y, _ = tf(p)
        return size[0] / 2 + x * scale, size[1] / 2 - y * scale

    img = Image.new("RGBA", size, (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    light = (-.4, .75, .55)
    ln = math.sqrt(sum(c * c for c in light))
    light = [c / ln for c in light]
    faces = []
    for pts, col in polys:
        t = [tf(p) for p in pts]
        u = [t[1][i] - t[0][i] for i in range(3)]
        w = [t[2][i] - t[0][i] for i in range(3)]
        n = (u[1] * w[2] - u[2] * w[1], u[2] * w[0] - u[0] * w[2], u[0] * w[1] - u[1] * w[0])
        nl = math.sqrt(sum(x * x for x in n)) or 1
        n = [x / nl for x in n]
        if n[2] <= 0:
            continue
        shade = 1.0 if len(col) == 4 else .5 + .5 * max(0, sum(n[i] * light[i] for i in range(3)))
        faces.append((sum(p[2] for p in t) / len(t), t, col[:3], shade))
    faces.sort(key=lambda f: f[0])
    for _, t, col, shade in faces:
        poly = [(size[0] / 2 + p[0] * scale, size[1] / 2 - p[1] * scale) for p in t]
        c = tuple(min(255, int(x * shade)) for x in col)
        d.polygon(poly, fill=c + (255,), outline=tuple(max(0, int(x * .8)) for x in c) + (255,))
    return img, proj


def button(x, z):
    return stone_block(x, z) + box(x - .19, .5, z - .12, x + .19, .62, z + .12, cols((140, 140, 140)))


def chevrons(d, proj, p0, p1, colour, n=5):
    """Small arrow heads along a strand, pointing the way the signal travels."""
    a, b = proj(p0), proj(p1)
    dx, dy = b[0] - a[0], b[1] - a[1]
    ln = math.hypot(dx, dy) or 1
    ux, uy = dx / ln, dy / ln
    for k in range(1, n + 1):
        t = k / (n + 1)
        cx, cy = a[0] + dx * t, a[1] + dy * t
        tip = (cx + ux * 7, cy + uy * 7)
        l = (cx - ux * 4 - uy * 6, cy - uy * 4 + ux * 6)
        r = (cx - ux * 4 + uy * 6, cy - uy * 4 - ux * 6)
        d.polygon([tip, l, r], fill=(255, 255, 255, 230), outline=colour + (255,))


def scene():
    W, H = 1480, 780
    A, B = (0, 0), (9, 0)
    hubs = {"A": A, "B": B}
    # (crystal, block, position, colour, In/Out, strength for inputs, model)
    links = [("A", "Lever", (-3.5, -3), "Red", "In", 15, lambda x, z: lever(x, z, True)),
             ("A", "Lever", (-4.2, 0), "Lime", "In", 15, lambda x, z: lever(x, z, True)),
             ("A", "Daylight Sensor", (-3.5, 3), "Yellow", "In", 7, daylight),
             ("A", "Pressure Plate", (-1, 4), "Light Blue", "In", 0, plate),
             ("A", "Redstone Lamp", (1.5, -3.8), "Purple", "Out", None, None),
             ("B", "Redstone Lamp", (12.5, -3), "Red", "Out", None, None),
             ("B", "Piston", (13.2, 0.3), "Lime", "Out", None, lambda x, z: piston(x, z, True)),
             ("B", "Iron Door", (12.5, 3.5), "Light Blue", "Out", None, lambda x, z: door(x, z, False)),
             ("B", "Comparator spot", (10, 4.2), "Yellow", "Out", None,
              lambda x, z: box(x - .5, -.5, z - .5, x + .5, -.375, z + .5, cols((165, 165, 160)))),
             ("B", "Button", (9.8, -3.6), "Purple", "In", 15, button)]
    strength = {}
    for _, _, _, colour, io, s, _ in links:
        if io == "In":
            strength[colour] = max(strength.get(colour, 0), s)
    live = {c for c, s in strength.items() if s > 0}
    polys = hub(*A, live) + hub(*B, live)
    beams = []
    top = lambda c: (c[0], 1.0, c[1])
    for hub_key, name, (x, z), colour, io, s, mk in links:
        polys += (mk or (lambda xx, zz: lamp(xx, zz, colour in live)))(x, z)
        if io == "In":
            tgt = (x, .7 if name in ("Lever", "Pressure Plate", "Button") else -.05, z)
        else:
            tgt = (x, -.3, z) if "Comparator" in name else (x, 1.0 if "Door" in name else .5, z)
        beams.append((top(hubs[hub_key]), tgt, DYE[colour], colour in live))
    # one relay route, a strand per live colour; the direction is the side its input is on
    strands = []
    for k, colour in enumerate(["Red", "Lime", "Yellow", "Purple"]):
        o = (k - 1.5) * .09
        p0, p1 = (A[0] + .3, 1.0 + o, A[1]), (B[0] - .3, 1.0 + o, B[1])
        back = colour == "Purple"
        strands.append(((p1, p0) if back else (p0, p1), DYE[colour]))
        beams.append((p0, p1, DYE[colour], True))
    for p0, p1, colour, on in beams:
        c = colour + (1,) if on else tuple(int(v * .55) for v in colour)
        polys += rod(p0, p1, .03 if on else .022, c)

    yaw, pitch, scale = .55, -.55, 66
    centre = (4.5, .3, 0.3)
    img, proj = render(polys, (W, H), yaw, pitch, scale, centre)
    glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    g = ImageDraw.Draw(glow)
    for p0, p1, colour, on in beams:
        if on:
            g.line([proj(p0), proj(p1)], fill=colour + (150,), width=9)
    for c in (A, B):
        x, y = proj((c[0], 1.0, c[1]))
        g.ellipse((x - 40, y - 60, x + 40, y + 30), fill=(235, 60, 50, 110))
    glow = glow.filter(ImageFilter.GaussianBlur(7))
    sheet = Image.new("RGBA", (W, H), BG + (255,))
    sheet.alpha_composite(glow)
    sheet.alpha_composite(img)
    d = ImageDraw.Draw(sheet, "RGBA")
    # direction arrows beside the route: forward colours above, the returning colour below
    a, b = proj((A[0] + 1.2, 1.0, A[1])), proj((B[0] - 1.2, 1.0, B[1]))
    ux, uy = b[0] - a[0], b[1] - a[1]
    ln = math.hypot(ux, uy)
    ux, uy = ux / ln, uy / ln
    nx, ny = uy, -ux
    for side, names, forward in ((-34, ("Red", "Lime", "Yellow"), True), (34, ("Purple",), False)):
        s0 = (a[0] + nx * side, a[1] + ny * side)
        s1 = (b[0] + nx * side, b[1] + ny * side)
        if not forward:
            s0, s1 = s1, s0
        for k, n in enumerate(names):
            off = (k - (len(names) - 1) / 2) * 5
            p0 = (s0[0] + nx * off, s0[1] + ny * off)
            p1 = (s1[0] + nx * off, s1[1] + ny * off)
            d.line([p0, p1], fill=DYE[n] + (255,), width=3)
        ex, ey = s1[0] - s0[0], s1[1] - s0[1]
        el = math.hypot(ex, ey)
        ex, ey = ex / el, ey / el
        tip = (s1[0] + ex * 14, s1[1] + ey * 14)
        d.polygon([tip, (s1[0] - ey * 9, s1[1] + ex * 9), (s1[0] + ey * 9, s1[1] - ex * 9)], fill=(240, 240, 240))
        label = ("A to B: " if forward else "B to A: ") + ", ".join(names)
        mx, my = (s0[0] + s1[0]) / 2 + nx * (22 if side > 0 else -22), (s0[1] + s1[1]) / 2 + ny * (22 if side > 0 else -22)
        d.text((mx - 60, my - 9), label, font=font(15, True), fill=(235, 235, 235))
    f, fb = font(15), font(17, True)
    for hub_key, name, (x, z), colour, io, s, _ in links:
        px, py = proj((x, -.6, z + .6)) if hub_key == "A" else proj((x + 1.1, -.6, z + 1.0))
        dx = -40 if hub_key == "A" else -10
        d.text((px + dx, py + 4), f"{name} ({io})", font=f, fill=(230, 230, 230))
        val = f"{s}" if io == "In" else ("on" if colour in live else "off")
        d.text((px + dx, py + 22), f"{colour}  {val}", font=f, fill=DYE[colour] if colour != "Purple" else (190, 120, 255))
    for label, c in (("Redstone Crystal A", A), ("Redstone Crystal B", B)):
        px, py = proj((c[0], -.6, c[1] + 1.1))
        d.text((px - 75, py + 6), label, font=fb, fill=(255, 255, 255))
    x, y = proj((4.5, 1.0, 0))
    d.text((16, 10), "Redstone Crystal (#80), option 1: one block that sends and receives; links straight to redstone blocks",
           font=font(20, True), fill=(255, 210, 120))
    d.text((16, 38), "Every link is In or Out. Red, Lime and Yellow go A to B; Purple (the button at B) comes back to the lamp at A on the same route.",
           font=f, fill=(200, 200, 210))
    d.text((16, 58), "Thin beam in the channel colour: bright = on, thin and dim = off (Light Blue: nobody on the plate, so the door stays shut).",
           font=f, fill=(200, 200, 210))
    return sheet

def link_screen():
    """The hub's screen lists links instead of faces."""
    S, pw, ph = 2, 312, 236
    W = 1400
    img = Image.new("RGBA", (W, ph * S + 70), BG + (255,))
    p = Image.new("RGBA", (pw * S, ph * S), (0, 0, 0, 0))
    d = ImageDraw.Draw(p, "RGBA")
    f, fs, ft = font(14), font(12), font(15, True)
    d.rectangle((0, 0, pw * S - 1, ph * S - 1), fill=(66, 66, 66), outline=(20, 20, 20), width=3)
    d.text((pw * S / 2 - 100, 8), "Draconic Redstone Crystal", font=ft, fill=(220, 220, 220))
    d.rectangle((pw * S - 28, 8, pw * S - 10, 26), fill=(240, 220, 90))
    hx = [14, 40, 228, 330, 392, 460, 556]
    for x, t in zip(hx, ("", "Linked block", "Where", "Colour", "In / Out", "Strength", "Invert")):
        d.text((x, 38), t, font=fs, fill=(200, 200, 200))
    d.rectangle((10, 56, pw * S - 12, 56 + 9 * 26 + 6), fill=(26, 26, 26), outline=(85, 85, 85))
    rows = [("Lever", "3 W, 3 N", "Red", "In", 15, "Off"), ("Lever", "4 W", "Lime", "In", 15, "Off"),
            ("Daylight Sensor", "3 W, 3 S", "Yellow", "In", 7, "Off"), ("Pressure Plate", "1 W, 4 S", "Light Blue", "In", 0, "Off"),
            ("Redstone Lamp", "2 E, 4 N", "Purple", "Out", 15, "Off"),
            ("Redstone Crystal B", "9 E  (relay)", "all", "Link", None, ""),
            ]
    for i, (blk, where, colour, io, val, inv) in enumerate(rows):
        y = 62 + i * 26
        if colour in DYE:
            d.rectangle((16, y + 3, 32, y + 19), fill=DYE[colour], outline=(0, 0, 0))
        else:
            for k, c in enumerate(("Red", "Lime", "Yellow")):
                d.rectangle((16 + k * 6, y + 3, 21 + k * 6, y + 19), fill=DYE[c])
        d.text((hx[1], y + 2), blk, font=f, fill=(230, 230, 230))
        d.text((hx[2], y + 2), where, font=f, fill=(180, 180, 190))
        d.text((hx[3], y + 2), colour, font=f, fill=DYE.get(colour, (230, 230, 230)))
        d.text((hx[4], y + 2), io, font=f, fill=(120, 230, 120) if io == "In" else (240, 200, 90) if io == "Out" else (180, 180, 255))
        if val is not None:
            d.rectangle((hx[5], y + 7, hx[5] + 60, y + 15), fill=(45, 45, 45))
            if val:
                d.rectangle((hx[5], y + 7, hx[5] + val * 4, y + 15), fill=DYE[colour])
            d.text((hx[5] + 66, y + 2), str(val), font=f, fill=(230, 230, 230))
        d.text((hx[6], y + 2), inv, font=f, fill=(170, 170, 170))
    d.rectangle((10, 56 + 9 * 26 + 14, pw * S - 12, ph * S - 12), fill=(90, 90, 96), outline=(40, 40, 40))
    d.text((18, 56 + 9 * 26 + 20), "Links 5 / 8 (block links: 16 blocks range)    Relay links 1 / 2 (32 blocks)    16 colours",
           font=f, fill=(225, 225, 225))
    d.text((18, 56 + 9 * 26 + 42), "Bind: Crystal Binder on this crystal, then on the block. Dye in your other hand sets the colour.",
           font=f, fill=(200, 200, 210))
    d.text((18, 56 + 9 * 26 + 64), "Click a row: change colour, In / Out, invert, or unlink. Live colours: Red, Lime, Yellow, Purple.",
           font=f, fill=(200, 200, 210))
    img.alpha_composite(p, ((W - pw * S) // 2, 50))
    ImageDraw.Draw(img).text((16, 14), "The hub's screen lists its links (shown 2x)", font=font(19, True), fill=(255, 210, 120))
    return img


def main():
    a, b = scene(), link_screen()
    sheet = Image.new("RGBA", (a.width, a.height + b.height), BG + (255,))
    sheet.alpha_composite(a, (0, 0))
    sheet.alpha_composite(b, (0, a.height))
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    sheet.convert("RGB").save(OUT)
    print("wrote", OUT)


if __name__ == "__main__":
    main()
