"""Run the dedicated-server tick check (#382): 200 of each heavy DA block kind, MSPT per kind, no player needed.

    python tools/run_server_bench.py                     # every server kind (about 20 minutes once the server is up)
    python tools/run_server_bench.py --only weave,pipes  # some kinds (the empty baseline always runs first)
    python tools/run_server_bench.py --dry-run           # check libs/ and print the command; starts nothing
    python tools/run_server_bench.py --restore           # only put back jars a killed run left in run/server/mods-off
    python tools/run_server_bench.py --self-test

What it does (docs/BENCH.md, "Per-kind check (#382)"):
1. Moves every other jar in run/server/mods/ (a dev server's own mods, other versions of DE ...) to run/server/mods-off/
   and copies the mods a dedicated server needs (Draconic Evolution, Brandon's Core, CodeChicken Lib, Quack) from libs/
   into run/server/mods/. Afterwards it moves the others back (also after a timeout, a crash or Ctrl+C; after a hard
   kill the next run, or --restore, puts them back first: run/server/mods-off/.da-bench-moved.json lists them). Jars
   are never deleted; a name already in mods-off stops the run before anything moves.
2. Keeps a copy of run/server/server.properties and puts it back afterwards (also after a kill). For the run it sets a
   flat world of its own (da-bench-server, made new each run), no structures, no empty-server pause, and its own port.
3. Starts `gradlew runServer -Pserver_bench=<kinds> -Pbench_commit=<git HEAD>`: the mod (bench/ServerBench) builds each
   kind (bench/PerfPlan, the same layouts as the client bench), warms up 10 s, records 30 s of tick times, writes
   run/server/bench/server-<date>.json and stops the server.
4. Kills the server on a load error or crash, when its log stops moving for --stall seconds, or after --timeout.
   Exit 0 only when the server stopped by itself and wrote a new, complete result; then it prints the table.
tools/run_client_bench.py --perf runs this after the client part and writes both into one Markdown table.
Set JAVA_HOME to JDK 25 first, or pass --java-home.
"""
import argparse, glob, json, os, re, shutil, subprocess, sys, time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import run_client_export as rce  # noqa: E402  (shared watchdog rules)

SERVER_DIR = os.path.join("run", "server")
BENCH_DIR = os.path.join(SERVER_DIR, "bench")
MODS_OFF = os.path.join(SERVER_DIR, "mods-off")
MARKER = ".da-bench-moved.json"  # in MODS_OFF while jars are moved out: which ones, so a later run can put them back
WORLD = "da-bench-server"
PORT = "25599"  # not the default 25565, so a server the owner runs on this PC is never in the way
# Mods a dedicated server loads (Jade is client-side and stays out)
SERVER_MODS = ["Draconic-Evolution-*.jar", "BrandonsCore-*.jar", "codechickenlib-*.jar", "Quack-*.jar"]
PROPS = {"level-name": WORLD, "level-type": "minecraft\\:flat", "generate-structures": "false", "pause-when-empty-seconds": "0",
         "server-port": PORT, "spawn-protection": "0", "online-mode": "false", "max-players": "1", "view-distance": "10",
         "simulation-distance": "10"}
PLAN = os.path.join("src", "main", "java", "dev", "restjack", "draconicascension", "bench", "PerfPlan.java")
KIND_RE = re.compile(r'(?:\bkind|new Kind)\("([a-z0-9_]+)"')


def plan_kinds(root):
    """[(name, client, server)] in run order, read from bench/PerfPlan.java (each kind is one k.add(...))."""
    with open(os.path.join(root, PLAN), encoding="utf-8") as f:
        text = f.read()
    out = []
    for chunk in text.split("k.add(")[1:]:
        chunk = chunk.split("));")[0]  # this kind's call only
        m = KIND_RE.search(chunk)
        if m:
            client_only = chunk.rstrip().endswith(", true, false")
            out.append((m.group(1), True, not client_only))
    return out


def pick(kinds, only, server):
    """The --only value for the game ("all", or a comma list), checked against the kinds; raises ValueError on an unknown one."""
    names = [n for n, c, s in kinds if (s if server else c)]
    if not only:
        return "all"
    want = [k.strip() for k in ",".join(only).split(",") if k.strip()]
    bad = [k for k in want if k not in names]
    if bad:
        raise ValueError(f"no {'server' if server else 'client'} kind {', '.join(bad)} (kinds: {', '.join(names)})")
    return ",".join(want)


