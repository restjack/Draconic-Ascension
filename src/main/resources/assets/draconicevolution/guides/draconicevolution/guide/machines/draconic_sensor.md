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

**Not craftable yet on most servers.** This feature is still being tested, so its recipe is switched off by default. Server owners: set `sensor = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`. The Chaotic Sensor also needs `rift = true` (on by default).

A **Draconic Sensor** turns one thing it watches into redstone on every side. It takes the place of Draconic's Rain Sensor and Entity Detectors and uses no power. Pick what it watches with the button at the top of its screen; **Invert** flips the output (15 minus the strength).

| Tier | Watches | Box radius | Fastest scan |
|---|---|---|---|
| Drake | rain, thunder, a time window | - | 1 s |
| Wyvern | + mobs and players in a box | up to 8 | 1 s |
| Draconic | + items on the ground, filter list, Seen list, comparator, Jade | up to 32 | 0.5 s |
| Chaotic | + a whole Ward, an energy level, sends on a Rift channel | up to 64 | 0.25 s |

## What each watch gives

- **Rain** and **Thunder:** 15 while it rains (or snows) or storms in this dimension. It reads the dimension's weather, so it works under a roof.
- **Time of day:** 15 from the **From** hour up to, not including, the **To** hour, also past midnight. The same hour twice means all day.
- **Nearby entities:** the count in a cube around the sensor (a radius of 8 is a 17 x 17 x 17 box). **On at** gives 1, **Full at** gives 15, and the strength climbs in between. With On at and Full at the same it is a plain on / off switch. A stack of items on the ground counts by its size.
- **Ward entities** (Chaotic): the same count over every loaded chunk of the Ward Crystal area it stands in.
- **Energy level** (Chaotic): how full something is, 0 to 100%. **Linked core:** shift-click a Draconic energy core with the **Crystal Binder**, then click the sensor. **Reactor next to it:** the energy saturation of a reactor core, stabilizer or injector touching the sensor. **Rift channel store:** the Compact Cores on Channel storage of the channel picked below.

The four category buttons pick what a count includes: players, hostile mobs, other mobs and (Draconic) items on the ground.

## Filters and the Seen list (Draconic and Chaotic)

Up to 16 entries. `Steve` is a player, `minecraft:zombie` a mob (or an item if no mob has that id); `p:`, `e:` or `i:` in front forces player, mob or item, and the hand button adds the item you hold. An entry narrows only its own kind: with "Steve" listed, other players don't count, but zombies still do. The **Seen** list shows the last 5 names a scan with a signal found. A comparator reads the plain value (the count up to 15, or the energy level), not inverted.

## Rift channel (Chaotic)

A Chaotic Sensor can **send its output on a Rift channel** you may send on. Every Rift Crystal set to wireless **Receive** on that channel gives the strongest signal of all the channel's senders, one tick later, in any dimension. The sensor is listed on the channel's network page as "Sensor". If its chunk unloads, its signal leaves the channel (the receivers follow the other senders, or go to 0) until the chunk loads again.

## Who can change it

The player who places it owns it. The owner, their team or an op can change it; anyone can open it and read the value. Only the owner's team sees the filter entries, the Seen names, the linked core's position and, in Jade, the last name and the channel.

## Good to know

- Weather and time are read once a second. Entity scans run every 1 s by default; Shift-click the -/+ buttons for bigger steps.
- The sensor never loads a chunk: unloaded chunks of a ward and a core in an unloaded chunk are skipped ("Core not loaded").
- Breaking it keeps its settings on the item; each tier is fused from the one below and keeps them too.
- With CC: Tweaked it is a read-only peripheral `draconic_sensor`: `getSignal`, `getValue`, `getWatch`, `getStatus`, `getTier`, `getSeen`.
- Server owners: the box radii and scan limits are in `config/draconicascension-sensor.toml`; players see the server's numbers.

## Recipes

The Drake Sensor is crafted around Draconic's Rain Sensor. Each tier above is fused from the one below: an Entity Detector for Wyvern, an Advanced Entity Detector for Draconic, a Chaotic Core and a Drake Rift Crystal for Chaotic.

<Recipe id="draconicascension:sensor/drake_sensor" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:sensor/wyvern_sensor" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:sensor/draconic_sensor" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:sensor/chaotic_sensor" fallbackText="This recipe is switched off on this server." />
