---
navigation:
  title: "Quarry Controller"
  parent: machines/index.md
  icon: draconicascension:drake_quarry_controller
  position: 26
item_ids:
  - draconicascension:quarry_casing
  - draconicascension:quarry_crystal
  - draconicascension:drake_quarry_controller
  - draconicascension:wyvern_quarry_controller
  - draconicascension:draconic_quarry_controller
  - draconicascension:chaotic_quarry_controller
  - draconicascension:creative_quarry_controller
  - draconicascension:quarry_module_speed
  - draconicascension:quarry_module_efficiency
  - draconicascension:quarry_module_ore_scanner
  - draconicascension:quarry_module_extra_head
  - draconicascension:quarry_module_auto_smelt
  - draconicascension:quarry_module_safe_edges
  - draconicascension:quarry_module_clean_cut
  - draconicascension:quarry_module_mob_guard
  - draconicascension:quarry_module_lava_power
  - draconicascension:quarry_module_rift_output
  - draconicascension:quarry_module_overclock
---

# Quarry Controller

The **Quarry Controller** is the heart of a **Crystal Quarry**. A Crystal Quarry mines a lane of chunks, one chunk at a time, from the top down to a Y you pick, and puts what it mines into storage next to it.

**Not craftable yet on most servers.** This feature is still being tested, so its recipes are switched off by default. Server owners: `/da feature crystalQuarry on` (ops), or set `crystalQuarry = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`.

## Building it

Place a **Quarry Controller**, eight **Quarry Casings** round it (a 3 x 3 square) and the **Quarry Crystal** on top of the controller. It forms with a flash. Breaking any part stops it; the job is kept, also on a broken controller.

Power and storage go on any casing. It never drops items: when the storage is full it holds them and waits.

| Tier | Blocks a second | Lane width | Energy a block |
|---|---|---|---|
| Drake | 2 | 1 chunk | 5,000 OP |
| Wyvern | 4 | 1 chunk | 4,000 OP |
| Draconic | 16 | 2 chunks | 3,200 OP |
| Chaotic | 64 | 3 chunks | 2,500 OP |
| Creative | server setting | 3 chunks | free |

Each chunk away from the controller adds 2% to a block's cost (1% for Chaotic). A job may cover at most 144 chunks (server setting).

## Lane

Pick a direction, how many chunks along it, Turn (come back one lane width over) and the depth, then press **Start**. Stop keeps the job; Clear drops it so you can set a new lane. It waits (never skips) at the world border, spawn protection, claimed chunks and chunks under someone else's Ward Crystal.

## Quarry modules

The quarry's own modules go in by using them on the controller: Speed and Efficiency (these stack), Ore Scanner, Extra Head, Auto-Smelt, Safe Edges, Clean Cut, Mob Guard, Lava to Power, Rift Output and Overclock. Each tooltip names the lowest tier it fits and its power cost. The Modules page shows them.
