---
navigation:
  title: "Draconic Ascension"
  icon: draconicascension:draconic_rift_crystal
  position: 8
---

# Draconic Ascension

Draconic Ascension (DA) is an add-on for this port. It adds blocks and items to every part of Draconic Evolution, mostly in the same four tiers: Drake, Wyvern, Draconic and Chaotic. Each page below lists what DA adds to one section of this guide, what it changes in Draconic's own blocks (very little), and what is switched off.

New here? [Getting Started](getting_started.md) covers your first steps: what to build first, power, the Rift network and the Control tab. Then [What to Build Next](next_steps/index.md) walks you from your first Draconium to the Chaotic tier, one tier at a time.

## Off by default

A feature that is off can't be crafted: its recipes don't load and JEI doesn't show them. Server owners can switch one on: `/da feature <key> on` (ops), then `/reload`. Editing `config/draconicascension-common.toml` works too, but packs that turn off NeoForge's config watcher (FTB Evolution 2 does) only read it at a restart. In single player: Mods, Draconic Ascension, Config, Features.

- `crystalWeave`: [Crystal Weave](../machines/crystal_weave.md)
- `soulSpawner`: [Soul Spawner Tiers](../machines/soul_spawner_tiers.md)
- `launchPad`: [Launch Pad](../machines/launch_pad.md)
- `elevator`: [Elevator Crystal](../machines/elevator_crystal.md)
- `repairStation`: [Repair Station](../machines/repair_station.md)
- `chaosLance`: [Chaos Lance](../equipment/chaos_lance.md)
- `laserDrill`: [Laser Drill](../equipment/laser_drill.md)
- `enchanter`: [Enchanter Tiers](../machines/draconic_enchanter.md)
- `riftNexus`: [Rift Nexus](../endgame/rift_nexus.md)
- `laserRestore`: [Laser Drill](../equipment/laser_drill.md) (the Restore module)
- `disenchanter`: [Disenchanter Tiers](../machines/disenchanter.md)
- `crystalQuarry`: [Crystal Quarry](../machines/crystal_quarry.md)
- `chronoCrystal`: [Chrono Crystal](../machines/chrono_crystal.md)
- `shieldGauntlet`: [Shield Gauntlet](../equipment/shield_gauntlet.md)

## Everywhere

- Draconium ore is added once to chunks made before Draconic Evolution was installed.
- Draconium ore works in other mods' crushers (Ender IO, Energized Power, FTB IC, LTXI, Oritech): switch `crusherOreRecipes`, on, in `[features]` in `config/draconicascension-common.toml`.
- Mystical Agriculture's Draconium ore infusion recipe is fixed.
- Sneak + right-click any DA block with a wrench to pick it up with its settings and energy.
- In creative mode DA has three tabs: **Draconic Ascension: Blocks** (machines and other working blocks), **Deco Blocks** (stone sets, walls, glass, lights, statues, pipes and more) and **Items** (tools, gear, kits, cards and keys).
- DA's screens, tooltips, Jade lines, chat and JEI pages show energy as **RF** (RF/t for rates) by default. It is the same energy as Draconic's OP, 1:1, so this guide, like the rest of Draconic's guide, says OP. To see OP in DA's text too: Mods, Draconic Ascension, Config, Units (`energyUnit` in `config/draconicascension-client.toml`).
- In our pack: a Draconic Evolution quest chapter and a Draconic Ascension chapter that follows [The Tier Ladder](../fusion_crafting/tier_ladder.md).

## By section

<SubPages />
