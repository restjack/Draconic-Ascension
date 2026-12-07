"""Redstone Crystal (#80) mockup sheet: three block looks, a network example and the screen layout.

    python tools/make_redstone_crystal_mockup.py   -> docs/mockups/redstone-crystal/sheet.png

Mockup only (flat-shaded renders, Arial text); nothing here goes into the jar.
"""
import math
import os
import sys

from PIL import Image, ImageDraw, ImageFont, ImageFilter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from make_crystal_shapes import build, ring, fix_winding, HALF_A, OPTIONS  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "docs/mockups/redstone-crystal/sheet.png")

DYES = [("White", (240, 240, 240)), ("Orange", (249, 128, 29)), ("Magenta", (199, 78, 189)), ("Light Blue", (58, 179, 218)),
        ("Yellow", (254, 216, 61)), ("Lime", (128, 199, 31)), ("Pink", (243, 139, 170)), ("Gray", (71, 79, 82)),
        ("Light Gray", (157, 157, 151)), ("Cyan", (22, 156, 156)), ("Purple", (137, 50, 184)), ("Blue", (60, 68, 170)),
        ("Brown", (131, 84, 50)), ("Green", (94, 124, 22)), ("Red", (220, 40, 35)), ("Black", (29, 29, 33))]
DYE = dict(DYES)
TIER = (140, 60, 220)        # Wyvern purple trim, like the other crystal bases
BASE, BASE_TOP, BASE_DARK = (58, 58, 64), (78, 78, 86), (38, 38, 42)
CRYSTAL = (235, 60, 50)      # redstone red
BG = (24, 22, 30)


def font(size, bold=False):
    try:
        return ImageFont.truetype("arialbd.ttf" if bold else "arial.ttf", size)
    except OSError:
        return ImageFont.load_default()


# ------------------------------------------------------------------ tiny 3D: meshes with a colour per face

def box(x0, y0, z0, x1, y1, z1, colours):
    """colours: dict top/bottom/n/s/e/w -> rgb. Returns list of (quad points, rgb)."""
    p = lambda x, y, z: (x, y, z)
    return [([p(x0, y1, z0), p(x1, y1, z0), p(x1, y1, z1), p(x0, y1, z1)], colours["top"]),
            ([p(x0, y0, z1), p(x1, y0, z1), p(x1, y0, z0), p(x0, y0, z0)], colours["bottom"]),
            ([p(x0, y0, z0), p(x1, y0, z0), p(x1, y1, z0), p(x0, y1, z0)], colours["n"]),
            ([p(x1, y0, z1), p(x0, y0, z1), p(x0, y1, z1), p(x1, y1, z1)], colours["s"]),
            ([p(x1, y0, z0), p(x1, y0, z1), p(x1, y1, z1), p(x1, y1, z0)], colours["e"]),
            ([p(x0, y0, z1), p(x0, y0, z0), p(x0, y1, z0), p(x0, y1, z1)], colours["w"])]


def mesh(mk, colour, scale=1.0, dy=0.0, twist=0.0):
    v, f = mk()
    f = fix_winding(v, f)
    c, s = math.cos(twist), math.sin(twist)
    v = [((x * c - z * s) * scale, y * scale + dy, (x * s + z * c) * scale) for x, y, z in v]
    return [([v[a], v[b], v[cc]], colour) for a, b, cc in f]


