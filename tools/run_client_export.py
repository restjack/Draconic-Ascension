"""Run the dev client for a screen / shape export with a watchdog, so a stuck game never hangs a session.

    python tools/run_client_export.py                       # every screen
    python tools/run_client_export.py --only light_shape rift_
    python tools/run_client_export.py --shapes --timeout 900
    python tools/run_client_export.py --hidden              # window hidden: keep working meanwhile (#274)
    python tools/run_client_export.py --hang --stall 30     # dev: hang on purpose, the watchdog must stop it (#282)
    python tools/run_client_export.py --self-test

What it does (docs/EXPORTS.md):
1. Refuses to start while another Minecraft client runs (the owner's javaw or a dev java): never two at once.
2. Copies the mods DA needs at run time from libs/ into run/client/mods/ (runClient loads nothing from libs/ itself).
3. Writes the request file(s), starts `gradlew runClient`, and watches run/client/logs/latest.log.
4. Kills the client (whole process tree) and exits non-zero when the log shows a load error or crash, when the log
   stops moving for --stall seconds, or after --timeout seconds. Exit 0 only if the game quit by itself and the
   request file is gone (the export ran).
5. --hidden (opt-in, #274): sets DA_EXPORT_HIDDEN=1 for the client, which hides its window right after it is made
   and draws the shots at 1280x720 offscreen, and turns FML's early loading window off for this run only
   (run/client/config/fml.toml, put back afterwards), because mod code cannot hide that one. Without --hidden the
   run is the same as before.
6. --hang (dev only, #282): sets DA_EXPORT_HANG=1, so the screen export stops on purpose before its first shot. With
   --stall 30 the watchdog must kill the game about 30 s later and the script exits 1 ("log unchanged"). The stall clock
   starts when the run's log first appears, so a slow Gradle start is not taken for a stall.
7. The client smoke checks (#384, on unless --no-smoke): after the game quits, the run also fails on a new crash report
   (run/client/crash-reports/) or JVM crash file (hs_err_pid*.log), a non-zero exit of the game, or an ERROR / FATAL log
   line from DA (its logger, or a message or stack trace naming draconicascension). One failed shot is not counted
   here: it is listed as a shot error, as before. tools/run_client_bench.py --smoke uses the same checks.
8. Shot errors (#410): the export goes on past a failed shot, but the run then exits 1 ("FAILED: N shot error(s)").
Set JAVA_HOME to JDK 25 first, or pass --java-home.
"""
import argparse, glob, os, re, shutil, subprocess, sys, time

# Jars from libs/ the dev client loads. JEI stays out by default (--extra jei to add it).
MODS = ["Draconic-Evolution-*.jar", "BrandonsCore-*.jar", "codechickenlib-*.jar", "Quack-*.jar", "Jade-*.jar"]
HIDDEN_ENV = "DA_EXPORT_HIDDEN"  # read by ExportWindow / HiddenExportWindow in the mod
HANG_ENV = "DA_EXPORT_HANG"  # read by ExportWindow / ScreenExport: hang on purpose, a watchdog test (#282)
# #384: the client smoke checks, shared with tools/run_client_bench.py
DA_NAME = "draconicascension"  # DA's mod id; its logger is "DraconicAscension", its package dev.restjack.draconicascension
LEVEL_RE = re.compile(r"/(ERROR|FATAL)\]")
SMOKE_PASSED = "Client smoke: passed"  # SmokePlan.PASSED in the mod
FAIL_EXACT = ["Error loading mods", "Missing or unsupported mandatory dependencies", "Crash report saved",
              "---- Minecraft Crash Report ----", "Exception in thread \"Render thread\"", "export failed"]


def classify(line):
    """'fail' for a line that means the run cannot finish, else None."""
    if any(s in line for s in FAIL_EXACT):
        return "fail"
    if "requires" in line and "is not installed" in line:
        return "fail"
    return None


