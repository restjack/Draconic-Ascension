# Crystal Network Map and progression guide (#10)

Two pieces that tie the mod together: a **Network Map** page on the Portal Tablet, and a **progression guide** ("What
to build next", Drake to Chaotic, Draconic Evolution and Draconic Ascension together).

Owner rule (issue comment, #113): the **Crystal Network Monitor** (block id `crystal_catalyst`, was Crystal Catalyst) is
the one place that reads a Draconic crystal network. The map shows your Monitors' data remotely. It never walks a
network itself.

## What exists today

| Part | What it gives the map or the guide |
|---|---|
| Crystal Network Monitor (`catalyst/`) | `CatalystWalk` walks the network (only `CatalystTile` calls it, `NetworkMonitorFilesTest`). The snapshot JSON (`CatalystLogic`): nodes (kind, position, tier, stored, capacity), links with OP/t, face links, machines. `CatalystLogic` gives totals, alerts, status (`statusState`), counts, the limited view for strangers (audit L6). Walks at most once a second while watched, every 2 s for a redstone output, else every 10 s. Caps: 256 crystals, 512 machines. Never loads chunks: a link into an unloaded chunk is an `unl` node. |
| Monitor (`monitor/`, #107) | Watches an Energy Core, a Compact Core or a Rift channel from anywhere; shows "last values and how long ago" when the far chunk is unloaded. The model for "remote, last known". |
| Locate (#91) | `ui.LocateButton`, `LocateMarks` (box through walls, 30 s), `LocateWaypoint` (chat line, JourneyMap waypoint). Works for any dimension and position. |
| Portal Tablet (`tablet/`, `gadget/client/Tablet*`) | Was "Draconic Tablet". Pages: Points, Capture, Portal, Settings; `TabletNet` JSON packets; four tiers. The map becomes one more page. |
| Rift channels | DA's own saved channel data (`rift/`), not a crystal network. Store and flow per channel already exist (Monitor Rift watch). |
| Ward Crystal | `WardIndex`: chunks each loaded ward covers. Ward Crystals also sit in the crystal network (`ward` nodes). |
| Guide (GuideME, #82) | Draconic's guide plus DA pages under `assets/draconicevolution/guides/draconicevolution/guide/`. The **Draconic Ascension** section, **The Tier Ladder** (tiers, unlocks, block table). No "what next" path yet. |
| Wiki source | `docs/wiki/*.md` (the wiki session builds gh-pages from them; `site/` is never edited by hand). |

## Design

### Network Map (Portal Tablet page)

- A **Map** page on the Portal Tablet, every tier. Left: a list of your Crystal Network Monitors (the ones you or your
  team placed), grouped by dimension, with the status box colour, charge, flow and warning count. Right: the selected
  Monitor's network drawn top-down (X / Z) from its snapshot: crystals as dots by kind, links as lines with thickness by
  OP/t, the Monitor itself, Ward chunks shaded. Click a dot: its stats (kind, tier, charge, in / out) and **Locate**.
- **Warnings**: the Monitor's own alerts (`CatalystLogic.alerts`), shown on the dot and in a list. "Broken" links are
  the links into unloaded or foreign blocks (`unl`, `other` nodes) and crystals that ran empty; DE itself refuses links
  out of range, so an out-of-range link can't exist in a network. The map adds no new rule.
- **Remote, last known**: the map reads each Monitor's last snapshot. While the map page is open the Monitor keeps
  walking every 2 s (like a redstone output); the map never starts a walk itself. A Monitor in an unloaded chunk is
  not listed (nothing runs there).
- Chunk coverage: per network, the distinct chunks its crystals stand in; Ward chunks from the Ward nodes later
  (needs `WardIndex.chunks`, slice 5).

### Data flow and packets

1. `CatalystIndex` (server): every loaded `CatalystTile` adds itself on load and removes itself on chunk unload or
   break (the `WardIndex` pattern). Nothing scans the world.
2. `NetworkMapService.forPlayer(player)` (server): the indexed Monitors whose owner is the player or their team
   (`TeamAccess.who(owner, p).member()`), each with its last snapshot (`CatalystTile.mapState()`, no walk).
3. `NetworkMap.summary(...)` (plain Java, unit tested): one JSON for the client: per Monitor the position, dimension,
   status, totals, counts, age, the node list cut to what the map draws (kind, position, fill), the links, the alerts.
   Sorted: your dimension first, then nearest. Caps: 32 Monitors, 256 nodes each (the walk's own cap).
4. Packet (slice 3): `tablet_up` gets `{a: "map"}` (poll every 2 s while the Map page is open) and `{a: "mapsel", i}`
   (the selected Monitor gets its full node list; the others only their summary row), `tablet_down` carries `map`.
   Same JSON pattern and size limit (200 kB) as today. Rate limited by `NetRate` like the other polls.

### Limits

- **Range**: none. Your Monitors in any loaded chunk, any dimension, like the Monitor block (#107).
- **Dimensions**: grouped; the list shows every dimension that has one of your loaded Monitors.
- **Server cost**: the map reads saved snapshots; the only extra work is that open maps keep their Monitors walking
  every 2 s. 32 Monitors x 256 crystals at most per player. Nothing loads chunks.
- **Privacy**: only your own and your team's Monitors; ops get no server-wide list. Strangers' Monitors never show.

### Progression guide

- New pages in the Draconic Ascension section: **What to Build Next** (start page) and one page per tier (Drake,
  Wyvern, Draconic, Chaotic). Each tier page: the step up (core, injectors), then a short ordered list of what to
  build next from DE and DA, each line linked to its guide page. It points at **The Tier Ladder** for the numbers
  instead of copying them.
- Wiki source: `docs/wiki/progression.md`, the same path in one page, naming the in-game pages.
- GuideME only (#82): no Patchouli copies. The quest chapter already follows The Tier Ladder; no quest change.

## Slices, in build order

| # | Slice | Needs the real client | Tests |
|---|---|---|---|
| 1 | Progression guide pages (GuideME) and the wiki source page | Look only (page layout in GuideME) | `ProgressionGuideTest`: pages exist, titles match headings, every link resolves (DA and Draconic pages), each tier page links The Tier Ladder; `GuideNamesTest` (no old names) and `PublicRepoTest` run as always |
| 2 | Server side of the map: `CatalystIndex`, `CatalystTile.mapState()`, `NetworkMap` summary, `NetworkMapService` | No | `NetworkMapTest` (summary shape, sorting, caps, limited snapshots, no walk call); GameTest: owner and teammate see a placed Monitor, a stranger does not; `NetworkMonitorFilesTest` still passes |
| 3 | Packet and the Map page on the Portal Tablet (list + top-down view + node stats + Locate) | Yes: layout, colours, side column | `NetworkMapTest` for the view maths (fit to box, zoom); screen stand-in checked by `ScreenPlaceholdersTest`; owner checks in game |
| 4 | Lang, the "Map" section on the Portal Tablet guide page, release notes (no Jade change) | Look only | `LangKeysTest`, `GuideNamesTest` |
| 5 | Extras: Ward chunk shading (`WardIndex.chunks`), Rift channels list (store, flow, members) beside the crystal networks | Yes | unit tests for the chunk set and channel rows |

## Picked for the owner

| Question | Picked | Other options |
|---|---|---|
| Which item holds the map? | A **Map** page on the Portal Tablet (the old "Draconic Tablet"), every tier | A new item; Chaotic tablet only |
| Which Monitors show? | Yours and your team's (owner or team, as in `TeamAccess`); no op-wide list; unowned ones not listed | Everyone's limited view; ops see all |
| Unloaded Monitors | Not listed | Keep a saved list with their last snapshot, and say how many can't be reached (needs saved data per player) |
| Walk rate while a map is open | Every 2 s (the redstone rate) | Every 1 s (the screen rate) |
| Rift channels on the map | Later, as a second list (slice 5); they are not crystal networks | Now; never |
| Guide placement | In the Draconic Ascension section, start page plus one page per tier | One long page; under Draconic's Getting Started |
| Map cap per player | 32 Monitors, 256 crystals each | No cap; a config value (config is lane B's area now, so later) |
| Where the map opens (slice 3) | Its own screen, opened from the **Map** button in the Portal Tablet's side column; the tablet must be in hand, worn or in the inventory | A page inside the tablet screen (the tablet screen is being reworked in #214, and the map needs the whole window); a hotkey (later) |
| Map packet | Its own pair (`network_map_up` / `network_map_down`) beside the Monitor's, not the tablet's state packet | `tablet_up` `{a: "map"}` as first planned (the whole tablet state would ride along every 2 s) |
| How the client picks a Monitor | By its place (dimension + x, y, z); none picked = the first row | By row number (rows move as you walk) |
| "Out of range" links | A warning on links longer than both ends' range; DE normally refuses them, so it shows only after a range change or a swapped crystal | No such warning |
| Switch | Behind the `tablet` and `machines` feature switches the way they work today: off, the Portal Tablet or the Monitor can't be crafted; tablets and Monitors already made keep working, map included (switches only gate recipes, docs/FEATURES.md) | Refuse the map while a switch is off (would break the switches' rule); a new `[networkMap]` config value (config is lane B's area) |
| Top-down view | X to the right, Z down (north up, like a map mod); chunk grid every 16 blocks; wheel zooms at the mouse, drag pans, Fit button | Fixed fit only |
| Ward chunk shading | Done now for the picked network: the chunks its loaded Ward Crystals cover (`WardIndex.chunks`), from the index only | Later (slice 5) |

## Done so far

- Slice 1: the guide pages and `docs/wiki/progression.md`.
- Slice 2: `CatalystIndex`, `CatalystTile.mapState()`, `NetworkMap`, `NetworkMapService` (`NetworkMapTest`,
  `NetworkMapGameTests`).

## Done in slice 3 (with slice 4 and the Ward half of slice 5)

- [x] `NetworkMapNet`: up `{a: "get", sel: {d, p}}` (every 2 s while the map is open, and at once on a new pick), down
  the summary plus `sel` (the picked row) and `wc` (Ward chunks of the picked network), or `{err}` (no tablet, switched
  off). Rate limited (`NetRate`, 10 ticks). Needs a Portal Tablet on the player.
- [x] `NetworkMap`: pick by place, link warnings (`lw`: broken = into an unloaded chunk or a block that is no crystal;
  out of range), node name, charge and range for the stats.
- [x] `MapFrame` (plain Java): fit to box, zoom at a point, pan, world to screen and back, the chunk cells in view.
- [x] `NetworkMapScreen` (flat look, 298 x 236 + side column): Monitors list grouped by dimension (state icon, charge,
  warnings), the picked network top-down (crystals by kind, links by OP/t with the running dot, crystal chunks and
  Ward chunks shaded, warnings marked), Map / Warnings tabs, a details card (network totals or the picked crystal:
  kind, tier, charge, in / out, range), soft status box; side column Locate (picked crystal, else the Monitor),
  Fit, Settings (theme), Info.
- [x] Portal Tablet: a **Map** button in its side column (additive; #214 is reworking that screen).
- [x] Lang, the Map part of the Portal Tablet guide page, a line on the Monitor's guide page, release notes, wiki.
- [x] Screen export shots `network_map_*`, listed in `docs/EXPORTS.md`.

## Still open after this job

- Rift channels beside the crystal networks (slice 5, second half).
- Reactor row for Monitors watching a Draconic Reactor (`docs/plans/reactor-support.md` slice 6).
- A Portal Tablet hotkey for the map (`DAKeys`), once #214 has settled the tablet screen.
- In-game look check and the screen export (the PC hub).

## Open for later

- A config value for the 32 cap and the 2 s rate once the `/da config` work (#75) has settled.
- A Monitor alert "this network changed" (crystal added or lost) could feed the map's warnings.
