# Advanced Dislocator Pedestal: the "Riftglass" design (Fable), v3: angled panes + stepped pedestal

Mockup: `pedestal-fable.html`. It is self-contained: the textures are inlined as data URIs, and only three.js r128 loads from cdnjs. New texture assets are in `pedestal-fable/`. `source-template.html` and `gen.py` rebuild the page.

**v3 changes:** (1) the pedestal is rebuilt in the stepped Gemini style with the orb on top as the power crystal (see Pedestal). (2) As in v2, every portal now stands **along the radius-3 circle and faces the pedestal squarely, at any angle**. The visible pane is turned freely. The walk-through trigger cells stay ordinary grid blocks underneath it. Wyvern and Drake look the same as v1, because their spots already sit on the axes. Draconic and Chaotic change.

## The idea in one line
Each portal is a **thin pane of living, full-bright energy in a dark draconium frame**. The panes stand **tangent to a true radius-3 circle**, each facing the pedestal. A **glowing floor ring** ties them to a stepped draconium pedestal crowned by a glowing orb, which is both the power crystal and DE's beam point.

## Why it looks wrong today (from the code and the 2026-11-30 screenshots)
1. **Thick black slabs.** The blockstate uses DE's `draconicevolution:block/portal/portal` model, whose faces sit at 4 and 12 px, so the slab is 8 px thick. DE's `portal.png` is near-black, and DE hides that with `TilePortal.ClientEffects` swirl particles, which we didn't copy. DE's own portal is just as black at night (screenshot `14.27.14`).
2. **They vanish at night.** It is a chunk-lit model with no emission.
3. **Only 1 of 5 showed a picture, and faintly.** First, `PortalPictureRenderer` draws nothing when `PointPicture.get()` is null, so those portals stay plain black. Second, the picture quad sits 0.004 outside DE's face, which is in a chunk layer drawn after the BER's `entityCutout`. That most likely darkens it (my hypothesis). Dropping DE's model fixes both.
4. **A square ring.** `PedestalLogic.layout` uses the middle 5 cells of each side of a 7×7 square. The mockup's "Current 1.7.0" option ports that code for comparison.

## The parts

### Pedestal block, v3 (stepped body in the Gemini style, orb on top). Top of the orb's gyro rings at y 1.495.
The user picked the pedestal from Gemini's entry for its small stepped blocks of shading and the orb on top. This is the same silhouette, rebuilt from **block-model elements on the 16 px grid** with the real DA/DE textures. Dark draconium (`foot`) and mid grey (`column_<tier>`) alternate step by step, so Minecraft's face shading (up 1.0, N/S 0.8, E/W 0.6) breaks the body into small shaded blocks. The tier shows only in the trim.

**Model `models/block/pedestal/base.json`, v3 (all coordinates in px; `#trim` = `column_<tier>` with `"uv": [0, 4, 16, 5]`, its full tier-colour line):**
| # | Element | from → to | Faces |
|---|---|---|---|
| 1 | Plinth | 0,0,0 → 16,2,16 | all `#foot` |
| 2 | Trim band | 1,2,1 → 15,3,15 | sides `#trim`, up `#foot`; **full bright** |
| 3 | Lower collar | 2,3,2 → 14,5,14 | sides `#column`, up `#foot` |
| 4 | Step | 3,5,3 → 13,6,13 | sides and up `#foot` |
| 5 | Core | 4,6,4 → 12,11,12 | **front (north) `#gauge` with `"uv": [4, 5, 12, 10]`** (the window lands exactly on the face), other sides `#foot` |
| 6 | Trim strips ×3 | back 7,6.5,12 → 9,10.5,12.5 · west 3.5,6.5,7 → 4,10.5,9 · east 12,6.5,7 → 12.5,10.5,9 | all `#trim`; **full bright** |
| 7 | Neck | 3,11,3 → 13,12,13 | all `#foot` |
| 8 | Cradle plate | 1,12,1 → 15,13.5,15 | sides `#plate_side` (tier line), up `#top` (tier rune), down `#foot` |
| 9 | Claws ×4 | 1,13.5,1 → 4,16,4 (and the 3 mirrors at x/z 12–15) | all `#foot` |
| 10 | Claw caps ×4 | 1.5,16,1.5 → 3.5,17,3.5 (mirrored) | all `#trim`; **full bright** |

