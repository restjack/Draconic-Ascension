# Job 21: Draconic Ascension audit fixes (everything outside the Rift Vault)

Asked by the hub on 2026-12-04. Eli approved fixing all of it (2026-12-04). Queue it after job 20 and job 19 run 2d.

**Size:** large.
**Start from:** `main` after 1.7.4 (`9e75e91` or later).
**New branch:** `fix/da-audit-2026-12-04`.

**Step 1 is a short plan:**
- the fix chosen for each item where options are given;
- anything you would skip or judge intended;
- the run split. Suggested runs:
  - run 1: High plus Medium server items;
  - run 2: client FPS (R1-R3);
  - run 3: the Lows.

**Source:** the hub audit, five read-only Fable reviews of `feat/rift-vault` at `4957612`.
- Line numbers are from that commit. Outside `vault/`, main should match.
- Paths are under `src/main/java/dev/restjack/draconicascension/`.
- "Verified" means the hub re-read the code.
- Brandon's Core tile packets already require the open screen plus the `stillValid` range.

## High

- **H1: Chaos Seeds in Mystical Automation's Farmer** (`chaoscrop/ma/DAMysticalPlugin.java:38-54`).
  - Mystical Automation (MysticalAutomation-26.1.2-2.0.8, which is in the pack) builds a Farmer recipe for every registered MA
    crop. It does this via `DynamicRecipeManager.onRecipeManagerLoading` -> `createResourceSeedRecipe`.
  - The pack has `[Machines.Farmer] dynamicMysticalAgricultureRecipes = true`.
  - The chaos crop is a RESOURCE crop, so the Farmer makes free Chaos Essence: no OP cost, no Crux timer, no AgriTech cap.
  - **Fix:** at recipe load, remove any `mysticalautomation:farmer` recipe whose input is Chaos Seeds. Use Cucumber's
    `RecipeManagerLoadingEvent` or a hook that runs after MA's, soft-dependent on MA.
  - **Test:** no recipe other than ours outputs Chaos Essence. Eli will confirm it in JEI.
- **H2: Mob Grinder XP-levels server hang.** Verified. (`grinder/MobGrinderTile.java:499-505`, `GrinderLogic.java:151-173`)
  - `levels` from the client goes to `takeLevels` -> `totalXp(level + n)`, which loops `level + n` times.
  - **Fix:**
    - clamp `levels` to 0..10,000;
    - make `totalXp` closed-form (the vanilla XP formula);
    - check `storeLevels` too.
  - Add a test.

## Medium (server)

- **M1: The return portal bypasses origin access.** Verified.
  - Code: `pedestal/PedestalTile.java:492-516` `openReturn`, `:744-757` `twoWay`, `:828-843` `entered`.
  - Walking through the return portal checks only the far pedestal's `mayUse`. It skips the origin's access, FTB claims and
    ward teleport locks: the `ret` path skips `PedestalTravel.blocked`.
  - **Fix:** in `entered`, for `o.ret`, also require the origin's `mayUse(player)`, and run `PedestalTravel.blocked(...)` for
    each walker.
- **M2: The magnet ignores claims when its owner says so.** Verified.
  - Code: `riftmagnet/MagnetTile.java:287-288`, the toggle at `:511`, `gadget/GadgetConfig.java:62`.
  - The server config is the authority. When it is on, always enforce claims: drop the per-magnet switch, or make it op-only.
  - A magnet with `owner == null` is forbidden in any claimed or warded chunk.
- **M3: Channel stores skip reach, the cross-dimension rule and fees.**
  - Code: `rift/RiftLogic.java:255-263, 322-333`, `RiftEngine.java:235, 431-432`.
  - **Fix:** give the store an end (position + tier). Run `reaches` and `feePct` on the fill and drain legs, and in `draw()`.
- **M4: The claim check runs on only about 1 in 20 crystals.** Verified.
  - Code: `rift/RiftCrystalTile.java:343-346, 510`.
  - `second()` always runs with `timer == 0`, so `gameTime % 100 == timer` only fires for phase-0 crystals. `forbidden` is
    not saved.
  - **Fix:** use a per-tile counter (every 5th `second()`). Save `forbidden`, or recompute it on load.
