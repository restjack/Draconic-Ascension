"""Run the dev client for a screen / shape export with a watchdog, so a stuck game never hangs a session.

    python tools/run_client_export.py                       # every screen
    python tools/run_client_export.py --only light_shape rift_
    python tools/run_client_export.py --shapes --timeout 900
    python tools/run_client_export.py --self-test

What it does (docs/EXPORTS.md):
1. Refuses to start while another Minecraft client runs (the owner's javaw or a dev java): never two at once.
2. Copies the mods DA needs at run time from libs/ into run/client/mods/ (runClient loads nothing from libs/ itself).
3. Writes the request file(s), starts `gradlew runClient`, and watches run/client/logs/latest.log.
4. Kills the client (whole process tree) and exits non-zero when the log shows a load error or crash, when the log
   stops moving for --stall seconds, or after --timeout seconds. Exit 0 only if the game quit by itself and the
   request file is gone (the export ran).
Set JAVA_HOME to JDK 25 first, or pass --java-home.
"""
import argparse, glob, os, shutil, subprocess, sys, time

# Jars from libs/ the dev client loads. JEI stays out by default (--extra jei to add it).
MODS = ["Draconic-Evolution-*.jar", "BrandonsCore-*.jar", "codechickenlib-*.jar", "Quack-*.jar", "Jade-*.jar"]
FAIL_EXACT = ["Error loading mods", "Missing or unsupported mandatory dependencies", "Crash report saved",
              "---- Minecraft Crash Report ----", "Exception in thread \"Render thread\"", "export failed"]


def classify(line):
    """'fail' for a line that means the run cannot finish, else None."""
    if any(s in line for s in FAIL_EXACT):
        return "fail"
    if "requires" in line and "is not installed" in line:
        return "fail"
    return None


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


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--only", nargs="*", default=[], help="name prefixes to export (default: all)")
    ap.add_argument("--shapes", action="store_true", help="shape export too")
    ap.add_argument("--extra", nargs="*", default=[], help="more libs/ jar prefixes to load, e.g. jei")
    ap.add_argument("--timeout", type=int, default=1200, help="seconds for the whole run")
    ap.add_argument("--stall", type=int, default=240, help="seconds the log may stay unchanged")
    ap.add_argument("--java-home")
    ap.add_argument("--root", help="DA checkout to run (default: the one holding this script)")
    ap.add_argument("--self-test", action="store_true")
    a = ap.parse_args()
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
    for pattern in MODS + [e + "*.jar" for e in a.extra]:
        found = glob.glob(os.path.join(root, "libs", pattern))
        if not found:
            print(f"libs/ has no {pattern}: copy libs/ in first.")
            return 2
        for jar in found:
            shutil.copy2(jar, mods)

    request = os.path.join(game, "screen-export.request")
    with open(request, "w") as f:
        f.write("\n".join(a.only))
    if a.shapes:
        open(os.path.join(game, "shape-export.request"), "w").close()

    env = dict(os.environ)
    if a.java_home:
        env["JAVA_HOME"] = a.java_home
    gradlew = os.path.join(root, "gradlew.bat" if os.name == "nt" else "gradlew")
    log = os.path.join(game, "logs", "latest.log")
    started = time.time()
    proc = subprocess.Popen([gradlew, "runClient", "--no-daemon", "-q"], cwd=root, env=env)
    size, moved, seen = -1, time.time(), 0
    reason = None
    shot_errors = []  # one shot failing doesn't stop the export: listed at the end
    while proc.poll() is None:
        time.sleep(5)
        now = time.time()
        if os.path.exists(log) and os.path.getmtime(log) >= started:
            with open(log, encoding="utf-8", errors="replace") as f:
                lines = f.read().splitlines()
            for line in lines[seen:]:
                if " export: " in line and "failed" in line:
                    shot_errors.append(line.strip()[:200])
                if classify(line):
                    reason = "log: " + line.strip()[:200]
                    break
            seen = len(lines)
            cur = os.path.getsize(log)
            if cur != size:
                size, moved = cur, now
        else:
            moved = max(moved, started)  # still building: the stall clock starts with the log
        if reason is None and now - moved > a.stall and now - started > a.stall:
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
    if reason:
        print(f"FAILED after {took} s. See run/client/logs/latest.log.")
        return 1
    if os.path.exists(request):
        print(f"FAILED: the game quit after {took} s but the export did not run (request file still there).")
        return 1
    print(f"OK in {took} s. Pictures in run/client/screen-export/.")
    return 0


def self_test():
    assert classify("[main/ERROR] Error loading mods") == "fail"
    assert classify("Mod draconicascension requires brandonscore any. Currently, brandonscore is not installed") == "fail"
    assert classify("[Render thread/INFO] Screen export: 12 / 80 rift_crystal") is None
    assert classify("[Render thread/ERROR] Screen export failed at rift_vault") == "fail"
    assert classify("Requires restart") is None
    assert classify("[Render thread/ERROR] Screen export: rift_vault failed") is None  # one shot: keep going
    print("self-test OK")
    return 0


if __name__ == "__main__":
    sys.exit(main())
