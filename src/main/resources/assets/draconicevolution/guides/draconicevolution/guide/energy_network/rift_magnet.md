---
navigation:
  title: "Rift Magnet"
  parent: energy_network/index.md
  icon: draconicascension:drake_rift_magnet
  position: 15
item_ids:
  - draconicascension:drake_rift_magnet
  - draconicascension:wyvern_rift_magnet
  - draconicascension:draconic_rift_magnet
  - draconicascension:chaotic_rift_magnet
---

# Rift Magnet

The **Rift Magnet** pulls dropped items and XP orbs from a box around it into an 18-slot buffer and an XP tank.

Tiers: **Drake** reach 4 blocks (10,000 XP), **Wyvern** 8 (50,000 XP), **Draconic** 16 (250,000 XP), **Chaotic** 32 (1,500,000 XP). Set the box with **Rad** and **Off** for X, Y and Z; copy, paste and reset it.

The box is outlined while the magnet's screen is open. **Show area** keeps the outline shown and sends pulses from the antenna out to the edge of the box.

Power: a small upkeep while it is on (smaller box, smaller upkeep) plus OP for every item and XP point, from a Draconic relay, wireless or I/O crystal linked to it with the **Crystal Binder** (up to 4 links), a cable on any face, or a Rift channel picked in its screen.

**Filter**: off, allow list or deny list, by item id, a whole mod (@create) or a tag (#c:ores). The hand button adds the held item; right-click it to pick its mod or one of its tags instead. **Out** sides (the **Sides** button) send the buffer into a chest or pipe. **XP tank**: Take or Store levels in the screen (Click 1 level, Shift 10, Ctrl all), or pump it out as liquid XP (any liquid XP from another mod, 20 mB a point). A comparator reads how full the item buffer is, not the XP tank.

It ignores items a player threw in the last 3 seconds, and leaves other teams' claims and Ward Crystal areas alone (a server setting).

Breaking it keeps its settings, XP and energy on the item (the item buffer drops). The Fusion upgrade to the next tier keeps them too.

## Recipes

The Drake magnet is made on a crafting table: Draconic's **Magnet** in the middle, two Draconium Cores beside it, Draconium Ingots and Hoppers around them. Each higher tier is a Fusion upgrade with the tier below as the catalyst.

<Recipe id="draconicascension:gadgets/drake_rift_magnet" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:gadgets/wyvern_rift_magnet" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:gadgets/draconic_rift_magnet" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:gadgets/chaotic_rift_magnet" fallbackText="This recipe is switched off on this server." />
