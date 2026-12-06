## Job 21, step 1 plan (read-only; checkout /work/da-audit at c7843e8, branch fix/da-audit-2026-12-04)

**Drift check:** `git diff c7843e8 4957612` outside `vault/` touches only DraconicAscension.java, Features.java, DAJade*.java, DAJei.java and ScreenExport.java. None of the files the brief cites changed, so the line numbers hold, with these exceptions where the brief's numbers are wrong (wrong in the brief itself, not drift):
- CatalystNet "847-867" is really `catalyst/CatalystNet.java:46-66`; the file has only 68 lines.
- CoreRenderer "184-186 / 204-225" is really `gadget/client/CoreRenderer.java:77-79` (extract) and `:83-118` (emitCore). The file has 152 lines at both commits.
- RiftModel "135-156" is really `:131-139` and `:173-175`.
- RiftBeamFX `BEAMS` is at `:109`, not `:90`.

Paths below are under `src/main/java/dev/restjack/draconicascension/`.

**Mystical Automation jar: missing.** It is not in /work, /config or libs. The plan below does not need it: Cucumber 9.0.8 and the NeoForge and MC sources (in /config/.gradle and Draconic-Ascension/build/moddev) were enough.

## High
- **H1: holds.** `chaoscrop/ma/DAMysticalPlugin.java:30-35` turns off only MA's seed crafting, infusion and reprocessing recipes. Nothing touches MA's Farmer recipes.
  - Cucumber's `RecipeManagerLoadingEvent` can't remove recipes. Its `recipes` list is private, there is only `addRecipe`, and each fire hands out a fresh list (RecipeHelper bytecode).
  - **Fix:** a NeoForge `AddServerReloadListenersEvent` listener (game bus), id `draconicascension:chaos_recipe_filter`, with `addDependency(VanillaServerListeners.RECIPES, ours)`.
    - Its apply runs after `RecipeManager.apply`. That is after all of Cucumber's dynamic recipes, because they are added inside `RecipeManager.prepare`, and before `MinecraftServer` calls `finalizeRecipeLoading`.
    - It filters `getRecipes()`, then swaps the private `RecipeManager.recipes` field (`RecipeMap`, line 59) for `RecipeMap.create(kept)` by reflection. MC 26.1 is unobfuscated, so the field name is stable. Log and do nothing if reflection fails.
    - It needs no MA classes, so no soft-dependency code at all.
  - **Removal rule:** remove a recipe whose id namespace is not `draconicascension` if it:
    - mentions `mysticalagriculture:chaos_seeds` anywhere, or
    - has `mysticalagriculture:chaos_essence` under an output-like key (`result`, `results`, `output`, `outputs`, `drops`).
  - Recipes are read by encoding them with `Recipe.CODEC` + `JsonOps`. If encoding fails, fall back to the type id `mysticalautomation:farmer` and log a warning. Log each removed id at INFO. This also catches any AgriTech or other dynamic copy.
- **H2: holds.** `grinder/MobGrinderTile.java:499-512` reads the raw int. `GrinderLogic.java:151-155` loops, and `:170-171` can overflow at `level + n`.
  - **Fix:**
    - clamp `levels` to 0..10,000 in the tile;
    - make `totalXp` closed-form in long: L ≤ 16: `L²+6L`; 17-31: `(5L²-81L+720)/2`; 32+: `(9L²-325L+4440)/2`;
    - make `levelOf` its closed-form inverse, or a binary search;
    - `storeLevels` (`:179-183`) already clamps `target` at 0 and needs only the clamp.

## Medium
- **M1: holds.** `pedestal/PedestalTile.java:492-516` (a return `Open` does not record its origin pedestal), `:744-757`, and `:828-843` (only `mayUse` on this pedestal).
  - **Fix:**
    - store `originLevel` and `originPos` on a return `Open`; `twoWay` passes `worldPosition`;
    - in `entered`, for `o.ret`, refuse unless the origin tile is loaded and its `mayUse(uuid)` holds;
    - in `travel()` (`:858+`), run `PedestalTravel.blocked(o.dest, o.landing, walker, claims, wards)` for each walker. Mobs use `o.opener`.
- **M2: holds.** `riftmagnet/MagnetTile.java:287-288` and `:511`, `gadget/GadgetConfig.java:62`.
  - **Decision: drop the per-magnet switch.** The config key becomes `respectClaims` ("always enforced"). The old "claims" NBT is read and ignored, and the screen shows a status line instead of the toggle.
  - When `owner == null`, any claimed chunk, or any chunk with an active ward, is forbidden.