def server_properties(text):
    """server.properties text with the bench's settings (PROPS) set; other lines kept. text None: none yet."""
    lines = [] if text is None else text.splitlines()
    done = set()
    out = []
    for line in lines:
        key = line.split("=", 1)[0].strip()
        if not line.lstrip().startswith("#") and "=" in line and key in PROPS:
            out.append(f"{key}={PROPS[key]}")
            done.add(key)
        else:
            out.append(line)
    out += [f"{k}={v}" for k, v in PROPS.items() if k not in done]
    return "\n".join(out) + "\n"


def move_off(mods, off, keep):
    """#382: moves every jar in mods whose name is not in keep (the bench's own jars) to off, so the server loads only
    DA and the bench's mods; a dev server's mods (another NeoForge's, two DEs ...) wait there. The marker (written
    before the first move) lists them and the bench jars this run adds (added: names in keep not in mods yet), for
    restore(). Returns the moved names. Raises ValueError, moving nothing, when a name is already in off (never
    overwrite a jar) or an earlier run's marker is still there."""
    keep = set(keep)
    names = sorted(n for n in os.listdir(mods) if n.lower().endswith(".jar") and n not in keep and os.path.isfile(os.path.join(mods, n)))
    added = sorted(n for n in keep if not os.path.exists(os.path.join(mods, n)))
    if os.path.exists(os.path.join(off, MARKER)):
        raise ValueError(f"{os.path.join(off, MARKER)} is still there from an earlier run: run with --restore first.")
    if not names:
        return []
    clash = [n for n in names if os.path.exists(os.path.join(off, n))]
    if clash:
        raise ValueError(f"{off} already holds {', '.join(clash)}; the bench never overwrites a jar there. Move or rename "
                         f"those first (they may be the owner's own copies), then run again. Nothing was moved.")
    os.makedirs(off, exist_ok=True)
    with open(os.path.join(off, MARKER), "w", encoding="utf-8", newline="\n") as f:
        json.dump({"moved": names, "added": added}, f, indent=1)
    for n in names:
        os.replace(os.path.join(mods, n), os.path.join(off, n))
    return names


def restore(mods, off):
    """#382: puts back what move_off moved (by its marker in off) and removes the bench jars that run added, so mods is
    as it was. Returns (restored names, problems); the marker stays while there is a problem, so a later run or
    --restore tries again. No marker: nothing to do."""
    marker = os.path.join(off, MARKER)
    if not os.path.exists(marker):
        return [], []
    with open(marker, encoding="utf-8") as f:
        plan = json.load(f)
    restored, problems = [], []
    os.makedirs(mods, exist_ok=True)
    for n in plan.get("added", []):
        try:
            if os.path.exists(os.path.join(mods, n)):
                os.remove(os.path.join(mods, n))  # the bench's own copy from libs/, not one of the moved jars
        except OSError as e:
            problems.append(f"could not remove the bench's {n} from {mods}: {e}")
    for n in plan.get("moved", []):
        src, dst = os.path.join(off, n), os.path.join(mods, n)
        if not os.path.exists(src):
            if os.path.exists(dst):
                restored.append(n)  # already back (a kill during the move, or put back by hand)
            else:
                problems.append(f"{n} is in neither {off} nor {mods}")
            continue
        if os.path.exists(dst):
            problems.append(f"{n} is in both {off} and {mods}; left both, check by hand")
            continue
        try:
            replace_soon(src, dst)
            restored.append(n)
        except OSError as e:
            problems.append(f"could not move {n} back: {e}")
    if not problems:
        os.remove(marker)
    return restored, problems


def replace_soon(src, dst, tries=10):
    """os.replace, tried again for a few seconds: a just-killed server can hold its jars open a moment (Windows)."""
    for i in range(tries):
        try:
            return os.replace(src, dst)
        except PermissionError:
            if i == tries - 1:
                raise
            time.sleep(1)


def report_restore(mods, off, before_run=False):
    """restore() with its messages. Returns False when something could not be put back."""
    restored, problems = restore(mods, off)
    if restored:
        print(("Put back jars an earlier run left in run/server/mods-off: " if before_run else "Moved back to run/server/mods: ")
              + ", ".join(restored))
    for p in problems:
        print("Restore problem:", p)
    if problems:
        print(f"Some jars are still in {off} (listed in {MARKER}); fix the above, then run with --restore.")
    return not problems