def da_errors(lines, skip=None):
    """#384: the ERROR / FATAL lines of a client log that come from DA: from its logger, naming the mod in the message, or
    with a stack trace (the lines after it that don't start with "[") through a DA class. skip(line) True drops a line
    the caller already reports another way."""
    out, i = [], 0
    while i < len(lines):
        line = lines[i]
        j = i + 1
        while j < len(lines) and not lines[j].startswith("["):
            j += 1
        if LEVEL_RE.search(line) and not (skip and skip(line)):
            if DA_NAME in line.lower() or any(DA_NAME in t for t in lines[i + 1:j]):
                out.append(line.strip()[:300])
        i = j
    return out


def install_mods(mods, patterns, jars):
    """Copies jars into run/client/mods, first removing other versions there of the same mods (#389), so the dev client
    never loads two Brandon's Core or DE jars. Only files matching patterns are touched; other mods stay."""
    keep = {os.path.basename(j) for j in jars}
    removed = []
    for pattern in patterns:
        for old in glob.glob(os.path.join(mods, pattern)):
            if os.path.basename(old) not in keep:
                os.remove(old)
                removed.append(os.path.basename(old))
    for jar in jars:
        shutil.copy2(jar, mods)
    return sorted(removed)


def new_crash_files(game, since):
    """#384: crash reports and JVM crash files the run wrote (modified at or after since), oldest first."""
    files = glob.glob(os.path.join(game, "crash-reports", "crash-*.txt")) + glob.glob(os.path.join(game, "hs_err_pid*.log"))
    return sorted((f for f in files if os.path.getmtime(f) >= since), key=os.path.getmtime)


def smoke_problems(lines, crashes, returncode, need_passed=False, skip=None):
    """#384: what the client smoke checks found, as text lines; empty when the run is clean. need_passed: the in-game
    smoke run (-Psmoke) was on, so the log must hold its "passed" line."""
    problems = ["crash file: " + c for c in crashes]
    if returncode:
        problems.append(f"the game exited with code {returncode}")
    problems += ["DA error in the log: " + e for e in da_errors(lines, skip)]
    if need_passed and not any(SMOKE_PASSED in line for line in lines):
        problems.append(f"the smoke run did not finish (no \"{SMOKE_PASSED}\" in the log)")
    return problems


def read_log(log, since):
    """The run's log lines; empty when the log is older than the run (the game never wrote one)."""
    if not os.path.exists(log) or os.path.getmtime(log) < since:
        return []
    with open(log, encoding="utf-8", errors="replace") as f:
        return f.read().splitlines()


def shot_error(line):
    """One failed export shot (listed on its own; the export goes on)."""
    return " export: " in line and "failed" in line


def game_running():
    """True while any Minecraft client runs: the owner's game (javaw) or another dev client (java)."""
    if os.name != "nt":
        return False
    ps = ("Get-CimInstance Win32_Process -Filter \"Name='java.exe' OR Name='javaw.exe'\" | "
          "Where-Object { $_.CommandLine -match 'minecraft|neoforge' -and $_.CommandLine -notmatch 'Gradle(Daemon|WrapperMain|Worker)' } | "
          "Measure-Object | Select-Object -ExpandProperty Count")
    out = subprocess.run(["powershell", "-NoProfile", "-Command", ps], capture_output=True, text=True).stdout.strip()
    return out not in ("", "0")


def kill_tree(proc):
    if proc.poll() is not None:
        return
    if os.name == "nt":
        subprocess.run(["taskkill", "/T", "/F", "/PID", str(proc.pid)], capture_output=True)
    else:
        proc.kill()


def early_window_off(text):
    """fml.toml text with FML's early loading window off; text is None when the file does not exist yet."""
    line = "earlyWindowControl = false"
    if text is None:
        return line + "\n"
    if re.search(r"(?m)^\s*earlyWindowControl\s*=", text):
        return re.sub(r"(?m)^\s*earlyWindowControl\s*=.*$", line, text)
    return text + ("" if text.endswith("\n") or text == "" else "\n") + line + "\n"


def child_env(hidden, java_home, base, hang=False):
    """Environment for gradlew runClient: JAVA_HOME if given, the hidden flag only with --hidden, the hang flag only
    with --hang."""
    env = dict(base)
    env.pop(HIDDEN_ENV, None)  # a stray variable never turns a visible run hidden
    env.pop(HANG_ENV, None)  # nor makes a run hang
    if java_home:
        env["JAVA_HOME"] = java_home
    if hidden:
        env[HIDDEN_ENV] = "1"
    if hang:
        env[HANG_ENV] = "1"
    return env


