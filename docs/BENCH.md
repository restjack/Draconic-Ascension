# Client FPS bench (dev tool, #223)

An automated, repeatable FPS measurement in the dev client: a superflat world, a fixed camera and rings of DA crystals,
measured step by step. It answers whether many crystals in view cost real frames, and so whether #260 (batching the
crystal shader draws) is needed. It needs a real client with a visible window (the owner's PC); the build server has no
display. Like the exports in `docs/EXPORTS.md`, nothing here changes normal play: without the flag the bench code
registers no listener at all.

## How to run it

On the PC, in a DA checkout with `libs/` filled (as for the screen export), JDK 25 in `JAVA_HOME`, no other Minecraft
running:

```
python tools/run_client_bench.py
```

- `--dry-run` checks `libs/` and prints the Gradle command without starting anything; `--self-test` checks the script.
- `--smoke` (#384): only the client smoke run, no bench; `--no-smoke` skips it before the bench. See "Client smoke run (#384)" below.
- `--shots` (#359): side-by-side shots instead of measuring; see "Side-by-side shots (#359)" below.
- `--timeout` (default 1200 s) and `--stall` (default 240 s) work as in `tools/run_client_export.py`, whose watchdog
  rules it shares.
- It takes about 9 minutes once the game is up (13 steps of 10 s warm-up and 30 s recording, plus making the world).
  Don't touch the game while it runs, and keep its window visible and not minimised: a hidden or minimised window is
  throttled, so there is no hidden mode.
- At the end it prints a table and the result file's path. Exit 0 only when the game quit by itself and wrote a
  complete result.

By hand, without the script: `gradlew runClient -Pbench` (add `-Pbench_commit=<hash>` to record the commit). The flag
sets the system property `draconicascension.bench=true` for the client run.

## What it does

1. At the first title screen: a 1600x900 window (fullscreen is left), vsync off, frame limit unlimited, render
   distance 12, FOV 70, FOV effects 0, view bobbing off, first person, the inactivity limit on "minimized" (the AFK
   limit would cap the game at 30 FPS after a minute without input), no pause when the window loses focus.
2. A new superflat creative world `da-bench` in `saves/` (peaceful, no structures, seed 223; deleted and made again on
   each run). Time stands at noon, clear weather, no mob spawns.
3. The player flies still 10 blocks over the ground at (0.5, 0.5), looking along +z and 28 degrees down, HUD hidden.
4. Crystals stand on the ground in rings around a point 22 blocks ahead, inner ring first, 2 blocks apart. The kinds
   take turns: Rift, Field, Solar, Decorative; the tier (drake, wyvern, draconic, chaotic) turns every four crystals.
   Every other Decorative crystal (style Rift) has the Animated look (drawn by its block renderer, the Rift look's
   crystal and rings without the portal), the rest the Still look (#365: baked into the chunk mesh, so it costs no draw
   and no vertex a frame). All of them are within 44 blocks of the camera (so inside the default "Animated range" of
   48) and in view.
5. Steps, in order:

   | Step | Crystals | Animated range | Batched draws (#260) |
   |---|---|---|---|
   | `crystals_0` | 0 | the client config value | the client config value |
   | `crystals_50` | 50 | the client config value | the client config value |
   | `crystals_100` | 100 | the client config value | the client config value |
   | `crystals_200` | 200 | the client config value | the client config value |
   | `crystals_200_far` | 200 | 0: the far look only | the client config value |
   | `crystals_200_unbatched` | 200 | the client config value | off: each crystal drawn on its own, as before |
   | `crystals_200_real_only` | 150: the 200 spots without the Decorative ones | the client config value | the client config value |
   | `deco_200_still` | 200 Decorative, all Still | the client config value | the client config value |
   | `deco_200_animated` | 200 Decorative, all Animated | the client config value | the client config value |
   | `deco_200_animated_far` | 200 Decorative, all Animated | 0: the frozen static look only | the client config value |
   | `crystals_200_steel_cpu` | 200 | the client config value | the client config value; "GPU steel" off (#359) |
   | `crystals_200_far_steel_cpu` | 200 | 0: the far look only | the client config value; "GPU steel" off (#359) |
   | `crystals_200_far_glass_gpu` | 200 | 0: the far look only | the client config value; "GPU steel" and "GPU glass" on (#359) |

   The last four (#365) split the cost of the Decorative crystals from the real ones: the same spots, filled with only
   real crystals or only Decorative crystals (style Rift, the spot's tier).

   The far-look step sets the range to 0 for this run only (the config's own minimum is 16), and the unbatched step
   turns "Batched draws" off for this run only; the config file is never changed, and the values used are in the result. Each step places its crystals, waits until the client has them (at most
   20 s), warms up for 10 s, then records the time of every frame for 30 s.
6. It writes `bench/bench-<date>.json` in the game folder (`run/client/bench/` in dev), puts the options it changed
   back (the script also puts `run/client/options.txt` back byte for byte), and quits.

## The result file

Top level:

| Field | What |
|---|---|
| `tool`, `format` | what wrote it, and the file format (1) |
| `date` | local date and time at the end of the run |
| `minecraft`, `neoforge`, `mod`, `draconicEvolution` | versions loaded |
| `commit` | git commit of the checkout (from the script; `-dirty` with local changes) |
| `gpu` | `renderer`, `vendor`, `version`, `backend`, as the game reports them |
| `cpu`, `java` | CPU name and Java version |
| `window` | `width`, `height`: the game's framebuffer size during the run |
| `camera` | `eyeHeight`, `yaw`, `pitch`, `ringCenterZ` |
| `complete` | true when every step ran |
| `steps` | one entry per step, below |

Each step:

| Field | What |
|---|---|
| `name`, `crystals` | the step and its number of crystals |
| `mix` | which crystals fill the spots (#365): `mixed`, `real_only`, `deco_still` or `deco_animated` |
| `kinds` | crystals per kind (`rift`, `field`, `solar`, `decorative`); `decorativeSpinning` of the decorative ones are Animated and `decorativeStill` are Still (#365) |
| `avgFps` | frames / seconds recorded |
| `low1Fps` | "1% low": 1000 / the mean frame time of the slowest 1% of frames |
| `medianMs`, `p99Ms`, `maxMs` | median, 99th percentile (nearest rank) and slowest frame time, in ms |
| `frames`, `seconds` | frames recorded, and their total time |
| `settings` | `animatedRange` used and `animatedRangeFrom` (`config` or `bench (this run only)`), `animatedCrystals` (client config), `batchedDraws` used and `batchedDrawsFrom` (#260), `gpuSteel` / `gpuSteelFrom` and `gpuGlass` / `gpuGlassFrom` (#359), `vsync`, `maxFps`, `renderDistance`, `fov`, `warmupSeconds`, `recordSeconds`, `blocksSeen` (false if the client had not shown every block of the step in time) |

## Reading it for #260

`crystals_200` against `crystals_0` is what 200 animated crystals in view cost; `crystals_200_far` against
`crystals_200` is how much of that the shader draws are (the far look is one batched draw). If `crystals_200` keeps a
good average and 1% low on the owner's PC, #260 is not needed.

Since #260 (`docs/plans/batched-crystal-draws.md`), `crystals_200_unbatched` is the `crystals_200` scene with "Batched
draws" off, drawn the way it was before, so one run gives before and after. The far look has no batched path (it was
already one draw), so `crystals_200_far` is the same with batching on or off.

## Reading it for #365

`crystals_200_real_only` against `crystals_200` is what the mixed scene's 50 Decorative crystals cost. With only
Decorative crystals: `deco_200_still` against `crystals_0` is the cost of 200 Still crystals in the chunk mesh (no draw
or vertex a frame, so it should be close to `crystals_0`); `deco_200_animated` is 200 Animated crystals drawn by their
block renderer; `deco_200_animated_far` is the same crystals past "Animated range", in the frozen static look (no
vertex written a frame). The script's table shows each step's real crystals and Decorative still/animated counts.

The code: `bench/BenchPlan` (steps, ring layout, camera; unit tested), `bench/FrameStats` (the numbers; unit tested),
`bench/client/ClientBench` (the run in the game), `tools/run_client_bench.py`.

## Reading it for #359

"GPU steel" (client config `gpuSteel` in `[crystals]`, on by default) keeps the crystals' still steel parts (the rings,
the Rift rim, the Solar posts) in GPU buffers and only moves them each frame; off writes every vertex every frame, as
before (`client/SteelDraw`). `crystals_200_steel_cpu` against `crystals_200`, and `crystals_200_far_steel_cpu` against
`crystals_200_far`, are the before and after (the far pair is where the issue measured about 7 ms of vertex work).
`crystals_200_far_glass_gpu` also turns on "GPU glass" (off by default): the see-through parts from GPU buffers too.
The script's table has a `steel` and a `glass` column (`gpu` or `cpu`).

## Side-by-side shots (#359)

```
python tools/run_client_bench.py --shots
```

The same world, crystals and window, but no measuring: the mixed 200 crystals in the far look (no shader), the clock
stood still (`ui/ScreenClock`, so every crystal is at the same angle in every shot), shot three times: `shot_steel_gpu`
("GPU steel" on), `shot_steel_cpu` (off: the old path) and `shot_glass_gpu` ("GPU glass" on too). Each from the bench
camera (`<name>_wide.png`) and from close by (`<name>_close.png`, eye 3 blocks up at z 13.5, looking at the inner
rings), into `run/client/screenshots/`. On the first shot of each it also runs the in-game check: every listed part's
vertices written the old way (Minecraft's `BufferBuilder`, the old pose) and the new way (`client/SteelMath`, the
shader's twin), compared byte for byte; the line is in the log (`GPU steel check (#359)`) and in
`run/client/bench/shots-<date>.json`. Then the script compares the shots pixel by pixel and writes
`diff_<a>__<b>_<view>.png` next to them (differing pixels red on a darkened shot). `shot_steel_gpu` against
`shot_steel_cpu` should say SAME (#376: the Rift crystals' portal starfield is frozen too, its shader time written from
`ScreenClock` before the block entities draw, and the shot run turns clouds off, since they drift with the game time;
each shot's `shaderTime` in the JSON should be the same number; up to 16 differing pixels still print SAME with the count, since GPU float order can move a pixel or two); `shot_glass_gpu` against `shot_steel_cpu` shows what "GPU glass" changes (see
`docs/plans/gpu-steel-parts.md`). About 2 minutes once the game is up; keep the window visible.

## Client smoke run (#384)

```
python tools/run_client_bench.py --smoke
```

#383 crashed the client on the title screen (a client tick with no world loaded), which unit tests and GameTests never
run. The smoke run starts the dev client and, in the game (`bench/client/ClientSmoke`, steps in `bench/SmokePlan`, unit
tested):

1. waits about 5 s (100 ticks) on the first title screen,
2. makes a superflat creative world `da-smoke` in `saves/` (made again each run, the same way as the bench's world),
   stays in it about 3 s (60 ticks),
3. leaves it as the pause menu's button does, waits about 2 s (40 ticks) on the title screen,
4. logs `Client smoke: passed` and quits.

It fails (exit 1) on any of:

- a new crash report in `run/client/crash-reports/` or a JVM crash file (`run/client/hs_err_pid*.log`),
- a non-zero exit of the game,
- an ERROR or FATAL line in `run/client/logs/latest.log` from DA: its logger (`DraconicAscension`), a message naming
  `draconicascension`, or a stack trace through a `dev.restjack.draconicascension` class,
- no `Client smoke: passed` line (the world did not load, or the title screen did not come back, within about 2 minutes).

The watchdog (`--timeout`, `--stall`) is the same as for the bench. About a minute once the game is up; the window can
stay in the background (a pause menu from lost focus still counts as in the world).

The smoke run also goes first in every bench and `--shots` run (about 15 s more); the bench starts from the title screen
it ends on, and never after a failed smoke run. `--no-smoke` skips the smoke run and its checks. The screen export
(`tools/run_client_export.py`, docs/EXPORTS.md) runs the same log, crash and exit checks after its own run, without the
world step (it works on the title screen). By hand: `gradlew runClient -Psmoke` (sets `draconicascension.smoke=true`);
then read the log yourself.
