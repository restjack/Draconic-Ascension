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
- `--perf` (#382): 200 of each heavy DA block kind, client FPS and server MSPT in one table; see "Per-kind check
  (#382)" below.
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
   | `crystals_200_steel_cpu` | 200 | the client config value | the client config value; "GPU steel" and "GPU glass" off (#359) |
   | `crystals_200_far_steel_cpu` | 200 | 0: the far look only | the client config value; "GPU steel" and "GPU glass" off (#359) |
   | `crystals_200_far_glass_cpu` | 200 | 0: the far look only | the client config value; "GPU steel" on, "GPU glass" off (#359, #431) |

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
| `settings` | `animatedRange` used and `animatedRangeFrom` (`config` or `bench (this run only)`), `animatedCrystals` (client config), `batchedDraws` used and `batchedDrawsFrom` (#260), `gpuSteel` / `gpuSteelFrom` and `gpuGlass` / `gpuGlassFrom` (#359), `solarGlass` / `solarGlassFrom` (#431), `vsync`, `maxFps`, `renderDistance`, `fov`, `warmupSeconds`, `recordSeconds`, `blocksSeen` (false if the client had not shown every block of the step in time) |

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
`crystals_200_far`, are the before and after (the far pair is where the issue measured about 7 ms of vertex work); the
`_steel_cpu` steps turn "GPU glass" off too, so they are the whole old path. "GPU glass" is on by default since
2026-12-18 (#431, the owner's look check), so `crystals_200_far_glass_cpu` ("GPU steel" on, "GPU glass" off; it was
`crystals_200_far_glass_gpu`, glass on, while the default was off) against `crystals_200_far` is the glass pair.
#431: the Solar Crystal's shell and gems follow "GPU steel" (or "GPU glass"), so they are on the card in `crystals_200`
and `crystals_200_far_glass_cpu` and on the CPU in the `_steel_cpu` steps; the step settings have `solarGlass` /
`solarGlassFrom`.
The script's table has a `steel` and a `glass` column (`gpu` or `cpu`).

## Side-by-side shots (#359)

```
python tools/run_client_bench.py --shots
```

The same world, crystals and window, but no measuring: the mixed 200 crystals in the far look (no shader), the clock
stood still (`ui/ScreenClock`, so every crystal is at the same angle in every shot), shot four times: `shot_steel_gpu`
("GPU steel" on), `shot_steel_cpu` (off: the old path), `shot_glass_gpu` ("GPU glass" on too) and (#431)
`shot_solar_glass_gpu` ("GPU steel" on with the Solar shell and gems on the card; the first two keep the Solar glass
on the old path, so they compare the steel parts alone). Each from the bench
camera (`<name>_wide.png`) and from close by (`<name>_close.png`, eye 3 blocks up at z 13.5, looking at the inner
rings), into `run/client/screenshots/`. On the first shot of each it also runs the in-game check: every listed part's
vertices written the old way (Minecraft's `BufferBuilder`, the old pose) and the new way (`client/SteelMath`, the
shader's twin), compared byte for byte; the line is in the log (`GPU steel check (#359)`) and in
`run/client/bench/shots-<date>.json`. Then the script compares the shots pixel by pixel and writes
`diff_<a>__<b>_<view>.png` next to them (differing pixels red on a darkened shot). `shot_steel_gpu` against
`shot_steel_cpu` should say SAME (#376: the Rift crystals' portal starfield is frozen too, its shader time written from
`ScreenClock` before the block entities draw, and the shot run turns clouds off, since they drift with the game time;
each shot's `shaderTime` in the JSON should be the same number; up to 16 differing pixels still print SAME with the count, since GPU float order can move a pixel or two); `shot_glass_gpu` against `shot_steel_cpu` shows what "GPU glass" changes (see
`docs/plans/gpu-steel-parts.md`); `shot_solar_glass_gpu` against `shot_steel_cpu` shows what the Solar glass on the card
changes (only where Solar glass overlaps other see-through parts), and its check line ends with
`Solar glass (#431) N parts, M vertices, K differ` (K should be 0, or only last-bit position differences: the line's largest). About 2 minutes once the game is up; keep the window visible.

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

## Per-kind check (#382)

```
python tools/run_client_bench.py --perf
```

The same bench, but for every DA block and item that draws or ticks, not only the crystals: 200 of each heavy kind,
measured on the client (FPS) and then on a dedicated dev server (MSPT), written as one table. The kinds and their
layouts are in `bench/PerfPlan` (unit tested; `--list-kinds` prints them); docs/PERF-INVENTORY.md lists every block and
item and the kind that covers it.

- `--only weave,pipes` runs some kinds (it implies `--perf`); the empty `baseline` always runs first, to compare
  against. `--no-server` skips the server part; `tools/run_server_bench.py` runs the server part alone (same `--only`).
- `--dry-run` prints both Gradle commands and where the table goes; `--self-test` checks both scripts' logic.
- Time once the game is up: about 21 minutes for the client part (30 kinds of about 42 s: placing, 10 s warm-up, 30 s
  recording) and about 21 minutes for the server part (29 kinds; the lance beams are client only), so about 50 minutes
  with Gradle and the game starting twice. `--timeout` is 2400 s for the client part with `--perf`, `--server-timeout`
  2700 s for the server part. Keep the window visible and don't touch the game, as for the crystal bench.

### Client part

`gradlew runClient -Pbench -Pbench_perf=<all|kinds>`: the same world, window, options and camera as the crystal bench.
Each step clears the last kind, builds 200 units of its own on the rings round the camera (`bench/PerfWorld`, the
kind's `setblock` lines run on the local server), binds them where the kind asks (as `/da devshowcase bind`: one Rift
channel, Weave links and sides, owners), waits until the client shows every block (at most 20 s), warms up 10 s and
records 30 s. Units wider than one block sit on wider rings (spacing 3 to 5), moved further ahead so none is behind the
camera; the outer ones of the widest kinds are outside the view, as they would be in a real base. The result is
`bench/bench-<date>.json` with `"perf": true` and per step `kind`, `what`, `units` and `blocks` besides the usual frame
numbers.

Working quarries (#591): `quarries_working` builds 6 Chaotic Crystal Quarries in two rows ahead of the camera
(`PerfPlan.QUARRY_JOBS`) instead of 200 on the rings, and starts them (`bench/BenchQuarries`): each has two Extra Heads
(3 heads) and a full buffer; five dig a stone mound (a Filter voids what they mine, so none waits for room) and the
near middle one fills a walled pit with Restore (the teal swarm), from three chests of stone. The mound and pit are
high enough for about 64 s of work at the quarry's speed (`PerfPlan.quarryHeight`, 4 to 20 blocks). The client draws
them in the swarm look Full; `quarries_working_light` and `quarries_working_off` (client only) are the same in Light
and Off. The look is set for that step only (`LookConfig.benchQuarryFrame`); the config file is never changed, and the
result's `settings.quarryAnimation` says which look ran. The server part runs `quarries_working` and writes
`unitsAtWork` (6 when every quarry started). `python tools/run_client_bench.py --perf --only quarries_working` runs
it alone.

#592: each miner's area is one whole chunk (both benches put the origin on a chunk corner), so its job is one piece
and no piece change falls inside a recording. The restoring pit stays where it was, over four part chunks: on whole
chunks of the flat world the world seed's ground matches and Restore only would have nothing to fill. `quarries_working_nobreak` (client only) is Full with no break particles
(`LookConfig.benchNoBreakParticles`, the result's `settings.quarryBreakParticles`), to measure their share. The server
part adds `quarryTicks` to a working-quarry kind: `markedTicks` (ticks in which a quarry began a new piece or ran an
end-of-piece sweep), the slowest such tick and the slowest other tick (`markedMaxMspt`, `otherMaxMspt`), and the five
slowest ticks with their `pieceChanges` and `sweeps` (`bench/TickMarks`), so a spike can be named.

#611: a quarry's controller only ticks once its chunk's entities have loaded, which the server does in the background,
so right after the build a quarry can still be idle. Before its warm-up, a working-quarry kind on the server first
waits until every quarry has been seen at work at least once (a miner Running with 3 heads mining at once, the
restorer Restoring with a head putting land back; `bench/BenchQuarries.step`, `bench/QuarryCheck`), at most 1200
ticks; the log says after how many ticks (`startTicks` in the file). A quarry never seen at work fails the run with
`Server bench failed: quarries_working: quarry N (...) never started (...)`, and no numbers are written. During the
recording each quarry's blocks are counted (a miner's mined, the restorer's put back; `quarryBlocks`,
`minerMedianBlocks`). The rule: the kind is INVALID when any quarry did 0 blocks, or a miner did under half the
miners' median (the restorer fills at its own speed, so it is only held to more than 0). An INVALID kind has
`"valid": false` and an `invalid` list naming each quarry in the file (the file's top-level `valid` is false too),
` INVALID (...)` on its results log line, `INVALID` on its table row and an `INVALID <kind>: ...` line in the
script's output, and the script ends with `INVALID` (exit code 1) instead of `OK`; the perf table's Check column says
"server INVALID". GameTest `perf_bench_quarries_working` drives the same start step and checks it opens only on the
tick the last quarry is first seen at work, then counts a 100-tick window with the same rule.

#596: `compact_cores_gpushell` and `de_generator_sinks_gpushell` (client only) are `compact_cores` and
`de_generator_sinks` with the Compact Energy Core's GPU shell on for that step only (`LookConfig.benchCoreGpuShell`, the
result's `settings.coreGpuShell`); `compactCore.gpuShell` is on by default since 2026-12-18, so `compact_cores` and
`de_generator_sinks` turn it off for their step (`PerfPlan.benchGpuShell`); every other kind follows the client
setting, and the config file is never changed. Run each pair together to compare,
e.g. `python tools/run_client_bench.py --perf --only compact_cores,compact_cores_gpushell,de_generator_sinks,de_generator_sinks_gpushell`.

### Server part

`tools/run_server_bench.py` moves every other jar in `run/server/mods/` to `run/server/mods-off/` for the run (a dev
server's own mods, such as a two-player test setup, or another version of DE; jars are never deleted), copies DE,
Brandon's Core, CodeChicken Lib and Quack from `libs/` into `run/server/mods/`, keeps
`run/server/server.properties` aside and puts it back afterwards byte for byte, and for the run sets a flat world of
its own (`da-bench-server`, made new each run), no structures, no empty-server pause, port 25599. Then
`gradlew runServer -Pserver_bench=<all|kinds>` (`bench/ServerBench`): once the server is up it stops time, weather, mob
spawns and autosave, force-loads the bench area, and per kind clears the last one, builds this one (the same layouts),
binds it with a fake player, waits 200 ticks (600 before the first kind, while the new server settles) and records 600 ticks. MSPT is each tick's own work (from NeoForge's tick
start to its end), without the wait for the next tick. It writes `run/server/bench/server-<date>.json` (per kind
`avgMspt`, `medianMspt`, `p95Mspt`, `maxMspt`, `blocksInPlace`, `areaTicking`: false would mean the area's block
entities did not tick, read as the recording begins, #611: its chunks tick blocks and their entities are loaded) and
stops. A working-quarry kind first waits for every quarry to be at work and may be marked INVALID (#611, above). No player joins. So the server loads only DA, DE, Brandon's Core, CodeChicken Lib
and Quack.

Afterwards the moved jars go back to `run/server/mods/` and the bench's copies they replaced are removed, so the folder
is as it was; this also happens after a timeout, a crash or Ctrl+C. The script prints what it moved and what it put
back. While jars are out, `run/server/mods-off/.da-bench-moved.json` lists them: when the script itself was killed,
the next run puts them back before anything else, or run `python tools/run_server_bench.py --restore` to do only that.
To see whether a slow tick lines up with garbage collection, pass extra JVM arguments to the bench server, for example
`python tools/run_server_bench.py --only quarries_working --jvm-args=-Xlog:gc*:file=bench/gc.log`. Write the value
after `=` (it starts with a dash), and give file paths relative to `run/server`, the server's working folder.
If `mods-off` already holds a jar of the same name, the run stops before moving anything (it never overwrites one);
move or rename that file first. Stop a dev server running from `run/server` before the bench (on Windows its open
jars cannot be moved). `--dry-run` lists the jars it would move. `tools/run_client_bench.py --perf` runs this same
code for its server part.

### The table

`PERF-BENCH.md` and both JSON files go to `<notes>/exports/<date>-<commit>-perf-bench/` in the private notes repo
(`--notes`, `$DA_NOTES`, or the folder next to this checkout; `build/perf-bench/` when there is none), committed there
without a push unless `--no-commit`; the script prints the path. One row per kind: avg FPS, 1% low, MSPT and its 95th
percentile. "Check" marks a kind more than 10% under the baseline's FPS, 15% under its 1% low, or 1 ms over its MSPT:
the issue files one follow-up per marked kind.

### What a kind does and does not hold

- Statues: the powered ones sit on a redstone block, so the jaw opens and shuts every 10 ticks (a block state change
  and a chunk re-mesh each time); the unpowered ones on stone bricks.
- Rift Crystals: unit 0 is a Creative crystal feeding the channel, the other 199 are Out on the same channel.
- Weave: I/O with a lever on (red In), Relays, Taps on lamps (red Out), linked in a chain per tier, so the beams draw
  and the redstone travels; Creative I/O and Relays have a chain of their own.
- Machines (Chargers, Magnets, Grinders, Spawners, Celestial Manipulators, Fusion Conductors ...) stand idle: not
  linked to power and with no player, item or mob to work on. That is their standing cost, which is what 200 of them
  in a base cost most of the time; a working machine's cost is for a follow-up issue where the idle number is high.
- Lance beams: 200 Chaos Lance beams (one per unit, straight up 12 blocks), fired again as each fades. The Laser
  Drill's held beam is the same Rift beam effect but follows the player holding it, so a bench with one player can
  hold only one; many players' beams would need fake client players, which the bench does not make.
- Left out with a reason (`PerfPlan.SKIPPED`): the Decorative Crystal (the crystal steps above measure it), the portal
  cells of a Portal Pedestal (only a linked pedestal opens one), Rift Lamps (their only tick is the lamp's delay when
  the signal goes), the tablets (they tick only in a player's inventory), the Creative Rift Void crystal item and the
  Laser Drills.

### Keeping the list complete

The GameTest `perf_inventory_current` makes docs/PERF-INVENTORY.md from the registries: every DA block (its block
entity's renderer and ticker, its own scheduled tick, random ticks, particles) and every item that is not a block item
(special item model, inventory tick, and the one hand-kept list `PerfPlan.EFFECTS` for beams). It fails when a block
or item that draws or ticks is in no kind and not in `PerfPlan.SKIPPED` with a reason, and when the file in docs/ is
out of date (copy `build/perf-inventory/PERF-INVENTORY.md` over it). `perf_kinds_place` builds each kind's distinct
units on a test plot and checks every block is in place. `PerfPlanTest` (unit) checks the layouts and the file's rows.

### Draconic Evolution's blocks (#518)

The `de_*` kinds measure DE's own blocks with the same bench (`bench/DePlan` lays them out, `bench/BenchDraconic`
sets them to work; per-tile settings only, no config change): Wyvern crystal networks of 50, 100 and 200 crystals,
a tier 4 Energy Core with pylons, a Draconic Reactor, 4 Fusion Crafting Cores and 200 Generators, each idle and
working (`_working`, or `de_reactor_running`). `de_vs_da_crystals` (client only) puts 100 DE crystals next to 100 DA
Rift Crystals for an FPS check; `de_crystals_only_200` and `da_crystals_only_200` (client only) are each side alone,
200 crystals with the same layout and spacing. They are not in docs/PERF-INVENTORY.md, which lists DA's blocks only. Each runs alone
with `--only`, for example:

```
python tools/run_client_bench.py --perf --only de_vs_da_crystals
python tools/run_server_bench.py --only de_crystals_200_working,de_reactor_running
```

The GameTest `perf_de_scenes` builds, measures and clears every `de_*` kind, including the per-player crystal effect
packets that `perf_net_traffic` leaves out, and writes `DA-DE` lines to `da-perf.txt`. The numbers and what DE's code
suggests about them are in docs/perf/de-bench-518.md.

## Network traffic (#448)

Method: GameTest `perf_net_traffic` builds 20 units of each server kind above and counts what one player who has the
chunk would get over 100 ticks (tile sync packets, block updates with their block entity data; bytes before compression),
plus what one open screen of that block gets; numbers are per unit, so 200 units send 200 times as much. Per-player
packets (screen polls, Binder links, Laser Drill) and Draconic's crystal effect packets are not in it.
Budget per unit: idle 0 (at most 1 packet and 40 B a second for a live value), working at most 2 packets and 100 B a
second unless a visible animation needs more, an open screen under 2 KB a second. The test fails above it.

| Kind | Idle packets/s | Idle B/s | Working packets/s | Working B/s | Screen open B/s |
|---|---|---|---|---|---|
| statues_powered (jaw animation, allowed) | 2.00 | 28 | - | - | 0 |
| rift_crystals (bound channel) | - | - | 0.03 -> 0.00-0.02 (#462) | 19 -> 0-7 (#462) | 0 |
| weave (bound, lever on) | - | - | 0 | 0 | 0 |
| rift_devices (bound) | - | - | 0 | 0 | 0 |
| solar_crystals (in the sun) | 0 | 0 | - | - | 1022 -> 277 (energy, #462) |
| compact_generators (coal, working) | 0 | 0 | 0 | 0 | 713 (fuel left) |
| repair_stations (damaged sword, working) | 0 | 0 | 0.18 | 39 | 1290 -> 767 (cost, #462) |
| every other kind (idle) | 0 | 0 | - | - | 0 |

#462 trims (GameTest `perf_net_flappers` logs "DA-NET #462 flapper"; per 20 units over 60 ticks):

| What | Before | After |
|---|---|---|
| Field Crystal on a redstone clock (flip every 3 ticks) | a block update with the block entity per flip, 374 B | 1 byte value per flip, 35 B (405 packets, 14 KB in all) |
| Weave I/O whose lever flips every 4 ticks | a block update with the block entity per light change, 10285 B | 1 value per change, 38 B (75 packets, 2.8 KB in all) |
| Compact Generator at a full buffer, drawn from every 3 ticks | lit flip (block state, light, 326 B) every few ticks | turns lit once, stays lit through full spells under 10 ticks (20 updates in all) |
| Rift Crystal HUD (status, flow) changed alone | the block entity, about 690 B | one value, about 50 B |
| Solar Crystal output to the world (daylight, per crystal) | about 1 packet a second | about 1 every 3 seconds (1% steps of the peak; exact on the screen) |
| Solar Crystal / Repair Station screen energy | every tick | every 4 ticks |
| Core Monitor stats to players within 64 blocks | 1-2 KB every 5 s each | only when the stats changed, or to a player who just came near |
| Rift Tank look while the contents change | the whole look JSON about once a second | only the fill (heights, percent: about 20 B) |
| Mob Grinder strike animation | every player with the chunk | players within 64 blocks (the sword is drawn up to 64) |

Not changed: the Laser Drill lock resend (once a second while locked; the client drops a lock it has not heard of for
2.5 s, so it also clears a lock whose "off" was missed) and the Celestial Manipulator's lock and speed states (one
holds each per world; a 1-byte value, and a delay would change when the lock lets go).

PC check: in the 200-of-each bench world with a real client, read the received network traffic on the debug screen (its
network graph, or a packet logger mod) next to rift_crystals, repair_stations and statues_powered, and with a Rift Crystal,
Solar Crystal and Repair Station screen open: expect about 4, 8 and 6 KB/s for 200 of each and under 2 KB/s per screen.

## Laser Restore area (#438)

Method: GameTest `perf_laser_restore_area` (its own batch) runs a 64x64-column, 8-high area job (the config's default
biggest box) far from the other tests, on real seed copies (the overworld's noise generator, made off the server thread
by the Restore module's own worker), at the default 16 columns and 64 blocks a tick, with the Creative drill (no item
or energy cost). The flat test world is air where the copy has deepslate, so nearly every spot is filled: the heaviest
job of that size. Each tick of the job is timed (what it adds to the server's tick), then the whole-job Undo the same
way. It logs "DA-PERF laser_restore_area" and writes `da-perf.txt`. Timing on a shared build server is noisy.

| What | Result (build server, three runs) |
|---|---|
| Job size | 32,389 blocks placed (4,096 columns, 36 chunks of seed copies with the ring the seed check reads) |
| Working ticks | 731, so about 37 s at 20 TPS; the seed copies took about 3 s of wall time on the worker, overlapped |
| Extra MSPT while it works | mean 0.26-0.29 ms a working tick; over all ticks mean 0.07-0.09 ms, median 0.05-0.06 ms, p95 0.14-0.26 ms, p99 0.34-0.39 ms |
| Slowest tick | 1.9, 8.6 and 16.7 ms in the three runs (one tick in thousands: the first tick, or a JIT / GC pause on the shared server) |
| Whole-job Undo (256 blocks a tick) | 127 ticks, mean 0.94-0.99 ms, max 9.8-12.2 ms (the first tick sorts the 32k-block list) |

Lower `restoreAreaColumnsPerTick` / `restoreAreaBlocksPerTick` to trade a slower job for less per tick.

## Laser Restore preview (#478, measured in #486)

Method: GameTest `perf_laser_restore_preview` (its own batch) times the server work a held drill does each tick for the
#478 preview (`LaserDrillRestore.highlight`, as for a real player; the packets are counted, not sent), far from the
other tests, on real seed copies (seed 486, made before the timing starts), with the Creative drill (15x15 grid). The
flat test world is air where the seed has deepslate, so nearly every spot is one to fill: the heaviest case. It logs
"DA-PERF laser_restore_preview" and writes `da-perf.txt`. Two runs on the build server while two other builds ran;
noisy, but the two runs agree.

| Case | Working ticks | Mean (working) | Max | Mean over every tick |
|---|---|---|---|---|
| Drill held, Restore off (400 ticks) | every tick | 0.05 ms (median 0) | 3.7-4.3 ms (first tick) | 0.05 ms |
| Restore on, aim at the ground: the 15x15 grid's dry run every 10 ticks (5,329 spots, 36 high) | 40 of 400 | 13.8-14.0 ms (median 11.1-11.3) | 46 ms (first run) | 1.39-1.40 ms |
| Area mode, a 64x64x32 box counted (one chunk a tick: 256 columns x 32 = 8,192 spot checks; 5 counts of 120,953 spots) | 80 of 101 | 9.1-9.6 ms | 12.8-13.3 ms | 7.2-7.6 ms |

The 15x15 dry run split (same grid, 40 runs each, called directly): every spot with its kind (#478) 8.8-9.0 ms; every
spot without kinds 6.1 ms; the holes up to the 1,024 shown (the highlight before #478) 1.3 ms. So most of the cost is
scanning the whole grid instead of stopping at 1,024 shown spots (about 1.1 µs a spot), then the kinds (about 0.5 µs a
spot); the rest of the 14 ms is the item count (`plan`) and the aim. In Area mode #486 drops the grid's dry run (before
it, Area mode paid both rows).

Too much for a held tool: over 1 ms a tick on average for the grid, with a 10-15 ms spike every half second, and 9 ms
on every tick of an area count. Not changed here (#486 is measurement only); a follow-up should: count the grid only
when the aim's centre or the grid's blocks change, or spread it over ticks as the area count does; cache each spot's
kind by seed block and put rule (not two id strings a spot); and lower the area count's share
(`RestorePlan.AREA_SPOTS_PER_TICK`, 8,192) to about 1,024 (about 1.2 ms a tick; a 64x64x32 box then takes about 6 s).

### After #489

#489 cut the cost, measured with the same GameTest (extended: it now logs each case's mean and longest tick against
the target, one player under 1 ms a tick on average and no tick over about 5 ms; its asserts check only the work's
shape, so noisy timing never fails it):

- The hand grid is counted a share a tick (`RestorePlan.SPOTS_PER_TICK`, 2,048 spot checks: whole layers, so a 15x15
  grid 36 high takes 4 ticks), again when the aim's grid changes (centre, size, heights, settings, the eye's block)
  or 10 ticks after the last count started; its holes and plan go out when it is done. While a grid is shown the aim
  is looked at every tick, so a moved aim is counted at once (plan sent at most 4 ticks after a move).
- Each spot's kind is worked out once a seed block and rule (`LaserDrillRestore.ways`, `SeedInfo`), not as two id
  strings and a new `Spot` a spot; a run counts kinds by the same object, then adds them to the plan once.
- The run itself: each chunk's copy and verdict asked once a run (no boxed key a spot), the reach without a `Vec3` a
  spot, and the 6 sides' stop-block check skipped where a 16x16x16 section's palette has no stop block.
- The area count looks at 1,024 spots a tick (`RestorePlan.AREA_SPOTS_PER_TICK`, was 8,192): a 64x64x32 box takes
  about 130 ticks (6.5 s) to count; "Counting N%" shows meanwhile.

Three runs on the build server (load average 7.7-10 from other builds; noisy). The longest tick is past the first:

| Case | Mean over every tick | Longest tick | Before (#486) |
|---|---|---|---|
| Drill held, Restore off (400 ticks) | 0.04-0.14 ms | 0.2-1.5 ms | 0.05 ms, max 4 ms |
| Restore on, 15x15 grid (5,329 spots), counted in 4 ticks, again every 10 (400 ticks) | 0.46-0.74 ms | 4.3-4.4 ms (the first count); once 20 ms, see below | 1.39-1.40 ms, max 46 ms, 14 ms every 10 ticks |
| The same, the aim a block over every 5 ticks (200 ticks: always counting) | 0.77-0.80 ms | 1.4-1.6 ms | (not timed) |
| Area mode, 64x64x32 box counted (1,024 spot checks a tick) | 0.66-0.67 ms | 2.1-3.1 ms | 7.2-7.6 ms, max 13 ms |

So the target is met. Past the first count, a working tick of the grid is 1-2 ms. In one run the first count's second
tick took 20 ms (with two more ticks over 5 ms early on), while the build server was busiest; the next run had none,
so it reads as the machine (a pause or the first warm-up), not the work. Rerun on a quiet machine to be sure.

The whole 15x15 dry run in one go (called directly, 40 runs) went from 8.8-9.0 ms to 3.1-3.3 ms: every spot without
kinds 3.0-3.2 ms (was 6.1), so the kinds now cost next to nothing; the holes up to 1,024 0.7-0.8 ms (was 1.3). A
first try with 2,048 area spots a tick (and before the stop-block palette check) gave the area count 1.7 ms a tick on
average, over the target, so its share went to 1,024.

## Crystal Companion work (#613 part 4)

The Farmer and Collector work on long intervals, so a companion costs about what a tamed wolf does (its goals are
vanilla) plus this:

- **Farmer:** a scan of at most 512 blocks of its area every 40 ticks (the default area, 17 x 17 x 5 = 1,445 blocks,
  in 3 scans); the crops it found are kept in a set, and once a second it picks its next job from the set (one block
  state read per known crop). One harvest or bone meal at a time, at walking pace; bone meal at most once every 5
  seconds.
- **Collector:** one entity box search a second (its area around the chest), and the pickup filter on each item in it.
- Both read their chest's item capability once a second for their status.

Method: GameTest `companion_work_cost` puts a Farmer at a full field of young wheat (17 x 17 around its chest, 284
crops, no bone meal, so it scans and picks every second without walking away) and a Collector next to 40 items it may
not take (each flagged `PreventRemoteMovement`, so the filter runs on all 40 every second), both without AI, and times
their work for 400 ticks. It checks the scans stay within their budget (at most 512 blocks per 40 ticks) and logs
"DA-PERF companion_work". Timing on a shared build server is noisy.

| What | Result (build server, three runs) |
|---|---|
| Farmer, 284 known crops | mean 0.014-0.021 ms a tick, longest 0.7-2.5 ms (the first scan, with the JIT still cold) |
| Collector, 40 items in its area | mean 0.003-0.006 ms a tick, longest 0.2-0.9 ms |
| Blocks scanned | 4,847 in 400 ticks (about 12 a tick) |

`workRadius` (2 to 16) sets the area; at 16 the area is 33 x 33 x 5 = 5,445 blocks, still 512 a scan (11 scans for a
pass).