- **M5: Cooldown-free Guardian** (`respawn/GuardianRespawn.java:152-161`, `findCentre` / `islandBelow`).
  - With separation 2000 and a pregenerated End, many grid points have no island. One block below any grid point is
    accepted, and an unrecorded centre has `brokenAt = 0`.
  - **Fix:**
    - accept the grid fallback only with real island evidence, and/or record the centre with `brokenAt = now` when a ritual
      finishes;
    - consider a cooldown per dimension or per team;
    - also start the cooldown if a Chaos Crystal disappears without a break or explosion event.
- **M6: Ward worldgen-thread race.**
  - Code: `ward/WardEvents.java:36, 66-88`, `WardIndex`, `WardCrystalTile.java:447-451`.
  - `CHUNK_GENERATION` spawn events fire off the server thread and touch maps that are server-thread-only.
  - **Fix:** return early unless `server.isSameThread()`, or drop `CHUNK_GENERATION`.
- **M7: Uncapped pedestal chunk loading.**
  - Code: `pedestal/PedestalTile.java:404, 727-735`, `PedestalTickets.java`, `PeripheralPedestal.java`.
  - **Fix:** a server-wide (and per-owner) cap like the wards' `maxLoadedChunksServer`, and/or non-ticking chunks after
    arrival.
- **M8: The idle Fusion Conductor rescans** (`fusion/TileFusionConductor.java:406, 422-462`).
  - **Fix:** re-plan only when an input or neighbour changes (a dirty flag), or back off to 100 ticks after "no recipe" or
    "missing".
- **M9: The Field Crystal rescans every block entity each second.**
  - Code: `fieldcrystal/FieldCrystalTile.java:316-360`, `receiver()` at 368-378.
  - **Fix:** remember non-receivers, or use `BlockCapabilityCache`. Call `setChanged()` only when the targets changed.

## Client frame rate

- **R1: Per-frame geometry rebuilds, and no LOD.** Affected:
  - `fieldcrystal/client/FieldCrystalRenderer.java:54-56`;
  - `catalyst/client/CatalystRenderer.java:61-63` (the view distance of 160 applies to the model too);
  - `gadget/client/CoreRenderer.java:184-186` (the core model is emitted twice, at 204-225);
  - `rift/client/RiftRenderer.java:45-47` and `RiftModel.java:135-156` (a Vector3f allocated per face);
  - `ward/client/WardRenderer.java:39-53` (`WardModel.dome()` builds a new array);
  - `fusion/RenderTileFusionConductor.java:78-95`.

  **Fix:**
  - cache static geometry, and animate through the pose;
  - reuse scratch vectors;
  - drop animated parts past about 32-48 blocks;
  - draw the Catalyst model only within 64 blocks.
- **R2: The Catalyst overlay copies all its lines every frame** (`catalyst/client/CatalystRenderer.java:89-109`, up to
  about 11k lines).
  - **Fix:** submit the cached static arrays directly, with the dashes in a second, small array.
  - Consider a line cap or auto-off.
- **R3: Field Crystal arcs vanish above 32 machines** (`FieldCrystalRenderer.java:65`).
  - **Fix:** draw the nearest 32.

## Low

### Access and grief
- **L1:** the Channel Manager can move another owner's crystal (`rift/RiftUi.java:33-37, 348-362`).
  - Allow join, create and leave only via `RiftTeams.mayEdit(owner, p)`.
  - Managers keep settings and the remote on/off.
- **L2:** wards keep chunks that another team later claims (`ward/WardCrystalTile.java:785-831, 365-385, 928-940`).
  - With `respectClaims` on, drop those chunks in `second()` (every N seconds) and on load.
- **L3:** Celestial lock and speed changes (`celestial/CelestialTile.java:545-566, 445-449`).
  - Always `LOG.info` the player and position.
  - Consider a mandatory notice for lock and speed changes.
- **L4:** the generator mode and the grinder settings and filter have no owner check beyond Brandon's Core's gate
  (`generator/CompactGeneratorTile.java:375`, `grinder/MobGrinderTile.java:101-104, 143`).
  - Add an owner/team check.
- **L5:** Dismantle (`Dismantle.java:41-58`).
  - Return early if `getDestroySpeed < 0` or the block is out of reach.
  - Check that Brandon's Core blocks with `saveToItem` keep their data through the Dismantle drop path.
