# Laser Drill: bigger grids, module switches, power for active modules (#400)

Owner decision after #375 was reviewed in game. By Draconic a drill fits one of every module, Chaotic fits the full
build plus an Energy Link; every module can be switched off while it stays fitted; every active module costs power.

No new feature switch: all of it sits inside the existing `laserDrill` switch (recipes and quests gated as before; the
items are always registered). Nothing in Draconic Evolution, Brandon's Core or CodeChicken Lib changes.

## 1. Grids

| Tier | Was | Now |
|---|---|---|
| Drake | 2x2 | 4x4 |
| Wyvern | 3x3 | 5x5 |
| Draconic | 4x4 | 7x7 |
| Chaotic | 5x5 | 8x8 |

- `LaserDrillMath.GRID`, used by `LaserDrillItem.instantiateHost`.
- Draconic's Energy Link (4x4, `ENERGY` category, max 1) stays allowed.
- **Old drills:** Draconic does not save the grid size on the item. The host is built with the size from
  `instantiateHost` every time; the saved module list only keeps each module's cell. Grids only grow, so every cell of an
  old drill is still inside the new grid and every module loads where it was. GameTest: a drill whose saved data has
  modules up to the old corner goes through the item codec and keeps them all, and the new cells take more.
- Draconic's module screen (Shift + C): cell = min(226 / w, 145 / h, 16), so 7x7 and 8x8 both draw at 16 px (the size
  of Draconic's Chaotic chestpiece). `DrillConfigHint` (#395) sits on the plain C screen, which does not depend on the
  grid, so its place does not change.

## 2. Drake Range and Drake Efficiency

- Two new 1x1 modules, `item_drake_laser_range` (+2 blocks) and `item_drake_laser_efficiency` (-8% energy a block),
  Draconium level, iron recipes like the other Drake Laser modules. Art from `tools/make_laser_modules.py` (DA's own
  Drake chip and the same glyph as the other tiers), HD copies from `tools/make_hd_pack.py`.
- Range and Efficiency data become plain values: blocks and percent per module tier (Drake 2 / 4 / 8 / 12 blocks,
  Drake 8 / 15 / 30 / 45 %). Module data is not saved on the item (it comes from the module), so nothing to migrate.
  Caps stay: 64 blocks of range, -45 % efficiency.
- Lang, JEI info, guide line, showcase frame, tab order (the family names cover them).

## 3. On / off for every module

- State on the drill: a new DA data component `laser_drill_off`, the module type names switched off. A drill saved
  before reads "everything on". Kept through fusion like the other drill data.
- On the V wheel: a 12th slice **Modules**. Clicking it turns the wheel into the module page: one slice per fitted
  module kind (pages of 10, scroll for the next page), click to switch it, the middle shows the energy a block and goes
  back on a click.
- Kinds that already had a switch keep it, so the slice and the module page always agree: Magnet (Magnet slice), Light
  Placer (Light slice), Rift Link (Chest slice), Filter (Filter slice), Draconic's Energy Link (its own "enabled"
  setting, the one in Draconic's C screen).
- What "off" means:
  - DA Laser modules: DA leaves them out of its own dig, drop and world code.
  - Draconic's AOE (1x1), Speed (no speed bonus), Junk Filter and Ender Collection: DA reads these itself in its dig and
    drop code, so off is complete.
  - Energy Link: Draconic's own enabled setting; Draconic stops charging from the core while it is off.
  - Soulbound (DA's): off means the drill drops on death like any item.
  - Energy (storage) and any other module DA does not read (Vacuum, other mods' modules): no switch; the page shows them
    as "always on". Switching storage off would shrink the store under the energy already in it.

## 4. Power for active modules

- Energy a block = base x (100 % + the active modules' %) x (100 % - Efficiency %), Efficiency last, rounded.
- Every number in `[laserDrill.moduleCost]` of the server config (sent to players, so tooltips match the server).
- Starting numbers from the issue: Range +2 / +5 / +10 / +15 % (Drake to Chaotic, per module), Fortune +10 / +20 / +30
  %, Silk Touch +10 %, Smelt +25 %, Magnet +5 %, XP +5 %, Rift Link +10 % (+20 % to another dimension), Filter +5 %,
  Draconic Speed +10 % per module (`speedModule`); Efficiency, AOE, Energy, Junk Filter, Ender Collection, Energy Link, Soulbound none.
- Work-only modules pay per thing they do, as a % of the base block (after Efficiency): Tank Link +10 % per bucket
  moved, Freeze +10 % per block frozen, Fill Holes +5 % per block placed, Light Placer +5 % per torch. Ore Locate keeps
  its fixed cost per use.
- Rift Link only counts while it sends (Chest on and linked).
- Tooltip: "N energy a block" with the breakdown (base, modules, Efficiency). Mining bar: "N stored, M a block".

## Tests

- `LaserDrillMathTest`: grids, module values, power total, Efficiency last and capped, range cap, switchable kinds.
- GameTests: an old drill keeps its modules at the new size; Energy Link installs; a module switched off does nothing
  and costs nothing (Range, Magnet, AOE, Speed); an active module raises the cost; Drake Range and Efficiency work.

## Export

`LaserShots` (#390): the wheel shots now show 12 slices; new shots of the module page. Other export shots unchanged.
