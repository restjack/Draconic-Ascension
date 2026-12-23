---
navigation:
  title: "Draconic Ascension"
  icon: draconicascension:draconic_rift_crystal
  position: 8
---

# Draconic Ascension

Draconic Ascension (DA) is an add-on for this port. It adds blocks and items to every part of Draconic Evolution, mostly in the same four tiers: Drake, Wyvern, Draconic and Chaotic. Each page below lists what DA adds to one section of this guide, what it changes in Draconic's own blocks (very little), and what is switched off.

New here? [Getting Started](getting_started.md) covers your first steps: what to build first, power, the Rift network and the Control tab. Then [What to Build Next](next_steps/index.md) walks you from your first Draconium to the Chaotic tier, one tier at a time.

Every DA card, and what it goes in, is on [Cards](cards.md).

## Off by default

Every feature is on by default except the ones below, which are still being built. Server owners can switch a feature on or off: `/da feature <key> on` or `off` (ops), then `/reload`. A feature that is off can't be crafted: its recipes don't load and JEI doesn't show them. Editing `config/draconicascension-common.toml` works too, but packs that turn off NeoForge's config watcher (FTB Evolution 2 does) only read it at a restart. In single player: Mods, Draconic Ascension, Config, Features.

- `crystalCompanion`: [Crystal Companion](../equipment/crystal_companion.md)
- `weaveBuiltIn`: [Crystal Weave](../machines/crystal_weave.md), Ward Crystals and quarry crystals on the Weave without an I/O
- `weaveLogic`: [Crystal Weave](../machines/crystal_weave.md), Weave Logic Cards (gates, timers, counters) in a Weave I/O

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
