"""Decorative blocks that connect (issue #71): the joined looks of the Rift lamp, Rift rune stone, polished stone,
Crystal Glass (#371) and crystal lantern, in every tier.

Usage: python -I tools/make_deco_connect.py [--scale N]
--scale N (N > 1; #78): only the join textures, cut by the same rule from the HD textures make_deco_blocks.py --scale N
drew (the HD pack source: src/hdpack for 32x, src/hdpack64 for 64x); the rune frame is drawn at that size.
Plain Python (no Pillow): reads the textures tools/make_deco_blocks.py wrote and writes, under
src/main/resources/assets/draconicascension:
  textures/block/deco/join/*.png        edge and middle pieces cut from each block's own texture (+ .mcmeta)
  models/block/deco/join/<block>/...    one model per face quarter pair and piece
  blockstates/<block>.json              multipart (lamp, rune stone, polished stone), variants (lantern)
  models/block/deco/<lantern>_stack_*   the lantern pillar pieces
  textures/block/deco/join/rune_veins_<tier>_<k>.png  the joined rune stone's seamless vein tiles (#220, + .mcmeta)
and docs/mockups/connecting-deco/*.png: the option pictures of docs/plans/connecting-deco.md,
and docs/mockups/connecting-deco/rune-field-<size>x.png (#220): a 4 x 4 rune wall per tier, at 16x and in each HD run.
and docs/mockups/connecting-deco/inner-corners-<size>x.png (#221): inside corners per tier, at 16x and in each HD run.
and docs/mockups/connecting-deco/crystal-glass-<size>x.png (#371): Crystal Glass groups per tier, at 16x and in each HD run.
  textures/block/deco/{,clear_,tinted_}crystal_glass_<tier>.png and join/..._{u,v,m,i}.png  Crystal Glass, drawn here (#371)
  models/block/deco/join/<block>/..._i  the inside-corner quarter models (#221; not in the blockstate)
make_deco_blocks.py runs this at its end, so its plain blockstates never win over the joined ones.

The rule (option A, nine-slice faces; DecoJoin.java is the same rule in Java and DecoJoinFilesTest checks every
blockstate against it): each face is cut in four quarters. A quarter looks at the two sides of the face it touches.
Neither joined: corner piece (the old texture; the rune stone's frame corner when another side of that face is
joined, else the old look). Joined along the texture's u: the "u" piece (the texture stretched along u). Along v:
"v". Both: "m" (middle). So a group of any size gets corners at its corners, edges along its edges, a seamless middle.

Inside corners (#221): a quarter joined on both its sides but not across the diagonal (the concave corner of an L) draws
the "i" piece instead: per pixel, the u or the v edge piece, whichever edge is nearer, so the two edge trims meet in a
mitred inside corner. The diagonal is not in the blockstate: the client model deco/client/InnerCornerModel looks it up
and draws the "_i" quarter models written here (loaded as standalone models). Rune stone: only the frame has an "i"
piece, laid over the middle so the vein variant stays.
"""
import json
import math
import os
import random
import struct
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, ".."))
A = os.path.join(ROOT, "src", "main", "resources", "assets", "draconicascension")
TEXDIR = os.path.join(A, "textures", "block", "deco")
MOCKUPS = os.path.join(ROOT, "docs", "mockups", "connecting-deco")
MOD = "draconicascension"
TIERS = ["drake", "wyvern", "draconic", "chaotic"]
# the tier colours of tools/make_deco_mockups.py
TIER_RGB = {"drake": (0x48, 0xB8, 0xFF), "wyvern": (0xA5, 0x64, 0xFF), "draconic": (0xFF, 0x9D, 0x3E), "chaotic": (0xE9, 0x38, 0x51)}
EDGE = (18, 16, 26)
WHITE = (255, 255, 255)

written = []


# ---------------------------------------------------------------- PNG in and out (plain Python + zlib)
def read_png(path):
    """(w, h, rows): rows[y][x] = (r, g, b, a). 8-bit RGBA, RGB, grey or palette, not interlaced."""
    data = open(path, "rb").read()
    assert data[:8] == b"\x89PNG\r\n\x1a\n", path
    i, idat, plte, trns = 8, b"", None, None
    while i < len(data):
        n, = struct.unpack(">I", data[i:i + 4])
        kind, body = data[i + 4:i + 8], data[i + 8:i + 8 + n]
        i += 12 + n
        if kind == b"IHDR":
            w, h, depth, ctype, _, _, inter = struct.unpack(">IIBBBBB", body)
            assert depth == 8 and inter == 0, path
        elif kind == b"PLTE":
            plte = body
        elif kind == b"tRNS":
            trns = body
        elif kind == b"IDAT":
            idat += body
    raw = zlib.decompress(idat)
    ch = {6: 4, 2: 3, 3: 1, 0: 1, 4: 2}[ctype]
    stride, rows, prev, p = w * ch, [], bytearray(w * ch), 0
    for _ in range(h):
        f = raw[p]
        line = bytearray(raw[p + 1:p + 1 + stride])
        p += 1 + stride
        for x in range(stride):
            a = line[x - ch] if x >= ch else 0
            b = prev[x]
            c = prev[x - ch] if x >= ch else 0
            if f == 1:
                line[x] = (line[x] + a) & 255
            elif f == 2:
                line[x] = (line[x] + b) & 255
            elif f == 3:
                line[x] = (line[x] + (a + b) // 2) & 255
            elif f == 4:
                pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                line[x] = (line[x] + (a if pa <= pb and pa <= pc else b if pb <= pc else c)) & 255
        prev = line
        row = []
        for x in range(w):
            q = line[x * ch:(x + 1) * ch]
            if ctype == 6:
                row.append(tuple(q))
            elif ctype == 2:
                row.append(tuple(q) + (255,))
            elif ctype == 3:
                j = q[0]
                row.append(tuple(plte[3 * j:3 * j + 3]) + ((trns[j] if trns and j < len(trns) else 255),))
            elif ctype == 0:
                row.append((q[0],) * 3 + (255,))
            else:
                row.append((q[0],) * 3 + (q[1],))
        rows.append(row)
    return w, h, rows


def write_png(path, rows):
    h, w = len(rows), len(rows[0])
    raw = bytearray()
    for row in rows:
        raw.append(0)
        for px in row:
            raw.extend(px)

    def chunk(kind, body):
        return struct.pack(">I", len(body)) + kind + body + struct.pack(">I", zlib.crc32(kind + body) & 0xFFFFFFFF)

    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
                + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b""))
    written.append(path)


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")
    written.append(path)


