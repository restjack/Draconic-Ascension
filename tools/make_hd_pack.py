"""Build the optional HD resource pack sources (#78): src/hdpack (32x) and src/hdpack64 (64x),
each with assets/draconicascension/textures/block/... at the same paths as the 16x files.

Usage: python -I tools/make_hd_pack.py [--scale 2|4] [--only make_tank_art] [--check]
For each pack (both by default, or the one --scale names) runs every block-texture script that has a --scale option
(SCRIPTS below) at that scale, so each size is drawn natively (64x is never a 32x upscale or a downscale of anything),
writes pack.mcmeta and the pack icon, copies the animation .mcmeta of every animated texture that has an HD version
(a frame width / height in it is scaled), then checks the pack (the same rules as HdPackTest) and lists the 16x block
textures that have no HD version yet. No Pillow needed. --check only checks and lists.
Gradle's hdPack task zips both next to the jar.
"""
import json
import os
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
    ("make_hd_handdrawn.py", []),  # HD only: Pedestal, Pedestal halo, Vault sheets (hand-drawn at 16x)
    ("make_deco_blocks.py", []),  # decorative blocks (deco_hd.py), then make_deco_connect cuts the joined pieces
    ("make_launch_pads.py", []),  # Launch Pads (#357), in the deco look
    ("make_elevators.py", []),  # Elevator Crystals (#358), in the deco look
    ("make_repair_stations.py", []),  # Repair Stations (#421), in the deco look
    ("make_disenchanters.py", []),  # Disenchanters (#499), in the deco look
    ("make_quarry.py", []),  # Crystal Quarry (#511), in the deco look
    ("make_chrono_crystals.py", []),  # Chrono Crystals (#512), in the deco look
    ("make_crystal_companion.py", []),  # Companion Charger (#613 part 3)
    ("make_laser_drill.py", []),  # Crystal Laser Drill icons and shafts (#375 part 5b; item textures)
    ("make_laser_modules.py", []),  # Laser Drill module glyphs and DA's module chips (#375 part 5b)
]
MOD_TEX = os.path.join(H.MOD_ASSETS, "textures")
HD_TEX = os.path.join(H.HD_ASSETS, "textures")  # the 32x pack (kept for older callers)


def hd_tex(scale):
    return os.path.join(H.assets_dir(scale), "textures")


def pack_mcmeta(scale):
    """Same format as the 32x pack's hand-kept pack.mcmeta (HdPackTest checks it), with this pack's size."""
    with open(os.path.join(H.HD_PACK, "pack.mcmeta"), encoding="utf-8") as f:
        data = json.load(f)
    data["pack"]["description"] = f"Draconic Ascension HD ({16 * scale}x): optional block textures"
    return data


def scaled_animation(text, scale):
    """A 16x .mcmeta for the HD texture: a frame "width" / "height" (in texture pixels) times the scale; all the rest
    (frame times, order, interpolate) stays. The text is kept as it is when there is nothing to scale."""
    data = json.loads(text)
    anim = data.get("animation", {})
    if not any(k in anim for k in ("width", "height")):
        return text
    for k in ("width", "height"):
        if k in anim:
            anim[k] = anim[k] * scale
    return json.dumps(data, indent=2) + "\n"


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
    HD_TEX = hd_tex(scale)  # noqa: N806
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
            elif f.endswith(".mcmeta") and json.loads(open(hd, encoding="utf-8").read()) != json.loads(
                    scaled_animation(open(src, encoding="utf-8").read(), scale)):
                bad.append("animation file differs from the 16x one: " + rel)
    return bad


def missing(scale=H.PACK_SCALE):
    """16x block textures with no HD version, by folder."""
    HD_TEX = hd_tex(scale)  # noqa: N806
    out = {}
    block = os.path.join(MOD_TEX, "block")
    for d, _, files in os.walk(block):
        for f in sorted(files):
            if f.endswith(".png") and not os.path.exists(os.path.join(HD_TEX, os.path.relpath(os.path.join(d, f), MOD_TEX))):
                out.setdefault(os.path.relpath(d, block), []).append(f[:-4])
    return out


def copy_animations(scale=H.PACK_SCALE):
    n = 0
    HD_TEX = hd_tex(scale)  # noqa: N806
    for d, _, files in os.walk(HD_TEX):
        for f in files:
            if f.endswith(".png"):
                src = os.path.join(MOD_TEX, os.path.relpath(os.path.join(d, f), HD_TEX)) + ".mcmeta"
                if os.path.exists(src):
                    with open(src, encoding="utf-8") as fh:
                        text = scaled_animation(fh.read(), scale)
                    with open(os.path.join(d, f) + ".mcmeta", "w", encoding="utf-8", newline="\n") as fh:
                        fh.write(text)
                    n += 1
    return n


def build(scale, only=None):
    for script, extra in SCRIPTS:
        if only and not script.startswith(only):
            continue
        print("--", script, "--scale", scale, flush=True)
        subprocess.run([sys.executable, "-I", os.path.join(HERE, script)] + extra + ["--scale", str(scale)], check=True)
    pack = H.pack_dir(scale)
    if scale != H.PACK_SCALE:  # the 32x pack.mcmeta is kept by hand; the others follow it
        with open(os.path.join(pack, "pack.mcmeta"), "w", encoding="utf-8", newline="\n") as f:
            f.write(json.dumps(pack_mcmeta(scale), indent=2) + "\n")
    pack_icon().save(os.path.join(pack, "pack.png"))
    print("animation files copied:", copy_animations(scale))


def main():
    args = sys.argv[1:]
    scales = [H.scale_arg(args)] if any(a.startswith("--scale") for a in args) else list(H.PACK_SCALES)
    only = args[args.index("--only") + 1] if "--only" in args else None
    bad_any = False
    for scale in scales:
        print(f"==== {16 * scale}x pack: {os.path.relpath(H.pack_dir(scale), H.ROOT)}", flush=True)
        if "--check" not in args:
            build(scale, only)
        bad = check(scale)
        for b in bad:
            print("PROBLEM:", b)
        bad_any = bad_any or bool(bad)
        todo = missing(scale)
        total = sum(len(v) for v in todo.values())
        print(f"16x block textures without an HD version: {total}")
        for d, names in sorted(todo.items()):
            print(f"  {d}: {', '.join(names)}")
    return 1 if bad_any else 0


if __name__ == "__main__":
    sys.exit(main())