def stalled(now, started, moved, log_seen, stall):
    """True when the run's log has stood still for stall seconds. Before the log first appears (Gradle still starting)
    it is never a stall; --timeout covers that part."""
    return log_seen and now - moved > stall and now - started > stall


def parser():
    ap = argparse.ArgumentParser()
    ap.add_argument("--only", nargs="*", default=[], help="name prefixes to export (default: all)")
    ap.add_argument("--shapes", action="store_true", help="shape export too")
    ap.add_argument("--extra", nargs="*", default=[], help="more libs/ jar prefixes to load, e.g. jei")
    ap.add_argument("--timeout", type=int, default=1200, help="seconds for the whole run")
    ap.add_argument("--stall", type=int, default=240, help="seconds the log may stay unchanged")
    ap.add_argument("--java-home")
    ap.add_argument("--root", help="DA checkout to run (default: the one holding this script)")
    ap.add_argument("--hidden", action="store_true",
                    help="keep the game window hidden (no focus steal); shots still 1280x720 (#274)")
    ap.add_argument("--hang", action="store_true",
                    help="dev only: the export hangs on purpose, to show the watchdog stops it (use with --stall 30) (#282)")
    ap.add_argument("--no-smoke", action="store_true",
                    help="skip the client smoke checks (#384): crash files, the exit code and DA errors in the log")
    ap.add_argument("--self-test", action="store_true")
    return ap


def main():
    a = parser().parse_args()
    if a.self_test:
        return self_test()

    root = os.path.abspath(a.root) if a.root else os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    if game_running():
        print("A Minecraft client is running (the owner's game or another dev client): close it first.")
        return 2
    game = os.path.join(root, "run", "client")
    mods = os.path.join(game, "mods")
    os.makedirs(mods, exist_ok=True)
    # A fresh run/client shows first-start screens that block the export: reuse this checkout's options.txt.
    here = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "run", "client", "options.txt")
    if not os.path.exists(os.path.join(game, "options.txt")) and os.path.exists(here):
        shutil.copy2(here, game)
    patterns = MODS + [e + "*.jar" for e in a.extra]
    jars = []
    for pattern in patterns:
        found = glob.glob(os.path.join(root, "libs", pattern))
        if not found:
            print(f"libs/ has no {pattern}: copy libs/ in first.")
            return 2
        jars += found
    removed = install_mods(mods, patterns, jars)
    if removed:
        print("Removed old mod jars from run/client/mods:", ", ".join(removed))

    request = os.path.join(game, "screen-export.request")
    with open(request, "w") as f:
        f.write("\n".join(a.only))
    if a.shapes:
        open(os.path.join(game, "shape-export.request"), "w").close()

    env = child_env(a.hidden, a.java_home, os.environ, a.hang)
    fml = os.path.join(game, "config", "fml.toml")
    fml_before = None
    if a.hidden:
        fml_before = open(fml, encoding="utf-8").read() if os.path.exists(fml) else None
        os.makedirs(os.path.dirname(fml), exist_ok=True)
        with open(fml, "w", encoding="utf-8") as f:
            f.write(early_window_off(fml_before))
    try:
        return run(a, root, game, request, env)
    finally:
        if a.hidden:  # put fml.toml back as it was, also after a kill
            if fml_before is None:
                if os.path.exists(fml):
                    os.remove(fml)
            else:
                with open(fml, "w", encoding="utf-8") as f:
                    f.write(fml_before)