def frames_of(rows):
    """A w x wn strip (w = 16 at 16x) as n frames."""
    w = len(rows[0])
    return [rows[i:i + w] for i in range(0, len(rows), w)]


def strip(frames):
    return [row for f in frames for row in f]


# ---------------------------------------------------------------- pieces cut from a texture
def stretch(t, piece):
    """Smooth textures (lamp): the middle column / row / pixel of each half drawn out to the edge."""
    n = len(t)  # 16 at 16x, 32 at 32x: the same rule on the real pixels
    c = lambda i: n // 2 - 1 if i < n // 2 else n // 2  # noqa: E731
    if piece == "u":
        return [[t[y][c(x)] for x in range(n)] for y in range(n)]
    if piece == "v":
        return [[t[c(y)][x] for x in range(n)] for y in range(n)]
    return [[t[c(y)][c(x)] for x in range(n)] for y in range(n)]


def band(t, piece):
    """Noisy textures (stone): the middle half (8 columns / rows at 16x) repeated, so the noise stays noise."""
    n = len(t)
    b = lambda i: n // 4 + i % (n // 2)  # noqa: E731
    if piece == "u":
        return [[t[y][b(x)] for x in range(n)] for y in range(n)]
    if piece == "v":
        return [[t[b(y)][x] for x in range(n)] for y in range(n)]
    return [[t[b(y)][b(x)] for x in range(n)] for y in range(n)]


def inner(t, cut):
    """#221: the inside-corner piece. Each quadrant's outer corner is the concave corner of the group: a pixel takes the
    u piece (trim along the v edges) when it is at least as near a v edge (top / bottom) as a u edge, else the v piece.
    So the two edge trims meet in a mitred corner, and further in the middle stays as the edge pieces have it."""
    n = len(t)
    u, v = cut(t, "u"), cut(t, "v")
    return [[v[y][x] if min(x, n - 1 - x) > min(y, n - 1 - y) else u[y][x] for x in range(n)] for y in range(n)]


def mix(a, b, k):
    return tuple(round(a[i] + (b[i] - a[i]) * k) for i in range(3))


def shade(c, k):
    return tuple(max(0, min(255, round(v * k))) for v in c)


def rune_frame(t):
    """The rune stone's carved frame (its corner piece): a dark line, a line in the tier colour, bright corner studs."""
    a = TIER_RGB[t]
    rows = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
    for i in range(16):
        for x, y in ((i, 0), (i, 15), (0, i), (15, i)):
            rows[y][x] = EDGE + (255,)
    for i in range(1, 15):
        for x, y in ((i, 1), (i, 14), (1, i), (14, i)):
            rows[y][x] = shade(a, 0.55) + (255,)
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        rows[y][x] = mix(a, WHITE, 0.35) + (255,)
    return rows


def tex_ref(name):
    return f"{MOD}:block/deco/{name}"


def save_tex(name, rows):
    write_png(os.path.join(TEXDIR, name + ".png"), rows)
    return tex_ref(name)


def pieces_of(src, cut):
    """Writes join/<src>_{u,v,m,i}.png cut from deco/<src>.png (every frame of an animated one). Returns
    {"old": ref, "corner": ref, "u": ref, "v": ref, "m": ref, "i": ref} ("i": the inside corner, #221)."""
    _, _, rows = read_png(os.path.join(TEXDIR, src + ".png"))
    meta = os.path.join(TEXDIR, src + ".png.mcmeta")
    out = {"old": tex_ref(src), "corner": tex_ref(src)}
    for p in ("u", "v", "m", "i"):
        name = f"join/{src}_{p}"
        write_png(os.path.join(TEXDIR, name + ".png"), strip([inner(f, cut) if p == "i" else cut(f, p) for f in frames_of(rows)]))
        if os.path.exists(meta):
            with open(meta, encoding="utf-8") as f:
                text = f.read()
            with open(os.path.join(TEXDIR, name + ".png.mcmeta"), "w", encoding="utf-8", newline="\n") as f:
                f.write(text)
            written.append(os.path.join(TEXDIR, name + ".png.mcmeta"))
        out[p] = tex_ref(name)
    return out


# ---------------------------------------------------------------- the face quarters
OPP = {"down": "up", "up": "down", "north": "south", "south": "north", "west": "east", "east": "west"}
# face normal axis -> (u sides (-, +), v sides (-, +)): vanilla's default UV, u/v in texture space
#   up/down: u = x, v = z; north/south: u = x, v = y; west/east: u = z, v = y
AXES = {"y": (("west", "east"), ("north", "south"), ("down", "up")),
        "z": (("west", "east"), ("down", "up"), ("north", "south")),
        "x": (("north", "south"), ("down", "up"), ("west", "east"))}
COORD = {"west": (0, 0), "east": (0, 16), "down": (1, 0), "up": (1, 16), "north": (2, 0), "south": (2, 16)}


def pairs():
    """The twelve quarter pairs: (axis, du, dv). A pair is the same quarter on the two faces of that axis."""
    for axis, (us, vs, _faces) in AXES.items():
        for du in us:
            for dv in vs:
                yield axis, du, dv


def quarter_box(face, du, dv):
    """The flat box of one face quarter: half the face towards du and towards dv, on the face's own plane."""
    lo, hi = [0, 0, 0], [16, 16, 16]
    for d in (du, dv):
        k, edge = COORD[d]
        lo[k], hi[k] = (0, 8) if edge == 0 else (8, 16)
    k, edge = COORD[face]
    lo[k] = hi[k] = edge
    return lo, hi


def uv_of(f, frm, to):
    x1, y1, z1 = frm
    x2, y2, z2 = to
    return list({"up": (x1, z1, x2, z2), "down": (x1, 16 - z2, x2, 16 - z1), "north": (16 - x2, 16 - y2, 16 - x1, 16 - y1),
                 "south": (x1, 16 - y2, x2, 16 - y1), "west": (z1, 16 - y2, z2, 16 - y1), "east": (16 - z2, 16 - y2, 16 - z1, 16 - y1)}[f])


