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
| Drake | 3x3 | 12 blocks | 1x | 600 OP | 1M OP | 2x2 (Draconium modules) |
| Wyvern | 5x5 | 16 blocks | 1.6x | 900 OP | 4M OP | 3x3 |
| Draconic | 7x7 | 24 blocks | 2.5x | 1,400 OP | 16M OP | 4x4 |
| Chaotic | 9x9 | 32 blocks | 4x | 2,000 OP | 64M OP | 5x5 |

- **Modes** (hold V for the settings wheel): Area (the square, 1 to 3 deep), Ore only, Vein (follows an ore vein, up
  to 16 / 32 / 64 / 128 blocks by tier) and Tunnel (8 to 64 long, digs forward while held). The wheel also sets the
  range, Floor (never the block you stand on, on by default) and the sound: the Volume slice mutes or unmutes with a
  click and sets the break sounds with the mouse wheel; the middle sets the laser hum.
- **Undo** (on the wheel, click twice): puts your last dig back (one hold of use), up to your last 3 digs within 10
  minutes (config `undoDigs`, `undoMinutes`). Each block needs its own item from your inventory, then the linked chest
  (cobblestone for stone, dirt for grass; ores need the ore); what is missing stays empty and is listed in chat. Chests
  and machines never come back, a spot changed since keeps its change, and claims count. Free and exact in creative.
- **Modules:** Draconic's own (AOE sets the size, Speed, Energy, Junk Filter, Ender Collection) and the drill's own:
  Range, Efficiency, Fortune or Silk Touch, Magnet, Smelt, XP, Rift Link (drops into a linked chest or Rift Vault),
  Light Placer, Freeze, Fill Holes, Ore Locate, Tank Link (lava and water into a Rift Tank), Filter (Keep / Void /
  Chest per item or tag, with JEI drag-and-drop), Shears (leaves, vines, cobwebs and grass drop as themselves) and
  Liquid Void (lava and water in the dig area are cleared away; a linked Rift Tank and Freeze go first).
- **Safe:** breaks go through the normal block-break event, so claims and spawn protection hold. It never breaks
  unbreakable blocks, the `draconicascension:laser_drill_immune` tag, or chests and machines (config
  `mineTileEntities`), and it won't fire at a chest or machine unless you sneak.

## Look and sound

- In hand, a crystal floats at the drill's head in two crossed steel rings; it turns slowly, and the rings spin up
  while the beam fires. The Chaotic drill is black steel with red cracks.
- The beam is thick, in the tier colour, and stays on your hand as you move. Sparks fly where it hits; the Chaotic one
  throws small red arcs. The blocks it will mine are outlined in the tier colour. Other players see your beam.
- A low hum while it fires (vanilla's beacon hum, pitched by tier), at the wheel's Laser hum setting.
- One break sound per dig (the aimed block's, a bit louder for a big dig), not one per block; every block still
  throws its particles. Config `oneBreakSoundPerDig` (on) goes back to one per block.
- The optional HD resource pack has the drills and their modules at 32x and 64x.

## Recipes

Fusion. The Drake Laser Drill: a Drake Pickaxe with a Drake Rift Crystal, a Draconium Core and two Draconium Ingots.
Each tier above: the drill below with that tier's Rift Crystal, core and energy core, plus an End Crystal (Wyvern), a
Nether Star (Draconic) or a Large Chaos Fragment (Chaotic). Fusion keeps the modules, the energy, the settings, the
links and the filter. The modules use Draconic's module recipes (a module core and materials).

## Config

`[laserDrill]` in the server file: per tier the widest size, range, speed, energy a block, store and charge rate, the
vein limit, link reach and Ore Locate reach; `ticksPerHardness`, `mineTileEntities`, `hurtsMobs` (off), `oneBreakSoundPerDig` (on),
`crossDimensionFee`, `orePingCost`. The switch: `laserDrill` in `[features]` of `config/draconicascension-common.toml`.
