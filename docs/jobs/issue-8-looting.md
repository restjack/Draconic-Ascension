# Issue #8: Looting Modules (`looting`)

Branch `job/issue-8-looting`, from `main` (2026-12-06). GitHub issue #8.

## Goal

Finish what the repo can do for the Looting modules (`docs/FEATURES.md` row `looting`, 60%) and keep the switch **off**:
Eli tests `injectorKits`, `soulbound`, `looting` and `sensor` in game before they go on (2026-12-02).

## What was there

Built in job 10 (`docs/jobs/10-plan.md`): four modules (Drake I / Wyvern II / Draconic III / Chaotic IV), a
scythe-only module category, one per scythe, Looting through NeoForge's `GetEnchantmentLevelEvent` (the higher of the
module and the enchantment), recipes behind `looting` + `scythe`, guide lines, JEI info, tooltips. Missing: quests
(table 2 said N), tests of the rules, the wiki source, and some rules the guide didn't spell out.

## Scope and what was done

- **Code check (no code change needed).** Traced each edge case:
  - Stacking: `upgrade(holder, level)` keeps the higher level, so the module and the enchantment never add up.
  - Tiers: Draconic's module grid refuses a module above the host's tech level, so a module fits its own tier's
    scythe and above. `setMaxInstallable(1)` allows one per scythe. The scythe-only category keeps it off DE's swords.
  - Mob versus block drops: the module answers wherever the game asks a scythe for Looting. Vanilla's block loot
    tables use Fortune, so only mob drops change, the same as the enchantment.
  - Hands: Looting reads the main hand only, so a scythe in the off hand gives nothing.
  - Mob Grinder: the grinder's fake player holds a copy of the weapon with the tier's Looting added as a real
    enchantment, and the event then raises it to the module's level, so the grinder uses the higher of the two. The
    Jade "weapon Looting" line counts the module too, because it reads through the same event.
- **GameTests** (`src/gametest/.../scythe/LootingGameTests.java`, 4 tests):
  - `looting_module_level_per_tier`: each tier gives its level as the game reads it, no module gives 0, and nothing is
    written to the stored enchantments.
  - `looting_module_does_not_stack`: enchantment III + module I = 3, enchantment II + module IV = 4, II + II = 2.
  - `looting_module_fits`: the 4 x 4 scythe/module grid (own tier and up), a second module is refused, DE's Wyvern,
    Draconic and Chaotic swords refuse it.
  - `looting_module_kill_drops`: a fake player kills an Endermite. A test-only loot table
    (`src/gametest/resources/data/minecraft/loot_table/entities/endermite.json`) drops 1 stick + 1 per Looting level
    through vanilla's `enchanted_count_increase`. Expected drops: no module 1, Drake 2, Draconic 4, Chaotic module +
    Looting III 5, and a scythe in the off hand 1.
- **Quests:** four quests, one per tier, in the Draconic Ascension chapter, right of each scythe quest (x 2.25 / 7.25 /
  12.25 / 17.25, y 12.5). Each depends on its tier's scythe quest and on the tier below's module quest. They are
  `invisible` while the switch is off. `QuestFilesTest` maps them to `looting` (46 to 50 checked).
- **Guide**, both formats (`equipment/scythe`): a fit table, no stacking with an example, main hand only, sweep kills
  count, mob drops only, Mob Grinder. `serverconfig/` became `config/` on that page.
- **JEI info** (`jei.draconicascension.info.looting`): the levels, the fit rule, mob drops only.
- **Wiki source** `docs/wiki/looting.md` with a card snippet for `site/index.html`. `site/` itself was not touched,
  because issue #5's branch replaces those pages.
- **FEATURES.md:** `looting` row 60 to 75, points 6, 8, 9 and 10 Y, table 2 Quest Y, and a note paragraph.

## Not done (in game only)

Points 1 (looks in the grid and hand), 2 (seen working in play), 3 (the module sprites are DA's first pass; Eli has
not approved them), 5 (dedicated server), 7 (recipe cost against the pack), and the wiki card on the site.

## Switching it on later (one commit)

1. `Features.java`: `new Feature("looting", true, ...)`.
2. `FeatureSwitchesTest.tableIsAsDecided`: add `"looting"` to the set of default-on keys.
3. `docs/FEATURES.md`: in the `looting` row, `off` becomes `on` and point 11 becomes `Y`. Drop `looting` from the
   "Priority (Eli, 2026-12-02)" line.
4. Quests: remove `"invisible": true` from the four quests `2B293C5764BAE2A8`, `352B9B9C086051D2`,
   `710EC98B8AE3CED6`, `7DB1BF1F1B6682D2` in `chapters/draconic_ascension.json5`. `QuestFilesTest` then expects them
   visible.
5. Guide (`equipment/scythe.md` and `.json`): remove "The Looting module recipes are switched off by default..." and
   the server-owner line in the `.md`, and the "Looting recipes" text page in the `.json`. `FeatureSwitchesTest`
   only asks for the `looting = true` line while the key is off. Update `docs/wiki/looting.md` the same way
   (`st: "built"`).

## Decided (Tower, 2026-12-05, needs Eli review)

- **No code change.** The edge cases already behave as designed, and the GameTests now prove it.
- **Levels stay fixed in code** (I / II / III / IV), as job 10 decided. They are not moved into the server config: a
  module's data is built when the module registers, before configs load. No new balance numbers were added.
- **The Mob Grinder takes the higher of its tier and the module, with no stacking.** This matches the grinder's own
  rule for the weapon's enchantment.
- **Quest rewards:** 1 / 2 / 3 / 5 currency and 20 / 25 / 30 / 40 XP. That is a bit under the scythe quests, because
  a module is a smaller step.
- **Kill test fixture:** an Endermite loot table that exists only in the GameTest resources (never in the release jar,
  which `checkJarHasNoGameTests` guards). It lets the drop count read the Looting level exactly.
- **Percentage 75:** everything checkable in the repo is done, and every in-game point is still open.

## Numbers

| Module | Looting | Fits | Recipe |
|---|---|---|---|
| Drake | I | every scythe | 4 Iron Ingots, 2 Emeralds, 2 Rabbit's Feet, Module Core |
| Wyvern | II | Wyvern+ | 2 Drake modules, Draconium Core, 4 Draconium Ingots, 2 Emerald Blocks |
| Draconic | III | Draconic+ | 2 Wyvern modules, Wyvern Core, 4 Awakened Draconium Nuggets, 2 Dragon's Breath |
| Chaotic | IV | Chaotic | 2 Draconic modules, Awakened Core, 6 Medium Chaos Fragments |

| Quest | Currency | XP |
|---|---|---|
| Drake | 1 | 20 |
| Wyvern | 2 | 25 |
| Draconic | 3 | 30 |
| Chaotic | 5 | 40 |
