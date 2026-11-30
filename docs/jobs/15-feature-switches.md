# Job 15: Feature switches (WIP features not craftable until done)

**Size:** small-medium. **Start from:** `release/1.7.0` (after job 14 is merged, or rebase onto it).
**New branch:** `feat/feature-switches`.
**Code:** `Config.java` (the `draconicascension:config` recipe condition and `SWITCHES`), every recipe under
`data/draconicascension/recipe/`, a new `docs/FEATURES.md`.

## Why

1.7.0 is about to go to the friends' server, but most of its features are untested in game and several still need a
redesign. Eli wants every feature to be **uncraftable until it is in a working state**, and switched on one by one as it
passes. The mechanism already exists: the recipe condition `{"type": "draconicascension:config", "key": "..."}` in
`Config.java`, today used only for `crusherOreRecipes`.

## Decided (Eli, 2026-11-30)

- **Option A:** one boolean switch per feature in `config/draconicascension-common.toml`, in a new `[features]`
  section. Every recipe that makes that feature's items gets the condition with its key. A switch that's off means
  that feature's recipes don't load: not craftable, and not shown in JEI.
- **Default off for WIP features** (the repo is public). The default is on only for features at 80% or more.
- The items and blocks stay registered. Ops can `/give` them for testing, and anything already placed keeps working
  (each feature's own "enabled" master switch is unchanged and separate).
- Keep the existing condition rules: an unknown key counts as on (as today), and recipes keep their
  `neoforge:mod_loaded` conditions alongside the new one.

## The switches and their defaults

The bar: **80% or more = on.** Art counts toward it, but a feature that works and only waits for a cosmetic redesign is
fine at 80%.

| Key | Recipe folder(s) / items | Est. | Default |
|---|---|---|---|
| `rift` | `rift/` (Rift Crystals, Rift Meter, Dimensional Upgrade) | 90% | on |
| `riftCharging` | `rift_charging/` (Rift Charger, Link Card) | 85% | on |
| `gadgets` | `gadgets/` (Compact Energy Core, Rift Magnet) | 85% | on |
| `fieldCrystal` | `field_crystal/` | 90% | on |
| `wardCrystal` | `ward_crystal/` | 90% | on |
| `machines` | `machines/`, `crystal_catalyst.json` (Catalyst, Fusion Conductor, Core Monitor) | 90% | on |
| `solarCrystal` | `solar_crystal/` | 90% | on |
| `crusherOreRecipes` | `compat/` (existing switch, unchanged; `mysticalagriculture/ore_infusion` gets no key, Eli 2026-11-30) | 90% | on |
| `injectorKits` | `injector_kit/` | 65% | off |
| `soulbound` | `modules/item_wyvern_soulbound.json` | 65% | off |
| `looting` | `modules/item_*_looting.json` | 60% | off |
| `compactGenerator` | `generator/` | 65% | off |
| `chaosCrop` | `chaos_crop/` | 60% | off |
| `guardianRespawn` | `guardian/` | 60% | off |
| `celestial` | `celestial/` | 60% | off |
| `mobGrinder` | `grinder/` | 55% | off |
| `sensor` | `sensor/` | 50% | off |
| `pedestal` | `pedestal/` | 50% | off |
| `tablet` | `tablet/` | 50% | off |
| `drakeGear` | `drake_gear/` (including the Drake → Wyvern upgrades) | 40% | off |
| `scythe` | `scythe/` | 40% | off |

Put each key in its own line with a comment naming the items, so an admin can read the toml without docs.

## Definition of done (Eli, 2026-11-30): when a switch may go on

A feature is **100%** when all of this holds. It may be switched on at **80%** (works, may still wait for art):
1. **Item / block:** looks right held, placed in the world and in GUIs, with no missing textures.
2. **Functions** all work as designed.
3. **Art** is final (not placeholder).
4. **Guides and links:** guide page, quest entry, JEI recipe, wiki page, and links between them work.
5. **Dedicated server:** tested on a server, client and server stay in sync, no client-only crash, server config wins.
6. **Old worlds:** load cleanly, with renamed or older blocks migrating without loss.
7. **Balance** checked against the pack (recipe cost, OP use and output).
8. **Polish:** names, tooltips and Jade lines are complete.
9. **No crash without the optional mods** (Mystical Agriculture, AgriTech, CC: Tweaked, FTB, Jade).
10. **Performance** OK (many renderers or particles, many placed).
11. **Its switch is on.**

Write this list and the table above into a new `docs/FEATURES.md`: one row per switch with its key, items, default
and current %. The hub updates the % and the default there as features pass, and a feature goes on by changing its
default in `Config.java` and its row in `FEATURES.md` in the same commit.

### Decided in step 1 (Eli 2026-11-30, all recommendations; the 6 spec clashes handled as planned)

The full approved plan is in `docs/jobs/15-plan.md`. Build exactly that. The answers:
1. `crusherOreRecipes` stays at the top level. It is listed in `SWITCHES` and in `FEATURES.md`.
2. Off-feature items are not hidden from JEI or the creative tab.
3. The looting recipes need `looting` + `scythe`. `chaotic_sensor` needs `sensor` + `rift`.
4. The Mystical Agriculture ore infusion recipe gets no key. The table row above is fixed.
5. The 4 off-feature quests are `"invisible": true`. The flag is removed in the commit that switches the feature on.
6. Fix the Core Monitor guide recipe id in both files.
7. The chaos crop keeps both gates: `chaosCrop` decides whether it's craftable, `enabled` whether it works.
8. Start from `release/1.7.0` once job 14 is merged. It wasn't merged when step 2 started, so this branch starts from
   `feat/pedestal-riftglass` at 3817930.

Update: `solarCrystal` passed Eli's in-game check on 2026-11-30. It goes to 90% (on). Its numbers stay as they are.

## Not decided yet (answer in the step-1 plan)

1. Guide pages and quest entries for a feature that's off: hide them, mark them "coming soon", or leave them? Say what
   GuideME and FTB Quests allow.
2. Recipes that use another feature's item as an ingredient (e.g. a Drake item in a Wyvern recipe): should they also
   carry the other feature's key? List every such cross-link you find.
3. Recipes not in a feature folder, and anything that makes a feature item outside a recipe (loot, villager trades,
   other mods' recipe types): list them and say which key each gets.
4. Do any switches need a world restart or only `/reload`? Recipe conditions are read at datapack load, so check that
   a changed common config takes effect on `/reload` on a server.
5. A unit test that every recipe making a feature item carries that feature's condition, so a new recipe can't slip
   through ungated.

## Two steps: plan first

**Step 1, plan only (no code, no branch).** Read `Config.java`, the recipe folders and the guide/quest files on
`release/1.7.0`. Reply to the hub with the files to change, a one-line answer to each point above, and anything that
doesn't fit the table. Then stop. **Step 2** (build) starts after the hub replies with Eli's answers.

**Queue:** after job 14.

## Done means

- Built on `feat/feature-switches`, tests pass, `docs/FEATURES.md` written.
- With a fresh config, only the "on" features are craftable or show in JEI. Switching one on and running `/reload` on
  a server (or restarting, per point 4) makes it craftable.
- A short in-game check list for Eli.