def launcher(gradlew):
    """How to start gradlew: itself, or through bash where the checkout lost its run bit (Linux)."""
    if os.name == "nt" or os.access(gradlew, os.X_OK):
        return [gradlew]
    return ["bash", gradlew]


def gradle_args(kinds, commit, jvm_args=None):
    args = ["runServer", "--no-daemon", "-q", "-Pserver_bench=" + kinds]
    if commit:
        args.append("-Pbench_commit=" + commit)
    if jvm_args:
        args.append("-Pbench_jvm_args=" + jvm_args.strip())
    return args


def table(result):
    """The server result as text lines, one per kind."""
    lines = [f"{'kind':<26}{'units':>6}{'blocks':>8}{'in place':>9}{'avg ms':>9}{'median':>8}{'p95':>8}{'max':>8}"]
    for k in result.get("kinds", []):
        lines.append(f"{k['name']:<26}{k['units']:>6}{k['blocks']:>8}{k['blocksInPlace']:>9}{k['avgMspt']:>9.2f}{k['medianMspt']:>8.2f}"
                     f"{k['p95Mspt']:>8.2f}{k['maxMspt']:>8.2f}" + ("  INVALID" if k.get("valid") is False else ""))
    for k in result.get("kinds", []):  # #611: a working-quarry kind where a quarry did too few blocks
        if k.get("valid") is False:
            lines.append(f"INVALID {k['name']}: " + "; ".join(k.get("invalid", [])) + f" (rule: {k.get('rule', '?')})")
    lines.append(f"Server: Java {result.get('java', '?')}, {result.get('cpus', '?')} CPUs, {result.get('maxMemoryMb', '?')} MB, "
                 f"mod {result.get('mod', '?')} {result.get('commit', '')}")
    return lines


def git_commit(root):
    try:
        commit = subprocess.run(["git", "-C", root, "rev-parse", "--short", "HEAD"], capture_output=True, text=True).stdout.strip()
        dirty = subprocess.run(["git", "-C", root, "status", "--porcelain", "--untracked-files=no"], capture_output=True, text=True).stdout.strip()
        return commit + ("-dirty" if commit and dirty else "")
    except OSError:
        return ""


def parser():
    ap = argparse.ArgumentParser(description="Dedicated-server tick check per DA block kind (#382); see docs/BENCH.md.")
    ap.add_argument("--only", nargs="*", default=[], help="kinds to run, e.g. weave,pipes (default: all)")
    ap.add_argument("--timeout", type=int, default=2700, help="seconds for the whole run")
    ap.add_argument("--stall", type=int, default=240, help="seconds the log may stay unchanged")
    ap.add_argument("--java-home")
    ap.add_argument("--root", help="DA checkout to run (default: the one holding this script)")
    ap.add_argument("--dry-run", action="store_true", help="check libs/ and print the command, start nothing")
    ap.add_argument("--restore", action="store_true", help="only put back jars a killed run left in run/server/mods-off")
    ap.add_argument("--jvm-args", help="extra JVM arguments for the bench server; write --jvm-args=VALUE, paths relative to run/server, e.g. --jvm-args=-Xlog:gc*:file=bench/gc.log")
    ap.add_argument("--self-test", action="store_true")
    return ap


def main():
    a = parser().parse_args()
    if a.self_test:
        return self_test()
    root = os.path.abspath(a.root) if a.root else os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    if a.restore:
        off = os.path.join(root, MODS_OFF)
        if not os.path.exists(os.path.join(off, MARKER)):
            print("Nothing to put back: no", os.path.join(MODS_OFF, MARKER))
            return 0
        return 0 if report_restore(os.path.join(root, SERVER_DIR, "mods"), off) else 1
    code, _result, _path = run_bench(root, a.only, a.timeout, a.stall, a.java_home, a.dry_run, a.jvm_args)
    return code


