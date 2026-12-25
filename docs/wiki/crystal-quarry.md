# Crystal Quarry (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `crystalQuarry`, **on** by
default (new in #511). The full in-game page is
`assets/draconicevolution/guides/draconicevolution/guide/machines/crystal_quarry.md` (title "Quarry Controller").
Numbers are the defaults in `[crystalQuarry]` in `config/draconicascension-server.toml`.

## What it does

A flat 3 x 3 multiblock: a **Quarry Controller** in the middle, eight **Quarry Casings** round it on the same level and
the **Quarry Crystal** on top of the controller. Formed, the casings' stripes glow as one ring and the crystal pulses
with the state. Use any part to open the screen. It mines a lane of chunks, a box or a tunnel, one chunk at a time from
the top down, into storage touching a casing. Power goes into the controller, any casing or the crystal. It never
drops items: when the storage is full it holds them and waits. It waits (never skips) at the world border, spawn
protection, claimed chunks and chunks under someone else's Ward Crystal.

| Tier | Blocks a second (a head) | Energy a block | Distance fee | Lane width | Box side | Heads at most | Module slots | Stores | Input | Draw, one head |
|---|---|---|---|---|---|---|---|---|---|---|
| Drake | 1 | 5,000 OP | 2% a chunk | 1 chunk | 32 | 1 | 2 | 2M OP | 20k OP/t | 250 OP/t |
| Wyvern | 2 | 4,000 OP | 2% a chunk | 1 chunk | 64 | 1 | 4 | 8M OP | 80k OP/t | 400 OP/t |
| Draconic | 6 | 3,200 OP | 2% a chunk | 2 chunks | 128 | 2 | 6 | 32M OP | 320k OP/t | 960 OP/t |
| Chaotic | 16 | 2,500 OP | 1% a chunk | 3 chunks | 192 | 3 | 8 | 128M OP | 1.28M OP/t | 2,000 OP/t |
| Creative | 48 | free | none | 3 chunks | 192 | 3 | all built in | - | - | free |

The draw is near the controller with no modules; each Extra Head adds half as much again (half a head's speed, `extraHeadPercent`). The distance fee is added to a
block's cost for each chunk between the controller's chunk and the chunk being mined; modules add their share.

## The screen

- **Setup:** Shape **Lane** (Where = direction, Length in chunks), **Box** (Where = a side of the quarry with Start
  after, or marked with the Laser Drill; Size width x length with -/+; Top Y may be above the quarry; Quick shape
  Flatten, Basement, Clear sky) or **Tunnel** (3 x 3 to 9 x 9, Floor at Y, up to 1024 long, floor and torches from
  storage, Start after or a marked start). **Mark** links the Laser Drill in either hand; then sneak + use it on two
  corners (Box) or on the start and a block further along (Tunnel). **Depth to Y** with **Max** (the deepest Y it can
  reach). **Mine** (Lane and Box): Everything, or Drain only (needs Liquid Void; sources go to a tank touching a casing, side Out or Both, else are voided). **Show area in world** outlines the
  area, with fainter lines on the chunk borders inside it. The estimate gives chunks, blocks, energy and time. One job
  touches at most 144 chunks (`maxChunks`). **Start**, or **Add to queue** (up to 6 jobs).
- **Jobs:** the card (name, progress and time left, chunk, heads, power; a warning only when one applies; a done
  summary that stays until the next job or **Cancel job**; the **Finds** list), **Up next** (time each, move, take out,
  total; click one to edit it on Setup and Save it back), the map (green done, violet mining, grey waiting, gold ores,
  white ring on the controller's chunk, north arrow) and Start / Stop / Cancel job / Restore.
- **Modules:** what is in, each with its OP/t now, and a base + modules = total line. The **All modules** side button
  lists every kind, what it does, its power, how many fit here and its state; a click opens JEI.
- **Restore:** needs the Laser Drill's Restore module (else greyed, "Needs the Restore module"). **Put land back**: Off
  (default) or As it digs (each chunk is filled back before the next). **Fill with**: Like before (saved ground, else
  the seed, else level ground; caves stay open, ores come back as stone) or Dirt and stone (solid, grass on top). Dirt
  and stone come from the held items and the storage on any side but Off; cobblestone goes down as stone. Needs and
  has lines; "Waiting for blocks" when short. The **Restore** button (also on Jobs) fills a job's area or the Setup
  area and mines nothing; press twice. Each block put back costs `moduleCost.restore` percent of a block (10). It only
  fills air, never in a Tunnel, and never makes blocks from nothing (Creative does).
- **Sides:** a 3D view of the quarry and the storage touching it; click one for Out, In, Both or Off. A Rift Vault
  starts as Both, other storage as Out.
- **Quarry settings** (bell side button): **Alerts** Off (default) / Problems / Problems + done (chat to the owner on no
  power, storage full, blocked, waiting for blocks; a stop must last 5 seconds, the same one at most once every 5
  minutes); **Beacon** (off by default; violet works, amber waits, red problem, green done); **Keep structures and
  geodes** (on: structure pieces (not mineshafts or fossils), geodes and dungeon walls are left whole); **Sound volume** 100 / 50 /
  20% / off; **Auto-throttle** (off by default: short of power it mines slower to match what comes in, keeping a little
  in its store, instead of stopping and starting); **Power cap** (the most OP/t it may use; it mines slower to stay
  under it, the store still fills as fast; No cap by default); **Comparator** Job progress (default) / Power store.
  The quarry never stops at a find: spawners and storage are always left, and each find goes on the list.
- **Control:** the shared redstone control (signal on the controller or any casing). A comparator reads 0 with no
  job, 1 to 14 while mining, 15 when done; with **Comparator** set to Power store it reads the store's fill instead (0
  empty, 15 only when full).

## Modules

From the Laser Drill: Fortune, Silk Touch, Shears, Liquid Void, Filter and Restore. The quarry's own: Speed and
Efficiency (stack 1 / 2 / 3 / 4 by tier; Speed +50% blocks a second and +50% power a block each, Efficiency 20% less
power a block and 25% slower each), Ore Scanner and Auto-Smelt (Wyvern and up), Extra Head (Draconic and up: all heads
mine the same chunk, a strip each), Lava to Power and Rift Output (Draconic and up; items to a Rift Vault channel, liquid sources to a Rift Tank channel), Clean Cut and Mob Guard. Costs are
in `[crystalQuarry.moduleCost]`, effects in `[crystalQuarry.moduleEffect]`. Overclock, Safe Edges and the Laser Muffler
no longer go in a quarry (#530); one fitted in an old world comes out into its storage, and a Muffler that was on
becomes 20% Sound volume.

## Water and lava

Built in (#516): before a layer is mined, the water and lava in it and in the layer above (inside the area only) are
made solid: water to packed ice (no drop without Silk Touch), lava sources to obsidian, flowing lava to cobblestone; a
waterlogged block is drained. Then they are mined as blocks, so nothing pours into the pit. Each liquid made solid costs
`liquidSolidifyPercent` percent of a block (100). Liquid outside the area is never touched: an edge block with water or
lava just outside is mined and its spot sealed with that liquid made solid. Liquid Void (to a tank) and Lava to Power
(to energy) take the liquid first. Other fluids are stepped over. A top-layer block under sand or gravel stays unless
Clean Cut is on.

## Chunk loading and info

- **Chunk loading** (`chunkLoading`, on): its own chunk and the chunk being mined; out of power or paused by redstone
  only its own chunk stays. `onlyWhileOwnerOnline` (off) pauses it while the owner is offline. A quarry whose owner has
  been offline 7 days (`forgottenAfterDays`) pauses and lets all its chunks go until they log in.
- **Quarry Remote** (crafted): sneak + use on the quarry links it. Held, it shows the state, job %, time left, power a
  tick and storage fill from any distance and dimension. Use in the air: a map waypoint of the chunk being mined in
  chat. A quarry whose chunk is not loaded shows its last reading and its age.
- **Overlay:** hold a Quarry Remote or a Shield Gauntlet and look at the quarry within 32 blocks. Jade shows the same
  lines. The owner, their team and ops see the details; others see only the state.

## Look

The Swarm (#521): client setting `frameAnimation` in `config/draconicascension-client.toml` ("Quarry animation"). FULL
(default): a big crystal over the controller sends out a cluster of shards for each head, their beams meet on the
block being mined, sparks drift home and small markers show the chunk's corners. LIGHT: the same without sparks. OFF:
each head's beam only. Mined blocks break with their own sound and particles.

## Recipes

Quarry Casing (4): Draconium Ingots, Infused Obsidian and a Draconium Block. Quarry Crystal: amethyst blocks,
Draconium Ingots and a Basic Relay Crystal. Drake Quarry Controller: a Drake Pickaxe, Draconium Cores, Draconium
Ingots, a Draconium Block and a Wyvern Energy Controller (with `drakeGear` off: a Diamond Pickaxe and one more
Draconium Core in its place). Each tier above: fusion of the controller below with that tier's cores, energy cores and
more. Quarry Remote: an amethyst shard, Draconium Ingots, a glass pane and redstone.

## Config

`[crystalQuarry]` in the server file: `chunkLoading`, `onlyWhileOwnerOnline`, `maxChunks`, `forgottenAfterDays`,
`liquidSolidifyPercent`; per tier `blocksPerSecond`, `opPerBlock`, `feePercentPerChunk`, `laneWidth`, `maxBoxSide`,
`bufferOP` and `inputPerTick`; `[crystalQuarry.moduleCost]` and `[crystalQuarry.moduleEffect]`. The switch:
`crystalQuarry` in `[features]` of `config/draconicascension-common.toml`.
