---
navigation:
  title: "Energy Core: what DA adds"
  parent: draconic_ascension/index.md
  icon: draconicascension:wyvern_compact_energy_core
  position: 2
---

# Energy Core: what DA adds

What Draconic Ascension adds to Draconic's **Energy Core** section, and what it changes there. "Switch" is the key in the `[features]` section of `config/draconicascension-common.toml`.

## Added

| Block or item | Tiers | What it does | Switch |
|---|---|---|---|
| [Compact Energy Core](../energy_core/compact_energy_core.md) | Wyvern, Draconic, Chaotic | A one-block energy store, no stabilizers; can be a Rift channel's store | `gadgets` (on) |
| [Core Monitor](../energy_core/core_monitor.md) | - | A wall screen, 1x1 to 4x4, with a core's numbers from anywhere | `machines` (on) |

A Chaotic [Draconic Sensor](../machines/draconic_sensor.md) gives redstone by a linked core's energy level.

## Changes to Draconic

None. Draconic's Energy Core, pylons and stabilizers work as before. The monitor and the sensor only read them.

## Off by default

The Draconic Sensor (switch `sensor`). Everything else on this page is on.
