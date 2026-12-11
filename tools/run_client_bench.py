"""Run the client FPS bench (#223) in the dev client, with the same watchdog as the screen export.

    python tools/run_client_bench.py                # the whole bench (about 5 minutes once the game is up)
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
Set JAVA_HOME to JDK 25 first, or pass --java-home.
"""
import argparse, glob, json, os, shutil, subprocess, sys, time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import run_client_export as rce  # noqa: E402  (shared watchdog rules)

BENCH_DIR = os.path.join("run", "client", "bench")


def gradle_args(commit):
    """The runClient arguments of a bench run."""
    args = ["runClient", "--no-daemon", "-q", "-Pbench"]
    if commit:
        args.append("-Pbench_commit=" + commit)
    return args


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
    lines = [f"{'step':<28}{'crystals':>9}{'real':>6}{'deco s/a':>10}{'range':>7}{'batched':>9}{'avg FPS':>10}{'1% low':>9}"
             f"{'median ms':>11}{'p99 ms':>9}{'frames':>8}"]
    for s in result.get("steps", []):
        batched = {True: "on", False: "off"}.get(s["settings"].get("batchedDraws"), "?")  # #260; "?" in older results
        real, deco = split(s)
        lines.append(f"{s['name']:<28}{s['crystals']:>9}{real:>6}{deco:>10}{s['settings']['animatedRange']:>7}{batched:>9}"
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
    ap.add_argument("--self-test", action="store_true")
    return ap


def main():
    a = parser().parse_args()
    if a.self_test:
        return self_test()
    root = os.path.abspath(a.root) if a.root else os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    game = os.path.join(root, "run", "client")
    jars = []
    for pattern in rce.MODS + [e + "*.jar" for e in a.extra]:
        found = glob.glob(os.path.join(root, "libs", pattern))
        if not found:
            print(f"libs/ has no {pattern}: copy libs/ in first.")
            return 2
        jars += found
    commit = git_commit(root)
    gradlew = os.path.join(root, "gradlew.bat" if os.name == "nt" else "gradlew")
    if a.dry_run:
        print("Mods:", ", ".join(os.path.basename(j) for j in jars))
        print("Would run:", gradlew, " ".join(gradle_args(commit)))
        print("Result in:", os.path.join(root, BENCH_DIR))
        return 0
    if rce.game_running():
        print("A Minecraft client is running (the owner's game or another dev client): close it first.")
        return 2
    mods = os.path.join(game, "mods")
    os.makedirs(mods, exist_ok=True)
    for jar in jars:
        shutil.copy2(jar, mods)
    options = os.path.join(game, "options.txt")
    options_before = open(options, "rb").read() if os.path.exists(options) else None
    env = rce.child_env(False, a.java_home, os.environ)
    try:
        return run(a, root, game, gradlew, commit, env)
    finally:
        if options_before is not None:  # the owner's options exactly as they were, also after a kill
            with open(options, "wb") as f:
                f.write(options_before)


def run(a, root, game, gradlew, commit, env):
    log = os.path.join(game, "logs", "latest.log")
    started = time.time()
    proc = subprocess.Popen([gradlew] + gradle_args(commit), cwd=root, env=env)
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
                if "FPS bench: " in line:
                    print(line.strip()[line.find("FPS bench: "):][:200])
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
    if reason:
        print(f"FAILED after {took} s. See run/client/logs/latest.log.")
        return 1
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


def self_test():
    assert gradle_args("abc1234") == ["runClient", "--no-daemon", "-q", "-Pbench", "-Pbench_commit=abc1234"]
    assert gradle_args("") == ["runClient", "--no-daemon", "-q", "-Pbench"]
    assert parser().parse_args([]).dry_run is False and parser().parse_args(["--dry-run"]).dry_run is True
    assert parser().parse_args([]).timeout == 1200 and parser().parse_args([]).stall == 240
    sample = {"steps": [{"name": "crystals_200_far", "crystals": 200, "settings": {"animatedRange": 0}, "avgFps": 143.456,
                         "low1Fps": 88.1, "medianMs": 6.91, "p99Ms": 11.2, "frames": 4300}],
              "gpu": {"renderer": "Some GPU", "backend": "OpenGL"}, "window": {"width": 1600, "height": 900},
              "mod": "1.10.0", "commit": "abc1234"}
    lines = table(sample)
    assert lines[1].split() == ["crystals_200_far", "200", "?", "?", "0", "?", "143.5", "88.1", "6.91", "11.20", "4300"], lines[1]
    sample["steps"][0]["settings"]["batchedDraws"] = False
    assert table(sample)[1].split()[5] == "off"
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
