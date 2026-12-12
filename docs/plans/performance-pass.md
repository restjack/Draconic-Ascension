# Performance pass (#223)

Status: **built** on branch `ui/223-perf-pass` (server fixes measured; client fixes not seen in game yet). Server side measured on the build server; client side audited
from the code (the build server has no display, so no FPS there). The owner's PC session measures FPS in game.

## How it is measured

- **Server:** `perf/PerfGameTests` (src/gametest) builds stress scenes and watches the real server ticks with
  `perf/PerfBench`: level and server tick time (median, mean, max), Brandon's Core sync packets per block, block
  updates to clients per block (what `sendBlockUpdated` and block state changes queue for nearby players), and the
  cost of one block's own tick. Each perf test runs in a batch of its own. Results go to the log ("DA-PERF") and to
  `run/gameTestServer/da-perf.txt`. Spark is not available on the build server, so no profiler is used.
  - `perf_every_block_idle`: two of every DA block that has a block entity, left alone.
  - `perf_rift_channel`: one Creative Rift Crystal feeding 99 Drake crystals on one channel.
  - `perf_weave_clock`: 64 Weave I/Os in one network, a redstone clock on the first, a lamp on each.
- **Client:** a code audit of every block entity renderer (per-frame allocations, culling, view distance, geometry
  rebuilt every frame, far looks, light toggles), with file and line in the report on the issue.

## Scope of this job

Fix the worst measured server costs and the safe client costs, each in its own commit with its before / after
number and a guard where one is practical:

1. **Idle sync packets.** Brandon's Core's `ManagedByte.set` never sees "same value" (it compares a byte with a boxed
   int), so a status byte set every tick sends a packet every tick. `ManagedBytes.set` only sets a changed value.
   Guard: `perf_every_block_idle` (no idle block sends more than one sync packet a second).
2. **Weave recompute storm.** Every I/O whose neighbour changed recomputed the whole network on its own. One pass now
   clears the waiting flag of every member it read. Guard: `perf_weave_clock` (network passes per clock flip).
3. **Client, no look change:** render boxes that keep blocks drawn when they are off screen (Rift Tank, Weave,
   Magnet), tanks parsing their look every frame, portal panes and the Catalyst doing work for nothing past their
   range.
4. **Client, look change behind a config value:** the animated crystal shader runs to 64 blocks, the same as the view
   distance, so the cheap far look (`crystal_far`-style plain texture) is never seen and every crystal is its own draw
   call. New client config `crystals.animatedRange` (default below); 64 gives the old look.

Not in this job (follow-up issues, texts in the report): batching DA's shader draws in Brandon's Core, prebuilt
geometry for the Solar Crystal, Weave gem, Grinder and Pedestal, beam and halo allocations, light flapping of the
Soul Spawner and Chaos Crux (parked features #227 and the crop), and the Always-on lamps' redundant state writes (deco).

## Results (build server, GameTest server, no players)

| Scene | Number | Before | After |
|---|---|---|---|
| every DA block idle (2 each) | sync packets a second, all blocks | 360 | 0 |
| every DA block idle | Soul Spawner / Celestial Manipulator, packets a second each | 20 / 20-40 | 0 / 0 |
| Weave clock (64 I/Os) | network passes per clock flip | 65 | 2 |
| Weave clock | level tick mean / worst | 4.48 / 23.9 ms | 0.69-0.75 / 3.6-4.5 ms |
| Weave clock | one I/O's tick | 66 us | 6-7 us |
| Rift channel (100 crystals) | level tick median; one crystal's tick | 0.16-0.23 ms; about 1 us | unchanged (not a hot spot) |

Client fixes (no FPS on the build server): Rift Tank look parsed once instead of every frame; Tank, Weave and Magnet
render boxes only big while their beams / area show; Catalyst and portal panes skip frames they draw nothing in;
the crystals' far look now shows past `animatedRange`.

## Picked for the owner

- **Range of the animated crystal look:** picked 48 blocks (client config `animatedRange`, 16 to 64). Other options:
  32 (cheaper, more visible switch), 64 (the old look: the far look never shows).
- **Idle guard limit:** at most one sync packet a second per idle block (a clock or countdown may tick once a second).
  Other option: zero (would forbid a once-a-second countdown on a screen-less block).

## Decorative crystal (#224, built)

A still model by default: a baked block model (no block entity, no renderer), so a hall of them costs nothing per
frame. The opt-in spin or bob is the only part with a block entity and a renderer (only while it moves), and stands
still past the same "Animated range" as the other crystals. See `docs/plans/decorative-crystal.md`.

## Done in this job

- [x] Stress scenes and counters on the server (`perf_*` GameTests), before / after numbers above
- [x] Idle sync packets (ManagedBytes), guarded
- [x] Weave recompute storm, guarded
- [x] Rift Tank look parse per frame; Tank, Weave, Magnet render boxes
- [x] Catalyst and portal pane frames with nothing to draw
- [x] Crystal far look past `animatedRange` (48)

## Left after this job

- [ ] In-game FPS and frame time before / after in a stress world (owner's PC; the client FPS bench, `docs/BENCH.md`,
      measures 0 to 200 crystals and the far look in one run)
- [ ] Follow-up issues from the report (shader draw batching, prebuilt geometry, per-frame allocations, light
      flapping, Always-on lamps, Weave view distance)

## Follow-ups built (branch `ui/261-render-geo`)

No look change in any of them: the same vertices, colours, UVs, light and timing.

- **#261 prebuilt geometry.** The Solar Crystal block (core, shell, gems, posts, gimbal rings) is captured once and
  placed through the pose, like the Field and Ward crystals; it used to run the crystal through CCL six times a frame
  (about 2.7k vertex objects). The Weave gem (`WeaveGemGeo`), the Grinder sword (`SwordMesh`), the gadget band and
  orb (`LookGeo`, used by the Pedestal), the Pedestal floor ring and the Rift starfield fan read tables built once
  (`RoundTables`) instead of working out sin / cos every frame. Unit tests build each shape the old way and the new
  way and compare them float for float.
- **#262 per-frame allocations.** The status glow writes its quad into one array (it made a PoseStack, a vector and
  seven arrays per crystal); Rift beams reuse their vectors and key their beams by long, not a string per peer; the Rift
  frame looks its parts up by tier with no key records and places them through one scratch matrix; Weave render states
  keep beam ends as floats and use the client's thread list as it is; the Charge Pad's look is worked out once per
  block; the Fusion Conductor's arcs reseed one Random; the Vault reuses its "shut" and "open" boxed lid values.
  The Vault inlays still draw past 24 blocks: that is the approved look, so it stays.