That is 16 elements, all cubes, with no rotation. Collision/shape: plinth to cradle `Block.box(1, 0, 1, 15, 13.5, 15)` plus the claws, or just `0..16 × 0..17` as today. **Full bright trim**: on elements 2, 6 and 10 add `"neoforge_data": { "block_light": 15, "sky_light": 15 }`, which NeoForge supports per element. The trim then glows at night with no BER. The tier models (`drake.json` …) keep passing `foot`, `column`, `gauge`, `plate_side`, `top`, and add `"trim": "draconicascension:block/pedestal/column_<tier>"`.

**`PedestalRenderer` changes (BER):**
| Part | Look | Build |
|---|---|---|
| **Orb = power crystal (on top)** | At **y 1.36**: a bright core sphere (r 0.055, lite colour) inside a faceted shell (icosahedron r 0.095, tier colour, 55 %), with **two gyro rings** (r 0.135) turning on different axes and a halo. It spins faster while a portal is busy. | `LookGeo.sphere` (core) + 20 triangles (shell) + 2× `LookGeo.band` (rings), all `LookGeo.GLOW` with `FULL_BRIGHT`. The halo is DE's `particle/portal.png` on a camera-facing quad. Replaces the shard box. |
| **DE beam point** | The orb is where DE's relay beam lands. | **Change `new CrystalPort(this, opStorage, 1.1)` to `1.36`** in `PedestalTile`. DE reads `beamPos()`, so its beam follows. |
| **Dislocator** | Still floats and spins, now **in the cradle between the claws** at y 1.05 (0.32 block, about 0.89–1.21), under the orb. It turns faster while busy. Empty cradle when there is no Dislocator. | `submitItem(stack, ItemDisplayContext.FIXED)`, scale 0.4, `Axis.YP` spin, ±0.012 bob. |
| Claw tips | The existing spire crystals, moved onto the claw caps (y 18/16, at the claw centres ±0.34). Each beams up to the orb. | `CORNER` 0.4 → 0.34, `CRYSTAL_Y` 18/16, beam target `CORE_Y` = 1.36. |
| Gauge fill | A 2×4 px bar in the core's front window (x 7–9, y 6–10, z 12 + 0.002), height = stored / 10M. | `LookGeo.box`, needs `stored` in `State`. |
| Rift ring | When `channel != null`: a pink (`LookGeo.RIFT`) ring (r 0.2) tilted around the orb, plus 3 orbiting motes. No relay beam. | `LookGeo.band` + 3 small boxes. Needs `rift` in `State`. |
| Render box | It now draws up to 1.5 (plus the floor ring). | `getRenderBoundingBox`: `inflate(4, 0, 4).expandTowards(0, 1, 0)`, as before. |

`State` gains `stored` (float 0–1), `low` (bool), `linked` (bool), `rift` (bool) and `dislocator` (ItemStack copy). All of these come from fields the tile already syncs, or from one more synced byte for the power state.

**Power states** (orb, claw tips, beams, gauge and ring):
- **Filling**: tier colour pulsing at ~1.2 Hz, lite core, gyro rings bright, claw beams on, gauge rising in lite colour, ring at full brightness.
- **Low**: the orb shell flickers (random 15–100 %) and shifts towards red `#FF3030`. Beams drop out in random frames. Gauge bar is short and blinks red. Ring at 45 % with flicker. Trying to open **fizzles** (the marker blinks red, red sparks, no portal).
- **Not linked**: orb, rings and claw tips go grey (`SILVER`) and dim, with no beams, the ring grey at 22 %, and bursts of red sparks from the orb about every 0.4 s. The buffer still opens portals with what it holds.

**Cost**: the model is 16 elements, about 70 quads, baked into the chunk mesh (only when placed or changed). The BER adds roughly 60 more quads than v1's shard (sphere + shell + 2 rings), once per pedestal. Negligible.

**Risks**: `neoforge_data` light only affects the chunk mesh. Under shader packs it may render lit (it still looks fine, just not glowing). The gyro rings overlap the Dislocator's top corners for a frame when both turn edge-on. Keep the item scale ≤ 0.4.

### Floor ring + spot markers (`PedestalRenderer`, full bright)
A radius-3 line (2.4 px) over a soft 0.4-block band whose vertex colour falls to 0 at the edges. 36 rune dashes turn at r 2.43. Per spot, a threshold strip lies under the pane, **turned with the pane**, plus rune diamonds on the pedestal side. A comet runs along the ring from the front to a spot as it opens. Render box `inflate(4, 0, 4).expandTowards(0, 1, 0)`.

