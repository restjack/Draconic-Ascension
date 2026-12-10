# Performance pass (#223)

Status: **in progress** on branch `ui/223-perf-pass`. Server side measured on the build server; client side audited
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

## Picked for the owner

- **Range of the animated crystal look:** picked 48 blocks (client config `animatedRange`, 16 to 64). Other options:
  32 (cheaper, more visible switch), 64 (the old look: the far look never shows).
- **Idle guard limit:** at most one sync packet a second per idle block (a clock or countdown may tick once a second).
  Other option: zero (would forbid a once-a-second countdown on a screen-less block).

## Decorative crystal (#224, parked)

When it is built it should be a still model by default: a baked block model (no block entity, no renderer), so a
hall of them costs nothing per frame. An animated look, if wanted, is an option that uses the same far look and
range as the other crystals.

## Left after this job

- [ ] In-game FPS and frame time before / after in a stress world (owner's PC).
- [ ] Follow-up issues from the report (batching, prebuilt geometry, allocations, light flapping, lamps).
