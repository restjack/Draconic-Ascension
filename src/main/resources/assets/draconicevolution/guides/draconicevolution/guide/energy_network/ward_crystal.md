---
navigation:
  title: "Ward Crystal"
  parent: energy_network/index.md
  icon: draconicascension:wyvern_ward_crystal
  position: 17
item_ids:
  - draconicascension:drake_ward_crystal
  - draconicascension:wyvern_ward_crystal
  - draconicascension:draconic_ward_crystal
  - draconicascension:chaotic_ward_crystal
  - draconicascension:creative_ward_crystal
---

# Ward Crystal

A **Ward Crystal** protects the chunks you pick. Link it to a relay crystal with the **Crystal Binder**, then right-click it and paint chunks on its map.

In warded chunks it can stop hostile, passive or chosen mobs from spawning, keep endermen and shulkers from teleporting in or out, and stop mob griefing and creeper, ghast and wither block damage. Bosses, spawners, eggs, breeding, commands, tamed and named mobs are left alone.

Tiers (reach, most chunks, extra chunks it may keep loaded): **Drake** 3x3, 9, 0; **Wyvern** 7x7, 25, 2; **Draconic** 15x15, 100, 6; **Chaotic** 25x25, 300, 12. It pays about 1,000 OP/t per warded chunk from the network, with a 30 second grace buffer. Chunk loading is off unless the server turns it on.

With chunk loading on, a ward keeps its own chunk loaded for 10 minutes after it goes down (no power) or off (redstone), so power or a signal can bring it back; then the chunk unloads like any other. If the server respects claims, a chunk another team claims leaves the ward (and its chunk loading) within 30 seconds. The crystal's own chunk stays.

The map zooms with the mouse wheel and pans with middle-drag. A chunk another crystal already wards can't be painted. **Locate** outlines a crystal in the world for 30 seconds. The **Wards** page lists your team's crystals with copy, paste and reset.

**Players** page: **Oxygen** keeps the air of every player in a warded chunk full (2,000 OP/t per player short of air). **Food** feeds hungry players there once a second from food stored in the crystal (20,000 OP per food point). The store holds 640 food points per tier (Drake 640, Wyvern 1,280, Draconic 1,920, Chaotic 2,560). Fill it by right-clicking the crystal with food or by hopper or pipe; soups, honey bottles and other food that leaves a bowl or a bottle are refused. Both are off on a new crystal, work only while the ward runs, and are paid from the buffer, never from the ward's own next second. Breaking the crystal drops its stored food.

**Scope**: **Team** (the owner's team changes it too, the default) or **Personal** (only the owner changes it). **Public** is greyed: a ward can't be opened to everyone. The **Owner lock** keeps everyone but the owner out. Anyone may look; operators may always change it.

**Status glow**: the crystal stays Rose; a glow in its core shows its state: steady while it wards, an amber pulse when its power is low, none when it is down or off.

Breaking a crystal keeps its settings on the item; placed again, its chunk pattern follows it. Upgraded by Fusion; see JEI.

## Creative Ward Crystal

Creative tab only; no recipe makes it. It uses no power: the Chaotic range and chunk budget for free.
