"""Plain-Python PNG read and write (#78): no Pillow needed.

Shared by the texture scripts in tools/. Pixels are lists of RGBA tuples, row by row.

    w, h, px = read_png(path)            # px[y * w + x] == (r, g, b, a)
    write_png(path, w, h, px)            # px: list of (r, g, b[, a]) tuples, row by row

Reads 8- and 16-bit grey, grey+alpha, RGB, RGBA and palette images (1/2/4/8 bit, with tRNS), not interlaced
(Adam7 images are read too, slower). Writes 8-bit RGBA, filter 0, zlib level 9: the same bytes every run.
Same writer as tools/make_drake_meshes.py and tools/make_de_leftover_art.py (#180, #70).
"""
import os
import struct
import zlib

SIGNATURE = b"\x89PNG\r\n\x1a\n"


def _chunk(kind, data):
    return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)


def png_bytes(w, h, px):
    """8-bit RGBA PNG bytes. px: list (row by row) of (r, g, b[, a]) tuples, or a dict (x, y) -> colour."""
    raw = bytearray()
    get = px.get if isinstance(px, dict) else None
    for y in range(h):
        raw.append(0)
        for x in range(w):
            c = get((x, y)) if get else px[y * w + x]
            if c is None:
                raw.extend((0, 0, 0, 0))
            elif len(c) == 4:
                raw.extend(c)
            else:
                raw.extend((c[0], c[1], c[2], 255))
    return (SIGNATURE + _chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
            + _chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + _chunk(b"IEND", b""))


def write_png(path, w, h, px):
    d = os.path.dirname(path)
    if d:
        os.makedirs(d, exist_ok=True)
    with open(path, "wb") as f:
        f.write(png_bytes(w, h, px))


def size_of(path):
    """(width, height) from the IHDR chunk, without decoding."""
    with open(path, "rb") as f:
        head = f.read(24)
    if head[:8] != SIGNATURE:
        raise ValueError(path + ": not a PNG")
    return struct.unpack(">II", head[16:24])


def _unfilter(raw, h, stride, bpp):
    out = bytearray()
    prev = bytearray(stride)
    i = 0
    for _ in range(h):
        f = raw[i]
        line = bytearray(raw[i + 1:i + 1 + stride])
        i += 1 + stride
        if f == 1:
            for x in range(bpp, stride):
                line[x] = (line[x] + line[x - bpp]) & 255
        elif f == 2:
            for x in range(stride):
                line[x] = (line[x] + prev[x]) & 255
        elif f == 3:
            for x in range(stride):
                a = line[x - bpp] if x >= bpp else 0
                line[x] = (line[x] + ((a + prev[x]) >> 1)) & 255
        elif f == 4:
            for x in range(stride):
                a = line[x - bpp] if x >= bpp else 0
                b = prev[x]
                c = prev[x - bpp] if x >= bpp else 0
                pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                line[x] = (line[x] + (a if pa <= pb and pa <= pc else (b if pb <= pc else c))) & 255
        elif f != 0:
            raise ValueError("bad PNG filter %d" % f)
        out += line
        prev = line
    return out, i


def _samples(line, w, depth, channels):
    """Unpack one row into a list of sample values (0..255 for 8 bit, scaled for others)."""
    n = w * channels
    if depth == 8:
        return list(line[:n])
    if depth == 16:
        return [line[2 * k] for k in range(n)]  # keep the high byte
    vals = []
    per = 8 // depth
    mask = (1 << depth) - 1
    for k in range(n):
        byte = line[k // per]
        vals.append((byte >> (8 - depth * (k % per + 1))) & mask)
    return vals


def read_png(path):
    """(w, h, px) with px a list of RGBA tuples, row by row."""
    with open(path, "rb") as f:
        data = f.read()
    if data[:8] != SIGNATURE:
        raise ValueError(path + ": not a PNG")
    pos, idat, plte, trns = 8, bytearray(), None, None
    w = h = depth = ctype = interlace = 0
    while pos < len(data):
        n = struct.unpack(">I", data[pos:pos + 4])[0]
        kind = data[pos + 4:pos + 8]
        body = data[pos + 8:pos + 8 + n]
        if kind == b"IHDR":
            w, h, depth, ctype, _, _, interlace = struct.unpack(">IIBBBBB", body)
        elif kind == b"PLTE":
            plte = body
        elif kind == b"tRNS":
            trns = body
        elif kind == b"IDAT":
            idat += body
        elif kind == b"IEND":
            break
        pos += 12 + n
    channels = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[ctype]
    bits = depth * channels
    bpp = max(1, bits // 8)
    raw = zlib.decompress(bytes(idat))
    grey_max = (1 << depth) - 1 if depth < 8 else 255

    def convert(vals, count):
        row = []
        for x in range(count):
            if ctype == 6:
                row.append(tuple(vals[4 * x:4 * x + 4]))
            elif ctype == 2:
                c = tuple(vals[3 * x:3 * x + 3])
                a = 0 if trns and len(trns) == 6 and depth == 8 and c == struct.unpack(">HHH", trns) else 255
                row.append(c + (a,))
            elif ctype == 3:
                i = vals[x]
                a = trns[i] if trns and i < len(trns) else 255
                row.append((plte[3 * i], plte[3 * i + 1], plte[3 * i + 2], a))
            elif ctype == 0:
                g = vals[x] * 255 // grey_max
                a = 0 if trns and len(trns) == 2 and vals[x] == struct.unpack(">H", trns)[0] else 255
                row.append((g, g, g, a))
            else:  # 4: grey + alpha
                g = vals[2 * x]
                row.append((g, g, g, vals[2 * x + 1]))
        return row

    px = [None] * (w * h)
    if not interlace:
        stride = (w * bits + 7) // 8
        flat, _ = _unfilter(raw, h, stride, bpp)
        for y in range(h):
            line = flat[y * stride:(y + 1) * stride]
            px[y * w:(y + 1) * w] = convert(_samples(line, w, depth, channels), w)
        return w, h, px
    passes = ((0, 0, 8, 8), (4, 0, 8, 8), (0, 4, 4, 8), (2, 0, 4, 4), (0, 2, 2, 4), (1, 0, 2, 2), (0, 1, 1, 2))
    off = 0
    for x0, y0, dx, dy in passes:
        pw, ph = (w - x0 + dx - 1) // dx, (h - y0 + dy - 1) // dy
        if pw <= 0 or ph <= 0:
            continue
        stride = (pw * bits + 7) // 8
        flat, used = _unfilter(raw[off:], ph, stride, bpp)
        off += used
        for j in range(ph):
            row = convert(_samples(flat[j * stride:(j + 1) * stride], pw, depth, channels), pw)
            for i, c in enumerate(row):
                px[(y0 + j * dy) * w + x0 + i * dx] = c
    return w, h, px
