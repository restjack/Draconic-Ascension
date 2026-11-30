# Job 13: Render export for the new blocks and screens (dev tools)

**Size:** small-medium. **Start from:** `release/1.7.0`. **New branch:** `feat/render-export`.
**Code:** `rift/client/ShapeExport.java`, `monitor/client/ScreenExport.java` and the `*Shots.java` classes it lists.

## Why

The wiki's 3D viewer plays back what the real renderer draws (ShapeExport), and the wiki's screen pages are rebuilt
from in-game shots (ScreenExport). Both tools predate jobs 02-12, so none of the new blocks or screens can be exported.
Eli runs the export himself on his own game instance: drop the request file(s), launch once, the game writes the
files and quits. Nothing here changes gameplay.

## Decided

- **ShapeExport becomes generic.** Today it is hard-wired to the Rift Crystal (`RiftModel`). Make it a list of
  sources, the same way `ScreenExport.SOURCES` works: each source names one model, how to emit one frame, the frame
  count and any extra metadata (like the Rift Crystal's portal matrix and beam). The Rift Crystal export must give the
  **same files as today** (`rift_crystal.json` + `.bin`, same fields), so the existing viewer page keeps working.
- **Output per model:** `shape-export/<name>.json` + `<name>.bin`, same format as the Rift Crystal's.
- **Request file:** `shape-export.request`, as now. A non-empty request lists name prefixes, one per line, to export
  only those (same rule as `screen-export.request`).
- **ScreenExport:** add `*Shots` classes for every new screen from jobs 02-12 (sample data, every tab or page), and add
  them to `SOURCES`.
- Dev tools only: no recipes, items, lang for players, or config.

## Not decided yet (answer in the step-1 plan)

1. Which new blocks have their own animated renderer (BER or BC model) worth exporting, and which are plain block
   models the viewer can already load from the resource pack. List both.
2. How each animated renderer can be driven without a world (sample state per tier, like `RiftModel.emit(...)`), and
   any that can't without a refactor. Say how big that refactor is.
3. Frame count per model (the Rift Crystal uses 200 = 10 s) and which tiers / modes to export (all tiers, or one).
4. The list of new screens and pages to shoot, with the shot names.
5. Anything in the fork (DE renderers reused by the Compact Generator, Grinder, Celestial) that blocks this.

## Two steps: plan first

**Step 1, plan only (no code, no branch).** Read the two tools, the `*Shots` classes and the new blocks' client code on
`release/1.7.0`. Reply to the hub with: files to add or change, a one-line answer to every point above, and anything
that clashes with the code. Then stop: the hub takes the open points to Eli and replies. **Step 2** (build) starts
only after that reply.

## Done means (step 2)

- `ShapeExport` generic with the Rift Crystal output unchanged; new sources for the blocks the plan agreed.
- New `*Shots` classes for the agreed screens, in `SOURCES`.
- Unit tests for any pure logic (prefix filter, frame bookkeeping). `bash ./gradlew build --no-daemon` passes.
- A short "How to run the exports" section in `docs/` (dev client and a normal instance: where the request files go,
  where the output lands).
- Push only this job's branch. Report in the `docs/BUILDER.md` format. "What to test" = the list of files one export
  run should produce.
