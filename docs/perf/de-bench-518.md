# Draconic Evolution blocks in the perf bench (#518)

This note covers the Draconic Evolution (DE) scenes added to the #382 perf bench, what they measured here, and what
the DE jar's code suggests about where the cost comes from. It only measures. Nothing in DE or in DA's blocks changed.

## The scenes

Each scene is a kind of `bench/PerfPlan` (work type `DE`), laid out by `bench/DePlan` (pure, unit tested in
`PerfPlanTest`) and set to work by `bench/BenchDraconic`. Every kind can be run alone with `--only`. All settings
are per tile (NBT on the placed block or calls on the block entity). No config file or global setting is changed.

| Kind | What it holds |
| --- | --- |
| `de_crystals_50`, `de_crystals_100`, `de_crystals_200` | A Wyvern crystal network of 50, 100 or 200 crystals in a grid 3 blocks apart: 3 of every 5 are Relays, 1 is an I/O crystal, 1 is a Wireless crystal. Links follow DE's rules (at most 10 blocks long, both ways). Idle: no source and no sink. |
| `..._working` of each size | The same network with energy moving: every I/O crystal sits on a Creative OP Capacitor (In) or on a DA Creative Compact Energy Core (Out), and every Wireless crystal feeds a Creative Compact Energy Core. |
| `de_energy_core` | A tier 4 Energy Core with its shell, 4 stabilizers and two pylons (one In, one Out), validated and active. |
| `de_energy_core_working` | The same, with a Creative OP Capacitor feeding the In pylon and a Creative Compact Energy Core drawing from the Out pylon. |
| `de_reactor` | A Draconic Reactor with 4 stabilizers and an injector, cold. |
| `de_reactor_running` | The same reactor charged and running at about 2000 C with the field and saturation near full. No one draws its output, which keeps it stable for the whole step. |
| `de_fusion` | 4 Fusion Crafting Cores, each with 7 Wyvern injectors, on a diagonal so no core reaches another core's injectors. Idle. |
| `de_fusion_working` | The same, each core crafting (4 Draconium Blocks as the catalyst, 6 Draconium Cores and a Dragon Heart in the injectors), powered by Creative OP Capacitors. |
| `de_generators` | 200 DE Generators, no fuel. |
| `de_generators_working` | 200 Generators burning coal, each with a Creative Compact Energy Core under it as a sink. |
| `de_generator_sinks` | The 200 Creative Compact Energy Cores of `de_generators_working` alone, in the same spots, with no generator over them (nothing feeds them; a Creative core holds itself half full either way, so it draws the same). Working generators cost `de_generators_working` minus this. |
| `de_generators_working_plain` | The 200 working generators again, each pushing into a Creative OP Capacitor under it instead: Draconic's capacitor takes energy from any side and has no block renderer, so the frame shows the generators and not the sink. |
| `de_vs_da_crystals` | Client only: 100 DE crystals (a working network, as above) on the left and 100 DA Rift Crystals (one Creative crystal feeding a channel, the rest Out) on the right, for an FPS check of one against the other. |
| `de_crystals_only_200`, `da_crystals_only_200` | Client only: each side of `de_vs_da_crystals` alone, at 200 crystals with the same layout and spacing. The DE one is a working network (energy flowing); the DA one is 200 Rift Crystals on one channel, the first a Creative crystal feeding it, the rest Out. |

The Creative OP Capacitors and Creative Compact Energy Cores are scaffolding. They appear in their own rows below and
should not be counted against DE's blocks.

## How to run it

On the PC, from the DA checkout:

```
python tools/run_client_bench.py --perf --only de_vs_da_crystals
python tools/run_client_bench.py --perf --only de_crystals_200_working,de_energy_core_working,de_reactor_running,de_fusion_working,de_generators_working
python tools/run_server_bench.py --only de_crystals_50,de_crystals_50_working,de_crystals_100,de_crystals_100_working,de_crystals_200,de_crystals_200_working,de_energy_core,de_energy_core_working,de_reactor,de_reactor_running,de_fusion,de_fusion_working,de_generators,de_generators_working,de_generator_sinks,de_generators_working_plain
```

