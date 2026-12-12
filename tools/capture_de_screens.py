"""Draconic Evolution's screens for the screen review (#409): all of them, in every look, with one command.

    python tools/capture_de_screens.py --harness PATH_TO_devbridge-runner --mods PATH_TO_A_MODS_FOLDER
    python tools/capture_de_screens.py ... --out build/de-screens          # somewhere else than the notes repo
    python tools/capture_de_screens.py --only items --hidden                # item screens only (no harness needed)
    python tools/capture_de_screens.py ... --themes light --scales 3        # fewer looks
    python tools/capture_de_screens.py --self-test

Dev client only (runClient from this checkout): never a real instance. Game closed; one client at a time.

Looks: every theme x font x GUI scale, default dark and light, pixel and smooth, GUI scale 2 and 3 (8 looks). A look
is one word, e.g. dark-pixel-gui2 (LookSpec in the mod). Draconic's own text is always the pixel font; the font
only changes DA's parts on its screens, so a pixel / smooth pair can look the same.

1. Item screens (--only items): the screen export (tools/run_client_export.py, request "de_" plus the look's theme=,
   font= and scale= lines), once per look: de_tool_config (C), de_tool_modules (Shift + C) and de_dislocator.
   Cropped to the screen like every export shot.
2. Block screens (--only blocks): devbridge-runner (as tools/capture_wiki.py) plays one script in the capture world:
   /function da:de_screens builds the 12 blocks (Reactor, Energy Core and Fusion with a small formed structure,
   tools/capture/da_showcase), then for each look /da devlook <look> (dev runs only) and, for each block, the player
   faces it, right-clicks it with an empty hand and the window is shot (full window, no crop).

Pictures: <out>/<look>-<shot>.png, e.g. light-smooth-gui3-de_reactor.png. Default <out>: the private notes repo
(--notes, or $DA_NOTES, or the folder next to this checkout), exports/<date>-<commit>-de-screens/, so later runs can
be compared. Exit 1 when any shot is missing (a screen that did not open, an export error, a look that did not
apply), after taking all the others; the list is printed.
"""
import argparse
import datetime
import glob
import json
import os
import re
import shutil
import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import capture_wiki  # noqa: E402  (the devbridge helpers; Pillow is not needed for this script)

THEMES, FONTS, SCALES = ("dark", "light"), ("pixel", "smooth"), (2, 3)
# The export's DE item shots (src/main/java/.../export/client/DeShots.java; the self-test checks the list matches).
ITEM_SHOTS = ("de_tool_config", "de_tool_modules", "de_dislocator")
DE_SHOTS_JAVA = HERE.parent / "src/main/java/dev/restjack/draconicascension/export/client/DeShots.java"
FUNCTION = HERE / "capture/da_showcase/data/da/function/de_screens.mcfunction"
NOTES_DIR = "Draconic-Ascension-notes"   # the private notes repo's folder name, next to this checkout by default
# Where da:de_screens is run in the flat capture world: east of capture_wiki's booths, nothing else built there.
ORIGIN = (300, 151, 460)


class Block:
    """One DE block screen: shot name, the block id da:de_screens places at offset, and the block and face the
    player right-clicks (offset from ORIGIN) to open it."""

    def __init__(self, shot, block, at, click=None, face="north"):
        self.shot, self.block, self.at, self.click, self.face = shot, block, at, click or at, face


# The 12 blocks, in the order they are shot; offsets match da:de_screens (the self-test reads the function).
BLOCKS = (
    Block("de_generator", "generator", (0, 0, 0)),
    Block("de_grinder", "grinder", (3, 0, 0)),
    Block("de_disenchanter", "disenchanter", (6, 0, 0)),
    Block("de_energy_transfuser", "energy_transfuser", (9, 0, 0)),
    Block("de_flow_gate", "flux_gate", (12, 0, 0)),
    Block("de_celestial_manipulator", "celestial_manipulator", (15, 0, 0)),
    Block("de_dislocation_inhibitor", "dislocation_inhibitor", (18, 0, 0)),
    Block("de_entity_detector", "entity_detector", (21, 0, 0)),
    Block("de_draconium_chest", "draconium_chest", (24, 0, 0)),
    Block("de_fusion_crafting_core", "crafting_core", (2, 0, 12)),
    Block("de_energy_core", "energy_core", (14, 3, 12)),
    # an empty hand on a stabilizer forms the reactor and opens its screen (as capture_wiki's reactor steps)
    Block("de_reactor", "reactor_core", (26, 2, 12), click=(26, 2, 18), face="south"),
)
SHOT_RE = re.compile(r'Shot\("(de_[a-z0-9_]+)"')
SETBLOCK_RE = re.compile(r"^setblock ~(-?\d*) ~(-?\d*) ~(-?\d*) draconicevolution:([a-z0-9_]+)")