- **M3: holds.** `rift/RiftLogic.java:239-266` and `:321-333`: the store leg uses `fees.flat(k.end,k.end)` with no `reaches`. `RiftEngine.java:221-235` and `:413-449`: in `draw()`, `storePct` is computed sink-to-sink.
  - **Fix:**
    - `RiftStore` gets `RiftLogic.End storeEnd()`. Compact Core: its own position and dimension, with the core tier mapped to the Rift tier.
    - `plan()` takes `List<Store(id, end, have, room)>` in place of `storeHave`, `storeRoom` and `storePct`.
    - Drain leg: per store, `reaches(store, sink)` and `feePct(store, sink)`.
    - Fill leg: for each source, only to reachable stores, with the fee per pair.
    - `draw()` uses the same `Store` list against `endOf(access)`.
    - Update `RiftLogicTest` and `RiftChannelTest`. The vault branch uses neither `RiftStore` nor `plan()`.
- **M4: holds.** `rift/RiftCrystalTile.java:343-346` resets `timer` to 0 before `second()`, so the check at `:510` fires only for phase-0 crystals. `forbidden` is not saved (`:63`).
  - **Fix:** a `claimCheck` counter. Check on every 5th `second()`, and on the first one after load, because the counter starts at 0. That is the recompute-on-load option; don't save the flag.
