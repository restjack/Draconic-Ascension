"""Wiki pictures from the real game: every block on its own, every block screen, and the showcase rows.

Drives the dev client with devbridge through devbridge-runner (mctest.py), so nothing here ships in the mod.

Usage (game closed; one client at a time):
    python tools/capture_wiki.py --harness PATH_TO_devbridge-runner --mods PATH_TO_A_MODS_FOLDER [--repo CHECKOUT]
        [--out build/wiki-capture] [--only blocks,screens,showcase] [--keep-open] [--drake-look OWN|DRACONIC]

  --repo     the DA checkout whose dev client is captured (default: this one). Its run/client/mods gets the
             dependency jars copied from --mods (Draconic Evolution, Brandon's Core, CodeChickenLib,
             Jade, Mystical Agriculture). JEI is taken out of it: its item list would cover the screens.
  --harness  devbridge-runner checkout (needs devbridgeJar in its draconic-ascension project, or --devbridge-jar).
  Output: <out>/blocks/<id>.png (512 px, block alone on a plain floor), <out>/screens/<id>.png (1280x720, the
  screen right-clicking the block opens), <out>/showcase/*.png (the da:all_showcase rows from above).
  --only powered (not in the default list, #366; camera spots untested): <out>/showcase/powered_*.png, da:powered_showcase
             (run from the all_showcase spot, so it builds 110 east of it), which binds itself (#601); the extra
             /da devshowcase bind after it changes nothing.
  --only gear (not in the default list, #180): <out>/gear/<look>_*.png, the Drake gear on an armour stand, in item
             frames, on the floor and in the hand (first and third person), in the look --drake-look names (default
             OWN; written into run/client/config/draconicascension-client.toml before the game starts).
  --only laser (not in the default list, #375 part 5; camera spots untested): <out>/laser/*.png, the Crystal Laser
             Drills on stands, the drills and modules in item frames, on the floor, then each tier in the hand.

Brandon's Core's look-at HUD box (block name, "No channel", "In 0 . Out 0" over Rift Crystals, Field and Ward
Crystals, the Catalyst and other blocks with HUD text) draws even with the game's HUD off (F1), so each run turns it
off in run/client/config/brandon3055/hud_settings.json before the game starts and puts the file back after (#493).

The showcase datapack (tools/capture/da_showcase) is copied into the capture world: in any world with it,
/function da:all_showcase places every block (da:deco_showcase, da:light_shapes for parts), /function
da:powered_showcase the powered machine rows and deco joins (#366, tools/capture/README.md).
"""
import argparse
import json
import math
import os
import re
import shutil
import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
PROJECT = "da-capture"
PORT = 8613
DEPS = ("Draconic-Evolution-", "BrandonsCore-", "codechickenlib-", "Jade-",
        "MysticalAgriculture-", "Cucumber-")   # MA: the Chaos Crux and Feeder only exist with it
NOT = ("jei-", "mezz_config-")   # JEI's item list would cover the right of every screen
BOOTH = (300, 151, 300)   # one block at a time, on a plain floor, away from the showcase
SKIP = re.compile(r"portal$")   # technical blocks with nothing to show
EYE = 1.62


def pose(target, offset):
    """tp arguments putting the eye at target + offset, looking at target."""
    eye = [t + o for t, o in zip(target, offset)]
    dx, dy, dz = (t - e for t, e in zip(target, eye))
    yaw = math.degrees(math.atan2(-dx, dz))
    pitch = -math.degrees(math.atan2(dy, math.hypot(dx, dz)))
    return f"{eye[0]:.2f} {eye[1] - EYE:.2f} {eye[2]:.2f} {yaw:.1f} {pitch:.1f}"


def block_ids(repo):
    states = repo / "src/main/resources/assets/draconicascension/blockstates"
    return sorted(p.stem for p in states.glob("*.json") if not SKIP.search(p.stem))


