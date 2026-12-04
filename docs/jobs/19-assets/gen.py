"""Job 19 Rift Vault: builds every texture in textures/ and the mockup rift-vault.html.

Run from anywhere:  python docs/jobs/19-assets/gen.py   (needs Pillow + numpy)

Box UV follows net.minecraft.client.model.geom.ModelPart.Cube (26.1.2), read from the patched sources:
  DOWN  (minY)  u+d     .. u+d+w     v     .. v+d
  UP    (maxY)  u+d+w   .. u+d+2w    v     .. v+d     (stored upside down: maxZ on the top row)
  WEST  (-x)    u       .. u+d       v+d   .. v+d+h
  NORTH (-z)    u+d     .. u+d+w     v+d   .. v+d+h
  EAST  (+x)    u+d+w   .. u+2d+w    v+d   .. v+d+h
  SOUTH (+z)    u+2d+w  .. u+2d+2w   v+d   .. v+d+h
ChestRenderer draws y-up with no flip, so side faces come out rotated 180 degrees against the file. Every face is
painted here as it is SEEN (top row = top, left = viewer's left) and turned into file order by put_face().
"""
import base64, io, json, math, os
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
TEX = os.path.join(HERE, 'textures')

# ---------------------------------------------------------------- palette
def hx(s, a=255):
    s = s.lstrip('#'); return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), a)

CLEAR = (0, 0, 0, 0)
K = hx('161616')          # DE frame black
VOID = hx('0B0812')       # rift interior
SOCK = hx('07060B')       # inlay socket

TIERS = {
    #            trim T     lite      dark      panel     panel hi  panel lo  rivet
    'drake':    ('E8661C', 'FFB070', '6A2608', '2E2A36', '45404F', '211E27', '15131A'),
    'wyvern':   ('9248F2', 'D2ADFF', '30105E', '2E2A36', '45404F', '211E27', '15131A'),
    'draconic': ('FFC23A', 'FFF2B0', '7A4A00', '2E2A36', '45404F', '211E27', '15131A'),
    'chaotic':  ('E0182E', 'FF7A86', '3A0008', '1A1517', '2A2125', '100C0E', '060405'),
}
def pal(tier):
    t = TIERS[tier]
    return dict(T=hx(t[0]), TL=hx(t[1]), TD=hx(t[2]), P=hx(t[3]), PH=hx(t[4]), PL=hx(t[5]), R=hx(t[6]))

# ---------------------------------------------------------------- box UV
def box_regions(u, v, w, h, d):
    return {
        'down':  (u + d,         v,     w, d),
        'up':    (u + d + w,     v,     w, d),
        'west':  (u,             v + d, d, h),
        'north': (u + d,         v + d, w, h),
        'east':  (u + d + w,     v + d, d, h),
        'south': (u + 2 * d + w, v + d, w, h),
    }

def put_face(img, region, view):
    """view: HxWx4 uint8 as seen from outside. Sides: rot180. UP: flip vertical. DOWN: as is (seen with the lid open)."""
    face, (x, y, w, h) = region
    a = np.asarray(view, dtype=np.uint8)
    if face in ('west', 'north', 'east', 'south'):
        a = a[::-1, ::-1]
    elif face == 'up':
        a = a[::-1, :]
    assert a.shape[:2] == (h, w), (face, a.shape, (h, w))
    img[y:y + h, x:x + w] = a

def canvas(w, h, c=CLEAR):
    a = np.zeros((h, w, 4), np.uint8); a[:, :] = c; return a

# ---------------------------------------------------------------- face painters (view orientation)
def panel(a, x0, y0, x1, y1, p, rivets=True):
    """Bevelled dark panel, inclusive-exclusive box."""
    a[y0:y1, x0:x1] = p['P']
    a[y0, x0:x1] = p['PH']; a[y0:y1, x0] = p['PH']
    a[y1 - 1, x0:x1] = p['PL']; a[y0:y1, x1 - 1] = p['PL']
    if rivets and x1 - x0 >= 6 and y1 - y0 >= 5:
        for (rx, ry) in ((x0 + 1, y0 + 1), (x1 - 2, y0 + 1), (x0 + 1, y1 - 2), (x1 - 2, y1 - 2)):
            a[ry, rx] = p['R']

