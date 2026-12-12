#!/usr/bin/env python3
"""Writes the empty (all-air) structures the GameTests stand in (job 22).

Vanilla only ships minecraft:empty (1x1x1), so each test picks one of these by size, for example
draconicascension:gametest/air_5x4x5. Standard library only (gzip + struct). The output is stable (gzip mtime 0),
so running it again changes nothing. The files go to src/gametest/resources, never into the release jar.

Run from the repo root:  python3 tools/make_gametest_structures.py
"""
import gzip
import os
import struct

DATA_VERSION = 4790  # Minecraft 26.1.2 (world_version in the game's version.json)
SIZES = [(5, 4, 5), (9, 5, 9), (20, 4, 5), (32, 4, 32), (5, 24, 5), (32, 6, 32), (40, 12, 30)]  # x, y, z (32x32 always holds one whole chunk column)
OUT = os.path.join('src', 'gametest', 'resources', 'data', 'draconicascension', 'structure', 'gametest')

TAG_END, TAG_INT, TAG_STRING, TAG_LIST, TAG_COMPOUND = 0, 3, 8, 9, 10


def name(s):
    b = s.encode('utf-8')
    return struct.pack('>H', len(b)) + b


def int_tag(key, v):
    return bytes([TAG_INT]) + name(key) + struct.pack('>i', v)


def string_tag(key, v):
    return bytes([TAG_STRING]) + name(key) + name(v)


def int_list(key, values):
    return bytes([TAG_LIST]) + name(key) + bytes([TAG_INT]) + struct.pack('>i', len(values)) + b''.join(
        struct.pack('>i', v) for v in values)


def compound_list(key, payloads):
    if not payloads:
        return bytes([TAG_LIST]) + name(key) + bytes([TAG_END]) + struct.pack('>i', 0)
    return bytes([TAG_LIST]) + name(key) + bytes([TAG_COMPOUND]) + struct.pack('>i', len(payloads)) + b''.join(
        p + bytes([TAG_END]) for p in payloads)


def structure(sx, sy, sz):
    blocks = [int_list('pos', [x, y, z]) + int_tag('state', 0)
              for y in range(sy) for z in range(sz) for x in range(sx)]
    body = (int_list('size', [sx, sy, sz])
            + compound_list('entities', [])
            + compound_list('blocks', blocks)
            + compound_list('palette', [string_tag('Name', 'minecraft:air')])
            + int_tag('DataVersion', DATA_VERSION))
    return bytes([TAG_COMPOUND]) + name('') + body + bytes([TAG_END])


def main():
    os.makedirs(OUT, exist_ok=True)
    for sx, sy, sz in SIZES:
        path = os.path.join(OUT, f'air_{sx}x{sy}x{sz}.nbt')
        with open(path, 'wb') as f:
            f.write(gzip.compress(structure(sx, sy, sz), mtime=0))
        print(path, os.path.getsize(path), 'bytes')


if __name__ == '__main__':
    main()