def pair_model(path, axis, du, dv, layers, particle):
    """One model: the (du, dv) quarter of both faces of `axis`, one element per face and layer.
    layers: [(texture ref, light emission)]; a layer with no texture is left out."""
    faces = AXES[axis][2]
    textures = {"particle": particle}
    elements = []
    for n, (ref, emit) in enumerate(layers):
        if ref is None:
            continue
        textures[f"l{n}"] = ref
        for face in faces:
            frm, to = quarter_box(face, du, dv)
            e = {"from": frm, "to": to, "faces": {face: {"uv": uv_of(face, frm, to), "texture": f"#l{n}", "cullface": face}}}
            if emit:
                e["light_emission"] = emit
            elements.append(e)
    write_json(os.path.join(A, "models", "block", "deco", "join", path + ".json"),
               {"parent": "minecraft:block/block", "textures": textures, "elements": elements})
    return f"{MOD}:block/deco/join/{path}"


def quarter_conditions(du, dv, lone_differs):
    """piece -> multipart condition of one quarter (see the module doc)."""
    f, t = "false", "true"
    out = {"u": {du: t, dv: f}, "v": {du: f, dv: t}, "m": {du: t, dv: t}}
    if lone_differs:
        out["old"] = {du: f, dv: f, OPP[du]: f, OPP[dv]: f}
        out["corner"] = {"AND": [{du: f, dv: f}, {"OR": [{OPP[du]: t}, {OPP[dv]: t}]}]}
    else:
        out["corner"] = {du: f, dv: f}
    return out


def inner_models(block_id, look, layers, particle):
    """#221: the inside-corner quarter models of one look, <block>/<look><axis>_<du>_<dv>_i: not in the blockstate (the
    multipart can't see the diagonal); deco/client/InnerCornerModel loads them by these names."""
    for axis, du, dv in pairs():
        pair_model(f"{block_id}/{look}{axis}_{du}_{dv}_i", axis, du, dv, layers, particle)


def joined_parts(block_id, look, layers_by_piece, particle, extra=None, lone_differs=False):
    """Multipart parts for one look: every pair and piece. layers_by_piece: piece -> [(ref, emit)]."""
    parts = []
    for axis, du, dv in pairs():
        for piece, cond in quarter_conditions(du, dv, lone_differs).items():
            layers = layers_by_piece[piece]
            if all(ref is None for ref, _ in layers):
                continue
            m = pair_model(f"{block_id}/{look}{axis}_{du}_{dv}_{piece}", axis, du, dv, layers, particle)
            when = cond if extra is None else {"AND": [extra, cond]}
            parts.append({"when": when, "apply": {"model": m}})
    return parts


LIT = {"OR": [{"mode": "always_on"}, {"mode": "with_signal", "lit": "true"}, {"mode": "without_signal", "lit": "false"}]}
UNLIT = {"OR": [{"mode": "with_signal", "lit": "false"}, {"mode": "without_signal", "lit": "true"}]}


def ids(t):
    return {"lamp": f"{t}_rift_lamp", "inv_lamp": f"{t}_inverted_rift_lamp", "rune": f"{t}_rift_rune_stone",
            "polished": f"polished_{t}_stone", "lantern": f"{t}_crystal_lantern",
            "glass": f"{t}_crystal_glass", "tinted_glass": f"{t}_tinted_crystal_glass",
            "clear_glass": f"{t}_clear_crystal_glass"}  # #378


def lamp(t):
    i = ids(t)
    base, glow, off = (pieces_of(f"lamp_{k}_{t}", stretch) for k in ("base", "glow", "off"))
    on_layers = {p: [(base[p], 0), (glow[p], 15)] for p in base}
    off_layers = {p: [(off[p], 0)] for p in off}
    inner_models(i["lamp"], "on/", on_layers.pop("i"), base["old"])
    inner_models(i["lamp"], "off/", off_layers.pop("i"), off["old"])
    parts = (joined_parts(i["lamp"], "on/", on_layers, base["old"], LIT)
             + joined_parts(i["lamp"], "off/", off_layers, off["old"], UNLIT))
    write_json(os.path.join(A, "blockstates", i["lamp"] + ".json"), {"multipart": parts})
    # #552: the hidden old inverted lamp (#129) becomes the plain lamp on chunk load (LoadMigrations), so it gets one look
    # (lit, as it was with no signal), the same as make_deco_blocks.retired_state, not the joined multipart
    write_json(os.path.join(A, "blockstates", i["inv_lamp"] + ".json"),
               {"variants": {"": {"model": f"{MOD}:block/deco/{i['lamp']}_on"}}})


def rune(t):
    """#220: a lone face keeps the old veins; a joined face draws the tile veins (one of TILE_VARIANTS, picked per
    block by the game's position random: every part lists the variants in the same order with the same weights, and
    the game seeds every part of a multipart block with the same number, so all quarters of a block pick the same one)."""
    i = ids(t)["rune"]
    stone, veins = tex_ref(f"rune_stone_{t}"), tex_ref(f"rune_veins_{t}")
    corner = rune_frame(t)
    frame = {"corner": save_tex(f"join/rune_frame_{t}", corner), "m": None}
    for p in ("u", "v"):
        frame[p] = save_tex(f"join/rune_frame_{t}_{p}", stretch(corner, p))
    inner_models(i, "", [(save_tex(f"join/rune_frame_{t}_i", inner(corner, stretch)), 0)], stone)  # laid over the middle
    tiles = [save_anim(f"join/rune_veins_{t}_{k}", f) for k, f in enumerate(tile_veins_16(t))]
    parts = []
    for axis, du, dv in pairs():
        for piece, cond in quarter_conditions(du, dv, True).items():
            if piece == "old":
                m = pair_model(f"{i}/{axis}_{du}_{dv}_old", axis, du, dv, [(stone, 0), (veins, 15)], stone)
                parts.append({"when": cond, "apply": {"model": m}})
                continue
            apply = [{"model": pair_model(f"{i}/{axis}_{du}_{dv}_{piece}_{k}", axis, du, dv,
                                          [(stone, 0), (tile, 15), (frame[piece], 0)], stone)}
                     for k, tile in enumerate(tiles)]
            parts.append({"when": cond, "apply": apply})
    write_json(os.path.join(A, "blockstates", i + ".json"), {"multipart": parts})


# ---------------------------------------------------------------- #220: rune veins that run on across joined blocks
# The joined pieces draw a seamless tile instead of the old veins: one vein crosses from the west edge to the east
# edge, one from the top to the bottom, each leaving a side at the very point where it enters the opposite side (the
# two start points of this tier's old vein). The variants share those exit points and differ inside (other bends, a
# short side twig). The glow pulse runs along each vein one pixel per frame with a cycle of 16, so it runs on from
# block to block too.
TILE_VARIANTS = 4
TILE_FRAMES, TILE_FRAMETIME = 16, 2  # the old veins' animation (make_deco_blocks.py)
TILE_LOW, TILE_HIGH = 2, 13  # the bends stay off the outer two pixels: only the exits touch an edge


