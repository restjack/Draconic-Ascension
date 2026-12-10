---
navigation:
  title: "Draconic Ascension"
  icon: draconicascension:draconic_rift_crystal
  position: 8
---

# Draconic Ascension

Draconic Ascension (DA) is an add-on for this port. It adds blocks and items to every part of Draconic Evolution, mostly in the same four tiers: Drake, Wyvern, Draconic and Chaotic. Each page below lists what DA adds to one section of this guide, what it changes in Draconic's own blocks (very little), and what is switched off.

New here? [What to Build Next](next_steps/index.md) walks you from your first Draconium to the Chaotic tier, one tier at a time.

## Off by default

A feature that is off can't be crafted: its recipes don't load and JEI doesn't show them. Server owners can switch one on: `/da feature <key> on` (ops), then `/reload`. Editing `config/draconicascension-common.toml` works too, but packs that turn off NeoForge's config watcher (FTB Evolution 2 does) only read it at a restart. In single player: Mods, Draconic Ascension, Config, Features.

- `crystalWeave`: [Crystal Weave](../machines/crystal_weave.md)
- `soulSpawner`: [Soul Spawner Tiers](../machines/soul_spawner_tiers.md)
- `riftNexus`: [Rift Nexus](../endgame/rift_nexus.md)

## Everywhere

- Draconium ore is added once to chunks made before Draconic Evolution was installed.
- Draconium ore works in other mods' crushers (Ender IO, Energized Power, FTB IC, LTXI, Oritech): switch `crusherOreRecipes`, on, in `[features]` in `config/draconicascension-common.toml`.
- Mystical Agriculture's Draconium ore infusion recipe is fixed.
- Sneak + right-click any DA block with a wrench to pick it up with its settings and energy.
- In our pack: a Draconic Evolution quest chapter and a Draconic Ascension chapter that follows [The Tier Ladder](../fusion_crafting/tier_ladder.md).

## By section

<SubPages />