def looks(themes=THEMES, fonts=FONTS, scales=SCALES):
    """The look words, themes outermost: dark-pixel-gui2, dark-pixel-gui3, dark-smooth-gui2, ..."""
    return [f"{t}-{f}-gui{s}" for t in themes for f in fonts for s in scales]


def split_look(look):
    """(theme, font, scale) of a look word; ValueError for anything else."""
    m = re.fullmatch(r"(dark|light)-(pixel|smooth)-gui([1-6])", look)
    if not m:
        raise ValueError(f"not a look: {look}")
    return m.group(1), m.group(2), int(m.group(3))


def out_name(look, shot):
    return f"{look}-{shot}.png"


def export_args(look):
    """run_client_export.py arguments for the item shots in one look: the de_ prefix and the look's request lines."""
    theme, font, scale = split_look(look)
    return ["--only", "de_", f"theme={theme}", f"font={font}", f"scale={scale}"]


def at(offset):
    return tuple(o + d for o, d in zip(ORIGIN, offset))


def block_shot(look, block):
    """The devbridge shot name of one block in one look (the runner adds NN- in front)."""
    return f"{look}_{block.shot}"


def block_steps(the_looks, blocks=BLOCKS):
    """The devbridge script: build da:de_screens at ORIGIN, then every look and every block."""
    x, y, z = ORIGIN
    S = [{"waitWorld": 300, "stopOnFail": True},
         {"cmd": 'datapack enable "file/da_showcase"', "optional": True},
         {"cmd": "time set noon"}, {"cmd": "weather clear"},
         {"cmd": "gamemode creative"}, {"cmd": "clear @s", "optional": True}, {"key": "1"}, {"hud": False},
         {"cmd": f"tp @s {x + 12} {y + 4} {z - 6}"}, {"wait": 3},
         # a function "fails" with result 0 even when it ran (capture_wiki); the shots tell whether it built
         {"cmd": f"execute positioned {x} {y} {z} run function da:de_screens", "optional": True}, {"wait": 4}]
    for look in the_looks:
        S += [{"cmd": f"da devlook {look}"}, {"wait": 1}]
        for b in blocks:
            S += [{"aim": [*at(b.click), b.face]},
                  {"use": True, "settle": 1.5, "optional": True},
                  {"hover": [1, 1], "settle": 0.5, "ifScreen": "Screen", "optional": True},   # no tooltip
                  {"shot": block_shot(look, b), "ifScreen": "Screen", "optional": True, "allowMagenta": True},
                  {"key": "escape", "ifScreen": "Screen", "optional": True}]
    S += [{"cmd": "da devlook reset", "optional": True}, {"hud": True}]
    return S


def collect_blocks(results, out, the_looks, blocks=BLOCKS, name="de-screens"):
    """Copies the block shots of one devbridge run to <out>/<look>-<shot>.png; returns the problems (a look whose
    /da devlook failed, a shot with no picture)."""
    rows = json.loads((results / name / "report.json").read_text(encoding="utf-8"))["steps"]
    problems, pngs = [], {}
    for r in rows:
        step = r["step"]
        cmd = step.get("cmd", "")
        if cmd.startswith("da devlook ") and cmd[len("da devlook "):] in the_looks and r["result"] != "PASS":
            problems.append(f"{cmd}: {r['result']} {r.get('detail', '')}".strip())
        if "shot" in step and str(r.get("detail", "")).endswith(".png"):
            pngs[step["shot"]] = results / name / Path(r["detail"]).name
    out.mkdir(parents=True, exist_ok=True)
    for look in the_looks:
        for b in blocks:
            png = pngs.get(block_shot(look, b))
            if png is None or not png.exists():
                problems.append(f"{look} {b.shot}: no picture (the screen did not open)")
                continue
            shutil.copyfile(png, out / out_name(look, b.shot))
    return problems


