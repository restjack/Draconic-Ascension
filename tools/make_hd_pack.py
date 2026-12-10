"""Build the optional HD resource pack source (#78): src/hdpack/assets/draconicascension/textures/block/...

Usage: python -I tools/make_hd_pack.py [--scale 2] [--only make_tank_art] [--check]
Runs every block-texture script that has a --scale option (SCRIPTS below) at the pack's scale (default 2 = 32x),
draws the pack icon, copies the animation .mcmeta of every animated texture that has an HD version, then checks the pack
(the same rules as HdPackTest) and lists the 16x block textures that have no HD version yet. No Pillow needed.
--check only checks and lists. Gradle's hdPack task zips src/hdpack next to the jar.
"""
import os
import shutil
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import hdkit as H  # noqa: E402
import pngio  # noqa: E402

# script, extra arguments (besides --scale N). Order matters where one script reads another's output.
SCRIPTS = [
    ("make_slab_assets.py", []),  # the HD slab steel the next ones build on (drawn, not read from disk)
    ("make_block_bases.py", []),
    ("make_solar_assets.py", []),
    ("make_weave_art.py", []),
    ("make_gadget_assets.py", []),
    ("make_tank_art.py", []),
    ("make_rift_remote_assets.py", []),
    ("make_rift_assets.py", []),
    ("make_de_leftover_art.py", []),
    ("make_fusion_conductor_mockups.py", ["ship"]),
    ("make_chaos_art_mockups.py", ["ship"]),
    ("make_machine_art.py", []),
    ("make_hd_extras.py", []),  # HD only: simple hand-made 16x textures
]
MOD_TEX = os.path.join(H.MOD_ASSETS, "textures")
HD_TEX = os.path.join(H.HD_ASSETS, "textures")


def pack_icon(s=4):
    """pack.png: a tier crystal over a slab, drawn at 16 x 16 logical pixels and scale s (64 x 64 at s = 4)."""
    c = H.Canvas(16, 16, s, (0, 0, 0, 0))
    c.shape(lambda u, v: (u - 8) ** 2 + (v - 8) ** 2 <= 56, (24, 22, 34, 255), (0, 0, 16, 16))
    c.ring(8, 8, 7.0, 7.6, (72, 184, 255, 255))
    slab = (70, 74, 86)
    c.metal(slab, "icon-slab", box=(3, 11, 12, 12))
    c.bevel(3, 11, 12, 12, H.mix(slab, (255, 255, 255), 0.4), H.shade(slab, 0.6))
    tiers = ((0x48, 0xB8, 0xFF), (0xA5, 0x64, 0xFF), (0xFF, 0x9D, 0x3E), (0xE9, 0x38, 0x51))
    for i, t in enumerate(tiers):
        c.disc(4.6 + i * 2.27, 12.0, 0.45, t)
    body = [(8, 2.2), (10.6, 5.2), (10, 10.6), (6, 10.6), (5.4, 5.2)]
    c.polygon(body, (110, 60, 210, 255))
    c.polygon([(8, 2.2), (10.6, 5.2), (8, 6.2)], (190, 150, 255, 255))
    c.polygon([(8, 2.2), (8, 6.2), (5.4, 5.2)], (150, 100, 240, 255))
    c.polygon([(8, 6.2), (10.6, 5.2), (10, 10.6), (8, 10.6)], (80, 40, 160, 255))
    c.line(8, 2.4, 8, 10.4, 0.18, (230, 210, 255, 160))
    return c


def check(scale):
    """Problems with the pack (empty list = fine): the HdPackTest rules, for a quick run without Gradle."""
    bad = []
    for d, _, files in os.walk(HD_TEX):
        for f in files:
            hd = os.path.join(d, f)
            rel = os.path.relpath(hd, HD_TEX)
            src = os.path.join(MOD_TEX, rel)
            if not os.path.exists(src):
                bad.append("no 16x source: " + rel)
                continue
            if f.endswith(".png"):
                (w, h), (sw, sh) = pngio.size_of(hd), pngio.size_of(src)
                if w != sw * scale or h != sh * scale:
                    bad.append(f"{rel}: {w}x{h}, expected {sw * scale}x{sh * scale}")
                if os.path.exists(src + ".mcmeta") and not os.path.exists(hd + ".mcmeta"):
                    bad.append("animation file missing: " + rel + ".mcmeta")
            elif f.endswith(".mcmeta") and open(hd, "rb").read() != open(src, "rb").read():
                bad.append("animation file differs from the 16x one: " + rel)
    return bad


def missing():
    """16x block textures with no HD version, by folder."""
    out = {}
    block = os.path.join(MOD_TEX, "block")
    for d, _, files in os.walk(block):
        for f in sorted(files):
            if f.endswith(".png") and not os.path.exists(os.path.join(HD_TEX, os.path.relpath(os.path.join(d, f), MOD_TEX))):
                out.setdefault(os.path.relpath(d, block), []).append(f[:-4])
    return out


def copy_animations():
    n = 0
    for d, _, files in os.walk(HD_TEX):
        for f in files:
            if f.endswith(".png"):
                src = os.path.join(MOD_TEX, os.path.relpath(os.path.join(d, f), HD_TEX)) + ".mcmeta"
                if os.path.exists(src):
                    shutil.copyfile(src, os.path.join(d, f) + ".mcmeta")
                    n += 1
    return n


def main():
    args = sys.argv[1:]
    scale = H.scale_arg(args, H.PACK_SCALE)
    only = args[args.index("--only") + 1] if "--only" in args else None
    if "--check" not in args:
        for script, extra in SCRIPTS:
            if only and not script.startswith(only):
                continue
            print("--", script)
            subprocess.run([sys.executable, "-I", os.path.join(HERE, script)] + extra + ["--scale", str(scale)], check=True)
        pack_icon().save(os.path.join(H.HD_PACK, "pack.png"))
        print("animation files copied:", copy_animations())
    bad = check(scale)
    for b in bad:
        print("PROBLEM:", b)
    todo = missing()
    total = sum(len(v) for v in todo.values())
    print(f"16x block textures without an HD version: {total}")
    for d, names in sorted(todo.items()):
        print(f"  {d}: {', '.join(names)}")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