def run(a, root, game, request, env):
    """Starts the dev client and watches it (the watchdog). Returns the exit code."""
    gradlew = os.path.join(root, "gradlew.bat" if os.name == "nt" else "gradlew")
    log = os.path.join(game, "logs", "latest.log")
    started = time.time()
    proc = subprocess.Popen([gradlew, "runClient", "--no-daemon", "-q"], cwd=root, env=env)
    size, moved, seen, log_seen = -1, time.time(), 0, False
    reason = None
    shot_errors = []  # one shot failing doesn't stop the export: listed at the end
    while proc.poll() is None:
        time.sleep(5)
        now = time.time()
        if os.path.exists(log) and os.path.getmtime(log) >= started:
            if not log_seen:
                log_seen, moved = True, now
            with open(log, encoding="utf-8", errors="replace") as f:
                lines = f.read().splitlines()
            for line in lines[seen:]:
                if shot_error(line):
                    shot_errors.append(line.strip()[:200])
                if classify(line):
                    reason = "log: " + line.strip()[:200]
                    break
            seen = len(lines)
            cur = os.path.getsize(log)
            if cur != size:
                size, moved = cur, now
        if reason is None and stalled(now, started, moved, log_seen, a.stall):
            reason = f"log unchanged for {a.stall} s (stuck)"
        if reason is None and now - started > a.timeout:
            reason = f"over {a.timeout} s"
        if reason:
            print("Stopping the dev client:", reason)
            kill_tree(proc)
            break
    proc.wait()
    for e in shot_errors:
        print("Shot error:", e)
    took = int(time.time() - started)
    problems = [] if a.no_smoke else smoke_problems(read_log(log, started), new_crash_files(game, started),
                                                    None if reason else proc.returncode, skip=shot_error)
    for p in problems:
        print("Smoke check (#384):", p)
    if reason:
        print(f"FAILED after {took} s. See run/client/logs/latest.log.")
        return 1
    if problems:
        print(f"FAILED: the client smoke checks found {len(problems)} problem(s) (--no-smoke skips them).")
        return 1
    if os.path.exists(request):
        print(f"FAILED: the game quit after {took} s but the export did not run (request file still there).")
        return 1
    if shot_errors:  # #410: a failed shot fails the run (the other shots are still taken)
        print(f"FAILED: {len(shot_errors)} shot error(s); the other pictures are in run/client/screen-export/.")
        return 1
    print(f"OK in {took} s{' (hidden)' if a.hidden else ''}. Pictures in run/client/screen-export/.")
    return 0