def collect_items(export_dir, out, look):
    """Copies one look's item shots from run/client/screen-export to <out>; returns the missing ones."""
    out.mkdir(parents=True, exist_ok=True)
    problems = []
    for shot in ITEM_SHOTS:
        png = export_dir / f"{shot}.png"
        if not png.exists():
            problems.append(f"{look} {shot}: no picture (see run/client/logs/latest.log, 'Screen export')")
            continue
        shutil.copyfile(png, out / out_name(look, shot))
    return problems


def run_items(repo, out, the_looks, hidden):
    """The item shots: one screen export per look. Returns the problems."""
    export_dir = repo / "run" / "client" / "screen-export"
    problems = []
    for look in the_looks:
        for old in glob.glob(str(export_dir / "de_*")):   # a shot that fails this time must not leave last run's picture
            os.remove(old)
        cmd = [sys.executable, str(HERE / "run_client_export.py"), "--root", str(repo)] + (["--hidden"] if hidden else []) + export_args(look)
        print(f"== items, {look}: {' '.join(cmd[1:])}", flush=True)
        rc = subprocess.run(cmd, cwd=repo).returncode
        if rc != 0:
            problems.append(f"{look}: run_client_export.py exited {rc}")
        problems += collect_items(export_dir, out, look)
    return problems


def run_blocks(a, repo, out, the_looks):
    """The block shots: one devbridge run for every look. Returns the problems."""
    if not (a.harness and a.mods):
        return ["blocks: --harness and --mods are needed (or --only items)"]
    harness = Path(a.harness)
    capture_wiki.install_deps(Path(a.mods), repo / "run" / "client")
    print(f"== blocks: {len(the_looks)} look(s) x {len(BLOCKS)} blocks through devbridge", flush=True)
    results = capture_wiki.run_steps(harness, repo, a.java_home, a.devbridge_jar, "de-screens", block_steps(the_looks), a.keep_open)
    return collect_blocks(results, out, the_looks)


def commit(repo):
    r = subprocess.run(["git", "rev-parse", "--short", "HEAD"], cwd=repo, capture_output=True, text=True)
    return r.stdout.strip() or "nocommit"


def default_out(repo, notes, today, sha):
    """<notes>/exports/<date>-<commit>-de-screens; notes from --notes, $DA_NOTES or the folder next to the checkout."""
    base = Path(notes) if notes else repo.parent / NOTES_DIR
    return base / "exports" / f"{today}-{sha}-de-screens"


def parser():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--harness", default=os.environ.get("MCTEST_HOME"), help="devbridge-runner checkout (blocks)")
    ap.add_argument("--mods", default=os.environ.get("DA_CAPTURE_MODS"), help="a mods folder with DE, BC, CCL, Jade, MA (blocks)")
    ap.add_argument("--repo", default=str(HERE.parent), help="the DA checkout whose dev client runs")
    ap.add_argument("--out", help="picture folder (default: the notes repo, see --notes)")
    ap.add_argument("--notes", default=os.environ.get("DA_NOTES"), help="the private notes repo checkout")
    ap.add_argument("--only", default="items,blocks", help="items, blocks or both (default)")
    ap.add_argument("--themes", default=",".join(THEMES))
    ap.add_argument("--fonts", default=",".join(FONTS))
    ap.add_argument("--scales", default=",".join(map(str, SCALES)))
    ap.add_argument("--hidden", action="store_true", help="items: keep the game window hidden (run_client_export --hidden)")
    ap.add_argument("--devbridge-jar")
    ap.add_argument("--java-home", default=os.environ.get("JAVA_HOME"))
    ap.add_argument("--keep-open", action="store_true", help="blocks: leave the game open after the script")
    ap.add_argument("--self-test", action="store_true")
    return ap


def chosen_looks(a):
    """The looks the flags ask for; ValueError for an unknown theme, font or scale."""
    themes, fonts = a.themes.split(","), a.fonts.split(",")
    scales = [int(s) for s in a.scales.split(",")]
    for t in themes:
        if t not in THEMES:
            raise ValueError(f"theme {t}: dark or light")
    for f in fonts:
        if f not in FONTS:
            raise ValueError(f"font {f}: pixel or smooth")
    for s in scales:
        if not 1 <= s <= 6:
            raise ValueError(f"GUI scale {s}: 1 to 6")
    return looks(themes, fonts, scales)


