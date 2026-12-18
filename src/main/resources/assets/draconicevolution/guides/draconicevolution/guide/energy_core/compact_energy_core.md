---
navigation:
  title: "Compact Energy Core"
  parent: energy_core/index.md
  icon: draconicascension:drake_compact_energy_core
  position: 6
item_ids:
  - draconicascension:drake_compact_energy_core
  - draconicascension:wyvern_compact_energy_core
  - draconicascension:draconic_compact_energy_core
  - draconicascension:chaotic_compact_energy_core
  - draconicascension:creative_compact_energy_core
---

# Compact Energy Core

The **Compact Energy Core** is a one-block energy store: no stabilizers, no multiblock. It looks like a tiny Energy Core that grows and brightens as it fills.

Tiers: **Drake** 4M OP (64k OP/t in and out), **Wyvern** 64M (512k OP/t), **Draconic** 1G (4M OP/t), **Chaotic** 16G (32M OP/t).

Each side is **In** (takes power), **Out** (pushes power into the block there) or **Off**, set on a drawing of the core like every DA block with sides. Redstone can switch the Out sides. A comparator reads how full it is. Draconic crystals, cables and FE all work.

**Channel storage**: switch it on in its screen and pick a Rift channel. The core becomes that channel's store: spare power fills it, outputs draw from it when the inputs stop. Its faces keep working at the same time. It counts as a crystal of its tier for reach and fees: a Drake core reaches 500 blocks and a Wyvern core 2,000 (both in their own dimension), a Draconic core its whole dimension, a Chaotic core any dimension, and power in and out pays the fee for that distance.

Breaking it keeps the energy and every setting on the item. The Fusion upgrade to the next tier keeps them too.

## Creative Compact Energy Core

Creative tab only; no recipe makes it. Endless storage: it never runs dry and never fills. It gives and takes up to the Chaotic rate.

## Recipes

The Drake core is made on a crafting table: Draconic's **Wyvern Energy Controller** in the middle, two Draconium Cores beside it, Draconium Ingots and Redstone Blocks around them. Each higher tier is a Fusion upgrade with the tier below as the catalyst.

<Recipe id="draconicascension:gadgets/drake_compact_energy_core" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:gadgets/wyvern_compact_energy_core" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:gadgets/draconic_compact_energy_core" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:gadgets/chaotic_compact_energy_core" fallbackText="This recipe is switched off on this server." />
