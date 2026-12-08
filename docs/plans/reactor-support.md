# Reactor support: Monitor and redstone (#15)

Watch a Draconic Reactor from DA: numbers on the Monitor's wall screen, alarms, chat alerts and a redstone signal, and
an optional "shut down on alarm". No new reactor, no change to how the reactor works.

## What Draconic Evolution gives (1.41 compile jar, 1.43 GameTest jar: same public members)

`TileReactorCore` (block `draconicevolution:reactor_core`) has public, read-only-for-us synced fields:

| Field | Meaning |
|---|---|
| `reactorState` | INVALID, COLD, WARMING_UP, RUNNING, STOPPING, COOLING, BEYOND_HOPE |
| `temperature` | degrees C, 20 cold, `MAX_TEMPERATURE` 10000 |
| `shieldCharge`, `maxShieldCharge` | containment field |
| `saturation`, `maxSaturation` | energy saturation (the reactor's own store) |
| `reactableFuel`, `convertedFuel` | fuel left and turned into chaos; conversion = converted / (both) |
| `generationRate` | OP/t made |
| `fieldInputRate`, `fieldDrain` | OP/t the field needs to hold its level, and what it loses |
| `failSafeMode` | DE's own fail-safe (shuts down when cool and full) |

Controls (public methods, the same ones DE's own screen and the CC peripheral call): `canStop()`, `shutdownReactor()`,
`chargeReactor()`, `activateReactor()`, `toggleFailSafe()`. `TileReactorComponent.tryGetCore()` finds the core from a
stabilizer or injector. Stabilizers and injectors also have their own redstone output (temperature, field, saturation,
fuel; `RSMode`), set in DE's screen.

DA only reads these fields and calls `shutdownReactor()`. It never sets a field, never cuts field input, and needs no
change to DE (the fork stays as it is).

## Design

### Monitor watch 3 "Reactor"

- The Monitor's saved byte `watch` gets value **3 = Reactor** (0 Energy Core, 1 Compact Core, 2 Rift stay as they are).
  `watchOf` still reads unknown values as an Energy Core, so a world opened in an older DA loads safely.
- **Linking**: Shift-right-click the reactor core, a stabilizer or an injector with a Crystal Binder, then right-click a
  panel (the Compact Core way, `CompactCoreBinding`). The binder saves the core's position.
- Every second the origin panel reads the reactor (only if its chunk is loaded; never loads chunks) into one plain
  `ReactorReading`:
  - **big percent and bar = field strength** (the number that matters for safety),
  - stored / capacity = **energy saturation**,
  - in = **generation**, out = **field input**, so net = what the reactor really gives you,
  - plus state, temperature and fuel conversion (new synced fields).
- **Alarms** (Alerts page, reactor only): field below the **alarm level** (the shared "Alarm below", set to 20% when a
  screen first links a reactor and still has the 10% default), temperature above **8000 C** (0 = off), fuel conversion
  above a set % (0 = off, default off), and always "about to explode" (BEYOND_HOPE). The usual chat / toast / team / bell
  ways and "Alarm works" redstone pause apply.
- **Redstone** (same table, `RedstoneOutput.MONITOR`, no new codes): Fill level = field strength 0-15, On below alarm =
  field below the alarm level, On while full = saturation full, On while draining = net below 0, On while the alarm
  rings = any reactor alarm. **Comparator** reads temperature (0 cold, 15 at 10000 C), so two signals come off one block.
- **Words** on the screen: the reactor's state (Offline, Charging, Running, Stopping, Cooling, Critical, No structure),
  added at the end of `CoreMonitorLogic.Word` so saved ordinals keep their meaning.
- Jade, the CC peripheral (`getWatch()` says `reactor`, new `getReactor()` table) and the Info page say the same.

### Sensor

Not used. Issue #118 (owner) made the Sensor world-only and removed its old reactor reading: "Sensor watches the
world, Monitor watches energy". Thresholds with redstone are the Monitor's (above), so the Sensor stays as it is.

### Safety: "Shut down on alarm" (optional, off by default)

What DE's shutdown does: RUNNING or WARMING_UP goes to STOPPING. In STOPPING the reactor still runs; it cools down only
while saturation is at least 99% (so stop taking energy out), and the field still needs its input until it is cold.
It never makes things worse than RUNNING (same heat and field maths), and a player can restart it from STOPPING.

So the one safe action is **DE's own Shutdown** (`shutdownReactor()`, only when `canStop()`), once when the alarm turns
on. DA never stops field input ("stop charging" the field would make it explode) and never stops energy going in.
The screen says plainly: shutdown alone does not save a reactor whose field is failing; keep the field fed and stop
taking energy out (DE's flux gates, or the Monitor's redstone: "On while the alarm rings" into the output gate).

That redstone route is the main safety tool; "Shut down on alarm" is an extra, off by default, owner / team only.

### Data flow

`TileReactorCore` -> `ReactorSource` (small interface; `DeReactorSource` wraps DE's tile, tests use a mock) ->
`ReactorReading` (plain record, derived %s) -> `ReactorWatch` rules (alarms, word, redstone, comparator; plain Java) ->
Monitor synced fields -> wall screen, screen, Jade, peripheral, redstone. Safety: `ReactorWatch.shouldShutDown` ->
`ReactorSource.shutDown()` -> DE's `shutdownReactor()`.

### Limits

- One reactor per screen; any dimension; the reactor's chunk must be loaded (else last values and "how long ago").
- Reads once a second, origin panel only, like the other kinds.
- No reactor control beyond Shutdown (no start, charge or fail-safe toggle from DA).
- Pylons and Stats pages stay Energy Core only.

## Slices, in build order

| # | Slice | Needs the real client | Tests |
|---|---|---|---|
| 1 | `ReactorSource`, `ReactorReading`, `ReactorWatch` rules (plain Java) | No | `ReactorWatchTest` with a mock source: %s, alarms, words, redstone, comparator, shutdown rule |
| 2 | Monitor watch 3: binder link, tick, synced fields, alarms and alerts, redstone, comparator, Jade, peripheral, lang | No | `CoreMonitorLogicTest` (watch 3, old values), GameTests with a mock reactor (reading, redstone, alarm) and a real DE reactor core block (reads, no change) |
| 3 | Screen: reactor card on Control, reactor alarms on Alerts, "Shut down on alarm" switch; wall screen title, word, no ETA | Yes: layout | `LangKeysTest`; owner checks in game |
| 4 | Safety action (off by default) | No | GameTest: mock reactor shut down once when on, never when off |
| 5 | Guide page under Endgame (GuideME), Monitor page, wiki source, release notes | Look only | `GuideNamesTest`, `WhatDaAddsGuideTest`, `PublicRepoTest` |
| 6 | Network Map (#10 slice 3): a reactor row for Monitors set to Reactor | Yes | later, after #10 slice 3 |

## Picked for the owner

| Question | Picked | Other options |
|---|---|---|
| Which block reads the reactor? | The Monitor (watch 3), per #118's rule | A Sensor reactor watch again |
| Main percent on the screen | Field strength | Saturation (what the old Sensor read) |
| Comparator on a reactor | Temperature | Field strength (same as Fill level) |
| Default temperature alarm | Above 8000 C (issue example; DE's field drain climbs fast above it) | 9000 C; off |
| Field alarm level | Shared "Alarm below", moved to 20% on first reactor link when still at the 10% default | Keep 10%; a separate field level |
| Safety action | DE's own Shutdown, once per alarm, off by default | None (redstone only); also cut energy out (DA has no safe hook for that) |
| Net OP/t | Generation minus field input | Generation only |

## Done so far

- Slice 1: `ReactorSource`, `ReactorReading`, `ReactorWatch` (`ReactorWatchTest`), watch 3 and the reactor words.
- Slice 2 and 4: `DeReactorSource` (Draconic's core, GameTest mocks), binder link (`CompactCoreBinding`), the Monitor's
  reactor reading, alarms, alerts, redstone, comparator, Jade, `getReactor()`, and "Shut down on alarm"
  (`ReactorMonitorGameTests`: mock reading, safety on / off, a real reactor core read without change).
- Slice 3: Control card, reactor alarms and the safety switch on the Alerts page, comparator line; wall screen title,
  temperature beside the state, no ETA. Needs the owner's look in game.
- Slice 5: guide page `endgame/reactor_monitor.md`, Monitor page, Endgame table, wiki source, release notes.

## Open for later

- Map display (#10 slice 3).
- A reactor history graph (Stats) like the Energy Core's.
