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
| [Soul Spawner Tiers](../machines/soul_spawner_tiers.md) | Wyvern, Draconic, Chaotic | Draconic's spawner, faster, more mobs, OP per mob, caps | `soulSpawner` (**off**) |
| [Enchanter Tiers](../machines/draconic_enchanter.md) | Wyvern, Draconic, Chaotic | Pick the enchantment and level, past the vanilla max; merge books | `enchanter` (**off**) |
| [Celestial Manipulator Tiers](../machines/celestial_tiers.md) | Wyvern, Draconic, Chaotic | Redstone modes, weather lock, longer skips, time speed | `celestial` (on) |
| [Sensor](../machines/draconic_sensor.md) | Drake to Chaotic | Redstone from weather, time, mobs, players or items | `sensor` (on) |
| [Launch Pad](../machines/launch_pad.md) | Drake to Chaotic | Flings a player who steps on it, aimed and powered | `launchPad` (**off**) |
| [Elevator Crystal](../machines/elevator_crystal.md) | Drake to Chaotic | Jump to go up to the next one, sneak to go down | `elevator` (**off**) |
| [Repair Station](../machines/repair_station.md) | Wyvern, Draconic, Chaotic | Repairs an item's durability with energy, no XP | `repairStation` (**off**) |
| [Disenchanter Tiers](../machines/disenchanter.md) | Wyvern, Draconic, Chaotic | Pulls enchantments off an item onto books, one or all | `disenchanter` (**off**) |
| [Crystal Quarry](../machines/crystal_quarry.md) | Drake to Chaotic, Creative | A 3x3 multiblock that mines a lane of chunks down to a set Y | `crystalQuarry` (**off**) |
| [Chrono Crystal](../machines/chrono_crystal.md) | Drake to Chaotic, Creative | Speeds up machines and growing blocks in a cube around it | `chronoCrystal` (**off**) |
| [Crystal Weave](../machines/crystal_weave.md) | Drake to Chaotic | Redstone on 16 colour channels between linked crystals | `crystalWeave` (**off**) |
| [Rift Tanks](../machines/rift_tank.md) | Drake to Chaotic | Tanks with the same colours share their fluids | `riftTank` (on) |
| [Decorative Blocks](../machines/decorative_blocks.md) | Drake to Chaotic | Building blocks, fences and walls, lights, lamps, lanterns, a trophy pedestal | `decorative` (on) |
| [Vault](../machines/rift_vault.md), Vault Tablet, Vault Terminal | Drake to Chaotic | Chests whose items live on a channel; open them from afar | `riftVault` (on) |

The vault page also covers the Vault Colour Key, the Vault Upgrade Kits and the upgrade cards.

## Changes to Draconic

- Draconic's own Mob Grinder and Celestial Manipulator work as before. They are the first tier: fusion turns them into the Wyvern tier, and the grinder keeps its XP, filter and weapon.
- Draconic's Rain Sensor and Entity Detectors are unchanged. The Sensor is made from them.
- Draconic's Stabilized Spawner works as before. A Soul Spawner Kit swaps it for a Soul Spawner in place and gives its core back.

## Off by default

- `soulSpawner`: [Soul Spawner Tiers](../machines/soul_spawner_tiers.md)
- `launchPad`: [Launch Pad](../machines/launch_pad.md)
- `elevator`: [Elevator Crystal](../machines/elevator_crystal.md)
- `enchanter`: [Enchanter Tiers](../machines/draconic_enchanter.md)
- `repairStation`: [Repair Station](../machines/repair_station.md)
- `disenchanter`: [Disenchanter Tiers](../machines/disenchanter.md)
- `crystalQuarry`: [Crystal Quarry](../machines/crystal_quarry.md)
- `chronoCrystal`: [Chrono Crystal](../machines/chrono_crystal.md)