def tile_exits(t):
    """(row of the west / east exit, column of the top / bottom exit): the start points of the old vein (the same
    random as make_deco_mockups.rune C and deco_hd.vein_path)."""
    r = random.Random("vein" + t)
    y0 = y = r.randrange(4, 12)
    for _ in range(16):
        y = max(1, min(14, y + r.choice((-1, 0, 0, 1))))
    return y0, r.randrange(5, 10)


def bridge(r, start):
    """16 cells: two at `start`, a random walk inside TILE_LOW..TILE_HIGH, back to `start` for the last two."""
    out, p = [start, start], start
    for i in range(2, 14):
        opts = [p + d for d in (-1, 0, 1) if TILE_LOW <= p + d <= TILE_HIGH and abs(p + d - start) <= 14 - i]
        p = r.choice(opts)
        out.append(p)
    return out + [start, start]


def tile_lines(t, k):
    """Variant k's veins as polylines of (u, v, pulse index) through 16x pixel centres; the first and last point of
    the two crossing veins lie just past the edge (the HD drawing runs them out to it)."""
    y0, x0 = tile_exits(t)
    r = random.Random(f"tile{t}{k}")
    across = [(x + 0.5, y + 0.5, x) for x, y in enumerate(bridge(r, y0))]
    down = [(x + 0.5, y + 0.5, y + 8) for y, x in enumerate(bridge(r, x0))]  # + 8: its pulse half a cycle later
    lines = [[(-0.01, y0 + 0.5, -0.51)] + across + [(16.01, y0 + 0.5, 15.51)],
             [(x0 + 0.5, -0.01, 7.49)] + down + [(x0 + 0.5, 16.01, 23.51)]]
    base = across if k % 2 == 0 else down
    u, v, idx = base[4 + r.randrange(8)]
    twig = [(u, v, idx)]
    du, dv = (r.choice((-1, 1)), r.choice((-1, 1)))
    for n in range(3 + k % 3):
        if k % 2 == 0:
            u, v = u + r.choice((0, du)), v + dv
        else:
            u, v = u + du, v + r.choice((0, dv))
        if not (TILE_LOW + 0.5 <= u <= TILE_HIGH + 0.5 and TILE_LOW + 0.5 <= v <= TILE_HIGH + 0.5):
            break
        twig.append((u, v, idx + n + 1))
    if len(twig) > 1:
        lines.append(twig)
    return lines


def vein_px(t, k, f):
    """Glow colour of pulse index k in frame f: make_deco_mockups.rune C's pulse, one pixel per frame, cycle 16."""
    lit = mix(TIER_RGB[t], WHITE, 0.3)
    d = (k - f) % TILE_FRAMES
    b = 0.5 + 0.5 * math.exp(-(min(d, TILE_FRAMES - d) ** 2) / 6)
    return shade(lit, b) + (255,)


def tile_veins_16(t):
    """The 16x tile veins: [variant] -> frames (rows). One pixel per point; the edge stubs draw nothing."""
    out = []
    for k in range(TILE_VARIANTS):
        cells = [p for line in tile_lines(t, k) for p in line if 0 < p[0] < 16 and 0 < p[1] < 16]
        frames = []
        for f in range(TILE_FRAMES):
            rows = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
            for u, v, idx in cells:
                rows[int(v)][int(u)] = vein_px(t, idx, f)
            frames.append(rows)
        out.append(frames)
    return out


def tile_veins_hd(t, scale):
    """The tile veins at `scale`, drawn like the old HD veins (deco_hd.draw_veins) along the same lines."""
    import deco_hd
    import hdkit as H
    lit = H.mix(TIER_RGB[t], WHITE, 0.3)
    return [[[c.px[y * c.W:(y + 1) * c.W] for y in range(c.H)]
             for c in deco_hd.draw_veins(lit, scale, tile_lines(t, k), TILE_FRAMES, TILE_FRAMES)]
            for k in range(TILE_VARIANTS)]


def save_anim(name, frames):
    """An animation strip and its .mcmeta (the format make_deco_blocks.save_png writes)."""
    path = os.path.join(TEXDIR, name + ".png")
    write_png(path, strip(frames))
    write_json(path + ".mcmeta", {"animation": {"frametime": TILE_FRAMETIME}})
    return tex_ref(name)


def polished(t):
    i = ids(t)["polished"]
    tex = pieces_of(f"polished_{t}", band)
    inner_models(i, "", [(tex.pop("i"), 0)], tex["old"])
    parts = joined_parts(i, "", {p: [(tex[p], 0)] for p in tex}, tex["old"])
    write_json(os.path.join(A, "blockstates", i + ".json"), {"multipart": parts})


# ---------------------------------------------------------------- #371: Crystal Glass
# Glass in a crystal frame, drawn here (not cut from another texture) at any size: the corner piece (the lone block,
# also the item) has the frame on all four sides, "u" only along the top and bottom (the quarter is joined left or
# right), "v" only along the left and right, "m" none, "i" the mitred inside corner (inner()). The frame is FRAME_W
# pixels wide: a dark outer line and a bright tier line with a glint every 8 pixels; where two framed sides meet, a
# bright crystal stud. The glass inside has two faint diagonal streaks on lines x + y = const, so they run on from
# block to block. Plain glass is a light tier tint, mostly clear; tinted glass is dark smoke. Both are translucent:
# the game puts them in the translucent layer by their alpha, like vanilla Tinted Glass.
# #378: Clear Crystal Glass, the same frame round plain clear glass: a faint whitish tier tint at half the plain
# glass's alpha, every pixel the same (no streaks).
FRAME_W = 2
GLASS_LOOKS = {"": {"glass": 0.6, "alpha": 80, "streak": 0.88, "streak_alpha": 130},
               "clear_": {"glass": 0.85, "alpha": 40, "streak": None, "streak_alpha": None},  # #378
               "tinted_": {"glass": None, "alpha": 205, "streak": 0.3, "streak_alpha": 220}}
GLASS_IDS = {"": "glass", "clear_": "clear_glass", "tinted_": "tinted_glass"}  # look -> ids() key
SMOKE = (22, 18, 30)