def main():
    a = parser().parse_args()
    if a.self_test:
        return self_test()
    parts = a.only.split(",")
    if not set(parts) <= {"items", "blocks"}:
        print("--only: items, blocks or items,blocks")
        return 2
    try:
        the_looks = chosen_looks(a)
    except ValueError as e:
        print(e)
        return 2
    repo = Path(a.repo).resolve()
    if a.out:
        out = Path(a.out)
    else:
        out = default_out(repo, a.notes, datetime.date.today().isoformat(), commit(repo))
        if not out.parent.parent.is_dir():
            print(f"No notes repo at {out.parent.parent}: pass --notes or --out.")
            return 2
    problems = []
    if "items" in parts:
        problems += run_items(repo, out, the_looks, a.hidden)
    if "blocks" in parts:
        problems += run_blocks(a, repo, out, the_looks)
    for p in problems:
        print("MISSING:", p)
    total = len(the_looks) * ((len(ITEM_SHOTS) if "items" in parts else 0) + (len(BLOCKS) if "blocks" in parts else 0))
    if problems:
        print(f"FAILED: {len(problems)} problem(s); {total - len(problems)} of {total} pictures (or fewer) in {out}")
        return 1
    print(f"OK: {total} pictures in {out}")
    return 0


def function_blocks(path=FUNCTION):
    """{(dx, dy, dz): block id} of the draconicevolution setblock lines of da:de_screens."""
    placed = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        m = SETBLOCK_RE.match(line.strip())
        if m:
            placed[tuple(int(v) if v not in ("", "-") else 0 for v in m.groups()[:3])] = m.group(4)
    return placed


