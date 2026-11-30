# Job 15 step 1 plan: feature switches (approved by Eli 2026-11-30, all recommendations)

The plan was read against `feat/pedestal-riftglass` at 3817930 (1.7.0 + job 13 + job 14). Job 14 was not merged into
`release/1.7.0` when step 2 started, so the branch starts from 3817930 (answer 8).

## Files
**Add**
- `src/main/java/dev/restjack/draconicascension/Features.java`: a plain table of the 21 switches (key, default, toml
  comment naming the items). No NeoForge types, so it can be unit-tested.
- `src/test/java/dev/restjack/draconicascension/FeatureSwitchesTest.java`.
- `docs/FEATURES.md`.

**Change**
- **`Config.java`**:
  - A `[features]` section built from `Features`, one line plus a comment per key.
  - `SWITCHES` (line 106) is built from the table, since `Map.of` holds at most 10 pairs.
  - Unknown keys still count as on.
  - `crusherOreRecipes` stays where it is, at the top level (lines 24-26). It is listed in `SWITCHES` and `FEATURES.md`.
  - The comment notes that `features.wardCrystal` is not the `[wardCrystal]` section.
- **Recipe JSONs** (80 files): add `{"type":"draconicascension:config","key":K}` next to the existing conditions. The 5
  `compat/` recipes already have their key. `mysticalagriculture/ore_infusion` gets none.
- **Guide files** (24: the 12 off features, both formats): a short "not craftable yet on most servers" line. Every
  GuideME `<Recipe>` gets `fallbackText`.
- **Quest chapter** `install/config/ftbquests/quests/chapters/draconic_ascension.json5`: the 4 off-feature quests (the
  Wyvern / Draconic / Chaotic injector kits and Wyvern Soulbound) get `"invisible": true`. Check the field name against
  the FTB Quests version. `QuestFilesTest` is extended to check them. The flag is removed in the commit that switches the
  feature on.
- **Core Monitor guide bug**: `core_monitor.md:17` and the Patchouli `core_monitor.json:13` change
  `draconicevolution:machines/core_monitor` to `draconicascension:machines/core_monitor`.
- **`README.md:65`**: mention the `[features]` section and `docs/FEATURES.md`.

## The 21 keys and their recipes (all under `data/draconicascension/recipe/`)
**On by default**
- **rift**: `rift/{drake,wyvern,draconic,chaotic}_rift_crystal`, `rift_meter`, `rift_dimensional_upgrade`
- **riftCharging**: `rift_charging/{drake,wyvern,draconic,chaotic}_rift_charger`, `rift_link_card`
- **gadgets**: `gadgets/{wyvern,draconic,chaotic}_compact_energy_core`, `gadgets/{wyvern,draconic,chaotic}_rift_magnet`
- **fieldCrystal**: `field_crystal/{drake,wyvern,draconic,chaotic}_field_crystal`
- **wardCrystal**: `ward_crystal/{drake,wyvern,draconic,chaotic}_ward_crystal`
- **machines**: `crystal_catalyst.json`, `machines/core_monitor`, `machines/fusion_conductor`. The `machines/` recipes keep
  their `draconicevolution:config` condition.
- **solarCrystal**: `solar_crystal/{drake,wyvern,draconic,chaotic}_solar_crystal`
- **crusherOreRecipes** (unchanged): the 5 `compat/` draconium_ore recipes

**Off by default**
- **injectorKits**: `injector_kit/{wyvern,draconic,chaotic}_injector_kit`
- **soulbound**: `modules/item_wyvern_soulbound`
- **looting**: `modules/item_{drake,wyvern,draconic,chaotic}_looting`. These **also need `scythe`**.
- **compactGenerator**: `generator/{drake,wyvern,draconic,chaotic}_compact_generator`
- **chaosCrop**: `chaos_crop/chaos_crux`, `chaos_feeder`, `chaos_seeds`, `chaos_fragment_from_essence`,
  `planter_chaos_seeds`
- **guardianRespawn**: `guardian/chaos_summoning_crystal`
- **celestial**: `celestial/{wyvern,draconic,chaotic}_celestial_manipulator`
- **mobGrinder**: `grinder/{wyvern,draconic,chaotic}_mob_grinder`
- **sensor**: `sensor/{drake,wyvern,draconic,chaotic}_sensor`. `chaotic_sensor` **also needs `rift`**.
- **pedestal**: `pedestal/{drake,wyvern,draconic,chaotic}_dislocator_pedestal`
- **tablet**: `tablet/{drake,wyvern,draconic,chaotic}_dislocator_tablet`
- **drakeGear**: `drake_gear/drake_{bow,chestpiece,pickaxe,sword}`,
  `drake_gear/wyvern_{bow,chestpiece,pickaxe,sword}_from_drake`
