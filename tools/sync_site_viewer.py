"""Copy the 3D block viewer's model and texture files from the mod into site/ (#495).

Usage: python -I tools/sync_site_viewer.py            copy every file the viewer needs, remove ones it no longer needs
       python -I tools/sync_site_viewer.py --check    only list what is stale, missing or extra (exit 1 if anything)
       python -I tools/sync_site_viewer.py --ported   after porting a renderer change to site/viewer.html by hand:
                                                      store the renderer sources' current hashes

site/viewer.html draws each block from the mod's own files under site/assets/draconicascension (models, textures,
item definitions, OBJ shapes). This tool starts from the models and items the viewer asks for (MODELS, ITEMS, EXTRA
below), follows every parent model and texture variable, and copies each file from
src/main/resources/assets/draconicascension. A texture shared by several blocks (the field slab textures are used by
the Field, Ward and Rift Crystals, the Compact Energy Core, the Rift Charger and the Rift Magnet) is one file, so a
change reaches every block that uses it; --check lists those blocks next to a changed texture so all of them get looked at.

Only Draconic Ascension's own art is copied. Parents and textures in other namespaces (minecraft:, Draconic
Evolution's) are never copied: the viewer has stand-ins for those.

The viewer's moving parts are ported by hand from the mod's renderers. RENDERERS lists them; the hashes in
tools/site_viewer_renderers.json are the sources as last ported, so --check also says which renderer changed since.
The first hashes are from #495, which re-ported CoreRenderer (DA's own core sphere and textures) and the tier lists
of every block; the other renderers' motion was not compared again then.
Standard library only.
"""
import hashlib
import json
import os
import shutil
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
NS = "draconicascension"
SRC = os.path.join(ROOT, "src/main/resources/assets", NS)
OUT = os.path.join(ROOT, "site/assets", NS)
HASHES = os.path.join(ROOT, "tools/site_viewer_renderers.json")

TIERS4 = ["drake", "wyvern", "draconic", "chaotic"]
TIERS5 = TIERS4 + ["creative"]

# Block models the viewer loads (Kit.model), without the "draconicascension:block/" start.
MODELS = (
    [t + "_rift_crystal" for t in TIERS5] + ["creative_rift_void_crystal", "rift_meter"]
    + [t + "_compact_energy_core" for t in TIERS5]
    + [t + "_field_crystal" for t in TIERS5]
    + [t + "_rift_charger" for t in TIERS5]
    + [t + "_ward_crystal" for t in TIERS5]
    + ["crystal_catalyst", "core_monitor"]
    + [t + "_rift_magnet" for t in TIERS4]
    + ["pedestal/" + t for t in TIERS4]
)
# Item definitions the viewer's Items page reads (items/<id>.json -> item model -> layer0).
ITEMS = ["rift_link_card", "rift_dimensional_upgrade"]
# Files the viewer loads by path (Kit.obj, Kit.tex), relative to the namespace folder.
EXTRA = [
    "models/block/crystal.obj", "models/block/crystal_half.obj", "models/block/compact_core_sphere.obj",
    "textures/block/compact_core_inner.png", "textures/block/compact_core_shell.png",
]
# Folders this tool owns under site/assets/draconicascension (gui/ belongs to the screens page and is left alone).
OWNED = ["models", "textures", "items"]

# Renderer sources the viewer's hand-ported parts follow (src/main/java/dev/restjack/draconicascension/...).
RENDERERS = [
    "rift/client/RiftModel.java", "rift/client/RiftRenderer.java", "rift/client/RiftBeamFX.java",
    "gadget/client/CoreRenderer.java", "gadget/client/LookGeo.java", "gadget/client/MagnetRenderer.java",
    "fieldcrystal/client/FieldCrystalRenderer.java", "fieldcrystal/client/FieldCrystalModel.java",
    "riftcharge/client/ChargerRenderer.java", "ward/client/WardRenderer.java", "ward/client/WardModel.java",
]
JAVA = os.path.join(ROOT, "src/main/java/dev/restjack/draconicascension")


def split(ref):
    ns, _, path = ref.partition(":") if ":" in ref else ("minecraft", "", ref)
    return ns, path