def steps(ids, parts, look="OWN"):
    x, y, z = BOOTH
    S = [{"waitWorld": 300, "stopOnFail": True},
         {"cmd": 'datapack enable "file/da_showcase"', "optional": True},
         {"cmd": "time set noon"}, {"cmd": "weather clear"}, {"cmd": "clear @s", "optional": True},
         {"cmd": "gamemode spectator"}, {"hud": False}]
    floor = [f"tp @s {x} {y + 3} {z + 4}", {"wait": 3},
             f"fill {x - 6} {y - 1} {z - 6} {x + 6} {y - 1} {z + 6} minecraft:light_gray_concrete",
             f"fill {x - 6} {y} {z - 6} {x + 6} {y + 6} {z + 6} minecraft:air"]
    S += [s if isinstance(s, dict) else {"cmd": s, "optional": True} for s in floor]
    clear = {"cmd": f"fill {x - 2} {y} {z - 2} {x + 2} {y + 3} {z + 2} minecraft:air", "optional": True}  # fails when already empty
    if "blocks" in parts:
        cam = pose((x + 0.5, y + 0.45, z + 0.5), (1.15, 0.75, 1.15))
        for b in ids:
            S += [clear, {"cmd": f"setblock {x} {y} {z} draconicascension:{b}", "optional": True},
                  {"cmd": f"tp @s {cam}"}, {"wait": 0.6}, {"shot": f"block_{b}", "optional": True, "allowMagenta": True}]
    if "screens" in parts:
        S += [{"cmd": "gamemode creative"}, {"cmd": "clear @s", "optional": True}, {"key": "1"}]
        for b in ids:
            S += [clear, {"cmd": f"setblock {x} {y} {z} draconicascension:{b}", "optional": True},
                  {"aim": [x, y, z, "north"], "px": [8, 2], "optional": True},
                  {"use": True, "settle": 1.5, "optional": True},
                  {"hover": [1, 1], "settle": 0.5, "ifScreen": "Screen", "optional": True},   # no tooltip
                  {"shot": f"screen_{b}", "ifScreen": "Screen", "optional": True},
                  {"key": "escape", "ifScreen": "Screen", "optional": True}]
        S.append({"cmd": "gamemode spectator"})
    if "reactor" in parts:
        S += reactor_steps()
    if "gear" in parts:
        S += gear_steps(look)
    if "laser" in parts:
        S += laser_steps()
    if "showcase" in parts:
        S += [{"cmd": "tp @s 10 185 60 0 90"}, {"wait": 4},
              {"cmd": "execute positioned 0 151 0 run function da:all_showcase", "optional": True},
              {"wait": 4}]
        # #360: machine rows z 3-96 (Launch Pads at 90, #357; Elevator Crystal pairs at 93, #358; Repair Stations at 96,
        # #421), decorative rows z 99-186 (da:deco_showcase runs at z 96), lights from x 30.
        for name, cam in (("rows", pose((8, 151, 45), (0, 30, -30))),
                          ("deco", pose((10, 151, 142), (0, 30, -30))),
                          ("lights", pose((40, 151, 20), (-24, 24, 0))),
                          ("top", pose((20, 151, 94), (0.01, 95, 0)))):
            S += [{"cmd": f"tp @s {cam}"}, {"wait": 3}, {"shot": f"showcase_{name}"}]
    if "powered" in parts:
        S += powered_steps()
    return S


POWERED = (110, 151, 0)   # #366: da:powered_showcase run at 0 151 0 builds its machine rows from here


def powered_steps():
    """#366: the powered showcase (it binds itself, #601; the extra /da devshowcase bind is harmless), then a few views. The camera spots are
    worked out from the layout in da:powered_area and not yet tried in game (untested): move them once the pictures
    are seen."""
    x, y, z = POWERED
    S = [{"cmd": f"tp @s {x + 6} {y + 34} {z + 40} 0 90"}, {"wait": 4},
         {"cmd": "execute positioned 0 151 0 run function da:powered_showcase", "optional": True}, {"wait": 4},
         {"cmd": f"tp @s {x + 6} {y + 9} {z + 40}"}, {"wait": 2},
         {"cmd": "da devshowcase bind", "optional": True}, {"wait": 10}]
    for name, target, offset in (("powered_rows", (x + 6, y, z + 14), (0, 30, -30)),          # untested
                                 ("powered_fields", (x + 6, y, z + 50), (0, 22, -22)),        # untested
                                 ("powered_pads", (x + 6, y + 1, z + 66), (0, 16, -16)),      # untested
                                 ("powered_weave", (x + 25, y, z + 10), (0, 14, -14)),        # untested
                                 ("powered_deco", (x + 36, y, z + 40), (0, 26, -26))):        # untested
        S += [{"cmd": f"tp @s {pose(target, offset)}"}, {"wait": 3}, {"shot": f"showcase_{name}"}]
    return S