For the generators' own client cost (see the correction under "Client cost"):

```
python tools/run_client_bench.py --perf --only de_generators,de_generators_working,de_generator_sinks,de_generators_working_plain
```

The first gives the FPS of DE crystals next to DA crystals. The second gives FPS and MSPT for the working scenes. The
third gives MSPT for every server kind. The table goes to the notes repo as for any `--perf` run (see docs/BENCH.md).

The GameTest `perf_de_scenes` (in `DeBenchGameTests`) builds each DE kind, sets it to work, measures it and clears it.
It checks that every block is in place, that every unit is ready or at work, that a working network sends crystal
effects, that a running reactor is still running at the end, and that the area is all air with no dropped items after
the clear. It writes `DA-DE` lines to `da-perf.txt` in the GameTest server's folder.

## Numbers measured here

### Per tile (GameTest `perf_de_scenes`)

The GameTest server is not the PC, so tick times are a guide to how costs compare, not to the PC's MSPT. Sync and
packet numbers do not depend on the machine. "Sync" is tile data sent to every player who has the chunk. "Crystal
effects" are the packets DE sends to each player near a crystal network.

Crystal networks:

| Kind | Sync | Block updates | Crystal effects to each nearby player | Tick per tile |
| --- | --- | --- | --- | --- |
| `de_crystals_50`, `_100`, `_200` (idle) | 0 | 0 | 0 | 0.2 to 0.7 µs |
| `de_crystals_50_working` | 0 | 0 | 2 packets/s, 1.3 KB/s | Relay 2.5 µs, I/O 2.1 µs, Wireless 2.5 µs |
| `de_crystals_100_working` | 0 | 0 | 2 packets/s, 2.6 KB/s | Relay 2.3 µs, I/O 1.1 µs, Wireless 1.4 µs |
| `de_crystals_200_working` | 0 | 0 | 2 packets/s, 5.0 KB/s | Relay 2.5 µs, I/O 1.1 µs, Wireless 1.4 µs |

A working network sends one entry per crystal every 10 ticks, about 12.7 bytes each, in one packet per player. So
the bytes grow with the number of crystals and with the number of players nearby. An open crystal screen gets about
1.1 KB/s. The level's whole tick (scaffolding included) had a median of 0.30 ms at 50 crystals, 0.34 ms at 100 and
0.55 ms at 200.

Energy core:

| Kind | Sync | Block updates | Tick per tile |
| --- | --- | --- | --- |
| `de_energy_core` | 0 | 0 | core 4.3 µs, pylon 1.2 µs, stabilizer 0.1 µs, 82 shell blocks with no tick |
| `de_energy_core_working` (2M OP/t in and out) | 40 packets/s, 1.4 KB/s | 0 | core 3.0 µs, pylon 7.4 µs, stabilizer 0.1 µs |

In the working core, each pylon sends its `particle_rate` every tick (20 packets/s, 700 B/s per pylon) to everyone
who has the chunk.

Reactor:

| Kind | Sync | Block updates | Tick per tile |
| --- | --- | --- | --- |
| `de_reactor` (cold) | 0 | 0 | core 2.6 µs, stabilizer 0.7 µs, injector 0.7 µs |
| `de_reactor_running` | 100 packets/s, 4.2 KB/s | 0 | core 14.6 µs, stabilizer 0.5 µs, injector 0.3 µs |

The running reactor core sends 5 values every tick (among them `anim_extract_state`, `converted_fuel` and
`reactable_fuel`, each 20 times a second) to every player who has the chunk. An open reactor screen gets about
4.4 KB/s.

Fusion and generators:

| Kind | Sync | Block updates | Tick per tile |
| --- | --- | --- | --- |
| `de_fusion` (4 cores, 28 injectors) | 0 | 0 | core 0.2 µs; injectors have no tick |
| `de_fusion_working` | 0 | 0 | core 9.6 µs; an open core screen gets about 4.6 KB/s |
| `de_generators` (200) | 0 | 0 | 0.24 µs |
| `de_generators_working` (200, all active) | 0 | 0 | 1.8 µs; an open screen gets about 0.8 KB/s |

