# Job 20: Fix the fork audit findings (Draconic Evolution + Brandon's Core)

Asked by the hub on 2026-12-04. Eli approved fixing all 10 findings (2026-12-04).

**Repos:**
- restjack/Draconic-Evolution: start from `release/1.7.1`; new branch `fix/audit-2026-12-04`.
- restjack/BrandonsCore: new branch `release/port.5`, plus `release/port.6` if part B's change is made.

**Paths** are under `src/main/java/com/brandon3055/draconicevolution/`.

**Audit:** two read-only reviews of our diff against the upstream port base `0d38b88`. The hub re-read findings 1-4 and confirmed them.

## Part A: Draconic Evolution fork

1. **HIGH, server crash loop.**
   - `blocks/energynet/rendering/ENetFXHandlerServerWireless.java:41` loops `for (byte i = 0; i < receiverFlowRates.size(); i++)`.
   - Our Chaotic tier (`92fb0fac`) made `getMaxReceivers()` 128. At 128 receivers `i` wraps to -128, and `get(-128)` throws in the tick, on every chunk load.
2. **HIGH, malformed packets.**
   - `network/CrystalUpdateBatcher.java:77/87` writes and reads the entry count as a signed byte. At 128 or more links plus receivers, the client reads a negative count and misparses.
   - Also, `ENetFXHandlerServerWireless` checks `lastTickIndexToRFlow.containsKey(i)` but stores under `(byte)(i+128)`, so every receiver flow is resent on every update.
   - **Preferred fix for 1 and 2:**
     - int loop counters;
     - the count as a varint;
     - the index as a varint or short, with receivers offset by a constant above the link maximum;
     - fix the key mismatch;
     - keep reading old saves.
   - **If that is too wide:** cap Chaotic receivers at 96 (links plus receivers <= 127), and say so.
   - Unit test: 160 entries round-trip through write and read.
3. **HIGH, client-controlled server hang.**
   - `blocks/tileentity/TileGrinder.java:473-489`, case 4, reads `levels` from the client with no bound and loops that many times. The loop does not stop when `storedXP` reaches 0.
   - Fix: clamp it (e.g. 1000) and break at 0.
   - Check that case 5, `storeLevels(client, n)`, is bounded too.
   - Unit test if cheap.
4. **MED, limits eaten by simulation.**
   - `TileEnergyPylon.java:107-127`: `core.usedIn`/`usedOut` and `record()` run outside the transaction. A rolled-back (simulated) transfer spends the tick's Core Monitor budget, and the real transfer then gets 0.
   - Fix: track the budget with a `SnapshotJournal` (like `particleJournal`) and apply it in `onRootCommit`.
5. **MED, client FPS with effects off.**
   - `client/render/tile/RenderTileStructureBlock.java:40-60`: each structure block (about 1,160 on tier 8) draws a full model every frame. The per-tile caches all expire on the same tick, which causes a hitch every 10 s.
   - Fix: one shared Block-to-model cache, cleared by a reload listener. Skip blocks that are fully enclosed by structure or occluding blocks.
   - Also cache the per-frame model in `RenderTileEnergyCore.java:111-116`.
   - Also compute `getIngredients` once in `RenderTileFusionCraftingCore` (:104, :150).
6. **MED, memory leak (singleplayer and client).**
   - `TileDislocationInhibitor.java:92/131`: the values of the `LOADED` WeakHashMap hold the Level strongly. Clear them on `LevelEvent.Unload`, or key by dimension and side.
   - In the same pass:
     - clear `MonitorHighlight.MARKS` on logout;
     - clear the Celestial cooldown map on `ServerStoppedEvent`, and treat `gameTime < last` as expired;
     - key the `EnergyCoreGui` `problems` cache by block pos.
7. **MED-LOW, shared fresh identity.**
   - `api/modules/lib/ModuleHostImpl.java:208-215`: fresh modular items share the all-zero id, and `resolveDuplicateIdentities` only re-rolls later duplicates.
   - Fix: give a host a real id when its module or config menu opens, and save it. Then presets and keybinds can't move to another fresh item.
8. **LOW, ownership claim.**
   - `TileCelestialManipulator.java:446`: an unowned (pre-update) manipulator is claimed by whoever presses Lock first.
   - Fix: let the placer or an operator claim it, or disable Lock until an owner exists.
9. **LOW, silent mixin failure.**
   - `mixin/CustomGeometryOrderMixin.java:19`: add `require = 1`, or use `@ModifyExpressionValue` if MixinExtras is present.
10. **LOW, optional dependencies.**
    - Add Jade, JEI and Patchouli (and Curios if used) as `type="optional"` with version ranges in `src/main/templates/META-INF/neoforge.mods.toml`.
    - Move `formatDuration` and `shortNumber` out of the client class `EnergyCoreGui` into a common util, so `DEJadePlugin` imports no client class.

**Small extras**, only if they fall out naturally:
- `TileDislocationInhibitor.covers()` caches its box.
- `scan()` queries `ItemEntity` and `ExperienceOrb` instead of `Entity`.
- The Fusion theme toggle is reachable when the Fusion Conductor is off.

Leave hard-coded English strings for a later lang job.

## Part B: Brandon's Core

**Our 4 BC commits are fine:**
- screen sync on open, `71fc4d1`
- JEI bounds, `1203695`
- text alpha, `f374d5a`
- FE wrapper, `7e7f856`

**The gap:** the shipped port.5 jar has no matching pushed source.
- The 4 commits sit on three unmerged branches: `fix/fe-wrapper-zero-buffer`, `fix/gui-text-and-jei` and `fix/text-alpha`.
- All three have `mod_version ...-port.1`.

**Fix the gap:** find where port.5 was built from (/work?) and push it as `release/port.5`. Or rebuild from the three branches and confirm the classes match the shipped jar.

**One small change:** `capability/OPWrappers.java` now returns `canExtract()`/`canReceive()` = true for every wrapped handler.
- Keep that for zero-buffer handlers.
- Return the real answer when capacity > 0, so pipes don't treat input-only machines as sources.
- If BC changes, bump to port.6 on `release/port.6`.

**CodeChickenLib** (`port/26.1.2-restjack`, `aa2f267`): reviewed, nothing to fix.

## Done means

- **DE:**
  - all of 1-10 fixed;
  - `bash ./gradlew build --no-daemon` passes;
  - new tests for 2 and 3 at least;
  - version `unofficial-1.43`.
- **BC:** the source for the shipped jar is on a pushed branch. port.6 only if part B's change is made.
- **Pushing:** push only the new branches. Fork jars never go on public GitHub releases.
- **Report** in the `docs/BUILDER.md` format.
- **What to test** for Eli:
  - a Chaotic wireless crystal with 100+ receivers (no crash, no disconnect);
  - the Grinder XP buttons;
  - a core with a Core Monitor limit, fed by a pipe mod;
  - FPS near a big core with effects off;
  - JEI and Jade still work;
  - a pre-update Celestial Manipulator.

## Steps

1. A short plan:
   - which fix was chosen for 1+2 and for 4;
   - anything to skip.
2. Build.