GEAR = (340, 151, 300)   # da:drake_gear_showcase (#180)
GEAR_ITEMS = ("pickaxe", "sword", "bow", "chestpiece")


def gear_steps(look):
    """#180: the Drake gear in one look: armour stand, item frames, floor, then each piece in the hand."""
    x, y, z = GEAR
    tag = look.lower()
    S = [{"cmd": f"tp @s {x + 4} {y + 4} {z + 9}"}, {"wait": 3},
         {"cmd": f"execute positioned {x} {y} {z} run function da:drake_gear_showcase", "optional": True}, {"wait": 3}]
    for name, target, offset in (("stand", (x + 1.5, y + 1.1, z + 2.5), (0.4, 0.3, 2.6)),
                                 ("frames", (x + 6, y + 1.5, z + 1.0), (0, 0.3, 3.2)),
                                 ("floor", (x + 6, y + 0.2, z + 4.5), (0, 1.4, 2.2))):
        S += [{"cmd": f"tp @s {pose(target, offset)}"}, {"wait": 2}, {"shot": f"gear_{tag}_{name}"}]
    S += [{"cmd": "gamemode creative"}, {"cmd": "clear @s", "optional": True}, {"key": "1"}, {"hud": True},
          {"cmd": f"tp @s {x + 4} {y} {z + 6} 180 10"}]
    for item in GEAR_ITEMS:
        S += [{"cmd": f"item replace entity @s weapon.mainhand with draconicascension:drake_{item}"}, {"wait": 1},
              {"shot": f"gear_{tag}_hand_{item}"},
              {"key": "f5", "optional": True}, {"key": "f5", "optional": True}, {"wait": 1},   # third person, from the front
              {"shot": f"gear_{tag}_front_{item}", "optional": True},
              {"key": "f5", "optional": True}, {"wait": 1}]
    S += [{"cmd": "clear @s", "optional": True}, {"hud": False}, {"cmd": "gamemode spectator"}]
    return S


LASER = (380, 151, 300)   # da:laser_drill_showcase (#375 part 5)


def laser_steps():
    """#375 part 5: the Laser Drill stand: the stands (3D heads), the frames, the floor, then each tier in the hand
    (first person, then third person from the front). Camera spots worked out from the function, untested."""
    x, y, z = LASER
    S = [{"cmd": f"tp @s {x + 6} {y + 4} {z + 10}"}, {"wait": 3},
         {"cmd": f"execute positioned {x} {y} {z} run function da:laser_drill_showcase", "optional": True}, {"wait": 3}]
    for name, target, offset in (("stands", (x + 6, y + 1.3, z + 3.5), (0, 0.4, 4.0)),       # untested
                                 ("frames", (x + 6, y + 2.5, z + 1.0), (0, 0.2, 4.2)),       # untested
                                 ("floor", (x + 6, y + 0.2, z + 6.5), (0, 1.4, 2.2))):       # untested
        S += [{"cmd": f"tp @s {pose(target, offset)}"}, {"wait": 2}, {"shot": f"laser_{name}"}]
    S += [{"cmd": "gamemode creative"}, {"cmd": "clear @s", "optional": True}, {"key": "1"}, {"hud": True},
          {"cmd": f"tp @s {x + 6} {y} {z + 7} 180 10"}]
    for tier in ("drake", "wyvern", "draconic", "chaotic", "creative"):  # #401: the Creative drill too
        S += [{"cmd": f"item replace entity @s weapon.mainhand with draconicascension:{tier}_laser_drill"}, {"wait": 1},
              {"shot": f"laser_hand_{tier}"},
              {"key": "f5", "optional": True}, {"key": "f5", "optional": True}, {"wait": 1},
              {"shot": f"laser_front_{tier}", "optional": True},
              {"key": "f5", "optional": True}, {"wait": 1}]
    S += [{"cmd": "clear @s", "optional": True}, {"hud": False}, {"cmd": "gamemode spectator"}]
    return S


def set_drake_look(run_dir, look):
    """Writes [drakeGear] drakeLook into the dev client's config (the option is read live, also at start)."""
    path = run_dir / "config" / "draconicascension-client.toml"
    path.parent.mkdir(parents=True, exist_ok=True)
    text = path.read_text(encoding="utf-8") if path.exists() else ""
    line = f'drakeLook = "{look}"'
    if re.search(r"(?m)^\s*drakeLook\s*=", text):
        text = re.sub(r'(?m)^(\s*)drakeLook\s*=.*$', lambda m: m.group(1) + line, text)
    else:
        text += f"\n[drakeGear]\n\t{line}\n"
    path.write_text(text, encoding="utf-8")


