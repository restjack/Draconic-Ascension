---
navigation:
  title: "Machines: what DA adds"
  parent: draconic_ascension/index.md
  icon: draconicascension:draconic_mob_grinder
  position: 5
---

# Machines: what DA adds

What Draconic Ascension adds to Draconic's **Machines** section, and what it changes there. "Switch" is the key in the `[features]` section of `config/draconicascension-common.toml`.

## Added

| Block or item | Tiers | What it does | Switch |
|---|---|---|---|
| [Mob Grinder Tiers](../machines/mob_grinder_tiers.md) | Wyvern, Draconic, Chaotic | Bigger zone, Looting, faster kills, a bigger XP tank | `mobGrinder` (on) |
| [Soul Spawner Tiers](../machines/soul_spawner_tiers.md) | Wyvern, Draconic, Chaotic | Draconic's spawner, faster, more mobs, OP per mob, caps | `soulSpawner` (on) |
| [Enchanter Tiers](../machines/draconic_enchanter.md) | Drake, Wyvern, Draconic, Chaotic | Pick the enchantment and level, past the vanilla max; merge books | `enchanter` (on) |
| [Celestial Manipulator Tiers](../machines/celestial_tiers.md) | Wyvern, Draconic, Chaotic | Redstone modes, weather lock, longer skips, time speed | `celestial` (on) |
| [Sensor](../machines/draconic_sensor.md) | Drake to Chaotic | Redstone from weather, time, mobs, players or items | `sensor` (on) |
| [Launch Pad](../machines/launch_pad.md) | Drake to Chaotic | Flings a player who steps on it, aimed and powered | `launchPad` (on) |
| [Elevator Crystal](../machines/elevator_crystal.md) | Drake to Chaotic | Jump to go up to the next one, sneak to go down | `elevator` (on) |
| [Repair Station](../machines/repair_station.md) | Drake, Wyvern, Draconic, Chaotic | Repairs an item's durability with energy, no XP | `repairStation` (on) |
| [Disenchanter Tiers](../machines/disenchanter.md) | Drake, Wyvern, Draconic, Chaotic | Pulls enchantments off an item onto books, one or all | `disenchanter` (on) |
| [Crystal Quarry](../machines/crystal_quarry.md) | Drake to Chaotic, Creative | A 3x3 multiblock that mines a lane of chunks, a box or a tunnel, and can put the land back | `crystalQuarry` (on) |
| [Chrono Crystal](../machines/chrono_crystal.md) | Drake to Chaotic, Creative | Speeds up machines and growing blocks in a cube around it | `chronoCrystal` (on) |
| [Crystal Weave](../machines/crystal_weave.md) | Drake to Chaotic | Redstone on 16 colour channels between linked crystals | `crystalWeave` (on) |
| [Weave built-in crystals](../machines/crystal_weave.md) | Ward Crystal, Crystal Quarry | Those blocks join the Weave without an I/O | `weaveBuiltIn` (**off**) |
| [Weave Logic Cards](../machines/crystal_weave.md) | One card for every gate | AND, OR, XOR, NOT, Timer, Counter, Compare and Latch on the Weave's redstone colours | `weaveLogic` (**off**) |
| [Rift Tanks](../machines/rift_tank.md) | Drake to Chaotic | Tanks with the same colours share their fluids | `riftTank` (on) |
| [Decorative Blocks](../machines/decorative_blocks.md) | Drake to Chaotic | Building blocks, fences and walls, lights, lamps, lanterns, a trophy pedestal | `decorative` (on) |
| [Vault](../machines/rift_vault.md), Vault Tablet, Vault Terminal | Drake to Chaotic | Chests whose items live on a channel; open them from afar | `riftVault` (on) |

The vault page also covers the Vault Colour Key, the Vault Upgrade Kits and the upgrade cards.

## Changes to Draconic

- Draconic's own Mob Grinder and Celestial Manipulator work as before. They are the Drake step: fusion turns them into the Wyvern tier, and the grinder keeps its XP, filter and weapon.
- Draconic's Rain Sensor and Entity Detectors are unchanged. The Sensor is made from them.
- Draconic's Stabilized Mob Spawner works as before and is the Drake step. A Soul Spawner Kit swaps it for a Soul Spawner in place and gives its core back.

## Off by default

- `weaveBuiltIn`: Ward Crystals and quarry crystals joining the Crystal Weave without an I/O is still being tried. Links made while it was on stay saved when it is off, and carry nothing.
- `weaveLogic`: Weave Logic Cards are still being tried. Cards already in an I/O stay there when it is off, and give nothing.
