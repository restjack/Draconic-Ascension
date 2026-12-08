# DE art still on DA blocks (#70 leftovers)

Issue #70 gave DA's blocks their own art. This page lists every place a DA block, item or renderer still pointed at
Draconic Evolution's textures, models, OBJ meshes or shaders when the leftovers job started (main 654b50f), and
what each one became.

Found by searching `src/main/resources/assets/draconicascension` (every json) and the renderers in `src/main/java`
for `draconicevolution:`, `DraconicEvolution.MODID`, DE's texture constants and `DEShaders`.

`OwnArtTest` now fails if a DA asset json names a `draconicevolution:` texture or model, or if code points at a DE
texture, model, OBJ, GUI icon (`DEGuiTextures`, #174) or crystal / core / beam shader, outside its short exemption
list (the "Kept" rows marked "exempt" below).

## Table

| # | Where | What it used from DE | Now |
|---|---|---|---|
| 1 | Rift crystal portal rim (`rift/client/RiftModel.java`, `RIM`) | `draconicevolution:textures/block/draconium_block.png` | **Replaced**: `draconicascension:textures/block/rift_rim.png`, a dark violet panel with a small rune slot |
| 2 | Rift crystal beams (`rift/client/RiftBeamFX.java`) | DE's beam texture `textures/particle/energy_beam_highlight.png` (`CrystalFXRenderer.HIGHLIGHT`) | **Replaced**: `textures/block/rift_beam.png`, same layout (beam across u 0.5..1, end glow in the corner). Still drawn by DE's effect renderer (its additive blend), which is code, not art |
| 3 | Compact Energy Core mini core (`gadget/client/CoreRenderer.java`) | `models/block/energy_core/energy_core_model.obj`, `energy_core_base.png`, `energy_core_overlay.png`, DE's energy-core swirl shader and its colour constants | **Replaced**: DA sphere `models/block/compact_core_sphere.obj`, `compact_core_inner.png` (pale plasma, tinted cyan / orange) and `compact_core_shell.png` (see-through swirl, emissive), both tinted in code. No DE shader |
| 4 | Fusion Conductor crystal, block (`fusion/RenderTileFusionConductor.java`) | DE's energy-crystal shader (`RenderTileEnergyCrystal.crystalType`, `DEShaders.ENERGY_CRYSTAL`) on the crystal | **Replaced**: `fusion_conductor_crystal.png` (ice-white facet, bright edges, small glyph), emissive and see-through, with a slow stepped pulse (`ConductorPulse`) |
| 5 | Fusion Conductor crystal, item (`fusion/RenderItemFusionConductor.java`) | DE's item crystal shader (`RenderItemEnergyCrystal.CRYSTAL`) | **Replaced**: same DA facet texture and pulse as the block |
| 6 | Fusion Conductor crystal mesh | DE's `crystal.obj` | Already DA's: hex crystal A from `tools/make_crystal_shapes.py` (73b4c55) |
| 7 | Fusion Conductor item model base | `draconicevolution:block/wyvern_relay_crystal` | Already DA's: `draconicascension:block/fusion_conductor` with DA's particle texture (73b4c55) |
| 8 | Ward Crystal core (`ward/client/WardModel.java`) | DE's energy-crystal shader (near look) | Kept for now, exempt. See "Picked for the owner" and "Still DE's (#174)" |
| 9 | Field Crystal (`fieldcrystal/client/FieldCrystalModel.java`) | DE's energy-crystal shader (near look) | Kept for now, exempt |
| 10 | Solar Crystal core (`solar/client/SolarModel.java`) | DE's energy-crystal shader (near look) | Kept for now, exempt |
| 11 | Rift crystal core (`rift/client/RiftModel.java`) | DE's energy-crystal shader (near look) | Kept for now, exempt |
| 12 | Crystal Catalyst (`catalyst/client/CatalystModel.java`) | DE's energy-crystal shader (near look) | Kept for now, exempt |
| 13 | Shared crystal cache (`client/CrystalCache.java`) | DE's energy-crystal shader, for rows 8-12 | Kept for now, exempt (goes when rows 8-12 go) |
| 14 | Drake pickaxe, sword, bow, chestpiece 3D models (`drakegear/client/DrakeGearClient.java`) | DE's modular tool models (DE's OBJ meshes, baked by DE's `ModularToolItemModel`) | Kept: the skins are DA's own (`tools/make_drake_gear_art.py`, shipped under the `draconicevolution` namespace because DE's renderer reads them there). New meshes need real 3D art work: see "Still DE's (#174)" below |
| 15 | Crystal network link beams between DA and DE crystals | DE draws them itself (DE's network effect) | Kept: DE's own effect for its own energy network, not DA art |
| 16 | Celestial Manipulator screen icons (`celestial/client/CelestialScreen.java`) | `DEGuiTextures` "celestial_manipulator/..." button icons | **Replaced** (#174): ten DA icons in the shared sheet, `ui/weather_*`, `ui/time_*`, `ui/skip_days` (`UiIcons.celestial(action)`), drawn by `tools/make_ui_action_icons.py`. Preview: `docs/mockups/art-de-leftovers/celestial-icons.png` |

Not art, so not counted: DE item ids in recipes, quests, guide pages and GameTests (for example
`draconicevolution:wyvern_relay_crystal` in the Fusion Conductor guide page), DE lang keys DA renames, and DE multiblock
ids the Core Monitor reads.

## How the new art is made

`python -I tools/make_de_leftover_art.py` draws all five textures and the sphere mesh from shapes and colour maths,
with plain zlib / struct PNG writing (no Pillow). It reads no DE, Brandon's Core or vanilla file. It also writes
`docs/mockups/art-de-leftovers/preview.png` (the five textures at 8x). The old art files are kept.

## Still DE's (#174)

#174 took the last three groups. Where each one stands:

1. **Crystal shader on the Ward, Field, Solar and Rift crystal cores and the Crystal Network Monitor (`catalyst` block)**
   (rows 8-13): waits for the owner's in-game look check of the Fusion Conductor crystal (row 4). Not switched and no
   switch prepared: each of the five renderers draws the shader twice (the cached block crystal through
   `CrystalCache.shader` and the item / far path straight through `DEShaders`), so a config switch would touch ten
   paths plus five new DA textures. Once the owner likes the Conductor look, do it in one go: a DA facet texture per
   crystal (same tool as row 4, `tools/make_de_leftover_art.py`), `cache.plain(DA texture, tint)` in place of
   `cache.shader(...)`, the same in each item path, then drop rows 8-13 from `OwnArtTest.CODE_EXEMPT`.
2. **Drake pickaxe, sword, bow and chestpiece meshes** (row 14): need real 3D art, so not faked here. DE's
   `ModularToolItemModel` bakes DE's OBJ meshes; the skins on them are already DA's. What a DA version needs:
   - four DA OBJ meshes (pickaxe, sword, bow, chestpiece), made in a 3D editor (Blockbench is enough), with their own
     UV layout on a 32 x 32 skin; the bow also needs its three pull stages;
   - the part groups split the same way the skin painter expects (handle / head; handle, bauble, hilt, blade; bow
     handle, arms; chest base, chevrons, plus the parts that glow), so `tools/make_drake_gear_art.py` can paint them
     from the new UVs;
   - a DA item model in `DrakeGearClient` that bakes the DA OBJs (held and in hand transforms copied from the old
     look), the glowing parts drawn with DA's own emissive render type (no DE shader);
   - a worn chestpiece layer for the player body, in place of DE's model behind `DummyHumanoidModel`.
   For the PC hub: the four meshes and their in-game look (held, first person, worn) are an art job for the owner's
   PC; the code to load them is small once the OBJ files exist.
3. **Celestial Manipulator screen icons** (row 16): done, DA's own icons.

## Picked for the owner

- **Replace DE's crystal shader everywhere, or only on the Fusion Conductor?** Picked: only the Fusion Conductor now
  (DA texture + slow pulse). Other options: switch Ward, Field, Solar, Rift crystal and Catalyst too (one line each:
  `cache.plain(DA texture, tint)` in place of `cache.shader(...)`), or write a DA GLSL shader. The owner sees the
  Conductor in game first; the five others follow if the look is right.
- **Compact Core shell: keep DE's swirl shader with a DA texture, or no DE shader?** Picked: no DE shader; a DA swirl
  texture on a slightly bigger sphere, tinted, turning the other way. Other option: DE's core shader with the DA
  overlay (moves more, but still DE's shader).
- **Rift rim colour.** Picked: dark violet (close to the old draconium purple). Other options: steel like the inner
  rings, or the tier colour.
