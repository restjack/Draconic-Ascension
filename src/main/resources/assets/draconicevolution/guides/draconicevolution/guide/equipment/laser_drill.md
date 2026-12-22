---
navigation:
  title: "Laser Drill"
  parent: equipment/index.md
  icon: draconicascension:draconic_laser_drill
  position: 11
item_ids:
  - draconicascension:drake_laser_drill
  - draconicascension:wyvern_laser_drill
  - draconicascension:draconic_laser_drill
  - draconicascension:chaotic_laser_drill
  - draconicascension:creative_laser_drill
  - draconicascension:item_drake_laser_range
  - draconicascension:item_wyvern_laser_range
  - draconicascension:item_draconic_laser_range
  - draconicascension:item_chaotic_laser_range
  - draconicascension:item_drake_laser_efficiency
  - draconicascension:item_wyvern_laser_efficiency
  - draconicascension:item_draconic_laser_efficiency
  - draconicascension:item_chaotic_laser_efficiency
  - draconicascension:item_wyvern_laser_fortune
  - draconicascension:item_draconic_laser_fortune
  - draconicascension:item_chaotic_laser_fortune
  - draconicascension:item_drake_laser_silk
  - draconicascension:item_drake_laser_magnet
  - draconicascension:item_draconic_laser_smelt
  - draconicascension:item_drake_laser_xp
  - draconicascension:item_drake_laser_rift_link
  - draconicascension:item_drake_laser_light
  - draconicascension:item_drake_laser_freeze
  - draconicascension:item_drake_laser_fill
  - draconicascension:item_drake_laser_ping
  - draconicascension:item_drake_laser_tank_link
  - draconicascension:item_drake_laser_filter
  - draconicascension:item_drake_laser_shears
  - draconicascension:item_drake_laser_muffler
  - draconicascension:item_drake_laser_liquid_void
  - draconicascension:item_wyvern_laser_restore
---

# Laser Drill

A hand-held **mining laser**. Hold use (right-click) to send a crystal beam at the blocks in front of you: every block in the area cracks at once, and each one breaks when its own time is done, so stone goes fast and obsidian takes a while. Each block uses energy stored in the drill. It comes in four tiers: the Drake, Wyvern, Draconic and Chaotic Laser Drill.

| Tier | Widest area | Range | Speed | Energy a block | Holds | Module grid |
|---|---|---|---|---|---|---|
| Drake | 3x3 | 12 blocks | 1x | 600 OP | 1M OP | 4x4 (Draconium modules) |
| Wyvern | 5x5 | 16 blocks | 1.6x | 900 OP | 4M OP | 5x5 |
| Draconic | 7x7 | 24 blocks | 2.5x | 1,400 OP | 16M OP | 7x7 |
| Chaotic | 9x9 | 32 blocks | 4x | 2,000 OP | 64M OP | 8x8 |

"Energy a block" is the drill alone. Modules that are on add to it, and Efficiency takes its share off last (see "Energy for modules" below). The tooltip shows the energy a block with your modules.

## Mining

- The beam goes where you look, up to the tier's range. The area is a square on the face you hit, centred on the block you look at.
- A block's time follows its hardness: stone takes under half a second on a Drake drill, obsidian 15 seconds. Higher tiers and Speed modules are faster.
- Look away and the blocks you left lose their progress.
- **Sneak while it fires to lock the dig** to the outline (Area, Ore only and Tunnel; not Vein). Then you can look around and only the blocks in the outline are dug, the tunnel still a layer at a time. The outline turns brighter and the line above the hotbar says "Locked". Let go of sneak (or of use) to unlock. Walk out of the drill's range of the outline and the lock lets go; let go of sneak to lock again.
- It never breaks unbreakable blocks or blocks that hold things (chests, machines). With **Floor** on (the default) it never breaks the block you stand on either.
- It won't fire while you aim at something you use (a chest, a machine, a crafting table) unless you sneak, so a slip of the aim never digs into your base.
- Claims and protected areas work as for any block you break by hand.
- With too little energy it fizzles and says so on the action bar. In creative mode it is free (but not instant).