def base_side(p, front):
    a = canvas(14, 10, K)
    a[1, 1:13] = p['T']                      # trim line under the lid
    a[1, 1] = a[1, 12] = p['TD']
    panel(a, 1, 2, 13, 9, p)
    a[8, 1:13] = p['TD']                     # lower tier line
    a[8, 3:11] = p['T']
    if front:
        a[2:5, 5:9] = p['PL']                # shadow plate behind the latch (latch hangs at y 5..9)
    return a

def base_top_floor(p):
    a = canvas(14, 14, K)
    a[1:13, 1:13] = VOID
    a[1, 1:13] = a[12, 1:13] = p['TD']; a[1:13, 1] = a[1:13, 12] = p['TD']
    return a

def base_bottom(p):
    a = canvas(14, 14, K); panel(a, 1, 1, 13, 13, p, rivets=False); return a

INLAY_COLS = ((2, 3), (6, 7), (10, 11))      # lid front columns of the three inlays (world x 3..5, 7..9, 11..13)

def lid_side(p, front):
    a = canvas(14, 5, K)
    a[0, 1:13] = p['T']; a[0, 2:12] = p['TL']  # top trim, lit
    if front:
        a[1:5, 1:13] = K
        a[1:4, 1:13] = SOCK                    # recessed code strip, rows 1..3 (world y 10..13)
        for c0, c1 in INLAY_COLS:
            a[2:4, c0:c1 + 1] = hx('241F2E')   # under the inlay cube
        a[1:4, 1] = a[1:4, 12] = p['TD']
        a[4, 1:13] = p['TD']; a[4, 5:9] = K    # lid lip, gap above the latch
    else:
        panel(a, 1, 1, 13, 4, p, rivets=False)
        a[4, 1:13] = p['TD']
    return a

def lid_top(p, tier):
    a = canvas(14, 14, K)
    a[1:13, 1:13] = p['T']; a[1, 1:13] = p['TL']; a[1:13, 1] = p['TL']; a[12, 1:13] = p['TD']; a[1:13, 12] = p['TD']
    panel(a, 2, 2, 12, 12, p)
    # rift emblem: a hollow diamond, lit edges, void centre
    cx, cy = 6.5, 6.5
    for y in range(3, 11):
        for x in range(3, 11):
            r = abs(x - cx) + abs(y - cy)
            if 2.0 <= r <= 3.0:
                a[y, x] = p['TL'] if (x < cx and y < cy) else p['T']
            elif r < 2.0:
                a[y, x] = VOID
    a[6:8, 6:8] = p['TD']
    if tier == 'chaotic':                       # cracks of red light through the panel
        for (x, y) in ((3, 9), (4, 10), (10, 3), (9, 4), (10, 10)):
            a[y, x] = p['TD']
    return a

def lid_inside(p):
    a = canvas(14, 14, p['TD'])
    a[1:13, 1:13] = VOID                       # the swirl quad covers x 2..14, z 1..13 (lid local)
    return a

def latch_faces(p):
    s = canvas(4, 4, p['T'])
    s[0, :] = p['TL']; s[:, 0] = p['TL']; s[3, :] = p['TD']; s[:, 3] = p['TD']
    s[1:3, 1:3] = SOCK                          # empty socket = Public
    side = canvas(1, 4, p['TD']); side[0, 0] = p['T']
    tb = canvas(4, 1, p['TD'])
    back = canvas(4, 4, p['TD'])
    return dict(south=s, north=back, west=side, east=side, up=tb, down=tb)

