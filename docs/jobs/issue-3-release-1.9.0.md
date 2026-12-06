# Issue #3: release 1.9.0 (prepare only)

Goal: get 1.9.0 ready so Eli only has to merge, tag, build, test on the server and publish. This job does **not**
merge into `main`, tag, make a GitHub release (not even a draft) or upload a jar.

Branch `job/issue-3-release-1.9.0`, made from `origin/job/issue-1-rift-list` (647fedb). That branch is
`feat/rift-tablet` (design A list, lid fix 07fe9a7) plus the issue #1 fixes, on top of `main` 914901d.

## What is on the branch

1. Merge of `origin/job/issue-4-finish-five` (5351564): server-safety fixes and our own Drake gear art for the five
   features. Merged with no conflicts.
2. Version 1.9.0: `gradle.properties` `mod_version` (the 1.8.x releases changed only that and `README.md`). Two code
   comments that said "1.8.3" (the Mob Grinder OP save fix, which never shipped as 1.8.3) now say 1.9.0.
3. Changelog: a 1.9.0 entry at the top of `## Changelog` in `README.md`, dated "unreleased: release date to come".
   The README's Install section now names the DE fork branch `release/1.8.0`, DE `unofficial-1.43`, Brandon's Core
   `port.6` and CodeChicken Lib `port.3` (it still said `release/1.7.1`, 1.42, port.5, port.2).
4. Release notes: `docs/releases/1.9.0.md`, the GitHub release body in the same shape as 1.8.x's (those lived only on
   GitHub). The SHA-256 line is a placeholder to fill after the release build.

Not merged here (Eli chooses): the other batch branches, below.

## Other batch branches: what each would add, and known conflicts

Each was test-merged onto this branch (alone, then all in a row) with `git merge-tree` and a throwaway worktree. All
are based on `main` 914901d.

