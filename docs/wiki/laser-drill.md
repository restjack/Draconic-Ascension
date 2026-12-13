# Crystal Laser Drill (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `laserDrill`, **off** by
default (new in #375). The full in-game page is
`assets/draconicevolution/guides/draconicevolution/guide/equipment/laser_drill.md` (title "Laser Drill"). Numbers are
the defaults in `[laserDrill]` in `config/draconicascension-server.toml`.

## What it does

A hand-held **mining laser** in four tiers (Drake, Wyvern, Draconic and Chaotic). Hold use (right-click): the blocks in
the beam's area crack at once, and each breaks when its own time is done, so stone goes fast and obsidian slowly. Each
broken block uses energy stored in the drill; Rift charging (or any charger) fills it, and nothing drains it.

| Tier | Widest area | Range | Speed | Energy a block | Holds | Module grid |
|---|---|---|---|---|---|---|
| Drake | 3x3 | 12 blocks | 1x | 600 OP | 1M OP | 4x4 (Draconium modules) |
| Wyvern | 5x5 | 16 blocks | 1.6x | 900 OP | 4M OP | 5x5 |
| Draconic | 7x7 | 24 blocks | 2.5x | 1,400 OP | 16M OP | 7x7 |
| Chaotic | 9x9 | 32 blocks | 4x | 2,000 OP | 64M OP | 8x8 |

- **Settings strip** (hold V): a strip just above the hotbar with five tabs, Dig, Items, Restore, Modules and Sound
  (Shift + scroll or keys 1 to 5), a tile per setting (scroll along, click to change, right-click to go back) and an
  info line that says what the tile does. It replaced the old V wheel; there is no Depth or Range setting any more:
  Area and Ore only dig one layer at a time while you hold use, and the beam always reaches its full range.
- **Modes** (Dig tab): Area (the square), Ore only, Vein (follows an ore vein, up to 16 / 32 / 64 / 128 blocks by
  tier) and Tunnel (8 to 64 long, digs forward while held). Also Size and Floor (never the block you stand on, on by
  default). The Sound tab sets the laser hum, the break sounds and turns every drill sound on or off.
- **Undo** (Sound tab, click twice): puts your last dig or restore back (one hold of use), up to your last 3 within 10
  minutes (config `undoDigs`, `undoMinutes`). Each block needs its own item from your inventory, then the drill's
  Restore store, then the linked chest or Vault (cobblestone for stone, dirt for grass; ores need the ore); what is
  missing stays empty and is listed in chat. Chests and machines never come back, a spot changed since keeps its
  change, and claims count. Free and exact in creative.
- **Modules:** Draconic's own (AOE sets the size, Speed, Energy, Junk Filter, Ender Collection) and the drill's own:
  Range, Efficiency, Fortune or Silk Touch, Magnet, Smelt, XP, Rift Link (drops into a linked chest or Rift Vault),
  Light Placer, Freeze, Fill Holes, Ore Locate, Tank Link (lava and water into a Rift Tank), Filter (Keep / Void /
  Chest per item or tag, with JEI drag-and-drop), Shears (leaves, vines, cobwebs and grass drop as themselves),
  Muffler (the drill's break sounds, fizzle and hum at 20% for everyone near, config `mufflerPercent`), Liquid Void
  (lava and water in the dig area are cleared away; a linked Rift Tank and Freeze go first) and Restore (below). Any
  module can be switched off on the Modules tab without taking it out.
- **Safe:** breaks go through the normal block-break event, so claims and spawn protection hold. It never breaks
  unbreakable blocks, the `draconicascension:laser_drill_immune` tag, or chests and machines (config
  `mineTileEntities`), and it won't fire at a chest or machine unless you sneak.

## Restore module

Its own switch, `laserRestore`, **off** by default (also needs `laserDrill`). Wyvern drills and up. While it is on,
holding use fills holes instead of digging: a spot gets a block back only where it is empty now and the world seed says
it was solid. It never replaces a block, never raises land or fills caves, never puts back bedrock, and ores come back
as their stone. Structures, geode shells and spots beside lava or obsidian are left alone; claims count. While you hold
the drill, the missing ground where you aim glows faintly. When the ground doesn't match the seed (older or modded world
generation) it fills nothing; superflat worlds fill from their layer list, void worlds can't be read.

- **Material:** Dirt & stone follows the biome (grass, dirt and stone; sand and sandstone in deserts, red sand and
  terracotta in badlands, snow blocks on snowy slopes, gravel, podzol or mycelium where the world had them; stone on
  bare peaks; netherrack, soul sand, soul soil, nylium, basalt and blackstone in the Nether; end stone in the End).
  Original (Draconic and up) puts back the world's own blocks, at twice the energy.
- **Options by tier:** Wyvern: Dirt & stone, Topsoil and Layers (only the top 1 to 8 layers), Mine ores (ores in the
  grid are mined and their spot filled at once), Keep fill and Take out, at most a 3x3 grid. Draconic: Original,
  Plants and Trees, the drill's full size. Chaotic: Flowing water and Area. The Creative drill has all of them.
- **Blocks:** from the drill's own store first, then your inventory, then a linked Rift Vault (Rift Link module, Chest
  on). Each block also costs 10% of the drill's energy a block (`[laserDrill.moduleCost] restore`).