def gem_faces(hi, mid, lo):
    s = np.array([[hi, mid], [mid, lo]], np.uint8)
    side = np.array([[mid], [lo]], np.uint8)
    tb = np.array([[mid, mid]], np.uint8)
    return dict(south=s, north=s, west=side, east=side, up=tb, down=tb)

def inlay_faces():
    w = (255, 255, 255, 255); m = (236, 236, 236, 255); l = (206, 206, 206, 255); e = (186, 186, 186, 255)
    s = np.array([[w, m], [m, l]], np.uint8)
    side = np.array([[l], [e]], np.uint8)
    tb = np.array([[l, l]], np.uint8)
    return dict(south=s, north=s, west=side, east=side, up=tb, down=tb)

GEMS = {'team': (hx('C8FFE4'), hx('2FE39A'), hx('0B7A50')), 'owner': (hx('D2F0FF'), hx('3CA8FF'), hx('1A46AA'))}

# texOffs of every part (the doc's table is generated from this too)
PARTS = {
    'bottom':    dict(tex=(0, 19), box=(1, 0, 1, 14, 10, 14), pivot=(0, 0, 0)),
    'lid':       dict(tex=(0, 0),  box=(1, 0, 0, 14, 5, 14),  pivot=(0, 9, 1)),
    'latch':     dict(tex=(0, 0),  box=(6, -4, 14, 4, 4, 1),  pivot=(0, 9, 1)),
    'gem_team':  dict(tex=(0, 43), box=(7, -3, 14.5, 2, 2, 1), pivot=(0, 9, 1)),
    'gem_owner': dict(tex=(8, 43), box=(7, -3, 14.5, 2, 2, 1), pivot=(0, 9, 1)),
    'inlay_0':   dict(tex=(16, 43), box=(3, 1, 13.5, 2, 2, 1), pivot=(0, 9, 1)),
    'inlay_1':   dict(tex=(16, 43), box=(7, 1, 13.5, 2, 2, 1), pivot=(0, 9, 1)),
    'inlay_2':   dict(tex=(16, 43), box=(11, 1, 13.5, 2, 2, 1), pivot=(0, 9, 1)),
}

def paint_box(img, part, faces):
    u, v = PARTS[part]['tex']; _, _, _, w, h, d = PARTS[part]['box']
    for face, reg in box_regions(u, v, int(w), int(h), int(d)).items():
        put_face(img, (face, reg), faces[face])

def body(tier):
    p = pal(tier)
    img = canvas(64, 64)
    paint_box(img, 'bottom', dict(
        south=base_side(p, True), north=base_side(p, False), west=base_side(p, False), east=base_side(p, False),
        up=base_top_floor(p), down=base_bottom(p)))
    paint_box(img, 'lid', dict(
        south=lid_side(p, True), north=lid_side(p, False), west=lid_side(p, False), east=lid_side(p, False),
        up=lid_top(p, tier), down=lid_inside(p)))
    paint_box(img, 'latch', latch_faces(p))
    paint_box(img, 'gem_team', gem_faces(*GEMS['team']))
    paint_box(img, 'gem_owner', gem_faces(*GEMS['owner']))
    paint_box(img, 'inlay_0', inlay_faces())
    return Image.fromarray(img, 'RGBA')

def uv_debug():
    """Each face a flat colour, its seen-top-left pixel white: put this on the model in game to check orientation."""
    img = canvas(64, 64)
    cols = dict(down=hx('404040'), up=hx('F0F0F0'), west=hx('3060FF'), north=hx('30C040'), east=hx('FF4040'), south=hx('FFD020'))
    for part in ('bottom', 'lid', 'latch', 'gem_team', 'gem_owner', 'inlay_0'):
        _, _, _, w, h, d = PARTS[part]['box']
        faces = {}
        for f, (_, _, fw, fh) in box_regions(0, 0, int(w), int(h), int(d)).items():
            a = canvas(fw, fh, cols[f])
            if f == 'up':
                a[:, :] = hx('B0B0B0')
            a[0, 0] = (255, 255, 255, 255) if f != 'up' else (255, 0, 255, 255)
            faces[f] = a
        paint_box(img, part, faces)
    return Image.fromarray(img, 'RGBA')

