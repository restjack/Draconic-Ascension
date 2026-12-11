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
---

# Laser Drill

A hand-held **mining laser**. Hold use (right-click) to send a crystal beam at the blocks in front of you: every block in the area cracks at once, and each one breaks when its own time is done, so stone goes fast and obsidian takes a while. Each block uses energy stored in the drill. It comes in four tiers: the Drake, Wyvern, Draconic and Chaotic Laser Drill.

**Not craftable yet on most servers.** This feature is still being built and tested, so its recipes are switched off by default. Server owners: `/da feature laserDrill on` (ops), or set `laserDrill = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`.

| Tier | Widest area | Range | Speed | Energy a block | Holds | Module grid |
|---|---|---|---|---|---|---|
| Drake | 3x3 | 12 blocks | 1x | 600 OP | 1M OP | 2x2 (Draconium modules) |
| Wyvern | 5x5 | 16 blocks | 1.6x | 900 OP | 4M OP | 3x3 |
| Draconic | 7x7 | 24 blocks | 2.5x | 1,400 OP | 16M OP | 4x4 |
| Chaotic | 9x9 | 32 blocks | 4x | 2,000 OP | 64M OP | 5x5 |

## Mining

- The beam goes where you look, up to the tier's range. The area is a square on the face you hit, centred on the block you look at.
- A block's time follows its hardness: stone takes under half a second on a Drake drill, obsidian 15 seconds. Higher tiers and Speed modules are faster.
- Look away and the blocks you left lose their progress.
- It never breaks unbreakable blocks or blocks that hold things (chests, machines). With **Floor** on (the default) it never breaks the block you stand on either.
- Claims and protected areas work as for any block you break by hand.
- With too little energy it fizzles and says so on the action bar. In creative mode it is free (but not instant).

## Modes and the settings wheel

Hold **V** (change it in Controls, in the Draconic Ascension group) with a drill in your hand to open the settings wheel. Point at a slice and click or scroll up to change it one step on; right-click or scroll down goes back. Let go of the key to close it. The game does not pause.

- **Mode:** what the beam takes. The four modes are also in the wheel's inner ring; click one to pick it.
  - **Area:** every block in the square, 1 to 3 layers deep.
  - **Ore only:** only ores in the square; the stone around them stays.
  - **Vein:** aim at an ore and the drill follows the whole vein of that ore, up to 16 (Drake), 32 (Wyvern), 64 (Draconic) or 128 (Chaotic) blocks. Every block of it cracks at once.
  - **Tunnel:** digs straight in from the face you hit, a layer at a time, 8 to 64 blocks long. Keep holding use and walk in after it.
- **Size:** the square's width, up to your AOE module and the tier. It is the same setting as "Mining AOE" in the module grid.
- **Depth:** layers deep in Area and Ore only; the tunnel's length in Tunnel mode.
- **Range:** how far the beam reaches, in steps of 4, up to the tier's range.
- **Floor:** on keeps the block under your feet, so you can't fall through.
- **Filter, Magnet, Chest:** greyed for now; they come with their modules in a later update.
- **Volume:** scroll on the middle of the wheel. It sets how loud breaking and the drill's sounds are (0 is silent).

While you drill, the action bar shows the mode and size, the range, where drops go, the energy left and the blocks left. Below 10% energy it warns you once with a low note.

## Modules

Open the drill's module grid with the Draconic module key. It takes Draconic's own modules:

- **AOE** sets the size (1x1 without one), up to the tier's widest area. The grid's "Mining AOE" setting picks a smaller size.
- **Speed** mines faster.
- **Energy** holds more.
- **Junk Filter** voids the drops you list; **Ender Collection** sends drops to your ender chest. Other drops land at your feet.

DA's own modules come in later updates.

## Charging

The drill only takes energy in; it never powers anything else. Charge it on a [Rift Charger](../energy_network/rift_charger.md) (its pad, its area or a paired Link Card) or in any charger, OP or RF.

## Recipes

The Drake Laser Drill is fused from a Drake Pickaxe with a Drake Rift Crystal, a Draconium Core and two Draconium Ingots. Each tier above is fused from the one below with that tier's Rift Crystal, core and energy core, plus an End Crystal (Wyvern), a Nether Star (Draconic) or a Large Chaos Fragment (Chaotic). Fusion keeps the modules, the energy and the enchantments.

<Recipe id="draconicascension:laser_drill/drake_laser_drill" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:laser_drill/wyvern_laser_drill" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:laser_drill/draconic_laser_drill" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:laser_drill/chaotic_laser_drill" fallbackText="This recipe is switched off on this server." />
