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

**Not craftable yet on most servers.** This feature is still being built and tested, so its recipes are switched off by default. Server owners: `/da feature laserDrill on` (ops), or set `laserDrill = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`.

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
- A low **hum** plays while the beam fires, deeper on a Drake drill and higher up to Chaotic. The volume on the settings wheel sets it (0 is silent).
- Other players see your beam and hear your hum. Nothing shows while the drill waits on a chest or machine.
- A **Laser Muffler** module makes the drill quiet for everyone near: its break sounds, fizzle and hum play at 20% (below).
- **Laser Drill sounds** is your own choice for every drill you hear, yours and other players': **FULL**, **QUIET** (30%) or **OFF**. Set it in Mods, Draconic Ascension, Config, the client file, under Crystal Laser Drill. It covers break sounds, the fizzle, the hum and the pings, and changes nothing for anyone else. It multiplies with the drill's Volume and the Muffler: Volume 50% on QUIET plays at 15%, a muffled drill on QUIET at 6%. The quiet percent is a setting there too.

## Modes and the settings wheel

Hold **V** (change it in Controls, in the Draconic Ascension group) with a drill in your hand to open the settings wheel. Point at a slice and click or scroll up to change it one step on; right-click or scroll down goes back. Let go of the key to close it. The game does not pause.

- **Mode:** what the beam takes. The four modes are also in the wheel's inner ring; click one to pick it.
  - **Area:** every block in the square, 1 to 3 layers deep.
  - **Ore only:** only ores in the square; the stone around them stays.
  - **Vein:** aim at an ore and the drill follows the whole vein of that ore, up to 16 (Drake), 32 (Wyvern), 64 (Draconic) or 128 (Chaotic) blocks. Every block of it cracks at once.
  - **Tunnel:** digs straight in from the face you hit, a layer at a time, 8 to 64 blocks long. Keep holding use and walk in after it.
- **Size:** the square's width, up to your AOE module and the tier. It is the same setting as "Mining AOE" in the module grid. The slice shows the most you can pick now ("5x5 (max 9)"); its tooltip and the module guide's AOE row show this drill's own limit.
- **Depth:** layers deep in Area and Ore only; the tunnel's length in Tunnel mode.
- **Range:** how far the beam reaches, in steps of 4, up to the tier's range plus your Range modules.
- **Floor:** on keeps the block under your feet, so you can't fall through.
- **Magnet:** with a Laser Magnet module, drops go straight into your inventory. Off, they go on as without it.
- **Chest:** with a Laser Rift Link module, drops go to the linked container. It says "not linked" until you link one.
- **Light:** with a Laser Light Placer module, torches go down where it is dark. Off, it places none.
- **Fill:** with a Laser Fill Holes module, the block that fills gaps in tunnel walls: cobblestone, cobbled deepslate, stone, deepslate, netherrack, dirt or glass, or off.
- **Tank:** with a Laser Tank Link module, what goes to the linked Rift Tank: off, fluids (lava and water), or fluids and XP. It says "not linked" until you link one.
- **Filter:** with a Laser Filter module, turns the filter on or off. Shift-click it to open the filter screen (below).
- **Modules:** opens the module page: one slice per kind of module in the drill. Click one to switch it on or off; scroll for the next page; click the middle to go back. The middle shows the energy a block.
- **Volume:** scroll on the middle of the wheel. It sets how loud breaking and the drill's sounds are (0 is silent).
- **Undo:** puts your last dig back (below). Click it, then click again within 3 seconds; right-click takes it back. It shows how many digs are ready.

When you pick the drill or change a setting, a short line above the hotbar shows the size, the range and where drops go, then fades. While a dig runs it shows the blocks left and the energy a block. Below 10% energy it warns you once with a low note.

## Modules

Open the drill's module grid with the Draconic module key. It takes Draconic's own modules:

- **AOE** sets the size (1x1 without one), up to the tier's widest area (the table above). Draconic's grid tooltip adds up AOE modules and may say more (11x11), but the drill stops at its tier's size. The grid's "Mining AOE" setting picks a smaller size.
- **Speed** mines faster.
- **Energy** holds more.
- **Junk Filter** voids the drops you list; **Ender Collection** sends drops to your ender chest. Other drops land at your feet.
- **Energy Link** charges the drill from a linked Energy Core.

And its own **Laser Drill modules**, which fit nothing else:

