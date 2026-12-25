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
  - draconicascension:quarry_module_xp_collector
  - draconicascension:quarry_remote
---

# Quarry Controller

The **Quarry Controller** is the heart of a **Crystal Quarry**. A Crystal Quarry mines a lane of chunks, an exact box or a tunnel, or flattens a build site, one chunk at a time from the top down, and puts what it mines into storage next to it. It can put the land back as it digs.

## How to build

Place a **Quarry Controller**, eight **Quarry Casings** round it (a flat 3 x 3 square, all on the same level) and the **Quarry Crystal** on top of the controller. It forms with a flash: the casings' purple stripes join into one glowing ring, and the crystal gives light and pulses (dim purple when idle, brighter while mining, amber while waiting, green when the job is done). Breaking any part stops it and the ring goes dark; the job is kept, also on a broken controller. Sneak + use a wrench on the controller to pick it up with everything: its modules, settings, queue, job, held items and stored power go back in when you place it. Broken any other way, the modules drop as items and the rest stays on the controller.

Seen from above (C = Quarry Casing, Q = Quarry Controller, with the Quarry Crystal on top of Q):

| | | |
|---|---|---|
| C | C | C |
| C | Q | C |
| C | C | C |

Once it is built the controller is boxed in: use any casing or the crystal to open its screen or put a module in. Used while not formed, it says what is missing.

**Build helper:** use a placed controller that is not formed yet, or hold a Quarry Casing, the Quarry Crystal or a Quarry Controller near one, and an outline shows each spot: green where the right part is, red where it is missing or another block is in the way. It shows for 30 seconds after a use, and goes once the quarry forms.

**Power** can go into the controller, any casing or the Quarry Crystal of a formed quarry. **Storage** goes on any casing. It never drops items: when the storage is full it holds them and waits.

## Tiers

| Tier | Blocks a second | Energy a block | Distance fee | Lane width | Box side | Heads at most | Module slots | Stores | Takes in |
|---|---|---|---|---|---|---|---|---|---|
| Drake | 1 | 5,000 OP | 2% a chunk | 1 chunk | 32 | 1 | 2 | 2M OP | 20k OP/t |
| Wyvern | 2 | 4,000 OP | 2% a chunk | 1 chunk | 64 | 1 | 4 | 8M OP | 80k OP/t |
| Draconic | 6 | 3,200 OP | 2% a chunk | 2 chunks | 128 | 2 | 6 | 32M OP | 320k OP/t |
| Chaotic | 16 | 2,500 OP | 1% a chunk | 3 chunks | 192 | 3 | 8 | 128M OP | 1.28M OP/t |
| Creative | 48 | free | none | 3 chunks | 192 | 3 | all built in | - | - |

Blocks a second is for one head; the quarry starts with one head, and each Extra Head adds half of it again (the heads share the speed: two heads mine 1.5x, three 2x). These are the defaults; server owners can change them in the `[crystalQuarry]` section of `config/draconicascension-server.toml`.

## Setup tab

**Shape** picks the kind of job. Each shape shows only its own rows.