def draw3d(polys, size, yaw=0.62, pitch=-0.5, zoom=1.0, glow=None, offset=(0, 0)):
    img = Image.new("RGBA", size, (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    cy, sy, cp, sp = math.cos(yaw), math.sin(yaw), math.cos(pitch), math.sin(pitch)

    def tf(p):
        x, y, z = p
        x, z = x * cy - z * sy, x * sy + z * cy
        y, z = y * cp - z * sp, y * sp + z * cp
        return x, y, z

    scale = size[1] / 2.1 * zoom
    light = (-.4, .7, .6)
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
        emissive = len(col) == 4
        shade = 1.0 if emissive else .45 + .55 * max(0, sum(n[i] * light[i] for i in range(3)))
        faces.append((sum(p[2] for p in t) / len(t), t, col[:3], shade))
    faces.sort(key=lambda x: x[0])
    for _, t, col, shade in faces:
        poly = [(size[0] / 2 + offset[0] + p[0] * scale, size[1] / 2 + offset[1] - p[1] * scale) for p in t]
        c = tuple(min(255, int(x * shade)) for x in col)
        d.polygon(poly, fill=c + (255,), outline=tuple(min(255, int(x * shade * 1.15)) for x in col) + (255,))
    if glow:
        halo = Image.new("RGBA", size, (0, 0, 0, 0))
        hd = ImageDraw.Draw(halo)
        gx, gy, gr = glow
        hd.ellipse((size[0] / 2 + gx * scale - gr * scale, size[1] / 2 - gy * scale - gr * scale,
                    size[0] / 2 + gx * scale + gr * scale, size[1] / 2 - gy * scale + gr * scale), fill=CRYSTAL + (90,))
        halo = halo.filter(ImageFilter.GaussianBlur(14))
        halo.alpha_composite(img)
        img = halo
    return img


def base_slab(trim=TIER):
    """Crystal base like the Field / Rift crystals: dark slab with a tier strip round the top edge."""
    cols = dict(top=BASE_TOP, bottom=BASE_DARK, n=BASE, s=BASE, e=BASE, w=BASE)
    polys = box(-.5, -.5, -.5, .5, -.18, .5, cols)
    strip = dict(top=trim, bottom=trim, n=trim, s=trim, e=trim, w=trim)
    for x0, z0, x1, z1 in ((-.5, -.52, .5, -.5), (-.5, .5, .5, .52), (-.52, -.5, -.5, .5), (.5, -.5, .52, .5)):
        polys += box(x0, -.24, z0, x1, -.2, z1, strip)
    return polys


def socket(face, colour, lit):
    """A square jack on one side face of the slab; lit = emissive (4-tuple colour)."""
    c = colour + (1,) if lit else tuple(int(x * .45) for x in colour)
    rim = dict(top=BASE_DARK, bottom=BASE_DARK, n=BASE_DARK, s=BASE_DARK, e=BASE_DARK, w=BASE_DARK)
    inner = dict(top=c, bottom=c, n=c, s=c, e=c, w=c)
    if face == "n":
        return box(-.17, -.45, -.53, .17, -.23, -.5, rim) + box(-.12, -.41, -.545, .12, -.27, -.53, inner)
    if face == "e":
        return box(.5, -.45, -.17, .53, -.23, .17, rim) + box(.53, -.41, -.12, .545, -.27, .12, inner)
    if face == "s":
        return box(-.17, -.45, .5, .17, -.23, .53, rim) + box(-.12, -.41, .53, .12, -.27, .545, inner)
    return box(-.53, -.45, -.17, -.5, -.23, .17, rim) + box(-.545, -.41, -.12, -.53, -.27, .12, inner)


def look_a():
    """A Face jacks: half crystal on the base, a coloured jack on each side face."""
    polys = base_slab()
    polys += mesh(HALF_A, CRYSTAL + (1,), scale=.9, dy=-.22)
    polys += socket("n", DYE["Red"], True) + socket("e", DYE["Lime"], True) + socket("s", DYE["Blue"], False) + socket("w", DYE["Yellow"], False)
    return polys


def look_b():
    """B Channel ring: full crystal floating over the base, 16 small gems round the top; lit = channel on."""
    polys = base_slab()
    polys += mesh(OPTIONS["A"][2], CRYSTAL + (1,), scale=.55, dy=.38)
    on = {"Red", "Lime", "Light Blue", "Yellow"}
    for i, (name, col) in enumerate(DYES):
        a = 2 * math.pi * i / 16
        x, z = .36 * math.cos(a), .36 * math.sin(a)
        c = col + (1,) if name in on else tuple(int(v * .35) for v in col)
        cc = dict(top=c, bottom=c, n=c, s=c, e=c, w=c)
        polys += box(x - .035, -.18, z - .035, x + .035, -.12, z + .035, cc)
    return polys


def look_c():
    """C Banded prism: crystal with a coloured band for each live channel, on a narrow pillar base."""
    cols = dict(top=BASE_TOP, bottom=BASE_DARK, n=BASE, s=BASE, e=BASE, w=BASE)
    polys = box(-.5, -.5, -.5, .5, -.38, .5, cols) + box(-.22, -.38, -.22, .22, -.1, .22, cols)
    strip = dict(top=TIER, bottom=TIER, n=TIER, s=TIER, e=TIER, w=TIER)
    polys += box(-.23, -.2, -.23, .23, -.16, .23, strip)
    polys += mesh(OPTIONS["A"][2], (200, 200, 210), scale=.6, dy=.42)
    for k, name in enumerate(("Red", "Lime", "Light Blue")):
        y = .3 + k * .09
        c = DYE[name] + (1,)
        polys += mesh(lambda yy=y: build([ring(6, .165, yy), ring(6, .165, yy + .045)], yy + .045, yy), c)
    return polys


# ------------------------------------------------------------------ 2D bits

def beam(d, a, b, colour, on, width=5):
    if on:
        for w, alpha in ((width + 8, 50), (width + 4, 110), (width, 255)):
            d.line([a, b], fill=colour + (alpha,), width=w)
        d.line([a, b], fill=(255, 255, 255, 160), width=1)
    else:
        n = int(math.dist(a, b) // 12)
        for i in range(n):
            t0, t1 = i / n, (i + .5) / n
            d.line([(a[0] + (b[0] - a[0]) * t0, a[1] + (b[1] - a[1]) * t0), (a[0] + (b[0] - a[0]) * t1, a[1] + (b[1] - a[1]) * t1)],
                   fill=tuple(int(c * .45) for c in colour) + (255,), width=3)


def lever(d, x, y, on, label, f):
    d.rectangle((x - 14, y + 8, x + 14, y + 18), fill=(110, 110, 110), outline=(60, 60, 60))
    tip = (x + 12, y - 16) if on else (x - 12, y - 16)
    d.line([(x, y + 8), tip], fill=(120, 90, 50), width=5)
    d.ellipse((tip[0] - 4, tip[1] - 4, tip[0] + 4, tip[1] + 4), fill=(200, 40, 30) if on else (90, 30, 25))
    d.text((x - 30, y + 24), label, font=f, fill=(220, 220, 220))


def lamp(d, x, y, on, f, label):
    c = (255, 215, 120) if on else (90, 70, 50)
    if on:
        d.rectangle((x - 22, y - 22, x + 22, y + 22), fill=(255, 200, 90, 70))
    d.rectangle((x - 16, y - 16, x + 16, y + 16), fill=c, outline=(60, 45, 30), width=2)
    d.text((x - 30, y + 22), label, font=f, fill=(220, 220, 220))


def network(w, h):
    img = Image.new("RGBA", (w, h), BG + (255,))
    d = ImageDraw.Draw(img, "RGBA")
    f, fb, fs = font(15), font(17, True), font(13)
    d.text((16, 10), "Example: three levers drive three colours; one relay; two receivers", font=fb, fill=(255, 210, 120))
    small = lambda: draw3d(look_a(), (150, 150))
    sender, relay, recv1, recv2 = (230, 205), (560, 140), (870, 110), (870, 330)
    lines = [("Red", True), ("Lime", True), ("Light Blue", False)]
    # beams: sender -> relay -> receivers, one line per colour, side by side
    for k, (name, on) in enumerate(lines):
        o = (k - 1) * 9
        beam(d, (sender[0] + 40, sender[1] - 30 + o), (relay[0] - 40, relay[1] - 10 + o), DYE[name], on)
        beam(d, (relay[0] + 40, relay[1] - 20 + o), (recv1[0] - 40, recv1[1] - 10 + o), DYE[name], on)
    beam(d, (relay[0] + 30, relay[1] + 20), (recv2[0] - 40, recv2[1] - 20), DYE["Lime"], True)
    for (x, y), name in ((sender, "Sender"), (relay, "Relay"), (recv1, "Receiver A"), (recv2, "Receiver B")):
        img.alpha_composite(small(), (x - 75, y - 85))
        d.text((x - 40, y + 50), name, font=fb, fill=(235, 235, 235))
    for k, (name, on) in enumerate(lines):
        lever(d, 50, 150 + k * 70, on, f"{name} {'15' if on else '0'}", fs)
        d.line([(80, 155 + k * 70), (sender[0] - 50, sender[1] - 20 + k * 12)], fill=DYE[name] + (200,), width=2)
    lamp(d, 1010, 70, True, fs, "Lamp: Red")
    lamp(d, 1010, 150, False, fs, "Door: Light Blue")
    lamp(d, 1010, 330, True, fs, "Piston: Lime")
    d.line([(recv1[0] + 50, recv1[1] - 30), (985, 70)], fill=DYE["Red"] + (220,), width=2)
    d.line([(recv1[0] + 50, recv1[1] + 10), (985, 150)], fill=DYE["Light Blue"] + (160,), width=2)
    d.line([(recv2[0] + 50, recv2[1] - 10), (985, 330)], fill=DYE["Lime"] + (220,), width=2)
    notes = ["Solid bright beam = channel on (pulse runs along it on change); dashed dim = off.",
             "Each face of a crystal: one colour, In / Out / Off. Strength 0-15 is carried; strongest input wins.",
             "Relays pass every colour on, like DE relay crystals. Receiver B only takes Lime (its other faces are Off)."]
    for k, t in enumerate(notes):
        d.text((16, h - 70 + k * 20), t, font=fs, fill=(185, 185, 195))
    return img


def screen(w, h):
    """The crystal's screen at 2x, in the Brandon's Core look of the Field Crystal screen."""
    S = 2
    pw, ph = 312, 236
    img = Image.new("RGBA", (w, h), BG + (255,))
    panel = Image.new("RGBA", (pw * S, ph * S), (0, 0, 0, 0))
    d = ImageDraw.Draw(panel, "RGBA")
    f, fs, ft = font(14), font(12), font(15, True)
    d.rectangle((0, 0, pw * S - 1, ph * S - 1), fill=(66, 66, 66), outline=(20, 20, 20), width=3)
    d.rectangle((3, 3, pw * S - 4, ph * S - 4), outline=(110, 110, 110), width=1)
    d.text((pw * S / 2 - 105, 8), "Draconic Redstone Crystal", font=ft, fill=(220, 220, 220))
    d.rectangle((pw * S - 28, 8, pw * S - 10, 26), fill=(240, 220, 90))
    # face picker: a cube net, each face shows its colour and mode
    faces = {"Up": (1, 0, "Off", None), "N": (1, 1, "In", "Red"), "W": (0, 1, "In", "Lime"), "E": (2, 1, "Out", "Yellow"),
             "S": (3, 1, "Off", None), "Down": (1, 2, "In", "Light Blue")}
    ox, oy, cs = 14, 44, 46
    d.text((ox, oy - 18), "Faces (click one)", font=fs, fill=(200, 200, 200))
    for name, (cx, cy, mode, col) in faces.items():
        x0, y0 = ox + cx * (cs + 3), oy + cy * (cs + 3)
        fill = DYE[col] if col else (45, 45, 45)
        sel = name == "N"
        d.rectangle((x0, y0, x0 + cs, y0 + cs), fill=fill, outline=(255, 255, 255) if sel else (25, 25, 25), width=3 if sel else 2)
        tc = (0, 0, 0) if col in ("White", "Yellow", "Lime", "Light Blue") else (235, 235, 235)
        d.text((x0 + 5, y0 + 4), name, font=fs, fill=tc)
        d.text((x0 + 5, y0 + 26), mode, font=f, fill=tc)
    # selected face editor
    ex, ey = 14, 196
    d.rectangle((ex, ey, ex + 196, ey + 120), fill=(48, 48, 48), outline=(30, 30, 30))
    d.text((ex + 8, ey + 6), "North face", font=ft, fill=(240, 240, 240))
    for k, (label, value, vc) in enumerate((("Mode", "In  (reads the lever)", (120, 230, 120)), ("Colour", "Red", DYE["Red"]),
                                             ("Now", "15", (255, 210, 120)), ("Invert", "Off", (180, 180, 180)))):
        d.text((ex + 8, ey + 30 + k * 21), label, font=f, fill=(190, 190, 190))
        d.text((ex + 70, ey + 30 + k * 21), value, font=f, fill=vc)
    # channel table
    tx, ty = 232, 36
    d.text((tx, ty), "Channel", font=fs, fill=(200, 200, 200))
    d.text((tx + 150, ty), "In", font=fs, fill=(200, 200, 200))
    d.text((tx + 182, ty), "Out", font=fs, fill=(200, 200, 200))
    d.text((tx + 222, ty), "Strength", font=fs, fill=(200, 200, 200))
    d.rectangle((tx - 4, ty + 18, pw * S - 14, ty + 18 + 16 * 19 + 4), fill=(26, 26, 26), outline=(85, 85, 85))
    live = {"Red": 15, "Lime": 15, "Yellow": 7, "Light Blue": 0}
    ins = {"Red": 1, "Lime": 1, "Light Blue": 1}
    outs = {"Yellow": 1}
    for i, (name, col) in enumerate(DYES):
        y = ty + 22 + i * 19
        used = name in live
        d.rectangle((tx, y + 2, tx + 14, y + 16), fill=col, outline=(0, 0, 0))
        d.text((tx + 22, y), name, font=f, fill=(225, 225, 225) if used else (110, 110, 110))
        d.text((tx + 154, y), str(ins.get(name, "-")), font=f, fill=(200, 200, 200) if used else (90, 90, 90))
        d.text((tx + 188, y), str(outs.get(name, "-")), font=f, fill=(200, 200, 200) if used else (90, 90, 90))
        v = live.get(name, 0)
        d.rectangle((tx + 222, y + 4, tx + 222 + 15 * 8, y + 14), fill=(45, 45, 45))
        if v:
            d.rectangle((tx + 222, y + 4, tx + 222 + v * 8, y + 14), fill=col)
        d.text((tx + 350, y), str(v) if used else "", font=f, fill=(230, 230, 230))
    # status lines
    sy = ph * S - 74
    d.rectangle((14, sy, pw * S - 14, sy + 60), fill=(90, 90, 96), outline=(40, 40, 40))
    d.text((22, sy + 6), "Links 3 / 6    Range 32 blocks    16 colours (Draconic)    Rift: Chaotic only", font=f, fill=(225, 225, 225))
    d.text((22, sy + 28), "Linked: Relay (12 blocks), Receiver A (via relay), Receiver B (via relay)", font=f, fill=(200, 200, 210))

    img.alpha_composite(panel, ((w - pw * S) // 2, 40))
    dd = ImageDraw.Draw(img)
    dd.text((16, 10), "Screen (312 x 236, shown 2x): pick a face on the cube, set it; the table shows every colour live",
            font=font(17, True), fill=(255, 210, 120))
    return img


def main():
    W = 1100
    looks = [("A  Face jacks", "Half crystal on the base;\na coloured jack on each side face (lit = signal)", look_a, None),
             ("B  Channel ring", "Floating crystal;\n16 gems round the top, lit for each live colour", look_b, None),
             ("C  Banded prism", "Crystal on a pillar;\none coloured band per live channel", look_c, None)]
    top = Image.new("RGBA", (W, 450), BG + (255,))
    d = ImageDraw.Draw(top)
    d.text((16, 10), "Redstone Crystal (#80): pick a block look (Wyvern trim shown; crystal colour = redstone red)",
           font=font(19, True), fill=(255, 210, 120))
    for k, (name, note, mk, _) in enumerate(looks):
        x = 16 + k * 360
        top.alpha_composite(draw3d(mk(), (340, 300), pitch=-.42, zoom=1.3, glow=(0, 0.1, .45)), (x, 50))
        d.text((x, 355), name, font=font(18, True), fill=(235, 235, 235))
        d.multiline_text((x, 384), note, font=font(14), fill=(185, 185, 195), spacing=4)
    net = network(W, 470)
    scr = screen(W, 40 + 236 * 2 + 20)
    sheet = Image.new("RGBA", (W, top.height + net.height + scr.height), BG + (255,))
    sheet.alpha_composite(top, (0, 0))
    sheet.alpha_composite(net, (0, top.height))
    sheet.alpha_composite(scr, (0, top.height + net.height))
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    sheet.convert("RGB").save(OUT)
    print("wrote", OUT)


if __name__ == "__main__":
    main()