- **#265 Fusion Conductor box.** Its render box is its own block (a quarter block over, for the arcs and ring), and
  spans the injectors only while it powers them (`ConductorBox`). It used to be the whole injector range all the time.
  It still skips section occlusion (one setting for every Conductor, needed for the beams); the frustum now culls it.

## Follow-ups done (#264, #266, #267, #293, #294)

- **#264, Always-on lamps:** the Crystal Light and Pillar Lantern in Always on no longer write `POWERED` when a
  neighbour changes; a mode change reads the signal again. Guard: `deco_always_on_lights_skip_clock_writes` (a clock
  flipping 20 times: 0 state writes in Always on, 20 in the other modes; before, 20 in every mode).
- **#266, Chaos Crux / Feeder light:** the light stays on 40 ticks (`CropLogic.LIGHT_HOLD`) after the last power
  check that had power, so a buffer hovering at `opPerTick` no longer flips it every 10 ticks. Guard:
  `chaos_light_holds_near_threshold` (power on and off at every check for 100 ticks: one write on, one write off).
  The Soul Spawner's `ACTIVE` flapping stays with #227.
- **#267, Rift Crystal per second:** `perf_rift_channel_600` (one Creative and 599 Drake crystals on one channel)
  also calls each crystal's per-second work directly. The peer scan stays about 1 us a crystal at 100 and at 600
  (it stops after 8 peers), so the O(N²) scan was left as it is. What changed: the per-second `setChanged` and the
  extra comparator update now only happen when a saved value or the comparator reading changed.

| Scene | Number | Before | After |
|---|---|---|---|
| Rift channel, 600 crystals | crystals that mark their chunk for saving, a second (idle) | 600 | 0 |
| Rift channel, 600 crystals | comparator neighbour updates a second (idle; by code: 2 a crystal) | 1200 | 0 |
| Rift channel, 600 crystals | per-second work of all crystals | 2.2-2.7 ms | 2.1-2.2 ms |
| Rift channel, 600 crystals | peer scan of all crystals, a second | 0.59-0.67 ms | 0.64-0.73 ms (unchanged) |
| Rift channel, 100 crystals | per-second work of all crystals; peer scan | 0.48-0.63 ms; 0.12-0.13 ms | 0.32-0.47 ms; 0.11-0.17 ms |

- **#293, Rift Lamp in Always on:** like #264, it no longer writes `LIT` on redstone changes (nor on a turn-off tick queued
  before the mode change); a mode change reads the signal again (`LightMode.set` also sets `LIT`). Guard: the same
  GameTest, with an Always-on lamp (0 writes; 1 before) and a With-signal lamp on the clock.
- **#294, per-frame allocations left after #262:** the Fusion Conductor's beams and arcs work in plain doubles into
  two scratch arrays (`ConductorBeams`; it made about twenty CCL Vector3s a beam piece); the Pedestal's claw table is
  built once; the Field and Ward crystals place their crystal with `SocketCrystalPose` (CCL's steps on a scratch array,
  no Matrix4, PoseStack or Vector3s a frame). No look change: GameTests `socket_crystal_pose_matches_ccl` and
  `fusion_beam_math_matches_ccl` run the old code on the real CCL and the new code, and compare the floats bit for bit.

## #260 batched crystal draws

