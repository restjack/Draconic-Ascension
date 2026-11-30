# Job 14 step 1 plan: Riftglass v3 (approved by Eli 2026-11-30, all recommendations, clash workarounds as written)

This plan was read against `release/1.7.0` at 5e2df74 and checked against the 26.1.2 sources. The build starts from
`release/1.7.0` at 65ff3ae, which has job 13 (render export) merged. Keep job 13's `PedestalShapes` and the static
renderer parts working with the new renderer.

The circle layout reproduces the design note's table cell for cell: Drake and Wyvern panes are 46 px, Draconic 28 px
(2 px trim), Chaotic 14 px.

Textures in `14-assets`:
- `portal_swirl` is 16x256: 16 frames, frametime 3, interpolated.
- `portal_ripple` is 32x512: 16 frames, frametime 2.
- Ship only the swirl, as `textures/misc/portal_swirl.png` plus its `.mcmeta`.

## Files

### Add
- `pedestal/PortalPane.java`: pure pane maths shared by pedestal and tablet. A pane record (yaw, centre, widthPx,
  rows), the swept gate, the lead pick, and the render-box corners.
- `pedestal/client/PortalPaneRenderer.java`: the lead-cell renderer. It replaces `PortalPictureRenderer`.
- `models/block/pedestal/portal_empty.json`: particle texture only.
- `textures/misc/portal_swirl.png` plus `.mcmeta`.
- `PortalPaneTest`.

### Change
- **`PedestalLogic`**: a new `Spot` record, `ringLayout`, cell sampling and the clash test. The square layout stays as the
  fallback. Update `PedestalLogicTest`.
- **`PedestalTile`**:
  - Spot cells come from `Spot`. Lead data is set in `rise()`. The gate runs in `entered`.
  - `close()` sends a closing time. A portal closes when its lead cell is missing.
  - `CrystalPort` 1.1 → 1.36.
  - A power-state byte, plus a throttled sync of stored energy and state: at most every 10 ticks, only on change.
  - `axis()` and `face()` are removed.
- **`PedestalPortalTile`**: synced lead fields (lead, yaw, dx, dz, widthPx, rows, tier, and born / opened / closing
  times in server game time), plus a cached render box.
- **`PedestalPortalBlock`**: `AXIS` and the four `DRAW_*` properties go; `OPEN` stays. Invisible render shape.
  `entityInside` goes through the gate.
- **Light**: `Pedestals.java:331` sets cell light from `OPEN`: 11 open, 7 loading.
- **Models and textures**:
  - The portal blockstate has one variant, the empty model.
  - `base.json` is rewritten as the 16 stepped elements. The 4 tier JSONs add `"trim"`.
  - The window in `column_gauge_*.png` (x4) is emptied.
  - `PedestalBlock.java:32`: the shape follows the new silhouette.
- **`PedestalRenderer`**: rewritten. Keep job 13's `PedestalShapes` working: update it to drive the new parts.
  - Parts: orb, gyro rings, halo, claw crystals and beams, decorative Dislocator, gauge bar, Rift ring, floor ring with
    rune dashes, spot markers.
  - Power states, rotation by facing, and a new render box.
- **Registration**: `PedestalClient` registers the pane renderer, and `PictureClient.java:38`'s registration is removed.
- **`TabletPortals`**: lead and pane data, the gate, and tier colour.
- **Pictures**: drop `u()` and `v()` from `PictureRules`, and `cellSlices` from `PictureRulesTest`.
- **Docs**: `PedestalConfig` comments. The lang key `spot_blocked` names the position. Guide pages (GuideME and
  Patchouli) say "circle".

### Delete
- `PortalFace` and `PortalFaceTest`.
- `PortalPictureRenderer`.
- The `portal_loading` model and texture.

Size: about +1,600 / -450 lines.

## Six open points (answered)
1. **Clashes:** 16, listed below with their workarounds (approved).
2. **Picture slicing:** no longer needed. One quad per portal with
   `PictureRules.cover(picW, picH, widthPx/16, rows)` works at any yaw. The slice bytes are deleted now.
3. **Trigger footprint:** matches the note's rule; all 23 spots are reproduced.
   - The gate tests the entity centre: `|n| <= bbWidth/2` (0.3) and `|t| <= paneW/2`.
   - It also tests the segment from last position to current position, so fast entities (elytra) can't skip the slab.
   - The only way through without teleporting is outside a pane's ends (gaps of 0.68 or more). That is intended.
4. **Saves:** nothing to migrate.
   - Open portal lists live in memory only. Old cells load with the dropped properties set to defaults and remove
     themselves within 20 ticks.
   - 1.7.0 pedestals keep their NBT, links and spots. The beam height moves at once.
   - Only Draconic and Chaotic spots move in the world; order and wheel index are kept.
5. **Tests:**
   - The note's table, pinned per tier.
   - No shared cells and nothing inside the pedestal's 3x3, for R 2-8, n 1-20, w 1-5. 352 of the 700 combos fall back.
   - The fallback stays valid. One-portal spot. `toWorld` for 4 facings.
   - Gate pass and reject: corners, past the ends, swept crossing, at 0, 36, 45 and 72°.
   - The lead is in the bottom row. Tablet panes. The render box contains all 4 corners. The power-state rule.
   - The square-ring tests are kept as fallback tests.
6. **Files and size:** as above.