### Portal: what changes in v2
**The block model stays empty** (all `dislocator_pedestal_portal` states → a model with only a particle texture). Each cell is an invisible, collision-free trigger.

**Who draws a pane that spans several cells: one lead cell per portal.** I picked this over "the pedestal BER draws every pane" for these reasons:
- **Tablet portals** (`TabletPortals`, job 07, `kind` 1) use the same cells and have **no pedestal**. A lead-cell BER draws them for free. A pedestal-drawn design would need a second renderer for them.
- **Culling stays per portal.** A pedestal BER would need a 7×7×4 render box and could only cull the whole ring at once. Its section can also be out of view while the portals are in view.
- **The cells already carry the picture data** (`pic`, `owner`, `look`), synced through `PedestalPortalTile.picture()`. v2 only adds pane geometry to the lead cell.
- **Rise and sink are lifecycle-safe.** The lead is in the bottom row, which `rise()` places first and `sinkRow()` removes last.

The lead is the bottom-row cell that contains the pane's centre point. That cell is always one of the trigger cells, because the centre lies on the pane line. The lead cell syncs one more block of data: **`yaw`** (short, tenths of a degree), **`dx, dz`** (the pane centre's offset from the lead cell centre, in 1/16 px), **`widthPx`** (pane width after the end trim), **`rows`** (3) and **`tier`**. The other cells sync nothing new and their BER returns at once (one boolean check).

Per frame, the lead cell's BER turns the pose (`translate(dx, 0, dz)`, `mulPose(Axis.YP.rotationDegrees(yaw))`) and draws the **whole portal** in one go. Layers, on both faces of a pane 1 px thick:

| Layer | What | Render type |
|---|---|---|
| Rim | 2 px posts at both ends, a 1 px sill, a 2 px lintel, 4 px deep, foot texture, faces shaded 0.55 / 0.85. 1.2 px lite crystal nubs on top. | `entityCutout(foot)`, full bright |
| Base | Tier-dark fill at 96 %. **Never black.** Writes depth (see Risks). | `entityTranslucentEmissive(white)` |
| Surface A / B | Riftglass swirl (or Ripple / Starfield): two layers, B scrolling for parallax. | `entityTranslucentEmissive` / `eyes` |
| Loading band | A gradient band sweeping up every 0.8 s while loading. | additive |
| Picture | **One quad for the whole portal**, inset 3 px, alpha 0→1 over 0.5 s. | `entityTranslucent(pic)` |
| Shimmer, edge glow | Swirl at 10 % over the picture, plus `portal_edge.png` tinted. | additive |
| Energy edges | DE `energy_beam_<tier>` strip along the rim's inner edges. | `entityTranslucentEmissive(DE tex)` |
| Flash | White, 1→0 over 0.3 s on OPEN. | additive |

**Rise and sink:** the lead knows the client tick it was born (`onLoad` on the client) and draws pane height `min(3, (now − born) / 4 ticks)`, which is smooth even though rows arrive every 4 ticks. Sinking needs a synced `closing` tick on the lead, sent when `PedestalTile` starts the close; it then shrinks over `3 rows × SINK_TICKS`.

**Sparks:** DE's `ParticlePortal`, tinted, spawned by the **lead** along the turned pane, with DE's distance falloff (`rand(dist²/5)`).

**Light:** `lightLevel(s -> s.getValue(OPEN) ? 10 : 6)` on every trigger cell, so the ground really lights up at night.

