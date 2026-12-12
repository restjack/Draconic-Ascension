"""Run the dedicated-server tick check (#382): 200 of each heavy DA block kind, MSPT per kind, no player needed.

    python tools/run_server_bench.py                     # every server kind (about 20 minutes once the server is up)
    python tools/run_server_bench.py --only weave,pipes  # some kinds (the empty baseline always runs first)
    python tools/run_server_bench.py --dry-run           # check libs/ and print the command; starts nothing
    python tools/run_server_bench.py --self-test

What it does (docs/BENCH.md, "Per-kind check (#382)"):
1. Copies the mods a dedicated server needs (Draconic Evolution, Brandon's Core, CodeChicken Lib, Quack) from libs/ into
   run/server/mods/.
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


def launcher(gradlew):
    """How to start gradlew: itself, or through bash where the checkout lost its run bit (Linux)."""
    if os.name == "nt" or os.access(gradlew, os.X_OK):
        return [gradlew]
    return ["bash", gradlew]


def gradle_args(kinds, commit):
    args = ["runServer", "--no-daemon", "-q", "-Pserver_bench=" + kinds]
    if commit:
        args.append("-Pbench_commit=" + commit)
    return args


def table(result):
    """The server result as text lines, one per kind."""
    lines = [f"{'kind':<26}{'units':>6}{'blocks':>8}{'in place':>9}{'avg ms':>9}{'median':>8}{'p95':>8}{'max':>8}"]
    for k in result.get("kinds", []):
        lines.append(f"{k['name']:<26}{k['units']:>6}{k['blocks']:>8}{k['blocksInPlace']:>9}{k['avgMspt']:>9.2f}{k['medianMspt']:>8.2f}"
                     f"{k['p95Mspt']:>8.2f}{k['maxMspt']:>8.2f}")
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
    ap.add_argument("--self-test", action="store_true")
    return ap


def main():
    a = parser().parse_args()
    if a.self_test:
        return self_test()
    root = os.path.abspath(a.root) if a.root else os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    code, _result, _path = run_bench(root, a.only, a.timeout, a.stall, a.java_home, a.dry_run)
    return code


def run_bench(root, only, timeout=2700, stall=240, java_home=None, dry_run=False):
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
    args = gradle_args(kinds, commit)
    if dry_run:
        print("Server mods:", ", ".join(os.path.basename(j) for j in jars))
        print("Would run:", gradlew, " ".join(args))
        print("Result in:", os.path.join(root, BENCH_DIR))
        return 0, None, None
    game = os.path.join(root, SERVER_DIR)
    mods = os.path.join(game, "mods")
    os.makedirs(mods, exist_ok=True)
    removed = rce.install_mods(mods, SERVER_MODS, jars)
    if removed:
        print("Removed old mod jars from run/server/mods:", ", ".join(removed))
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
    text = server_properties("#Minecraft server properties\nmotd=A Minecraft Server\nlevel-name=world\nserver-port=25565\n")
    assert "motd=A Minecraft Server" in text and "level-name=" + WORLD in text and "server-port=" + PORT in text, text
    assert "level-type=minecraft\\:flat" in text and "pause-when-empty-seconds=0" in text and text.count("level-name=") == 1
    assert server_properties(None).startswith("level-name=" + WORLD)
    assert gradle_args("all", "abc") == ["runServer", "--no-daemon", "-q", "-Pserver_bench=all", "-Pbench_commit=abc"]
    assert gradle_args("weave", "") == ["runServer", "--no-daemon", "-q", "-Pserver_bench=weave"]
    sample = {"kinds": [{"name": "weave", "units": 200, "blocks": 304, "blocksInPlace": 304, "avgMspt": 1.234, "medianMspt": 1.1,
                         "p95Mspt": 2.5, "maxMspt": 9.0}], "java": "25", "cpus": 8, "maxMemoryMb": 4096, "mod": "1.10.0", "commit": "abc"}
    lines = table(sample)
    assert lines[1].split() == ["weave", "200", "304", "304", "1.23", "1.10", "2.50", "9.00"], lines[1]
    assert "8 CPUs" in lines[-1] and "abc" in lines[-1]
    assert parser().parse_args([]).timeout == 2700
    print("self-test OK")
    return 0


if __name__ == "__main__":
    sys.exit(main())