| Module | Tiers | What it does |
|---|---|---|
| Laser Range | Drake, Wyvern, Draconic, Chaotic | The beam reaches +2, +4, +8 or +12 blocks further. Several add up, to 64 blocks. |
| Laser Efficiency | Drake, Wyvern, Draconic, Chaotic | Each block uses 8%, 15%, 30% or 45% less energy. Several add up, to 45%. |
| Laser Fortune | Wyvern, Draconic, Chaotic | Fortune I, II or III. Not with Silk Touch. |
| Laser Silk Touch | one | Silk Touch: ores and glass drop as themselves. Not with Fortune or Smelt. |
| Laser Magnet | one | Drops go into your inventory; what doesn't fit lands at your feet. |
| Laser Smelt | Draconic (fits Draconic and Chaotic drills) | Drops come out smelted, with the furnace's XP. Not with Silk Touch. |
| Laser XP | one | The XP of what you mine goes straight to you, no orbs. |
| Laser Rift Link | one | Drops go to a linked container (below). |
| Laser Light Placer | one | A torch from your inventory where it is dark, about every 7 blocks. |
| Laser Freeze | one | Lava turns to stone and water to packed ice, so they can't flood the tunnel. |
| Laser Fill Holes | one | Tunnel mode: gaps in the walls, roof and floor are filled from your inventory. |
| Laser Ore Locate | one | Sneak and use at the air: ores nearby show through the walls (below). |
| Laser Tank Link | one | Lava, water and XP go to a linked Rift Tank (below). |
| Laser Filter | one | Keep, void or send each kind of drop (below). |
| Laser Shears | one | Like shears: leaves, vines, cobwebs, grass, ferns and seagrass drop as themselves (below). |
| Laser Muffler | one | Quiet for everyone near: break sounds, fizzle and hum at 20% (below). |
| Laser Liquid Void | one | Lava and water in the dig area are cleared away (below). |
| Laser Restore | one (Wyvern drills and up) | Puts back ground that was dug away, only where the world seed had it (below). |

### Switching modules off

Every module in the drill can be switched off on the wheel's **Modules** page and stays in the grid. A module that is off does nothing and costs no energy: AOE off mines 1x1, Speed off mines at the tier's own speed, and so on. Magnet, Light Placer, Rift Link (the Chest slice) and Filter use the switch they already had, so the slice and the page always agree; Energy Link uses Draconic's own "enabled" setting. Soulbound off means the drill drops when you die. Energy modules can't be switched off (the drill would lose the energy they hold).

### Energy for modules

Each module that is on adds a share of the drill's energy a block (numbers in `[laserDrill.moduleCost]` of the server config):

| Module | Adds to each block |
|---|---|
| Laser Range | +2% Drake, +5% Wyvern, +10% Draconic, +15% Chaotic, each |
| Laser Fortune | +10% / +20% / +30% (I / II / III) |
| Laser Silk Touch | +10% |
| Laser Smelt | +25% |
| Laser Magnet, Laser XP, Laser Filter, Laser Shears | +5% each |
| Laser Rift Link | +10% while it sends drops; +20% to another dimension |
| Draconic Speed | +10% each |

Some pay only for what they do, a share of the drill's energy a block each time: Tank Link +10% a bucket, Freeze +10% a block frozen, Fill Holes +5% a block placed, Light Placer +5% a torch, Liquid Void +5% a block cleared. Ore Locate keeps its own cost a use. Efficiency, AOE, Energy, Energy Link, Junk Filter, Ender Collection, Muffler and Soulbound add nothing.

Efficiency comes off last, from the total. Example: a Chaotic drill with Fortune III, Smelt, Rift Link and Magnet pays 100 + 30 + 25 + 10 + 5 = 170% of its energy a block; with Chaotic Efficiency (-45%) that is about 94%.

### Muffler

For shared worlds: with a Laser Muffler module in (and on), the drill's break sounds, its out-of-energy fizzle and its laser hum play at 20% for **everyone near**, you too. The server sets the number (`mufflerPercent` in `[laserDrill]` of the server config). Your own **Volume** slice and hum on the wheel still count, and the two multiply: Volume 50% with the Muffler's 20% plays at 10%; mute is still silent. The Volume slice's tooltip shows what they play at with the Muffler. Switch it off on the Modules page to be heard again. The low-energy and Ore Locate pings only you hear, so the Muffler leaves them alone. It uses no energy. Each player's own **Laser Drill sounds** choice (FULL, QUIET or OFF, above) comes on top.

### Rift Link

