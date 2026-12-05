# Job briefs

One file per builder job, written by the hub. Builder rules: `docs/BUILDER.md`.

## How the queue runs (Eli, 2026-11-29)

- Jobs run **one at a time, in the order below**. When a job's build is reported, the builder may go on to the
  **next job's step 1 (plan only)** without waiting to be told, and sends that plan to the hub.
- **Step 2 (build) of any job starts only after the hub replies with Eli's answers** to that job's plan.
- A job that starts "from `feat/...`" waits until the hub has reviewed the job before it.
- Eli can change the order or start a job himself: in the DA builder chat, "Start job `docs/jobs/<file>`".

## Queue

| # | File | Job | Section | State |
|---|---|---|---|---|
| 01 | `01-section-a-release-chores.md` | Version 1.6.0 + README `libs/` list | A | done 2026-11-29, `93aca03` |
| 02 | `02-compact-generator.md` | Compact Generator | B | built, `ab2f6bc` on `feat/compact-generator`; in `release/1.7.0` |
| 03 | `03-chaos-crop.md` | Chaos crop: seeds, crux, feeder, AgriTech planters | C | built, `f9f5b33` on `feat/chaos-crop`; in `release/1.7.0` |
| 04 | `04-drake-gear.md` | Drake gear from Netherite | C | built, `3e12cf5` on `feat/drake-gear`; in `release/1.7.0` |
| 05 | `05-pedestal-core.md` | Pedestal part 1: block, power, portals | C | built, `122bd43` on `feat/pedestal`; in `release/1.7.0` |
| 06 | `06-pedestal-ui.md` | Pedestal part 2: screens + radial wheel | C | built, `f4eee8b` on `feat/pedestal-ui`; in `release/1.7.0` |
| 07 | `07-tablet.md` | Draconic Tablet (Curio, hotkeys, quick wheel) | C | built, `5b8dc73` on `feat/tablet`; in `release/1.7.0` |
| 08 | `08-snapshots.md` | Portal snapshots | C | built, `60186aa` on `feat/portal-snapshots`; in `release/1.7.0` |
| 09 | `09-draconic-sensor.md` | Draconic Sensor | B | built, `53539d4` on `feat/draconic-sensor`; in `release/1.7.0` |
| 10 | `10-draconic-scythe.md` | Draconic Scythe | B | built, `05a8c10` on `feat/scythe`; in `release/1.7.0` |
| 11 | `11-celestial-manipulator.md` | Celestial Manipulator tiers | B | built, `71bbc96` on `feat/celestial-tiers`; in `release/1.7.0` |
| 12 | `12-mob-grinder.md` | Mob Grinder upgrades | B | built, `0163c9b` on `feat/grinder-upgrades`; in `release/1.7.0` |
| 13 | `13-render-export.md` | Render export (ShapeExport generic + new screen shots) | dev | built, `e921131` on `feat/render-export`; in `release/1.7.0` / `v1.7.0` |
| 14 | `14-pedestal-riftglass.md` | Pedestal + portal redesign (Riftglass v3) | C | built, `3817930` on `feat/pedestal-riftglass`; in `release/1.7.0` / `v1.7.0` |
| 15 | `15-feature-switches.md` | Feature switches: WIP features not craftable until done | dev | built, `81479f9` on `feat/feature-switches`; in `release/1.7.0` / `v1.7.0` |
| 16 | `16-quests-1-7.md` | Quests for the 1.7 features (+ Guardian Jade line, Drake bow pull textures) | dev | built 2026-12-03, `4ef2edc` on `feat/quests-1-7` (322 tests); merged to `main` `53ddf19` 2026-12-03; tested in game 2026-12-03, released in 1.7.4 |
| 17 | (plan `docs/jobs/17-plan.md` on the branch) | Chaos Crop, Pedestal, Tablet, Scythe to 100% (tests, tuning sync, tooltips, guides, pedestal distance cut-off) | dev | built 2026-12-03, `f72b595` on `feat/complete-four` (on top of 16; 337 tests); merged to `main` `53ddf19` 2026-12-03; tested in game 2026-12-03, released in 1.7.4 |
| 18 | `18-export-fixes.md` | Fix the two render export failures (portal pane shapes, Draconic/Chaotic generator shots) | dev | built 2026-12-03, `dd68588` on `fix/export-failures` (on `53ddf19`; 341 tests); not merged, re-export pending |
| 19 | `19-rift-vault.md` (on `main`) | Rift Vault, Rift Tablet, Rift Terminal (3 parts: vault + channels, tablet + terminal, upgrades + docs) | D | queued 2026-12-03, from `main` `9e75e91`; step 1 (plan) of part 1 first |
| 22 | `22-test-automation.md` (on `main`) | Less manual testing: Part C GameTests (builder); Parts A+B test bot upgrades + Rift Vault bot script (session on Eli's PC) | dev | queued 2026-12-05 from `main` `1a196e3`; Part C step 1 (plan) first |

Section D: job 19 (Rift Vault). Crystal Network Map and progression guide pages have no brief yet.

When a job is done, the hub sets its state here (done + commit) and records the result in its private task list.