def glass_rows(t, look, edges, n=16):
    """One glass piece, n x n (16 at 16x). edges: the framed sides, a subset of "ltrb" (left, top, right, bottom)."""
    s = n // 16
    a, g = TIER_RGB[t], GLASS_LOOKS[look]
    inside = (mix(a, WHITE, g["glass"]) if g["glass"] is not None else mix(SMOKE, a, 0.12)) + (g["alpha"],)
    if g["streak"] is None:  # #378: clear glass, no streaks
        streak = inside
    else:
        streak = (mix(a, WHITE, g["streak"]) if g["glass"] is not None else mix(SMOKE, a, g["streak"])) + (g["streak_alpha"],)
    dark, line, glint, stud = shade(a, 0.42), mix(a, WHITE, 0.22), mix(a, WHITE, 0.6), mix(a, WHITE, 0.75)
    rows = []
    for y in range(n):
        row = []
        for x in range(n):
            d = {"l": x, "t": y, "r": n - 1 - x, "b": n - 1 - y}
            near = sorted((d[e], e) for e in edges)
            if near and near[0][0] < FRAME_W * s:
                dist, e = near[0]
                if dist < s:
                    px = dark + (255,)
                elif len(near) > 1 and near[1][0] < FRAME_W * s and near[1][0] >= s and {e, near[1][1]} not in ({"l", "r"}, {"t", "b"}):
                    px = stud + (255,)  # the inner corner pixel of two framed sides: a crystal stud
                else:
                    along = (x if e in "tb" else y) // s
                    px = (glint if along % 8 == 3 else line) + (255,)
            else:
                k = ((x + y) / s + 1) % 16  # logical x + y + 1, the same line in every block
                px = streak if 3 <= k < 4 or 6.5 <= k < 7 else inside
            row.append(px)
        rows.append(row)
    return rows


GLASS_EDGES = {"corner": "ltrb", "u": "tb", "v": "lr", "m": ""}


def glass(t, scale=1):
    """#371: the textures of every glass look (plain, clear #378, tinted) at `scale`; at 16x also the joined blockstate, its quarter models and the
    inside-corner models (deco/client/InnerCornerModel), the same rule as polished stone."""
    n = 16 * scale
    for look in GLASS_LOOKS:
        src = f"{look}crystal_glass_{t}"
        pieces = {p: glass_rows(t, look, e, n) for p, e in GLASS_EDGES.items()}
        tex = {"old": save_tex(src, pieces["corner"])}
        tex["corner"] = tex["old"]
        for p in ("u", "v", "m"):
            tex[p] = save_tex(f"join/{src}_{p}", pieces[p])
        tex["i"] = save_tex(f"join/{src}_i", inner(pieces["corner"], lambda _t, p: pieces[p]))
        if scale > 1:
            continue
        i = ids(t)[GLASS_IDS[look]]
        inner_models(i, "", [(tex.pop("i"), 0)], tex["old"])
        parts = joined_parts(i, "", {p: [(tex[p], 0)] for p in tex}, tex["old"])
        write_json(os.path.join(A, "blockstates", i + ".json"), {"multipart": parts})


