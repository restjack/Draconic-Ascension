# Job 17 step 1 plan: chaosCrop, pedestal, tablet and scythe to 100%

The plan was read against `feat/complete-four` at 85dd94e (Release 1.7.3). It is a plan only: no code changed.

**Scope change (coordinator, 2026-12-03):** the hub's own job 16 now does the **quests** (for nine features, these four
included) and the **wiki** pages. This job skips both. Everything else stays: art, polish, optional-mod safety, old
worlds, dedicated server and performance. The percentages at the end assume job 16's quests land.

## What the repo shows, point by point

**Y** = shown in the repo, **N** = missing (fix listed below), **?** = needs Eli in game, **-** = doesn't apply.

| Point | chaosCrop | pedestal | tablet | scythe |
|---|---|---|---|---|
| 1 Looks (held, placed, GUI) | ? | ? (item = block model only, no orb) | ? | ? |
| 2 Functions | Y (Eli 2026-12-02) | ? | ? | ? |
| 3 Art final | ? (crux + feeder use DE textures) | Y (Riftglass v3) | ? (first-pass icon) | Y (Rift Edge S4) |
| 4 Guide / JEI | Y / Y | Y, **N** Patchouli fusion pages | Y, **N** Patchouli fusion pages | Y, **N** note on the wrong spot |
| 4 Quest / wiki | job 16 | job 16 | job 16 | job 16 |
| 5 Dedicated server | Y (Eli), **N** tooltip numbers | ?, **N** tooltip numbers | ?, **N** tooltip numbers | ? (SERVER config, synced) |
| 6 Old worlds | Y (Eli) | ? (no format change since 1.7.0) | ? (same) | ? (same) |
| 7 Balance | Y (Eli) | ? | ? | ? |
| 8 Polish | Y, **N** seed / essence hint | Y | - Jade, tooltips Y | - Jade, tooltips Y |
| 9 No crash without optional mods | Y (test) | ? -> Y with new test | ? -> Y with new test | ? -> Y with new test |
| 10 Performance | ? | ? (renderer, see below) | ? | ? |
| 11 Switch on | Y | Y | Y | Y |

### Evidence
- **Art (3):**
  - Chaos Crux `models/block/chaos_crux.json:3-7` and Chaos Feeder `models/block/chaos_feeder.json:3-6` point at DE
    textures (`chaos_crystal`, `awakened_draconium_block`, `infused_obsidian`), by reference, no pixels copied (job 03,
    "fine for now"). The crop, seeds and essence are MA's blank models tinted red (`chaoscrop/ma/DAMysticalPlugin.java:39-41`),
    which is how every MA crop looks.
  - Pedestal: all 17 textures under `textures/block/pedestal/` are DA-drawn (`/work/da-art-scripts/pedestal_art.py`),
    portal swirl `textures/misc/portal_swirl.png` is DA's. The halo is DE's portal particle by reference
    (`pedestal/client/PedestalRenderer.java:43`), as job 14 decided.
  - Tablet: `textures/item/*_dislocator_tablet.png` from `tools/make_tablet_icons.py` (job 07 first pass: dark slab, tier
    rim, purple swirl). It never got the redesign pass the pedestal (v3) and the scythe (S4) got.
  - Scythe: S4 textures with `.mcmeta` animation and the 3D `*_scythe_held.json` models (1.7.2).
  - No file is marked placeholder. The only "for now" art is the crux and feeder.
- **Guides (4):**
  - `guide/equipment/scythe.md:20` starts the page with **"Not craftable yet on most servers."**, but that note is about
    the Looting modules only (the scythes are on since 1.7.2). The Patchouli twin `entries/equipment/scythe.json` page 0
    has the same "Not craftable yet" title.
  - Patchouli `entries/equipment/dislocator_pedestal.json` and `dislocator_tablet.json` show only the Drake crafting
    recipe and say "see JEI" for the three fusion tiers. GuideME shows all four (`dislocator_pedestal.md:95-98`,
    `dislocator_tablet.md:71-74`). `scythe.json` pages 10-13 and `drake_gear.json` already use `draconicevolution:fusion`
    pages, so the shape exists.
  - Screens: pedestal and tablet screens have no "?" guide button. No gadget screen has one (Magnet, Compact Core), so
    this is house style, not a gap.