Sneak and use the drill on a chest, barrel, drawer controller or [Rift Vault](../machines/rift_vault.md) to link it; do it again on the same container to unlink. The tooltip and the Chest slice show the link. How far it reaches depends on the drill: Drake 64 blocks, Wyvern 256, Draconic anywhere in the same dimension, Chaotic any dimension (for a little energy per item). A Rift Vault is reached from anywhere with a Wyvern drill or better. Only a container you may use takes drops (claims and team rules count). When it is full, too far or its area isn't loaded, the drops go to your inventory, then to your feet, and the action bar says why.

Where drops go, in order: the Laser Filter (below), Smelt, the Junk Filter voids what it lists, then the linked container, then Ender Collection, then your inventory (with the Magnet, or what the container didn't take), then your feet.

### Light, Freeze and Fill Holes

- **Light Placer:** where the drill digs and it is dark (light below 8), it puts a torch from your inventory on the floor (or on a wall), at least 6 blocks from the last one, so a tunnel gets one about every 7 blocks. While it is in, the beam leaves torches alone. With no torches, the action bar says so.
- **Freeze:** lava in the beam's area, or right next to a block it breaks, turns to stone, and water to packed ice (plain ice would melt by your torches). The frozen blocks in the area are then mined like any other; the ones beside it seal the walls.
- **Fill Holes:** in Tunnel mode, as each layer is dug, air and fluid in the ring around it (left and right walls, roof and floor) is filled with the Fill slice's block from your inventory. It never fills where you stand.

These place blocks as you would: claims and protected areas count, and in creative mode they need no items.

### Liquid Void

With a Laser Liquid Void module, lava and water blocks in the beam's dig area, sources and flowing, are cleared away; nothing is kept. It is the drill's answer to lava and water when you have no Rift Tank. Who gets the fluid, in order:

1. A linked [Rift Tank](../machines/rift_tank.md) (Tank Link) takes the sources, while it can reach and hold them.
2. **Freeze**, when it is on, turns what is left to stone or packed ice. Freeze wins: with both on, nothing is voided that Freeze can freeze.
3. **Liquid Void** clears the rest: flowing fluid the tank doesn't take, and sources when the tank is full or out of reach.

Only inside the dig area: fluid right beside it stays (Freeze seals that, if it is on). Only plain water and lava count; other fluids and waterlogged blocks are left alone (when the beam mines a waterlogged block, the water it leaves is cleared next). Claims and protected areas count, as for any block you break.

### Restore

With a Laser Restore module, the beam fills holes instead of digging: it puts dirt and stone (or, set to **Original**, the blocks the world first had) back only where the spot is empty now and the world seed says it was solid. It never replaces a block, never raises land or fills caves the seed had, and ores never come back (their stone does). When the drill cannot tell what the seed had there, nothing is filled. Each block it puts back uses filler from your inventory and a little energy. Claims and protected areas count, as for any block you place. **Undo** takes a restore back.

Off by default: server owners set `laserRestore = true` (and `laserDrill = true`) in the `[features]` section, or use `/da feature laserRestore on`.

### Ore Locate

Sneak and use the drill while it aims at nothing (no block within its range): every ore within 8 (Drake), 16 (Wyvern), 24 (Draconic) or 32 (Chaotic) blocks is outlined through the walls for 5 seconds, the nearest 256 at most. Each use takes 10,000 energy, and it works again after 2 seconds.

### Tank Link

Sneak and use the drill on a [Rift Tank](../machines/rift_tank.md) to link its channel; do it again on a tank of that channel to unlink. Lava and water sources the beam meets are pulled into the channel, a bucket each, before Freeze gets them; when the tank is full or out of reach, Freeze takes over (or the fluid stays). With an XP module and the Tank slice on "fluids and XP", the XP of what you mine goes into the channel's XP store, and the rest to you. It reaches as far as the Rift Link does, or anywhere while a tank on the channel holds a Remote Range card.

### Shears

With a Laser Shears module, the drill cuts like shears: leaves drop as leaves, cobwebs as cobwebs, and vines, glow lichen, grass, ferns, dead bushes, seagrass, hanging roots and the like as themselves. Wool drops as wool anyway. Each block's own loot decides, as it does for real shears, so blocks from other mods that drop themselves to shears do too (packs can add more to the block tag `draconicascension:laser_shearable`). It works with Silk Touch, Fortune and Smelt, and the drops go the usual way: Filter, linked container, Magnet. Other blocks drop as before.

While Shears is on, the beam stops on cobwebs, vines, grass, ferns, flowers, torches and snow layers instead of going through them, so you can aim at one plant and cut just that. Switch Shears off on the Modules page to dig the stone behind the grass again. Water and lava are still passed through.

### Filter

With a Laser Filter module, Shift-click the **Filter** slice on the wheel to open the filter screen. It has 9 boxes on a Drake drill, 15 on Wyvern, 21 on Draconic and 27 on Chaotic (the rest show a lock). Each box names one item, or one of its tags, and what happens to it:

- **Keep:** never into the linked container; on to Ender Collection, your inventory or your feet.
- **Void:** gone for good.
- **Chest:** the usual way, into the linked container when there is one.

Click a box with an item to put it there (nothing is used up), or drag an item in from JEI. Click a box with an empty hand to pick it, then set its action and choose **Item** or **Tag** under the boxes; Shift-click a box for its next action, right-click to empty it. **Everything else** says what happens to drops no box names (Chest at first, so nothing changes until you add boxes). **Preset** adds Void boxes for cobblestone, cobbled deepslate, dirt, gravel, netherrack and tuff.

The filter looks at the drops as they are mined, before Smelt, so a box of cobblestone still catches it with a Smelt module in. The first box that names a drop decides. The boxes stay on the drill when the module comes out, and through fusion.

## Undo

Dug the wrong thing? The wheel's **Undo** slice puts your last dig back. One dig is one hold of use: everything the beam broke from pressing use until you let go. The drill remembers your last **3 digs** for **10 minutes** (server config `undoDigs` and `undoMinutes`), and forgets them when you log out. Each click (twice, to be sure) undoes the newest one; click again for the one before.

- **Items:** each block needs its own item: dirt for dirt, stone for stone, an ore needs the ore block (mined with Silk Touch). Without stone, cobblestone goes back in its place; without grass, dirt. Items come from your inventory first, then the linked chest or Rift Vault (with a Rift Link module on). All of them are taken before any block goes down.
- **Missing:** a block with no item stays empty. The chat lists what was missing ("Dirt x3, Diamond Ore x2").
- **Not from an item:** crops, redstone wire, doors and other blocks whose item is something else stay empty too, and are listed.
- **Never:** chests, machines and other blocks that held things; water and lava that Liquid Void cleared or Freeze froze.
- **Changed since:** if a spot is not empty any more (someone built there, a torch went down), that change stays.
- **Protected:** every block goes down as if you placed it, so claims, wards and spawn protection count. A block that may not go down gives its item back.
- You must be within 64 blocks of the dig, in the same dimension.
- **Creative:** in creative mode, or with the Creative Laser Drill, undo needs no items and puts every block back exactly as it was (still never chests and machines).
- A huge dig keeps its first 4,096 blocks; the chat says so when there were more.

## Creative Laser Drill

For creative mode, tests, showcases and map makers: in the creative tab only, and no recipe makes it. It is a Chaotic drill with **every module built in**: all the Laser Drill modules at their best tier (Range up to 64 blocks, Efficiency, Fortune III, Silk Touch, Magnet, Smelt, XP, Rift Link, Light Placer, Freeze, Fill Holes, Ore Locate, Tank Link, Filter, Shears, Muffler, Liquid Void) and Draconic's AOE, 8 Speed, Junk Filter and Ender Collection. Its size goes up to **15x15**, its own limit (Chaotic's is 9x9). There is no grid to fill: its module screen shows them, and they can't be taken out.

- It **needs no energy**, in survival too (mining, Rift Link, Ore Locate).
- Switch any module off and on again on the wheel's Modules page, to try one at a time.
- The **Muffler** is in but switched off at first, so it sounds like any drill until you switch it on.
- **Fortune and Silk Touch:** only one is on at a time. Fortune is on at first; switching Silk Touch on switches Fortune off, and back.
- Its beam, sparks and crystal are white.

## Charging

The drill only takes energy in; it never powers anything else. Charge it on a [Rift Charger](../energy_network/rift_charger.md) (its pad, its area or a paired Link Card) or in any charger, OP or RF.

## Recipes

The Drake Laser Drill is fused from a Drake Pickaxe with a Drake Rift Crystal, a Draconium Core and two Draconium Ingots. Each tier above is fused from the one below with that tier's Rift Crystal, core and energy core, plus an End Crystal (Wyvern), a Nether Star (Draconic) or a Large Chaos Fragment (Chaotic). Fusion keeps the modules, the energy and the enchantments.

<Recipe id="draconicascension:laser_drill/drake_laser_drill" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:laser_drill/wyvern_laser_drill" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:laser_drill/draconic_laser_drill" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:laser_drill/chaotic_laser_drill" fallbackText="This recipe is switched off on this server." />
