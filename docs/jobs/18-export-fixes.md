# Job 18: Fix the two render export failures

**Size:** small. **Start from:** `merge-main-16-17` (`53ddf19`, the merge of jobs 16 + 17 that becomes `main`). **New branch:**
`fix/export-failures`. **One step:** no plan needed, build directly.

## Why

Eli ran the job 13 export on DA 1.7.3 (2026-12-03, lean `DA Test` instance, NeoForge 26.1.2.126). 8 of 12 shape models and
79 of 81 screen shots were written. Two things failed; both are in the dev tools, not in gameplay.

### 1. Shape export: `dislocator_pedestal_portal_*` (all 4 tiers)

```
Shape export: dislocator_pedestal_portal_drake failed
java.lang.IllegalStateException: vertex count changed at frame 1
  at ...export.ShapeWriter.frame(ShapeWriter.java:79)
  at ...rift.client.ShapeExport.write(ShapeExport.java:134)
```

The loading swirl emits a different number of vertices per frame, and the file format stores uv and colour per vertex
once, so every frame must have the same count. A half-written `.bin` (no `.json`) is left behind.

**Fix:** keep the file format (the viewer reads it). Preferred: make the swirl's export emit a fixed vertex count per
batch, e.g. pad each frame to the batch's largest count with degenerate (zero-area) quads, or have the swirl draw a
fixed number of segments in export mode. Don't change how the swirl looks in game. Also: when a model fails, delete its
partial `.bin` so no half file is left.

### 2. Screen export: `compact_generator_draconic` and `compact_generator_chaotic`

```
Screen export: compact_generator_draconic failed to draw
java.lang.NullPointerException: Components not bound yet
  at net.minecraft.core.Holder$Reference.components(Holder.java:273)
  at net.neoforged.neoforge.fluids.FluidStack.<init>(FluidStack.java:181)
  at ...generator.CompactGeneratorTile.clientTank(CompactGeneratorTile.java:203)
  at com.brandon3055.brandonscore.client.gui.modular.elements.GuiFluidTank.getFluidStack(GuiFluidTank.java:140)
```

The export runs at the title screen, before any world has loaded, so registry data components are not bound yet, and
building a `FluidStack` throws. (Drake and Wyvern have no tank, which is why they worked.)

**Fix:** make the sample data for these shots safe at the title screen: e.g. `clientTank` returns `FluidStack.EMPTY`
or a cached stack when components aren't bound, or the `*Shots` class supplies the tank contents in a way that doesn't
build a `FluidStack` from an unbound holder. The shot should still show a partly filled tank if that can be done safely;
an empty tank is acceptable if not (say which). No gameplay change.

## Done means

- Both fixes, plus a unit test where it's cheap (e.g. ShapeWriter accepts a padded swirl / rejects nothing it shouldn't).
- `bash ./gradlew build --no-daemon` passes (expect 337+ tests).
- `docs/EXPORTS.md` updated if the portal rows change (frame count, padding note).
- Push only `fix/export-failures`. Report in the `docs/BUILDER.md` format, with "What to test" = the exact
  `shape-export.request` / `screen-export.request` prefixes Eli should run to re-export just these six
  (`dislocator_pedestal_portal`, `compact_generator_`), and the files they should produce.