def self_test():
    import tempfile
    with tempfile.TemporaryDirectory() as t:  # #389: old versions of the copied mods go, other mods stay
        libs, mods = os.path.join(t, "libs"), os.path.join(t, "mods")
        os.makedirs(libs)
        os.makedirs(mods)
        for n in ["BrandonsCore-3.2.1+26.1.2-port.7.jar"]:
            open(os.path.join(libs, n), "w").close()
        for n in ["BrandonsCore-3.2.1+26.1.2-port.5.jar", "BrandonsCore-3.2.1+26.1.2-port.7.jar", "spark-1.10.jar"]:
            open(os.path.join(mods, n), "w").close()
        gone = install_mods(mods, ["BrandonsCore-*.jar"], [os.path.join(libs, "BrandonsCore-3.2.1+26.1.2-port.7.jar")])
        assert gone == ["BrandonsCore-3.2.1+26.1.2-port.5.jar"], gone
        assert sorted(os.listdir(mods)) == ["BrandonsCore-3.2.1+26.1.2-port.7.jar", "spark-1.10.jar"], os.listdir(mods)
    assert classify("[main/ERROR] Error loading mods") == "fail"
    assert classify("Mod draconicascension requires brandonscore any. Currently, brandonscore is not installed") == "fail"
    assert classify("[Render thread/INFO] Screen export: 12 / 80 rift_crystal") is None
    assert classify("[Render thread/ERROR] Screen export failed at rift_vault") == "fail"
    assert classify("Requires restart") is None
    assert classify("[Render thread/ERROR] Screen export: rift_vault failed") is None  # one shot: keep going
    # --hidden (#274): opt-in, the visible run stays the default
    assert parser().parse_args([]).hidden is False
    assert parser().parse_args(["--hidden", "--only", "rift_"]).hidden is True
    assert parser().parse_args(["--hidden"]).stall == 240 and parser().parse_args(["--hidden"]).timeout == 1200
    assert HIDDEN_ENV not in child_env(False, None, {"PATH": "x"})
    assert HIDDEN_ENV not in child_env(False, None, {HIDDEN_ENV: "1"})  # stray variable dropped
    assert child_env(True, None, {"PATH": "x"}) == {"PATH": "x", HIDDEN_ENV: "1"}
    assert child_env(False, "/jdk", {})["JAVA_HOME"] == "/jdk"
    # --hang (#282): dev only, off by default, a stray variable dropped
    assert parser().parse_args([]).hang is False
    assert parser().parse_args(["--hang", "--stall", "30"]).hang is True
    assert parser().parse_args(["--hang", "--stall", "30"]).stall == 30
    assert HANG_ENV not in child_env(False, None, {HANG_ENV: "1"})
    assert child_env(False, None, {}, hang=True) == {HANG_ENV: "1"}
    assert child_env(True, None, {}, hang=True) == {HIDDEN_ENV: "1", HANG_ENV: "1"}
    # the stall clock (#282): no stall before the log appears, then after stall s of no change
    assert not stalled(100, 0, 0, False, 30)  # Gradle still starting
    assert not stalled(100, 0, 80, True, 30)  # log moved 20 s ago
    assert stalled(100, 0, 60, True, 30)  # log still for 40 s
    assert not stalled(20, 0, -50, True, 30)  # run younger than stall
    # the client smoke checks (#384)
    log = ["[11Dec2026 10:00:00.000] [Render thread/INFO] [DraconicAscension/]: Client smoke: passed",
           "[11Dec2026 10:00:01.000] [Render thread/ERROR] [DraconicAscension/]: FPS bench: could not write the results",
           "[11Dec2026 10:00:02.000] [Render thread/ERROR] [net.minecraft.client.Minecraft/]: Something else broke",
           "[11Dec2026 10:00:03.000] [Render thread/ERROR] [net.minecraft.client.Minecraft/]: Unreported exception thrown!",
           "java.lang.NullPointerException: Cannot invoke \"net.minecraft.client.multiplayer.ClientLevel.getGameTime()\"",
           "\tat TRANSFORMER/draconicascension@1.10.0/dev.restjack.draconicascension.laserdrill.client.DrillBeams.tick(DrillBeams.java:88)",
           "[11Dec2026 10:00:04.000] [Render thread/WARN] [DraconicAscension/]: FPS bench: the client did not see every block",
           "[11Dec2026 10:00:05.000] [Worker-Main-1/ERROR] [net.minecraft.client.resources.model.ModelManager/]: Missing model draconicascension:block/x",
           "[11Dec2026 10:00:06.000] [Render thread/ERROR] [DraconicAscension/]: Screen export: rift_vault failed"]
    errs = da_errors(log)
    assert len(errs) == 4, errs
    assert "could not write" in errs[0] and "Unreported exception" in errs[1] and "Missing model" in errs[2]
    assert not any("Something else" in e for e in errs)  # another mod's error with no DA class in it
    assert len(da_errors(log, shot_error)) == 3  # the export lists failed shots on its own
    assert da_errors(log[:1] + log[6:7]) == []  # INFO and WARN never count
    assert smoke_problems(log[:1], [], 0, need_passed=True) == []
    assert smoke_problems([], [], 0) == []
    p = smoke_problems(log[:3], ["crash-reports/crash-1.txt"], 1)
    assert p[0] == "crash file: crash-reports/crash-1.txt" and p[1] == "the game exited with code 1" and len(p) == 3, p
    assert "did not finish" in smoke_problems(log[2:3], [], 0, need_passed=True)[0]
    assert smoke_problems([], [], None) == []  # killed by the watchdog: the reason is printed instead
    assert parser().parse_args([]).no_smoke is False and parser().parse_args(["--no-smoke"]).no_smoke is True
    assert early_window_off(None) == "earlyWindowControl = false\n"
    assert early_window_off("a = 1\nearlyWindowControl = true\nb = 2\n") == "a = 1\nearlyWindowControl = false\nb = 2\n"
    assert early_window_off("a = 1") == "a = 1\nearlyWindowControl = false\n"
    assert early_window_off("") == "earlyWindowControl = false\n"
    print("self-test OK")
    return 0


if __name__ == "__main__":
    sys.exit(main())