## What you see and hear

- While you hold a drill and aim at a block in range, the blocks it would work on are **outlined in the tier colour**: soft while you only hold it, bright while it fires. In Vein mode the outline shows the vein of the ore you aim at; in Tunnel mode the whole tunnel's length.
- The **beam** is thick and stays on your hand as you walk and turn; it sways a little behind a quick turn and settles. Sparks, tier-coloured dust and crumbs of the block fly where it hits. The Chaotic drill adds small **red arcs** there.
- At the drill's head a crystal floats in two crossed steel rings. It turns slowly in your hand; while the beam fires the rings spin up fast.
- A low **hum** plays while the beam fires, deeper on a Drake drill and higher up to Chaotic. The **Hum** tile on the settings strip's Sound tab sets it (0 is silent).
- Other players see your beam and hear your hum. Nothing shows while the drill waits on a chest or machine.
- A **Laser Muffler** module makes the drill quiet for everyone near: its break sounds, fizzle and hum play at 20% (below).
- **Laser Drill sounds** is your own choice for every drill you hear, yours and other players': **FULL**, **QUIET** (30%) or **OFF**. Set it in Mods, Draconic Ascension, Config, the client file, under Crystal Laser Drill. It covers break sounds, the fizzle, the hum and the pings, and changes nothing for anyone else. It multiplies with the drill's Volume and the Muffler: Volume 50% on QUIET plays at 15%, a muffled drill on QUIET at 6%. The quiet percent is a setting there too.

## The settings strip

Hold **V** (change it in Controls, in the Draconic Ascension group) with a drill in your hand: a strip opens just above the hotbar. The game does not pause and the view stays clear. Let go of the key to close it.

- **Tabs:** five numbered tabs along the top: **1 Dig**, **2 Items**, **3 Restore**, **4 Modules** and **5 Sound**. Shift + scroll or the number keys 1 to 5 switch tabs. At the right it shows the energy a swing and, with a Restore module, how many blocks the drill's store holds.
- **Tiles:** under the tabs, one tile per setting, with its icon, name and value. Scroll along the tiles (or point at one with the mouse), click to change it (on or off, or the next choice), right-click to go back a choice. A tab with more tiles than fit scrolls along; small arrows show there are more.
- A tile the drill can't use now is dim: its module is missing or switched off. Click a switched-off one to switch its module back on. A Restore tile your drill's tier can't use shows a lock and the tier it needs.
- **Info line:** under the tiles, the picked tile's value and what it does, or why it can't change; for 2 seconds after a change, what changed. Point at a tile for its full text.

The strip remembers the tab and tile you used last. There is no Depth or Range setting: Area and Ore only dig one layer at a time while you hold use, and the beam always reaches the drill's full range (the tier's range plus your Range modules). Drills set up before the strip keep every other setting.

**Dig tab**

- **Mode:** what the beam takes. The tile draws the mode's pattern.
  - **Area:** every block in the square, one layer at a time. Keep holding use and it goes on into the next layer.
  - **Ore only:** only ores in the square; the stone around them stays.
  - **Vein:** aim at an ore and the drill follows the whole vein of that ore, up to 16 (Drake), 32 (Wyvern), 64 (Draconic) or 128 (Chaotic) blocks. Every block of it cracks at once. The size doesn't apply.
  - **Tunnel:** digs straight in from the face you hit, a layer at a time. Keep holding use and walk in after it.
- **Size:** the square's width, up to your AOE module and the tier. It is the same setting as "Mining AOE" in the module grid. The tile draws the square and shows the most you can pick now ("5x5 (max 9)"); its tooltip and the module guide's AOE row show this drill's own limit.
- **Length** (Tunnel mode only): the tunnel's length, 8 to 64 blocks in steps of 8.
- **Floor:** on keeps the block under your feet, so you can't fall through.

**Items tab**