- **scythe**: `scythe/{drake,wyvern,draconic,chaotic}_scythe`

**No key**: `mysticalagriculture/ore_infusion/draconium_ore.json`.

There are 86 recipe files. Every DA item has one, except the two creative rift crystals and the pedestal portal block
(which has no item).

## How a switch takes effect
- **Recipes:** checked when datapacks load. To change one, edit the toml and run `/reload`; no restart needed (the
  common config file is watched).
- **JEI:** a disabled recipe is never loaded, so JEI doesn't show it. The items themselves stay in JEI's item list and
  in the creative tab. Hiding them is not done (answer 2).
- **Guide pages:** kept, with the note and `fallbackText`. Check Patchouli's missing-recipe page in game.
- **Placed blocks and items:** unchanged. The switch only gates recipes. A feature's own `enabled` switch, where it has
  one, still decides whether the feature works.
- **Chaos crop:** keeps both gates. `chaosCrop` decides whether it's craftable; `enabled` decides whether it works.
- **Where the switches live:** in the common config (`config/draconicascension-common.toml`), read on the server only;
  the client needs nothing. They can't go in the per-world server config, because that loads after the first datapack
  load.

## FeatureSwitchesTest
- **Every recipe has its keys**: the test walks every recipe and works out its expected keys from its folder, plus the
  `modules/` and `crystal_catalyst` rules and the 2 cross-links (looting + scythe, chaotic_sensor + rift).
  - It checks each recipe carries those keys and keeps its earlier conditions.
- **Nothing is left unmapped**: an unmapped folder, or a DA result with no key, fails the test.
- **No typo keys**: every key used in a JSON must exist in `Features`, since an unknown key would otherwise count as on.
- **No unused keys**: every key has at least one recipe.
- **FEATURES.md matches**: every row matches its key and default in `Features`.

## docs/FEATURES.md
**Header:** how to switch a feature on. Change its default in `Features.java` and its row here in the same commit, and
remove any `"invisible"` quest flag for it. Server owners can set the key in `[features]` and run `/reload`.

Then Eli's 11-point definition of done, word for word, and the 80% bar.

**One row per key:** key | items | default | % | points 1-11, marked Y (seen in the repo), N (missing) or ? (can't
judge from the repo).

What the repo shows for each point:
- **P1:** models and lang entries exist for every item; whether they look right is "?".
- **P2:** everything is marked "not tested in game", so "?". Exception: solarCrystal passed Eli's in-game check on
  2026-11-30.
- **P4:**
  - Guide page in both formats: Y for all 21; crusherOreRecipes needs none.
  - Quest: Y for rift, riftCharging, gadgets, fieldCrystal, wardCrystal, solarCrystal, machines, injectorKits and
    soulbound; N for the other 12.
  - JEI recipe: Y.
  - Wiki: "?".
- **P8 (Jade):** Y for gadgets, generator, chaosCrop, celestial, grinder, pedestal, sensor, rift, riftCharging and the
  Fusion Conductor. N for the Chaos Summoning Crystal. Not applicable to item-only features.
- **P9:** only the chaos crop has a soft-dependency test.
- **P3, P5, P6, P7, P10:** "?".

**% and defaults**

| Key | % | Default |
|---|---|---|
| rift | 90 | on |
| riftCharging | 85 | on |
| gadgets | 85 | on |
| fieldCrystal | 90 | on |
| wardCrystal | 90 | on |
| machines | 90 | on |
| solarCrystal | 90 | on |
| crusherOreRecipes | 90 | on |
| injectorKits | 65 | off |
| soulbound | 65 | off |
| looting | 60 | off |
| compactGenerator | 65 | off |
| chaosCrop | 60 | off |
| guardianRespawn | 60 | off |
| celestial | 60 | off |
| mobGrinder | 55 | off |
| sensor | 50 | off |
| pedestal | 50 | off |
| tablet | 50 | off |
| drakeGear | 40 | off |
| scythe | 40 | off |

- solarCrystal is at 90% because it passed Eli's in-game check on 2026-11-30. Its numbers stay as they are (they are
  config options).

## Spec clashes (handled as above)
1. The brief's row put `mysticalagriculture/` under `crusherOreRecipes`. It gets no key, and the row is fixed.
2. Moving `crusherOreRecipes` would reset its value, so it stays at the top level.
3. "Not shown in JEI" is true for recipes only. The items stay listed.
4. The Core Monitor guide recipe id is wrong today. It is fixed.
5. Most features have no `enabled` master switch of their own.
6. `[wardCrystal]` and `features.wardCrystal` are two different paths. The comment says so.