- **Dedicated server (5):**
  - No client-only class is reachable from common code. `pedestal/`, `tablet/`, `scythe/`, `chaoscrop/` have no
    `net.minecraft.client` import. Client entry points load only under `Dist.CLIENT` (`DraconicAscension.java:63-78`).
    The common side uses hooks the client fills in (`Pedestals.openScreen` `pedestal/Pedestals.java:89-91`,
    `TabletItem.clientPointCount` / `clientKeys` `tablet/TabletItem.java:103-105`). `TabletNet.Down` registers without
    a handler on the server (`tablet/TabletNet.java:39`); the client adds it (`tablet/client/TabletClient.java:67`).
  - Config types: scythe is SERVER (`scythe/Scythes.java:105`), so NeoForge syncs it. Pedestal + tablet
    (`pedestal/Pedestals.java:107`) and chaos crop (`chaoscrop/ChaosCrop.java:105`) are COMMON, which is not synced.
    The server's file drives the game, but these **client-side texts read the player's own copy**:
    - pedestal tooltip `pedestal/PedestalBlock.java:80-85` (spots, width, height, cross-dimension);
    - tablet tooltip `tablet/TabletItem.java:109-121` (active points, portals at once, cross-dimension, recall, party);
    - crux and feeder tooltips `chaoscrop/ChaosCruxBlock.java:47-50`, `chaoscrop/ChaosFeederBlock.java:41`;
    - the Jade "No power: needs X OP/t" line `compat/DAJadeCrop.java:63`.
    The pedestal and tablet screens and the renderer get their numbers from the server (`PedestalTile.layoutNumbers`
    `pedestal/PedestalTile.java:579-584`), so only these texts can be wrong.
- **Old worlds (6):**
  - All four first shipped in 1.7.0, which already had Riftglass v3 (job 14 `b8b2955` is in `v1.7.0`). Between v1.7.0 and
    v1.7.3 the only code changes are the Open all button (`PedestalTile.java`, +25 lines), `PlanterHooks.java` and the
    scythe models and textures. No NBT key, block property or id changed.
  - The saved data is versioned and every read has a default: `PedestalData.VERSION = 2` (`pedestal/PedestalData.java:191-213`),
    `TabletData.VERSION = 1` (`tablet/TabletData.java:145-160`), `getIntOr` / `getBooleanOr` throughout
    (`PedestalPortalTile.java:187-199`, `PedestalData.java:109-125`).
  - Job 14 removed `axis` and `drawup/down/east/west` from `dislocator_pedestal_portal`. Only pre-1.7.0 dev builds had
    them. The game drops unknown properties on load, and a portal cell removes itself within 20 ticks when no pedestal or
    tablet holds it (`PedestalPortalTile.java:149-160`).
- **Polish (8), lang keys:**
  - I checked every literal key in the four features' Java code, plus the dynamic families (`tell(..., "key")`,
    `K + "..."`, the tablet `err.*` returns and the `tooltip...dislocator_tablet.` keys). Nothing is missing from
    `lang/en_us.json`.
  - No test guards this, though. `JeiInfoTest` only checks the JEI info keys.
  - Chaos Seeds and Chaos Essence are MA items with no DA tooltip. A player who plants the seeds on plain farmland sees
    them never grow (`ChaosCropBlock` ignores random ticks and bone meal), and nothing says why.
  - The Pedestal Portal block has no Jade line, so it shows only "Pedestal Portal".
- **Optional mods (9):**
  - Every Jade class sits in `compat/DAJade*.java` (Jade loads them by annotation).
  - CC: Tweaked: `compat/DAComputers.java` is called only after `isLoaded("computercraft")` (`DAContent.java:81`,
    `sensor/Sensors.java:97`). `PeripheralPedestal` is named only there.
  - FTB Teams / Chunks: `ward/WardFtb.java` and `rift/RiftTeams.java`, with the FTB classes in inner `Impl` classes behind
    `isLoaded` flags. `PedestalTravel.java:66-71` claims and `RiftTeams.same` go through these.
  - Curios (tablet): only through DE's `EquipmentManager` (`tablet/Tablets.java:92`) and `ChargeService.curios`, which
    catches `Throwable` (`riftcharge/ChargeService.java:304-310`).
  - MA / AgriTech: `chaoscrop/SoftDependencyTest.java` covers them.
  - Pedestal, tablet and scythe have no such test.
