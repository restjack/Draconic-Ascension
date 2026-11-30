> **Approved by Eli 2026-11-30**: every recommendation taken.

# Job 09 step 1 plan: Draconic Sensor

Written by the job 09 subagent on branch `feat/draconic-sensor` (from `drake-rename-kit-soulbound` at e40e014). Where the
brief's "Decided" section says more, the brief wins. Every question in section 4 has a recommended answer, and the build
takes it.

## 0. Headline choices

1. **Package `dev.restjack.draconicascension.sensor`.** Four blocks `drake_sensor`, `wyvern_sensor`, `draconic_sensor`,
   `chaotic_sensor` (English names "Drake Sensor" ... "Chaotic Sensor"; the family is "Draconic Sensor" in the guide),
   one block entity type `draconic_sensor`, config file `config/draconicascension-sensor.toml` (COMMON).
2. **One "watch" per sensor.** The sensor watches one thing at a time, picked with a cycle button. The tier decides which
   watches you can pick:

   | Watch | From tier | Value | Default signal |
   |---|---|---|---|
   | Rain (rain or snow in this dimension) | Drake | on / off | 15 while it rains |
   | Thunder | Drake | on / off | 15 during a storm |
   | Time of day (a window, From hour .. To hour) | Drake | on / off | 15 from 6:00 to 18:00 |
   | Entities in a box around it | Wyvern | count | strength = count (1..15) |
   | Entities in the whole ward it stands in | Chaotic | count | strength = count |
   | Energy level (linked core, touching reactor, Rift channel store) | Chaotic | percent | 1% → 1 .. 100% → 15 |

   Every watch has an **Invert** toggle (15 - signal).
3. **Screen** reuses `GadgetView` / `GadgetScreen` / `GadgetNet` (the Compact Core and Rift Magnet pattern): one JSON
   state down, one JSON action up, ScreenKit theme and info buttons, a status box. No menu, no slots.
4. **Rift channel signal (Chaotic):** the sensor joins a channel as a new member kind `sensor` and becomes a **wireless
   sender**, exactly like a Rift Crystal in "Send" mode. The receivers are the existing Rift Crystals in wireless
   "Receive" mode (any tier). No new receiver block.
5. **No power.** The tick cost is held down by scan intervals instead (section 2.4).

## 1. Files

### New: server (`sensor/`)

- **`Sensors.java`**: registration (called from `DraconicAscension` after `SolarCrystals`).
  - 4 blocks + 4 `SensorItem`s (block item with `IFusionDataTransfer`, so the fusion tier-up keeps the settings), the
    tile type, data component `draconicascension:sensor_data` (CustomData, persistent + synced), the config.
  - Creative tab FUNCTIONAL_BLOCKS (DATab takes every DA item already).
  - `RegisterCapabilitiesEvent`: CC peripheral when computercraft is loaded (through `DAComputers`).
- **`SensorBlock.java`**: `EntityBlockBCore`, `canProvidePower = true`, block state `active` (eye lit), shape = slab
  16x3x16 + eye 6x4x6. Comparator only from Draconic (`hasAnalogOutputSignal` per tier). Item tooltip: what it does,
  the tier's watches and range, the saved watch when the item carries settings, "Upgraded by fusion".
- **`SensorTile.java`**: `TileBCore` + `IInteractTile`, `ITilePlaceListener`, `IRedstoneEmitter`, `GadgetNet.Screen`,
  `RiftSignalSender`, DE fork's `ICoreBinderTarget` (link an energy core with the Crystal Binder).
  - Scan loop (section 2.4), output + `active` state + neighbour update only when the signal changes.
  - Owner = placer; owner, owner's team or an op may edit (`RiftTeams.mayEdit`), anyone may look.
  - Settings saved in the block, copied to the item on break (loot `copy_components`), carried by fusion.
  - Rift: joins / leaves the channel like `CompactCoreTile` (`RiftMembers.join/leave`, `RiftEngine.index/unindex`).
