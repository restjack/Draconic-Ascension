# Issue #9: Draconic Sensor (50%)

Branch `job/issue-9-sensor` off `main` 914901d.

## Goal

Finish what can be finished without a game client for feature `sensor`, so Eli can test it in game and switch it on.
**The switch stays off** (Eli, 2026-12-02: `injectorKits`, `soulbound`, `looting` and `sensor` stay off until he tests
them).

## Where it stood

Job 09 (`docs/jobs/09-draconic-sensor.md`, plan `09-plan.md`, branch `feat/draconic-sensor`, merged): four blocks,
one block entity, the six watches, Invert, the screen (`gadget/client/SensorView`), filters and Seen list, comparator,
Jade (Draconic and Chaotic), the Chaotic Rift sender (`RiftSignalSender`, member kind `sensor`), the Crystal Binder
link, the CC peripheral, recipes behind `sensor` (Chaotic also `rift`), guide pages, JEI info page, `SensorLogicTest`.
FEATURES.md: 50%, every point `?` but 8, no quests, no GameTest, wiki `?`. (The second table's `N` was in the **Quest**
column, not JEI: JEI shows the recipes through DE's fusion category and has the info page.)

## Scope and plan

1. Code gaps against the job 09 brief and edge cases (checked: what each tier reads, thresholds, redstone output, the
   Rift sender, chunk unload, team access). Found and fixed:
   - **Team access, run 4a's rule.** Anyone could open the screen and read the filter entries (player names), the Seen
     names and the linked core's position, and Jade showed every looker the last name and the channel. Now only the
     owner, their team or an op (`RiftTeams.seesAll`) get those; others get the counts ("Filter (3/16)", "Only the
     owner's team sees the names (2 now)", "Core at linked (hidden)"). Changing settings was already owner / team / op.
   - **Chunk unload.** An unloaded Chaotic sensor left the engine's list but stayed "online" with no alert. It now
     raises the same "offline" alert as a Rift Crystal and goes online again on load (it stays a member).
   - **Stale wireless signal** (`RiftEngine.index`). When the last loaded member of a channel left the engine's list,
     the channel was never visited again and kept its last signal (the API, the Meter and the sensor's own "channel at"
     line read it). Now it drops to 0, with the usual `RiftEvent.Signal`. Receivers were not affected (a loaded receiver
     keeps the channel visited).
   - **Config** is now SERVER (same file `config/draconicascension-sensor.toml`, like the Celestial Manipulator in job
     23), so item tooltips show the server's ranges; the numbers are rebuilt on load and reload instead of each sensor
     building them several times a tick.
   - Checked and fine: the tiers' watches and limits (`SensorLogic`, unit tested), On at / Full at mapping, strong and
     weak power on every side plus the neighbours of neighbours, the comparator (raw value, not inverted), the lit eye,
     settings on the item and through fusion, the first editor claiming an unowned sensor, no chunk loading (ward
     chunks and the core are checked loaded first), the Rift send right checked on the owner every second.
2. **Screen** (`docs/ui/STYLE-CHECK.md`, `ScreenKit` through `GadgetView`): every text width checked with the font
   table. One overflow: the channel button showed "Send on: " plus a channel name of up to 32 letters (192 px on a 164
   px button), now trimmed with "..." and in full in the tooltip. The stats box trims a far core position (e.g.
   -30000000); its tooltip now lists every line in full. Everything else fits (widest: "Source: Rift channel store"
   134 of 146 px, "Now: No access to the channel" 153 of 158 px).
3. **Extensible sources** for issue #15 (below).
4. **GameTests** `src/gametest/.../sensor/SensorGameTests.java` (3 tests, below).
5. **Jade and JEI:** Jade gating above; the JEI info text now says what the Chaotic tier adds (it said "Chaotic adds
   more").
6. **Guide pages** (GuideME `.md` and Patchouli `.json`): a tier table, what each watch gives, filters, the Rift channel
   and chunk unload, who can change it, CC, the config file, and the four recipes (GuideME recipe boxes with fallback
   text; a Patchouli crafting page and three fusion pages).
7. **Quests:** four (Drake to Chaotic Sensor), invisible while the switch is off; `QuestFilesTest` knows them.
8. **Wiki source** `docs/wiki/sensor.md` with a ready site card (`site/*.html` not touched: issue #5 replaces them).
9. **FEATURES.md:** the sensor row and one note (after the first table, where no other issue branch writes).

## GameTests

The tests call the sensor's package-private `scan()`, `settings()` and `readSettings()` and its screen handler
`action()` with NeoForge fake players, instead of waiting for the scan timer or opening a screen.

| Test | Checks |
|---|---|
| `sensor_redstone_thresholds` | Draconic sensor, box radius 2, On at 2, Full at 4: 0..5 pigs give 0, 0, 1, 8, 15, 15 on all six sides and to the block next to it; comparator 0..5; the eye lights; Seen names the pig; Invert gives 0 with 5 pigs and the comparator stays 5; a cow-only mob filter leaves the pigs out |
| `sensor_settings_saved` | screen clicks (watch, Invert, range with Shift, interval, On at, Full at, items category, two filter entries, a bad entry refused) change the settings; the first editor owns an unowned sensor; a stranger's clicks change nothing; a stranger's screen data has no filter entries, only their count; the settings and owner survive the block save; the settings survive break and place through the item; an unchanged sensor's item carries nothing |
| `sensor_rift_wireless_link` | a Chaotic sensor (time window always open) on a new channel: member of kind `sensor`, channel signal 15; Invert to 0 and back to 15; chunk unload: 0 and still a member; load: 15 again |

## Numbers

Unchanged from job 09 (all in `config/draconicascension-sensor.toml`, now a SERVER config). Recipe energy sits between
the Vault's (2M / 8M / 32M / 128M) and the Celestial Manipulator's (16M / 64M / 512M); the sensor uses no power.

| | Drake | Wyvern | Draconic | Chaotic |
|---|---|---|---|---|
| Recipe | crafted (Rain Sensor, Clock, Draconium Core) | fusion, Entity Detector, Wyvern Core, 8M OP | fusion, Advanced Entity Detector, Awakened Core, 64M OP | fusion, Chaotic Core, Drake Rift Crystal, 256M OP |
| `maxRange` (box radius) | - | 8 | 32 | 64 |
| `minScanTicks` (entity scans) | 20 | 20 | 10 | 5 (10 past radius 32) |
| `wardMinScanTicks` / `wardMaxChunks` | | | | 20 / 64 |
| `energyMinScanTicks` | | | | 10 |

Fixed in code: weather and time read every 20 ticks; scans at most every 200 ticks; counts 1..64 for On at / Full at,
capped at 999; 16 filter entries; 5 Seen rows.

## Reactor values (issue #15): how to add them

Not added here (issue #15). The current Energy watch keeps job 09's "Reactor next to it" source (saturation %), as
built. The value code is ready for more:

- `sensor/SensorSources.java` has one `Reader` per source (`read(sensor, level)` returns a value or a status key) in the
  order of `SensorLogic.SRC_KEYS`. A new reactor value (temperature, field, fuel) is a key added **at the end** of
  `SRC_KEYS` (saves keep the index, so placed sensors read the same) and a reader at the same place in `READERS`
  (`SensorSources.touchingReactor` finds the core); a static check makes the two lists match.
- A value that is not a percent (temperature in C) needs its own "On at" / "Full at" range: today
  `SensorLogic.onMin / levelMax / clampOn / clampFull` and the screen's `level()` know only counts and %. Give them the
  source too (or add a `W_REACTOR` watch at the end of `WATCH_KEYS` with its own range), and the screen's `pon` / `pfull`
  steps.
- "Below a threshold" (field below 20%) is Invert with On at = Full at.
- Lang keys per source: `screen.draconicascension.sensor.src.<key>`, `.info`, `area.<key>`, and `st.<why>` for each new
  refusal.

## Switching it on (after Eli's test)

- One server: `sensor = true` in `[features]` of `config/draconicascension-common.toml`, then `/reload` (the Chaotic
  Sensor also needs `rift = true`, on by default).
- Release, one commit (`FeatureSwitchesTest` and `QuestFilesTest` check these together):
  - `Features.java`: `new Feature("sensor", false, "Draconic Sensors (Drake to Chaotic). The Chaotic one also needs rift."),`
    becomes `new Feature("sensor", true, "Draconic Sensors (Drake to Chaotic). The Chaotic one also needs rift."),`;
  - `FeatureSwitchesTest.tableIsAsDecided`: add `"sensor"` to the set of keys that are on;
  - FEATURES.md row: `off` to `on`, point 11 `N` to `Y`, and the % Eli's test settles (80 or more);
  - quest chapter `draconic_ascension.json5`: remove `"invisible": true,` from quests `082111B67B49A3AE` (Drake Sensor),
    `11D40661795545E1` (Wyvern), `7ABB670AE887614E` (Draconic) and `2E6449CC8F6D6206` (Chaotic). `QuestFilesTest`
    then expects them visible (it reads the default from `Features.java`);
  - `guide/machines/draconic_sensor.md`: remove the paragraph starting `**Not craftable yet on most servers.**`;
  - `entries/machines/draconic_sensor.json`: remove the page titled `"Not craftable yet"`;
  - `README.md` line ~449: take "and the Sensor" out of the features that stay off;
  - the site card (after issue #5): `st: "built"`, drop "Not craftable yet on most servers." and the "off by default"
    chip, and take "Draconic Sensor" out of the "Not craftable yet" page's `cards` list.

## What to test in game

1. All four tiers placed, held and in the inventory: the plate and eye look right, the eye lights while the output is
   above 0, no missing textures.
2. Drake: Rain gives 15 in rain or snow (also under a roof), Thunder only in a storm, Time 06:00 to 18:00 by default;
   From = To is all day; a window past midnight (20:00 to 04:00) works. Invert flips each.
3. Wyvern: Nearby entities counts pigs and zombies in the box; On at / Full at change the strength (a comparator or
   redstone dust shows it); the categories switch players, hostile and other mobs off and on; spectators don't count.
4. Draconic: items on the ground count by stack size; filter `Steve`, `minecraft:zombie`, `i:minecraft:diamond`, the
   hand button; the Seen list; the comparator gives the raw count; Jade shows the watch, value, redstone and last name.
5. Chaotic: Ward entities inside a ward (and "Not inside a ward" outside); Energy level from a core linked with the
   Crystal Binder (also from another dimension, "Core not loaded" when its chunk is unloaded), from a touching reactor
   part, and from a channel store.
6. Chaotic: pick a channel on the screen; a Rift Crystal set to wireless Receive on it gives the same strength (also in
   another dimension); the network page lists "Sensor"; switching it off there stops it; with no Send right it says
   "not sending yet".
7. Chunk unload: walk away from a Chaotic sensor that sends 15: the receiver goes to 0 (or to another sender), the
   channel gets an "offline" alert; walk back: 15 again.
8. A second player not on the owner's team: can open and read the value, can't change anything ("Owned by ..."), sees
   no filter entries, Seen names or core position on the screen, and no last name or channel in Jade. A team member and
   an op can change it.
9. Break a set-up sensor and place it again: the settings come back; fuse it to the next tier: settings kept.
10. Long names: a 32-letter channel name on the Send on button (trimmed, full in the tooltip), a 16-letter player name
    in the filter and Seen lists.
11. Dedicated server: all of the above with a second client; item tooltips show the server's ranges after changing
    `config/draconicascension-sensor.toml`.
12. Many sensors (say 50 Chaotic at 0.25 s scans with radius 64): tick time stays fine.
13. The guide page (GuideME and Patchouli) with the recipes, the four quests once the switch is on, JEI recipes and info
    page.

## Decided (Tower, 2026-12-05, needs Eli review)

- **Who sees what:** run 4a's rule applied to the sensor: strangers see the value, the redstone, counts and the owner's
  name ("Owned by ..."), not the filter entries, Seen names, the core position or (in Jade) the last name and channel.
- **Unload** keeps the sensor on the channel's member list and raises the crystals' "offline" alert; the receivers
  follow the remaining senders (or 0). No "hold the last signal" option.
- **A channel with no loaded member reads signal 0** (`RiftEngine`, all channels, not only the sensor's).
- **SERVER config** (same file and keys), as job 23 did for the Celestial Manipulator.
- **The existing reactor saturation source stays** (job 09 built it, Eli approved the plan); issue #15 adds the rest.
- **Quests** at the bottom row of the Ascension chapter (y 20), one per tier, each after the tier below and the tier's
  Rift Crystal quest; rewards as the Vault's (2 / 3 / 5 / 10 coins, 15 / 25 / 35 / 45 XP).
- **75%:** points 6, 7, 8 and 9 are Y; 1, 2, 5 and 10 need the game; 3 is `?` (first-pass textures with no `tools/`
  script; no new art in this issue); the wiki is `?` until published.
- **No new art and no mockup sheet:** the issue asked for none; point 3 stays open.
