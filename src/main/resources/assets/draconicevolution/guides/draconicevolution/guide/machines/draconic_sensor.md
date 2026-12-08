---
navigation:
  title: "Sensor"
  parent: machines/index.md
  icon: draconicascension:draconic_sensor
  position: 20
item_ids:
  - draconicascension:drake_sensor
  - draconicascension:wyvern_sensor
  - draconicascension:draconic_sensor
  - draconicascension:chaotic_sensor
---

# Sensor

A **Sensor** turns one thing it watches in the world into redstone on every side. It takes the place of Draconic's Rain Sensor and Entity Detectors and uses no power. It comes in four tiers: the Drake, Wyvern, Draconic and Chaotic Sensor. Pick what it watches from the list at the top of its screen (watches a higher tier opens are greyed, with the tier that opens them); **Invert** flips the output (15 minus the strength).

| Tier | Watches | Box radius | Fastest scan |
|---|---|---|---|
| Drake | rain, thunder, a time window | - | 1 s |
| Wyvern | + mobs and players in a box | up to 8 | 1 s |
| Draconic | + items on the ground, filter list, Seen list, comparator, Jade | up to 32 | 0.5 s |
| Chaotic | + a whole Ward | up to 64 | 0.25 s |

A Sensor watches the world. Energy to redstone is the Monitor's job: the [Monitor](../energy_core/core_monitor.md) gives a signal by a core's or channel's fill level.

## What each watch gives

- **Rain** and **Thunder:** 15 while it rains (or snows) or storms in this dimension. It reads the dimension's weather, so it works under a roof.
- **Time of day:** 15 from the **From** hour up to, not including, the **To** hour, also past midnight. The same hour twice means all day.
- **Nearby entities:** the count in a cube around the sensor (a radius of 8 is a 17 x 17 x 17 box). **On at** gives 1, **Full at** gives 15, and the strength climbs in between. With On at and Full at the same it is a plain on / off switch. A stack of items on the ground counts by its size.
- **Ward entities** (Chaotic): the same count over every loaded chunk of the Ward Crystal area it stands in.

The four category buttons pick what a count includes: players, hostile mobs, other mobs and (Draconic) items on the ground.

## Filters and the Seen list (Draconic and Chaotic)

Up to 16 entries. The **+ held item** button adds a dropped-item entry for the item you hold (a spawn egg also offers its mob; right-click for the next choice). Typing is the fallback: `Steve` is a player, `minecraft:zombie` a mob (or an item if no mob has that id); `p:`, `e:` or `i:` in front forces player, mob or dropped item. An entry narrows only its own kind: with "Steve" listed, other players don't count, but zombies still do. The **Seen** list shows the last 5 names a scan with a signal found.

A comparator reads the value **before Invert**: the count up to 15, or 15 / 0 for weather and time.

## Who can change it

The player who places it owns it. The owner, their team or an op can change it; anyone can open it and read the value. Only the owner's team sees the filter entries, the Seen names and, in Jade, the last name.

## Good to know

- Weather and time are read once a second. Entity scans run every 1 s by default.
- Numbers (hours, range, scan time, On at, Full at): click -/+ for steps of 1, Shift-click 10, Ctrl-click 100, or click the number and type it ("2.5 s" or "50 ticks" for the scan time).
- The sensor never loads a chunk: unloaded chunks of a ward are skipped.
- Breaking it keeps its settings on the item; each tier is fused from the one below and keeps them too.
- With CC: Tweaked it is a read-only peripheral `draconic_sensor`: `getSignal`, `getValue`, `getWatch`, `getStatus`, `getTier`, `getSeen`.
- Server owners: the box radii and scan limits are in `[sensor]` in `config/draconicascension-server.toml`; players see the server's numbers.
- Older versions: the Chaotic Sensor sent its signal on a Rift channel and could watch an energy level. Both are gone; such a sensor loads on Rain with its other settings kept, and no longer sends.

## Recipes

The Drake Sensor is crafted around Draconic's Rain Sensor. Each tier above is fused from the one below: an Entity Detector for Wyvern, an Advanced Entity Detector for Draconic, a Chaotic Core and a Calibrated Sculk Sensor for Chaotic.

<Recipe id="draconicascension:sensor/drake_sensor" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:sensor/wyvern_sensor" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:sensor/draconic_sensor" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:sensor/chaotic_sensor" fallbackText="This recipe is switched off on this server." />
