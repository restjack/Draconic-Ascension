---
navigation:
  title: "Quarry Controller"
  parent: machines/index.md
  icon: draconicascension:drake_quarry_controller
  position: 26
item_ids:
  - draconicascension:quarry_casing
  - draconicascension:quarry_crystal
  - draconicascension:drake_quarry_controller
  - draconicascension:wyvern_quarry_controller
  - draconicascension:draconic_quarry_controller
  - draconicascension:chaotic_quarry_controller
  - draconicascension:creative_quarry_controller
  - draconicascension:quarry_module_speed
  - draconicascension:quarry_module_efficiency
  - draconicascension:quarry_module_ore_scanner
  - draconicascension:quarry_module_extra_head
  - draconicascension:quarry_module_auto_smelt
  - draconicascension:quarry_module_safe_edges
  - draconicascension:quarry_module_clean_cut
  - draconicascension:quarry_module_mob_guard
  - draconicascension:quarry_module_lava_power
  - draconicascension:quarry_module_rift_output
  - draconicascension:quarry_module_overclock
  - draconicascension:quarry_remote
---

# Quarry Controller

The **Quarry Controller** is the heart of a **Crystal Quarry**. A Crystal Quarry mines a lane of chunks, an exact box or a tunnel, one chunk at a time from the top down, and puts what it mines into storage next to it.

**Not craftable yet on most servers.** This feature is still being tested, so its recipes are switched off by default. Server owners: `/da feature crystalQuarry on` (ops), or set `crystalQuarry = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`.

## How to build

Place a **Quarry Controller**, eight **Quarry Casings** round it (a 3 x 3 square, all on the same level) and the **Quarry Crystal** on top of the controller. It forms with a flash. Breaking any part stops it; the job is kept, also on a broken controller.

Seen from above (C = Quarry Casing, Q = Quarry Controller, with the Quarry Crystal on top of Q):

| | | |
|---|---|---|
| C | C | C |
| C | Q | C |
| C | C | C |

Once it is built the controller is boxed in: use any casing or the crystal to open its screen or put a module in. Used while not formed, it says what is missing.

Power and storage go on any casing. It never drops items: when the storage is full it holds them and waits.

## Tiers

| Tier | Blocks a second | Energy a block | Distance fee | Lane width | Box side | Heads | Module slots | Stores |
|---|---|---|---|---|---|---|---|---|
| Drake | 2 | 5,000 OP | 2% a chunk | 1 chunk | 32 | 1 | 2 | 2M OP |
| Wyvern | 4 | 4,000 OP | 2% a chunk | 1 chunk | 64 | 1 | 4 | 8M OP |
| Draconic | 16 | 3,200 OP | 2% a chunk | 2 chunks | 128 | 2 | 6 | 32M OP |
| Chaotic | 64 | 2,500 OP | 1% a chunk | 3 chunks | 192 | 3 | 8 | 128M OP |
| Creative | 128 | free | none | 3 chunks | 192 | 3 | all built in | - |

These are the defaults; server owners can change them in the `[crystalQuarry]` section of `config/draconicascension-server.toml`.

## Modes

- **Lane**: pick a direction, how many chunks along it, Turn (come back one lane width over) and the depth.
- **Box**: an exact box (width, length and height) on a side of the quarry, or marked with the Laser Drill. It may start above the quarry to cut into a hill.
- **Tunnel**: a square tunnel 3 x 3 to 9 x 9 at a set Y, up to 1024 blocks long, with a floor and torches from the storage next to it.

The Setup page picks what the job does: **Dig** (mine it all), **Ores**, **Drain** or **Fill**.

**Ores only** (every mode): mines only the ores and puts their stone back, so the ground stays whole. It needs no module and costs no extra power.

**Drain** (Drain only, needs Liquid Void): only clears the water and lava in the area into a tank (or away) and mines nothing else, to empty a lake or a lava pool.

**Fill** (Restore only, Box or Lane, needs Restore): mines nothing and fills the area back. The shape comes from this quarry's saved ground, else the world seed, else level ground like the land around it. It fills only air below the old ground, never your builds, and costs only the Restore cost.

## Water and lava

Liquids in the area never pour into the pit. Before the quarry mines a layer, the water in it and in the layer above freezes to packed ice, lava sources turn to obsidian and flowing lava to cobblestone. Then they are mined like other blocks: packed ice gives nothing without Silk Touch, obsidian gives obsidian. A waterlogged block is drained first. Each liquid made solid costs as much power as a block.

Liquid outside the area is never touched. Where water or lava sits just outside the edge, the edge block is mined and its spot sealed with the liquid made solid; with **Safe Edges** the edge block stays instead. While a chunk is mined, its sides facing parts of the area not yet mined are sealed the same way. At the end, each block it made solid that no liquid touches any more is mined, so only the outer edge with liquid still outside stays sealed. Liquid Void (to a tank) and Lava to Power (to energy) take the liquid first when they are fitted. Other fluids are stepped over.

Press **Start**. Stop keeps the job; Clear drops it. **Queue** adds the setup to the queue (up to 6 jobs); the next one starts when a job finishes.

