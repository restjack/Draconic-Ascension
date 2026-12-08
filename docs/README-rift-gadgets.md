<!-- README section for DA 1.4.0 (rift/gadgets: design items 54, 59, 64, 65). The coordinating session pastes this into README.md. -->

### Compact Energy Core

A one-block energy store for the mid game: no stabilizers, no multiblock. Four tiers (Drake since #116), each holding less
than the Draconic Energy Core one step up.

| Tier | Stores | In / out per tick |
|---|---|---|
| Drake | 4M OP | 64k OP/t |
| Wyvern | 64M OP | 512k OP/t |
| Draconic | 1G OP | 4M OP/t |
| Chaotic | 16G OP | 32M OP/t |

- Right-click for its screen: energy, flow in and out, time to full or empty, and the six faces laid out as a net. Each
  face is **Input** (takes power), **Output** (pushes power into the block there) or **Off**. "All faces" buttons and a
  redstone mode for the outputs (Ignore / with signal / without signal).
- Works with OP and FE cables, Draconic crystals and anything that reads energy. Comparator output follows how full it is.
- Breaking it keeps the energy and the face settings on the item. Fusion-upgrading (lower tier as the catalyst) keeps both.
- Recipes: Drake on a crafting table (a Draconic Energy Core block between two Draconium Cores, Draconium ingots and
  Redstone blocks around them, the Drake Compact Generator's pattern). Fusion: Wyvern upgrades the Drake core with Wyvern
  cores, Wyvern energy cores and Draconium blocks; Draconic and Chaotic upgrade the tier below with Awakened / Chaotic parts.

### Rift Magnet

Pulls dropped items and XP orbs from a box around it into an 18-slot buffer and an XP tank. Four tiers (Drake since #121).

| Tier | Reach | XP tank |
|---|---|---|
| Drake | 4 blocks | 10,000 points |
| Wyvern | 8 blocks | 50,000 points |
| Draconic | 16 blocks | 250,000 points |
| Chaotic | 32 blocks | 1,500,000 points |

- **Area box**, set like the Field Crystal's: a **Rad** (radius) and **Off** (offset) value for X, Y and Z, with -/+
  buttons (shift: 10 at a time). No edge of the box may be more than the tier's reach from the magnet; a new magnet starts
  with the full cube. **Copy** / **Paste** move a box between magnets, **Reset** goes back to the full cube. The box is
  outlined while the screen is open; **Show area** keeps the outline shown and sends the antenna's pulses out to the edge of the box. Magnets placed before the box keep their old range as an equal cube.
- **Power:** a small upkeep every tick while on, plus OP for every item and XP point. The upkeep follows the box's volume:
  the full box costs the full upkeep, a smaller box its share (at least 1 OP/t). It takes power from a cable on any face, or
  from a **Rift channel** picked on its screen (you see the channels you may draw from).
- **Filter:** off, allow list or deny list. Type an item id (`minecraft:cobblestone`), a whole mod (`@create`) or an item
  tag (`#c:ores`), or add the item in your hand (shift: its mod). Up to 32 entries.
- **XP:** stored in the tank. The shared XP panel takes or stores levels (click 1 level, shift 10, ctrl all); pumps and
  pipes can pull it as liquid XP (20 mB per point) when a mod adds a fluid in the `c:experience` tag.
- **Output:** set any side to *Out* (the **Sides** button) and the buffer goes into the chest or pipe there; hoppers and
  pipes may also pull from it. *Take the buffer* moves it into your inventory.
- Leaves alone items a player threw in the last 3 seconds, so you can drop things next to it.
- **Claims and wards:** the server key `respectClaims` (on by default) decides for every magnet: it skips other teams'
  FTB Chunks claims and active Ward Crystals. A magnet with no owner skips every claimed or warded chunk. The status box
  shows the rule.
- Redstone mode, comparator output (buffer fill), and a "buffer full" warning in the status box and in Jade.
- Only the owner's team (or an operator) can change it. Breaking it keeps settings, XP and energy on the item; the buffer
  drops. The fusion upgrade keeps everything.
- Recipes: Drake on a crafting table (Draconic's Magnet between two Draconium Cores, Draconium ingots and Hoppers around
  them, the Drake gadgets' pattern). Fusion: Wyvern upgrades the Drake magnet with Wyvern cores, a Wyvern energy core, an
  Eye of Ender and Hoppers; Draconic and Chaotic upgrade the tier below.
- Upkeep while on: 256 OP/t (config `upkeepPerTick`) times the tier (Drake 1/2, Wyvern 1, Draconic 2, Chaotic 3) and
  the reach / 8 (at least 1), for the full box.

### Ward Crystal: Oxygen and Food

Two toggles on the Ward Crystal's **Players** page (moved from the Field Crystal in #110). Both help players standing in
the crystal's warded chunks while the ward runs, and are paid from its buffer, never from the ward's own next second.

- **Oxygen:** keeps every player's air full (under water, or in a dimension that uses the air bar). 2,000 OP per tick for
  each player who is short of air.
- **Food:** feeds hungry players once a second from food stored in the crystal. Fill it by right-clicking the crystal with
  food or by piping / hoppering food into it (food that leaves a bowl or bottle is refused). 20,000 OP per food point.
  The store holds 640 points per tier (Drake 640 .. Chaotic 2,560). Breaking the crystal drops the stored food.

An older Field Crystal with food stored hands it to the Ward Crystal that wards its chunk when the world loads (or drops
it on the block as food), and its Oxygen / Food switches turn on in that ward when the same player owns both.

### ComputerCraft

With CC: Tweaked installed:

- `rift_magnet`: `getState`, `isEnabled`/`setEnabled`, `getBox`, `setBox(rx, ry, rz [, ox, oy, oz])`,
  `getRange`/`setRange` (a cube around the magnet)/`getMaxRange`, `getEnergy`,
  `getEnergyCapacity`, `getXp`, `getXpCapacity`, `getBuffer`, `getStats`, `getFilterMode`/`setFilterMode`, `getFilter`,
  `addFilter`/`removeFilter`, and Rift channels as the magnet's owner sees them: `getChannel`, `listChannels`,
  `getChannelInfo(id)`, `setChannel(id or nil)`.
- `compact_energy_core`: `getEnergy`, `getEnergyCapacity`, `getInputRate`, `getOutputRate`, `getMaxRate`, `getTier`,
  `getSides`, `setSide(face, "input"|"output"|"off")`. `getTier` returns "drake", "wyvern", "draconic" or "chaotic".

### Config

All numbers above live in `config/draconicascension-gadgets.toml` (capacities and rates, magnet ranges, tanks, upkeep and
per-item / per-XP costs, throw delay, pull interval, whether magnets respect claims and wards, the Ward Crystal's Oxygen and Food costs and food store,
and switches to turn Oxygen or Food off).
