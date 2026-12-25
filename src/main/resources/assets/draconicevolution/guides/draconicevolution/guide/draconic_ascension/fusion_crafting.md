---
navigation:
  title: "Fusion Crafting: what DA adds"
  parent: draconic_ascension/index.md
  icon: draconicascension:fusion_conductor
  position: 1
---

# Fusion Crafting: what DA adds

What Draconic Ascension adds to Draconic's **Fusion Crafting** section, and what it changes there. "Switch" is the key in the `[features]` section of `config/draconicascension-common.toml`.

## Added

| Block or item | Tiers | What it does | Switch |
|---|---|---|---|
| [Fusion Conductor](../fusion_crafting/conductor.md) | - | Sits on a Fusion Crafting Core and runs it from pipes | `machines` (on) |
| [Injector Upgrade Kits](../fusion_crafting/injector_kits.md) | Wyvern, Draconic, Chaotic | Raises a placed injector one tier | `injectorKits` (on) |

The `machines` switch only removes the conductor's recipe. Placed Fusion Conductors stop only with Draconic's `fusionConductor` switch (Draconic's server config, Extras section).

[The Tier Ladder](../fusion_crafting/tier_ladder.md) shows how DE and DA share the four tiers. Most DA blocks climb them by fusion: the block itself is the catalyst and keeps its settings.

## Changes to Draconic

None. Fusion crafting, the core and the injectors work as in Draconic. DA only adds recipes.

## Off by default

No feature on this page is off.