REACTOR = (400, 151, 400)   # where da:reactor_test runs; the core is 12 north, 5 up


def reactor_steps():
    """#15 set-up on a real Draconic reactor: build (da:reactor_test), form it (empty hand on a stabilizer), press DE's
    own Charge and Activate buttons, leave it running. Run with --keep-open: the Monitor (binder link, alarms,
    Shut down on alarm) is checked by hand. The bot's Shift-right-click does not reach the binder (devbridge's held
    Shift is not the player's sneak), so it does not link the Monitor."""
    x, y, z = REACTOR
    core, south_stab, mon = (x, y + 5, z - 12), (x, y + 5, z - 6), (x - 3, y, z - 3)
    at = lambda p: f"{p[0]} {p[1]} {p[2]}"
    data = lambda path: f"data get block {at(core)} bc_managed_data.{path} 1"
    merge = lambda p, tag: {"cmd": f"data merge block {at(p)} {{bc_managed_data:{{{tag}}}}}"}
    state = lambda n, secs: {"cmd": data("reactor_state.value"), "expectNum": ["result", "=", n], "retry": secs}
    # stand on the platform (off it the player falls): south-east of the core, looking at it
    view = pose((x + 0.5, y + 5.5, z - 11.5), (8, -3.88, 13))
    dump = [{"cmd": f"data get block {at(core)} bc_managed_data.{k}", "optional": True}
            for k in ("reactor_state", "temperature", "shield_charge", "max_shield_charge", "saturation", "max_saturation",
                      "field_drain", "generation_rate", "reactable_fuel", "startup_initialized")]
    core_screen = [{"key": "2"}, {"aim": [*south_stab, "south"]}, {"use": True, "settle": 2}]
    button = lambda px, py, name: [{"click": [px, py], "ifScreen": "Screen"}, {"wait": 1},
                                   {"shot": name, "ifScreen": "Screen", "allowMagenta": True, "optional": True},
                                   {"key": "escape", "ifScreen": "Screen", "optional": True}]
    S = [{"cmd": "gamemode creative"}, {"cmd": "clear @s", "optional": True}, {"hud": True},
         {"cmd": f"tp @s {x} {y} {z}"}, {"wait": 3},
         {"cmd": f"execute positioned {at(REACTOR)} run function da:reactor_test", "optional": True}, {"wait": 3},
         # empty hand on a stabilizer forms the reactor (COLD = 1) and opens its screen; Charge (WARMING_UP = 2)
         *core_screen, state(1, 20), *button(404, 275, "reactor_charge"), state(2, 10),
         {"cmd": f"tp @s {view}"}, {"wait": 5}, {"shot": "reactor_charging"},
         # the capacitor fills the field, then saturation, then heats it to 2000 C: Activate (RUNNING = 3)
         {"cmd": data("temperature"), "expectNum": ["result", ">=", 2000], "retry": 300},
         *dump, *core_screen, *button(404, 258, "reactor_activate"), *dump, {"wait": 1}, *dump, state(3, 10),
         {"cmd": f"tp @s {view}"}, {"wait": 20}, {"shot": "reactor_running"}, *dump,
         # the Monitor (binder link, alarms, Shut down on alarm) is checked by hand from here: the game stays open
         {"cmd": "give @s draconicevolution:crystal_binder"}]
    return S


def install_deps(mods_src, run_dir):
    mods = run_dir / "mods"
    mods.mkdir(parents=True, exist_ok=True)
    for old in (j for p in NOT for j in mods.glob(p + "*.jar")):
        old.unlink()
    for prefix in DEPS:
        src = sorted(mods_src.glob(prefix + "*.jar"))
        if not src:
            sys.exit(f"no {prefix}*.jar in {mods_src}")
        if (mods / src[-1].name).exists():
            continue
        for old in mods.glob(prefix + "*.jar"):
            old.unlink()   # two versions of one mod would not load
        shutil.copy2(src[-1], mods / src[-1].name)
        print(f"installed {src[-1].name}")