- **Performance (10):**
  - Pedestal renderer: every frame, every pedestal in view submits about 1,200 quads (a 64-segment floor ring at
    `PedestalRenderer.java:268`, 36 rune dashes at `:237`, the orb, beams and markers). There is no distance cut-off and
    no `getViewDistance` override, so it uses the 64-block default. Magnet, Catalyst and Core Monitor override it
    (`gadget/client/MagnetRenderer.java:104`).
  - Portal panes: one renderer per open portal, on its lead cell only (`PortalPaneRenderer.java:363-365`). Pictures are
    capped by an LRU (`picture/client/PictureStore.java:36,57`).
  - Server: `PedestalTile.tick` copies `open` into a new list every tick (`PedestalTile.java:546`), which is small.
    Tuning is cached (`PedestalConfig.java:132`). Power sync is sent at most every 10 ticks and only on a change
    (`:559-578`).
  - Tablet portals cost nothing while none are open (`tablet/TabletPortals.java:276`).
  - Chaos crop: the AgriTech hook calls `be.setChanged()` on every planter tick while it holds Chaos Seeds
    (`chaoscrop/agritech/PlanterHooks.java:121`). That marks the chunk dirty and pings comparators each tick. The crux
    tick is cheap and has a guard for when it is sped up (`ChaosCruxTile.java:50`).
  - Scythe: one `getEntitiesOfClass` per full-strength hit (`scythe/ScytheItem.java:157`), at most 64 targets. It has
    no hot spot.

## Changes (step 2)

**Add**
- `src/test/java/dev/restjack/draconicascension/compat/OptionalModsTest.java`: a source scan, like `SoftDependencyTest`.
  - `snownee.jade` only in `compat/DAJade*.java`, `rift/compat/RiftJade.java`, `riftcharge/ChargeJade.java` and
    `sensor/SensorJade.java`.
  - `dan200.computercraft` only in `compat/DAComputers.java` and `*/Peripheral*.java`. `Peripheral*` is named only in
    `DAComputers`, and every `DAComputers.` call follows an `isLoaded("computercraft")`.
  - `dev.ftb` only in `ward/WardFtb.java` and `rift/RiftTeams.java`, inside their `Impl` classes.
  - No `top.theillusivec4` (Curios) anywhere.
- `src/test/java/dev/restjack/draconicascension/LangKeysTest.java`: every literal `"<kind>.draconicascension.<x>"` key in
  `src/main/java` (not ending in `.`) is in `en_us.json`. Known families are checked from a small table: the
  `tell(…, "key")` keys of `PedestalTile` / `TabletPortals`, and the `return "<err>"` codes of `TabletService`.
- **Tooltip numbers from the server** (see question 2): `dev/restjack/draconicascension/TuningSync.java`.
  - One play-to-client payload carries the pedestal, tablet and chaos crop tuning as JSON. It is sent at login and
    after the server's config reloads (`PedestalConfig.onConfig`, `CropConfig` on-load).
  - The client keeps the received copy, and `PedestalConfig.tuning()` / `tablet()` and `CropConfig.tuning()` return it
    on a client that is connected to a remote server. A disconnect drops it.
  - The pure JSON <-> Tuning code goes in `PedestalLogic` / `CropLogic`, with a round-trip unit test
    (`pedestal/TuningJsonTest.java`).