### Triggers: no gap you can step past, and no phantom trigger
1. **Trigger footprint (grown):** the trigger cells are **every grid cell the pane's centre line passes over**. That is a supercover of the line, sampled 200 times along the pane in the mockup; in Java, use the same sampling or an Amanatides–Woo walk. Any point of the pane lies in a trigger cell, and the player's box (0.6 wide) covers far more than the pane's 1 px thickness. So whenever a player overlaps the pane, `entityInside` fires for a trigger cell. **No edge you can step past.**
2. **Pane trimmed at the ends:** the pane is drawn `w − 2 × trim` wide, with `trim` = 1 px. This keeps a pane end from just grazing the neighbouring cell, which would add a cell for nothing (for example Chaotic spot 0 at r = ±0.5). If two spots would then share a cell, both trims go up by 1 px and the layout runs again (up to 4 px). **Draconic needs 2 px (pane 28 px of 32).** All the others need 1 px. Still clashing at 4 px (only odd configs could do this) → fall back to today's square layout.
3. **Precise gate (no phantom trigger):** the cells now reach past the pane at the corners (a diagonal pane crosses only part of each cell), so the cell alone must not teleport. `PedestalPortalBlock.entityInside` → `PedestalTile.entered(entity, portal)` first checks the entity against the pane slab, server side, from the spot's own geometry: `|n·(p − c)| ≤ halfWidthEntity + 1/16` and `|t·(p − c)| ≤ paneWidth/2`. Here `p` is the entity's centre, `c` the pane centre, `n` the inward normal and `t` the tangent. Nothing new is synced for this. The tablet path does the same in `TabletPortals.entered`.

The page's **"Block grid + facings"** view shows exactly this: tinted squares are the real trigger cells, the white bar is the pane footprint, and the arrow is the front. The cell corners next to a diagonal pane are visible there, and the precise gate makes them inert.