def run_bench(root, only, timeout=2700, stall=240, java_home=None, dry_run=False, jvm_args=None):
    """Runs the server check. Returns (exit code, result dict or None, result path or None)."""
    try:
        kinds = pick(plan_kinds(root), only, server=True)
    except ValueError as e:
        print(e)
        return 2, None, None
    jars = []
    for pattern in SERVER_MODS:
        found = glob.glob(os.path.join(root, "libs", pattern))
        if not found:
            print(f"libs/ has no {pattern}: copy libs/ in first.")
            return 2, None, None
        jars += found
    commit = git_commit(root)
    gradlew = os.path.join(root, "gradlew.bat" if os.name == "nt" else "gradlew")
    args = gradle_args(kinds, commit, jvm_args)
    game = os.path.join(root, SERVER_DIR)
    mods, off = os.path.join(game, "mods"), os.path.join(root, MODS_OFF)
    keep = [os.path.basename(j) for j in jars]
    if dry_run:
        print("Server mods:", ", ".join(keep))
        others = sorted(n for n in os.listdir(mods) if n.lower().endswith(".jar") and n not in keep) if os.path.isdir(mods) else []
        if others:
            print("Would move to run/server/mods-off for the run (and back after):", ", ".join(others))
        print("Would run:", gradlew, " ".join(args))
        print("Result in:", os.path.join(root, BENCH_DIR))
        return 0, None, None
    os.makedirs(mods, exist_ok=True)
    if not report_restore(mods, off, before_run=True):
        return 2, None, None
    try:
        moved = move_off(mods, off, keep)
    except ValueError as e:
        print(e)
        return 2, None, None
    except OSError as e:  # a jar in use (a dev server still running from run/server?): put back what moved, stop
        print("Could not move the other jars out of run/server/mods:", e)
        report_restore(mods, off)
        return 2, None, None
    try:
        if moved:
            print("Moved to run/server/mods-off for the run:", ", ".join(moved))
        removed = rce.install_mods(mods, SERVER_MODS, jars)
        if removed:
            print("Removed old mod jars from run/server/mods:", ", ".join(removed))
        return run_with_props(root, game, gradlew, args, java_home, timeout, stall)
    finally:
        report_restore(mods, off)  # also after a timeout, a crash, a kill of the server or Ctrl+C


def run_with_props(root, game, gradlew, args, java_home, timeout, stall):
    """Sets the bench's server.properties for the run and puts the owner's back afterwards (also after a kill)."""
    props = os.path.join(game, "server.properties")
    before = open(props, "rb").read() if os.path.exists(props) else None
    world = os.path.join(game, WORLD)
    if os.path.isdir(world):
        shutil.rmtree(world)  # the bench's own world, made new each run
    with open(props, "w", encoding="utf-8", newline="\n") as f:
        f.write(server_properties(None if before is None else before.decode("utf-8", errors="replace")))
    env = rce.child_env(False, java_home, os.environ)
    try:
        return watch(root, game, gradlew, args, env, timeout, stall)
    finally:
        if before is None:
            os.remove(props)
        else:
            with open(props, "wb") as f:  # the owner's settings exactly as they were, also after a kill
                f.write(before)


def watch(root, game, gradlew, args, env, timeout, stall):
    log = os.path.join(game, "logs", "latest.log")
    started = time.time()
    print("Starting the dev server (server tick check, #382) ...")
    proc = subprocess.Popen(launcher(gradlew) + args, cwd=root, env=env, stdin=subprocess.DEVNULL)
    try:
        return watch_proc(root, log, started, proc, timeout, stall)
    except BaseException:
        print("Stopping the dev server (interrupted).")
        rce.kill_tree(proc)  # first, so the jars it holds open can be moved back (Windows locks them)
        proc.wait()
        raise


def watch_proc(root, log, started, proc, timeout, stall):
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
                if "Server bench: " in line:
                    print(line.strip()[line.find("Server bench: "):][:200])
                if rce.classify(line) or "Server bench failed" in line:
                    reason = "log: " + line.strip()[:200]
                    break
            seen = len(lines)
            cur = os.path.getsize(log)
            if cur != size:
                size, moved = cur, now
        if reason is None and rce.stalled(now, started, moved, log_seen, stall):
            reason = f"log unchanged for {stall} s (stuck)"
        if reason is None and now - started > timeout:
            reason = f"over {timeout} s"
        if reason:
            print("Stopping the dev server:", reason)
            rce.kill_tree(proc)
            break
    proc.wait()
    took = int(time.time() - started)
    if reason:
        print(f"FAILED after {took} s. See run/server/logs/latest.log.")
        return 1, None, None
    found = sorted((f for f in glob.glob(os.path.join(root, BENCH_DIR, "server-*.json")) if os.path.getmtime(f) >= started),
                   key=os.path.getmtime)
    if not found:
        print(f"FAILED: the server stopped after {took} s but wrote no result in {BENCH_DIR}.")
        return 1, None, None
    with open(found[-1], encoding="utf-8") as f:
        result = json.load(f)
    print("\n".join(table(result)))
    print("Result:", found[-1])
    if not result.get("complete"):
        print("FAILED: the server check stopped before its last kind.")
        return 1, result, found[-1]
    if result.get("valid") is False:  # #611
        print(f"INVALID after {took} s: see the INVALID lines above; the numbers of those kinds mean nothing.")
        return 1, result, found[-1]
    print(f"OK in {took} s.")
    return 0, result, found[-1]


