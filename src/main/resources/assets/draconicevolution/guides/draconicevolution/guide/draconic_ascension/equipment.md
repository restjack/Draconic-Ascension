---
navigation:
  title: "Tools, Armour & Modules: what DA adds"
  parent: draconic_ascension/index.md
  icon: draconicascension:drake_pickaxe
  position: 4
---

# Tools, Armour & Modules: what DA adds

What Draconic Ascension adds to Draconic's **Tools, Armour & Modules** section, and what it changes there. "Switch" is the key in the `[features]` section of `config/draconicascension-common.toml`.

## Added

| Block or item | Tiers | What it does | Switch |
|---|---|---|---|
| [Drake Gear](../equipment/drake_gear.md) | Pickaxe, sword, bow, chestpiece | A step between Netherite and Wyvern, with a 2x2 module grid | `drakeGear` (on) |
| [Scythe](../equipment/scythe.md) | Drake to Chaotic | A full-strength hit also hits every mob in an arc | `scythe` (on) |
| [Chaos Lance](../equipment/chaos_lance.md) | Drake to Chaotic | A beam weapon that runs on stored energy | `chaosLance` (on) |
| [Laser Drill](../equipment/laser_drill.md) | Drake to Chaotic | A mining laser with a Draconic module grid | `laserDrill` (on) |
| [Shield Gauntlet](../equipment/shield_gauntlet.md) | Drake to Chaotic | An area shield that keeps mobs and projectiles out | `shieldGauntlet` (on) |
| Looting Modules (on the scythe page) | I to IV | Looting for the scythe only; also needs `scythe` | `looting` (on) |
| [Soulbound Module](../equipment/soulbound.md) | Wyvern | The piece stays with you when you die | `soulbound` (on) |
| [Portal Pedestal](../equipment/dislocator_pedestal.md) | Drake to Chaotic | Walk-through portals to saved points | `pedestal` (on) |
| [Portal Tablet](../equipment/dislocator_tablet.md) | Drake to Chaotic | A handheld pedestal: a portal in front of you | `tablet` (on) |
| [Crystal Companion](../equipment/crystal_companion.md) | Draconium | A crystal creature that follows you like a tamed wolf | `crystalCompanion` (**off**) |
| Restore Module (on the laser drill page) | Wyvern | Puts back dug-away ground where the world seed had it; also needs `laserDrill` | `laserRestore` (on) |

## Changes to Draconic

- Draconic's Wyvern, Draconic and Chaotic tools, swords, staffs and chestpieces can take vanilla enchantments, for example from enchanted books on an anvil.
- Draconic's modules, module grids, Dislocators and portals are unchanged. The pedestal and the tablet read a Dislocator's saved points.

## Off by default

- `crystalCompanion`: the Crystal Companion is still being built. Placed companions stay when it is off.
