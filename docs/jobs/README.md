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
| 02 | `02-compact-generator.md` | Compact Generator | B | built 2026-11-29, `212fe59` on `feat/compact-generator`, hub-reviewed; needs in-game test |
| 03 | `03-chaos-crop.md` | Chaos crop: seeds, crux, feeder, AgriTech planters | C | queued |
| 04 | `04-drake-gear.md` | Drake gear from Netherite | C | queued |
| 05 | `05-pedestal-core.md` | Pedestal part 1: block, power, portals | C | queued |
| 06 | `06-pedestal-ui.md` | Pedestal part 2: screens + radial wheel | C | queued, after 05 reviewed |
| 07 | `07-tablet.md` | Draconic Tablet (Curio, hotkeys, quick wheel) | C | queued, after 06 reviewed |
| 08 | `08-snapshots.md` | Portal snapshots | C | queued, after 07 reviewed |
| 09 | `09-draconic-sensor.md` | Draconic Sensor | B | queued |
| 10 | `10-draconic-scythe.md` | Draconic Scythe | B | queued |
| 11 | `11-celestial-manipulator.md` | Celestial Manipulator tiers | B | queued |
| 12 | `12-mob-grinder.md` | Mob Grinder upgrades | B | queued |

Section D (Crystal Network Map, progression guide pages) has no brief yet.

When a job is done, the hub sets its state here (done + commit) and records the result in its private task list.
