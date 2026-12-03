# Job 16: Quests for the 1.7 features (+ Jade line, bow pull textures)

**Size:** medium (mostly text). **Start from:** `main` (`85dd94e`, release 1.7.3). **New branch:** `feat/quests-1-7`.
**Files:** `src/main/resources/draconicascension/install/config/ftbquests/quests/chapters/draconic_ascension.json5`, its lang
file under `.../quests/lang/en_us/chapters/`, `QuestFilesTest`, `docs/FEATURES.md`, plus the two small extras below.

## Why

`docs/FEATURES.md` point 4 shows **Quest = N** for nine features that are switched on at 80%. Players find them only through
JEI or the guide. The wiki pages for the same features are done by the hub (the wiki source isn't in this repo), so this job
is quests only, plus two small leftovers from the same table.

| Key | Items the quests cover |
|---|---|
| `compactGenerator` | Compact Generators (Drake to Chaotic) |
| `chaosCrop` | Chaos Seeds, Chaos Crux, Chaos Feeder, fragments from essence, AgriTech planter recipe (already has quests: check and fill gaps only) |
| `guardianRespawn` | Chaos Summoning Crystal (the respawn ritual) |
| `celestial` | Celestial Manipulator tiers |
| `mobGrinder` | Mob Grinder tiers |
| `pedestal` | Advanced Dislocator Pedestals |
| `tablet` | Draconic Tablets |
| `drakeGear` | Drake bow, chestpiece, pickaxe, sword (and the Drake to Wyvern upgrades) |
| `scythe` | Draconic Scythes |

## Decided (Eli, 2026-12-03)

- **Placement:** into the existing Draconic Ascension chapter's **tier columns**, each item at the tier where it's first made
  (e.g. Drake gear and the Drake Compact Generator under Drake), with higher tiers below it in the same column style and
  dependencies following the ladder. No new chapter.
- **Never change or remove an existing quest id** (progress is stored per id). New ids follow `QuestFilesTest`'s rules.
- Quests for features that are **off** (`injectorKits`, `soulbound`, `looting`, `sensor`) stay invisible; don't add new ones for
  them. A quest for an on feature that needs an off one (e.g. Scythe Looting modules) is left out.
- Quest text: short, says what the block does and the one thing to try first; links the guide page by name. Drake names only.
- Optional mods: a quest whose item comes from Mystical Agriculture / AgriTech / Curios must not break the chapter when that mod
  is missing (use what the existing Chaos Crop quests do; say what that is in the plan).
- **Extra 1, Jade:** the Chaos Summoning Crystal gets Jade lines like the other DA blocks (FEATURES.md point 8 = N). Content:
  ritual state (idle / charging N s / cooldown time left / island already has a Guardian) and crystals found (n / 4).
- **Extra 2, bow textures:** placeholder `pulling_0/1/2` textures for the Drake bow (drawn from its current icon, arrow
  moving back, same style as vanilla's) and the model overrides so it animates. Placeholder is fine; final art is a later pass.
- Update `docs/FEATURES.md`: Quest column to Y for these keys, point 8 for `guardianRespawn` to Y.

## Decided after the step 1 plan (Eli, 2026-12-03, via the hub)

- **Quests:** 29 new quests, ids 16 hex characters with the first digit 0-7.
  - **Columns:** x = 0, 5, 10 and 15, with sub-columns at ±0.75 and rows 1.5 apart.
  - **Second band, under the current block:**
    - y 11.0: Generator, Pedestal.
    - y 12.5: Tablet, Scythe.
    - y 14.0: Celestial and Grinder (Wyvern and up); Bow and Sword (Drake).
    - y 15.5: Pickaxe and Chestpiece (Drake); the "Drake to Wyvern" checkmark, centred at x 5.
  - **Tier anchors:**
    - Drake `37727E493B759EC9`
    - Wyvern `494EBDC380E5A70C`
    - Draconic `76AFA3436AA2DDBD`
    - Chaotic `1745DDD4D7F93F83`
- **Drake quests:**
  - Drake Compact Generator: anchor + DE Generator (`75EBD46430772444`).
  - Drake Pedestal and Drake Tablet: anchor + DE Advanced Dislocator (`356BB016A2112F78`). They stay in the Drake column.
  - Drake Scythe, Bow, Sword, Pickaxe and Chestpiece: anchor + DE Fusion Crafting (`0268F7572D4C984F`).
- **Wyvern quests:**
  - Generator, Pedestal, Tablet and Scythe: their Drake quest + anchor.
  - Celestial: anchor + DE Celestial (`66C874A38B8F0853`).
  - Grinder: anchor + DE Grinder (`1FB7BB05EC13A7EF`).
  - "Drake to Wyvern" (checkmark): the 4 Drake gear quests + anchor.
- **Draconic and Chaotic quests:** the same 6 features, each depending on the tier below + anchor.
- **Chaotic extras:**
  - Chaos Summoning Crystal (item task, 4 crystals, text explains the ritual) at (15.75, 9.5): anchor + DE "The Chaos
    Guardian" (`312691D7C690978B`).
  - Chaos Feeder at (14.25, 9.5): Chaos Crop (`3E9EEC2F64DA1275`).
- **Tasks:** item tasks, except "Drake to Wyvern", which is a checkmark.
- **Rewards:**
  - Item quests give currency + xp: Drake 2/15, Wyvern 3/25, Draconic 5/35, Chaotic 10/45.
  - Checkmarks give xp only.
- **Chaos Crop:** without Mystical Agriculture, barrier icons are accepted. No extra text.
- **Jade:**
  - New `compat/DAJadeSummoning`, registered from `DAJade` on `SummoningCrystalBlock.class` (the crystal has no block
    entity).
  - `GuardianRespawn.status(level, pos)` holds the checks that `tryStart` runs today, and `tryStart` uses it.
  - Status states: disabled, off-centre, has Guardian, charging (ticks left), cooldown (ms left), ready.
  - Crystals found: 0-4, scanning only the 4 compass arms.
  - Synced tag `da_summon {s, t, n}`, with `jade.draconicascension.summoning.*` lang keys.
- **Bow:**
  - Wrap only the `gui` case of `items/drake_bow.json` in `condition(using_item)` + `range_dispatch(use_duration, scale
    0.05, thresholds 0.65 / 0.9)`.
  - New models: `item/gui/drake_bow_pulling_0/1/2`.
  - New textures: `item/drake_bow_pulling_0/1/2`. They are placeholders, drawn from the current icon.
- **QuestFilesTest:**
  - Add the new features to the item-to-feature visibility map and update the count.
  - New rule: every `draconicascension:` icon or task item has `assets/draconicascension/items/<id>.json`.
  - New rule: no two quests or links share the same x/y in a chapter.
- **Job 17:** it touches `docs/FEATURES.md` too. Job 16 goes first, and job 17 rebases on top of it.

## Step 1 questions (answered above)

1. The quest list: one line per quest (title, tier column, item/task type, dependency). Say which existing quests each new one
   hangs off.
2. Task types: item (craft/hold), checkmark, or advancement/observation. Which per quest, especially the Guardian respawn
   (summoning a Guardian is not an item).
3. Rewards: match the existing chapter's habit (say what it is), or none.
4. Chaos Crop: which quests already exist, which are missing.
5. Anything in the chapter layout that doesn't fit nine more items per tier (size, overlap), and how you'd lay it out.

## Two steps: plan first

**Step 1, plan only (no code, no branch).** Read the chapter, its lang file, `QuestFilesTest`, `docs/FEATURES.md` and the
recipes of the nine features on `main`. Reply to the hub with the quest list, a one-line answer to every point above, and
anything that clashes. Then stop. **Step 2** (build) starts only after the hub replies with Eli's answers.

## Done means (step 2)

- New quests in the chapter + lang, every item id real, `QuestFilesTest` passes (extend it if a new rule is needed).
- Jade lines for the Chaos Summoning Crystal; bow pull textures + overrides.
- `docs/FEATURES.md` updated. `bash ./gradlew build --no-daemon` passes.
- Push only this job's branch. Report in the `docs/BUILDER.md` format. "What to test" = open the quest book (tier columns
  readable, no barrier icons, dependencies right), the Jade lines, the bow drawing.
