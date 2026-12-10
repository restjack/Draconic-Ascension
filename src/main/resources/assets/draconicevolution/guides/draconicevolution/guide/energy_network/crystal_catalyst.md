---
navigation:
  title: "Crystal Network Monitor"
  parent: energy_network/index.md
  icon: draconicascension:crystal_catalyst
  position: 18
item_ids:
  - draconicascension:crystal_catalyst
---

# Crystal Network Monitor

The **Crystal Network Monitor** shows where a Draconic energy network's power goes. It moves no power itself (it was called the Crystal Catalyst before). Link it to any energy crystal with the **Crystal Binder** and right-click it.

**Network**: every crystal it can reach; line thickness is the power on that link, a dot runs the way it flows, a bar shows charge. **Crystals**: each crystal's charge and power in and out. **Machines**: what Field and wireless crystals feed. **Alerts**: unpowered or capped machines, empty crystals, unloaded chunks, full I/O crystals.

**Show flows in the world** (the first button on its screen, or sneak + right-click on the block) draws the flows in the world; only you see them. The eye on a crystal or machine row, or the Locate button for the crystal you clicked, shows that block through walls for 30 s. On a big network only the 4,000 lines nearest you are drawn. A comparator reads the whole network's charge, 0 empty to 15 full. **Redstone output**: Off, On below 20% charge, or On while there are warnings. Rates are in OP/t. It never loads chunks and stops at 256 crystals.

**Status glow**: the crystal stays green; a glow in its core is steady while it is linked to a network and gone when it is not. It uses no power, so it never pulses amber.

**From afar**: the [Portal Tablet](../equipment/dislocator_tablet.md)'s **Network Map** shows every loaded Monitor of yours and your team, in any dimension, on a map.

Only the owner, their team or an op see the full data. Anyone else gets the totals, the counts and the redstone state: no positions, block names or owner, and no world overlay.

<Recipe id="draconicascension:crystal_catalyst" fallbackText="This recipe is switched off on this server." />
