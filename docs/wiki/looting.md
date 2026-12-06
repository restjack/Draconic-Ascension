# Looting Modules (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switches `looting` and `scythe`
(the recipes need both); `looting` is on by default since 1.9.1. The full in-game page is the Looting part of
`assets/draconicevolution/guides/draconicevolution/guide/equipment/scythe.md`.

## What they do

A module for the **Draconic Scythe** that gives it Looting. One per scythe, one grid cell. Scythes only: Draconic's own
swords and tools don't take it.

| Module | Looting | Fits |
|---|---|---|
| Drake | I | every scythe |
| Wyvern | II | Wyvern, Draconic and Chaotic scythes |
| Draconic | III | Draconic and Chaotic scythes |
| Chaotic | IV | the Chaotic Scythe |

- **No stacking:** a Looting enchantment on the same scythe doesn't add to the module. The higher level counts (Looting
  III and a Chaotic module give IV).
- Works on every kill made with the scythe in the **main hand**, the sweep's kills included.
- **Mob drops only**, like the enchantment. Block drops use Fortune.
- In a **Mob Grinder's** weapon slot the module counts as the weapon's own Looting: the grinder uses the higher of its
  tier's Looting and the module's.
- The module isn't an enchantment: it doesn't show in the enchantment list and goes away when the module is taken out.
  The scythe's tooltip shows "Looting N (module)".

## Recipes (shaped)

| Module | Recipe |
|---|---|
| Drake | 4 Iron Ingots, 2 Emeralds, 2 Rabbit's Feet, a Module Core |
| Wyvern | 2 Drake Looting Modules, a Draconium Core, 4 Draconium Ingots, 2 Emerald Blocks |
| Draconic | 2 Wyvern Looting Modules, a Wyvern Core, 4 Awakened Draconium Nuggets, 2 Dragon's Breath |
| Chaotic | 2 Draconic Looting Modules, an Awakened Core, 6 Medium Chaos Fragments |

## Server owners

The recipes are on by default since 1.9.1 (they also need `scythe`, on by default). To turn them off, set
`looting = false` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`. The Looting levels are fixed (not in a config file).

## Card snippet

For the `const B = [...]` list in `site/index.html` (not edited here: issue #5's branch replaces those pages). No
picture yet; `st: "changing"` until it is tested in game. `cat: "Equipment"` is new (the scythe has no card yet either):
use whatever category issue #5's pages give equipment.

```js
  { cat: "Equipment", st: "changing", name: "Looting Modules", chips: ["Looting I / II / III / IV", "scythes only", "switch: looting"], what: "A module that gives a Draconic Scythe Looting: Drake I, Wyvern II, Draconic III, Chaotic IV. One per scythe, one grid cell; it fits its own tier's scythe and above. A Looting enchantment on the same scythe doesn't add to it: the higher level counts. Mob drops only, like the enchantment; in a Mob Grinder it counts as the weapon's own Looting.", use: "Put it in the scythe's module grid and kill with the scythe in your main hand (sweep kills count).", change: "Recipes are on by default since 1.9.1: set looting = false in [features] of config/draconicascension-common.toml, then /reload, to turn them off.", tiers: T(["Module", "Looting", "Fits"], ["Drake", "I", "every scythe"], ["Wyvern", "II", "Wyvern and up"], ["Draconic", "III", "Draconic and Chaotic"], ["Chaotic", "IV", "Chaotic"]) },
```