BC_HUD = Path("config") / "brandon3055" / "hud_settings.json"   # under the run dir, read once when the game starts
BC_HUD_OFF = {   # Brandon's Core's three HUD boxes (HudManager), all off; the positions are BC's defaults
    "brandonscore:item_hud": "{enabled:0b,pos_x:0.0d,pos_y:0.20494d}",
    "brandonscore:block_hud": "{enabled:0b,pos_x:0.0d,pos_y:0.04593d}",
    "brandonscore:block_item_hud": "{enabled:0b,pos_x:0.99023d,pos_y:0.72438d}",
}


def bc_hud_off(run_dir):
    """#493: turns Brandon's Core's look-at HUD off for the capture. It ignores F1 (the devbridge "hud": False), so
    the block pictures showed its box at the right edge. Returns the file's old text (None: there was none) for
    bc_hud_restore."""
    path = run_dir / BC_HUD
    old = path.read_text(encoding="utf-8") if path.exists() else None
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(BC_HUD_OFF, indent=4), encoding="utf-8")
    return old


def bc_hud_restore(run_dir, old):
    """Puts the owner's own Brandon's Core HUD settings back after the capture (or removes the capture's file)."""
    path = run_dir / BC_HUD
    if old is None:
        path.unlink(missing_ok=True)
    else:
        path.write_text(old, encoding="utf-8")


def add_datapack(harness):
    worlds = [w for w in (harness / "templates" / PROJECT).glob("*") if (w / "level.dat").exists()]
    for w in worlds:
        dest = w / "datapacks" / "da_showcase"
        shutil.rmtree(dest, ignore_errors=True)
        shutil.copytree(HERE / "capture" / "da_showcase", dest)
    return bool(worlds)