- **Store:** up to 2,048 blocks (config `restoreStore`). With Keep fill on (off by default) the dirt, stone and
  biome surface blocks the drill digs go into the store first; Take out moves them into your inventory.
- **Preview:** the Restore tab says what the next fill needs ("Fills 42 blocks: ...; you have 120 (store 20, inventory
  100, Vault 0). 10 short."); top right "Fills 42" or red "10 short"; for an area box "Counting 40%" while it counts.
- **Area** (Chaotic and Creative): use marks two corners, and the box between them (up to 64 across, config
  `restoreAreaMaxSide`) is restored in the background, loaded chunks only, while the drill is in your inventory. It
  stops when blocks or energy run out and goes on when refilled; sneak + use cancels. One Undo takes the whole job back.
- **Undo** takes a restore back; the items come back to your inventory or the Vault they came from.

## Look and sound

- In hand, a crystal floats at the drill's head in two crossed steel rings; it turns slowly, and the rings spin up
  while the beam fires. The Chaotic drill is black steel with red cracks.
- The beam is thick, in the tier colour, and stays on your hand as you move. Sparks fly where it hits; the Chaotic one
  throws small red arcs. The blocks it will mine are outlined in the tier colour. Other players see your beam.
- A low hum while it fires (vanilla's beacon hum, pitched by tier), at the strip's Hum setting.
- One break sound per dig (the aimed block's, a bit louder for a big dig), not one per block; every block still
  throws its particles. Config `oneBreakSoundPerDig` (on) goes back to one per block.
- The optional HD resource pack has the drills and their modules at 32x and 64x.

## Recipes

Fusion. The Drake Laser Drill: a Drake Pickaxe with a Drake Rift Crystal, a Draconium Core and two Draconium Ingots.
Each tier above: the drill below with that tier's Rift Crystal, core and energy core, plus an End Crystal (Wyvern), a
Nether Star (Draconic) or a Large Chaos Fragment (Chaotic). Fusion keeps the modules, the energy, the settings, the
links, the filter and the Restore store. The modules use Draconic's module recipes (a module core and materials).

## Config

`[laserDrill]` in the server file: per tier the widest size, range, speed, energy a block, store and charge rate, the
vein limit, link reach and Ore Locate reach; `ticksPerHardness`, `mineTileEntities`, `hurtsMobs` (off), `oneBreakSoundPerDig` (on),
`crossDimensionFee`, `orePingCost`, `mufflerPercent`, `undoDigs`, `undoMinutes`; Restore's `restoreStore`,
`restoreOriginalPercent` and the `restoreArea*` limits; `[laserDrill.moduleCost]` for each module's share. The switches:
`laserDrill` and `laserRestore` in `[features]` of `config/draconicascension-common.toml`.
