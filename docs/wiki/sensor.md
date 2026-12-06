# Draconic Sensor (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `sensor`, **off** by default
until Eli's in-game test; the Chaotic Sensor also needs `rift` (on by default). The full in-game page is
`assets/draconicevolution/guides/draconicevolution/guide/machines/draconic_sensor.md`. Numbers are the defaults in
`config/draconicascension-sensor.toml`.

## What it does

One block, four tiers, that turns one thing it watches into redstone on every side, with no power. It takes the place of
Draconic Evolution's Rain Sensor and Entity Detectors (theirs stay as they are). Pick the watch with the button at the
top of its screen; **Invert** gives 15 minus the strength.

| Tier | Watches | Box radius | Fastest entity scan |
|---|---|---|---|
| Drake | rain, thunder, a time window | - | - (weather and time: 1 s) |
| Wyvern | + mobs and players in a box | 1 to 8 | 1 s |
| Draconic | + items on the ground, filter list, Seen list, comparator, Jade | 1 to 32 | 0.5 s |
| Chaotic | + a whole Ward, an energy level, sends on a Rift channel | 1 to 64 | 0.25 s (0.5 s past radius 32) |

- **Rain / Thunder:** the dimension's weather, so it works under a roof.
- **Time of day:** 15 from the From hour up to the To hour, also past midnight; the same hour twice is all day.
- **Counts** (box or ward): **On at** gives 1, **Full at** gives 15, climbing in between (counts 1 to 64). Categories:
  players, hostile mobs, other mobs, items on the ground (by stack size, Draconic+). Spectators and armour stands never
  count.
- **Energy level** (Chaotic): 0 to 100% of a core linked with the Crystal Binder, a reactor touching it (saturation),
  or the Rift channel's store.
- **Filters** (Draconic+): up to 16 entries. `Steve` = player, `minecraft:zombie` = mob (else item), `p:` / `e:` / `i:`
  force the kind; the hand button adds the held item. An entry narrows only its own kind.
- **Comparator** (Draconic+): the plain value (count up to 15, energy % x 15 / 100, 15 / 0 for on / off), never inverted.
- **Rift channel** (Chaotic): sends its output on a channel you may send on. Rift Crystals in wireless **Receive** mode on
  that channel give the strongest sender's signal one tick later, in any dimension. A sensor whose chunk unloads stops
  sending until it loads again.

## Rules

- The placer owns it. The owner, their team or an op can change it; anyone can open it and read the value. Only the
  owner's team sees the filter entries, the Seen names, the linked core's position and, in Jade, the last name and the
  channel.
- It never loads chunks: unloaded chunks of a ward, and a core in an unloaded chunk, are skipped.
- Breaking it keeps its settings on the item; the Fusion upgrade keeps them too.
- CC: Tweaked: read-only peripheral `draconic_sensor` (`getSignal`, `getValue`, `getWatch`, `getStatus`, `getTier`,
  `getSeen`).

## Recipes

Need `sensor = true` in `[features]` of `config/draconicascension-common.toml`, then `/reload`.

- **Drake:** crafting table, `DKD / RSR / DCD`: Draconic's Rain Sensor, a Clock, 2 redstone, 4 Draconium Ingots, a
  Draconium Core.
- **Wyvern:** fusion on a Drake Sensor: Entity Detector, Wyvern Core, 2 Eyes of Ender. Wyvern injectors, 8M OP.
- **Draconic:** fusion on a Wyvern Sensor: Advanced Entity Detector, Awakened Core, 2 Observers. Draconic injectors,
  64M OP.
- **Chaotic:** fusion on a Draconic Sensor: Chaotic Core, Drake Rift Crystal, 2 Medium Chaos Fragments. Chaotic
  injectors, 256M OP. Also needs `rift`.

## Config

`config/draconicascension-sensor.toml` (server config, sent to players; changes apply when the file is saved):

| Key | Default | What |
|---|---|---|
| `sensor.wyvern.maxRange` / `draconic` / `chaotic` | 8 / 32 / 64 | Largest box radius |
| `sensor.<tier>.minScanTicks` | 20 / 20 / 10 / 5 | Shortest time between entity scans (Drake to Chaotic) |
| `sensor.wardMinScanTicks` | 20 | Ward scans |
| `sensor.wardMaxChunks` | 64 | Loaded ward chunks scanned at most |
| `sensor.energyMinScanTicks` | 10 | Energy reads |
| `features.sensor` | `false` | Recipes on (`config/draconicascension-common.toml`) |

## Site card

`site/` on `main` is older than gh-pages (issue #5 resyncs it). Once issue #5 is merged, replace the "wip" Draconic
Sensor card in `site/index.html` and `site/block.html` (both, they must stay identical) with this one. Keep it in the
"Not craftable yet" page's `cards` list while the switch is off.

```js
  { cat: "Machines", st: "wip", name: "Draconic Sensor", chips: ["Drake / Wyvern / Draconic / Chaotic", "switch: sensor", "off by default"], what: "Not craftable yet on most servers. Turns one thing it watches into redstone on every side, with no power: rain, thunder or a time window (Drake); mobs and players in a box, strength by count (Wyvern, 8 blocks); items on the ground, a filter list, a Seen list and a comparator (Draconic, 32 blocks); a whole Ward or the energy level of a core, a reactor or a Rift store, and it sends its signal over a Rift channel (Chaotic, 64 blocks).", use: "Server owners can try it: set sensor = true in [features] of config/draconicascension-common.toml and run /reload (the Chaotic one also needs rift).", recipe: "Drake: crafted around Draconic's Rain Sensor. Wyvern, Draconic, Chaotic: fusion on the tier below with an Entity Detector (8M OP), an Advanced Entity Detector (64M OP), a Chaotic Core and a Drake Rift Crystal (256M OP); settings are kept.", tips: ["On at gives 1, Full at gives 15; the same number makes a plain switch. Invert gives 15 minus the strength.", "Rift Crystals set to wireless Receive on the sensor's channel give its signal a tick later, in any dimension.", "The owner's team or an op can change it; others can only look, and don't see names or positions.", "It never loads chunks. Limits are in config/draconicascension-sensor.toml."], cfg: C("config/draconicascension-sensor.toml", ["sensor.chaotic.maxRange", "64", "Largest box radius (Wyvern 8, Draconic 32)"], ["sensor.chaotic.minScanTicks", "5", "Fastest entity scan, ticks"], ["sensor.wardMaxChunks", "64", "Ward chunks scanned"]) },
```

Check the `C(...)` helper's signature in `site/` after issue #5 (the injector kit card passes one row); trim the rows to
one if it takes only one.