Side by side (`de_vs_da_crystals`, server side only here): the 100 DE crystals sent 2.6 KB/s of crystal effects to
each nearby player. The 99 DA Rift Crystals sent their HUD value about 0.03 times a second each (1.2 B/s per crystal).
The FPS side needs the PC run above.

### Whole server (MSPT, `run_server_bench.py`)

A headless dev server here (32 CPUs, Java 25, only DA, DE, Brandon's Core, CodeChicken Lib and Quack loaded, no
player), 600 ticks per kind after a 200 tick wait. Every kind had all its blocks in place and every unit ready or at
work. The empty `baseline` is about 0.13 ms.

| Kind | Units | Avg ms | Median | p95 | Max |
| --- | --- | --- | --- | --- | --- |
| baseline | 0 | 0.13 | 0.10 | 0.27 | 0.46 |
| de_crystals_50 | 50 | 0.12 | 0.10 | 0.26 | 0.35 |
| de_crystals_50_working | 50 | 0.20 | 0.17 | 0.36 | 1.12 |
| de_crystals_100 | 100 | 0.13 | 0.10 | 0.26 | 0.54 |
| de_crystals_100_working | 100 | 0.33 | 0.30 | 0.48 | 0.75 |
| de_crystals_200 | 200 | 0.23 | 0.20 | 0.39 | 0.56 |
| de_crystals_200_working | 200 | 0.66 | 0.57 | 0.81 | 25.04 |
| de_energy_core | 1 | 0.12 | 0.10 | 0.22 | 0.36 |
| de_energy_core_working | 1 | 0.18 | 0.17 | 0.32 | 1.63 |
| de_reactor | 1 | 0.17 | 0.18 | 0.24 | 0.40 |
| de_reactor_running | 1 | 0.16 | 0.17 | 0.27 | 1.14 |
| de_fusion | 4 | 0.10 | 0.08 | 0.18 | 0.65 |
| de_fusion_working | 4 | 0.21 | 0.21 | 0.35 | 10.32 |
| de_generators | 200 | 0.33 | 0.38 | 0.55 | 1.91 |
| de_generators_working | 200 | 0.84 | 0.74 | 1.01 | 24.47 |

The working scenes include their sources and sinks (for example 200 Creative Compact Energy Cores next to the
generators). The single long ticks (25 ms, 10 ms) are one tick each in 600 and did not repeat; they may be the JVM
(for example garbage collection) rather than DE. On this server none of the DE scenes is near a budget: the largest,
200 working generators or a working 200 crystal network, adds about 0.5 to 0.7 ms a tick. The network cost (crystal
effects per player, reactor and pylon sync) is not in MSPT; see the per-tile numbers above.

## Likely causes, from DE's code

These come from reading the DE jar's classes. They are where the numbers above point, not changes to make here.

1. **Crystal effects go to every nearby player.** `ENetFXHandlerServer.detectAndSendChanges` runs every 10 ticks on
   each crystal. It compares each link's flow and the stored energy (a change of more than 100 OP counts) and, on a
   change, queues an entry in `CrystalUpdateBatcher` for every player in the chunk. A busy network changes on almost
   every check, so each crystal sends an entry twice a second. The batcher puts all entries in one packet per player
   per tick, which keeps the packet count low, but the bytes grow with crystals times players. On the client,
   `ENetFXHandlerClient.updateReceived` merges the flows and `update` walks every beam, looking up each one's flow with
   `LinkedList.indexOf`. Many beams in view therefore cost client frame time as well (the `de_vs_da_crystals` run
   measures that).
2. **Crystal balancing walks lists.** `TileCrystalBase.balanceLinkedDevices` runs every tick on every crystal. For
   each link it calls `LinkedList.indexOf` (a walk of the list) and looks the linked tile up through a
   `LoadedLookup`. This is why a working Relay with several links costs about 2.5 µs a tick against 0.6 µs idle. The
   cost grows with links per crystal more than with the size of the network.