- **Filter:** with a Filter module, turns the filter on or off. Shift + click it to open the filter screen (below).
- **Magnet:** with a Laser Magnet module, drops go straight into your inventory. Off, they go on as without it.
- **Chest:** with a Laser Rift Link module, drops go to the linked container. It says "not linked" until you link one.
- **Tank:** with a Laser Tank Link module, what goes to the linked Rift Tank: off, fluids (lava and water), or fluids and XP. It says "not linked" until you link one.
- **Fill:** with a Laser Fill Holes module, the block that fills gaps in tunnel walls: cobblestone, cobbled deepslate, stone, deepslate, netherrack, dirt or glass, or off.
- **Light:** with a Laser Light Placer module, torches go down where it is dark. Off, it places none.

**Restore tab:** with a Restore module in the drill: Restore on or off, its options, Keep fill and Take out. See Restore below. Without the module the tab says how to get one.

**Modules tab:** one tile per kind of module in the drill. Click one to switch it on or off (see Switching modules off, below).

**Sound tab**

- **Hum:** the laser hum, the out-of-energy fizzle and the low-energy and Ore Locate pings, 0 to 100% in steps of 10.
- **Volume:** the break sounds, 0 to 100% in steps of 10.
- **Sounds:** every drill sound on or off. Off keeps both levels for when you turn them back on.
- **Undo:** puts your last dig (or restore) back (below). Click it, then click again within 3 seconds; right-click takes it back. It shows how many digs are ready. It is there while the server keeps digs to undo.

When you pick the drill or change a setting, a short line above the hotbar shows the size, the range and where drops go, then fades. While a dig runs it shows the blocks left and the energy a block. Below 10% energy it warns you once with a low note.

## Modules

Open the drill's module grid with the Draconic module key. It takes Draconic's own modules:

- **AOE** sets the size (1x1 without one), up to the tier's widest area (the table above). Draconic's grid tooltip adds up AOE modules and may say more (11x11), but the drill stops at its tier's size. The grid's "Mining AOE" setting picks a smaller size.
- **Speed** mines faster.
- **Energy** holds more.
- **Junk Filter** voids the drops you list; **Ender Collection** sends drops to your ender chest. Other drops land at your feet.
- **Energy Link** charges the drill from a linked Energy Core.

And its own **Laser Drill modules**. Fortune, Silk Touch, Shears, Liquid Void, Filter and Restore also fit a [Crystal Quarry](../machines/crystal_quarry.md) when Crystal Quarries are switched on (their tooltip then says "Fits a Laser Drill or a Crystal Quarry"); the rest fit only the drill:

| Module | Tiers | What it does |
|---|---|---|
| Laser Range | Drake, Wyvern, Draconic, Chaotic | The beam reaches +2, +4, +8 or +12 blocks further. Several add up, to 64 blocks. |
| Laser Efficiency | Drake, Wyvern, Draconic, Chaotic | Each block uses 8%, 15%, 30% or 45% less energy. Several add up, to 45%. |
| Fortune | Wyvern, Draconic, Chaotic | Fortune I, II or III. Not with Silk Touch. |
| Silk Touch | one | Silk Touch: ores and glass drop as themselves. Not with Fortune or Smelt. |
| Laser Magnet | one | Drops go into your inventory; what doesn't fit lands at your feet. |
| Laser Smelt | Draconic (fits Draconic and Chaotic drills) | Drops come out smelted, with the furnace's XP. Not with Silk Touch. |
| Laser XP | one | The XP of what you mine goes straight to you, no orbs. |
| Laser Rift Link | one | Drops go to a linked container (below). |
| Laser Light Placer | one | A torch from your inventory where it is dark, about every 7 blocks. |
| Laser Freeze | one | Lava turns to stone and water to packed ice, so they can't flood the tunnel. |
| Laser Fill Holes | one | Tunnel mode: gaps in the walls, roof and floor are filled from your inventory. |
| Laser Ore Locate | one | Sneak and use at the air: ores nearby show through the walls (below). |
| Laser Tank Link | one | Lava, water and XP go to a linked Rift Tank (below). |
| Filter | one | Keep, void or send each kind of drop (below). |
| Shears | one | Like shears: leaves, vines, cobwebs, grass, ferns and seagrass drop as themselves (below). |
| Laser Muffler | one | Quiet for everyone near: break sounds, fizzle and hum at 20% (below). |
| Liquid Void | one | Lava and water in the dig area are cleared away (below). |
| Restore | one (Wyvern drills and up) | Puts back ground that was dug away, only where the world seed had it (below). |

