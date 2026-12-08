---
navigation:
  title: "Rift Meter"
  parent: energy_network/index.md
  icon: draconicascension:rift_meter
  position: 13
item_ids:
  - draconicascension:rift_meter
---

# Rift Meter

The **Rift Meter** shows a channel's flow, store and members; a comparator reads the value you pick.

Its **alarm** gives redstone (and a bell if you want) when the store is low, a member is offline, the channel has no source or the flow drops below a set amount. Every condition starts off.

**Channel storage**: switch it on in a [Compact Energy Core](../energy_core/compact_energy_core.md)'s screen and pick a channel. The core becomes the channel's store: spare power fills it, outputs use it when the inputs stop. It counts as a crystal of its tier for reach and fees: a Drake core reaches 500 blocks and a Wyvern core 2,000 (both in their own dimension), a Draconic core its whole dimension, a Chaotic core any dimension, and power in and out pays the fee for that distance.

Every Rift block has redstone control (**Always on**, **With signal**, **Without signal**, **Always off**) and a comparator output.

<Recipe id="draconicascension:rift/rift_meter" fallbackText="This recipe is switched off on this server." />