### Picture, `PictureRules` and `PortalFace`
- **No more per-cell slicing.** The lead draws one quad with `PictureRules.cover(picW, picH, paneWidthPx/16, 3)`. `PortalFace.cell()` and the cell's `col/row/w/h` bytes become unused for pedestal portals. Keep them until tablet portals also move to a lead cell, then delete them.
- **`PortalFace.look`** decided which way an axis-aligned pane is viewed, to mirror u. With a turned pane, the front is always the side facing the pedestal (local +z = inward normal), and u runs to the viewer's right as seen from the pedestal. `look`/`flipped` are no longer needed for drawing. Anything else that reads `look` (for example arrival facing) should use `yaw` or its nearest cardinal: `look = round(yaw / 90) mod 4`, mapped to `PortalFace`'s S/W/N/E.
- **Ripple** is also one quad per portal now (simpler than v1's slicing).

### Surface options (switchable in the mockup)
1. **Riftglass ★ (recommended).** New `portal_swirl.png`: 16×16 frames × 16, grey and tileable, `frametime 3`. Tinted, two counter-scrolling layers. UV repeat = pane width × height, so it stays crisp on any pane width.
2. **Ripple.** New `portal_ripple.png`: 32×32 frames × 16, one quad per portal.
3. **Starfield.** Vanilla `RenderTypes.endPortal()` plus a tier tint at 22 %. It is screen-space, so turning the pane doesn't matter.
4. **Current 1.7.0.** Today's blocks and square ring, for before/after.

### Sequence (one spot)
| Phase | Time | Look | Where |
|---|---|---|---|
| Rise | 12 ticks | The rim and swirl grow from the floor, the comet runs, sparks go up. | `rise()` unchanged; the lead animates from its `born` tick. |
| Loading | 1–3 s | Swirl, scan band, edges pulsing at ~2 Hz. | `OPEN=false` |
| Open | — | Flash, then the picture fades in and the swirl drops behind it. | `OPEN=true` |
| Close | 9 ticks | The picture fades out, the pane sinks top-down, sparks fall. | `sinkRow()` + synced `closing` |

## Layout: circle of radius 3, pane turned to face the pedestal
New pure function `PedestalLogic.ringLayout(n, w, R)` (unit-testable, same `(r, f)` frame):
```
a_i     = 360·i/n           clockwise from the front seen from above; spot 0 dead ahead
centre  = R·(sin a, cos a)   (r, f)       yaw = a       inward normal n = −(sin a, cos a)
tangent t = (cos a, −sin a)  pane = centre ± t·(w/2 − trim/16)
trigger = supercover cells of that segment; trim = 1 px, +1 px per pass for spots that share a cell (≤ 4 px)
lead    = the cell containing the centre
```
`Spot` becomes `Spot(index, cells, yawDeg, centreR, centreF, paneWidthPx, lead)`. `alongRight` goes. `toWorld` still maps (r, f) to world. The yaw in world is the pedestal's facing yaw + `a`. The vertical extent is unchanged: 3 rows per column.

| Tier | # | Yaw | Pane centre (r, f) | Pane px | Trigger cells (r, f) | Lead |
|---|---|---|---|---|---|---|
| Drake 1×3 | 0 | 0° | 0.00, 3.00 | 46 | (−1,3) (0,3) (1,3) | (0,3) |
| Wyvern 4×3 | 0 | 0° | 0.00, 3.00 | 46 | (−1,3) (0,3) (1,3) | (0,3) |
| | 1 | 90° | 3.00, 0.00 | 46 | (3,1) (3,0) (3,−1) | (3,0) |
| | 2 | 180° | 0.00, −3.00 | 46 | (1,−3) (0,−3) (−1,−3) | (0,−3) |
| | 3 | 270° | −3.00, 0.00 | 46 | (−3,−1) (−3,0) (−3,1) | (−3,0) |
| Draconic 8×2 | 0 | 0° | 0.00, 3.00 | 28 | (−1,3) (0,3) (1,3) | (0,3) |
| | 1 | 45° | 2.12, 2.12 | 28 | (2,3) (2,2) (3,2) | (2,2) |
| | 2 | 90° | 3.00, 0.00 | 28 | (3,1) (3,0) (3,−1) | (3,0) |
| | 3 | 135° | 2.12, −2.12 | 28 | (3,−2) (2,−2) (2,−3) | (2,−2) |
| | 4 | 180° | 0.00, −3.00 | 28 | (1,−3) (0,−3) (−1,−3) | (0,−3) |
| | 5 | 225° | −2.12, −2.12 | 28 | (−2,−3) (−2,−2) (−3,−2) | (−2,−2) |
| | 6 | 270° | −3.00, 0.00 | 28 | (−3,−1) (−3,0) (−3,1) | (−3,0) |
| | 7 | 315° | −2.12, 2.12 | 28 | (−3,2) (−2,2) (−2,3) | (−2,2) |
| Chaotic 10×1 | 0 | 0° | 0.00, 3.00 | 14 | (0,3) | (0,3) |
| | 1 | 36° | 1.76, 2.43 | 14 | (1,3) (2,3) (2,2) | (2,2) |
| | 2 | 72° | 2.85, 0.93 | 14 | (3,1) | (3,1) |
| | 3 | 108° | 2.85, −0.93 | 14 | (3,−1) | (3,−1) |
| | 4 | 144° | 1.76, −2.43 | 14 | (2,−2) (2,−3) (1,−3) | (2,−2) |
| | 5 | 180° | 0.00, −3.00 | 14 | (0,−3) | (0,−3) |
| | 6 | 216° | −1.76, −2.43 | 14 | (−1,−3) (−2,−3) (−2,−2) | (−2,−2) |
| | 7 | 252° | −2.85, −0.93 | 14 | (−3,−1) | (−3,−1) |
| | 8 | 288° | −2.85, 0.93 | 14 | (−3,1) | (−3,1) |
| | 9 | 324° | −1.76, 2.43 | 14 | (−2,2) (−2,3) (−1,3) | (−2,2) |

There are no shared cells, and nothing comes within the 3×3 around the pedestal. Draconic's 2-wide panes each need 3 trigger columns (9 cells including height): the trim leaves 28 px, which straddles 3 columns. Draconic spot 0 now stands dead ahead, as at every other tier, so the v1 front walkway is gone; the gaps between pane ends are 0.68 blocks. If walking straight out of the front matters, use `a_i = 360·(i + ½)/n` for Draconic only. That shifts the trigger cells, so check it with the same clash test.

## Colours per tier (kept from `LookGeo`)
| Tier | Main `C` | Lite | Dark (surface base) | DE beam strip |
|---|---|---|---|---|
| Drake (Netherite, under Wyvern) | `#28AAFF` | `#AAE1FF` | `#001E3C` | `energy_beam_basic` |
| Wyvern | `#9448FF` | `#D7B6FF` | `#260C4E` | `energy_beam_wyvern` |
| Draconic | `#FF8A20` | `#FFD696` | `#4E1E00` | `energy_beam_draconic` |
| Chaotic | `#E21C3A` | `#FF8C96` | `#180208` (red on black) | `energy_beam_chaotic` |

## Cost with 10 portals open (v2)
- **Draw calls drop.** Only the **lead** cell draws: 10 BERs do real work instead of 48 (Draconic: 8 leads out of 72 trigger cells). The other cells' BER exits at once, and you could leave them without a BER by giving the lead its own block-entity type flag. That skips even the extract, but isn't needed.
- **Quads per lead**: ~10 layers × 2 faces + rim ~24 + edges 6 ≈ **50 quads per portal**, so ≈ 500 for 10 portals. Trivial.
- **Trigger cells go up**: Draconic 72 (was 48), Chaotic 54 (was 30). They are invisible, have no collision and tick once a second (the existing `PedestalPortalTile.tick` check). More cells = more `setBlock` calls on rise and sink and more light updates (one-off, not per frame). A pedestal now needs more free air to open (see Risks).
- **`entityInside` precise gate**: two dot products per entity per cell per tick, only for entities standing in trigger cells.
- **Particles**: unchanged budget, now spawned per lead (~1 spawn per pane-block every 8 ticks close up, ~150 alive worst case).
- **Pedestal BER**: unchanged (~180 quads).

## Risks (v2 additions marked ★)
- ★ **Render box and culling.** Each lead's `getRenderBoundingBox` must cover the whole turned pane: the AABB of the pane's 4 bottom corners ± the rim depth, from y 0 to 3 + 2/16, plus the 0.5-block pane-centre offset. Put it in the lead's tile (from its synced geometry) and keep it cached. Wrong boxes make panes pop out at screen edges. Cells in a neighbouring chunk section are fine, because only the lead draws.
- ★ **Sorting with turned panes.** Panes are tangent, so **none cross**: the closest ends are 0.68 blocks apart (Draconic). Through-the-ring views stack translucent layers from several BERs. The fix: the **base layer writes depth** (it is 96 % opaque anyway), so a near pane hides a far one correctly in either draw order. Additive layers are order-independent. The picture is drawn after the base in the same submit.
- ★ **Air needed.** Diagonal spots need more free cells. `rise()` never replaces non-air, so a block in a corner cell now blocks a portal that v1 would have opened. Keep the message for a blocked spot clear ("spot 3 blocked at x y z").
- ★ **Lead lost.** If the lead cell were removed early (`/setblock`, explosion), the portal turns invisible but keeps working. Only the lead draws, so the `PedestalPortalTile` one-second check already removes orphan cells. Add the reverse check: a portal whose lead is missing closes.
- ★ **Arrival and facing code** that reads `PortalFace.look` must switch to `yaw` (see above).
- ★ **Rotated quads and light.** All layers are full-bright (`0xF000F0`), so the turned normals don't affect shading. The rim shading is baked into vertex colour, not taken from normals.
- `entityTranslucentEmissive` under Iris/Oculus can look different; Starfield (`endPortal`) is the most fragile.
- The ring is flat at the pedestal's y, so it clips on hills.
- Java `Math.round` matches JS (both are floor(x + 0.5)). Pin the table above in a unit test.

## The "must" list, v1 → v2 (cut in this order; the first two lines fix the reported bugs)
1. **Must**: empty block model + **lead-cell BER** drawing the turned pane (base + Riftglass 2 layers + rim + picture as one `entityTranslucent` quad), full bright. Lead geometry synced (yaw, dx, dz, widthPx). *(v1: a per-cell BER drawing its own slice. Now one lead per portal, and the picture is no longer sliced.)*
2. **Must**: `ringLayout` (supercover triggers, end trim, clash test, fallback) + the **precise pane gate in `entered`** + the lead's `getRenderBoundingBox`. *(v1: `circleLayout` + `insetPx`. The precise gate is new and is a must: without it the corner cells teleport you without crossing the pane.)*
3. **Should**: the v3 stepped pedestal model (one JSON, 16 elements) + orb BER at 1.36 + `CrystalPort` beamY 1.36. Floor ring + markers turned with the pane. Power states on orb, ring and gauge.
4. **Nice**: energy edges, loading band, flash, edge glow, shimmer.
5. **Nice**: sparks, comet, smooth rise and sink (`born` / `closing` ticks), cell light level.
6. **Drop first**: Ripple and Starfield, Rift motes, the orb's gyro rings (keep core + shell), the back/side trim strips (element 6). Tablet portals can stay axis-aligned (yaw 0/90 through the same lead path) until later.

## Files
- `pedestal-fable.html`: the mockup. Use "Block grid + facings" and "Top-down view" to see trigger cells vs turned panes. Click a floor marker to toggle a spot.
- `pedestal-fable/portal_swirl.png` + `.mcmeta` and `portal_ripple.png` + `.mcmeta`: ready to ship.
- `pedestal-fable/source-template.html`, `gen.py`: rebuild the page.