| Branch | Would add to 1.9.0 | Conflicts |
|---|---|---|
| `job/issue-17-guide-what-da-adds` (84d59d6) | "What Draconic Ascension adds" guide section (GuideME + Patchouli), one page per Draconic category; wiki page; `WhatDaAddsGuideTest` | none alone; `site/index.html` with #5 |
| `job/issue-5-wiki-fixes` (b74b698) | Wiki and `site/` source caught up: config paths in `config/` for scythe, soulbound, rift charging; five feature pages at 90%; Tablet and Terminal screens; CodeChicken Lib port.3 note; `SiteLinksTest` | `docs/wiki/vault.md` (design A text from #1); `site/index.html` with #17 |
| `job/issue-13-advancements` (6414b50) | Advancement tab (tier cores, first Rift Crystal, Vault, tablet, Guardian respawned, Chaos crop); README row | `assets/draconicascension/lang/en_us.json`; a `DAGameTests.all()` line |
| `job/issue-7-soulbound` (c642122) | Soulbound fixes (fake players, late-cancel), 8 GameTests, guide and wiki; still off, 75% | `DAGameTests.all()` line |
| `job/issue-6-injector-kits` (60521fb) | Injector Upgrade Kit fixes (adventure mode, client refusals), 6 GameTests, guide and wiki; still off, 75% | `docs/FEATURES.md` row (with #7); `DAGameTests.all()` line |
| `job/issue-8-looting` (6989566) | Looting module GameTests, quests, guide, wiki; still off | `docs/FEATURES.md` row (against this branch's #4 rows); `QuestFilesTest` count; `DAGameTests.all()` line |
| `job/issue-9-sensor` (ba6b17e) | Draconic Sensor team privacy, unload and stale Rift signal fixes, 3 GameTests, quests, guide recipes, wiki; still off, 75% | `docs/FEATURES.md` row; `docs/ui/STYLE-CHECK.md`; `DistSafetyTest.java` (against #4's new checks: keep both); quest lang `chapters/draconic_ascension.json5` (with #8); `QuestFilesTest` count; `DAGameTests.all()` line |
| `job/issue-14-teams` (cd5aab2) | One owner / team model for every owned block (56 files), Personal / Team / Public wording, `config/draconicascension-teams.toml` `protectOwnedBlocks` (off), 18 GameTests | `DAGameTests.all()` line |

How to resolve them:
- **`DAGameTests.all()`**: every branch (#7, #6, #8, #9, #13, #14) adds one `list.addAll(...)` line at the same spot.
  Keep all of them.
- **`docs/FEATURES.md`**: keep each branch's row text; the five feature rows from #4 stay as on this branch.
- **`QuestFilesTest`** "the feature-switch quests": this branch has 46. #8 and #9 each change it to 50 (+4 each). Git
  merges the two identical edits **without a conflict**, leaving 50: set it to **54** by hand after merging both, or
  the test fails.
- **`DistSafetyTest`**: keep #4's four checks and #9's additions.
- **`en_us.json`** (lang) and the quest lang file: keep both sides' keys.

If more branches go in, add their lines to the 1.9.0 changelog in `README.md` and to `docs/releases/1.9.0.md`.

## Merge checklist (combined test merge by the hub, 2026-12-06)

The hub merged this branch with #5, #17, #13, #7, #6, #8, #9, #14 and its own `fix/block-bases` as a scratch build, and all tests passed: 614 unit tests and 68 GameTests. When the branches go into main for real, apply these fixes during the merges:

1. `docs/wiki/vault.md` (#5 vs #1): keep #1's design A text. #5 describes the old screen.
2. `site/index.html` (#5 vs #17): keep #5's page, which replaced the whole file, then re-add #17's link (item 9).
3. `en_us.json` (#13 vs #1/#5): keep #1's three `jei.*` lines (rift_tablet, rift_terminal, remote_range_card) and #13's advancement keys.
4. Quests `chapters/draconic_ascension.json5` (#8 vs #9): keep both quest blocks. Close the first array with `],`.
5. `DistSafetyTest` (#4 vs #9): take `PACKAGES` from #9 (it includes `"sensor"`) and `JADE` from #4. Also add `"sensor", "sensor/Sensors.java"` to `CONFIG_OWNER`, or `numbersAreServerConfigs` throws a NullPointerException.
6. `docs/FEATURES.md`: "keep both" can duplicate rows. Take each feature's row from the branch that owns it (#4: the five; #6, #7, #8, #9: their own row).
7. `QuestFilesTest`: set the count to **54** by hand. #8 and #9 both change it from 46 to 50, and git merges those identical edits silently.
8. `DAGameTests.all()`: keep every branch's added line.

Site edits. `SiteLinksTest` requires `site/index.html` and `site/block.html` to be identical apart from the nav highlight, so make each edit in **both** files, after #5 and the others are merged:

9. #17's "More" link. Put it as the first `<a>` inside `<section id="more">` → `<div class="links">`:
   `<a href="https://github.com/restjack/Draconic-Ascension/blob/main/docs/wiki/what-da-adds.md"><b>What DA adds and changes</b><span>For each part of Draconic's guide (Fusion Crafting, Energy Core, Energy Transport, Equipment, Machines, Endgame): the DA blocks and items, what DA changes in Draconic, and which features are off by default.</span></a>`
10. #1's Rift Tablet and Rift Terminal cards. Replace the lines starting `{ cat: "Rift", st: "built", name: "Rift Tablet"` and `{ cat: "Rift", st: "built", name: "Rift Terminal"` with the text in `docs/jobs/issue-1-rift-list.md`, section "Site cards". The same text is in issue #1's comment. Only `what`, `use` and `tips` change.
11. Drake gear card (#4): in its `what` text, change "Held as Draconic's 3D models with a Drake glow, with Drake-blue icons in screens." to "Held and worn as Draconic's 3D models in our own graphite and Drake-blue skin, with matching icons in screens."
12. Off features (#6, #7, #8, #9): their site cards are snippets at the end of `docs/wiki/{injector-kits,soulbound,looting,sensor}.md`. Paste them in only when the site should show them.

Then publish: copy `site/*.html` to the root of `gh-pages`. Images, `gallery/` and `export/` are already there and unchanged.

## Steps for Eli (or the builder, if Eli says so)

Run in a checkout of `restjack/Draconic-Ascension` with `libs/` in place.

1. `git fetch origin && git checkout main && git pull --ff-only`
2. Optional: merge any of the branches above first (see the conflicts table), then run step 5's build.
3. `git merge --no-ff origin/job/issue-3-release-1.9.0 -m "Merge release 1.9.0 (Vault part 2/3, design A list, lid fix, five features)"`
4. In `README.md`, change `**1.9.0** (unreleased: release date to come)` to `**1.9.0** (YYYY-MM-DD)` and commit:
   `git commit -am "Release 1.9.0: changelog date"`
5. Build and test: `bash ./gradlew clean build runGameTestServer --no-daemon`. The jar is
   `build/libs/DraconicAscension-26.1.2-1.9.0.jar`. Get its hash: `sha256sum build/libs/DraconicAscension-26.1.2-1.9.0.jar`
   and paste it into the last line of `docs/releases/1.9.0.md`; `git commit -am "Release 1.9.0: jar SHA-256"`.
6. **Multiplayer server test before publishing.** On the server and on at least one player (two if possible): the
   1.9.0 jar, `Draconic-Evolution-26.1.2-3.1.4-unofficial-1.43.jar`, `BrandonsCore-3.2.1+26.1.2-port.6.jar` and
   `codechickenlib-4.7.0+26.1.2-port.3.jar` (all three from the DE fork's `release/1.8.0` build). Check:
   1. Join: no disconnect or mismatch error. Draconic sounds play (port.3 on the player).
   2. Vaults are craftable with no config change (on by default); a Vault opens and stores items.
   3. Rift Tablet: pair a vault, open it from range, from another dimension (Chaotic), Alt+V, right-click reopens the
      last vault. Rift Terminal on cable power lists your, team and Public channels. Remote Range card reaches a far
      vault. The second player can't open your Personal channel.
   4. Design A list: search, sort, filter chips, pin, rename, unpair (two clicks); nothing cut off at GUI scale 2 and 3.
   5. Vault lid: no flicker at the seam, single and double, every tier.
   6. The five features: the server checklist in `docs/jobs/issue-4-finish-five.md` (items 1-11).
   7. Server log: no errors from `draconicascension`.
7. If it all passes: `git push origin main`
8. Tag (annotated, like `v1.8.2`):
   `git tag -a v1.9.0 -m "Draconic Ascension 1.9.0" && git push origin v1.9.0`
9. Release with the DA jar only:
   `gh release create v1.9.0 build/libs/DraconicAscension-26.1.2-1.9.0.jar --repo restjack/Draconic-Ascension --title "Draconic Ascension 1.9.0" --notes-file docs/releases/1.9.0.md`
10. Optional, separate: upload `codechickenlib-4.7.0+26.1.2-port.3.jar` as a `restjack/CodeChickenLib` release (it is
    LGPL; only `port.2` is up there now). Then the README and release notes can link it instead of "take it from the
    build".

## Decided (Tower, 2026-12-05, needs Eli review)

- Version **1.9.0** in `gradle.properties` only; nothing else in the repo carries the version (1.8.0 and 1.8.2 changed
  only `gradle.properties` and `README.md`).
- Release notes go in a new `docs/releases/` folder, since older notes were only on GitHub. The file is the release
  body itself, ready for `--notes-file`.
- The changelog date reads "unreleased: release date to come", like the "(unreleased: ...)" form used before 1.8.0.
- The README Install section was brought up to the 1.8.0 build (branch `release/1.8.0`, DE 1.43, BC port.6, CCL port.3),
  since 1.9.0 needs CCL port.3 on players.
- Config path wording: server configs are in `config/`, and a copy in `<world>/serverconfig/` still overrides it (the
  same wording as #5's README change).
- "1.8.3" in two Mob Grinder comments changed to 1.9.0 (there is no 1.8.3).
- The five features' changelog lists #4's fixes and the job 23 fixes that never shipped (grinder OP save, Celestial
  server config, ritual chunk loading), because 1.8.2 had none of them.
- No balance numbers changed in this job.
