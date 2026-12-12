"""Run the client FPS bench (#223) in the dev client, with the same watchdog as the screen export.

    python tools/run_client_bench.py                # the whole bench (about 5 minutes once the game is up)
    python tools/run_client_bench.py --shots        # #359: side-by-side shots of "GPU steel" on and off, and their diff
    python tools/run_client_bench.py --smoke        # #384: only the client smoke run (about 1 minute once the game is up)
    python tools/run_client_bench.py --no-smoke     # the bench without the smoke run before it
    python tools/run_client_bench.py --dry-run      # check libs/ and print the command; starts nothing
    python tools/run_client_bench.py --self-test

What it does (docs/BENCH.md):
1. Refuses to start while another Minecraft client runs (never two at once: they would share the GPU).
2. Copies the mods DA needs from libs/ into run/client/mods/, as tools/run_client_export.py does.
3. Keeps a copy of run/client/options.txt and puts it back afterwards (also after a kill), so the bench's vsync,
   frame limit, render distance and FOV never stay in the owner's options. The game also puts them back itself.
4. Starts `gradlew runClient -Pbench -Pbench_commit=<git HEAD>`: the mod sees the system property
   draconicascension.bench=true, makes a superflat world, runs the steps, writes run/client/bench/bench-<date>.json and quits.
   The window stays visible on purpose: a hidden or minimised window is throttled. Don't touch the game while it runs.
5. Kills the client when the log shows a load error or crash, stops moving for --stall seconds, or passes --timeout.
   Exit 0 only when the game quit by itself and a new, complete result file is there; then it prints the table.
6. --shots (#359): instead of measuring, the game shoots the mixed 200 crystals (far look, clock stood still) with
   "GPU steel" on, off, and "GPU glass" on, each from the bench camera and from close by, into run/client/screenshots/,
   and checks the old and new vertex data in game (the "check" line). The script then compares the shots pixel by
   pixel (tools/pngio.py, no Pillow) and writes diff_<a>__<b>_<view>.png next to them: differing pixels in red.
7. The client smoke run (#384, -Psmoke) goes first, unless --no-smoke: about 5 s on the title screen (where #383
   crashed), a small superflat world for 3 s, back to the title screen, then the bench (or with --smoke, quit).
   The run fails on a new crash report or JVM crash file, a non-zero exit of the game, an ERROR / FATAL log line from
   DA, or no "Client smoke: passed" line (the checks are in tools/run_client_export.py, shared with the export).
Set JAVA_HOME to JDK 25 first, or pass --java-home.
"""
import argparse, glob, json, os, shutil, subprocess, sys, time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import run_client_export as rce  # noqa: E402  (shared watchdog rules)
import pngio  # noqa: E402  (plain-Python PNG, #359 shot diffs)

BENCH_DIR = os.path.join("run", "client", "bench")
SHOT_DIR = os.path.join("run", "client", "screenshots")
# #359: the shot pairs to compare: (a, b) step names; each with its _wide and _close view
SHOT_PAIRS = [("shot_steel_gpu", "shot_steel_cpu"), ("shot_glass_gpu", "shot_steel_cpu")]


def gradle_args(commit, shots=False, smoke=True, bench=True):
    """The runClient arguments of a bench run (#359: -Pbench_shots for the shot run; #384: -Psmoke for the smoke run
    first, bench=False for the smoke run alone)."""
    args = ["runClient", "--no-daemon", "-q"]
    if bench:
        args.append("-Pbench")
        if shots:
            args.append("-Pbench_shots")
    if smoke:
        args.append("-Psmoke")
    if bench and commit:
        args.append("-Pbench_commit=" + commit)
    return args


