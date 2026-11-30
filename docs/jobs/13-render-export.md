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

### Decided in step 1 (Eli 2026-11-30, plan approved with every recommendation)

**Files**
- Change:
  - `rift/client/ShapeExport.java` becomes a generic runner. It stays at that path, and `register()` is still called from `RiftClient`.
  - `monitor/client/ScreenExport.java` gets the 4 new `SOURCES` entries; its prefix filter moves into the shared class below.
  - Generator, Grinder and Pedestal renderers get the refactor in point 2.
- Add:
  - `export/ExportFilter` (pure prefix rule) and `export/ShapeWriter` (pure frame bookkeeping, `.bin` and JSON in a fixed field order). Only pure helpers go in `export/`.
  - Shape sources: `rift/client/RiftShapes` (today's Rift code moved as is), `GeneratorShapes`, `GrinderShapes`, `PedestalShapes`.
  - Screen sources: `GeneratorShots`, `GrinderShots`, `CelestialShots`, `gadget/client/SensorShots`.
  - Tests: `ExportFilterTest`, `ShapeWriterTest`.
  - Docs: `docs/EXPORTS.md`, linked from the README.

**Generic ShapeExport**
- A `SOURCES` string array of class names, each with `static List<ShapeExport.Source> sources()`, looked up by reflection; a missing class is skipped.
- `Source`: `name`, `frames`, `ticksPerFrame`, `head(JsonObject)`, `emit(MultiBufferSource, frame)`, `perFrame(frame)`, `tail(JsonObject)`.
- Request file: empty means export everything; otherwise it holds name prefixes. This prefix rule is new.
- The JSON field order stays exactly today's: block, tier, colour, flow, frames, ticksPerFrame, batches, portalMatrix, portalRadius, beam. Still written compact with Gson.
- The `.bin` stays float32 little-endian xyz per vertex, frame after frame, with the vertex-count check.
- **The Rift Crystal output must stay byte-for-byte the same.** `ShapeWriterTest` keeps a verbatim copy of today's write loop (`ShapeExport.java:56-121`, on plain arrays) and checks that the `.bin` bytes and the JSON string match `ShapeWriter`'s on the same frames.
- Eli checks it in game with sha256: two runs on the 1.7.0 jar (to prove the output is deterministic), then the new jar must give the same hashes.

**Renderers** (no change in game)
- Move each geometry lambda into a static `part(pose, vertexConsumer, State)`. OBJ models load in a static holder. `submit()` calls the same code.
- The export builds `State` directly, then calls the parts with `capture.getBuffer(type)`.

**Shapes**
- 200 frames at 1 tick each, for every model; a small jump at the loop point is OK.
- Pedestal: `dislocator_pedestal_drake`, `_wyvern`, `_draconic`, `_chaotic` (powered, idle), plus `dislocator_pedestal_draconic_active`. Pedestal time is set per frame.
- Generator: one `compact_generator` file at Normal fan speed; the meta lists the speed per mode. Block-atlas UVs are mapped to 0..1 on `generator_2.png`, and the texture is named in the meta.
- Grinder: one `mob_grinder` file at Draconic: fan at full speed, swords striking a sample target 2 blocks out at the Draconic interval. The kill zone goes in the meta as `area`.

**Screens** (15 shots)
- GeneratorShots: `compact_generator_drake`, `_wyvern`, `_draconic`, `_chaotic`.
- GrinderShots: `mob_grinder_wyvern`, `_draconic`, `_chaotic`, `_filter`. The big-filter flag is set by reflection (`ScreenExport.setField`).
- CelestialShots: `celestial_manipulator_wyvern`, `_draconic`, `_chaotic`.
- SensorShots: `sensor_drake`, `_wyvern`, `_draconic`, `_chaotic`.
- PedestalShots and TabletShots stay as they are.

**Answers**
1. Generator and grinder exports are for the private viewer only; the public viewer keeps its stand-ins. The pedestal is all DA and can be published. `docs/EXPORTS.md` must say that generator, grinder and rift_crystal output contain DE models and must not go on the public site.
2. Older animated blocks (Solar, Ward, Field, Catalyst, Charger, Magnet, Compact Core) are a later job of their own, not part of 13.
3. Both request files present: shapes run first without quitting, then screens, then the game quits.
4. ShapeExport stays at `rift/client/ShapeExport.java`.
5. 200 frames everywhere.
6. All 4 generator tiers get a screen shot.
7. A new `docs/EXPORTS.md`, linked from the README.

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