- **Lane**: **Where** is the direction; **Length** is how many chunks along it (the lane is as wide as the tier's lane width). For a wider area, use a Box.
- **Box**: an exact box. **Where** is a side of the quarry (the box is centred on it, **Start after** blocks out from the casings) or a box marked with the Laser Drill. **Size** is width x length, with - and + (Shift for steps of 16, up to the tier's box side). **Top Y** may be above the quarry to cut into a hill. **Quick shape** fills the rows for you: Basement or Clear sky; Flatten switches to the Flatten shape with the same area.
- **Tunnel**: a long passage for travel, 3 x 3 to 9 x 9 at a set Y (**Floor at Y**), up to 1024 blocks long, with a floor and torches from the storage next to it (the row shows what it needs and what is in stock). **Start after** begins it some blocks further out along its way.
- **Flatten**: a flat build site. The area is set as a Box's (**Where**, **Mark**, **Start after**, **Size**) and **Level at Y** is its height. Everything above the level is mined; then each column below it is filled up to it, from its own ground up (caves under the ground stay open), before the quarry moves to the next chunk. The fill is built in (no Restore module): dirt and stone from the held items and the storage, with the biome's surface on top (grass, or sand where the land was sand; snow on it in a cold biome). Out of blocks, it waits ("Waiting for blocks") and carries on when more arrive. A hole more than 32 blocks deep is left open, and the end message says how many columns were. The level can't be above the highest ground in the area. The edges are left as they are: a cliff where the land is higher, a wall of fill where it is lower. With **Keep structures and geodes** on, a kept part above the level stays and goes on the Finds list.

**Mark** (Box and Tunnel) links the Laser Drill in either hand to the quarry. Then sneak + use the drill on two opposite corners of the box, or on the tunnel's start block and on a block further along its way. A marked tunnel start must be in the tunnel's direction and within reach, or the quarry says why not.

**Depth to Y** sets how deep it digs; **Max** sets the deepest Y the quarry can reach. Bedrock is never mined.

**Mine** (Lane and Box; a Tunnel and a Flatten always dig): **Everything**, or **Drain only**: removes water and lava without mining, to empty a lake or a lava pool. Needs Liquid Void. Sources go to the Rift Output's Rift Tank, else into a tank touching a casing (side Out or Both), else they are voided.

**Show area in world** draws the job's area as an outline, with fainter lines on every chunk border inside it. The **Estimate** above Start gives the chunks, blocks, energy and time. A job may touch at most 144 chunks (12 x 12); a box off the chunk grid touches more chunks than its area (a 16 x 16 box can touch 4).

**Start** runs the setup now. **Add to queue** puts it on the Jobs tab's Up next list (up to 6 jobs); the next one starts when a job finishes.

## Jobs tab

The card at the top shows the job now: its name ("Lane north, 4 x 3 chunks"), a progress bar with the percent and the time left, the chunk it is on, its heads and its power. A warning shows only when one applies: storage full, low power, waiting for blocks, items held. When a job ends, the card shows a summary (chunks, blocks mined, the time it took and the OP it used) until the next job starts or you press Cancel job. The card's tooltip also lists the ores mined so far by type, most first, then the blocks mined, the drops the Filter voided and the liquid sources cleared. The **Job reports** side button keeps the last 5 finished jobs' reports. With Alerts on Problems + done, the job's end in chat also names its ores. With no job it says what waits. While it puts land back, it shows the blocks filled.

The card also lists **Finds**: each spawner, storage block, geode and structure the job met. The newest shows on the card; point at it for the whole list. The quarry never stops at a find. Spawners, chests and other storage are always left in place.

**Up next** lists the queued jobs, each with its time (point at one for its blocks and OP), with move up, move down and take out, and the total. Click a job to load it into Setup and change it; **Save** there puts it back in its place, also while another job runs.

The **map** shows each chunk of the job from above, north up (the arrow marks north): green done, violet being mined, grey waiting, gold for ores (with the Ore Scanner), dark for a chunk skipped with no ores, and a white ring on the controller's chunk. Point at a chunk for its blocks mined and ores. A job of one chunk has no map.

The buttons: **Start** (Resume a stopped job; with no job it starts the first one waiting), **Stop** (the job is kept), **Cancel job** (drops a stopped or finished job and its summary) and **Restore** (see the Restore tab).

It waits (never skips) at the world border, spawn protection, claimed chunks and chunks under someone else's Ward Crystal.

## Water and lava

Liquids in the area never pour into the pit. Before the quarry mines a layer, the water in it and in the layer above freezes to packed ice, lava sources turn to obsidian and flowing lava to cobblestone. Then they are mined like other blocks: packed ice gives nothing without Silk Touch, obsidian gives obsidian. A waterlogged block is drained first. Each liquid made solid costs as much power as a block.

With **Liquid Void** fitted, water and lava are taken away instead, a source goes to the Rift Output's Rift Tank, else into a tank touching a casing (side Out or Both), when one has room. With **Lava to Power**, lava sources become energy first. Other fluids are stepped over.

Loose items lying in the chunk being mined (inside the frame) are picked up about once a second and go to Output with the drops; an item a player has just thrown stays a few seconds. Liquid outside the area is never touched. Where water or lava sits just outside the edge, the edge block is mined and its spot sealed with the liquid made solid. While a chunk is mined, its sides facing parts of the area not yet mined are sealed the same way. At the end, each block it made solid that no liquid touches any more is mined, so only the outer edge with liquid still outside stays sealed.

A block on the top layer with sand or gravel right above it stays, so nothing falls in (Clean Cut mines it and puts stone back). When a chunk is done the quarry looks over it once more and mines what fell in or was left (sand that slid in, a stray block), but not what it keeps on purpose; the end message says how many.

## Restore tab

Putting the land back needs the **Restore** module (the Laser Drill's). Without it, the tab's choices and the Restore button are greyed and say "Needs the Restore module".

- **Put land back**: Off (at first) or **As it digs**: once a chunk is mined, the quarry fills it back before it moves on to the next. Not in a Tunnel.
- **Fill with**: **Like before** (the land's own shape: its saved ground, else the world seed (checked against the land just outside the area), else level ground like the land around it; the Restore cost says which; caves stay open, ores come back as stone) or **Dirt and stone** (every gap up to the old ground made solid, grass on top).
- The blocks come from the quarry's held items, then the storage on any side but Off (the mined blocks go there anyway). Only dirt there: it fills with dirt. Only stone: stone. Both: dirt on top and stone below; when one runs out, the other is used. Cobblestone counts as stone and goes down as real stone (cobbled deepslate as deepslate).
- **Water** comes back too, free: where the land had water when its chunk was mined, water goes back over the filled ground, and the ice the quarry left on the edge against the water outside turns back into water, so a lake joins up again. Lava is not put back.
- **Needs and has** shows the dirt and stone the land needs back and what is to hand.
- Out of blocks, it waits ("Waiting for blocks") and carries on when more arrive.
- **Restore** fills an area back and mines nothing: the stopped or finished job's area, or the Setup area. It works on land dug by hand too. The first press shows the cost, a second press starts it. It fills chunk by chunk at the speed the quarry digs (Speed modules and Extra Heads count), with a beam on each block. The same button is on the Jobs tab.

It never makes blocks from nothing (Creative does), and it only fills air, never blocks placed since. Each block put back costs some power.

## Sides tab

- The quarry and the storage touching it, in 3D, the same view as every Sides picker. Drag to turn, scroll to zoom; the corner buttons reset or fit the view and show or hide the blocks.
- Click a chest or tank to change it: **Out** (gets the drops and liquids), **In** (feeds Restore), **Both** or **Off**.
- At first a Rift Vault is Both and other storage is Out. A new block there starts over.
- The settings stay on the controller when you break it.

## Modules

Use a module on the quarry to put it in. The **Modules** tab shows them, each with the power it adds now in OP/t, and a total line (the quarry alone, what the modules add, the total). Each tooltip names the lowest tier it fits and its power cost. The **All modules** side button lists every module the quarry takes: what it does, its power, how many fit at this tier, and whether it is in (on or off), fits, or needs a higher tier. Click a row to see its recipe in JEI. A Creative quarry has every module built in, each switched on or off on the Modules tab, free.

From the Laser Drill: Fortune, Silk Touch, Shears, Liquid Void, Filter and Restore (their tooltip says "Fits a Laser Drill or a Crystal Quarry"). Fortune, Silk Touch and Shears work as in the drill; Fortune and Silk Touch never together. The others differ:

- **Liquid Void**: water and lava in the area are cleared before mining; a source goes to the Rift Output's Rift Tank, else into a tank touching a casing (side Out or Both), when one has room. Drain only needs it.
- **Filter**: drops set to Void are destroyed, the rest go to storage. Copy the boxes from a drill on the Modules tab. **Trash** (a switch beside it, off at first) destroys the usual junk with no drill needed: cobblestone, cobbled deepslate, dirt, gravel, diorite, andesite, granite, tuff and netherrack. A box that names an item still decides for it. While Restore is on, Trash keeps dirt and stone for it, and the filter line warns when a Void box destroys them. The Jobs card's tooltip counts the items trashed.
- **Restore**: puts the land back (the Restore tab).

The quarry's own:

- **Speed** and **Efficiency** stack (up to 1 / 2 / 3 / 4 by tier). Speed: 50% more blocks a second each, 50% more power a block each. Efficiency: 20% less power a block each, 25% slower each.
- **Ore Scanner** (Wyvern and up): skips a chunk with no ores and shows the ores on the Jobs tab's map.
- **Extra Head** (Draconic and up; 1 on Draconic, 2 on Chaotic): one more head, which adds half a head's speed. All heads work in the same chunk, each on its own strip of it, then go on to the next chunk together.
- **Auto-Smelt** (Wyvern and up): ores come out smelted.
- **Clean Cut**: mines the block under sand or gravel too and puts stone back, so nothing falls in (without it that block stays).
- **Mob Guard**: torches on the floor of each finished chunk, or none needed under your own Ward Crystal. It only matters with Put land back Off.
- **Lava to Power** (Draconic and up): lava in the area becomes energy.
- **Rift Output** (Draconic and up): carries items and liquids. Drops go straight to a Rift Vault channel (sneak + use it on a vault to link it). Water and lava sources from Liquid Void and Drain only go to a Rift Tank channel (sneak + use it on a tank to link it); when that tank is full or not linked they go to a tank touching a casing, else they are voided. The Modules tab shows both links.
- **XP Collector** (on unless the server switches it off, `[crystalQuarry.xpCollector] enabled`; then its row says "XP off on this server" and it uses no power): keeps the XP of the ores it mines (without Silk Touch), else that XP is lost. It goes to the Rift Output's Rift Tank channel when one is linked, else the controller's XP tank: 1,000 points on Drake, 4,000 Wyvern, 16,000 Draconic, 64,000 Chaotic. The Modules tab shows the tank with a Take button (levels into you); with a liquid XP mod, the XP flows as liquid into a tank on an Output or Both side. Kept on the dropped controller.

Overclock, Safe Edges and the Laser Muffler no longer go in a quarry: Speed does what Overclock did, the edges are kept safe without a module, and the Sound volume replaces the Muffler. One that was in a quarry comes out into its storage when the world loads.

## Quarry settings

**Quarry settings** (the bell button in the side column, beside the gear and the info button) holds:

- **Alerts**: Off (the default), Problems, or Problems + done. Problems are no power, full storage, a blocked chunk and waiting for blocks; each sends the owner a chat message. A stop must last 5 seconds first, and the same one comes at most once every 5 minutes. Problems + done also says when a job is done and the next one starts. With Alerts on, a find is named in chat too.
- **Beacon** (off by default): a beam over the chunk being mined, only on your screen. Violet while it works, amber while it waits (low power, waiting for blocks), red for a problem (blocked, storage full), green over the quarry when the job is done.
- **Keep structures and geodes** (on by default): the pieces of structures, geodes (the amethyst and the shell around it) and dungeon walls are left where they are. Mineshafts and fossils are mined. Off, all those blocks are mined.
- **Sound volume**: 100%, 50%, 20% or off, for the quarry's sounds and the blocks it breaks.
- **Auto-throttle** (off by default): when less power comes in than it needs, it mines slower to match the power coming in and keeps a little in its store, instead of stopping and starting. With nothing coming in it uses what is stored, then waits.
- **Power cap**: the most power (OP/t) the quarry may use; it mines slower to stay under it. Its store still fills as fast as before. No cap by default (type 0 or Unlimited). A Creative quarry is never slowed or capped.
- **Comparator**: what a comparator reads, Job progress (the default) or Power store (see Redstone).
- **Access**: who may open the screen, change the job, setup, modules and settings, start and stop it, and take modules out. Owner only, Team (the default: the owner and the owner's team) or Anyone. Operators always can. Only the owner changes it. The Info window and Jade (with details) show the owner and the access.
- **Show on map** (on by default): with JourneyMap installed, a waypoint at the controller and the job area's outline on the map, for you and your team: violet while it mines, teal while it restores, amber while it waits, green when done, grey when idle. Xaero's maps are not supported.

## Redstone

The **Control** side tab sets how redstone runs it: Always on, With signal, Without signal or Always off. A signal on the controller or any casing counts. A redstone pause shows "Paused by redstone" and keeps the job. A comparator on the controller or a casing reads 0 with no job, 1 to 14 while it mines and 15 when the job is done. With **Comparator** set to Power store in Quarry settings, it reads the power store instead: 0 empty, 1 to 14 as it fills, 15 only when full.

## Power

Each block costs the tier's energy plus the distance fee for each chunk between the controller's chunk and the chunk being mined, plus what the modules add. With no modules, near the controller, one head draws about 250 OP/t on Drake, 400 on Wyvern, 960 on Draconic and 2,000 on Chaotic; each Extra Head adds half as much again. Short of power it slows down or waits. The quarry always shows its energy in OP.

The energy bar and the Jobs tab show the draw now, in OP a tick. A Creative quarry needs no power: its bar is full and says Creative: free.

## Chunk loading

The quarry keeps only two chunks loaded: its own and the one it mines; a finished chunk lets go at once. Out of power, or paused by redstone, only its own chunk stays. A quarry whose owner has been offline for 7 days pauses and lets its chunks go until they log in. Server owners can also let quarries work only while their owner is online.

## Remote and overlay

These are built in: no module and no power.

- **Quarry Remote**: sneak and use it on the quarry to link it. While you hold it, it shows the state, job %, time left, power a tick and how full the storage is, from any distance. Use it in the air for a map waypoint of the chunk being mined in chat. A quarry whose chunk is not loaded shows its last reading and how old it is.
- **Overlay**: hold a Quarry Remote or a Shield Gauntlet and look at the quarry (within 32 blocks) to see the same lines. Jade shows them too.

Only the owner, their team and ops see the details; others see only the state.

## Animation

The client setting **Quarry animation** (`frameAnimation` in `config/draconicascension-client.toml`) picks the Swarm look. **Full** (default): a big crystal over the controller sends out a cluster of shards for each head, linked back to it by a curved energy arc, their beams meet on the block being mined, sparks drift home (gold after an ore) and a frame outlines the chunk being mined. **Light**: cheaper to draw: one shard and one laser for each head, a short plain arc, the chunk's outline without the corner beams and no sparks. **Off**: each head's beam only. Each mined block breaks with its own sound and particles (a few with Light, none with Off). A ring round the crystal, on top of the casings, fills with the job's progress: purple mining, teal restoring, amber waiting or stopped, green done (Full with a faint track, Light without, none with Off), and the floating crystal pulses faster the faster the quarry mines. While it works the quarry hums softly (a little lower while restoring), with a sound when it starts and stops; the Sound volume sets how loud. It mines the same whatever you pick.

## Older worlds

- A Lane that turned at its end loads as a Box of the same area.
- A quarry that mined ores only now mines everything; its owner gets one chat note.
- A quarry with the Muffler on starts at 20% Sound volume.
