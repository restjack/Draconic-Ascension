"""Weave Relay and Weave I/O sunk looks (#668): blockstates and block models for the "sink" state.

Usage: python -I tools/make_weave_sunk.py   (after tools/make_weave_art.py, which writes the plain blockstates)

On a block with a low top (a bottom slab, a path, snow layers, a carpet) the crystal's state "sink" says how many
sixteenths its look moves down (WeaveSink). For every sink value 1..15 this writes one geometry model
(models/block/weave_sunk_<n>.json: the slab and emitter of the plain model, moved down n/16, with no cullfaces, since
the moved faces no longer lie on the block's sides) and, per crystal, a small model that takes that geometry with the
crystal's own textures. The blockstate maps sink=0 to the plain model as before. The Weave Tap is not changed.
Plain JSON; nothing is downloaded and no texture is drawn.
"""
import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "..", "src", "main", "resources", "assets", "draconicascension")
MODELS = os.path.join(ASSETS, "models", "block")
TIERS = ["drake", "wyvern", "draconic", "chaotic", "creative"]
MAX = 15  # WeaveSink.MAX
GEOMETRY_FROM = "wyvern_weave_io"  # every Relay and I/O has the same elements (the I/O's top texture is a variable)


def load(name):
    with open(os.path.join(MODELS, name + ".json"), encoding="utf-8") as f:
        return json.load(f)


def write(rel, data):
    path = os.path.join(ASSETS, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def textures(name):
    """The model's textures with its own parents' (DA's) folded in, the child's winning."""
    m = load(name)
    tex = {}
    parent = m.get("parent", "")
    if parent.startswith("draconicascension:block/"):
        tex.update(textures(parent.split("/", 1)[1]))
    tex.update(m.get("textures", {}))
    return tex


def auto_uv(face, f, t):
    """Vanilla's UV for a face with none given, from the element's (unmoved) corners."""
    x0, y0, z0 = f
    x1, y1, z1 = t
    return {"down": [x0, 16 - z1, x1, 16 - z0], "up": [x0, z0, x1, z1], "north": [16 - x1, 16 - y1, 16 - x0, 16 - y0],
            "south": [x0, 16 - y1, x1, 16 - y0], "west": [z0, 16 - y1, z1, 16 - y0], "east": [16 - z1, 16 - y1, 16 - z0, 16 - y0]}[face]


def sunk_elements(elements, n):
    out = []
    for e in elements:
        f, t = e["from"], e["to"]
        faces = {}
        for side, face in e["faces"].items():
            face = {k: v for k, v in face.items() if k != "cullface"}
            face.setdefault("uv", auto_uv(side, f, t))
            faces[side] = face
        out.append({"from": [f[0], f[1] - n, f[2]], "to": [t[0], t[1] - n, t[2]], "faces": faces})
    return out


def main():
    base = load(GEOMETRY_FROM)
    for n in range(1, MAX + 1):
        write(f"models/block/weave_sunk_{n}.json", {"parent": "minecraft:block/block", "elements": sunk_elements(base["elements"], n)})
    for tier in TIERS:
        for kind in ("relay", "io"):
            name = f"{tier}_weave_{kind}"
            tex = textures(name)
            variants = {"sink=0": {"model": f"draconicascension:block/{name}"}}
            for n in range(1, MAX + 1):
                write(f"models/block/sunk/{name}_{n}.json", {"parent": f"draconicascension:block/weave_sunk_{n}", "textures": tex})
                variants[f"sink={n}"] = {"model": f"draconicascension:block/sunk/{name}_{n}"}
            write(f"blockstates/{name}.json", {"variants": variants})


if __name__ == "__main__":
    main()