- **`SensorLogic.java`**: pure logic, unit tested: tiers and watches, ranges, interval limits, signal mapping, time
  window, filter entry parsing and matching, the "Seen" list, comparator.
- **`SensorConfig.java`**: config (section 2.6).
- **`SensorJade.java`**: `@WailaPlugin`, Draconic and Chaotic only (as the spec says).
- **`PeripheralSensor.java`**: CC: Tweaked peripheral `draconic_sensor`, read only: `getSignal`, `getValue`,
  `getWatch`, `getTier`, `getSeen`.

### New: Rift

- **`rift/RiftSignalSender.java`**: `interface RiftSignalSender extends RiftNode { int riftSignal(); }`.

### New: client

- **`gadget/client/SensorView.java`**: the screen (section 2.2). In `gadget.client` because `GadgetView` is
  package-private there.

### New: resources

- `blockstates/<tier>_sensor.json` (variants `active=false/true`), `models/block/<tier>_sensor.json` + `_on.json`,
  `items/<tier>_sensor.json`.
- Textures drawn by a script (no DE pixels): `block/sensor_side_<tier>`, `block/sensor_top_<tier>`,
  `block/sensor_bottom`, `block/sensor_eye`, `block/sensor_eye_on`; GUI icons `gui/gadget/players`, `hostile`,
  `passive`, `ground_items`, `invert`.
- `data/draconicascension/recipe/sensor/<tier>_sensor.json`, `loot_table/blocks/<tier>_sensor.json`, pickaxe tag.
- Lang (`en_us.json`), guide pages `guides/.../machines/draconic_sensor.md` (GuideME, parent DE's `machines/index.md`)
  and `patchouli_books/guide/en_us/entries/machines/draconic_sensor.json` (category `draconicevolution:machines`).

### Changed

- `DraconicAscension.java`: `Sensors.register(modBus, container)`.
- `gadget/client/GadgetClient.java`: open `SensorView` for a `SensorTile`.
- `rift/RiftLogic.java`: `KIND_SENSOR = 5`, `KIND_NAMES` gets `"sensor"`.
- `rift/RiftEngine.java`: `signal()` also takes the strongest online `RiftSignalSender`.
- `ward/WardIndex.java`: `public static long[] chunks(WardCrystalTile)` (the absolute chunks a crystal registered).
- `compat/DAComputers.java`: the sensor peripheral (CRLF file, kept CRLF).
- `README.md` feature row; `docs/DESIGN-BACKLOG.md` "Decided / built" note.
- Test: `src/test/java/dev/restjack/draconicascension/sensor/SensorLogicTest.java`.

## 2. Proposals for the "Not decided yet" points

### 2.1 Recipes per tier and tier-up

Tier-up is **fusion with the lower tier as catalyst**, settings kept (like the Solar Crystal and the gadgets). Each tier
uses the DE block it replaces, as the spec asks.

| Tier | Recipe | Energy |
|---|---|---|
| Drake | shaped `DKD / RSR / DCD`: S = DE **Rain Sensor**, K = Clock, R = Redstone, D = Draconium Ingot, C = Draconium Core | - |
| Wyvern | fusion, catalyst Drake Sensor: DE **Entity Detector**, Wyvern Core, 2 Ender Eyes | 8M OP, tech Wyvern |
| Draconic | fusion, catalyst Wyvern Sensor: DE **Advanced Entity Detector**, Awakened Core, 2 Observers | 64M OP, tech Draconic |
| Chaotic | fusion, catalyst Draconic Sensor: Chaotic Core, Drake Rift Crystal, 2 Medium Chaos Fragments | 256M OP, tech Chaotic |

### 2.2 Screen layout (316 x 230, fits 320 x 240)

```
+--------------------------------------------------------------------------[theme][info]+
| Drake Sensor                                                                           |
| [ Watch: Entities      ] [inv]  Signal 12         | Filter (3/16)          (Draconic+) |
| Range      [-]  16  [+]                           | [text field      ][+][hand][clear] |
| Every      [-] 1.0s [+]                           | +------------------------------+  |
| On at      [-]   1  [+]                           | | Steve                      x |  |
| Full at    [-]  15  [+]                           | | Zombie                     x |  |
| [ply][hos][pas][itm]                              | +------------------------------+  |
| [ Rift: send on "Base"  ] (Chaotic)               | Seen (last 5)          (Draconic+) |
| +-- stats -------------------------------------+  | Steve            4 s ago           |
| | Now: 3 entities   Signal 12   Comparator 3   |  | Zombie          12 s ago           |
| | Box 33 x 33 x 33, next scan in 0.4 s         |  |                                    |
| +----------------------------------------------+  |                                    |
| [status box: last click for 2 s / summary line; second line: settings]                 |
+----------------------------------------------------------------------------------------+
```

- Left column x 6..170: watch cycle button (left-click next, right-click back), Invert toggle, up to four stepper
  rows that change with the watch (Time: From, To; Entities: Range, Every, On at, Full at; Ward: Every, On at, Full
  at; Energy: Source (cycle), Every, On at %, Full at %), the category toggles (Players, Hostile, Passive, Items on the
  ground; Items from Draconic), the Rift channel button (Chaotic), a stats box.
- Right column x 176..310: Draconic+ filter (text field, Add, Add held item, Clear, list with a remove "x" per row),
  "Seen" list (5 rows). Below Draconic it shows one grey line, "Filters and the Seen list: Draconic tier and up".
- Status box across the bottom. Every control has a tooltip, every click a status message, toggles green / grey with
  a red corner, long names trimmed with the full text in the row tooltip. Shift on a stepper = bigger step.

### 2.3 The Rift-channel signal

- **Receiver:** every Rift Crystal (Drake to Creative) whose wireless mode is "Receive" on the same channel. Nothing new
  to craft. The Rift Meter stays a meter.
- **Format:** one 0..15 strength per channel. The channel's signal is the strongest of all senders (Send crystals +
  sensors), as today (#60). A sensor sends its own output after Invert.
- **Delay:** the Rift engine works out each channel's signal every server tick, so a receiver follows **one tick** after
  the sensor's output changes (later only when the engine's work limit pushes the channel to the next tick). The real
  delay is the sensor's own scan interval.
