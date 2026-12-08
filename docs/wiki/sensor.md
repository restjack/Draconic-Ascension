# Sensors (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `sensor`, **on** by default
since 1.9.1. The full in-game page is
`assets/draconicevolution/guides/draconicevolution/guide/machines/draconic_sensor.md` (title "Sensors"). Numbers are the
defaults in `[sensor]` in `config/draconicascension-server.toml`.

## What it does

One block family, the **Sensor**, in four tiers (Drake, Wyvern, Draconic and Chaotic Sensor), that turns one thing it
watches in the world into redstone on every side, with no power. It takes the place of Draconic Evolution's Rain Sensor
and Entity Detectors (theirs stay as they are). Pick the watch from the list at the top of its screen (ones a higher
tier opens are greyed, "opens at Chaotic"); **Invert** gives 15 minus the strength.

| Tier | Watches | Box radius | Fastest entity scan |
|---|---|---|---|
| Drake | rain, thunder, a time window | - | - (weather and time: 1 s) |
| Wyvern | + mobs and players in a box | 1 to 8 | 1 s |
| Draconic | + items on the ground, filter list, Seen list, comparator, Jade | 1 to 32 | 0.5 s |
| Chaotic | + a whole Ward | 1 to 64 | 0.25 s (0.5 s past radius 32) |

The rule: a Sensor watches the world, a Monitor watches energy. For energy to redstone use the Core Monitor's redstone
output (the Rift Meter joins it as one Monitor block later, #107).

- **Rain / Thunder:** the dimension's weather, so it works under a roof.
- **Time of day:** 15 from the From hour up to the To hour, also past midnight; the same hour twice is all day.
- **Counts** (box or ward): **On at** gives 1, **Full at** gives 15, climbing in between (counts 1 to 64). Categories:
  players, hostile mobs, other mobs, items on the ground (by stack size, Draconic+). Spectators and armour stands never
  count.
- **Numbers** (hours, range, scan time, On at, Full at): Click 1, Shift-click 10, Ctrl-click 100, Ctrl+Shift-click
  1000 (the scan time in steps of 5 ticks), or click the number and type it ("2.5 s" or "50 ticks").
- **Filters** (Draconic+): up to 16 entries. The **+ held item** button adds the held item as a dropped item (a spawn
  egg offers its mob); typing is the fallback: `Steve` = player, `minecraft:zombie` = mob (else item), `p:` / `e:` /
  `i:` force the kind. An entry narrows only its own kind.
- **Comparator** (Draconic+): the value before Invert (count up to 15, 15 / 0 for on / off).

## Rules

- The placer owns it. The owner, their team or an op can change it; anyone can open it and read the value. Only the
  owner's team sees the filter entries, the Seen names and, in Jade, the last name.
- It never loads chunks: unloaded chunks of a ward are skipped.
- Breaking it keeps its settings on the item; the Fusion upgrade keeps them too.
- CC: Tweaked: read-only peripheral `draconic_sensor` (`getSignal`, `getValue`, `getWatch`, `getStatus`, `getTier`,
  `getSeen`).
- Removed in #118: the Chaotic Sensor's Rift channel send and the Energy level watch. Old sensors load on Rain with
  their other settings kept, and no longer send.

## Recipes

On by default since 1.9.1. To turn them off, set `sensor = false` in `[features]` of
`config/draconicascension-common.toml`, then `/reload`.

- **Drake:** crafting table, `DKD / RSR / DCD`: Draconic's Rain Sensor, a Clock, 2 redstone, 4 Draconium Ingots, a
  Draconium Core.
- **Wyvern:** fusion on a Drake Sensor: Entity Detector, Wyvern Core, 2 Eyes of Ender. Wyvern injectors, 8M OP.
- **Draconic:** fusion on a Wyvern Sensor: Advanced Entity Detector, Awakened Core, 2 Observers. Draconic injectors,
  64M OP.
- **Chaotic:** fusion on a Draconic Sensor: Chaotic Core, Calibrated Sculk Sensor, 2 Medium Chaos Fragments. Chaotic
  injectors, 256M OP.

## Config

`[sensor]` in `config/draconicascension-server.toml` (server config, sent to players; changes apply when the file is saved):

| Key | Default | What |
|---|---|---|
| `sensor.wyvern.maxRange` / `draconic` / `chaotic` | 8 / 32 / 64 | Largest box radius |
| `sensor.<tier>.minScanTicks` | 20 / 20 / 10 / 5 | Shortest time between entity scans (Drake to Chaotic) |
| `sensor.wardMinScanTicks` | 20 | Ward scans |
| `sensor.wardMaxChunks` | 64 | Loaded ward chunks scanned at most |
| `features.sensor` | `true` | Recipes on (`config/draconicascension-common.toml`) |

## Site card

`site/` on `main` is older than gh-pages (issue #5 resyncs it). Once issue #5 is merged, replace the "wip" Draconic
Sensor card in `site/index.html` and `site/block.html` (both, they must stay identical) with this one.

```js
  { cat: "Machines", st: "changing", name: "Sensors", chips: ["Drake / Wyvern / Draconic / Chaotic", "switch: sensor", "on by default"], what: "Turns one thing it watches in the world into redstone on every side, with no power: rain, thunder or a time window (Drake); mobs and players in a box, strength by count (Wyvern, 8 blocks); items on the ground, a filter list, a Seen list and a comparator (Draconic, 32 blocks); a whole Ward, scans every 0.25 s (Chaotic, 64 blocks).", use: "Server owners can switch it off: set sensor = false in [features] of config/draconicascension-common.toml and run /reload.", recipe: "Drake: crafted around Draconic's Rain Sensor. Wyvern, Draconic, Chaotic: fusion on the tier below with an Entity Detector (8M OP), an Advanced Entity Detector (64M OP), a Chaotic Core and a Calibrated Sculk Sensor (256M OP); settings are kept.", tips: ["On at gives 1, Full at gives 15; the same number makes a plain switch. Invert gives 15 minus the strength; the comparator reads the value before Invert.", "The owner's team or an op can change it; others can only look, and don't see names.", "Energy to redstone: the Core Monitor. It never loads chunks. Limits are in config/draconicascension-server.toml."], cfg: C("config/draconicascension-server.toml", ["sensor.chaotic.maxRange", "64", "Largest box radius (Wyvern 8, Draconic 32)"], ["sensor.chaotic.minScanTicks", "5", "Fastest entity scan, ticks"], ["sensor.wardMaxChunks", "64", "Ward chunks scanned"]) },
```

Check the `C(...)` helper's signature in `site/` after issue #5 (the injector kit card passes one row); trim the rows to
one if it takes only one.
