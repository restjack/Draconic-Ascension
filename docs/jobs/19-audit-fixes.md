# Job 19, run 2d: Rift Vault audit fixes

Asked by the hub on 2026-12-04. Eli approved fixing all of them (2026-12-04). Queue it after job 20, and do it before job 19
parts 2 and 3.

- **Branch:** `feat/rift-vault`, on top of `4957612`.
- **Source:** the hub's DA audit, reviewer B. The audit was 5 read-only Fable reviews of `4957612`.
- **Paths** are under `src/main/java/dev/restjack/draconicascension/`.
- **Caution:** the vanilla and Brandon's Core click order below was reasoned from memory. Confirm it against the real 26.1.2
  sources before relying on it.

## Findings

1. **CRITICAL, dupe and deletion.**
   - `vault/VaultSlot.java:47-49, 68-73`: `getItem()` returns a fresh copy on every call (`cached = backing.get(...)`), and
     `setChanged()` writes back only the newest copy.
   - What happens in a vanilla PICKUP click:
     - it takes `slot.getItem()` (copy A);
     - it calls `getItem()` again for the tutorial hook (copy B, now `cached`);
     - it passes A to `overrideOtherStackedOnMe` / `ItemStackedOnOtherEvent`;
     - `BundleItem` also calls `slot.allowModification()`, which calls `getItem()` again.
   - The bundle changes A in place. `setChanged()` compares the untouched newest copy with the backing, finds them equal, and
     writes nothing.
   - **Dupe:** right-click a bundle of 64 diamonds with an empty cursor. The diamonds end up on the cursor, and the bundle in
     the vault is still full.
   - **Loss:** left-click the bundle while holding a stack. The stack goes into the discarded copy.
   - **Fix:** keep the handed-out instance plus a pristine snapshot.
     - `getItem()` returns the same instance while the backing still equals the snapshot.
     - `setChanged()` writes the instance back if it differs from the snapshot and the backing still equals the snapshot.
   - **Tests:** a GameTest or a slot-level unit test for both bundle clicks and for any stacked-on-me override.
2. **MED.**
   - `VaultSlot.set()` (:57-60) ignores a refused write: the boolean from `backing.set` is dropped.
   - `VaultModel.set` (:271-280) skips the memory, capacity and data-budget rules.
   - Vanilla calls `mayPlace` first, but other mods that call `slot.set` directly do not.
   - **Fix:** validate through the model, and give back whatever could not be placed (to the inventory, or as a drop).
3. **MED, performance.**
   - `VaultStorage.stack()` (:146-149) builds a new ItemStack per slot, per viewer, per tick. That is 180-600 slots, and
     `broadcastChanges` deep-compares them twice.
   - **Fix:** cache one stack per slot, keyed on (resource, count). This should fall out of fix 1.
4. **MED-LOW, packet size.**
   - Slot memory and whitelist entries store full ItemResources with components (`VaultStorage.java:188-194`,
     `VaultMenu.java:326-351`, `VaultTile.java:311-336`).
   - These are not limited by `itemLimit` and not counted in `bytesUsed`. So `PKT_SLOTS` can exceed the payload limit and
     disconnect everyone who opens the channel.
   - **Fix:** apply `itemLimit` to them and count them in the budget.
5. **LOW.**
   - Shift-click empties a whole oversized slot. `VaultMenu.java:659-675` returns `in.copyWithCount(fits)`, so vanilla's
     QUICK_MOVE loop repeats.
   - The plan says one normal stack per pick-up.
   - **Fix:** return `ItemStack.EMPTY` after a move.
6. **LOW.**
   - Personal and Team vaults are open to pipes and hoppers by default (`VaultSideHandler.java:24-37`,
     `VaultTile.java:277-286`).
   - **Fix:** export defaults to off for Personal and Team. The null-side handler is empty unless the vault is Public.
7. **LOW.**
   - An item that fails to encode is dropped from the save (`VaultItems.java:160-165`), despite the comment there.
   - **Fix:** write a placeholder (id + count), or keep the slot's last good raw tag.
8. **LOW, DataFixer.**
   - The SavedDataType is built with three arguments (`VaultItems.java:199-202`), so it probably has no data-fix type.
   - **Fix:** store a data version and run the item fixer on load, or pass a fix type.
9. **LOW.**
   - A corrupt slot index can cause an out-of-memory error (`VaultItems.java:94`, `model.grow(slot + 1)`).
   - **Fix:** cap the index (for example at 4096); anything above it is a bad entry.
10. **LOW, singleplayer thread safety.**
    - `VaultTile.setRemoved` / `onChunkUnloaded` (:184-193) and `SensorTile.onChunkUnloaded` touch server statics from the
      client thread.
    - **Fix:** guard them with `level instanceof ServerLevel`.
11. **LOW, game-time jitter in floats.**
    - Affected: `client/VaultRenderer.java:38`, `VaultTile.java:399-411`, `VaultBlock.java:84`.
    - **Fix:** subtract in long first, and wrap the pulse and swirl time.
12. **LOW.**
    - The whitelist matches exact components (`VaultTile.java:289-292`).
    - **Fix:** match by item, or say so in the tooltip.
13. **LOW.**
    - The viewer count and the lid state can leak (`VaultMenu.java:157-159`, the +1 in the constructor).
    - **Fix:** count on the first `broadcastChanges`, or decrement if `openMenu` did not take.

## Done means

- All 13 fixed, and the build passes.
- New tests for at least findings 1 (both bundle clicks), 5 and 9.
- The `riftVault` notes in `docs/FEATURES.md` updated.
- Push only `feat/rift-vault`.
- **What to test** for Eli, in DA Test (never the live server):
  - a bundle right-click and left-click in a vault slot;
  - a shift-click on a x16 slot;
  - a hopper under a Personal vault;
  - a channel with many slot memories.
