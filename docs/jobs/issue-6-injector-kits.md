# Issue #6: Injector Upgrade Kits (65%)

Branch `job/issue-6-injector-kits` off `main` 914901d.

## Goal

Finish what can be finished without a game client for feature `injectorKits`, so Eli can test it in game and switch it
on. **The switch stays off** (Eli, 2026-12-02: `injectorKits`, `soulbound`, `looting` and `sensor` stay off until he
tests them).

## Where it stood

- `injector/InjectorKits.java` (1.6.0): three kit items (Wyvern, Draconic, Chaotic), used through `onItemUseFirst`
  (before DE's injector takes the held item), one step per kit, refused on the wrong tier, the same or a higher tier,
  and while the core is crafting; the swap takes the item out first, removes the old block entity (it caches its tier),
  sets the next block with the same facing, puts the item and the single-item mode back and makes the core rescan.
- Three fusion recipes under `recipe/injector_kit/` behind `injectorKits`, guide page in both formats, three quests
  (invisible while off), JEI info page (family `injector_kit`), lang keys: all there.
- FEATURES.md: 65%, every point `?`, point 8 `-`, wiki `?`. No GameTest, no unit test.

## Scope and plan

1. Code gaps and edge cases (checked against DE's `CraftingInjector`, `TileFusionCraftingInjector`,
   `TileFusionCraftingCore`):
   - wrong tier (a step below missing) and the same or a higher tier: refused, action-bar line, kit and item kept;
   - a busy injector: its core's `isCrafting()` (the injector's `corePos` points at the core that runs it): refused,
     the craft goes on, the item stays. A crafting core never rescans (`updateInjectors` returns early), so the flag is
     the whole check;
   - the item inside: taken out before the swap so DE's removal drops nothing, put back in the new tile (stack mode, 64
     items, kept too), dropped only if the new block somehow has no tile;
   - the core: `inventoryChanged()` rescans and links the new tile (`setCore`), so the core sees the new tier at once;
   - **fixed:** adventure mode upgraded injectors (`onItemUseFirst` runs before vanilla's building checks). Now the kit
     passes (a plain item there). Claims and spawn protection were already checked before the item is asked.
   - **fixed:** the client always answered SUCCESS, so a refused kit swung the arm. It now asks the same pure
     `refusal()` (block tiers and the core's crafting flag are synced) and answers FAIL; the server still decides.
2. GameTests (`src/gametest/.../injector/InjectorKitGameTests.java`, 6 tests).
3. Guide page (GuideME `.md` and Patchouli `.json`): a "Good to know" part for the above.
4. Wiki source `docs/wiki/injector-kits.md`, with a ready card for `site/index.html` / `site/block.html` once issue
   #5's resync of `site/` is merged (`site/` is not edited here, so that merge stays clean).
5. FEATURES.md row and a note, honestly. Jade: none (an item; the injector's own Jade/HUD line is DE's). Quests: the
   three are already there, invisible while off.

## GameTests

The kit is used through `Item.onItemUseFirst` with a `UseOnContext`, as the game does before the block's own
right-click, by a NeoForge fake player. A real craft needs a recipe and power, so the busy test sets DE's private
`crafting` flag by reflection and checks in the same tick (the core's tick cancels a craft with no recipe).

| Test | Checks |
|---|---|
| `injector_kit_upgrades_in_place` | Drake to Wyvern to Draconic to Chaotic: facing, the diamond inside, single item mode, a fresh tile with the new tier, one kit used each; stack mode with 64 items; nothing dropped |
| `injector_kit_refuses_wrong_tier` | Draconic and Chaotic kits on a Drake injector: FAIL, block, item and kit unchanged, the kit not put in the injector |
| `injector_kit_refuses_same_or_higher_tier` | every kit on an injector of its tier or higher: FAIL, nothing changed |
| `injector_kit_used_up` | the last kit leaves the hand empty; creative keeps it |
| `injector_kit_waits_for_crafting_core` | linked to a crafting core: FAIL, craft not cancelled, item kept; idle: upgraded, the core lists the new tile, the tile knows its core, minimum tier Wyvern |
| `injector_kit_adventure_mode_does_nothing` | no building: PASS, nothing changed, kit kept |

## Numbers

No new numbers and no config of its own; the recipes are unchanged (the parts of DE's own upgrade step plus the core as
catalyst):

| Kit | Catalyst | OP | Injectors |
|---|---|---|---|
| Wyvern | Draconium Core | 32,000 | Drake |
| Draconic | Wyvern Core | 256,000 | Wyvern |
| Chaotic | Awakened Core | 8,000,000 | Draconic |

Only key: `features.injectorKits` (`false`) in `config/draconicascension-common.toml`.

## Switching it on (after Eli's test)

- One server: `injectorKits = true` in `[features]` of `config/draconicascension-common.toml`, then `/reload`.
- Release, one commit (`FeatureSwitchesTest` and `QuestFilesTest` check these together):
  - `Features.java`: `new Feature("injectorKits", false, "Injector Upgrade Kits (Wyvern to Chaotic)."),` becomes
    `new Feature("injectorKits", true, "Injector Upgrade Kits (Wyvern to Chaotic)."),`;
  - FEATURES.md row: `off` to `on`, point 11 `N` to `Y` (and the % for whatever Eli's test settled, 80 or more);
  - quest chapter `draconic_ascension.json5`: remove `"invisible": true,` from quests `30D4E69254A3FF27` (Wyvern kit),
    `3567DFD8C741B066` (Draconic kit) and `7F13C7B43C9FE121` (Chaotic kit);
  - `guide/fusion_crafting/injector_kits.md`: remove the paragraph starting `**Not craftable yet on most servers.**`;
  - `entries/fusion_crafting/injector_kits.json`: remove the page titled `"Not craftable yet"`;
  - FEATURES.md: drop "Wyvern, Draconic and Chaotic injector kits" from the "Their quests ... are invisible" sentence;
  - the site card (after issue #5): `st: "built"`, drop the "Not craftable yet" sentence and "off by default" chip, and
    take it out of the "Not craftable yet" page's `cards` list.

## What to test in game

1. Place a Drake injector facing a Fusion Crafting Core, sneak-right-click it to single item mode, put a diamond in.
   Right-click with a Wyvern kit: it becomes Wyvern, same facing, diamond still inside, still single item mode, one kit
   gone, smithing sound, purple "Injector upgraded to Wyvern". Repeat to Draconic and Chaotic.
2. Same with stack mode and a stack of 64 inside.
3. A Draconic kit on a Drake injector: gold "This kit only upgrades a Wyvern injector ..."; nothing changes, kit kept,
   the kit does not go into the injector, no arm swing.
4. A Wyvern kit on a Wyvern (and a Chaotic) injector: "already Wyvern or higher"; nothing changes.
5. Start a fusion craft and use a kit on one of its injectors mid-craft: "wait until the craft is done"; the craft goes
   on and finishes.
6. After an upgrade, start a recipe that needs the new tier with the same core at once: it starts (no rebuild needed).
7. Creative: the kit stays. Adventure mode: nothing happens.
8. Inside another team's FTB Chunks claim: refused by the claim, kit kept.
9. Dedicated server: all of the above; the block, the item inside and the beams look right on a second client.
10. The three kit icons held, in the inventory, in JEI (recipe and info page) and on the quest.
11. Balance: the three recipes against the pack's DE injector recipes.

## Decided (Tower, 2026-12-05, needs Eli review)

- **Adventure mode passes** (the kit acts as a plain item, which DE's injector would then take in like any item) rather
  than a refusal message. Vanilla's rule: no building in adventure.
- **Client mirrors the refusal** for the arm swing only; the server is the only one that changes anything or messages.
- **Busy = the core's crafting flag.** No extra check on the injector's own charge: DE sets it to 0 on cancel and only
  a crafting core charges injectors.
- **Creative keeps the kit** (unchanged, as before).
- **Wiki:** source in `docs/wiki/injector-kits.md` plus a ready card for `site/`; `site/` itself not edited on this branch
  because issue #5 replaces those pages. Point 4's wiki stays `?` until it is published.
- **75%:** points 6, 8, 9, 10 now Y; 1, 2, 3, 5, 7 still need the game. The FEATURES.md note sits after the second table,
  not before the first like issue #7's, so the two branches only touch next to each other in the table rows.
