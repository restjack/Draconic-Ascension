# Job 17: take chaosCrop, pedestal, tablet and scythe to 100%

Asked by Eli on 2026-12-03: "Lets get chaosCrop, pedestal, tablet, scythe complete".

Branch: `feat/complete-four`, made from `main` at 85dd94e (Release 1.7.3).

## Where they stand
All four were tested in the DA Test instance and are on at 80% (Eli, 2026-12-02). The tables are in `docs/FEATURES.md`.

## Goal
Bring each feature to 100% under the 11-point definition of done in `docs/FEATURES.md`. Do everything that can be done
from the repo. For everything else, write a short in-game check list that Eli can run.

## Known gaps (from FEATURES.md)
- **Quest entries:** missing for pedestal, tablet and scythe. Chaos Crop has one.
  - Follow `docs/QUEST-LINE-PLAN.md` and the chapter file
    `src/main/resources/draconicascension/install/config/ftbquests/quests/chapters/draconic_ascension.json5`.
  - Extend `QuestFilesTest`.
- **Wiki page:** "?" for all four. Find out what the "wiki" is in this repo (`site/`, the README, or a GitHub wiki), then
  propose.
- **Art final (point 3):**
  - The scythes were just redesigned (Rift Edge, S4).
  - The pedestal and tablet use procedural DA art (`/work/da-art-scripts/`).
  - List what is still placeholder.
- **Polish (point 8):** names, tooltips and Jade lines.
  - Jade is Y for chaosCrop and pedestal.
  - Check the tablet and scythe (items, so Jade probably does not apply) and every tooltip and lang key.
- **No crash without optional mods (point 9):** only chaosCrop has a soft-dependency test. Add tests or code guards for
  the other three where they touch Jade, FTB, CC: Tweaked, Mystical Agriculture or AgriTech.
- **Old worlds (point 6):** Riftglass v3 changed pedestal cells and spots. Confirm that 1.7.x saves load (NBT versions,
  removed block properties).
- **Performance (point 10):** look for obvious hot spots in renderers, tickers and particles. The design note puts the
  pedestal at roughly 1,200 quads at worst.
- **Dedicated server (point 5):** look for client-only classes reachable from common code, and for config that should sync.

## Rules
- Follow `docs/BUILDER.md`.
- `bash ./gradlew build --no-daemon` must pass.
- Push only `feat/complete-four`. No PRs or merges.
- Never commit jars or DE pixels.
- Update the rows for these four in `docs/FEATURES.md`. Mark a point Y only when the repo shows it, and leave in-game
  points as "?".

## Decided
Eli answered the step 1 plan (`17-plan.md`) on 2026-12-03, through the hub. Everything else in the plan is approved as
written: OptionalModsTest, LangKeysTest, the scythe guide note, the Patchouli fusion pages and the planter `setChanged`
fix. The branch is rebased on `feat/quests-1-7` (4ef2edc), so job 16's quests are in.

1. **Chaos Crux and Feeder art:** Eli checked them in game and they are good.
   - Point 3 is Y for chaosCrop.
   - Check C1 is done.
2. **TuningSync:** yes. Add the payload for pedestal, tablet and chaos crop.
   - Config types stay as they are.
   - Rift, Solar and Celestial are out of scope.
3. **Tablet icon:** final.
   - Point 3 is Y for tablet.
   - Check T1 is done.
4. **Chaos Seeds and Essence tooltip lines:** yes.
5. **Pedestal LOD:** yes. Past 24 blocks, draw only the orb and the beams.
6. **Portal pane Jade line:** add it only if it needs no new syncing. Otherwise skip it and say so in the report.
7. **Old worlds:** there has been no public release yet, so this point doesn't matter.
   - Point 6 is Y for pedestal, tablet and scythe.
   - No 1.7.x save check is needed (P4, T4 and S4 are dropped).
8. **`site/`:** leave it. The hub owns the wiki.

Update `docs/FEATURES.md` with these answers, and report the new % table.
