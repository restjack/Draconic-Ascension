# Job briefs

One file per builder job, written by the hub. A brief sits here until Eli starts it: in the DA builder chat he types
"Start job `docs/jobs/<file>`". Builder rules: `docs/BUILDER.md`.

| File | Job | State |
|---|---|---|
| `01-section-a-release-chores.md` | Section A: version 1.6.0 + README `libs/` list | queued |
| `02-compact-generator.md` | #7 Compact Generator (plan first, then build) | queued, starts after 01 |
| `03-chaos-crop.md` | #12 Chaos crop: seeds, crux, feeder, AgriTech planters (plan first) | queued, after 01 (and 02) |

When a job is done, the hub sets its state here (done + commit) and records the result in its private task list.
