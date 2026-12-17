# Crystal Quarry (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `crystalQuarry`, **off** by
default (new in #511). The full in-game page is
`assets/draconicevolution/guides/draconicevolution/guide/machines/crystal_quarry.md` (title "Quarry Controller").
Numbers are the defaults in `[crystalQuarry]` in `config/draconicascension-server.toml`.

## What it does

A 3 x 3 multiblock: a **Quarry Controller** in the middle, eight **Quarry Casings** round it and the **Quarry Crystal**
on top. It mines one chunk at a time from the top down, into storage touching a casing, for energy into any casing. It
never drops items: when the storage is full it holds them and waits. It waits (never skips) at the world border, spawn
protection, claimed chunks and chunks under someone else's Ward Crystal.

| Tier | Blocks a second | Energy a block | Distance fee | Lane width | Box side | Heads | Module slots | Stores | Input |
|---|---|---|---|---|---|---|---|---|---|
| Drake | 2 | 5,000 OP | 2% a chunk | 1 chunk | 32 | 1 | 2 | 2M OP | 20k OP/t |
| Wyvern | 4 | 4,000 OP | 2% a chunk | 1 chunk | 64 | 1 | 4 | 8M OP | 80k OP/t |
| Draconic | 16 | 3,200 OP | 2% a chunk | 2 chunks | 128 | 2 | 6 | 32M OP | 320k OP/t |
| Chaotic | 64 | 2,500 OP | 1% a chunk | 3 chunks | 192 | 3 | 8 | 128M OP | 1.28M OP/t |
| Creative | 128 | free | none | 3 chunks | 192 | 3 | all built in | - | - |

The distance fee is added to a block's cost for each chunk between the controller's chunk and the chunk being mined.

- **Modes:** Lane (a direction, a length in chunks and a depth; Turn was removed in #532, old Turn lanes load as Boxes), Box (an exact
  box on a side of the quarry or marked with the Laser Drill, may start above it) and Tunnel (3 x 3 to 9 x 9 at a set
  Y, up to 1024 long, with a floor and torches from storage).
- **Cap and queue:** one job covers at most 144 chunks (`maxChunks`, a box in whole chunks). The queue holds 6 jobs;
  the next starts when one finishes.
- **Chunk loading** (`chunkLoading`, on): its own chunk and the chunk being mined; a finished chunk lets go at once,
  and out of power only its own chunk stays. `onlyWhileOwnerOnline` (off) pauses it while the owner is offline. A
  quarry whose owner has been offline 7 days (`forgottenAfterDays`) pauses and lets all its chunks go until they log in.
- **Modules** (used on the controller): the Laser Drill's Fortune, Silk Touch, Shears, Liquid Void, Muffler, Filter
  and Restore, and the quarry's own Speed and Efficiency (stack 1 / 2 / 3 / 4 by tier), Ore Scanner and Auto-Smelt
  (Wyvern and up), Extra Head, Lava to Power and Rift Output (Draconic and up), Safe Edges, Clean Cut, Mob Guard and
  Overclock (Chaotic only, `allowOverclock` off; 2x speed for 3x power a tick, +50% a block). Speed adds +50% a block each (the same power rule). Most add a share to the cost a block; Efficiency takes some off (`[crystalQuarry.moduleCost]`).
  Restore fills the holes back after the job (the seed's shape, or level ground with its top block), from the dirt and
  stone in the storage; each block put back costs `moduleCost.restore` percent of a block. The old Ores only switch
  was removed (#533): dig with Restore's Put land back As it digs to take the ores and keep the land.
- **Water and lava** (#516, built in): before a layer is mined, the water and lava in it and in the layer above (inside
  the area only) are made solid: water to packed ice (no drop without Silk Touch), lava sources to obsidian, flowing
  lava to cobblestone; a waterlogged block is drained. Then they are mined as blocks, so nothing pours into the pit.
  Each liquid made solid costs `liquidSolidifyPercent` percent of a block (100). Liquid outside the area is never
  touched: an edge block with water or lava just outside is mined and its spot sealed with that liquid made solid
  (Safe Edges keeps the block instead). Liquid Void and Lava to Power take the liquid first. Other fluids are stepped
  over. **Drain only** (Setup page, needs Liquid Void) only clears the liquid and mines nothing else.

## Info features

Built in, no module and no power. The owner, their team and ops see the details; others see only the state.

- **Quarry Remote** (crafted, own item): sneak + use on the quarry links it. Held, it shows the state, job %, time
  left, power a tick and storage fill from any distance and dimension. Use in the air: a map waypoint of the chunk
  being mined in chat (JourneyMap's chat form). A quarry whose chunk is not loaded shows its last reading and its age
  (kept until the server restarts).
- **Overlay:** hold a Quarry Remote or a Shield Gauntlet and look at the quarry within 32 blocks. Jade shows the same
  lines.
- **Alerts:** a chat message to the owner on no power, storage full, blocked, a find, and job done. A stop must last
  5 seconds, and the same one comes at most once every 5 minutes. The Job page's Alerts switch mutes them.
- **Stop at finds** (on by default): it stops at a spawner, a chest, a geode or a structure (not mineshafts).
  Continue goes past that one; spawners and chests are still left in place.
- **Beacon:** a beam over the chunk being mined, on the owner's screen only (Job page switch).

## Look

The frame: pylons at the chunk's corners, rails, a gantry with the mining laser, a scan light, ore flashes and a
finish beacon; it folds and walks to the next chunk. Client setting `frameAnimation` in
`config/draconicascension-client.toml`: FULL (default), LIGHT (frame and laser) or OFF (laser only).

## Recipes

Quarry Casing (4): Draconium Ingots, Infused Obsidian and a Draconium Block. Quarry Crystal: amethyst blocks, Draconium
Ingots and a Basic Relay Crystal. Drake Quarry Controller: a Diamond Pickaxe, Draconium Cores, Draconium Ingots, a
Draconium Block and a Redstone Block. Each tier above: fusion of the controller below with that tier's cores, energy
cores and more. Quarry Remote: an amethyst shard, Draconium Ingots, a glass pane and redstone.

## Config

`[crystalQuarry]` in the server file: `chunkLoading`, `onlyWhileOwnerOnline`, `maxChunks`, `forgottenAfterDays`; per
tier `blocksPerSecond`, `opPerBlock`, `feePercentPerChunk` and the rest; `[crystalQuarry.moduleCost]` and
`[crystalQuarry.moduleEffect]`. The switch: `crystalQuarry` in `[features]` of `config/draconicascension-common.toml`.