The aurora crystals inside "Animated range" share one draw per 128 crystals (was one draw, two render types and a GPU
uniform buffer each). The far look was one draw already; its cost per crystal is the CPU vertex work of the steel
parts (follow-up in the plan). Client config `batchedDraws` (default on) gives the old path. Plan, costs and design: `docs/plans/batched-crystal-draws.md`.
Needs Brandon's Core port.7 (`ShaderDraw.capture(type, extra)`).

## #425 idle Portal Pedestals and Compact Cores

The #382 bench measured 200 idle Pedestals (no portal open) at about 60 FPS and 200 empty Compact Cores at about 68.
Neither renderer does work for nothing when idle: the idle look is the full look (the orb, its gyro rings, the floor
ring and marks and the turning Dislocator; the dim mini core and its rings), and both write about 3,100-3,200
vertices on the CPU every frame, most of them see-through (sorted by distance every frame). 200 in view is about
600,000 vertices a frame. Render boxes, view distance and per-frame allocations were checked and are not the cost.

- Compact Core: the inner sphere (1,152 vertices) and the rings (512 each, up to three) are solid and now go to the GPU
  steel draw (tinted parts, above); only the see-through shell (1,152) is written each frame. Same look.
- Pedestal: the two gyro rings (1,024 vertices) drop from 32 segments to 24, 16 or 12 once the gap to the true circle is
  under half a pixel of a 4K screen (`RenderLod.roundSegments`; the bench's pedestals mostly draw 16 or 12). Everything
  else is see-through and drawn as before.
- Left: the pedestal's see-through parts and the core's shell can only leave the CPU with "GPU glass", which draws
  overlapping see-through parts in another order (owner decision).

## #426 idle crystals and machines

The #382 bench measured each of these kinds at 1-7 ms a frame per 200 while idle. The shared cause is the same as in
#425: geometry written on the CPU every frame, most of it see-through (sorted by distance every frame). Particles are
not it: the only idle ones are the Celestial Manipulator's portal specks (one in 20 ticks a block, part of its look,
about 400 alive for 200 blocks, kept). The #260 crystal code is already one batched draw.

- Celestial Manipulator (the worst): the pendant wrote about 1,400 vertices a frame, 1,150 of them metal (the hoop is 32
  thin rods). The metal and the trim now go to the GPU steel draw as two tinted parts (one mesh each for every tier,
  the tier colour and block light in the part's uniform block, as the #425 Compact Core sphere); the glass (about 220
  vertices) is captured once per tier and placed as before. Same faces, colours, light and normals
  (`celestial_pendant_parts_match_old` checks the parts against the old per-frame code).
- Rift Charger: the idle look is one glowing ring inlay (a 32-segment band, 512 see-through vertices). It now drops to
  24, 16 or 12 segments by the #425 rule (`RenderLod.roundSegments`, under half a pixel of a 4K screen). The charge
  area box is no longer worked out every frame when it does not show.
- Rift Crystal: the starfield disc (24 segments) follows the same rule. Its sky and link beams were one Draconic
  effect each; DE's renderer makes a render type, weak-map entries, a uniform buffer and a draw call per effect every
  frame (#427). They now share one effect (`RiftBeamBatch.adopt`), the way #427 batched the Chaos Lance beams. The
  beams add their light, and DE drew its effects in no set order, so the look is the same.
- Solar Crystal: `frac()` built a whole new config set (about 20 config reads, five arrays) every frame for every
  crystal; it now reads the one peak it needs. Its see-through shell and corner gems (about 100 vertices each) stay on
  the CPU: only "GPU glass" can move them, and that draws overlapping see-through parts in another order (owner
  decision, as in #425). #431 then moved them, see below.
- Weave beams are line geometry, not Draconic effects, so there is nothing to batch there.

Server: the 12-18 ms single ticks. Binding a Rift Crystal to a channel set its once-a-second timer to "next tick", so
200 crystals bound on one tick (the bench, a paste) ran their second's work on the same tick for good, and that work
looks at every crystal on the channel (200 x 200). The timer is now `SecondClock`: the position's phase stays, and a
channel change only adds one early run. Rift Chargers' per-second count is phased the same way. Rift Vaults and Solar
Crystals were already phased; their spikes (and part of the others') most likely are garbage collection or the
autosave landing in that kind's window (they are every other kind in the run order). A rerun with `-Xlog:gc` and the
kinds in another order would tell.

## #431 Solar glass on the card

Owner: "go on GPU glass for Solar Crystals." The Solar Crystal's shell and corner gems (96 vertices each: 192 a frame
for a Drake crystal, up to 480 for a Chaotic one, all sorted by distance every frame) now go to the GPU glass draw with
"GPU steel" on (the default), for Solar Crystals only; "GPU glass" stays off for everything else. What is left on the
CPU per Solar Crystal: the core in the far look (96 vertices; near, the #260 aurora batch), the status glow and the
light beams (lines, only while running). The draw order of overlapping see-through parts differs (owner accepted;
docs/plans/gpu-steel-parts.md "Solar glass (#431)"). Before: 330.1 avg / 212.3 1% low FPS on the owner's PC
(`--perf --only solar_crystals --no-server`, main 2f12175b); after: to be measured on the PC.