# ---------------------------------------------------------------- swirl (16 frames of 16x16, greyscale)
def swirl(n=16, frames=16):
    out = np.zeros((n * frames, n, 4), np.uint8)
    ys, xs = np.mgrid[0:n, 0:n]
    x = (xs + 0.5 - n / 2) / (n / 2); y = (ys + 0.5 - n / 2) / (n / 2)
    r = np.sqrt(x * x + y * y) + 1e-6; th = np.arctan2(y, x)
    arms = 3
    for f in range(frames):
        t = 2 * math.pi * f / frames
        s = 0.5 + 0.5 * np.sin(arms * th + 5.5 * np.log(r) * 1.0 + t * 1.0)  # log spiral arms drifting inward
        s2 = 0.5 + 0.5 * np.sin(2 * th - 9 * r - 2 * t)                      # finer counter-swirl, loops in 16 frames
        ring = np.exp(-((r - 0.42) / 0.16) ** 2)                               # bright throat ring
        eye = np.clip((r - 0.12) / 0.16, 0, 1)                                 # dark eye in the middle
        edge = np.clip((1.02 - r) / 0.30, 0, 1)                                # fades out to the lid rim
        v = (0.55 * s ** 2 + 0.25 * s2 + 0.55 * ring) * eye * edge
        v = np.clip(v, 0, 1)
        g = np.round(np.clip(v, 0, 1) * 15) / 15 * 255                        # 16 grey steps, pixel-art banding
        out[f * n:(f + 1) * n, :, 0:3] = g[..., None].astype(np.uint8)
        out[f * n:(f + 1) * n, :, 3] = 255
    return Image.fromarray(out, 'RGBA')

# ---------------------------------------------------------------- items (16x16)
OUT = hx('140F1C')

def outline(a):
    filled = a[:, :, 3] > 0
    o = a.copy()
    for y in range(16):
        for x in range(16):
            if filled[y, x]:
                continue
            if any(0 <= y + dy < 16 and 0 <= x + dx < 16 and filled[y + dy, x + dx] for dy, dx in ((0, 1), (1, 0), (0, -1), (-1, 0))):
                o[y, x] = OUT
    return o

def key_layers():
    """layer0 = metal key, layer1 = white crystal in the bow, tinted by the dye component."""
    L = hx('C9C6D6'); M = hx('8A86A0'); D = hx('4E4A62')
    a = canvas(16, 16); m = canvas(16, 16)
    # shaft: two pixels wide, from the bow (lower left) to the tip (upper right)
    for k in range(7):
        c, r = 12 - k, 2 + k
        a[r, c] = L; a[r, c + 1] = M
    a[1, 13] = L
    # teeth on the lower-right side near the tip
    for (x, y) in ((14, 3), (14, 4), (13, 5), (12, 6), (13, 6)):
        a[y, x] = D if (x, y) != (14, 3) else M
    a[5, 12] = M
    # bow: a ring centred (4.5, 11.5)
    for y in range(7, 16):
        for x in range(0, 10):
            d = math.hypot(x - 4.5, y - 11.0)
            if 2.3 <= d <= 3.7:
                a[y, x] = L if (x + 0.0 < 4.5 and y < 11) else (M if d < 3.2 else D)
    # crystal in the bow (mask, white, a little bevel)
    for y in range(9, 14):
        for x in range(2, 8):
            d = math.hypot(x - 4.5, y - 11.0)
            if d < 2.2:
                a[y, x] = CLEAR
                m[y, x] = (255, 255, 255, 255) if (x < 4.5 and y < 11) else ((225, 225, 225, 255) if d < 1.6 else (185, 185, 185, 255))
    a[10, 4] = CLEAR; m[10, 3] = (255, 255, 255, 255)
    base = outline(np.where(m[:, :, 3:4] > 0, m, a))
    base[m[:, :, 3] > 0] = CLEAR                 # layer0 keeps the hole, layer1 fills it
    return Image.fromarray(base, 'RGBA'), Image.fromarray(m, 'RGBA')

