---
navigation:
  title: "Draconic Sensor"
  parent: machines/index.md
  icon: draconicascension:draconic_sensor
  position: 20
item_ids:
  - draconicascension:drake_sensor
  - draconicascension:wyvern_sensor
  - draconicascension:draconic_sensor
  - draconicascension:chaotic_sensor
---

# Draconic Sensor

**Not craftable yet on most servers.** This feature is still being tested, so its recipe is switched off by default. Server owners: set `sensor = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`.

A **Draconic Sensor** turns one thing it watches into redstone on every side. It takes the place of Draconic's Rain Sensor and Entity Detectors and uses no power. Pick what it watches with the button at the top of its screen; **Invert** flips the output.

- **Drake:** rain, thunder, or a time window (From hour to To hour). It reads the weather of the whole dimension, so it works under a roof.
- **Wyvern:** + mobs and players in a box up to 8 blocks out. The strength follows the count: "On at" gives 1, "Full at" gives 15.
- **Draconic:** + boxes up to 32 blocks, items on the ground, a filter list (player names, mobs such as `minecraft:zombie`, items), the **Seen** list of who set it off, a comparator (the plain count) and Jade lines.
- **Chaotic:** + boxes up to 64 blocks, every loaded chunk of the **Ward** it stands in, and energy levels: an energy core linked with the **Crystal Binder**, a reactor next to it, or a Rift channel's store.

A Chaotic Sensor can also **send its output on a Rift channel**. Every Rift Crystal set to wireless **Receive** on that channel gives the same strength one tick later, in any dimension.

Weather and time are read once a second. Entity scans run every 1 s by default; the shortest is 1 s (Wyvern), 0.5 s (Draconic) or 0.25 s (Chaotic). Each tier is made from the one below by Fusion, and keeps its settings. The Drake Sensor is crafted around a Rain Sensor.
