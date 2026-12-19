# Migrations: removed and changed features

How a removal or change keeps old saves working (#145, part of #65). Phase 2 removals (#90, #95, #110, #117, #118,
#128, #129) and the new Drake tiers (#116, #121) use this. Owner rules: ids and saved data stay, tiers are never
renumbered, nothing in an old save is lost on load.

Code: `Renames.java` (id renames), `Migrations.java` (the tables and plain logic, unit tested), `LoadMigrations.java`
(the world side). Tests to copy: `MigrationsTest` (unit) and `MigrationGameTests` (GameTest).

## Which tool for which change

| What changes | Do this |
|---|---|
| Only the id (a rename) | One line in `Renames.java`. Placed blocks, items in chests and their data load as the new id. |
| A block with no block entity goes away and becomes another block + state (e.g. inverted lamp -> lamp with a mode, #129) | One line in `Migrations` (`block(old, new, "mode=...")`). Keep the old id registered as a hidden block of the **new** block's class (no creative tab, no recipe), so its state (facing, ...) still loads. `LoadMigrations` swaps it for the new block when its chunk loads. Its item: alias it to the new item in the item register only. |
| A block with a block entity goes away into another (e.g. Rift Cell -> Compact Energy Core) | A `Renames` line for the block and item, and an alias for the block entity type if it changes. The new tile's read code spots the old data (old keys) and sets the new mode. Model: the Rift Cell -> Compact Energy Core (`RiftDeviceTile.becomeCore`, `CompactCoreTile.adoptLegacy`). |
| The same, but the old item must keep a mode its data can't tell (e.g. Creative Rift Void Crystal -> Creative Rift Crystal in Void mode, #128) | A line in `Migrations` (`merge(old, new, mode)`): the old **block** id becomes an alias of the new block (`DraconicAscension.aliasMerged`, block register only), so a placed block keeps its tile and every saved value; the tile's read code spots the old data (the void's `rv_total`) and sets the mode. The old **item** stays registered, hidden, and places the new block in that mode (`RiftItems.OldVoidItem`, which also skips `registerBlocks` so the new block keeps its own item). Not `LoadMigrations`: its block swap makes a new, empty tile. |
| A block with a block entity goes away into a different block with its own block entity (e.g. Rift Meter -> Monitor set to Rift, #107) | A line in `Migrations` (`handover(old, new)`). Keep the old block and its tile type registered, hidden; alias the old **item** to the new item (`DraconicAscension.aliasHandedOver`). The old tile implements `LoadMigrations.HandsOver` (its data as a tag) and schedules `LoadMigrations.convertNow` from `onLoad`; the new tile implements `LoadMigrations.TakesOver` and reads it. Items carry settings as a data component the new block reads. Test: `MonitorMergeGameTests` (placed and item). |
| A setting value goes away (e.g. Sensor "energy level" watch, #118) | In the tile's read code: `Migrations.setting(saved, count, fallback, old, new, ...)`. Removed values map to the nearest new option; broken values load as the fallback. |
| A slot goes away (e.g. Compact Generator charge slot, #117) | In the tile's read code, when the old slot's data is there: `LoadMigrations.moveOrDrop(level, pos, items, insert)`. Items go into the kept slots; what does not fit drops on the block. Never thrown away. Draconic's item handler loads its stacks only once the tile has a level, so the generator keeps the old slot in its saved inventory (hidden, takes nothing) and moves it on its first server tick (`CompactGeneratorTile.retireChargeSlot`, test `CompactGeneratorGameTests`). |
| A saved setting splits into two (e.g. the Laser Drill's Volume became Break sounds and Laser hum, #403) | Keep the old field as one of the two (same saved name) and read the new one as optional: when it is missing (a drill saved before), it takes the old value (`LaserDrillMath.hum`, in `LaserDrills.SETTINGS_CODEC`). Tests: `LaserDrillMathTest.soundSettings` (unit) and `LaserDrillModeGameTests.oldVolume` (an item saved without the new field). |
| A whole feature section goes away (e.g. Rift Crystal Energy Core limits, #95) | Stop reading its keys. Old keys left in the save are harmless; write nothing new for them. |
| Saved world data (not a block) loses a feature and must not keep its old keys (e.g. the Rift channel log, #93) | A line in `Migrations` (`drop("rift_channel", "log")`), and a load step in that data's own version steps that removes `Migrations.dropped(...)` (`RiftData.migrate` step 2). Test: `MigrationsTest` and a GameTest that loads old data (`RiftChannelLogGameTests`). |
| A config file or its section moves (e.g. the per-feature files merged into common / server / client, #134) | A line in `ConfigMove.OLD_FILES` (old file, new file, section it goes under). Old files are read once on start and renamed to `*.toml.moved`; values keep their path under that section. Pack defaults (`defaultconfigs/`) and world overrides (`serverconfig/`) are covered. Test: `ConfigMoveGameTests` with the old file in `src/gametest/resources/configmove/`. |
| An item that held settings is replaced by saved data on the block (e.g. Weave Wireless, Item and Fluid Cards become Weave threads, #189) | In the tile's read code, turn each old item's settings into the new data, and keep the item itself in a short list that the first tick hands to `LoadMigrations.moveOrDrop` (the item drops on the block). Keep the item registered so stacks in chests still load. Tests: a GameTest that loads the old tag and checks the new data and the dropped item. |

Lines in `Renames` and `Migrations` stay forever: a world saved before the change needs them.

A block in `Migrations` is also hidden (`Migrations.hidden`): it is left out of the creative tab, JEI and the JEI
Information pages, and needs no recipe (`DecoFilesTest` checks it has none). Its item can still place the new block:
the hidden block's `getStateForPlacement` returns `LoadMigrations.moved(...)` (#129, `LightMode.placeAs`).

## Tests (required for every migration)

1. **Unit test**: copy a case from `MigrationsTest`. Feed the old saved value / slot contents and check the new value,
   and for slots that kept + dropped = what was there before.
2. **GameTest**: copy a test from `MigrationGameTests` into the block's own `*GameTests` class. Place the old block
   (or a tile with the old data), run the migration, check the new block, its state and its items. Use the real
   lookup `LoadMigrations::moveOf` instead of the fake one. Register the class in `DAGameTests.all()`.
3. A placed old block **and** an old item (in a chest or inventory) must both load.

## New lower tier without renumbering

Rule: **an int that is saved never changes meaning.** A new tier gets a new id and, if the ladder saves a tier int, a
new int.

Most DA ladders already start at Drake (0 Drake, 1 Wyvern, 2 Draconic, 3 Chaotic). The Compact Energy Core and Rift
Magnet start at Wyvern (0 Wyvern, 1 Draconic, 2 Chaotic).

What was found for those two (2026-12-07):

- Their tier is **not saved as an int**. A placed block and its item carry the tier in the id
  (`wyvern_compact_energy_core`, `chaotic_rift_magnet`); the tile reads it from its block. Their saved data
  (`cc`, `mg_*`, the item data components) has no tier.
- The 0-based int is only used in code: config arrays (the config sections are named `wyvern` / `draconic` /
  `chaotic`, not numbered), `riftTier() = tier + 1`, the magnet upkeep factor `tier + 1`, renderers (`tier + 1`),
  the "can upgrade" tooltip (`tier < 2`) and the ComputerCraft peripheral (returns the name).
- So adding Drake is a new id (`drake_compact_energy_core`, `drake_rift_magnet`); placed blocks and items keep their
  id and so their tier.

Two ways to add Drake below a Wyvern-based ladder:

1. **New int appended** (works even if the int is saved): keep 0 Wyvern, 1 Draconic, 2 Chaotic and give Drake 3. Read
   saved ints through `Migrations.tierOf(saved, WYVERN, DRACONIC, CHAOTIC, DRAKE)` and save with
   `Migrations.codeOf(tier, ...)`. Config arrays and loops then go by the DA tier, not the int.
2. **Move the code to the DA scale** (0 Drake): only when nothing saves the int (true for the Core and Magnet today).
   Every `tier + 1` and `tier < 2` above changes with it; config sections keep their names.

Either way the block's test must show that a placed and an item Wyvern / Draconic / Chaotic block from before keeps
its tier (`MigrationsTest.newLowerTierKeepsSavedInts` is the model). #116 and #121 pick the way.

- **Compact Energy Core (#116): way 2.** The code counts 0 Drake, 1 Wyvern, 2 Draconic, 3 Chaotic
  (`CompactCoreLogic.DRAKE` .. `CHAOTIC`), like the other ladders and the Rift tiers, so `riftTier()` is the tier itself.
  Config sections stay by name (a new `drake` section). `CompactCoreLogicTest` and the GameTest `CompactCoreGameTests`
  check that the old ids, placed or as items with saved data, keep their tier and settings.
- **Rift Magnet (#121): way 2.** The code counts 0 Drake, 1 Wyvern, 2 Draconic, 3 Chaotic (`MagnetLogic.DRAKE` ..
  `CHAOTIC`), so the tier passed to the Rift (`MagnetTile.riftAccess`) is the tier itself. This fixed the bug found in
  #145: the old code 0 (Wyvern) went to `RiftApi.Access`, which reads 0 as Drake. The upkeep factor keeps its old values
  (Wyvern 1, Draconic 2, Chaotic 3; Drake 1/2). `MagnetLogicTest` and the GameTest `MagnetGameTests` check the old
  ids, placed or as items with saved data, keep their tier, settings and XP, and that each magnet draws as its own tier.
- **Repair Station (#602): way 2.** The code counts 0 Drake, 1 Wyvern, 2 Draconic, 3 Chaotic (`RepairLogic.DRAKE` ..
  `CHAOTIC`); the tier is only in the block id. Config sections stay by name (a new `drake` section). The default tier
  rules changed, so an old file whose `tierRules` are still exactly the old default gets the new one once
  (`RepairRulesMigration`, `repairStation.configVersion`). `RepairLogicTest` and `RepairGameTests` check the old ids.
- **Enchanter (#602): way 2.** The code counts 0 Drake, 1 Wyvern, 2 Draconic, 3 Chaotic (`EnchanterLogic.DRAKE` ..
  `CHAOTIC`); the tier is only in the block id. Config sections stay by name (a new `drake` section, and the new
  per-tier keys `costPercent`, `maxEnchantments`, `learnBooks` default to the old behaviour on the old tiers), so no
  config default changed and no file update is needed. `EnchanterLogicTest` and `EnchanterGameTests` check the old ids.
- **Disenchanter (#602): way 2.** The code counts 0 Drake, 1 Wyvern, 2 Draconic, 3 Chaotic (`DisenchantLogic.DRAKE` ..
  `CHAOTIC`); the tier is only in the block id. Config sections stay by name (a new `drake` section; the new per-tier
  keys `pullAll` and `splitLevel` default to true on the old tiers, and `drakeDamage` only touches the Drake one), so no
  config default changed and no file update is needed. `DisenchantLogicTest` and `DisenchanterGameTests` check the old ids.
- **Shield Gauntlet (#602): way 2.** The code counts 0 Drake, 1 Wyvern, 2 Draconic, 3 Chaotic (`ShieldMath.DRAKE` ..
  `CHAOTIC`), the same as DA's colour index, so `ShieldMath.look` is the tier itself. The tier is only in the item id
  (the dome packet's tier is never saved). Config sections stay by name (a new `drake` section), so no config default
  changed and no file update is needed. `ShieldMathTest` and `ShieldGameTests` check the old ids.

## Release notes

Removals ship together in one release (e.g. 1.10) with a "Removed / changed" section:
[docs/releases/TEMPLATE.md](../releases/TEMPLATE.md).
