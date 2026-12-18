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
  - draconicascension:quarry_module_clean_cut
  - draconicascension:quarry_module_mob_guard
  - draconicascension:quarry_module_lava_power
  - draconicascension:quarry_module_rift_output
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

Power can go into the controller, any casing or the Quarry Crystal of a formed quarry. Storage goes on any casing. It never drops items: when the storage is full it holds them and waits.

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

- **Lane**: pick a direction, how many chunks along it and the depth (**Max** goes straight to the bottom of the world). For a wider area, use a Box.
- **Box**: an exact box (width and length, and Top Y and Depth to Y for its height) on a side of the quarry, centred on it and **Start after** blocks out, or marked with the Laser Drill (**Mark** on the Setup page links the drill in your hand). It may start above the quarry to cut into a hill. **Quick shape** fills the fields for you: Flatten, Basement (from the quarry's corner) or Clear sky.
- **Tunnel**: a long passage for travel, 3 x 3 to 9 x 9 at a set Y, up to 1024 blocks long, with a floor and torches from the storage next to it. **Start after** begins it some blocks further out along its way, or mark its start anywhere in range with a linked Laser Drill (sneak + use on the start block, then on a block further along its way).

The Setup page's **Mine** row (Lane and Box; a Tunnel always digs) picks what the job takes: **Everything**, or **Liquids only** (needs Liquid Void): only the water and lava in the area go into a tank (or away) and nothing else is mined, to empty a lake or a lava pool.

To take the ores and keep the land whole, dig with the **Restore** module and Put land back set to As it digs (the Restore tab).

## Water and lava

Liquids in the area never pour into the pit. Before the quarry mines a layer, the water in it and in the layer above freezes to packed ice, lava sources turn to obsidian and flowing lava to cobblestone. Then they are mined like other blocks: packed ice gives nothing without Silk Touch, obsidian gives obsidian. A waterlogged block is drained first. Each liquid made solid costs as much power as a block.

Liquid outside the area is never touched. Where water or lava sits just outside the edge, the edge block is mined and its spot sealed with the liquid made solid; with **Safe Edges** the edge block stays instead. While a chunk is mined, its sides facing parts of the area not yet mined are sealed the same way. At the end, each block it made solid that no liquid touches any more is mined, so only the outer edge with liquid still outside stays sealed. Liquid Void (to a tank) and Lava to Power (to energy) take the liquid first when they are fitted. Other fluids are stepped over.

Press **Start** on Setup. **Add to queue** adds the setup to the queue (up to 6 jobs); the next one starts when a job finishes.

## Jobs tab

The **Jobs** tab shows the job now: its name ("Lane north, 4 x 3 chunks"), a progress bar with the percent and the time left at the pace so far, the chunk and layer, the power, and a warning only when one applies (storage full, low power, waiting for blocks). When a job ends it shows a summary (chunks, blocks mined, the time it took and the OP it used) until the next job starts. With no job it says what waits.

Under it, **Up next** lists the queued jobs with their time (point at one for its blocks and OP), up, down and remove, and the total. Click a job to load it into Setup and change it; **Save** there puts it back in its place (also while a job runs). The map shows each chunk from above, north up: green done, violet being mined, grey waiting, gold ores found (with the Ore Scanner), and a white ring on the controller's chunk. Point at a chunk for its blocks mined and ores. A one-chunk job has no map.

The buttons: **Start** (Resume a stopped job; with no job it starts the first job waiting), **Stop** (the job is kept), **Cancel job** (drops a stopped or finished job) and **Restore**.

A job may touch at most 144 chunks (12 x 12). The Setup estimate, the Jobs tab and this limit all count the chunks the job touches: a box off the chunk grid touches more chunks than its area (a 16 x 16 box can touch 4).

It waits (never skips) at the world border, spawn protection, claimed chunks and chunks under someone else's Ward Crystal.

## Power

Each block costs the tier's energy plus the distance fee for each chunk between the controller's chunk and the chunk being mined. Power can go into the controller, any casing or the Quarry Crystal of a formed quarry. The quarry always shows its energy in OP.

The energy bar and the Jobs tab show the draw now, in OP a tick. A Creative quarry needs no power: its bar is full and says Creative: free.

## Chunk loading

The quarry keeps its own chunk and the chunk it mines loaded; a finished chunk lets go at once. Out of power, only its own chunk stays. A quarry whose owner has been offline for 7 days pauses and lets its chunks go until they log in. Server owners can also let quarries work only while their owner is online.

## Modules

Use a module on the controller to put it in; the Modules page shows them, each with the power it adds now in OP/t and a total line (the quarry alone, what the modules add, the total). Each tooltip names the lowest tier it fits and its power cost. The **All modules** side button lists every module the quarry takes: what it does, its power, how many fit at this tier, and whether it is in (on or off), fits, or needs a higher tier. Click a row to see its recipe in JEI.

Built in, no module needed: the edge seal (water and lava at the edge freeze into a wall, and a block on the top layer with sand or gravel right above it stays, so nothing falls in), and the **Sound volume** (in **Quarry settings**, the bell button at the side: 100%, 50%, 20% or off, for the frame and the quarry's own sounds).

From the Laser Drill: Fortune, Silk Touch, Shears, Liquid Void, Filter and Restore (their tooltip says "Fits a Laser Drill or a Crystal Quarry"). Fortune, Silk Touch and Shears work as in the drill. The others differ:

- **Liquid Void**: water and lava in the area are cleared before mining; a source goes into a tank touching the quarry when one has room. Drain only needs it.
- **Filter**: drops set to Void are destroyed, the rest go to storage. Copy the boxes from a drill on the Modules page.

- **Restore**: it puts the land back. The Restore tab's Put land back and the Restore button need it; without it they are greyed and say "Needs the Restore module". It never makes blocks from nothing (Creative does). Each block put back costs some power. It only fills air, never blocks placed since, and not in a Tunnel.

### Restore tab

- **Put land back**: Off (at first) or As it digs: once a chunk is mined, the quarry fills it back before it moves on to the next.
- **Fill with**: Like before (the land's own shape: its saved ground, else the world seed, else level ground like the land around it; caves stay open, ores come back as stone) or Dirt and stone (every gap up to the old ground made solid, grass on top).
- The blocks come from the storage, where the mined blocks go anyway (any side but Off). Only dirt there: it fills with dirt. Only stone: stone. Both: dirt on top and stone below; when one runs out, the other is used. Cobblestone counts as stone and goes down as real stone (cobbled deepslate as deepslate).
- Out of blocks, it waits ("Waiting for blocks") and carries on when more arrive.
- The needs and has lines show what the land needs back and the dirt and stone to hand.
- **Restore** fills an area back and mines nothing: the stopped or finished job's area, or the Setup area. It works on land dug by hand too. The first press shows the cost, a second press starts it. It fills chunk by chunk, a block at a time, at the speed the quarry digs (Speed modules and Extra Heads count), with the head's beam on each block. The Jobs tab shows how many blocks are filled. The same button is on the Jobs tab.

### Sides tab

- The quarry and the storage touching it, in 3D. Drag to turn.
- Click a chest or tank to change it: Out (drops), In, Both or Off. Restore takes its dirt and stone from any of them but Off.
- At first a Rift Vault is Both and other storage is Out.
- The settings stay on the controller when you break it.

The quarry's own:

- **Speed** and **Efficiency** stack (up to 1 / 2 / 3 / 4 by tier). Speed: 50% more blocks a second each, 50% more power a block each. Efficiency: 20% less power a block each, 25% slower each.
- **Ore Scanner** (Wyvern and up): skips a chunk with no ores.
- **Extra Head** (Draconic and up): one more head. All heads work in the same chunk, each on its own strip of it, then go on to the next chunk together.
- **Auto-Smelt** (Wyvern and up): ores come out smelted.
- **Clean Cut**: mines the block under sand or gravel too and puts stone back, so nothing falls in (without it that block stays).
- **Mob Guard**: torches on the floor of each finished chunk. It only matters with Put land back Off: As it digs fills the floor back.
- **Lava to Power** (Draconic and up): lava in the area becomes energy.
- **Rift Output** (Draconic and up): drops go straight to a Rift Vault channel.

Safe Edges, Overclock and the Muffler no longer go in a quarry: the edge seal and the Sound volume are built in, and Speed does what Overclock did. One that was in a quarry comes out into its storage when the world loads.

## Info features

These are built in: no module and no power.

- **Quarry Remote**: sneak and use it on the quarry to link it. While you hold it, it shows the state, job %, time left, power a tick and how full the storage is, from any distance. Use it in the air for a map waypoint of the chunk being mined in chat. A quarry whose chunk is not loaded shows its last reading and how old it is.
- **Overlay**: hold a Quarry Remote or a Shield Gauntlet and look at the quarry (within 32 blocks) to see the same lines. Jade shows them too.
**Quarry settings** (the bell button in the side column, beside the gear and the info button) holds:

- **Alerts**: Off (the default), Problems only, or Problems + done. Problems are no power, full storage, a blocked chunk and waiting for blocks; each sends the owner a chat message. A stop must last 5 seconds first, and the same one comes at most once every 5 minutes. Problems + done also says when a job is done and the next one starts. With Alerts on, a find is named in chat too.
- **Beacon** (off by default): a beam over the chunk being mined, only on your screen. Violet while it works, amber while it waits (low power, waiting for blocks), red for a problem (blocked, storage full), green over the quarry when the job is done.
- **Keep structures and geodes** (on by default): the pieces of structures (not mineshafts), geodes (the amethyst and the shell around it) and dungeon walls are left where they are. Off, those blocks are mined.
- **Sound volume**: 100%, 50%, 20% or off.

The quarry never stops at a find. Spawners, chests and other storage are always left in place. Each spawner, storage block, geode and structure goes on the job's **Finds** list: the newest shows on the Jobs tab's card, and pointing at the card lists them all.

Only the owner, their team and ops see the details; others see only the state.

## Animation

The client setting **Quarry animation** (`frameAnimation` in `config/draconicascension-client.toml`): Full (default) shows a big crystal over the controller that sends out a cluster of shards for each mining head, with their beams on the block being mined, sparks drifting home and ore flashes; Light shows the same without sparks; Off shows each head's beam only. It mines the same whatever you pick.