- **L6:** information leaks to other players.
  - Catalyst "get" (`catalyst/CatalystNet.java:847-867`, `CatalystTile.java:137-147`): one reply per player per about 10
    ticks. Decide whether non-team players may see positions.
  - Charger "get" (`riftcharge/ChargeNet.java:84-90`, `ChargerTile.java:521-535`, `rc_cards` in the sync tag at :726) shows
    the paired players to anyone in range. Make it owner/team only.
  - Flow history is sent to non-viewers (`RiftUi.java:243-244`).
- **L7:** per-player rate limits for requests:
  - ward "map": about 12k samples, up to 400 KB (`ward/WardNet.java`, `WardMap.colours`);
  - gadget, field and catalyst requests;
  - for example 5 ticks, and 40 for the map.
- **L8:** ward "opt" accepts `Integer.MIN_VALUE` (`WardCrystalTile.java:838-846`). Require `f > 0`.

### Server tick
- **L10:** a starved magnet plans the channel every tick (`MagnetTile.java:181-186`). Back off 10-20 ticks after a draw of 0.
- **L11:** link-card players get a full inventory and Curios scan every tick (`riftcharge/ChargeService.java:192-204,
  291-301`).
  - Cache "nothing needs power" for 1 s.
  - `ChargerTile.covers()` allocates on every call (:144, 160-164).
- **L12:** tick-time allocations in the rift code.
  - `RiftCrystalTile.end()` builds the dimension string every tick (:172-175). Cache it.
  - `RiftEngine.loaded()` / `node()` copy member sets on every call (:100-119). That makes `peers()` and the network page
    O(n^2). Avoid the copies.
- **L13:** the ward spawn hook builds `ENTITY_TYPE.getKey(type).toString()` on every spawn attempt
  (`WardCrystalTile.java:442-451`).
  - Store a `Set<EntityType<?>>`, and skip the check when the list mode is OFF.
- **L14:** the Jade Summoning Crystal status scans about 4k blocks per request (`compat/DAJadeSummoning.java:44` ->
  `GuardianRespawn.status()` / `scanArms`). Cache it per centre for about 20 ticks.
- **L15:** the `RiftEngine` work-limit break skips `second()` for the remaining channels (:164-173). Track the last second
  per channel.

### Logic
- **L16:** Celestial cooldowns (`celestial/CelestialData.java`, `CelestialTile.java:329-335, 359-372`).
  - `lastRun[]` is not saved.
  - The cooldown is stamped at the finish, so a second manipulator can start mid-warp.
  - **Fix:** save it, and stamp it at the start.
  - Also reset a stale `speedHolder` clock rate on server start (:260-310).
- **L17:** closing a LOADING portal keeps `o.paid` (`PedestalTile.java:433-468`, `:1557-1560`).
  - Refund it in `close()`, and refund before saving on chunk unload.
- **L18:** a pedestal right-click puts any energy item in the capacitor slot (`PedestalTile.java:1043-1064`).
  - Use the same TOOL/WEAPON/EQUIPPABLE exclusion as `capacitorIn` (:1490-1494).
- **L19:** pedestal landings.
  - Held portals never re-check the landing (`PedestalTile.java:711, 869-872`).
  - The landing search can leave the checked chunk (`PedestalTravel.java:66-81, 113-117`).
  - **Fix:** re-check every few seconds or at travel, and run `blocked()` on the final landing.
- **L20:** a Drake crystal can never pay for chunk loading (`RiftCrystalTile.java:582-585`, `RiftLogic.java:79-82, 95`).
  - Pay per tick, or refuse the toggle with a message.
- **L21:** generator refuel loses the remainders of stacked fuel (`CompactGeneratorTile.java:309-313`).
- **L22:** the ward chunk ticket is kept while the ward is DOWN or OFF (`WardCrystalTile.java:400-410`).
  - Release it after N minutes, unless that is intended.
- **L23:** charge slots don't check for a stack count of 1 (`riftcharge/RiftItemSlots.java:40-48`,
  `ChargerTile.java:361-369`).