def self_test():
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    kinds = plan_kinds(root)
    names = [k[0] for k in kinds]
    assert names[0] == "baseline" and len(names) == len(set(names)) and len(names) > 20, names
    assert ("lance_beams", True, False) in kinds and ("weave", True, True) in kinds, kinds
    assert pick(kinds, [], True) == "all"
    assert pick(kinds, ["weave,pipes"], True) == "weave,pipes" and pick(kinds, ["weave", "pipes"], False) == "weave,pipes"
    for bad, server in ((["lance_beams"], True), (["nope"], False)):
        try:
            pick(kinds, bad, server)
            raise AssertionError(f"{bad} should be refused")
        except ValueError:
            pass
    assert pick(kinds, ["lance_beams"], False) == "lance_beams"
    assert ("quarries_working", True, True) in kinds and ("quarries_working_light", True, False) in kinds, kinds  # #591
    assert pick(kinds, ["quarries_working"], True) == "quarries_working"
    text = server_properties("#Minecraft server properties\nmotd=A Minecraft Server\nlevel-name=world\nserver-port=25565\n")
    assert "motd=A Minecraft Server" in text and "level-name=" + WORLD in text and "server-port=" + PORT in text, text
    assert "level-type=minecraft\\:flat" in text and "pause-when-empty-seconds=0" in text and text.count("level-name=") == 1
    assert server_properties(None).startswith("level-name=" + WORLD)
    assert gradle_args("all", "abc") == ["runServer", "--no-daemon", "-q", "-Pserver_bench=all", "-Pbench_commit=abc"]
    assert gradle_args("weave", "") == ["runServer", "--no-daemon", "-q", "-Pserver_bench=weave"]
    assert gradle_args("weave", "", " -Xlog:gc -Xmx4g ")[-1] == "-Pbench_jvm_args=-Xlog:gc -Xmx4g"  # #592
    sample = {"kinds": [{"name": "weave", "units": 200, "blocks": 304, "blocksInPlace": 304, "avgMspt": 1.234, "medianMspt": 1.1,
                         "p95Mspt": 2.5, "maxMspt": 9.0}], "java": "25", "cpus": 8, "maxMemoryMb": 4096, "mod": "1.10.0", "commit": "abc"}
    lines = table(sample)
    assert lines[1].split() == ["weave", "200", "304", "304", "1.23", "1.10", "2.50", "9.00"], lines[1]
    assert "8 CPUs" in lines[-1] and "abc" in lines[-1]
    bad = dict(sample["kinds"][0], name="quarries_working", valid=False, invalid=["quarry 2 (a miner, controller at 8 13) did 0 blocks"], rule="r")
    lines = table(dict(sample, kinds=[bad]))  # #611
    assert lines[1].endswith("  INVALID") and lines[2] == "INVALID quarries_working: quarry 2 (a miner, controller at 8 13) did 0 blocks (rule: r)", lines
    assert parser().parse_args([]).timeout == 2700
    assert parser().parse_args(["--restore"]).restore
    self_test_mods()
    print("self-test OK")
    return 0


