---
navigation:
  title: "Field Crystal"
  parent: energy_network/index.md
  icon: draconicascension:wyvern_field_crystal
  position: 16
item_ids:
  - draconicascension:drake_field_crystal
  - draconicascension:wyvern_field_crystal
  - draconicascension:draconic_field_crystal
  - draconicascension:chaotic_field_crystal
  - draconicascension:creative_field_crystal
---

# Field Crystal

A **Field Crystal** powers every machine in a box around it, fed from a Draconic energy crystal network. Link it to a relay crystal with the **Crystal Binder**, then right-click it to set it up.

Tiers (most OP/t per machine, machines at once, links): **Drake** 8k, 16, 1; **Wyvern** 32k, 32, 2; **Draconic** 128k, 64, 2; **Chaotic** 512k, 128, 3. The largest box radius is 4 / 6 / 8 / 12 by default; a server can change it in the gadgets config.

In its screen set the box (radius and offset per axis; turn on **Area** to see its outline), the **mode** (all machines, an allow list or a deny list: tick machines in the list), redstone, and see which machines get power. Click a machine's name to locate it for 30 seconds. It only takes power; it never gives any back.

**Status glow**: the crystal keeps its tier colour; a glow in its core shows its state: steady while it runs, an amber pulse when its buffer is empty and a link could feed it, none when redstone stops it or it has no link.

**Oxygen** and **Food** for players are on the [Ward Crystal](ward_crystal.md) now. An older Field Crystal's stored food moves to the Ward Crystal that wards its chunk when the world loads, or drops on the block as food.

## Creative Field Crystal

Creative tab only; no recipe makes it. It needs no power: it powers its machines with nothing linked in. Chaotic reach and limits.

<Recipe id="draconicascension:field_crystal/drake_field_crystal" fallbackText="This recipe is switched off on this server." />