### In a Crystal Quarry

Use one of the six on a [Crystal Quarry](../machines/crystal_quarry.md) to put it in. Fortune, Silk Touch and Shears work as in the drill. In a quarry, **Liquid Void** clears the water and lava in the area before mining (a source into a tank touching the quarry) and is needed for Mine: Drain only; **Filter** destroys drops set to Void and sends the rest to storage (copy the boxes from a drill on the quarry's Modules tab); **Restore** lets the quarry put the land back (its Restore tab and Restore button), with dirt and stone from the quarry's storage. The Laser Muffler fits a drill only: the quarry has its own Sound volume.

The drill also marks a quarry's area: press **Mark** on the quarry's Setup tab with the drill in either hand (or sneak + use the drill on the quarry), then sneak + use it on two opposite corners of a Box, or on a Tunnel's start block and on a block further along its way.

### Switching modules off

Every module in the drill can be switched off on the settings strip's **Modules** tab and stays in the grid. A module that is off does nothing and costs no energy: AOE off mines 1x1, Speed off mines at the tier's own speed, and so on. Magnet, Light Placer, Rift Link (the Chest tile) and Filter use the switch they already had, so their tile on the Items tab and the Modules tab always agree; Energy Link uses Draconic's own "enabled" setting. Soulbound off means the drill drops when you die. Energy modules can't be switched off (the drill would lose the energy they hold).

### Energy for modules

Each module that is on adds a share of the drill's energy a block (numbers in `[laserDrill.moduleCost]` of the server config):

| Module | Adds to each block |
|---|---|
| Laser Range | +2% Drake, +5% Wyvern, +10% Draconic, +15% Chaotic, each |
| Fortune | +10% / +20% / +30% (I / II / III) |
| Silk Touch | +10% |
| Laser Smelt | +25% |
| Laser Magnet, Laser XP, Filter, Shears | +5% each |
| Laser Rift Link | while it sends drops, by drill: Drake +20%, Wyvern +10%, Draconic +5%, Chaotic none |
| Draconic Speed | +10% each |

Some pay only for what they do, a share of the drill's energy a block each time: Tank Link +10% a bucket, Freeze +10% a block frozen, Fill Holes +5% a block placed, Light Placer +5% a torch, Liquid Void +5% a block cleared, Restore +10% a block put back (twice that with Original). Ore Locate keeps its own cost a use. Efficiency, AOE, Energy, Energy Link, Junk Filter, Ender Collection, Muffler and Soulbound add nothing.

Efficiency comes off last, from the total. Example: a Chaotic drill with Fortune III, Smelt, Rift Link and Magnet pays 100 + 30 + 25 + 0 + 5 = 160% of its energy a block (a Chaotic Rift Link is free); with Chaotic Efficiency (-45%) that is 88%.

### Muffler

For shared worlds: with a Laser Muffler module in (and on), the drill's break sounds, its out-of-energy fizzle and its laser hum play at 20% for **everyone near**, you too. The server sets the number (`mufflerPercent` in `[laserDrill]` of the server config). Your own **Volume** and **Hum** tiles on the strip still count, and the two multiply: Volume 50% with the Muffler's 20% plays at 10%; mute is still silent. The Volume tile's tooltip shows what they play at with the Muffler. Switch it off on the Modules tab to be heard again. The low-energy and Ore Locate pings only you hear, so the Muffler leaves them alone. It uses no energy. Each player's own **Laser Drill sounds** choice (FULL, QUIET or OFF, above) comes on top.

### Rift Link

Sneak and use the drill on a chest, barrel, drawer controller or [Rift Vault](../machines/rift_vault.md) to link it; do it again on the same container to unlink. The tooltip and the Chest tile show the link. There is no distance limit. The drill sets the dimensions and the extra power each block mined while linked costs:

| Drill | Reaches a chest in | Extra power a block |
|---|---|---|
| Drake | its own dimension | +20% (high) |
| Wyvern | its own dimension | +10% (medium) |
| Draconic | any dimension, a little energy per item when crossing | +5% (low) |
| Chaotic | any dimension, no fee | none |

A Rift Vault is reached from anywhere, in any dimension, by every drill, for no fee (server config `linkVaultAnywhere`). A chest must be in a loaded area: the link never loads it, and one at your base unloads once you are far enough away. For long distances, link a Rift Vault instead. The drill's tooltip and the Chest tile's tooltip show the reach and whether the link is reachable now ("Reach: this dimension. Now: reachable, 12 blocks away."). Only a container you may use takes drops (claims and team rules count). A server can still set a distance limit (`linkRange` in `[laserDrill.<tier>]`, 0 = none) and the dimensions per drill (`linkDimensions`). When the container is full, in another dimension the drill doesn't reach, not loaded or gone, the drops go to your inventory, then to your feet, and the action bar says why ("Rift Link: in another dimension. Drops go to you."), each reason at most once every 5 seconds.

Where drops go, in order: the Filter (below), Smelt, the Junk Filter voids what it lists, then the linked container, then Ender Collection, then your inventory (with the Magnet, or what the container didn't take), then your feet.

### Light, Freeze and Fill Holes

- **Light Placer:** where the drill digs and it is dark (light below 8), it puts a torch from your inventory on the floor (or on a wall), at least 6 blocks from the last one, so a tunnel gets one about every 7 blocks. While it is in, the beam leaves torches alone. With no torches, the action bar says so.
- **Freeze:** lava in the beam's area, or right next to a block it breaks, turns to stone, and water to packed ice (plain ice would melt by your torches). The frozen blocks in the area are then mined like any other; the ones beside it seal the walls.
- **Fill Holes:** in Tunnel mode, as each layer is dug, air and fluid in the ring around it (left and right walls, roof and floor) is filled with the Fill tile's block from your inventory. It never fills where you stand.

These place blocks as you would: claims and protected areas count, and in creative mode they need no items.

### Liquid Void

With a Liquid Void module, lava and water blocks in the beam's dig area, sources and flowing, are cleared away; nothing is kept. It is the drill's answer to lava and water when you have no Rift Tank. Who gets the fluid, in order:

1. A linked [Rift Tank](../machines/rift_tank.md) (Tank Link) takes the sources, while it can reach and hold them.
2. **Freeze**, when it is on, turns what is left to stone or packed ice. Freeze wins: with both on, nothing is voided that Freeze can freeze.
3. **Liquid Void** clears the rest: flowing fluid the tank doesn't take, and sources when the tank is full or out of reach.

Only inside the dig area: fluid right beside it stays (Freeze seals that, if it is on). Only plain water and lava count; other fluids and waterlogged blocks are left alone (when the beam mines a waterlogged block, the water it leaves is cleared next). Claims and protected areas count, as for any block you break.

### Restore

With a Restore module (Wyvern drills and up) switched on, holding use fills holes instead of digging. In each column of the drill's grid around where you aim, lowest first, a spot gets a block back only where it is empty now and the world seed says it was solid when the world was made. It never replaces a block, never raises land or fills caves the seed had, never puts back bedrock, and ores never come back (their stone does). Structures such as villages, geode shells and spots beside lava or obsidian are left alone. Claims and protected areas count, as for any block you place. While you hold the drill, the missing ground where you aim glows faintly.

The module is on once fitted. Switch it off and on with the **Restore** tile, the first on the strip's Restore tab (or on the Modules tab). Off, the drill digs again.

**When it fills nothing:** when the ground around doesn't match the seed (an older world, other world mods) or there is too little untouched ground near to check, the action bar says so and nothing is filled. On a superflat world it fills back from the world's layer list (never bedrock). A void world, or another mod's world type, can't be read, and it says so.

**Material** (a tile on the Restore tab):

- **Dirt & stone** (every drill): grass on top where there was grass, dirt under it, stone below. It follows the biome: sand and sandstone in deserts, red sand and terracotta in badlands, snow blocks on snowy slopes (and a snow layer on restored grass in snowy biomes), gravel, podzol, mycelium, clay, mud or calcite where the world had them. Bare peaks get stone, not grass and dirt. In the Nether it puts back netherrack, soul sand, soul soil, nylium, basalt and blackstone, and in the End end stone.
- **Original** (Draconic drill or better): the blocks the world first had (sand, gravel, deepslate...), ores as their stone. Each block costs twice the energy (server config `restoreOriginalPercent`).

**The options** (tiles on the Restore tab; a tile your tier can't use shows a lock):

| Tile | Drill | What it does |
|---|---|---|
| Topsoil, Layers | Wyvern and up | Fill only the top layers of a hole (Layers: 1 to 8, 4 at first), counted down from the original ground, so the land looks right with far fewer blocks. Off: holes are filled to the bottom. |
| Mine ores | Wyvern and up | Ores in the grid are mined as the drill fills (energy as a block, drops where the drill's drops go) and their spot filled at once, only where the world had solid ground. Off at first. |
| Plants | Draconic and up | Grass and the biome's flowers grow back on restored grass, where the world had open ground. No item, energy as a block. |
| Trees | Draconic and up | With Plants: now and then a sapling of the biome, from your inventory. |
| Flowing water | Chaotic and up | Flowing water in a hole may be filled too. Water sources are never touched. |
| Area | Chaotic and up | Restore a whole box in the background (below). |
| Keep fill | Wyvern and up | Keep the blocks the drill digs in its own store (below). Off at first. |
| Take out | Wyvern and up | Move the store's blocks into your inventory (below). |

A Wyvern drill restores at most 3x3 around the aim; Draconic and Chaotic drills use the drill's own size. The Creative drill has every option.

**Where the blocks come from:** each block needs its item, taken from the drill's own store first, then your inventory, then the linked [Rift Vault](../machines/rift_vault.md): with a Laser Rift Link module linked to a Rift Vault and the Chest tile on, the Vault makes up what the store and your inventory lack, within the link's reach and only on a channel you may use. Stone may also come from cobblestone, grass from dirt or a grass block, podzol, mycelium and coarse dirt from dirt, nylium from netherrack. Each block also uses 10% of the drill's energy a block (`[laserDrill.moduleCost] restore`). When an item runs out, the action bar names it. In creative mode, and with the Creative drill, it needs neither items nor energy.

**The drill's store:** a drill with a Restore module keeps its own store of filler, up to 2,048 blocks of all kinds together (server config `restoreStore`). The strip's top right shows how many blocks it holds, and the drill's tooltip lists them. Fusion to the next tier keeps it.

- **Keep fill** on: the dirt, stone, grass and biome surface blocks the drill digs (sand, gravel, terracotta, snow blocks, netherrack, end stone and the like) go into the store first, as they are mined, before the Filter and Smelt. When the store is full, the rest goes where drops go. Off (the default), they drop as usual.
- **Take out:** click it to move the store's blocks into your inventory. What doesn't fit stays in the store, and the chat says how many moved.

**The preview:** with Restore on, the Restore tab shows what the next fill needs. Its top right says "Fills 42", or in red "10 short" when you lack blocks. The Restore tile's info line and tooltip give the whole line: "Fills 42 blocks: 30 Dirt, 8 Stone, 4 Grass Block; you have 120 (store 20, inventory 100, Vault 0). 10 short." In Area mode it counts the marked box instead ("The box fills about 900 blocks"); a large box takes a few seconds, and meanwhile it says "Counting 40%".

**Area restore** (Chaotic and Creative drills): turn **Area** on, then use the drill on a block to mark the first corner. While you hold the drill, the box from that corner to the block you aim at shows in the world, red when it is too wide. Use on the second corner starts the job: everything in the box between the two corners, top and bottom too, is restored in the background, a few columns a tick, like a quarry in reverse.

- The box is at most 64 blocks across (server config `restoreAreaMaxSide`).
- It works only in loaded chunks and never loads one; while none of the box is loaded, it waits.
- It runs while the drill is in your inventory, and goes on after a restart. One job per player at a time.
- It stops when blocks or energy run out, and goes on by itself when you have more. It waits while the drill is in another dimension or its Restore module is off. The drill's tooltip shows how far it is; use the drill again and the action bar says it too.
- Sneak + use cancels the job (its blocks stay) or forgets a first corner.
- Mine ores doesn't work in Area mode, and the faint glow in front of you is off: the box is the mark.

**Undo** takes a restore back like a dig: the blocks it put down go again, highest first (a spot changed since keeps its change), and their items come back to your inventory, or to the Rift Vault they came from. After Mine ores the fill goes and the ore stays mined. One Undo takes a whole area job back, over the next seconds, up to 65,536 blocks (server config `restoreAreaUndoBlocks`); past that the job goes on, but the chat says the rest can't be undone.

On by default. Server owners can switch it off with `laserRestore = false` in the `[features]` section, or `/da feature laserRestore off`.

### Ore Locate

Sneak and use the drill while it aims at nothing (no block within its range): every ore within 8 (Drake), 16 (Wyvern), 24 (Draconic) or 32 (Chaotic) blocks is outlined through the walls for 5 seconds, the nearest 256 at most. Each use takes 10,000 energy, and it works again after 2 seconds.

### Tank Link

Sneak and use the drill on a [Rift Tank](../machines/rift_tank.md) to link its channel; do it again on a tank of that channel to unlink. Lava and water sources the beam meets are pulled into the channel, a bucket each, before Freeze gets them; when the tank is full or out of reach, Freeze takes over (or the fluid stays). With an XP module and the Tank tile on "fluids and XP", the XP of what you mine goes into the channel's XP store, and the rest to you. It reaches as far as the Rift Link does (no distance limit; Drake and Wyvern their own dimension, Draconic and Chaotic any), or anywhere while a tank on the channel holds a Remote Range card.

### Shears

With a Shears module, the drill cuts like shears: leaves drop as leaves, cobwebs as cobwebs, and vines, glow lichen, grass, ferns, dead bushes, seagrass, hanging roots and the like as themselves. Wool drops as wool anyway. Each block's own loot decides, as it does for real shears, so blocks from other mods that drop themselves to shears do too (packs can add more to the block tag `draconicascension:laser_shearable`). It works with Silk Touch, Fortune and Smelt, and the drops go the usual way: Filter, linked container, Magnet. Other blocks drop as before.

While Shears is on, the beam stops on cobwebs, vines, grass, ferns, flowers, torches and snow layers instead of going through them, so you can aim at one plant and cut just that. Switch Shears off on the Modules tab to dig the stone behind the grass again. Water and lava are still passed through.

### Filter

With a Filter module, Shift + click the **Filter** tile on the settings strip's Items tab to open the filter screen. It has 9 boxes on a Drake drill, 15 on Wyvern, 21 on Draconic and 27 on Chaotic (the rest show a lock). Each box names one item, or one of its tags, and what happens to it:

- **Keep:** never into the linked container; on to Ender Collection, your inventory or your feet.
- **Void:** gone for good.
- **Chest:** the usual way, into the linked container when there is one.

Click a box with an item to put it there (nothing is used up), or drag an item in from JEI. Click a box with an empty hand to pick it, then set its action and choose **Item** or **Tag** under the boxes; Shift-click a box for its next action, right-click to empty it. **Everything else** says what happens to drops no box names (Chest at first, so nothing changes until you add boxes). **Preset** adds Void boxes for cobblestone, cobbled deepslate, dirt, gravel, netherrack and tuff.

The filter looks at the drops as they are mined, before Smelt, so a box of cobblestone still catches it with a Smelt module in. The first box that names a drop decides. The boxes stay on the drill when the module comes out, and through fusion.

## Undo

Dug the wrong thing? The **Undo** tile on the settings strip's Sound tab puts your last dig back (or your last restore, see Restore above). One dig is one hold of use: everything the beam broke from pressing use until you let go. The drill remembers your last **3 digs** for **10 minutes** (server config `undoDigs` and `undoMinutes`), and forgets them when you log out. Each click (twice, to be sure) undoes the newest one; click again for the one before.

- **Items:** each block needs its own item: dirt for dirt, stone for stone, an ore needs the ore block (mined with Silk Touch). Without stone, cobblestone goes back in its place; without grass, dirt. Items come from your inventory first, then the drill's Restore store (where Keep fill put the dug blocks), then the linked chest or Rift Vault (with a Rift Link module on). All of them are taken before any block goes down.
- **Missing:** a block with no item stays empty. The chat lists what was missing ("Dirt x3, Diamond Ore x2").
- **Not from an item:** crops, redstone wire, doors and other blocks whose item is something else stay empty too, and are listed.
- **Never:** chests, machines and other blocks that held things; water and lava that Liquid Void cleared or Freeze froze.
- **Changed since:** if a spot is not empty any more (someone built there, a torch went down), that change stays.
- **Protected:** every block goes down as if you placed it, so claims, wards and spawn protection count. A block that may not go down gives its item back.
- You must be within 64 blocks of the dig, in the same dimension.
- **Creative:** in creative mode, or with the Creative Laser Drill, undo needs no items and puts every block back exactly as it was (still never chests and machines).
- A huge dig keeps its first 4,096 blocks; the chat says so when there were more.

## Creative Laser Drill

For creative mode, tests, showcases and map makers: in the creative tab only, and no recipe makes it. It is a Chaotic drill with **every module built in**: all the Laser Drill modules at their best tier (Range up to 64 blocks, Efficiency, Fortune III, Silk Touch, Magnet, Smelt, XP, Rift Link, Light Placer, Freeze, Fill Holes, Ore Locate, Tank Link, Filter, Shears, Muffler, Liquid Void, Restore) and Draconic's AOE, 8 Speed, Junk Filter and Ender Collection. Its size goes up to **15x15**, its own limit (Chaotic's is 9x9). There is no grid to fill: its module screen shows them, and they can't be taken out.

- It **needs no energy**, in survival too (mining, Rift Link, Ore Locate).
- Switch any module off and on again on the strip's Modules tab, to try one at a time.
- The **Muffler** and **Restore** are in but switched off at first, so it sounds and digs like any drill until you switch them on. Restore has every option and needs no blocks.
- **Fortune and Silk Touch:** only one is on at a time. Fortune is on at first; switching Silk Touch on switches Fortune off, and back.
- Its beam, sparks and crystal are white.

## Charging

The drill only takes energy in; it never powers anything else. Charge it on a [Rift Charger](../energy_network/rift_charger.md) (its pad, its area or a paired Link Card) or in any charger, OP or RF.

## Recipes

The Drake Laser Drill is fused from a Drake Pickaxe with a Drake Rift Crystal, a Draconium Core and two Draconium Ingots. Each tier above is fused from the one below with that tier's Rift Crystal, core and energy core, plus an End Crystal (Wyvern), a Nether Star (Draconic) or a Large Chaos Fragment (Chaotic). Fusion keeps the modules, the energy, the enchantments, the settings, the links and the filter.

<Recipe id="draconicascension:laser_drill/drake_laser_drill" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:laser_drill/wyvern_laser_drill" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:laser_drill/draconic_laser_drill" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:laser_drill/chaotic_laser_drill" fallbackText="This recipe is switched off on this server." />