- **M5: holds.** `respawn/GuardianRespawn.java:151-167`: `islandBelow` accepts any non-air block, and `status()` at `:208-210` reads `brokenAt = 0` for an unrecorded centre.
  - **Design:**
    1. The grid fallback needs real island evidence: about 81 sampled columns within 32 blocks, 60 deep, with at least 12 holding END_STONE (DE's `ChaosIslandFeature` builds the island from end stone).
    2. An unrecorded but valid centre with no crystal is recorded "first seen" with `brokenAt = now` and goes to COOLDOWN. This also covers a crystal that vanished without a break or explosion event.
    3. `finish()` (`:285-300`) sets `island.brokenAt = now`, so a recorded island whose crystal later vanishes is already on cooldown.
  - **Skip** a per-dimension or per-team cooldown. Cooldowns are per island by design, and (1) and (2) close the exploit.
- **M6: holds.** `ward/WardEvents.java:37-38` and `:66-88`.
  - **Fix:** in `positionCheck` and `finalizeSpawn`, return early unless `level.getServer().isSameThread()`. Keep the `CHUNK_GENERATION` mapping.
- **M7: holds.** `pedestal/PedestalTile.java:404` creates a ticket per opening with no cap. Hold mode (`:727-735`) keeps it forever. `PedestalTickets.java` has no accounting.
  - **Fix:** `PedestalTickets` counts chunks per opener and server-wide, lingering tickets included.
  - **Caps (new config keys):** `maxLoadedChunksServer = 256`, `maxLoadedChunksPerPlayer = 36` (4 portals at the default radius 1, 3x3 each).
  - Over the cap, the open is refused with `chunk_cap`. That covers CC (`PeripheralPedestal`) too, since it goes through the same open path. Owner = opener, else the pedestal owner.
  - **Skip** non-ticking chunks after arrival.
- **M8: holds.** `fusion/TileFusionConductor.java:216-231` calls `tryStart` every 10 ticks, which rescans every recipe and runs `updateInjectors` (`:406`).
  - **Fix:** after no recipe, missing, injectors or foreign, set `cooldown = 100`. Reset it to 0 when an input slot changes, the recipe lock changes, or a neighbour changes.
- **M9: holds.** `fieldcrystal/FieldCrystalTile.java:315-360`, and `setChanged()` is unconditional at `:359`.
  - **Fix:** cache non-receivers as `Map<Long, BlockEntity>`, re-probing when the block entity instance changes, and clear the cache every 30 s. Call `setChanged()` only inside the `!Arrays.equals(now, targets)` branch.

## Client FPS
- **R1: holds** (lines as corrected above).
  - Cache static geometry per tier and state, and animate through the pose.
  - Reuse scratch `Vector3f`s in RiftModel.
  - Reuse one rotated buffer in `WardModel.dome()`.
  - Past 40 blocks, drop animated parts: arcs, beams, the shell.
  - Draw the Catalyst model only within 64 blocks.
  - CoreRenderer "emitted twice" is the inner sphere plus the swirl shell. That is **intended** (DE's core look), so only LOD it: no shell past 32 blocks.
- **R2: holds.** `catalyst/client/CatalystRenderer.java:89-109` copies the static arrays every frame.
  - **Fix:** submit `k.stat` directly, with the dashes in a small second array.
  - Line cap: 4,000 static lines. Above that, draw the nearest only and show a status note.
- **R3: holds.** `FieldCrystalRenderer.java:26` and `:65` (`ARC_LIMIT = 32`).
  - **Fix:** sort targets by distance and draw the nearest 32.

## Low
Each item holds on main, at the brief's lines unless noted.

**Access and grief**
- **L1** (`RiftUi.java:33-37`, `:348-362`): join, create and leave need `RiftTeams.mayEdit(owner, p)`. Managers keep settings and remote on/off.
- **L2** (`WardCrystalTile.java:365-385`, `:785-831`, `:928-940`): with `respectClaims` on, drop `otherClaim` chunks from `warded` and `loaded` every 30 s, and on the first `second()` after load.
- **L3** (`CelestialTile.java:545-562`, `:445-449`): always `LOG.info` the player, position, dimension and value. Lock and speed changes broadcast whatever the block's notice toggle says; the toggle still governs the other notices.
- **L4:** neither tile has an owner. Grinder `:101-104` are CLIENT_CONTROL fields and `:143` is the filter; generator is `:375`.
  - Add `owner` (set on placement, saved; the first editor claims an unowned one, like the magnet).
  - Gate with `RiftTeams.mayEdit`, moving those fields from CLIENT_CONTROL to explicit packets.
  - Extra I'd include: gate XP take and store too, or neighbours can drain the tank.
- **L5** (`Dismantle.java:41-58`): return early if `getDestroySpeed < 0` (this matters: `PedestalPortalBlock` is in our namespace) or if `!player.canInteractWithBlock(pos, 1)`.
  - Possible data loss: `BlockBCore.playerDestroy` writes `IDataRetainingTile.writeToItemStack`, but Dismantle skips it and uses `Block.getDrops`. The loot tables use `copy_components`, so it is unclear whether the data survives.
  - The run must check this. If the data is lost, mirror BC's `saveToItem` stack-building for `saveToItem()` tiles.
- **L6 visibility rule:** the owner, their team or an op get the full data. Everyone else gets status and counts only: no coordinates, no names, no overlay.
  - Catalyst "get" (`CatalystNet:46-66`): apply the rule, plus the per-player rate limit from L7.
  - Charger: cards only to owner, team or op. Strip `rc_cards` and the owner from the update tag via a `getUpdateTag` override. `:726` also syncs the card `code`.
  - Flow history: send `hin` and `hout` only when `seeAll` (`RiftUi.java:243-244`).
- **L7:** a new pure `NetRate` (per player and key, last game tick): "get" 5 ticks, ward "map" 40 ticks. Used by GadgetNet, FieldNet, CatalystNet and WardNet.
- **L8** (`WardCrystalTile.java:838-840`): `Integer.MIN_VALUE` passes `bitCount == 1`. Add a pure `WardLogic.validOpt(f)`: `f > 0 && bitCount == 1 && f <= OV_HEAT`.

**Server tick**
- **L10** (`MagnetTile.java:181-186`): after `draw() == 0`, set `nextDraw = now + 20`.
- **L11:**
  - per player, cache "nothing needs power" (`need == 0`) for 20 ticks;
  - `ChargerTile.covers()` (`:160-164`) allocates through `box()` (`:144`); cache the box and refresh it when radius or offset change.
- **L12:** cache the dimension string in `end()` (`RiftCrystalTile:172-175`). Iterate the `nodes` set directly in `node()` and `peers()` (`RiftEngine:100-119`); `loaded()` returns an unmodifiable view.
- **L13** (`WardCrystalTile:442-451`): keep a `Set<EntityType<?>>`, rebuilt when the list changes or loads. Skip the lookup when `listMode` is OFF.
- **L14:** cache `status()` per centre for 20 ticks (game time) for the Jade path.
- **L15** (`RiftEngine:164-173`): give each channel `lastSecondTick`, and run `second()` when `now - last >= 20`, whatever the work break skipped.

**Logic**
- **L16:**
  - save `lastRun[]` in `CelestialData` (it is game time);
  - stamp the cooldown at start in `run()` (`:359-372`), not at finish;
  - on `ServerStartedEvent`, if `appliedRate != 1`, reset the clock and clear `speedHolder`. A loaded holder reclaims it on its next tick.
- **L17:**
  - `close()` refunds `o.paid` when the portal was LOADING;
  - for chunk unload, `writeExtraNBT` saves the stored energy plus the pending LOADING `paid` amounts (the portals die on unload);
  - `onChunkUnloaded` (`:1557`) runs after the save, so a refund there would be lost.
- **L18** (`PedestalTile:1044`): a shared `capacitorOk(stack)` with the TOOL/WEAPON/EQUIPPABLE exclusion from `:1490-1494`.
- **L19:**
  - run `blocked()` on the final landing in the LOADING branch (`:707-711`);
  - at `travel()`, re-check the landing (open, floor) and re-search; if none is found, close with `no_landing`.
- **L20:** refuse the toggle with a message when `buffer(tier) < chunkLoadCost*20` (Drake: 8,192 < 100,000), via a pure `RiftLogic.canChunkLoad`.
- **L21** (`CompactGeneratorTile:309-313`): when `count > 1` and there is a remainder, put it in an empty fuel slot. If none is free, skip that slot.
- **L22:** release the own-chunk ticket after **10 minutes** in DOWN or OFF; it is taken again when the ward is back up. This is partly intended (it lets cable power revive the ward), so it is a timer rather than an immediate release. Pure: `WardLogic.keepOwnTicket`.
- **L23:** charge slots get slot limit 1, plus a `getCount() == 1` guard in `RiftItemSlots.charge` and in `ChargerTile:361`.
- **L24:**
  - capture the old `ownerName` before the transfer (`RiftUi:585`);
  - a broken crystal skips `wentOffline`: set the broken flag in `onBroken` before `unloaded()`;
  - clean the charger name with `RiftLogic.cleanName`;
  - overflow-safe `RiftLogic.belowPct(have, cap, pct)` for `RiftDeviceTile:104`;
  - 2x rate: `tickSent` is reset in the tile tick (`RiftCrystalTile:332`); stamp it with game time instead, so `draw()` and the engine share one budget per game tick.

**Data safety**
- **L25:** on a death we paid for, queue the player; next tick, if the player is alive and `KEPT` is not empty, return the pieces. Decode the list per entry and skip bad ones with a warning.
- **L26:** a static `importFailedThisRun` flag in Retrogen. `Markers.isSet`, `set` and `or` treat non-hex input as all zeros; `MarkersTest` exists.
- **L27:** a roles cap of 256 for new entries; `PedestalData.Entry.brokenAt` and `maxPoints` per the decisions below.
- **L28:** keeping saved tickets is **intended**. Dropping them would end chunk loading at every restart, since unloaded crystals never tick to ask again. Fix the javadoc (`:15-18`) and clear `HELD` on `ServerStoppedEvent`.

**Client**
- **L29:** add one `LoggingOut` listener in DAClient that clears the four maps.
- **L30:** wrap the three handlers in try/catch with `NetLog`.
- **L31:**
  - `reset()` also clears `grabbing`, plus a 200-tick timeout from `grabbedAt`;
  - `writeIndex` runs under a static lock.
- **L32:** filter out `m.tile.isRemoved()` in `screenState()` (`:446`).

**Public jar**
- **L33:** gate `run()` and `applyDraconicRuntime()` with a flag (mechanism below), and fix the javadoc at `:17`: mods.toml says `ordering="AFTER"`.
- **L34:** can be done without MC (method under Tests).
- **L35:**
  - Do: one `LineGeo.line()` for the four renderer copies; one `JsonNet` up/down helper and one `send` for FieldNet, CatalystNet and GadgetNet.
  - Skip: moving the Field Crystal and Catalyst screens onto `GadgetScreen` (UI churn, can't be checked here) and the `PedestalBase` wrappers (cosmetic).

## Decisions
- **H1:** `AddServerReloadListenersEvent` with a dependency on `VanillaServerListeners.RECIPES`. This is the only ordering guaranteed after MA. A LOWEST-priority Cucumber listener is not guaranteed, and it can't remove recipes anyway. The swap is done by reflection on `RecipeManager.recipes`. Alternative: an access transformer, which DA doesn't have today.
- **H1 test:** pull the rule into a pure `ChaosRecipeFilter.shouldRemove(recipeId, typeId, JsonElement)`, tested with Gson fixtures:
  - an MA farmer-like JSON (removed);
  - a foreign AgriTech `crop` with seeds and essence `drops` (removed);
  - our `draconicascension:chaos_crop/planter_chaos_seeds` (kept);
  - a foreign recipe that uses essence as an input (kept);
  - plus a resource scan in `ChaosCropFilesTest`: no recipe JSON in the repo outputs chaos essence except our listed ones.
  - The runtime INFO log of removed ids, and JEI, confirm it in game.
- **M2:** drop the switch; there is no op-only switch.
- **M5:** island evidence + "first seen" recording + `brokenAt = now` at ritual finish. No per-dimension or per-team cooldown.
- **M7:** 256 chunks server-wide, 36 per player. Both are config keys.
- **L6:** owner, team or op see everything; others get status and counts only.
- **L22:** release after 10 minutes in DOWN or OFF.
- **L27:** prune broken pedestals after 90 days. Old entries are stamped `brokenAt = now` on load. Pedestal `maxPoints` defaults to 500 (was 0 = unlimited); the tablet default stays.
- **L33:** use a NeoForge STARTUP config, `config/draconicascension-startup.toml`, key `packInstaller` (default false). STARTUP configs load when registered, so the constructor can read the key.
  - The pack ships that file with `packInstaller = true` in its config overrides.
  - Migration so the current pack keeps working before it ships the file: if the toml is missing and `config/draconicascension/backup/` or the installed quest chapter `config/ftbquests/quests/chapters/draconic_ascension.json5` exists, write it with `true` once.
- **Version: 1.8.0.** Player-visible rule changes: the magnet switch is gone, return portals check access, the Guardian cooldown changes, there is a chunk cap, and the installer is now opt-in.

## Tests
All pure classes, with no MC classes:
- **H1:** `ChaosRecipeFilterTest` plus the `ChaosCropFilesTest` scan.
- **H2:** in `GrinderLogicTest`:
  - closed-form `totalXp` equals the old loop for 0..20,000;
  - `levelOf(totalXp(L)) == L`;
  - `takeLevels(…, Integer.MAX_VALUE, …)` returns at once and doesn't overflow;
  - a clamp helper `GrinderLogic.clampLevels`.
- **M1:** `PedestalLogicTest`, for a pure `PedestalLogic.mayWalk(ret, farMayUse, originLoaded, originMayUse, blocked)`.
- **M4:** `RiftLogicTest`, for `RiftLogic.claimCheckDue(counter)`: across 100 seconds every phase gets 20 checks, and the first second after load always checks.
- **L8:** `WardLogicTest`, for `validOpt`: `MIN_VALUE`, 0, negatives, two bits and `> OV_HEAT` are refused; every single flag is accepted.
- **Extra:**
  - `MagnetLogicTest`: M2 forbidden rule, including owner null;
  - `RespawnLogicTest`: M5 evidence threshold and first-seen cooldown;
  - `PedestalLogicTest`: M7 cap maths, L27 prune;
  - `RiftLogicTest`: M3 store reach and fees, L20, L24 `belowPct`;
  - a `NetRateTest` for L7.
- **L34:** feasible without MC, as a source-scan test. Read every `src/main/java/**.java` as text and map each `DeferredRegister` field to its type (BLOCK, ITEM, BLOCK_ENTITY_TYPE, DATA_COMPONENT_TYPE). For each `Renames` target and old name:
  - find the register that registers it, either as a literal (`"rift_link_card"`) or as `TIER_NAMES[…] + "_family"` for the tiered `drake_*` names;
  - assert that the same file calls `aliasRenamed(THAT_REGISTER)`.
  - Today no BE or component id was ever renamed (I checked de573d4 and 0a6fbb9), so the test passes now and guards future renames. It is regex-based, so it is somewhat brittle.

## Run split
Each run builds and tests green on its own. Bump to 1.8.0 in run 1. Each run adds its own FEATURES.md notes. Run 4b writes the BUILDER.md report.

| Run | Items | Main files |
|---|---|---|
| 1 | H1, H2, M1, M2, M4, M6, M8, M9 + tests for H1, H2, M1, M4 | chaoscrop/ (new filter), GrinderLogic, MobGrinderTile, PedestalTile and PedestalTravel (enter/travel), MagnetTile, GadgetConfig, RiftCrystalTile, WardEvents, TileFusionConductor, FieldCrystalTile |
| 2 | M3, M5, M7 | RiftLogic.plan, RiftEngine, RiftStore, CompactCoreTile, GuardianRespawn, IslandStore, PedestalTickets, PedestalConfig, PedestalTile (open), lang |
| 3 | R1-R3 | client renderers and models only |
| 4a | L1, L2, L6, L7, L8, L10-L13, L15, L20, L22-L24, L27 (roles), L28 | RiftUi, RiftEngine, RiftCrystalTile, RiftLogic, Charger*, ChargeService, WardCrystalTile, Ward/Gadget/Field/CatalystNet, MagnetTile |
| 4b | L3-L5, L14, L16-L19, L21, L25, L26, L27 (pedestal), L29-L35 | Celestial*, grinder and generator, Dismantle, GuardianRespawn, PedestalTile, PedestalData, Soulbound, Retrogen, Markers, client caches, Installer, Renames test, L35 helpers |

**File overlap between runs** (they run in sequence, so this is about merge care, not conflicts):
- PedestalTile: runs 1, 2 and 4b. Run 1 edits `entered` and `travel`, run 2 the open path, run 4b `close`, the landing and the capacitor.
- RiftCrystalTile and RiftLogic: runs 1, 2 and 4a.
- RiftEngine: runs 2 and 4a.
- MagnetTile: runs 1 and 4a.
- GuardianRespawn: runs 2 and 4b.
- FieldCrystalTile: runs 1 and 4b. FieldCrystalRenderer and CatalystRenderer: runs 3 and 4b (L29, L35 `line()`).
- MobGrinderTile: runs 1 and 4b.
- `en_us.json`: every run.

## Risks
- **H1:** the filter depends on MA's recipe codec encoding to JSON (the type-id fallback covers a failure) and on the reflection field name. Follow-up: a recipe whose codec can't write it (about 1,000 in Eli's pack) is tried again without registry context, then by its recipe-book display, then by a bounded walk of its fields (`ChaosObjectScan`); the log line counts them and debug.log names each. In game, check the log line and JEI. With MA absent, the Farmer recipe shape is only assumed.
- **M3:** changes `plan()`'s signature, which is core Rift maths. Keep the old crystal-to-crystal results identical in the tests.
- **M5:** the island-evidence threshold may refuse genuinely small islands. Make the threshold a constant and log refusals.
- **M7:** a 36-chunk per-player cap can surprise hold-open users. It's a config key.
- **L4:** moving grinder fields off CLIENT_CONTROL touches the screen code.
- **L5:** the BC data path is unverified until the run reads the BC and loot code.
- **L33:** the pack must ship the startup toml; the migration heuristic is the fallback.
- **feat/rift-vault:** merges onto these files later. Its outside-vault diff is small: DAJade, DAJei, ScreenExport, Features.

## Skips and intended
- **Intended, fix the docs only:**
  - L28 kept tickets (persistence across restarts);
  - CoreRenderer's two emissions (inner sphere plus shell; LOD only).
- **Partly intended:**
  - L22: own-chunk ticket while DOWN (fixed with a 10-minute timer);
  - L16: `lastRun` was unsaved on purpose ("as DE's"), but the brief approves saving it.
- **Skip:**
  - M5 per-dimension or per-team cooldown;
  - M7 non-ticking chunks after arrival;
  - L35 screen migration onto `GadgetScreen`;
  - L35 `PedestalBase` wrappers.
- **Brief line numbers to correct:** CatalystNet, CoreRenderer, RiftModel and RiftBeamFX, as listed at the top.

### Critical files for implementation
- /work/da-audit/src/main/java/dev/restjack/draconicascension/chaoscrop/ChaosCrop.java (H1 listener registration; new `chaoscrop/ChaosRecipeFilter.java` beside it)
- /work/da-audit/src/main/java/dev/restjack/draconicascension/pedestal/PedestalTile.java
- /work/da-audit/src/main/java/dev/restjack/draconicascension/rift/RiftLogic.java and /work/da-audit/src/main/java/dev/restjack/draconicascension/rift/RiftEngine.java
- /work/da-audit/src/main/java/dev/restjack/draconicascension/respawn/GuardianRespawn.java
- /work/da-audit/src/main/java/dev/restjack/draconicascension/grinder/GrinderLogic.java
- /work/da-audit/src/main/java/dev/restjack/draconicascension/Installer.java