def diff_pixels(a, b):
    """#359: two images as (w, h, px) from pngio.read_png: (differing pixels, largest channel difference, diff pixels).
    The diff image is the first image darkened, with every differing pixel red. None when the sizes differ."""
    (wa, ha, pa), (wb, hb, pb) = a, b
    if (wa, ha) != (wb, hb):
        return None
    count, worst, out = 0, 0, []
    for p, q in zip(pa, pb):
        d = max(abs(p[0] - q[0]), abs(p[1] - q[1]), abs(p[2] - q[2]))
        if d:
            count += 1
            worst = max(worst, d)
            out.append((255, 0, 0, 255))
        else:
            out.append((p[0] // 3, p[1] // 3, p[2] // 3, 255))
    return count, worst, out


# #376: a few pixels can differ from GPU float order (last bit), so up to this many still count as SAME.
SAME_TOLERANCE_PX = 16


def shot_verdict(count, worst):
    """#376: SAME up to SAME_TOLERANCE_PX differing pixels; the count is always printed."""
    if count == 0:
        return "SAME (0 pixels differ)"
    if count <= SAME_TOLERANCE_PX:
        return f"SAME ({count} pixels differ, largest {worst}/255, within {SAME_TOLERANCE_PX} px)"
    return f"{count} pixels differ (largest {worst}/255)"


def compare_shots(folder):
    """#359: compares each shot pair in folder; writes the diff images there; returns text lines."""
    lines = []
    for a, b in SHOT_PAIRS:
        for view in ("wide", "close"):
            fa, fb = os.path.join(folder, f"{a}_{view}.png"), os.path.join(folder, f"{b}_{view}.png")
            if not (os.path.exists(fa) and os.path.exists(fb)):
                lines.append(f"{a} / {b} {view}: missing shot")
                continue
            ia, ib = pngio.read_png(fa), pngio.read_png(fb)
            r = diff_pixels(ia, ib)
            if r is None:
                lines.append(f"{a} / {b} {view}: different sizes")
                continue
            count, worst, px = r
            out = os.path.join(folder, f"diff_{a}__{b}_{view}.png")
            pngio.write_png(out, ia[0], ia[1], px)
            verdict = shot_verdict(count, worst)
            lines.append(f"{a} / {b} {view}: {verdict}  -> {out}")
    return lines


def git_commit(root):
    try:
        out = subprocess.run(["git", "-C", root, "rev-parse", "--short", "HEAD"], capture_output=True, text=True)
        commit = out.stdout.strip()
        dirty = subprocess.run(["git", "-C", root, "status", "--porcelain", "--untracked-files=no"], capture_output=True, text=True).stdout.strip()
        return commit + ("-dirty" if commit and dirty else "")
    except OSError:
        return ""


def new_results(folder, since):
    """Result files in folder written at or after since (newest last)."""
    files = [f for f in glob.glob(os.path.join(folder, "bench-*.json")) if os.path.getmtime(f) >= since]
    return sorted(files, key=os.path.getmtime)


def split(step):
    """#365: the step's real crystals and its Decorative ones as still/animated, e.g. ("150", "50/50"); "?" when unknown."""
    kinds = step.get("kinds")
    if not kinds:
        return "?", "?"
    real = kinds.get("rift", 0) + kinds.get("field", 0) + kinds.get("solar", 0)
    spinning = step.get("decorativeSpinning", 0)
    still = step.get("decorativeStill", kinds.get("decorative", 0) - spinning)
    return str(real), f"{still}/{spinning}"


def table(result):
    """The result as plain text lines, one per step."""
    lines = [f"{'step':<28}{'crystals':>9}{'real':>6}{'deco s/a':>10}{'range':>7}{'batched':>9}{'steel':>7}{'glass':>7}{'avg FPS':>10}"
             f"{'1% low':>9}{'median ms':>11}{'p99 ms':>9}{'frames':>8}"]
    onoff = {True: "gpu", False: "cpu"}
    for s in result.get("steps", []):
        batched = {True: "on", False: "off"}.get(s["settings"].get("batchedDraws"), "?")  # #260; "?" in older results
        steel = onoff.get(s["settings"].get("gpuSteel"), "?")  # #359; "?" in older results
        glass = onoff.get(s["settings"].get("gpuGlass"), "?")
        real, deco = split(s)
        lines.append(f"{s['name']:<28}{s['crystals']:>9}{real:>6}{deco:>10}{s['settings']['animatedRange']:>7}{batched:>9}{steel:>7}{glass:>7}"
                     f"{s['avgFps']:>10.1f}{s['low1Fps']:>9.1f}{s['medianMs']:>11.2f}{s['p99Ms']:>9.2f}{s['frames']:>8}")
    gpu = result.get("gpu", {})
    lines.append(f"GPU: {gpu.get('renderer', '?')} ({gpu.get('backend', '?')}), window {result['window']['width']}x"
                 f"{result['window']['height']}, mod {result.get('mod', '?')} {result.get('commit', '')}")
    return lines


def parser():
    ap = argparse.ArgumentParser(description="Client FPS bench (#223); see docs/BENCH.md.")
    ap.add_argument("--extra", nargs="*", default=[], help="more libs/ jar prefixes to load, e.g. jei")
    ap.add_argument("--timeout", type=int, default=1200, help="seconds for the whole run")
    ap.add_argument("--stall", type=int, default=240, help="seconds the log may stay unchanged")
    ap.add_argument("--java-home")
    ap.add_argument("--root", help="DA checkout to run (default: the one holding this script)")
    ap.add_argument("--dry-run", action="store_true", help="check libs/ and print the command, start nothing")
    ap.add_argument("--shots", action="store_true", help="#359: side-by-side shots of GPU steel on / off and their pixel diff")
    ap.add_argument("--smoke", action="store_true", help="#384: only the client smoke run (title screen, a world, back), no bench")
    ap.add_argument("--no-smoke", action="store_true", help="#384: skip the smoke run and its checks before the bench")
    ap.add_argument("--self-test", action="store_true")
    return ap


def main():
    a = parser().parse_args()
    if a.self_test:
        return self_test()
    if a.smoke and (a.no_smoke or a.shots):
        print("--smoke runs only the smoke run: it goes with neither --no-smoke nor --shots.")
        return 2
    root = os.path.abspath(a.root) if a.root else os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    game = os.path.join(root, "run", "client")
    jars = []
    patterns = rce.MODS + [e + "*.jar" for e in a.extra]
    for pattern in patterns:
        found = glob.glob(os.path.join(root, "libs", pattern))
        if not found:
            print(f"libs/ has no {pattern}: copy libs/ in first.")
            return 2
        jars += found
    commit = git_commit(root)
    gradlew = os.path.join(root, "gradlew.bat" if os.name == "nt" else "gradlew")
    if a.dry_run:
        print("Mods:", ", ".join(os.path.basename(j) for j in jars))
        print("Would run:", gradlew, " ".join(args(a, commit)))
        print("Result in:", os.path.join(root, "run", "client", "logs") if a.smoke else os.path.join(root, BENCH_DIR))
        return 0
    if rce.game_running():
        print("A Minecraft client is running (the owner's game or another dev client): close it first.")
        return 2
    mods = os.path.join(game, "mods")
    os.makedirs(mods, exist_ok=True)
    removed = rce.install_mods(mods, patterns, jars)
    if removed:
        print("Removed old mod jars from run/client/mods:", ", ".join(removed))
    options = os.path.join(game, "options.txt")
    options_before = open(options, "rb").read() if os.path.exists(options) else None
    env = rce.child_env(False, a.java_home, os.environ)
    try:
        return run(a, root, game, gradlew, commit, env)
    finally:
        if options_before is not None:  # the owner's options exactly as they were, also after a kill
            with open(options, "wb") as f:
                f.write(options_before)


def args(a, commit):
    """The runClient arguments for these options."""
    return gradle_args(commit, a.shots, smoke=not a.no_smoke, bench=not a.smoke)


def run(a, root, game, gradlew, commit, env):
    log = os.path.join(game, "logs", "latest.log")
    started = time.time()
    proc = subprocess.Popen([gradlew] + args(a, commit), cwd=root, env=env)
    size, moved, seen, log_seen, reason = -1, time.time(), 0, False, None
    while proc.poll() is None:
        time.sleep(5)
        now = time.time()
        if os.path.exists(log) and os.path.getmtime(log) >= started:
            if not log_seen:
                log_seen, moved = True, now
            with open(log, encoding="utf-8", errors="replace") as f:
                lines = f.read().splitlines()
            for line in lines[seen:]:
                for mark in ("FPS bench: ", "Client smoke: "):
                    if mark in line:
                        print(line.strip()[line.find(mark):][:200])
                if rce.classify(line) or "FPS bench failed" in line:
                    reason = "log: " + line.strip()[:200]
                    break
            seen = len(lines)
            cur = os.path.getsize(log)
            if cur != size:
                size, moved = cur, now
        if reason is None and rce.stalled(now, started, moved, log_seen, a.stall):
            reason = f"log unchanged for {a.stall} s (stuck)"
        if reason is None and now - started > a.timeout:
            reason = f"over {a.timeout} s"
        if reason:
            print("Stopping the dev client:", reason)
            rce.kill_tree(proc)
            break
    proc.wait()
    took = int(time.time() - started)
    problems = [] if a.no_smoke else rce.smoke_problems(rce.read_log(log, started), rce.new_crash_files(game, started),
                                                        None if reason else proc.returncode, need_passed=not reason)
    for p in problems:
        print("Smoke check (#384):", p)
    if reason:
        print(f"FAILED after {took} s. See run/client/logs/latest.log.")
        return 1
    if problems:
        print(f"FAILED: the client smoke checks found {len(problems)} problem(s). See run/client/logs/latest.log.")
        return 1
    if a.smoke:
        print(f"Client smoke OK in {took} s.")
        return 0
    if a.shots:
        return shot_results(root, started, took)
    found = new_results(os.path.join(root, BENCH_DIR), started)
    if not found:
        print(f"FAILED: the game quit after {took} s but wrote no result in {BENCH_DIR}.")
        return 1
    result = json.load(open(found[-1], encoding="utf-8"))
    print("\n".join(table(result)))
    print("Result:", found[-1])
    if not result.get("complete"):
        print("FAILED: the bench stopped before its last step.")
        return 1
    print(f"OK in {took} s.")
    return 0


def shot_results(root, started, took):
    """#359: the shot run's list (the in-game check per shot) and the pixel diffs."""
    found = [f for f in glob.glob(os.path.join(root, BENCH_DIR, "shots-*.json")) if os.path.getmtime(f) >= started]
    if not found:
        print(f"FAILED: the game quit after {took} s but wrote no shot list in {BENCH_DIR}.")
        return 1
    result = json.load(open(sorted(found, key=os.path.getmtime)[-1], encoding="utf-8"))
    for s in result.get("shots", []):
        print(f"{s['name']:<18} GPU steel {s['gpuSteel']}, GPU glass {s['gpuGlass']}: check {s.get('check')}")
    print("\n".join(compare_shots(os.path.join(root, SHOT_DIR))))
    if not result.get("complete"):
        print("FAILED: the shot run stopped before its last shot.")
        return 1
    print(f"OK in {took} s.")
    return 0


def self_test():
    assert gradle_args("abc1234") == ["runClient", "--no-daemon", "-q", "-Pbench", "-Psmoke", "-Pbench_commit=abc1234"]
    assert gradle_args("", smoke=False) == ["runClient", "--no-daemon", "-q", "-Pbench"]
    assert gradle_args("abc", True) == ["runClient", "--no-daemon", "-q", "-Pbench", "-Pbench_shots", "-Psmoke", "-Pbench_commit=abc"]
    assert parser().parse_args(["--shots"]).shots is True
    # #384: the smoke run goes first by default; --no-smoke skips it; --smoke is the smoke run alone
    assert args(parser().parse_args([]), "c") == ["runClient", "--no-daemon", "-q", "-Pbench", "-Psmoke", "-Pbench_commit=c"]
    assert args(parser().parse_args(["--no-smoke"]), "c") == ["runClient", "--no-daemon", "-q", "-Pbench", "-Pbench_commit=c"]
    assert args(parser().parse_args(["--smoke"]), "c") == ["runClient", "--no-daemon", "-q", "-Psmoke"]
    assert args(parser().parse_args(["--shots", "--no-smoke"]), "") == ["runClient", "--no-daemon", "-q", "-Pbench", "-Pbench_shots"]
    assert rce.classify("[Render thread/INFO] [DraconicAscension/]: Client smoke: passed") is None
    # #359: the pixel diff
    img = (2, 1, [(10, 20, 30, 255), (40, 50, 60, 255)])
    assert diff_pixels(img, img)[:2] == (0, 0)
    r = diff_pixels(img, (2, 1, [(10, 20, 30, 255), (40, 53, 60, 255)]))
    assert r[:2] == (1, 3) and r[2][1] == (255, 0, 0, 255) and r[2][0] == (3, 6, 10, 255)
    assert diff_pixels(img, (1, 1, [(0, 0, 0, 255)])) is None
    assert parser().parse_args([]).dry_run is False and parser().parse_args(["--dry-run"]).dry_run is True
    assert parser().parse_args([]).timeout == 1200 and parser().parse_args([]).stall == 240
    sample = {"steps": [{"name": "crystals_200_far", "crystals": 200, "settings": {"animatedRange": 0}, "avgFps": 143.456,
                         "low1Fps": 88.1, "medianMs": 6.91, "p99Ms": 11.2, "frames": 4300}],
              "gpu": {"renderer": "Some GPU", "backend": "OpenGL"}, "window": {"width": 1600, "height": 900},
              "mod": "1.10.0", "commit": "abc1234"}
    lines = table(sample)
    assert lines[1].split() == ["crystals_200_far", "200", "?", "?", "0", "?", "?", "?", "143.5", "88.1", "6.91", "11.20", "4300"], lines[1]
    sample["steps"][0]["settings"]["batchedDraws"] = False
    assert table(sample)[1].split()[5] == "off"
    sample["steps"][0]["settings"].update(gpuSteel=False, gpuGlass=True)  # #359
    assert table(sample)[1].split()[6:8] == ["cpu", "gpu"]
    # #365: real crystals and Decorative still/animated; an older result has no decorativeStill
    sample["steps"][0]["kinds"] = {"rift": 50, "field": 50, "solar": 50, "decorative": 50}
    sample["steps"][0]["decorativeSpinning"] = 25
    assert table(sample)[1].split()[2:4] == ["150", "25/25"]
    sample["steps"][0].update(kinds={"rift": 0, "field": 0, "solar": 0, "decorative": 200}, decorativeSpinning=0, decorativeStill=200)
    assert table(sample)[1].split()[2:4] == ["0", "200/0"]
    assert "1600x900" in lines[-1] and "abc1234" in lines[-1]
    assert rce.classify("[Render thread/INFO] FPS bench: step 2 of 5") is None
    print("self-test OK")
    return 0


if __name__ == "__main__":
    sys.exit(main())
