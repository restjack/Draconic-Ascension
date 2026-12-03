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

## Not decided yet (answer in the step-1 plan)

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