def self_test():
    import tempfile
    # looks: 8 by default, themes outermost; the words parse back
    ls = looks()
    assert len(ls) == 8 and ls[0] == "dark-pixel-gui2" and ls[-1] == "light-smooth-gui3", ls
    assert len(set(ls)) == 8
    assert all(split_look(lk)[0] in THEMES for lk in ls)
    assert split_look("light-smooth-gui3") == ("light", "smooth", 3)
    for bad in ("dark-pixel", "dim-pixel-gui2", "dark-pixel-gui0", "dark-pixel-gui7", "dark-pixel-2", "Dark-pixel-gui2"):
        try:
            split_look(bad)
            raise AssertionError(bad)
        except ValueError:
            pass
    assert export_args("light-smooth-gui3") == ["--only", "de_", "theme=light", "font=smooth", "scale=3"]
    assert out_name("dark-pixel-gui2", "de_reactor") == "dark-pixel-gui2-de_reactor.png"
    # the flags
    a = parser().parse_args([])
    assert chosen_looks(a) == ls and a.only == "items,blocks" and not a.hidden
    assert chosen_looks(parser().parse_args(["--themes", "light", "--scales", "3"])) == ["light-pixel-gui3", "light-smooth-gui3"]
    for bad in (["--themes", "grey"], ["--fonts", "serif"], ["--scales", "9"]):
        try:
            chosen_looks(parser().parse_args(bad))
            raise AssertionError(bad)
        except ValueError:
            pass
    assert parser().parse_args(["--only", "items", "--hidden"]).hidden
    # the item shots are the ones DeShots makes, and only they start with de_ (so --only de_ takes them alone)
    java = SHOT_RE.findall(DE_SHOTS_JAVA.read_text(encoding="utf-8"))
    assert tuple(java) == ITEM_SHOTS, java
    # the blocks: 12 named shots, all de_, none shared with the item shots; each placed by da:de_screens where the
    # table says, and what the player clicks is there too
    names = [b.shot for b in BLOCKS]
    assert len(BLOCKS) == 12 and len(set(names)) == 12 and all(n.startswith("de_") for n in names)
    assert not set(names) & set(ITEM_SHOTS)
    placed = function_blocks()
    for b in BLOCKS:
        assert placed.get(b.at) == b.block, (b.shot, b.at, placed.get(b.at))
        assert b.click in placed, (b.shot, b.click)
        assert b.face in ("north", "south", "east", "west", "up", "down")
    assert placed[(26, 2, 18)] == "reactor_stabilizer"
    # the multiblocks' parts: two injectors facing the fusion core, four core stabilizers round the z axis 3 away,
    # four reactor stabilizers 6 away and an injector above
    text = FUNCTION.read_text(encoding="utf-8")
    assert "basic_crafting_injector[facing=east]" in text and "basic_crafting_injector[facing=west]" in text
    assert placed[(-1, 0, 12)] == placed[(5, 0, 12)] == "basic_crafting_injector"
    assert all(placed[p] == "energy_core_stabilizer" for p in ((11, 3, 12), (17, 3, 12), (14, 0, 12), (14, 6, 12)))
    assert all(placed[p] == "reactor_stabilizer" for p in ((26, 2, 6), (26, 2, 18), (20, 2, 12), (32, 2, 12)))
    assert placed[(26, 8, 12)] == "reactor_injector"
    assert "\r" not in text   # the showcase functions are LF
    # the north side of row 1 and of the fusion and energy cores is free (the player stands there), and the south
    # side of the reactor's south stabilizer
    for b in BLOCKS:
        step = {"north": (0, 0, -1), "south": (0, 0, 1)}[b.face]
        for k in (1, 2, 3):
            p = tuple(c + k * d for c, d in zip(b.click, step))
            assert p not in placed, (b.shot, p, placed.get(p))
    # the devbridge script: one devlook per look before its shots, a shot per look and block, names unique
    S = block_steps(ls)
    shots = [s["shot"] for s in S if "shot" in s]
    assert len(shots) == len(set(shots)) == 8 * 12
    devlooks = [s["cmd"] for s in S if s.get("cmd", "").startswith("da devlook ")]
    assert devlooks == [f"da devlook {lk}" for lk in ls] + ["da devlook reset"]
    first = next(i for i, s in enumerate(S) if "shot" in s)
    assert S[first - 3]["aim"] == [*at((0, 0, 0)), "north"] and S[first]["shot"] == "dark-pixel-gui2_de_generator"
    assert any("function da:de_screens" in s.get("cmd", "") for s in S)
    # collecting: pictures named by look and shot; a missing picture and a failed devlook are problems
    with tempfile.TemporaryDirectory() as t:
        res, out = Path(t) / "run", Path(t) / "out"
        (res / "de-screens").mkdir(parents=True)
        rows = [{"step": {"cmd": "da devlook dark-pixel-gui2"}, "result": "PASS", "detail": ""},
                {"step": {"cmd": "da devlook light-pixel-gui2"}, "result": "FAIL", "detail": "Unknown command"}]
        two = BLOCKS[:2]
        for i, b in enumerate(two):
            png = f"{i + 10:02d}-{block_shot('dark-pixel-gui2', b)}.png"
            (res / "de-screens" / png).write_bytes(b"png")
            rows.append({"step": {"shot": block_shot("dark-pixel-gui2", b)}, "result": "PASS", "detail": png})
        rows.append({"step": {"shot": block_shot("light-pixel-gui2", two[0])}, "result": "SKIP", "detail": "no screen"})
        (res / "de-screens" / "report.json").write_text(json.dumps({"steps": rows}), encoding="utf-8")
        p = collect_blocks(res, out, ["dark-pixel-gui2", "light-pixel-gui2"], two)
        assert sorted(os.listdir(out)) == ["dark-pixel-gui2-de_generator.png", "dark-pixel-gui2-de_grinder.png"], os.listdir(out)
        assert len(p) == 3 and "devlook light-pixel-gui2" in p[0] and "light-pixel-gui2 de_generator" in p[1], p
        assert collect_blocks(res, out, ["dark-pixel-gui2"], two) == []
        exp, out2 = Path(t) / "screen-export", Path(t) / "out2"
        exp.mkdir()
        for s in ITEM_SHOTS[:2]:
            (exp / f"{s}.png").write_bytes(b"png")
        p = collect_items(exp, out2, "dark-smooth-gui3")
        assert p == ["dark-smooth-gui3 de_dislocator: no picture (see run/client/logs/latest.log, 'Screen export')"], p
        assert sorted(os.listdir(out2)) == ["dark-smooth-gui3-de_tool_config.png", "dark-smooth-gui3-de_tool_modules.png"]
        # the default folder: the notes repo next to the checkout, or --notes
        repo = Path(t) / "work" / "da"
        assert default_out(repo, None, "2026-12-11", "abc1234") == Path(t) / "work" / NOTES_DIR / "exports" / "2026-12-11-abc1234-de-screens"
        assert default_out(repo, "/n", "2026-12-11", "abc1234") == Path("/n/exports/2026-12-11-abc1234-de-screens")
    # blocks without a harness is a problem, not a crash
    a = parser().parse_args(["--only", "blocks"])
    a.harness = a.mods = None
    assert run_blocks(a, Path("."), Path("."), ls) == ["blocks: --harness and --mods are needed (or --only items)"]
    print("self-test OK")
    return 0


if __name__ == "__main__":
    sys.exit(main())