- **Chaos Seeds / Essence hint** (question 4): an `ItemTooltipEvent` listener in a new `chaoscrop/client/CropTooltips.java`,
  registered from the client block with MA loaded. It uses `ChaosCrop.isSeeds` (`ChaosCrop.java:188`) and an
  `isEssence` twin, so it names no MA type. Lang: `tooltip.draconicascension.chaos_seeds.how` ("Grows only over a powered
  Chaos Crux, or in an AgriTech planter with a Crux and a powered Chaos Feeder. Bone meal does nothing.") and
  `tooltip.draconicascension.chaos_essence.what` ("9 make a Small Chaos Fragment").

**Change**
- **Scythe guide note:** `guide/equipment/scythe.md:20` moves into "## Looting modules" and is reworded so it no longer
  reads as if the scythe can't be crafted. Same in `entries/equipment/scythe.json` page 0: retitle it and move the
  sentence to the Looting text page.
- **Patchouli fusion pages:** add three `draconicevolution:fusion` pages each to `entries/equipment/dislocator_pedestal.json`
  and `dislocator_tablet.json`, copying the shape of `scythe.json` pages 10-13. Fill them from
  `recipe/pedestal/*` and `recipe/tablet/*` (catalyst, ingredients, injector tier, OP: pedestal 16M / 128M / 1,024M,
  tablet 8M / 32M / 128M). "see JEI" goes. Extend `ScytheFilesTest`'s style into a small `PedestalFilesTest`: each
  Patchouli page shows all four results.
- **Pedestal renderer LOD** (question 5): `pedestal/client/PedestalRenderer.java`. Add `getViewDistance()` 64 (as today,
  made explicit). Past 24 blocks, skip the floor ring, runes and markers, and draw only the orb and beams. The shape
  export path (`PedestalShapes`) always draws everything.
- **Planter dirty flag:** `chaoscrop/agritech/PlanterHooks.java:121` calls `setChanged()` only when `PlanterState`
  actually changed (a counted tick, a new cycle). The undo-tick branch must still save, so that case is kept.
- **Pedestal Portal Jade line** (question 6): in `compat/DAJadePedestal.java`, register for `PedestalPortalTile` (lead and
  plain cells look up the lead). One line: "To <point name>", plus "loading" / "open". Server data comes from
  the pedestal's `Open` entry or the tablet's `TPortal`. Lang `jade.draconicascension.dislocator_pedestal.portal_to`,
  `.portal_loading`, `.portal_open`.
- **`docs/FEATURES.md` rows 49, 54, 55, 57:** set the points the repo now shows: 9 = Y for pedestal, tablet and scythe;
  3 = Y for pedestal and scythe, and for the crux if question 1 goes that way. Leave 1, 2, 5, 6, 7 and 10 as "?" until
  Eli checks. Point 4's Quest and Wiki columns belong to job 16.

**Not changed**
- Config types stay as they are (moving COMMON to SERVER would move files and lose customised values).
- The pedestal item keeps its block-only model; see Eli's check P1.
- No "?" guide button on the gadget screens (none have one).

## Eli's in-game checks

The DA Test instance with the build from this job. For speed: `hoursPerShard = 0.25`, a Creative Power Source.

**Chaos crop**
1. Looks: the crux and feeder held, placed, in JEI and in the GUI. Do the DE textures read as final? (question 1)
2. Seeds and essence: the new tooltip lines show; MA's own lines are still there.
3. Many plants: 20 cruxes and 4 AgriTech planters growing. TPS stays at 20 and FPS shows no drop (F3 / `/neoforge tps`).
4. On a dedicated server, set `opPerTick` in the server's chaoscrop toml to a non-default value. The crux tooltip and
   the Jade "No power" line show the server's number.

**Pedestal**
1. Item held, on the ground and in the GUI: the stepped body shows. Is it OK without the orb?
2. Every page of the screen, the wheel, opening portals, Open all / Close all, Back, Tablet sync, pictures: one
   pass per tier.
3. Dedicated server: a second player opens and walks through a portal, sees the same panes and pictures, and the
   Team / Private / Public rules work. With a non-default `spots` in the server's pedestal toml, the tooltip shows the
   server's number.
4. Old world: a 1.7.0-1.7.3 save with placed pedestals of each tier, saved points and an open portal. Load it on this
   build: points, settings, stored OP and links are kept, and stray portal cells clear within a second.
5. Balance: the costs in the table below feel right for the pack.
6. Without the optional mods: start with Jade, CC: Tweaked, FTB Teams + Chunks and Curios removed (one at a time, or
   all). The game loads and a pedestal opens a portal.
7. Performance: 10 pedestals in one room, all with portals open. FPS with and without them; walk 30 blocks away
   and the floor rings stop drawing.
8. Jade on a portal pane: the "To <point>" line shows.

**Tablet**
1. Icon in the hand, the hotbar, the Curio slot and JEI. Is the first-pass icon final? (question 3)
2. Every page, the hotkeys, the quick wheel, recall home (Draconic) and the party portal (Chaotic), once per tier.
3. Dedicated server: open, walk through and close; the party portal with a teammate. With non-default `activePoints`
   in the server's toml, the tooltip shows the server's number.
4. Old world: a 1.7.x save with tablets in inventories and Curio slots. Points, charge and settings are kept.
5. Without Curios: the game loads, and the tablet works held.
6. Balance: charge 2M / 8M / 32M / 128M and the open cost per trip.

**Scythe**
1. Held in first and third person, on the ground, in the GUI and in JEI, all four tiers: the Rift Edge runes animate
   and glow in the dark.
2. The sweep: arc and reach per tier; players, pets, villagers and named mobs are left alone; it stops at 0 OP; the
   Sweep Radius slider works.
3. Dedicated server: a changed arc in `serverconfig/draconicascension-scythe.toml` shows in the client's tooltip
   (synced).
4. Old world: 1.7.0/1.7.1 scythes (flat model) load with their modules, OP and enchantments, now with the 3D model.
5. Balance: damage and arc against the pack's other AoE weapons; the fusion costs below.
6. Performance: a swing into a mob farm of 60+ mobs causes no hitch.

### Costs for the balance check (from `data/draconicascension/recipe/`)
| | Drake | Wyvern | Draconic | Chaotic |
|---|---|---|---|---|
| Pedestal | crafting: DE Pedestal, 2 Adv. Dislocators, 2 Draconium Cores, Draconium Block, 4 Infused Obsidian | fusion 16M: 2 Wyvern Cores, 2 Receptacles, 2 Ender Eyes | 128M: 2 Awakened Cores, 2 Awakened Blocks, 2 Adv. Dislocators | 1,024M: 2 Chaotic Cores, 4 Large Chaos Fragments |
| Tablet | crafting: 4 Draconium Ingots, Tinted Glass, 2 Draconium Cores, Adv. Dislocator, Ender Eye | 8M: 2 Wyvern Cores, 2 Wyvern Energy Cores | 32M: 2 Awakened Cores, 2 Draconic Energy Cores | 128M: 2 Chaotic Cores, 2 Chaotic Energy Cores, 2 Large Chaos Fragments |
| Scythe | fusion 2M: Netherite Hoe, Draconium Core, 4 Draconium Ingots | 8M: Wyvern Energy Core, 2 Relay Crystals, 2 Draconium Ingots | 32M: Wyvern Core, Draconic Energy Core, 2 Awakened Ingots, 4 Netherite Ingots | 128M: Chaotic Core, Chaotic Energy Core, 6 Awakened Ingots |

Pedestal use (defaults, `PedestalLogic.java:39-45`): 50,000 OP to open plus 25 OP a block, x4 to another dimension,
and 20,000 OP/t to hold a portal open. The buffer holds 10M.

## Open questions for Eli (recommended answer first)

1. **Chaos Crux / Feeder art:** are DE's textures by reference final? **Recommended: yes, final.** They are meant to
   look like DE chaos blocks, no DE pixels ship, and they follow DE's own art. Mark point 3 = Y after check C1. (Option:
   draw DA versions with the art scripts, a small extra job.)