- **Rights:** joining needs the Send right on the channel (as a Send crystal). The sensor shows in the channel's
  member list as "Sensor", can be switched off from the network page like any member, and leaves the channel when
  broken.

### 2.4 Scan rate per tier

| What | Interval |
|---|---|
| Rain, thunder, time | every 20 ticks (1 s), fixed |
| Entities in a box | setting, default 20 ticks; at least Wyvern 20, Draconic 10, Chaotic 5 (10 when the box radius is over 32); at most 200 |
| Entities in a ward | setting, at least 20 ticks; at most 64 chunks scanned (config) |
| Energy level | setting, default 20, at least 10, at most 200 |

Ranges (box radius, a cube around the block like DE's detector): Wyvern 1..8 (default 8), Draconic 1..32 (default 16),
Chaotic 1..64 (default 16). Scans are spread over ticks by a per-position offset. One `getEntitiesOfClass` per scan,
filtered in the predicate. Counts stop at 999.

### 2.5 Power

**None.** DE's detector charges 125 x range^1.5 OP per pulse, which needs a cable for a redstone part. The server cost
is held by the interval limits above, not by power.

### 2.6 Config (`draconicascension-sensor.toml`)

`maxRange` per tier (8 / 32 / 64, Drake 0), `minInterval` per tier (20 / 20 / 10 / 5), `wardMinInterval` (20),
`wardMaxChunks` (64), `energyMinInterval` (10). Changes apply when the file is saved.

## 3. Clashes and things the spec does not say (file:line)

1. **Rift member kinds** stop at the Meter: `rift/RiftLogic.java:30-31` (`KIND_*`, `KIND_NAMES` has 5 entries, read by
   index in `rift/RiftMembers.java:42`, `rift/RiftCommands.java:91`, `rift/client/RiftScreen.java:801,807`). Add
   `KIND_SENSOR = 5` / `"sensor"` and the lang keys `screen.draconicascension.rift.kind.sensor` / `what.sensor`.
2. **Wireless senders are Rift Crystals only:** `rift/RiftEngine.java:178-191` counts `RiftCrystalTile` in `WR_SEND`.
   Add `RiftSignalSender`; receivers (`rift/RiftCrystalTile.java:230-234`) need no change.
3. **"Any receiver"** in the spec: there is no other receiver than a Receive-mode Rift Crystal today (2.3). Fine for
   the spec, but worth saying in the guide.
4. **Rain:** DE's Rain Sensor (`DE blocks/tileentity/TileRainSensor.java:33`) needs sky. Ours reads the dimension's
   weather, so it works indoors (`Level.isRaining()`), and Thunder is its own watch.
5. **Time of day** reads `Level.getOverworldClockTime()`, like the Solar Crystal (`solar/SolarCrystalTile.java:236`),
   so a Celestial Manipulator time change moves it too.
6. **Jade** is listed only at Draconic in the spec; Drake and Wyvern get none (the screen and block state show the
   signal). Kept as the spec says.
7. **Energy core** needs the fork's `ICoreBinderTarget` (fork 1.36+, `libs` has 1.40), the Core Monitor's hook
   (`monitor/TileCoreMonitor.java:309`). Reactor: the sensor reads a reactor core, stabilizer or injector touching it
   (`TileReactorComponent.tryGetCore()`), value = saturation %. Channel store: `RiftEngine.store(channel)`
   (`rift/RiftEngine.java:495`).
8. **Ward area** needs the ward's chunks: `ward/WardIndex.java` keeps them private (`REGISTERED`, line 26). Add a read
   accessor. The ward used is the first ward covering the sensor's chunk; chunks that are not loaded are skipped (the
   sensor never loads chunks).