def collect(results, out):
    """Shots from the newest run, named by what they show: NN-block_<id>.png -> blocks/<id>.png.
    A shot after a setblock that failed (block not registered in this run) is an empty floor: dropped."""
    for n in ("blocks", "screens", "showcase", "gear", "laser"):
        (out / n).mkdir(parents=True, exist_ok=True)
    rows = json.loads((results / "capture" / "report.json").read_text(encoding="utf-8"))["steps"]
    placed, keep = True, set()
    for r in rows:
        c = r["step"].get("cmd", "")
        if c.startswith("setblock"):
            placed = r["result"] == "PASS"
        elif c.startswith("execute"):   # the showcase function: "fails" with result 0 even when it ran
            placed = True
        elif "shot" in r["step"] and placed and r["detail"].endswith(".png"):
            keep.add(r["detail"])
    count = 0
    for png in sorted(results.glob("capture/*.png")):
        if png.name not in keep:
            continue
        name = re.sub(r"^\d+-", "", png.stem)
        kind, _, what = name.partition("_")
        if kind == "block":   # centre square, the block fills most of it
            from PIL import Image   # only here and in to_site (#409: the rest runs, and imports, without Pillow)
            im = Image.open(png)
            w, h = im.size
            im.crop(((w - h) // 2, 0, (w + h) // 2, h)).resize((512, 512), Image.LANCZOS).save(out / "blocks" / f"{what}.png")
        elif kind in ("screen", "showcase", "gear", "laser"):
            shutil.copyfile(png, out / (kind + "s" if kind == "screen" else kind) / f"{what}.png")
        else:
            continue
        count += 1
    return count


def to_site(out, site):
    """Pictures into the site as webp (site/ingame/<kind>/<id>.webp) and their names into CAPTURE_FILES in the
    pages, which show them on each block's page."""
    from PIL import Image
    names = {}
    for kind in ("blocks", "screens", "showcase"):
        dest = site / "ingame" / kind
        shutil.rmtree(dest, ignore_errors=True)
        dest.mkdir(parents=True)
        names[kind] = sorted(p.stem for p in (out / kind).glob("*.png"))
        for n in names[kind]:
            Image.open(out / kind / f"{n}.png").convert("RGB").save(dest / f"{n}.webp", quality=88)
    line = "const CAPTURE_FILES = " + json.dumps({k: names[k] for k in ("blocks", "screens")}) + ";"
    for page in ("index.html", "block.html"):
        path = site / page
        text = path.read_text(encoding="utf-8")
        text, n = re.subn(r"const CAPTURE_FILES = .*?;(?= // filled by)", lambda m: line, text)
        if n != 1:
            sys.exit(f"no CAPTURE_FILES line in {path}")
        path.write_bytes(text.replace("\n", "\r\n").encode("utf-8"))   # read_text gave LF; the pages are CRLF
    return sum(map(len, names.values()))


def run_steps(harness, repo, java_home, devbridge_jar, name, the_steps, keep_open=False):
    """Plays the step list the_steps as <name>.json in the dev client of repo through devbridge-runner (the capture
    world, with the showcase datapack); returns the run's results folder (its pictures are in <results>/<name>/).
    The dependency jars must be in run/client/mods already (install_deps). Also used by tools/capture_de_screens.py
    (#409)."""
    jar = devbridge_jar or json.loads((harness / "projects" / "draconic-ascension.json").read_text())["devbridgeJar"]
    cfg = {"about": "Wiki capture (tools/capture_wiki.py in Draconic Ascension). Rewritten each run.",
           "repo": str(repo), "runDir": "run/client", "gradleTask": "runClient", "javaHome": java_home,
           "port": PORT, "devbridgeJar": jar, "scripts": [name + ".json"]}
    (harness / "projects" / f"{PROJECT}.json").write_text(json.dumps(cfg, indent=2), encoding="utf-8")
    mctest = [sys.executable, str(harness / "mctest.py"), "run", PROJECT]

    if not add_datapack(harness):   # first time: a flat creative world, kept as the template
        subprocess.run(mctest + ["--scripts", "da-setup.json", "--make-template"], cwd=harness)
        if not add_datapack(harness):
            sys.exit("could not make the capture world template (see the harness results/)")

    script = harness / "results" / (name + ".json")
    script.parent.mkdir(exist_ok=True)
    script.write_text(json.dumps({"steps": the_steps}, indent=1), encoding="utf-8")
    # The scripts' own pass/fail is not the point here (optional steps); the pictures are.
    run_dir = repo / "run" / "client"
    old_hud = bc_hud_off(run_dir)
    try:
        subprocess.run(mctest + ["--scripts", str(script), "--accept-log"] + (["--keep-open"] if keep_open else []),
                       cwd=harness)
    finally:
        bc_hud_restore(run_dir, old_hud)
    runs = sorted((harness / "results").glob(f"{PROJECT}-*"))
    if not runs:
        sys.exit("no results")
    return runs[-1]


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--harness", default=os.environ.get("MCTEST_HOME"))
    ap.add_argument("--mods", default=os.environ.get("DA_CAPTURE_MODS"))
    ap.add_argument("--repo", default=str(HERE.parent))
    ap.add_argument("--out", default=str(HERE.parent / "build" / "wiki-capture"))
    ap.add_argument("--only", default="blocks,screens,showcase")
    ap.add_argument("--match", default="", help="only blocks whose id matches this regex")
    ap.add_argument("--devbridge-jar")
    ap.add_argument("--java-home", default=os.environ.get("JAVA_HOME"))
    ap.add_argument("--keep-open", action="store_true")
    ap.add_argument("--drake-look", default="OWN", choices=("OWN", "DRACONIC"), help="#180: the Drake gear look for --only gear")
    ap.add_argument("--site", help="also put the pictures into this site folder (site/ in this repo), see to_site")
    ap.add_argument("--no-run", action="store_true", help="skip the game: only --site from what is in --out")
    a = ap.parse_args()
    if a.no_run:
        print(f"{to_site(Path(a.out), Path(a.site))} pictures -> {a.site}/ingame")
        return
    if not (a.harness and a.mods):
        sys.exit("--harness and --mods are needed to run the game")
    harness, repo = Path(a.harness), Path(a.repo)
    run_dir = repo / "run" / "client"
    install_deps(Path(a.mods), run_dir)
    if "gear" in a.only.split(","):
        set_drake_look(run_dir, a.drake_look)
    the_steps = steps([b for b in block_ids(repo) if re.search(a.match, b)], a.only.split(","), a.drake_look)
    latest = run_steps(harness, repo, a.java_home, a.devbridge_jar, "capture", the_steps, a.keep_open)
    n = collect(latest, Path(a.out))
    print(f"{n} pictures -> {a.out}  (run report: {latest / 'summary.md'})")
    if a.site:
        print(f"{to_site(Path(a.out), Path(a.site))} pictures -> {a.site}/ingame")


if __name__ == "__main__":
    main()