- **L24:** small items.
  - An admin transfer records the old owner under the admin's name (`RiftUi.java:585`).
  - A deliberate break sends a "member offline" alert (`RiftCrystalTile.java:646-653`).
  - The charger name is not cleaned of the section sign (`ChargerTile.java:547-549`). `RiftLogic.cleanName` already exists.
  - `st[0] * 100` can overflow (`RiftDeviceTile.java:104`).
  - `draw()` plus the engine can take 2x the rate per tick (`RiftEngine.java:413-449`).

### Data safety
- **L25:** Soulbound (`soulbound/Soulbound.java:196`).
  - If death is cancelled after our LOWEST listener, the pieces stay in `soulbound_kept` until the next respawn. Return them
    on the next tick if the player is alive.
  - Decode the kept list leniently (:115).
- **L26:** Retrogen and markers.
  - A failed KubeJS import is re-read every tick (`Retrogen.java:168-190`). Use a per-run failed flag.
  - `Markers` calls `Integer.parseInt` on non-hex text, which throws (`Markers.java:13, 28`). Validate or catch.
- **L27:** unbounded saved data.
  - Channel roles are uncapped (`RiftUi.java:554-573`). Cap them at about 256.
  - Pedestal data never prunes broken pedestals, and `maxPoints` defaults to unlimited (`pedestal/PedestalData.java`).
    Prune after N days, and default to about 500.
- **L28:** `RiftTickets` keeps saved tickets despite the comment (:30-34), and the `HELD` static is never cleared (:42).

### Client and memory
- **L29:** clear these on `ClientPlayerNetworkEvent.LoggingOut`:
  - `CatalystRenderer.CACHE` (:81)
  - `CatalystClient.LATEST`
  - `FieldHighlight.MARKS` (:45)
  - `RiftBeamFX.BEAMS` (:90)
- **L30:** server-to-client JSON handlers have no try/catch (`gadget/client/GadgetClient.java:21-24`,
  `fieldcrystal/client/FieldCrystalClient.java:32-35`, `catalyst/client/CatalystClient.java:46-51`).
- **L31:** `PictureCapture.grabbing` is never reset (`picture/client/PictureCapture.java:127-130`). Writes to
  `index.json.tmp` can run at the same time (`PictureStore.java:118-130`).
- **L32:** `FieldCrystalTile.screenState()` reads machine handles that may have been removed (:446-456, via
  `CatalystWalk.field()`). Skip `isRemoved()`.

### Public jar and maintainability
- **L33:** the Installer (`Installer.java:23, 64, 74`) runs on every start with no switch. It:
  - forces `chaosIslandSeparation = 2000`;
  - overwrites the quest chapters;
  - renames KubeJS scripts.

  **Fix:**
  - gate it behind a flag or property that is on only for our pack, keep our pack working, and say how the pack sets the
    flag;
  - fix the stale "before Draconic" javadoc.
- **L34:** add a test that every `Renames` target lives in a register that calls `aliasRenamed`, including block entities
  and data components.
- **L35:** consolidate duplication where it is cheap. Skip any of it that is risky.
  - `line()` appears 4 times: `FieldCrystalRenderer`, `CatalystRenderer`, `FieldHighlight`, `LookGeo.lineBox`.
  - There are three JSON Up/Down handlers: `FieldNet`, `CatalystNet`, `GadgetNet`.
  - `send(pos, msg)` appears 3 times.
  - Move the Field Crystal and Catalyst screens onto the `GadgetScreen` shell.
  - `PedestalBase` has one-line wrappers.

## Done means

- All of the above are done. Say which, if any, you judged intended and left.
- `bash ./gradlew build --no-daemon` passes.
- Tests for at least H1, H2, M1, M4 and L8.
- Version 1.7.5, or 1.8.0 if the claim and portal changes warrant it.
- `docs/FEATURES.md` notes wherever behaviour changed: magnet claims, return portals, the Guardian cooldown, the pedestal
  chunk cap.
- Push only `fix/da-audit-2026-12-04`.
- The report is in the `docs/BUILDER.md` format, with "What to test" for Eli (in DA Test):
  - JEI's Farmer has no Chaos Seeds;
  - a return portal into a private pedestal is refused;
  - a magnet at a claim edge;
  - a Guardian at an empty grid point is refused;
  - the pedestal chunk cap;
  - FPS near 20+ crystals;
  - the Catalyst overlay.