def glass_preview(scale):
    """#371 preview, crystal-glass-<16 * scale>x.png: per tier (one row each, drake to chaotic) plain, clear (#378)
    and tinted glass, each as a lone block, a 3 x 3 wall and an L with its inside corner, over a sky and grass backdrop."""
    n = 16 * scale
    disp = max(1, 4 // scale)
    shapes = [{(0, 0)}, {(c, r) for c in range(3) for r in range(3)}, {(0, 0), (0, 1), (0, 2), (1, 2), (2, 2)}]

    def picture(t, look, cells):
        cols, rws = max(c for c, _ in cells) + 1, max(r for _, r in cells) + 1
        W, H = cols * n * disp, rws * n * disp
        img = [[((120, 170, 230, 255) if Y < H * 2 // 3 else (90, 150, 70, 255)) for _ in range(W)] for Y in range(H)]
        pieces = {p: glass_rows(t, look, e, n) for p, e in GLASS_EDGES.items()}
        pieces["i"] = inner(pieces["corner"], lambda _t, p: pieces[p])
        for (c, r) in cells:
            j = {"left": (c - 1, r) in cells, "right": (c + 1, r) in cells, "top": (c, r - 1) in cells, "bottom": (c, r + 1) in cells}
            for y in range(n):
                for x in range(n):
                    su, sv = ("left" if x < n // 2 else "right"), ("top" if y < n // 2 else "bottom")
                    p = {"m": "m", "u": "u", "v": "v", "corner": "corner", "old": "corner"}[piece_for(j[su], j[sv], True, False)]
                    if p == "m" and (c + (-1 if su == "left" else 1), r + (-1 if sv == "top" else 1)) not in cells:
                        p = "i"
                    src = pieces[p][y][x]
                    for dy in range(disp):
                        row = img[(r * n + y) * disp + dy]
                        for dx in range(disp):
                            X = (c * n + x) * disp + dx
                            row[X] = over(row[X], src)
        return img
    out = []
    for t in TIERS:
        out.append(side_by_side([picture(t, look, sh) for look in GLASS_LOOKS for sh in shapes]))
    write_png(os.path.join(MOCKUPS, f"crystal-glass-{n}x.png"), stack_rows(out))


# ---------------------------------------------------------------- lantern pillars
def box_el(frm, to, tex, emit=None):
    e = {"from": list(frm), "to": list(to), "faces": {}}
    for f in ("down", "up", "north", "south", "west", "east"):
        e["faces"][f] = {"uv": [round(v, 3) for v in uv_of(f, frm, to)], "texture": tex}
    if emit:
        e["light_emission"] = emit
    return e


def lantern_elements(down, up, emit):
    """A standing lantern that joins the lantern below (down) and / or above (up): a foot or half a collar at the
    bottom, the glass, a cap and crystal or half a collar at the top. Neither: the old lantern."""
    els = [box_el((5, 0, 5), (11, 1, 11), "#metal") if down else box_el((5, 0, 5), (11, 2, 11), "#metal")]
    g0, g1 = (1 if down else 2), (15 if up else 10)
    els.append(box_el((6, g0, 6), (10, g1, 10), "#glass", emit))
    if up:
        els.append(box_el((5, 15, 5), (11, 16, 11), "#metal"))
    else:
        els.append(box_el((5, 10, 5), (11, 12, 11), "#metal"))
        els.append(box_el((7, 12, 7), (9, 14, 9), "#gem", emit))
    return els


STACK = {"bottom": (False, True), "middle": (True, True), "top": (True, False)}  # piece -> (joined down, joined up)
MODES = (("always_on", None), ("with_signal", "false"), ("with_signal", "true"), ("without_signal", "false"), ("without_signal", "true"))


def lantern(t):
    i = ids(t)["lantern"]
    textures = {"metal": tex_ref("graphite_dark"), "glass": tex_ref(f"lantern_glass_{t}"), "gem": tex_ref(f"crystal_{t}"),
                "particle": tex_ref("graphite_dark")}
    models = {}
    for piece, (down, up) in STACK.items():
        for lit in (True, False):
            name = f"{i}_stack_{piece}" + ("" if lit else "_off")
            write_json(os.path.join(A, "models", "block", "deco", name + ".json"),
                       {"parent": "minecraft:block/block", "textures": textures, "elements": lantern_elements(down, up, 15 if lit else None)})
            models[(piece, lit)] = f"{MOD}:block/deco/{name}"
    ref = lambda name: {"model": f"{MOD}:block/deco/{name}"}  # noqa: E731  the old lantern models (make_deco_blocks.py)
    variants = {}
    for mode, powered in MODES:
        key = "mode=" + mode + ("" if powered is None else ",powered=" + powered)
        lit = mode == "always_on" or (powered == "true") == (mode == "with_signal")
        # hanging: the old keys (they match every up / down: hanging lanterns never join)
        variants["hanging=true," + key] = ref(i + "_hanging" + ("" if lit else "_off"))
        for down in (False, True):
            for up in (False, True):
                piece = {(False, False): None, (False, True): "bottom", (True, True): "middle", (True, False): "top"}[(down, up)]
                variants[f"hanging=false,{key},down={str(down).lower()},up={str(up).lower()}"] = (
                    ref(i + ("" if lit else "_off")) if piece is None else {"model": models[(piece, lit)]})
    path = os.path.join(A, "blockstates", i + ".json")
    write_json(path, {"variants": variants})


# ---------------------------------------------------------------- option pictures (docs/mockups/connecting-deco)
def tex_rows(ref):
    """First frame of a texture ref."""
    _, _, rows = read_png(os.path.join(A, "textures", ref.split(":", 1)[1] + ".png"))
    return rows[:16]


def over(dst, src):
    a = src[3] / 255
    return tuple(round(dst[i] * (1 - a) + src[i] * a) for i in range(3)) + (255,)


def piece_for(ju, jv, other_joined, lone_differs):
    if ju and jv:
        return "m"
    if ju:
        return "u"
    if jv:
        return "v"
    return "corner" if (other_joined or not lone_differs) else "old"


def front(cells, layers_by_piece, lone_differs=False, scale=4):
    """A front view (north faces) of a wall of blocks: cells = set of (col, row), row 0 at the top."""
    cols = max(c for c, _ in cells) + 1
    rows_n = max(r for _, r in cells) + 1
    cache = {}

    def layer(ref):
        if ref not in cache:
            cache[ref] = tex_rows(ref)
        return cache[ref]
    W, H = cols * 16 * scale, rows_n * 16 * scale
    img = [[(40, 38, 48, 255)] * W for _ in range(H)]
    for (c, r) in cells:
        # seen from the north, the block to the right on screen is the west one (u = 16 - x on a north face)
        j = {"left": (c - 1, r) in cells, "right": (c + 1, r) in cells, "top": (c, r - 1) in cells, "bottom": (c, r + 1) in cells}
        for y in range(16):
            for x in range(16):
                su, sv = ("left" if x < 8 else "right"), ("top" if y < 8 else "bottom")
                ou, ov = ("right" if su == "left" else "left"), ("bottom" if sv == "top" else "top")
                p = piece_for(j[su], j[sv], j[ou] or j[ov], lone_differs)
                if p == "m" and "i" in layers_by_piece and (c + (-1 if su == "left" else 1), r + (-1 if sv == "top" else 1)) not in cells:
                    p = "i"  # #221: the inside corner
                px = (0, 0, 0, 255)
                for ref, _ in layers_by_piece[p]:
                    if ref is not None:
                        px = over(px, layer(ref)[y][x])
                for dy in range(scale):
                    row = img[(r * 16 + y) * scale + dy]
                    for dx in range(scale):
                        row[(c * 16 + x) * scale + dx] = px
    return img


def side_by_side(images, gap=12, bg=(255, 255, 255, 255)):
    H = max(len(i) for i in images)
    W = sum(len(i[0]) for i in images) + gap * (len(images) - 1)
    out = [[bg] * W for _ in range(H)]
    x0 = 0
    for im in images:
        for y, row in enumerate(im):
            out[y][x0:x0 + len(row)] = row
        x0 += len(im[0]) + gap
    return out


def rect_cells(w, h):
    return {(c, r) for c in range(w) for r in range(h)}


GROUPS = [rect_cells(1, 1), rect_cells(2, 1), rect_cells(2, 2), rect_cells(3, 3), {(0, 0), (0, 1), (1, 1), (2, 1)}]


def mockups():
    t = "drake"
    lamp_on = {p: [(tex_ref(f"lamp_base_{t}") if p in ("old", "corner") else tex_ref(f"join/lamp_base_{t}_{p}"), 0),
                   (tex_ref(f"lamp_glow_{t}") if p in ("old", "corner") else tex_ref(f"join/lamp_glow_{t}_{p}"), 15)]
               for p in ("old", "corner", "u", "v", "m", "i")}
    rows = [side_by_side([front(g, lamp_on) for g in GROUPS])]
    for tt in ("wyvern", "draconic", "chaotic"):
        lo = {p: [(tex_ref(f"lamp_base_{tt}") if p in ("old", "corner") else tex_ref(f"join/lamp_base_{tt}_{p}"), 0),
                  (tex_ref(f"lamp_glow_{tt}") if p in ("old", "corner") else tex_ref(f"join/lamp_glow_{tt}_{p}"), 15)]
              for p in ("old", "corner", "u", "v", "m", "i")}
        rows.append(side_by_side([front(g, lo, scale=2) for g in GROUPS[1:4]]))
    write_png(os.path.join(MOCKUPS, "a-lamps.png"), stack_rows(rows))
    rune_l = {p: [(tex_ref(f"rune_stone_{t}"), 0), (tex_ref(f"rune_veins_{t}" if p == "old" else f"join/rune_veins_{t}_0"), 15),
                  (None if p in ("old", "m") else tex_ref(f"join/rune_frame_{t}" + ("" if p == "corner" else "_" + p)), 0)]
              for p in ("old", "corner", "u", "v", "m", "i")}
    write_png(os.path.join(MOCKUPS, "a-rune.png"), side_by_side([front(g, rune_l, lone_differs=True) for g in GROUPS]))
    pol = {p: [(tex_ref(f"polished_{t}") if p in ("old", "corner") else tex_ref(f"join/polished_{t}_{p}"), 0)]
           for p in ("old", "corner", "u", "v", "m", "i")}
    rune_field(1)
    inner_preview(1)
    write_png(os.path.join(MOCKUPS, "a-polished.png"), side_by_side([front(g, pol) for g in GROUPS]))
    write_png(os.path.join(MOCKUPS, "a-lantern.png"), lantern_picture(t))
    # option B: one 2 x 2 picture spread over the group by world position (cut on a 3 x 2 group)
    base = over_rows(tex_rows(tex_ref(f"lamp_base_{t}")), tex_rows(tex_ref(f"lamp_glow_{t}")))
    write_png(os.path.join(MOCKUPS, "b-lamps.png"), side_by_side([big_tile(base, 2, 2), big_tile(base, 3, 2)]))
    # option C: frame strips only: each block keeps its own ring and glow, the frame opens on joined sides
    write_png(os.path.join(MOCKUPS, "c-lamps.png"), side_by_side([strips_only(base, g) for g in GROUPS[1:4]]))


def rune_field(scale, size=4):
    """#220 preview, rune-field-<16 * scale>x.png: per tier (one row each, drake to chaotic) a size x size wall of
    joined rune stone (front view, frame 0), then its glow layer alone in frames 0 and 5. Each block shows the variant
    hash (col, row) picks, as the game's position random would (any pick: the exits match)."""
    n = 16 * scale
    disp = max(1, 4 // scale)

    def read(name):
        return read_png(os.path.join(TEXDIR, name + ".png"))[2]
    out = []
    for t in TIERS:
        stone = read(f"rune_stone_{t}")[:n]
        frame = {"corner": read(f"join/rune_frame_{t}"), "u": read(f"join/rune_frame_{t}_u"),
                 "v": read(f"join/rune_frame_{t}_v"), "m": None}
        tiles = [frames_of(read(f"join/rune_veins_{t}_{k}")) for k in range(TILE_VARIANTS)]
        pics = []
        for f, with_stone in ((0, True), (0, False), (5, False)):
            W = size * n * disp
            img = [[(0, 0, 0, 255)] * W for _ in range(W)]
            for r in range(size):
                for c in range(size):
                    k = (c * 7 + r * 13 + c * r * 5) % TILE_VARIANTS
                    j = {"left": c > 0, "right": c < size - 1, "top": r > 0, "bottom": r < size - 1}
                    for y in range(n):
                        for x in range(n):
                            su, sv = ("left" if x < n // 2 else "right"), ("top" if y < n // 2 else "bottom")
                            p = piece_for(j[su], j[sv], True, True)
                            px = stone[y][x] if with_stone else (24, 20, 34, 255)
                            px = over(px, tiles[k][f][y][x])
                            if with_stone and frame[p] is not None:
                                px = over(px, frame[p][y][x])
                            for dy in range(disp):
                                row = img[(r * n + y) * disp + dy]
                                for dx in range(disp):
                                    row[(c * n + x) * disp + dx] = px
            pics.append(img)
        out.append(side_by_side(pics))
    path = os.path.join(MOCKUPS, f"rune-field-{16 * scale}x.png")
    write_png(path, stack_rows(out))


# #221 preview: a ring with a hole and a step, so it has inside corners round the hole and one on the outside
INNER_SHAPE = {(0, 0), (1, 0), (2, 0), (0, 1), (2, 1), (0, 2), (1, 2), (2, 2), (3, 2)}


def inner_preview(scale):
    """#221 preview, inner-corners-<16 * scale>x.png: per tier (one row each, drake to chaotic) the same shape as the
    lit lamp without inside corners (before), then with them: lit lamp, unlit lamp, rune stone, polished stone."""
    n = 16 * scale
    disp = max(1, 4 // scale)
    cache = {}

    def first(name):
        if name not in cache:
            cache[name] = read_png(os.path.join(TEXDIR, name + ".png"))[2][:n]
        return cache[name]

    def picture(cells, layers, lone_differs=False):
        cols, rws = max(c for c, _ in cells) + 1, max(r for _, r in cells) + 1
        img = [[(40, 38, 48, 255)] * (cols * n * disp) for _ in range(rws * n * disp)]
        for (c, r) in cells:
            j = {"left": (c - 1, r) in cells, "right": (c + 1, r) in cells, "top": (c, r - 1) in cells, "bottom": (c, r + 1) in cells}
            for y in range(n):
                for x in range(n):
                    su, sv = ("left" if x < n // 2 else "right"), ("top" if y < n // 2 else "bottom")
                    ou, ov = ("right" if su == "left" else "left"), ("bottom" if sv == "top" else "top")
                    p = piece_for(j[su], j[sv], j[ou] or j[ov], lone_differs)
                    if p == "m" and "i" in layers and (c + (-1 if su == "left" else 1), r + (-1 if sv == "top" else 1)) not in cells:
                        p = "i"
                    px = (0, 0, 0, 255)
                    for name in layers[p]:
                        if name is not None:
                            px = over(px, first(name)[y][x])
                    for dy in range(disp):
                        row = img[(r * n + y) * disp + dy]
                        for dx in range(disp):
                            row[(c * n + x) * disp + dx] = px
        return img

    def joined(src):
        return {p: [src if p in ("old", "corner") else f"join/{src}_{p}"] for p in ("old", "corner", "u", "v", "m", "i")}
    out = []
    for t in TIERS:
        on = {p: joined(f"lamp_base_{t}")[p] + joined(f"lamp_glow_{t}")[p] for p in ("old", "corner", "u", "v", "m", "i")}
        before = {p: v for p, v in on.items() if p != "i"}
        rune_l = {p: [f"rune_stone_{t}", f"rune_veins_{t}" if p == "old" else f"join/rune_veins_{t}_0",
                      None if p in ("old", "m") else f"join/rune_frame_{t}" + ("" if p == "corner" else "_" + p)]
                  for p in ("old", "corner", "u", "v", "m", "i")}
        out.append(side_by_side([picture(INNER_SHAPE, before), picture(INNER_SHAPE, on), picture(INNER_SHAPE, joined(f"lamp_off_{t}")),
                                 picture(INNER_SHAPE, rune_l, True), picture(INNER_SHAPE, joined(f"polished_{t}"))]))
    write_png(os.path.join(MOCKUPS, f"inner-corners-{n}x.png"), stack_rows(out))


def stack_rows(rows, gap=12, bg=(255, 255, 255, 255)):
    W = max(len(r[0]) for r in rows)
    out = []
    for n, r in enumerate(rows):
        if n:
            out += [[bg] * W for _ in range(gap)]
        out += [row + [bg] * (W - len(row)) for row in r]
    return out


def over_rows(a, b):
    return [[over(a[y][x], b[y][x]) for x in range(16)] for y in range(16)]


def big_tile(t, w, h, scale=4):
    """Option B: the texture drawn at 2 x 2 blocks, each block showing its part (x, y mod 2)."""
    img = []
    for y in range(h * 16):
        row = []
        for x in range(w * 16):
            px = t[(y % 32) // 2][(x % 32) // 2]
            row += [px] * scale
        img += [row] * scale
    return img


def strips_only(t, cells, scale=4):
    cols = max(c for c, _ in cells) + 1
    rows_n = max(r for _, r in cells) + 1
    img = [[(40, 38, 48, 255)] * (cols * 16 * scale) for _ in range(rows_n * 16 * scale)]
    for (c, r) in cells:
        for y in range(16):
            for x in range(16):
                sx, sy = x, y
                if (x < 2 and (c - 1, r) in cells) or (x > 13 and (c + 1, r) in cells):
                    sx = 7 if x < 8 else 8
                if (y < 2 and (c, r - 1) in cells) or (y > 13 and (c, r + 1) in cells):
                    sy = 7 if y < 8 else 8
                px = t[sy][sx]
                for dy in range(scale):
                    row = img[(r * 16 + y) * scale + dy]
                    for dx in range(scale):
                        row[(c * 16 + x) * scale + dx] = px
    return img


def lantern_picture(t, scale=6):
    """Front view of a lone lantern and a pillar of three (north faces of the boxes, nearest drawn last)."""
    texs = {"#metal": tex_rows(tex_ref("graphite_dark")), "#glass": tex_rows(tex_ref(f"lantern_glass_{t}")),
            "#gem": tex_rows(tex_ref(f"crystal_{t}"))}
    stacks = [[(False, False)], [(False, True), (True, True), (True, False)]]
    pics = []
    for s in stacks:
        H = 16 * len(s)
        img = [[(40, 38, 48, 255)] * (16 * scale) for _ in range(H * scale)]
        for n, (down, up) in enumerate(s):
            oy = H - 16 * (n + 1)  # screen row of this block's top
            for e in sorted(lantern_elements(down, up, 15), key=lambda e: -e["from"][2]):
                u0, v0, u1, v1 = e["faces"]["north"]["uv"]
                tx = texs[e["faces"]["north"]["texture"]]
                for y in range(int(16 - e["to"][1]), int(16 - e["from"][1])):
                    for x in range(int(16 - e["to"][0]), int(16 - e["from"][0])):
                        tu = int(u0 + (x - (16 - e["to"][0])))
                        tv = int(v0 + (y - (16 - e["to"][1])))
                        px = tx[min(15, tv)][min(15, tu)]
                        for dy in range(scale):
                            for dx in range(scale):
                                img[(oy + y) * scale + dy][x * scale + dx] = px
        pics.append(img)
    return side_by_side(pics)


def rune_frame_hd(t, scale):
    """rune_frame at `scale` (#78): the same dark line, tier line and corner studs, with a lit edge and round studs.
    Cut out (alpha 0 / 255), like the 16x one."""
    import hdkit as H
    a = TIER_RGB[t]
    c = H.Canvas(16, 16, scale, (0, 0, 0, 0))
    c.frame(0, 0, 15, 15, EDGE + (255,))
    line = shade(a, 0.55)
    c.frame(1, 1, 14, 14, line + (255,))
    w = max(1, scale // 2)  # the outer half of the tier line a little lighter: a carved, lit edge
    c.frame(1, 1, 14, 14, mix(line, WHITE, 0.18) + (255,), width=w)
    stud = mix(a, WHITE, 0.35)
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        c.rect(x, y, x, y, shade(stud, 0.8) + (255,))
        X0, X1 = c.span(x, x)
        for Y in range(*c.span(y, y)):
            for X in range(X0, X1):
                u, v = c.centre(X, Y)
                d = ((u - x - 0.5) ** 2 + (v - y - 0.5) ** 2) ** 0.5
                if d < 0.45:
                    c.put(X, Y, mix(stud, WHITE, 0.5 * (1 - d / 0.45)) + (255,))
    return [c.px[y * c.W:(y + 1) * c.W] for y in range(c.H)]


def hd(scale):
    """#78: the join textures of the HD pack, cut from its own HD textures (nothing else: models stay 16x data)."""
    import hdkit as H
    global TEXDIR
    TEXDIR = H.tex_dir(scale, "block", "deco")
    for t in TIERS:
        for k in ("base", "glow", "off"):
            pieces_of(f"lamp_{k}_{t}", stretch)
        corner = rune_frame_hd(t, scale)
        save_tex(f"join/rune_frame_{t}", corner)
        for p in ("u", "v"):
            save_tex(f"join/rune_frame_{t}_{p}", stretch(corner, p))
        save_tex(f"join/rune_frame_{t}_i", inner(corner, stretch))
        for k, frames in enumerate(tile_veins_hd(t, scale)):
            save_anim(f"join/rune_veins_{t}_{k}", frames)
        pieces_of(f"polished_{t}", band)
        glass(t, scale)  # #371
    rune_field(scale)
    inner_preview(scale)
    glass_preview(scale)
    print("make_deco_connect --scale %d: wrote %d files" % (scale, len(written)))


def main(scale=1):
    if scale > 1:
        return hd(scale)
    for t in TIERS:
        lamp(t)
        rune(t)
        polished(t)
        glass(t)  # #371
        lantern(t)
    mockups()
    glass_preview(1)
    print("make_deco_connect: wrote %d files" % len(written))


if __name__ == "__main__":
    import sys
    sys.path.insert(0, HERE)
    import hdkit
    main(hdkit.scale_arg())