def self_test_mods():
    """#382: move_off / restore in a temp folder: move and restore, a kill between them, a name clash."""
    import tempfile
    bench = ["Draconic-Evolution-1.jar", "BrandonsCore-1.jar"]

    def setup(tmp, names):
        mods, off = os.path.join(tmp, "mods"), os.path.join(tmp, "mods-off")
        os.makedirs(mods)
        for n in names:
            with open(os.path.join(mods, n), "w") as f:
                f.write(n)
        return mods, off

    def listing(d):
        return sorted(os.listdir(d)) if os.path.isdir(d) else []

    with tempfile.TemporaryDirectory() as tmp:  # move, then restore: the folder exactly as before, contents kept
        own = ["agritech-1.jar", "jei-2.jar", "Draconic-Evolution-0.jar", "notes.txt"]
        mods, off = setup(tmp, own + bench[:1])
        moved = move_off(mods, off, bench)
        assert moved == ["Draconic-Evolution-0.jar", "agritech-1.jar", "jei-2.jar"], moved
        assert listing(mods) == sorted(bench[:1] + ["notes.txt"]), listing(mods)
        assert MARKER in listing(off) and "jei-2.jar" in listing(off)
        for n in bench[1:]:  # the run copies in the bench jar that was missing
            open(os.path.join(mods, n), "w").close()
        restored, problems = restore(mods, off)
        assert problems == [] and sorted(restored) == sorted(moved), (restored, problems)
        assert listing(mods) == sorted(own + bench[:1]), listing(mods)
        assert listing(off) == [], listing(off)
        with open(os.path.join(mods, "jei-2.jar")) as f:
            assert f.read() == "jei-2.jar"
        assert restore(mods, off) == ([], [])  # no marker: nothing to do

    with tempfile.TemporaryDirectory() as tmp:  # only the bench's jars: nothing moves, no marker, nothing removed after
        mods, off = setup(tmp, bench)
        assert move_off(mods, off, bench) == [] and listing(off) == []
        assert restore(mods, off) == ([], []) and listing(mods) == sorted(bench)

    with tempfile.TemporaryDirectory() as tmp:  # restore after a kill: the marker is left, the next start puts back first
        mods, off = setup(tmp, ["ftb-1.jar", "agritech-1.jar"])
        move_off(mods, off, bench)
        for n in bench:
            open(os.path.join(mods, n), "w").close()
        # (the script was killed here: no finally ran)
        try:
            move_off(mods, off, bench)
            raise AssertionError("a leftover marker should stop move_off")
        except ValueError as e:
            assert "--restore" in str(e)
        restored, problems = restore(mods, off)  # what run_bench and --restore do first
        assert problems == [] and sorted(restored) == ["agritech-1.jar", "ftb-1.jar"], (restored, problems)
        assert listing(mods) == ["agritech-1.jar", "ftb-1.jar"] and listing(off) == [], (listing(mods), listing(off))

    with tempfile.TemporaryDirectory() as tmp:  # a kill in the middle of the move: what moved goes back, the rest stays
        mods, off = setup(tmp, ["a-1.jar", "b-1.jar"])
        os.makedirs(off)
        with open(os.path.join(off, MARKER), "w") as f:
            json.dump({"moved": ["a-1.jar", "b-1.jar"], "added": []}, f)
        os.replace(os.path.join(mods, "a-1.jar"), os.path.join(off, "a-1.jar"))
        restored, problems = restore(mods, off)
        assert problems == [] and sorted(restored) == ["a-1.jar", "b-1.jar"] and listing(mods) == ["a-1.jar", "b-1.jar"]

    with tempfile.TemporaryDirectory() as tmp:  # a name already in mods-off: refused, nothing moved or overwritten
        mods, off = setup(tmp, ["jei-2.jar", "ftb-1.jar"])
        os.makedirs(off)
        with open(os.path.join(off, "jei-2.jar"), "w") as f:
            f.write("older copy")
        try:
            move_off(mods, off, bench)
            raise AssertionError("a name clash should be refused")
        except ValueError as e:
            assert "jei-2.jar" in str(e) and "Nothing was moved" in str(e), e
        assert listing(mods) == ["ftb-1.jar", "jei-2.jar"] and listing(off) == ["jei-2.jar"]
        with open(os.path.join(off, "jei-2.jar")) as f:
            assert f.read() == "older copy"

    with tempfile.TemporaryDirectory() as tmp:  # both copies present at restore: left alone, marker kept for --restore
        mods, off = setup(tmp, ["jei-2.jar"])
        move_off(mods, off, bench)
        open(os.path.join(mods, "jei-2.jar"), "w").close()
        restored, problems = restore(mods, off)
        assert restored == [] and len(problems) == 1 and "both" in problems[0], problems
        assert MARKER in listing(off) and "jei-2.jar" in listing(off)


if __name__ == "__main__":
    sys.exit(main())