9. **DE's Entity Detector** has pulse mode and a min / max mapping (`TileEntityDetector.java:186-209`). We keep the
   min / max ("On at" / "Full at") mapping, drop pulse mode (a comparator or observer does that).
10. **Filters** (Draconic): DE uses Brandon's Core's `EntityFilter` widget, which has no item filter and no screen we
    can reuse in a GadgetView. Our own simple list instead (2.2, 4.4).

## 4. Questions, each with a recommended answer (all taken)

1. **Watch more than one thing at once (e.g. rain AND night)?** No: one watch per sensor; chain two sensors with
   redstone. Keeps the screen simple.
2. **Rain indoors?** Yes, the dimension's weather (3.4).
3. **Box or sphere?** A cube, like DE's detector; the stats line gives its size.
4. **Filter entries:** `Steve` (no colon) = a player name; `minecraft:zombie` = a mob type if one exists, else an item;
   `e:` / `i:` / `p:` force mob / item / player. Up to 16 entries. A list entry narrows only its own kind: with
   "Steve" listed and Hostile on, zombies still count, other players do not. The "hand" button adds the held item.
5. **Items count by stack size or by entity?** By stack size (a dropped stack of 64 counts 64).
6. **"Seen" list:** the last 5 different names that a scan with a signal found (players and named mobs by name, others
   by type or item), newest first, kept in memory only.
7. **Comparator (Draconic+):** the raw value: count capped at 15, energy % x 15 / 100, 15 / 0 for on / off watches;
   not inverted, so it reads something different from the redstone output.
8. **Strong power?** Yes, the same strength as the weak signal (as DE's blocks do).
9. **CC: Tweaked:** a small read-only peripheral (1.1). **Power:** none (2.5).
10. **Who can change it:** owner, owner's team or an op; others can open and read it.
