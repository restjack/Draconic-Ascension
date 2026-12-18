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
| `de_generators_working` | 200 Generators burning coal, each with a Creative Compact Energy Core next to it as a sink. |
| `de_vs_da_crystals` | Client only: 100 DE crystals (a working network, as above) on the left and 100 DA Rift Crystals (one Creative crystal feeding a channel, the rest Out) on the right, for an FPS check of one against the other. |

The Creative OP Capacitors and Creative Compact Energy Cores are scaffolding. They appear in their own rows below and
should not be counted against DE's blocks.

## How to run it

On the PC, from the DA checkout:

```
python tools/run_client_bench.py --perf --only de_vs_da_crystals
python tools/run_client_bench.py --perf --only de_crystals_200_working,de_energy_core_working,de_reactor_running,de_fusion_working,de_generators_working
python tools/run_server_bench.py --only de_crystals_50,de_crystals_50_working,de_crystals_100,de_crystals_100_working,de_crystals_200,de_crystals_200_working,de_energy_core,de_energy_core_working,de_reactor,de_reactor_running,de_fusion,de_fusion_working,de_generators,de_generators_working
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
