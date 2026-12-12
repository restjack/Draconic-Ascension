"""Draconic Evolution's screens for the screen review (#409): all of them, in every look, with one command.

    python tools/capture_de_screens.py --harness PATH_TO_devbridge-runner --mods PATH_TO_A_MODS_FOLDER
    python tools/capture_de_screens.py ... --out build/de-screens          # somewhere else than the notes repo
    python tools/capture_de_screens.py --only items --hidden                # item screens only (no harness needed)
    python tools/capture_de_screens.py ... --themes light --scales 3        # fewer looks
    python tools/capture_de_screens.py ... --no-commit                      # leave the pictures uncommitted
    python tools/capture_de_screens.py ... --only blocks --blocks de_fusion_crafting_core   # one block screen again
    python tools/capture_de_screens.py --self-test

Dev client only (runClient from this checkout): never a real instance. Game closed; one client at a time.

Looks: theme x font x GUI scale, default dark and light, pixel and smooth, GUI scale 2 and 3 (8 looks). A look is
one word, e.g. dark-pixel-gui2 (LookSpec in the mod). Draconic draws its own text, so the font changes only DA's parts
on its screens: only de_tool_modules (DA's guide panel) is taken in every font (FONT_SHOTS); every other shot only in
the first font asked for (pixel by default), so 4 looks (#409: the first run's pixel and smooth pictures of those
were the same bytes).

1. Item screens (--only items): the screen export (tools/run_client_export.py, request "de_" plus the look's theme=,
   font= and scale= lines), once per look: de_tool_config (C), de_tool_modules (Shift + C) and de_dislocator.
   Cropped to the screen like every export shot.
2. Block screens (--only blocks): devbridge-runner (as tools/capture_wiki.py) plays one script in the capture world:
   /function da:de_screens builds the 12 blocks on the floor (Reactor, Energy Core and Fusion with a small structure,
   tools/capture/da_showcase; the Fusion core with six loaded injectors), /da devshowcase form forms the Energy Core
   and has the Fusion core find its recipe (ready, not started), then for each look /da devlook <look> (dev
   runs only) and, for each block, the player faces it, right-clicks it with an empty hand and the window is shot:
   /da devshot writes it cropped to the screen's window (as the export crops) to run/client/de-screens/; when that
   picture is missing the full-window devbridge shot is kept and listed as not cropped.

Pictures: <out>/<look>-<shot>.png, e.g. light-smooth-gui3-de_reactor.png. Default <out>: the private notes repo
(--notes, or $DA_NOTES, or the folder next to this checkout), exports/<date>-<commit>-de-screens/, so later runs can
be compared. Exit 1 when any shot is missing (a screen that did not open, an export error, a look that did not
apply), after taking all the others; the list is printed. With the default folder the pictures are then committed in
the notes repo (git add + commit, no push; the push command is printed); --no-commit leaves them uncommitted.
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
# The shots taken in every font: only DA's own parts follow the font, and only this screen has one (the guide panel).
FONT_SHOTS = ("de_tool_modules",)
DEVSHOT_DIR = "de-screens"   # /da devshot's folder under the game folder (DevShot.FOLDER in the mod)
DE_SHOTS_JAVA = HERE.parent / "src/main/java/dev/restjack/draconicascension/export/client/DeShots.java"
FUNCTION = HERE / "capture/da_showcase/data/da/function/de_screens.mcfunction"
NOTES_DIR = "Draconic-Ascension-notes"   # the private notes repo's folder name, next to this checkout by default
# Where da:de_screens is run in the flat capture world: east of capture_wiki's booths, nothing else built there.
ORIGIN = (300, 151, 460)


class Block:
    """One DE block screen: shot name, the block id da:de_screens places at offset, and the block and face the
    player right-clicks (offset from ORIGIN) to open it; px, the pixel on that face (0-16 across, 0-16 up) to aim at,
    for a block lower than a full one (None: the face's middle)."""

    def __init__(self, shot, block, at, click=None, face="north", px=None):
        self.shot, self.block, self.at, self.click, self.face, self.px = shot, block, at, click or at, face, px


# The 12 blocks, in the order they are shot; offsets match da:de_screens (the self-test reads the function).
BLOCKS = (
    Block("de_generator", "generator", (0, 0, 0)),
    Block("de_grinder", "grinder", (3, 0, 0)),
    Block("de_disenchanter", "disenchanter", (6, 0, 0)),
    Block("de_energy_transfuser", "energy_transfuser", (9, 0, 0)),
    Block("de_flow_gate", "flux_gate", (12, 0, 0)),
    Block("de_celestial_manipulator", "celestial_manipulator", (15, 0, 0)),
    Block("de_dislocation_inhibitor", "dislocation_inhibitor", (18, 0, 0)),
    # 2 px high: aim at its foot, not at the middle of a full block's face (#409: the aim hit its top)
    Block("de_entity_detector", "entity_detector", (21, 0, 0), px=(8, 1)),
    Block("de_draconium_chest", "draconium_chest", (24, 0, 0)),
    Block("de_fusion_crafting_core", "crafting_core", (2, 0, 12)),
    Block("de_energy_core", "energy_core", (14, 0, 12)),
    # an empty hand on a stabilizer forms the reactor and opens its screen (as capture_wiki's reactor steps)
    Block("de_reactor", "reactor_core", (26, 0, 12), click=(26, 0, 18), face="south"),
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


def looks_for(shot, the_looks):
    """The looks a shot is taken in: all of them for a FONT_SHOTS shot, else those in the first look's font."""
    if shot in FONT_SHOTS or not the_looks:
        return list(the_looks)
    font = split_look(the_looks[0])[1]
    return [lk for lk in the_looks if split_look(lk)[1] == font]


def item_shots(look, the_looks):
    """The item shots taken in one look."""
    return [s for s in ITEM_SHOTS if look in looks_for(s, the_looks)]


def block_looks(the_looks):
    """The looks the block shots are taken in (no block screen has DA text: the first font only)."""
    return looks_for(BLOCKS[0].shot, the_looks)


def total_shots(the_looks, parts, blocks=BLOCKS):
    n = sum(len(looks_for(s, the_looks)) for s in ITEM_SHOTS) if "items" in parts else 0
    return n + (len(block_looks(the_looks)) * len(blocks) if "blocks" in parts else 0)


def chosen_blocks(names):
    """The blocks --blocks names (comma list of shot names, in BLOCKS order); all for an empty list. ValueError for an
    unknown name."""
    wanted = [n for n in (names or "").split(",") if n]
    known = {b.shot for b in BLOCKS}
    for n in wanted:
        if n not in known:
            raise ValueError(f"--blocks {n}: one of {', '.join(b.shot for b in BLOCKS)}")
    return tuple(b for b in BLOCKS if not wanted or b.shot in wanted)


def export_args(look, shots=ITEM_SHOTS):
    """run_client_export.py arguments for some item shots in one look: their names and the look's request lines."""
    theme, font, scale = split_look(look)
    return ["--only", *shots, f"theme={theme}", f"font={font}", f"scale={scale}"]


def at(offset):
    return tuple(o + d for o, d in zip(ORIGIN, offset))


def block_shot(look, block):
    """The devbridge shot name of one block in one look (the runner adds NN- in front)."""
    return f"{look}_{block.shot}"


def devshot_name(look, block):
    """The /da devshot picture name of one block in one look: the out_name without .png."""
    return f"{look}-{block.shot}"


def block_steps(the_looks, blocks=BLOCKS):
    """The devbridge script: build da:de_screens at ORIGIN and form its Energy Core, then every block look
    (block_looks) and every block."""
    x, y, z = ORIGIN
    S = [{"waitWorld": 300, "stopOnFail": True},
         {"cmd": 'datapack enable "file/da_showcase"', "optional": True},
         {"cmd": "time set noon"}, {"cmd": "weather clear"},
         {"cmd": "gamemode creative"}, {"cmd": "clear @s", "optional": True}, {"key": "1"}, {"hud": False},
         {"cmd": f"tp @s {x + 12} {y + 4} {z - 6}"}, {"wait": 3},
         # a function "fails" with result 0 even when it ran (capture_wiki); the shots tell whether it built
         {"cmd": f"execute positioned {x} {y} {z} run function da:de_screens", "optional": True}, {"wait": 4},
         # DE's Activate for the Energy Core and the Fusion core's recipe check (dev only): a working core, a recipe ready
         {"cmd": f"execute positioned {x} {y} {z} run da devshowcase form", "optional": True}, {"wait": 1}]
    for look in block_looks(the_looks):
        S += [{"cmd": f"da devlook {look}"}, {"wait": 1}]
        for b in blocks:
            aim = {"aim": [*at(b.click), b.face]}
            if b.px:
                aim["px"] = list(b.px)
            S += [aim,
                  {"use": True, "settle": 1.5, "optional": True},
                  {"hover": [1, 1], "settle": 0.5, "ifScreen": "Screen", "optional": True},   # no tooltip
                  {"shot": block_shot(look, b), "ifScreen": "Screen", "optional": True, "allowMagenta": True},
                  # the same frame cropped to the window by the mod (run/client/de-screens/), kept over the full one
                  {"cmd": f"da devshot {devshot_name(look, b)}", "ifScreen": "Screen", "optional": True}, {"wait": 1},
                  {"key": "escape", "ifScreen": "Screen", "optional": True}]
    S += [{"cmd": "da devlook reset", "optional": True}, {"hud": True}]
    return S


def collect_blocks(results, out, the_looks, blocks=BLOCKS, name="de-screens", cropped=None):
    """Copies the block shots of one devbridge run to <out>/<look>-<shot>.png: the cropped /da devshot picture from
    the folder cropped (run/client/de-screens) when there is one, else the full devbridge shot. Returns (problems,
    full): problems are a look whose /da devlook failed and a shot with no picture; full lists the shots kept whole."""
    rows = json.loads((results / name / "report.json").read_text(encoding="utf-8"))["steps"]
    the_looks = block_looks(the_looks)
    problems, full, pngs = [], [], {}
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
            crop = cropped / f"{devshot_name(look, b)}.png" if cropped else None
            if crop is not None and crop.exists():
                png = crop
            else:
                full.append(f"{look} {b.shot}")
            shutil.copyfile(png, out / out_name(look, b.shot))
    return problems, full


def collect_items(export_dir, out, look, shots=ITEM_SHOTS):
    """Copies one look's item shots from run/client/screen-export to <out>; returns the missing ones."""
    out.mkdir(parents=True, exist_ok=True)
    problems = []
    for shot in shots:
        png = export_dir / f"{shot}.png"
        if not png.exists():
            problems.append(f"{look} {shot}: no picture (see run/client/logs/latest.log, 'Screen export')")
            continue
        shutil.copyfile(png, out / out_name(look, shot))
    return problems


def run_items(repo, out, the_looks, hidden):
    """The item shots: one screen export per look that has any (item_shots). Returns the problems."""
    export_dir = repo / "run" / "client" / "screen-export"
    problems = []
    for look in the_looks:
        shots = item_shots(look, the_looks)
        if not shots:
            continue
        for old in glob.glob(str(export_dir / "de_*")):   # a shot that fails this time must not leave last run's picture
            os.remove(old)
        cmd = [sys.executable, str(HERE / "run_client_export.py"), "--root", str(repo)] + (["--hidden"] if hidden else []) + export_args(look, shots)
        print(f"== items, {look}: {' '.join(cmd[1:])}", flush=True)
        rc = subprocess.run(cmd, cwd=repo).returncode
        if rc != 0:
            problems.append(f"{look}: run_client_export.py exited {rc}")
        problems += collect_items(export_dir, out, look, shots)
    return problems


def run_blocks(a, repo, out, the_looks, blocks=BLOCKS):
    """The block shots: one devbridge run for every block look. Returns (problems, shots kept full-window)."""
    if not (a.harness and a.mods):
        return ["blocks: --harness and --mods are needed (or --only items)"], []
    harness = Path(a.harness)
    capture_wiki.install_deps(Path(a.mods), repo / "run" / "client")
    cropped = repo / "run" / "client" / DEVSHOT_DIR
    shutil.rmtree(cropped, ignore_errors=True)   # no picture from an earlier run stands in for a missing one
    print(f"== blocks: {len(block_looks(the_looks))} look(s) x {len(blocks)} blocks through devbridge", flush=True)
    results = capture_wiki.run_steps(harness, repo, a.java_home, a.devbridge_jar, "de-screens", block_steps(the_looks, blocks), a.keep_open)
    return collect_blocks(results, out, the_looks, blocks, cropped=cropped)


def commit_message(sha, total, problems, full):
    """The notes commit message: no places or names, only counts."""
    msg = f"#409 DE screens, {total - problems} of {total} ({sha})"
    if full:
        msg += f", {full} not cropped"
    return msg


def commit_shots(notes, out, message):
    """git add + commit of the picture folder in the notes repo (no push). Returns True when a commit was made."""
    rel = os.path.relpath(out, notes)
    if subprocess.run(["git", "-C", str(notes), "add", "--", rel]).returncode != 0:
        return False
    if subprocess.run(["git", "-C", str(notes), "diff", "--cached", "--quiet", "--", rel]).returncode == 0:
        print("Nothing new to commit in the notes repo.")
        return False
    return subprocess.run(["git", "-C", str(notes), "commit", "-m", message, "--", rel]).returncode == 0


def commit(repo):
    r = subprocess.run(["git", "rev-parse", "--short", "HEAD"], cwd=repo, capture_output=True, text=True)
    return r.stdout.strip() or "nocommit"


def notes_base(repo, notes):
    """The notes repo: --notes, $DA_NOTES or the folder next to the checkout."""
    return Path(notes) if notes else repo.parent / NOTES_DIR


def default_out(repo, notes, today, sha):
    """<notes>/exports/<date>-<commit>-de-screens."""
    return notes_base(repo, notes) / "exports" / f"{today}-{sha}-de-screens"


def parser():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--harness", default=os.environ.get("MCTEST_HOME"), help="devbridge-runner checkout (blocks)")
    ap.add_argument("--mods", default=os.environ.get("DA_CAPTURE_MODS"), help="a mods folder with DE, BC, CCL, Jade, MA (blocks)")
    ap.add_argument("--repo", default=str(HERE.parent), help="the DA checkout whose dev client runs")
    ap.add_argument("--out", help="picture folder (default: the notes repo, see --notes)")
    ap.add_argument("--notes", default=os.environ.get("DA_NOTES"), help="the private notes repo checkout")
    ap.add_argument("--only", default="items,blocks", help="items, blocks or both (default)")
    ap.add_argument("--blocks", default="", help="blocks: only these block shots, e.g. de_fusion_crafting_core (default all)")
    ap.add_argument("--themes", default=",".join(THEMES))
    ap.add_argument("--fonts", default=",".join(FONTS))
    ap.add_argument("--scales", default=",".join(map(str, SCALES)))
    ap.add_argument("--hidden", action="store_true", help="items: keep the game window hidden (run_client_export --hidden)")
    ap.add_argument("--devbridge-jar")
    ap.add_argument("--java-home", default=os.environ.get("JAVA_HOME"))
    ap.add_argument("--keep-open", action="store_true", help="blocks: leave the game open after the script")
    ap.add_argument("--no-commit", action="store_true", help="don't commit the pictures in the notes repo")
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
        blocks = chosen_blocks(a.blocks)
    except ValueError as e:
        print(e)
        return 2
    repo = Path(a.repo).resolve()
    sha = commit(repo)
    notes = None
    if a.out:
        out = Path(a.out)
    else:
        out = default_out(repo, a.notes, datetime.date.today().isoformat(), sha)
        notes = notes_base(repo, a.notes)
        if not out.parent.parent.is_dir():
            print(f"No notes repo at {out.parent.parent}: pass --notes or --out.")
            return 2
    problems, full = [], []
    if "items" in parts:
        problems += run_items(repo, out, the_looks, a.hidden)
    if "blocks" in parts:
        p, full = run_blocks(a, repo, out, the_looks, blocks)
        problems += p
    for p in problems:
        print("MISSING:", p)
    for f in full:
        print("NOT CROPPED (full window kept, /da devshot wrote nothing):", f)
    total = total_shots(the_looks, parts, blocks)
    if notes is not None and out.is_dir() and any(out.glob("*.png")):
        message = commit_message(sha, total, len(problems), len(full))
        if a.no_commit:
            print(f'Not committed (--no-commit). To commit: git -C "{notes}" add -- "{os.path.relpath(out, notes)}" && '
                  f'git -C "{notes}" commit -m "{message}"')
        elif commit_shots(notes, out, message):
            print(f'Committed in the notes repo: "{message}". Push with: git -C "{notes}" push')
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
    assert export_args("light-smooth-gui3") == ["--only", *ITEM_SHOTS, "theme=light", "font=smooth", "scale=3"]
    assert export_args("dark-pixel-gui2", ["de_tool_modules"]) == ["--only", "de_tool_modules", "theme=dark", "font=pixel", "scale=2"]
    # the font axis (#409): only de_tool_modules in both fonts; the rest in the first font asked for
    assert FONT_SHOTS == ("de_tool_modules",) and set(FONT_SHOTS) <= set(ITEM_SHOTS)
    pixel = [lk for lk in ls if "-pixel-" in lk]
    assert looks_for("de_tool_modules", ls) == ls and looks_for("de_tool_config", ls) == pixel == block_looks(ls)
    assert item_shots("dark-pixel-gui2", ls) == list(ITEM_SHOTS) and item_shots("dark-smooth-gui2", ls) == ["de_tool_modules"]
    smooth = looks(fonts=("smooth",))
    assert block_looks(smooth) == smooth and looks_for("de_dislocator", []) == []
    assert total_shots(ls, ["items", "blocks"]) == 8 + 4 * 2 + 4 * 12 == 64
    assert total_shots(ls, ["items"]) == 16 and total_shots(smooth, ["blocks"]) == 48
    # --blocks: one block screen again (still built and formed first); unknown names refused
    fusion = chosen_blocks("de_fusion_crafting_core")
    assert [b.shot for b in fusion] == ["de_fusion_crafting_core"] and chosen_blocks("") == BLOCKS
    assert total_shots(ls, ["blocks"], fusion) == 4
    one = block_steps(ls, fusion)
    assert [s["shot"] for s in one if "shot" in s] == [f"{lk}_de_fusion_crafting_core" for lk in block_looks(ls)]
    assert any("function da:de_screens" in s.get("cmd", "") for s in one) and any(s.get("cmd", "").endswith("devshowcase form") for s in one)
    try:
        chosen_blocks("de_nope")
        raise AssertionError("an unknown --blocks name was taken")
    except ValueError:
        pass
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
    # #409: every block the player clicks is on the floor (one up in the air left the player falling, the click missed)
    assert all(b.click[1] == 0 and b.at[1] == 0 for b in BLOCKS), [b.shot for b in BLOCKS if b.click[1] or b.at[1]]
    assert placed[(26, 0, 18)] == "reactor_stabilizer"
    # #409: the 2 px high Entity Detector is aimed at its foot; the others at the face's middle
    assert [b.shot for b in BLOCKS if b.px] == ["de_entity_detector"]
    assert all(0 <= u <= 16 and 0 <= v < 2 for b in BLOCKS if b.px for u, v in [b.px])
    # the multiblocks' parts: six wyvern injectors facing the fusion core (3 west facing east, 3 east facing west, on
    # the floor, each with one item of the Wyvern Pickaxe recipe; the pickaxe's catalyst in the core), four core
    # stabilizers round the y axis 4 away, four reactor stabilizers 6 away and an injector above
    text = FUNCTION.read_text(encoding="utf-8")
    lines = text.splitlines()
    for x, face in ((-1, "east"), (5, "west")):
        for z in (11, 12, 13):
            assert placed[(x, 0, z)] == "wyvern_crafting_injector", (x, z)
            line = next(ln for ln in lines if ln.startswith(f"setblock ~{x} ~ ~{z} "))
            assert f"[facing={face}]" in line and 'Items:[{Slot:0,id:"' in line, line
    items = sorted(re.findall(r'wyvern_crafting_injector\[[^]]*\]\{.*?id:"draconicevolution:([a-z_]+)"', text))
    assert items == ["basic_relay_crystal", "basic_relay_crystal", "draconium_core", "draconium_ingot",
                     "draconium_ingot", "wyvern_energy_core"], items
    assert 'crafting_core{bc_caps:{inventory:{Items:[{Slot:0,id:"minecraft:diamond_pickaxe",count:1}]}}}' in text
    assert "basic_crafting_injector" not in text
    assert all(placed[p] == "energy_core_stabilizer" for p in ((10, 0, 12), (18, 0, 12), (14, 0, 8), (14, 0, 16)))
    assert all(placed[p] == "reactor_stabilizer" for p in ((26, 0, 6), (26, 0, 18), (20, 0, 12), (32, 0, 12)))
    assert placed[(26, 6, 12)] == "reactor_injector"
    assert "\r" not in text   # the showcase functions are LF
    # the north side of row 1 and of the fusion and energy cores is free (the player stands there), and the south
    # side of the reactor's south stabilizer
    for b in BLOCKS:
        step = {"north": (0, 0, -1), "south": (0, 0, 1)}[b.face]
        for k in (1, 2, 3):
            p = tuple(c + k * d for c, d in zip(b.click, step))
            assert p not in placed, (b.shot, p, placed.get(p))
    # the devbridge script: one devlook per block look before its shots, a shot and a devshot per look and block,
    # names unique; the Energy Core formed after the build
    S = block_steps(ls)
    shots = [s["shot"] for s in S if "shot" in s]
    assert len(shots) == len(set(shots)) == 4 * 12
    devlooks = [s["cmd"] for s in S if s.get("cmd", "").startswith("da devlook ")]
    assert devlooks == [f"da devlook {lk}" for lk in pixel] + ["da devlook reset"]
    first = next(i for i, s in enumerate(S) if "shot" in s)
    assert S[first - 3]["aim"] == [*at((0, 0, 0)), "north"] and S[first]["shot"] == "dark-pixel-gui2_de_generator"
    assert S[first + 1] == {"cmd": "da devshot dark-pixel-gui2-de_generator", "ifScreen": "Screen", "optional": True}
    devshots = [s["cmd"][len("da devshot "):] for s in S if s.get("cmd", "").startswith("da devshot ")]
    assert devshots == [out_name(lk, b.shot)[:-4] for lk in pixel for b in BLOCKS]
    assert all(re.fullmatch(r"[a-z0-9_][a-z0-9_-]{0,99}", n) for n in devshots)   # ShotName.valid in the mod
    cmds = [s.get("cmd", "") for s in S]
    build = next(i for i, c in enumerate(cmds) if "function da:de_screens" in c)
    assert cmds[build + 2].endswith("run da devshowcase form") and build + 2 < first
    detector = [s for s in S if s.get("aim", [None])[:3] == list(at((21, 0, 0)))]
    assert len(detector) == 4 and all(s["px"] == [8, 1] for s in detector)
    assert all("px" not in s for s in S if "aim" in s and s not in detector)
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
        # the cropped devshot picture wins over the full frame; without one the full frame is kept and listed
        crops = Path(t) / "crops"
        crops.mkdir()
        (crops / "dark-pixel-gui2-de_generator.png").write_bytes(b"cropped")
        p, full = collect_blocks(res, out, ["dark-pixel-gui2", "light-pixel-gui2"], two, cropped=crops)
        assert sorted(os.listdir(out)) == ["dark-pixel-gui2-de_generator.png", "dark-pixel-gui2-de_grinder.png"], os.listdir(out)
        assert (out / "dark-pixel-gui2-de_generator.png").read_bytes() == b"cropped"
        assert (out / "dark-pixel-gui2-de_grinder.png").read_bytes() == b"png"
        assert full == ["dark-pixel-gui2 de_grinder"], full
        assert len(p) == 3 and "devlook light-pixel-gui2" in p[0] and "light-pixel-gui2 de_generator" in p[1], p
        # smooth looks take no block shots: only the pixel ones are looked for
        assert collect_blocks(res, out, ["dark-pixel-gui2", "dark-smooth-gui2"], two) == ([], ["dark-pixel-gui2 de_generator", "dark-pixel-gui2 de_grinder"])
        exp, out2 = Path(t) / "screen-export", Path(t) / "out2"
        exp.mkdir()
        for s in ITEM_SHOTS[:2]:
            (exp / f"{s}.png").write_bytes(b"png")
        p = collect_items(exp, out2, "dark-smooth-gui3")
        assert p == ["dark-smooth-gui3 de_dislocator: no picture (see run/client/logs/latest.log, 'Screen export')"], p
        assert sorted(os.listdir(out2)) == ["dark-smooth-gui3-de_tool_config.png", "dark-smooth-gui3-de_tool_modules.png"]
        assert collect_items(exp, Path(t) / "out3", "dark-smooth-gui2", ["de_tool_modules"]) == []
        assert os.listdir(Path(t) / "out3") == ["dark-smooth-gui2-de_tool_modules.png"]
        # the default folder: the notes repo next to the checkout, or --notes
        repo = Path(t) / "work" / "da"
        assert default_out(repo, None, "2026-12-11", "abc1234") == Path(t) / "work" / NOTES_DIR / "exports" / "2026-12-11-abc1234-de-screens"
        assert default_out(repo, "/n", "2026-12-11", "abc1234") == Path("/n/exports/2026-12-11-abc1234-de-screens")
        assert notes_base(repo, None) == Path(t) / "work" / NOTES_DIR
        # committing the pictures in the notes repo (#409): add + commit of that folder only, nothing else, no push
        assert commit_message("abc1234", 64, 0, 0) == "#409 DE screens, 64 of 64 (abc1234)"
        assert commit_message("abc1234", 64, 8, 2) == "#409 DE screens, 56 of 64 (abc1234), 2 not cropped"
        nb = Path(t) / "notes"
        shots_dir = nb / "exports" / "2026-12-11-abc1234-de-screens"
        shots_dir.mkdir(parents=True)
        q = dict(capture_output=True)
        subprocess.run(["git", "init", "-q", str(nb)], check=True, **q)
        for k, v in (("user.name", "self-test"), ("user.email", "self-test@example.invalid"), ("commit.gpgsign", "false")):
            subprocess.run(["git", "-C", str(nb), "config", k, v], check=True, **q)
        (nb / "other.md").write_text("not mine", encoding="utf-8")
        (shots_dir / "dark-pixel-gui2-de_generator.png").write_bytes(b"png")
        assert commit_shots(nb, shots_dir, "#409 DE screens, 1 of 1 (abc1234)")
        log = subprocess.run(["git", "-C", str(nb), "log", "--format=%s", "--name-only"], capture_output=True, text=True).stdout
        assert "#409 DE screens, 1 of 1 (abc1234)" in log and "de_generator.png" in log and "other.md" not in log, log
        assert not commit_shots(nb, shots_dir, "again")   # nothing new: no empty commit
        assert "--no-commit" in parser().format_help() and parser().parse_args(["--no-commit"]).no_commit
    # blocks without a harness is a problem, not a crash
    a = parser().parse_args(["--only", "blocks"])
    a.harness = a.mods = None
    assert run_blocks(a, Path("."), Path("."), ls) == (["blocks: --harness and --mods are needed (or --only items)"], [])
    print("self-test OK")
    return 0


if __name__ == "__main__":
    sys.exit(main())
