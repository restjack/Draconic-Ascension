---
navigation:
  title: "Compact Generator"
  parent: energy_network/index.md
  icon: draconicascension:draconic_compact_generator
  position: 21
item_ids:
  - draconicascension:drake_compact_generator
  - draconicascension:wyvern_compact_generator
  - draconicascension:draconic_compact_generator
  - draconicascension:chaotic_compact_generator
  - draconicascension:creative_compact_generator
---

# Compact Generator

A fuel generator in four tiers, well above Draconic's own Generator. It burns fuel into OP and pushes it into the blocks on its Out sides (all six to start).

| Tier | Output (Normal) | Fuel | OP per burn tick |
|---|---|---|---|
| Drake | 512 OP/t | items | 50 |
| Wyvern | 2,048 OP/t | items | 60 |
| Draconic | 8,192 OP/t | items and fluids | 70 |
| Chaotic | 32,768 OP/t | items and fluids | 80 |

A burn tick is the furnace's unit: coal is 1,600, so a Drake makes 80,000 OP from one coal. Lava is 20 per mB, so a bucket in a Draconic makes 1,400,000 OP.

## Fuel

- **Every tier** burns anything a furnace burns, from 4 fuel slots. Hoppers and pipes fill them from any side.
- **Draconic and Chaotic** also burn fluid fuel from a tank (16,000 / 32,000 mB), and burn the tank first. Fill it with pipes, by putting a fuel bucket in a fuel slot (it is poured in; the empty stays in the slot for a hopper or pipe to take), or by right-clicking it with a bucket. Lava works out of the box; a pack can give other fluids a value.

## Modes

| Mode | Output | Fuel value |
|---|---|---|
| Eco Plus | 0.25x | 2x |
| Eco | 0.5x | 1.5x |
| Normal | 1x | 1x |
| Performance | 1.5x | 0.75x |
| Performance Plus | 2x | 0.5x |

More output burns fuel faster for less OP each. A Chaotic in Performance Plus makes 65,536 OP/t but drinks about 98 buckets of lava a minute.

It runs at full rate until its buffer is 75% full, then slows down, and burns nothing once it is full. The **Control** tab in the side column of its screen sets **Always on**, **With signal**, **Without signal** or **Always off**. A comparator reads how full the buffer is. To charge a capacitor or gear, use a Rift Charger or Draconic's Energy Transfuser.

## Sides

The **Sides** button opens the sides picker: each side is **Out** (it pushes power into the block there) or **Off**. All six are Out to start. Fuel and fluid still go in on every side.

## Owner

The player who places it owns it. Only the owner, their team or an op may change its mode or redstone setting; anyone can still use the fuel slots. One placed by a machine, or from before 1.8.0, belongs to the first player who changes a setting.

## Upgrades

Each tier is made by fusion from the tier below, which keeps its mode, redstone setting, Out sides, stored OP and tank. Every tier keeps the 4 fuel slots; Draconic adds the tank. Fuel left in the slots drops when you break the generator.

## Creative Compact Generator

Creative tab only; no recipe makes it. Endless output with no fuel: its buffer stays full and its Out sides get the Chaotic push limit.

<Recipe id="draconicascension:generator/drake_compact_generator" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:generator/wyvern_compact_generator" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:generator/draconic_compact_generator" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:generator/chaotic_compact_generator" fallbackText="This recipe is switched off on this server." />

Server owners: every number is in `[compactGenerator]` in `config/draconicascension-server.toml` (a server config: players see the server's numbers). Pack makers: fluid fuel values (burn ticks per mB) go in the data map `draconicascension:fluid_fuels`; without one, a fluid is worth its bucket's burn time / 1000.