def kit(tier):
    p = pal(tier)
    a = canvas(16, 16)
    # mini vault (rows 9..14, cols 2..13)
    a[9:15, 2:14] = p['P']; a[9, 2:14] = p['T']; a[10, 2:14] = p['TL']; a[10, 2:14] = p['T']
    a[9, 3:13] = p['TL']
    a[12, 2:14] = p['PL']; a[14, 2:14] = K
    a[11, 4] = a[11, 7] = a[11, 10] = (255, 255, 255, 255)   # three inlays
    a[11, 5] = a[11, 8] = a[11, 11] = (190, 190, 190, 255)
    a[12:14, 7:9] = p['T']; a[13, 7:9] = p['TD']            # latch
    # tier chevron arrow (rows 1..8)
    for k, r in enumerate(range(1, 6)):
        for c in range(7 - k, 9 + k):
            a[r, c] = p['T']
        a[r, 7 - k] = p['TL']; a[r, 8 + k] = p['TD']
    a[1, 7] = p['TL']; a[1, 8] = p['T']
    a[6:9, 6:10] = p['T']; a[6:9, 6] = p['TL']; a[6:9, 9] = p['TD']
    a[3:6, 7:9] = p['TL'] if tier != 'chaotic' else hx('FFC0C8')
    return Image.fromarray(outline(a), 'RGBA')

def particle(tier):
    p = pal(tier)
    a = canvas(16, 16, K)
    a[1:15, 1:15] = p['T']; a[1, 1:15] = p['TL']; a[14, 1:15] = p['TD']
    panel(a, 2, 2, 14, 14, p)
    a[7:9, 7:9] = p['T']
    return Image.fromarray(a, 'RGBA')

# ---------------------------------------------------------------- write
def save(img, rel, mcmeta=None):
    path = os.path.join(TEX, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)
    if mcmeta:
        with open(path + '.mcmeta', 'w', newline='\n') as f:
            json.dump(mcmeta, f, indent=2); f.write('\n')
    return path

def b64(img):
    buf = io.BytesIO(); img.save(buf, 'PNG'); return 'data:image/png;base64,' + base64.b64encode(buf.getvalue()).decode()

def main():
    imgs = {}
    for t in TIERS:
        imgs['body_' + t] = save_ret(body(t), f'block/rift_vault/{t}.png')
        imgs['particle_' + t] = save_ret(particle(t), f'block/rift_vault/{t}_particle.png')
        if t != 'drake':
            imgs['kit_' + t] = save_ret(kit(t), f'item/{t}_rift_vault_kit.png')
    imgs['uvdebug'] = save_ret(uv_debug(), 'block/rift_vault/uv_debug.png')
    imgs['swirl'] = save_ret(swirl(), 'misc/rift_vault_swirl.png', {'animation': {'frametime': 2, 'interpolate': True}})
    k0, k1 = key_layers()
    imgs['key0'] = save_ret(k0, 'item/rift_colour_key.png')
    imgs['key1'] = save_ret(k1, 'item/rift_colour_key_crystal.png')

    tpl = open(os.path.join(HERE, 'vault-template.html'), encoding='utf-8').read()
    data = {k: b64(v) for k, v in imgs.items()}
    html = tpl.replace('/*__TEXTURES__*/{}', json.dumps(data)).replace('/*__PARTS__*/{}', json.dumps(PARTS))
    with open(os.path.join(HERE, 'rift-vault.html'), 'w', encoding='utf-8', newline='\n') as f:
        f.write(html)
    print('ok', len(imgs), 'textures')

def save_ret(img, rel, mcmeta=None):
    save(img, rel, mcmeta); return img

if __name__ == '__main__':
    main()
