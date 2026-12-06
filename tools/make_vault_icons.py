"""Vault button icons at 24x24 (2x the 12 GUI px they are drawn at: 1:1 at GUI scale 2), drawn smooth.

Each icon is a light grey shape with a vertical shade and a dark outline, so the screen's per-button tint colours it.
Drawn at 10x, then scaled down. usage: python tools/make_vault_icons.py [out dir]
"""
import math
import os
import sys

from PIL import Image, ImageDraw, ImageFilter

N, K = 24, 10            # output size, supersampling
H = N * K
OUT = sys.argv[1] if len(sys.argv) > 1 else 'src/main/resources/assets/draconicascension/textures/gui/rift_vault'


def P(*pts):
    return [(x * K, y * K) for x, y in pts]


def canvas():
    return Image.new('L', (H, H), 0)


def finish(mask):
    """Light shaded fill + dark rounded outline, scaled down."""
    outline = mask.filter(ImageFilter.GaussianBlur(9)).point(lambda v: 255 if v > 12 else 0)
    outline = outline.filter(ImageFilter.GaussianBlur(2))
    shade = Image.new('RGBA', (H, H))
    px = shade.load()
    for y in range(H):
        g = int(255 - 55 * y / H)
        for x in range(H):
            px[x, y] = (g, g, int(g * 1.0), 255)
    img = Image.new('RGBA', (H, H), (0, 0, 0, 0))
    img.paste(Image.new('RGBA', (H, H), (18, 18, 22, 255)), (0, 0), outline)
    img.paste(shade, (0, 0), mask.filter(ImageFilter.GaussianBlur(1.5)))
    return img.resize((N, N), Image.LANCZOS)


def arrow(d, cx, tip, tail, up, head=6.5, shaft=2.2, head_len=6):
    s = -1 if up else 1
    base = tip - s * head_len
    d.polygon(P((cx, tip), (cx + head, base), (cx - head, base)), fill=255)
    a, b = sorted((base, tail))
    d.rectangle(P((cx - shaft, a), (cx + shaft, b)), fill=255)


def tray(d, top, bottom, open_up=True):
    """A U-shaped tray (open at the top), or its flip."""
    d.rectangle(P((2.5, top), (21.5, bottom)), fill=255)
    if open_up:
        d.rectangle(P((5, top - 1), (19, bottom - 2.6)), fill=0)
    else:
        d.rectangle(P((5, top + 2.6), (19, bottom + 1)), fill=0)


def settings():
    m = canvas()
    d = ImageDraw.Draw(m)
    c, r_out, r_in, hole = 12 * K, 10.2 * K, 6.9 * K, 3.0 * K
    for i in range(8):
        a = i * math.pi / 4
        w = 0.38
        pts = [(c + r_out * math.cos(a + t), c + r_out * math.sin(a + t)) for t in (-w * 0.8, w * 0.8)]
        pts += [(c + (r_in - K) * math.cos(a + t), c + (r_in - K) * math.sin(a + t)) for t in (w * 1.3, -w * 1.3)]
        d.polygon(pts, fill=255)
    d.ellipse([c - r_in, c - r_in, c + r_in, c + r_in], fill=255)
    d.ellipse([c - hole, c - hole, c + hole, c + hole], fill=0)
    return m


def sort():
    m = canvas()
    d = ImageDraw.Draw(m)
    arrow(d, 7, 2.5, 21, True, head=4.8, shaft=1.7, head_len=5.5)
    arrow(d, 17, 21.5, 3, False, head=4.8, shaft=1.7, head_len=5.5)
    return m


def fill():
    m = canvas()
    d = ImageDraw.Draw(m)
    arrow(d, 12, 2, 13, True)
    tray(d, 15.5, 21.5)
    return m


def deposit():
    m = canvas()
    d = ImageDraw.Draw(m)
    arrow(d, 12, 14, 2, False)
    tray(d, 15.5, 21.5)
    return m


def restock():
    m = canvas()
    d = ImageDraw.Draw(m)
    tray(d, 2.5, 8.5, open_up=False)
    arrow(d, 12, 10.5, 22, True)
    return m


def pin():
    m = canvas()
    d = ImageDraw.Draw(m)
    d.rounded_rectangle(P((7, 1.8), (17, 8.5)), radius=2.2 * K, fill=255)
    d.polygon(P((8.2, 8), (15.8, 8), (17.5, 12.5), (6.5, 12.5)), fill=255)
    d.rounded_rectangle(P((3.5, 12), (20.5, 15)), radius=1.2 * K, fill=255)
    d.polygon(P((10.8, 15), (13.2, 15), (12.4, 21.8), (11.6, 21.8)), fill=255)
    return m


def search():
    m = canvas()
    d = ImageDraw.Draw(m)
    c, r = 9.5 * K, 7 * K
    d.ellipse([c - r, c - r, c + r, c + r], fill=255)
    r2 = 4.3 * K
    d.ellipse([c - r2, c - r2, c + r2, c + r2], fill=0)
    d.line(P((14.5, 14.5), (20.5, 20.5)), fill=255, width=int(3.6 * K))
    return m


if __name__ == '__main__':
    for name, f in (('settings', settings), ('sort', sort), ('fill', fill), ('deposit', deposit), ('restock', restock), ('pin', pin),
                    ('search', search)):
        finish(f()).save(os.path.join(OUT, 'icon_' + name + '.png'))
        print('icon_' + name)