3. **The running reactor syncs every tick.** `TileReactorCore` updates several managed values that are sent to
   clients (`SYNC_TILE`) on every tick while it runs: the extraction animation state and the fuel numbers change
   every tick, so Brandon's Core's `TileDataManager.detectAndSendChanges` sends them every tick. That is the
   100 packets/s and 4.2 KB/s per reactor measured above, to every player who has the chunk.
4. **Pylons sync their particle rate every tick.** `TileEnergyPylon` sets `particle_rate` from the energy moved each
   tick. While energy moves it changes each tick and is sent each time (20 packets/s per pylon).
5. **Generators flip their block state.** `TileGenerator` sets the block's `ACTIVE` state through
   `setBlockAndUpdate` when it starts and stops burning. A generator with no room for its output, or one fed fuel in
   small amounts, can stop and start often, and each flip is a block update with a chunk re-mesh on the client (as
   DA's own #462). This is from reading the code only. The working scene here gives
   every generator a sink, so all 200 stayed active and no flips were measured. A scene with full generators would
   show it.

Smaller notes:

- The energy core's 82 shell blocks (`TileStructureBlock`) and the fusion injectors have no ticker. They cost
  nothing per tick and sent no block updates here.
- Idle DE blocks cost nothing on the network and well under 1 µs a tick each. The cost is all in the working states.

## Client cost (PC results)

Measured on the desktop client at commit 53396a0 (RTX 5070, 1600x900), with `run_client_bench.py --perf`. The server
side of the same run agrees with the numbers above: every DE kind stayed under 0.65 ms a tick on average. So DE's
real cost is on the client, in frame time.

| Kind | Units | Median frame ms | Avg FPS | Above baseline | Per unit |
| --- | --- | --- | --- | --- | --- |
| baseline | 0 | 0.45 | 2152 | - | - |
| de_vs_da_crystals | 100 DE + 100 DA crystals | 5.59 | 174 | 5.14 ms | 26 µs a crystal (mixed) |
| de_crystals_200_working | 200 crystals | 8.17 (p99 17.4) | 117 | 7.72 ms | 39 µs a crystal |
| de_energy_core_working | 1 core (4 stabilizers, 2 pylons) | 1.03 | 882 | 0.58 ms | 0.58 ms a core |
| de_reactor_running | 1 reactor | 1.77 | 524 | 1.32 ms | 1.3 ms a reactor |
| de_fusion_working | 4 cores | 0.55 | 1298 | 0.10 ms | 25 µs a core |
| de_generators_working | 200 generators | 12.71 (p99 16.2) | 76 | 12.26 ms | 61 µs a generator |

**Correction (generators).** The `de_generators_working` row does not measure DE's generators. Each working generator
stands on a DA Creative Compact Energy Core as its sink, and DA's Compact Core renderer draws a sphere, a shell and its
rings for every core each frame. A Creative core is held half full, so it never uses the cached ring mesh of a steady
(empty or full) core. Most of the 12.26 ms, and so the "61 µs a generator", is those 200 DA cores, not the generators.
The kinds `de_generator_sinks` (the sinks alone) and `de_generators_working_plain` (a sink with no renderer) measure
the split; until they are run, read working generators as unknown, somewhere between the idle cost and this row.

For scale: 6 working DA quarries add about 0.3 ms (about 50 µs a quarry), and a quarry is a much bigger machine than
a crystal or a generator.

A rough split of the mixed run: if 100 DE crystals cost about 100 x 39 µs = 3.9 ms, the 100 DA Rift Crystals cost
the other 1.3 ms, about 13 µs each, so about a third of a DE crystal. This is only an estimate (the DE network in the
mixed scene is half the size, and both sides share the frame). The new kinds `de_crystals_only_200` and
`da_crystals_only_200` measure each side alone with the same layout and spacing:

```
python tools/run_client_bench.py --perf --only de_crystals_only_200,da_crystals_only_200,de_vs_da_crystals,de_generators
```

`de_generators` (idle, no fuel) is in that list on purpose: an idle generator still draws its fan but makes no
particles and no sound, so it splits the generator cost (see below).

### Measured split (commit 60236d3)

The split run on the same desktop client (baseline 0.46 ms):

| Kind | Units | Median frame ms | Avg FPS | Per unit |
| --- | --- | --- | --- | --- |
| de_crystals_only_200 | 200 DE crystals, working | 9.38 | 104 | about 45 µs a crystal |
| da_crystals_only_200 | 200 DA Rift Crystals, working | 1.30 | 730 | about 4.2 µs a crystal |
| de_vs_da_crystals | 100 + 100 | 6.56 | 150 | - |
| de_generators | 200 generators, idle | 1.29 | 735 | about 4 µs a generator |

- A DA Rift Crystal costs about 11 times less than a DE crystal, not 3 times as the estimate above guessed. The
  per-crystal draw (option 4 below, batching as in #260) is the main lever for DE crystals.
- An idle generator costs about 4 µs. The "about 61 µs working" this note gave before, and so "about 57 µs a
  generator from the working state", is wrong: the working scene also holds 200 DA Compact Cores as sinks, and their
  renderer is most of that frame (see the correction above). The working generators' own cost is
  `de_generators_working` minus `de_generator_sinks`, or `de_generators_working_plain` directly. Until then, the
  choice between options 6 and 7 is open.
- The client log had no "Failed to create new sound handle" lines, so 200 generator sounds did not run out of sound
  channels. The particles-on-Minimal and sound-off variants were not run yet.

### DE 1.47 (job/518-render-perf) results

The same desktop client, DE 1.45 against DE 1.47 from the fork's job/518-render-perf branch (frame ms; median/p99
where both were noted):

| Kind | DE 1.45 | DE 1.47 |
| --- | --- | --- |
| de_crystals_only_200 | 6.94 / 13.08 | 4.24 / 5.90 |
| de_crystals_200_working | 8.74 / 15.39 | 5.83 / 7.55 |
| de_generators (idle) | 1.52 | 0.77 |
| de_generators_working | 13.39 | 13.74 |
| de_reactor_running | 1.85 | 1.96 |
| de_energy_core_working | 1.08 / 3.10 | 1.06 / 2.11 |
| da_crystals_only_200 | 1.47 | 1.27 (noise; DA's own crystals did not change) |

No shader errors in the client log.

- DE crystals: the median drops by about 40% and the p99 by more than half (fewer per-frame objects).
- Idle generators: about half the cost (the fan).
- Working generators: no change, because the sinks dominate that scene (see the correction under "Client cost"). With
  the idle generators at 0.77 ms, about 13 ms of the 13.74 ms is the 200 DA Creative Compact Cores' renderer while
  they fill, about 65 µs a core. That is a DA-side finding: DA's Compact Core renderer, not DE, is the large cost in
  that scene. `de_generator_sinks` and `de_generators_working_plain` confirm it.
- Reactor and energy core: about the same (the core's p99 is lower).

### Likely causes, read from the DE jar (client code)

These come from reading DE 1.45's and Brandon's Core's classes (`javap`). Nothing was changed.

**Crystals (Relay, I/O and Wireless).** Two parts, both every frame:

1. The crystal block renderer, `RenderTileEnergyCrystal`, is a block entity renderer (not a baked model). It is culled
   normally (no `getRenderBoundingBox` or `shouldRenderOffScreen` override, vanilla view distance). But for every
   crystal in view, every frame, `extractRenderState` makes a new `ExtractedModel.Capture` and `PoseStack` and runs the
   crystal OBJ through CodeChicken Lib's vertex pipeline again (`extractGeometry`, `DEModelEmission.render`), with new
   `Matrix4` and `Vector3` objects. Within about 64 blocks it uses DE's crystal shader (`crystalType`, shader
   `DEShaders.ENERGY_CRYSTAL`; the colour and flow are set on the shared shader before each crystal). Brandon's Core
   keeps those per-crystal values by making a new render type for each crystal each frame: `ShaderDraw.capture` (from
   `ExtractedModel.Capture.getBuffer`) copies the shader's values into a new `RenderType`, `ExtractedModel.submit`
   makes a second one with the pose (`ShaderDraw.withPose`), and `ShaderDraw.draw` creates and closes a GPU uniform
   buffer for it. So each crystal is its own draw call with its own buffer, and 200 crystals are about 200 draws a
   frame, none of them shared. This is the same problem DA fixed for its own crystals in #260 (and job 21 R1 for the
   per-frame geometry).
2. The crystal effects (`CrystalFXRenderer`, fed by `ENetFXHandlerClient.update` from each crystal's client tick):
   one static effect per crystal (`CrystalFXRing` for Relays and Wireless, `CrystalFXIO` for I/O) and one
   `CrystalFXBeam` per link end. The 200 crystal network has 297 links, so about 594 beams plus 200 rings. Each frame
   `CrystalFXRenderer.extract` asks every live effect for its vertices. There is no frustum or distance check there, so
   effects behind the camera are built too. A ring draws 20 to 100 small particles (more when close), 8 vertices each,
   with several `Math.cos`/`sin` and `Random` calls per particle; a beam is 16 to 24 vertices. That is in the order of
   100,000 vertices built on the CPU each frame at 200 crystals. In 1.45 these are grouped by texture, so they are only
   a few draw calls.

   `ENetFXHandlerClient.update` also looks up each beam's flow with `LinkedList.indexOf` each client tick. That is
   small (at most 16 links a crystal) and not per frame.

Estimate for 200 working crystals: the per-crystal draws and their allocations are the larger part (about half to
two thirds), the effect vertices most of the rest. The p99 of 17.4 ms against a median of 8.2 ms points at garbage
collection from the per-frame objects. The crystal effect packets (2 a second) cost nothing that shows in frame time.

**DA Rift Crystals (for comparison).** DA's renderer (`RiftModel` through `CrystalCache`) captures the crystal's
geometry once and only places it each frame. With "Batched draws" on (the default, #260), `AuroraBatch` puts up to 128
crystals into one draw with one parameter buffer, so 200 Rift Crystals are about 2 draws. The Rift Crystals on a
channel have no per-crystal ring effect and no beams in this scene.

**Generators.** Three parts:

1. The fan: `RenderTileGenerator` is a block entity renderer, culled normally. For each generator in view, every frame,
   `submit` makes a new `IconTransformation` and `SpriteId` and runs the fan model (`generator_fan.obj`, doubled by
   `backfacedCopy`) through CodeChicken Lib's pipeline with `LightModel.standardLightModel` (lighting worked out per
   vertex on the CPU), with new `Matrix4`, `Rotation`, `Scale` and `Vector3` objects. It uses a plain vanilla render
   type (`entitySolid` on the block atlas), so the generators share one draw; the cost is CPU work per vertex. The fan
   is drawn the same way when the generator is idle.
2. Particles: `TileGenerator.updateSoundAndFX` (client tick) spawns smoke and DE flame particles for each active
   generator within 16 blocks of the player. In the default Normal mode that is about 0.6 particles a tick a generator.
   About 70 of the 200 bench generators are that close to the camera, so about 40 new particles a tick and several
   hundred alive at once (vanilla smoke has collision physics).
3. Sound: `GeneratorSoundHandler` keeps one looping sound per active generator, so 200 sounds play and tick at once.
   That is close to the sound engine's channel limit; if it runs out, the client log fills with "Failed to create new
   sound handle" and the handlers retry each tick.

No block-state flips happened in this scene (all 200 stayed active), so no chunk sections were rebuilt. In a base
where generators stop and start, each `ACTIVE` flip through `setBlockAndUpdate` re-meshes the section on the client
as well.

Estimate: the fan geometry and the particles are probably the two big parts, with the fan the larger. This is the
least certain of the estimates: `de_generators` (idle) on the client gives the fan alone, and a run with particles set
to Minimal gives the particle part.

**Reactor.** `RenderTileReactorCore` returns true from `shouldRenderOffScreen`, has a view distance of 256 and a
29-block render box, so it is drawn whenever it is within 256 blocks, even behind the player. Each frame it runs the
core model (`reactor_core.obj`, 484 quads) through CodeChicken Lib's pipeline twice (core and shield), each with its
own shader render type (`REACTOR_CORE_TYPE`, `REACTOR_SHIELD_TYPE`, new copies each frame as above), and builds the
stabilizer and injector beams (`renderShaderBeam`, triangle strips of 100 or 600 sides, `REACTOR_BEAM_TYPE`). The
stabilizers and the injector have their own renderer (`RenderTileReactorComponent`, moving rotors). The large core and
shield shaders also cost GPU fill when the core covers much of the screen. One reactor is about 1.3 ms; a base has
one or two, so this matters less than crystals or generators.

**Energy core.** `RenderTileEnergyCore` also returns true from `shouldRenderOffScreen` and has a view distance of 256
(capped by DE's `blockEffectRenderDistance` client setting). Each frame it draws the core (`energy_core_model.obj`, 320
quads, with a shader render type) and each stabilizer's large model and beam; the pylons (`RenderTileEnergyPylon`) and
stabilizers have their own renderers, and working stabilizers spawn energy particles. About 0.6 ms for one core.

**Fusion.** About 25 µs a crafting core. Nothing to do.

### Options for the owner

DA-side options do not touch DE. Changes in the DE fork are the owner's call.

| Option | Where | Expected gain | Risk |
| --- | --- | --- | --- |
| 1. Measure the splits first: run the command above (`de_crystals_only_200`, `da_crystals_only_200`, `de_generators`), and `de_generators_working` once with particles on Minimal and once with sound off | DA bench, no change | Tells which generator part to fix and confirms the DE/DA crystal ratio | None |
| 2. Say it in the docs: DE crystal networks cost client frame time (about 40 µs a crystal in view in DE 1.45); the generators' working cost is still to be measured (the old 60 µs was mostly DA's sink cores); DA's Rift Crystals do the same job at about a third of the cost | DA docs (at the end of the queue, as docs go last) | Players can choose; no code | None |
| 3. A DA client renderer for DE's crystal blocks, using DA's `CrystalCache` and `AuroraBatch` (registered from DA for DE's block entity type) | DA, no DE code changed | About half the crystal cost (the per-crystal draws), so about 3 to 4 ms at 200 crystals | Medium: it changes how DE's crystals look, replaces DE's renderer from outside, and can break when DE changes; the owner's art rules apply |
| 4. Crystal block renderer in the fork: capture the crystal geometry once and batch the shader draws, as DA did in job 21 R1 and #260 (Brandon's Core port.7 already has `ShaderDraw.capture(type, extra)` for this) | DE fork | About half the crystal cost, 3 to 4 ms at 200 | Medium: shader layout change in DE; needs the same care as #260 |
| 5. Crystal effects in the fork: skip effects outside the view in `CrystalFXRenderer.extract`, draw fewer ring particles further away, and keep a ring's vertices for the tick instead of building them each frame | DE fork | 1 to 3 ms at 200 crystals, more when much of the network is behind the camera | Low: same look in view |
| 6. Generator fan in the fork: capture the fan once and place it with the pose, as DA's crystals do | DE fork | Most of the fan part (to be confirmed by option 1) | Low |
| 7. Generator particles and sound in the fork: fewer particles (or only in view), and one shared sound for a group of nearby generators | DE fork | The particle and sound part (to be confirmed by option 1) | Low; sound changes are audible |
| 8. Reactor and energy core in the fork: cache the core and shield geometry, drop `shouldRenderOffScreen` (keep a large render box instead) | DE fork | About 0.5 to 1 ms a reactor; less for a core | Low to medium: beams that cross the screen edge must still show |

A sensible order: 1 first (no risk, picks between 6 and 7), then 4 and 5 for crystals, which are the most common DE
block in a base.

## Limits

- Nothing draws from the running reactor. A reactor feeding a base would also move energy through its flux gates and
  its stabilizers' output, which this scene does not cover.
- A fusion craft takes about 22 s of charging plus the crafting stage at DE's own pace, so in a 40 s bench step on the
  PC some cores may finish and go idle before the step ends.
- The sources and sinks (Creative OP Capacitors and DA Creative Compact Energy Cores) are scaffolding. Their rows
  are listed but are not DE's cost.
- Crystal effect bytes are per player. The GameTest counts what one nearby player would get. With N players nearby,
  the server sends N times as much.
- Nothing failed to build. Every kind builds, works and clears in the GameTest.
