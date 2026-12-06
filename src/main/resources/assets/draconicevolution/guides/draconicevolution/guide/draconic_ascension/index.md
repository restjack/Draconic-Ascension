---
navigation:
  title: "Draconic Ascension"
  icon: draconicascension:draconic_rift_crystal
  position: 8
---

# Draconic Ascension

Draconic Ascension (DA) is an add-on for this port. It adds blocks and items to every part of Draconic Evolution, mostly in the same four tiers: Drake, Wyvern, Draconic and Chaotic. Each page below lists what DA adds to one section of this guide, what it changes in Draconic's own blocks (very little), and what is switched off.

## Off by default

Features still being tested can't be crafted yet: their recipes don't load and JEI doesn't show them. Server owners can switch one on: set its key to `true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`.

- `decorative`: [Decorative Blocks](../machines/decorative_blocks.md)
- `injectorKits`: [Injector Upgrade Kits](../fusion_crafting/injector_kits.md)
- `soulbound`: [Soulbound Module](../equipment/soulbound.md)
- `looting`: [Looting Modules for the scythe](../equipment/scythe.md)
- `sensor`: [Draconic Sensors](../machines/draconic_sensor.md)

## Everywhere

- Draconium ore is added once to chunks made before Draconic Evolution was installed.
- Draconium ore works in other mods' crushers (Ender IO, Energized Power, FTB IC, LTXI, Oritech): switch `crusherOreRecipes`, on, at the top of `config/draconicascension-common.toml`.
- Mystical Agriculture's Draconium ore infusion recipe is fixed.
- Sneak + right-click any DA block with a wrench to pick it up with its settings and energy.
- In our pack: a Draconic Evolution quest chapter and a Draconic Ascension chapter that follows [The Tier Ladder](../fusion_crafting/tier_ladder.md).

## By section

<SubPages />