A job may touch at most 144 chunks (12 x 12). The Setup estimate, the Job page and this limit all count the chunks the job touches: a box off the chunk grid touches more chunks than its area (a 16 x 16 box can touch 4).

It waits (never skips) at the world border, spawn protection, claimed chunks and chunks under someone else's Ward Crystal.

## Power

Each block costs the tier's energy plus the distance fee for each chunk between the controller's chunk and the chunk being mined. Power goes into any casing. The quarry always shows its energy in OP.

The energy bar and the Job page show the draw now, in OP a tick. A Creative quarry needs no power: its bar is full and says Creative: free.

## Chunk loading

The quarry keeps its own chunk and the chunk it mines loaded; a finished chunk lets go at once. Out of power, only its own chunk stays. A quarry whose owner has been offline for 7 days pauses and lets its chunks go until they log in. Server owners can also let quarries work only while their owner is online.

## Modules

Use a module on the controller to put it in; the Modules page shows them. Each tooltip names the lowest tier it fits and its power cost.

From the Laser Drill: Fortune, Silk Touch, Shears, Liquid Void, Muffler, Filter and Restore (their tooltip says "Fits a Laser Drill or a Crystal Quarry"). Fortune, Silk Touch and Shears work as in the drill. The others differ:

- **Liquid Void**: water and lava in the area are cleared before mining; a source goes into a tank touching the quarry when one has room. Drain only needs it.
- **Muffler**: the frame and the quarry play their sounds at a fifth.
- **Filter**: drops set to Void are destroyed, the rest go to storage. Copy the boxes from a drill on the Modules page.

- **Restore**: it powers Restore, Fill (Restore only) and the Job page's Restore, with blocks from what the quarry mines and its storage. The quarry fills the holes back to the land's first shape (from the world seed; where that can't be read, level ground up to where it was, with its top block such as grass on top). It never makes blocks from nothing (Creative does). Short of blocks, it fills what it can and says how many spots were left open. Each block put back costs some power. It only fills air the job made, never blocks placed since, and not in a Tunnel.

### Restore tab

- **Material**: Dirt and stone, or Original (the real blocks, as the Laser Drill; more power).
- **Timing**: Each chunk (fills a chunk right after mining it) or After job (one pass at the end).
- **Take from**: Mined, Mined + store, or Storage.
- **Reserve**: stacks of each item it never takes from storage.
- **Items**: a switch each. Dirt, stone and cobblestone are on at first.
- It keeps the dirt and stone it mines in a buffer for Restore. Ores and the rest go to storage.
- The estimate shows what the land needs and what it has to hand.
- **Restore now** fills the last finished job's area back, the same way as Fill.

### Sides tab

- The quarry and the storage touching it, in 3D. Drag to turn.
- Click a chest or tank to change it: Out (drops), In (feeds Restore), Both or Off.
- At first a Rift Vault is Both and other storage is Out.
- The settings stay on the controller when you break it.

The quarry's own:

- **Speed** and **Efficiency** stack (up to 1 / 2 / 3 / 4 by tier). Speed: 50% more blocks a second each, 50% more power a block each. Efficiency: 20% less power a block each, 25% slower each.
- **Ore Scanner** (Wyvern and up): skips a chunk with no ores.
- **Extra Head** (Draconic and up): one more head that mines its own chunk at the same time.
- **Auto-Smelt** (Wyvern and up): ores come out smelted.
- **Safe Edges**: leaves a wall where the edge holds back water, lava, sand or gravel (water and lava on the edge itself freeze into that wall).
- **Clean Cut**: puts stone back where sand or gravel would fall in.
- **Mob Guard**: torches on the floor of each finished chunk.
- **Lava to Power** (Draconic and up): lava in the area becomes energy.
- **Rift Output** (Draconic and up): drops go straight to a Rift Vault channel.
- **Overclock** (Chaotic only): twice the speed for three times the power a tick (+50% a block), only if the server allows it (off by default).

## Info features

These are built in: no module and no power.

- **Quarry Remote**: sneak and use it on the quarry to link it. While you hold it, it shows the state, job %, time left, power a tick and how full the storage is, from any distance. Use it in the air for a map waypoint of the chunk being mined in chat. A quarry whose chunk is not loaded shows its last reading and how old it is.
- **Overlay**: hold a Quarry Remote or a Shield Gauntlet and look at the quarry (within 32 blocks) to see the same lines. Jade shows them too.
- **Alerts**: the owner gets a chat message when it stops for no power, full storage, a blocked chunk or a find, and when the job is done. A stop must last 5 seconds first, and the same one comes at most once every 5 minutes. **Alerts** on the Job page turns them off.
- **Stop at finds** (on by default, Job page): it stops at a spawner, a chest, a geode or a structure (not mineshafts) so you can look first. **Continue** goes on past that one find; spawners and chests are still left in place.
- **Beacon** (Job page): a beam over the chunk being mined, only on your screen.

Only the owner, their team and ops see the details; others see only the state.

## Animation

The client setting **Quarry animation** (`frameAnimation` in `config/draconicascension-client.toml`): Full (default) shows the frame, gantry, scan and ore flashes; Light shows the frame and the laser; Off shows the laser only. It mines the same whatever you pick.