## Circle layout
- **Angles**: spot i sits at 360·i/n, clockwise from the front. Drake 0°, Wyvern 90° steps, Draconic 45°, Chaotic 36°.
  This matches `WheelGeo.mid`, so the ring and the radial wheel agree. Draconic spot 1 is dead ahead.
- **Trigger cells**: every grid cell the trimmed centre line crosses. Sample every 1/64 block plus both ends, with
  `floor(x + 0.5)`. That gives 3 cells per row, except the 4 on-axis Chaotic panes (1 cell each). Rows = config height.
- **Fallback** when panes clash: trim 1 px, raising it per pass up to 4 px; then width -1; then the square layout.
- **Lead cell**: the bottom-row cell that holds the pane centre. For even tablet widths, take index w/2.
- Cells stay collision-free.
- **Config keys are kept**: `ringRadius` is the circle radius, `width` is measured before the trim, `height` is the row
  count (synced), and the maximum is still 20 spots.
- **One-portal mode**: `Spot(0, [(0,1)], yaw 0, centre (0,1), 14 px)`, facing the front.

## Rendering
- **Layers**:
  - Rim: `entityCutout(foot)`.
  - Base: `entityTranslucent(white)` at 96%, which writes depth.
  - Swirl A and B: `eyes(swirl)`.
  - Picture: `entityTranslucent(pic)`, fading in over 0.5 s from the synced open time.
  - Additive extras: one cached `energySwirl`.
- **Both faces** are drawn as separate quads with an upward normal.
- **The picture is flipped on the outer face**, so it reads correctly from both sides.
- **Swirl animation**: the renderer steps the frames itself, frame = (gameTime / 3) % 16, with a crossfade to the next
  frame. One quad per row per layer. u repeats across the width. Layer B scrolls and mirrors.
- **No picture yet**: the full swirl over the tier-dark base, never black. The ripple texture is not shipped.
- **Night**: `eyes` and emissive layers ignore the lightmap. The rest use full-bright light (0xF000F0). Cell light 11 / 7.
- **FPS**: about 50-60 quads per portal, about 1,200 at worst. About 6 batches plus 1 per picture. The pedestal renderer
  is about 250 quads.

## Pedestal and orb
- **Model**: the 16-element `base.json`. The trim uses `light_emission` 15. The gauge window is on the north (front)
  face, at z 4.
- **Renderer** (rotated by `FACING`):
  - Orb at y 1.36: a `LookGeo` sphere core, a 20-triangle shell, 2 rings, and a halo from DE's `particle/portal.png`.
  - Claw crystals at y 18/16, ±0.34, beaming to the orb.
  - A decorative DE Advanced Dislocator item, always shown. There is no slot.
  - Gauge bar at z 4 - 0.002.
  - A Rift ring when a channel is set.
  - The floor ring and markers turn with each pane's yaw.
  - Render box: `inflate(3.5, 0, 3.5).expandTowards(0, 1, 0)`.
- **State** adds: stored (0-1), power state, rift, linked.
- **Power states**:
  - Not linked = no crystal link, no Rift channel and no capacitor.
  - Low = stored OP below the base opening cost (50,000).
  - Otherwise filling.
- **CrystalPort**: `PedestalTile.java:134` goes from 1.1 to 1.36.

## Tablet portals
- Same lead path, but no circle.
- The pane is axis-aligned and faces the opener (yaw = opener's facing + 180°), centred on the placement row.
- Widths 1-3 give 14 / 30 / 46 px. Height is 2-4 rows.
- Same gate, coloured by the tablet's tier. `TabletLogic.placements` is unchanged.

## The 16 clashes and their workarounds (approved)
1. **Design :78**: `entityTranslucentEmissive` doesn't write depth in 26.1.2.
   Fix: use `entityTranslucent` at full bright.
2. **Design :179**: the entity pipelines shade by normal.
   Fix: up-normal double quads, and `eyes` for the swirl.
3. **Design :105**: only atlas sprites animate.
   Fix: the renderer steps the frames.
4. **Design :35**: there is no `neoforge_data` light key in 26.1.2.
   Fix: vanilla `light_emission` 15.
5. **Design :44**: the gauge is placed on the back of the core.
   Fix: put it at z 4, and empty the gauge window (baked fill; the uv cut off row 10).
6. **Design :46**: the render box had no inflate.
   Fix: `inflate(3.5, 0, 3.5)` plus 1 up.
7. **Design :42 / State "dislocator"**: there is no slot.
   Fix: a decorative item.
8. **Design :90**: the black came from DE's texture, not the light level.
   Fix: full-bright rendering; cell light 11 / 7.
9. **Design :178**: only `PortalPictureRenderer` reads `look`.
   Fix: it goes with that renderer.
10. **Design :100**: the tablet moves in this job.
    Fix: delete the slice bytes now.
11. **Design :71**: height is configurable, 2-5 for the pedestal and 2-4 for the tablet.
    Fix: rows are synced from config.
12. **Design :86**: a client `onLoad` time replays the rise.
    Fix: use server game time, synced.
13. **Design :35**: the shape is not what is there today.
    Fix: the new shape follows the stepped silhouette.
14. **Design :82**: there is no `portal_edge.png`.
    Fix: a vertex-colour gradient on white.
15. **Design :126-127**: the circle clashes in 352 of 700 config combos.
    Fix: the fallback chain above.
16. **Design :79**: `energySwirl(tex, u, v)` builds a new render type on every call.
    Fix: one cached type, scrolling through UVs.