2. **Tooltip numbers on servers** (COMMON config is not synced): **Recommended: add the small `TuningSync` payload for the
   pedestal, tablet and chaos crop**, so tooltips and the Jade line show the server's numbers. Keep the config files where
   they are. (Option: leave it, and say in the guide that tooltips show the player's own config.) Rift, Solar and
   Celestial have the same issue; they are out of scope here.
3. **Tablet icon:** is the job 07 first-pass 16x16 icon final? **Recommended: yes, keep it.** It already uses the
   Riftglass palette (tier rim, purple swirl). Mark it Y after check T1, and redesign only if Eli dislikes it in game.
4. **Chaos Seeds / Essence tooltip lines:** **Recommended: add them** (two lang keys and a client listener, no MA types),
   so a player knows the seeds need a powered crux.
5. **Pedestal renderer LOD:** **Recommended: yes.** Draw only the orb and beams past 24 blocks. It's cheap, and it keeps
   the quad count down with many pedestals in view.
6. **Jade line on the portal panes:** **Recommended: yes, one line** ("To <point>" and loading / open). Skip it if the
   lead cell can't reach the point name without new syncing.
7. **Point 6 (old worlds) for pedestal, tablet and scythe:** the repo shows no format change since 1.7.0. **Recommended:
   leave "?" until Eli loads a 1.7.x save** (checks P4, T4, S4), as FEATURES.md says for in-game points.
8. **`site/` on `main` is an old copy of the wiki** (the live one is `gh-pages`). **Recommended: leave it to job 16 / the
   hub** (out of scope here).

## Size

Medium. About 10 files changed and 6 added: three tests, `TuningSync` with its tests, the tooltip listener, the renderer
LOD, the Jade line, two Patchouli entries, two guide notes, the lang lines and FEATURES.md. Roughly 600-800 lines
including JSON. One build session.

## FEATURES.md percentages (with job 16's quests landed)

| Key | Now | After this build | After Eli's checks pass |
|---|---|---|---|
| `chaosCrop` | 80 | 90 (left: 1, 3, 10 in game) | 100 |
| `pedestal` | 80 | 85 (left: 1, 2, 5, 6, 7, 10) | 100 |
| `tablet` | 80 | 85 (left: 1, 2, 3, 5, 6, 7, 10) | 100 |
| `scythe` | 80 | 85 (left: 1, 2, 5, 6, 7, 10) | 100 |

Job 16 owns the wiki column (point 4). If its wiki pages haven't landed, point 4 stays open for all four.