def load(rel):
    with open(os.path.join(SRC, rel), encoding="utf-8") as f:
        return json.load(f)


def needed():
    """Every file (relative to the namespace folder) the viewer needs, and for each texture the models using it."""
    files, users = set(EXTRA), {}

    def model(ref, top):
        ns, path = split(ref)
        if ns != NS:
            return {}
        rel = "models/" + path + ".json"
        files.add(rel)
        j = load(rel)
        tex = dict(model(j["parent"], top)) if "parent" in j else {}
        tex.update(j.get("textures", {}))
        return tex

    def textures(tex, top):
        for v in tex.values():
            for _ in range(10):  # follow #var to the file
                if not v.startswith("#"):
                    break
                v = tex.get(v[1:], "")
            ns, path = split(v) if v else ("", "")
            if ns == NS:
                rel = "textures/" + path + ".png"
                files.add(rel)
                users.setdefault(rel, set()).add(top)

    for m in MODELS:
        textures(model(NS + ":block/" + m, m), m)
    for i in ITEMS:
        rel = "items/" + i + ".json"
        files.add(rel)
        ref = load(rel)["model"]["model"]
        textures(model(ref, "item " + i), "item " + i)
    return files, users


def owned_files():
    have = set()
    for top in OWNED:
        for dirpath, _, names in os.walk(os.path.join(OUT, top)):
            for n in names:
                have.add(os.path.relpath(os.path.join(dirpath, n), OUT).replace(os.sep, "/"))
    return have


def same(a, b):
    with open(a, "rb") as x, open(b, "rb") as y:
        return x.read() == y.read()


def renderer_hashes():
    out = {}
    for r in RENDERERS:
        p = os.path.join(JAVA, r)
        if os.path.exists(p):
            with open(p, "rb") as f:
                out[r] = hashlib.sha256(f.read()).hexdigest()
        else:
            out[r] = "missing"
    return out


def main(argv):
    check, ported = "--check" in argv, "--ported" in argv
    files, users = needed()
    missing_src = sorted(f for f in files if not os.path.exists(os.path.join(SRC, f)))
    if missing_src:
        print("not in the mod's resources (fix MODELS / ITEMS / EXTRA):", *missing_src, sep="\n  ")
        return 1
    have = owned_files()
    stale = sorted(f for f in files if f in have and not same(os.path.join(SRC, f), os.path.join(OUT, f)))
    new = sorted(files - have)
    extra = sorted(have - files)
    animated = sorted(f for f in files if os.path.exists(os.path.join(SRC, f + ".mcmeta")))
    for title, rows in (("changed", stale), ("missing", new), ("no longer used", extra)):
        for f in rows:
            who = ", ".join(sorted(users.get(f, ())))
            print(f"{title}: {f}" + (f"  (used by {who})" if who else ""))
    for f in animated:
        print(f"note: {f} is animated in game (.mcmeta); the viewer shows the whole strip")
    old = {}
    if os.path.exists(HASHES):
        with open(HASHES, encoding="utf-8") as f:
            old = json.load(f)
    now = renderer_hashes()
    moved = [r for r in RENDERERS if old.get(r) != now[r]]
    if ported:
        with open(HASHES, "w", encoding="utf-8", newline="\n") as f:
            json.dump(now, f, indent=2, sort_keys=True)
            f.write("\n")
        print("renderer hashes stored")
        moved = []
    for r in moved:
        print(f"renderer changed since the viewer's port: {r} (port it to site/viewer.html, then run with --ported)")
    if check:
        bad = stale or new or extra or moved
        print("viewer files up to date" if not bad else "viewer files out of date")
        return 1 if bad else 0
    for f in stale + new:
        dst = os.path.join(OUT, f)
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        shutil.copyfile(os.path.join(SRC, f), dst)
    for f in extra:
        os.remove(os.path.join(OUT, f))
    for top in OWNED:  # drop folders left empty
        for dirpath, dirs, names in sorted(os.walk(os.path.join(OUT, top)), key=lambda w: -len(w[0])):
            if not os.listdir(dirpath):
                os.rmdir(dirpath)
    print(f"copied {len(stale) + len(new)}, removed {len(extra)}, {len(files)} files in use")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
