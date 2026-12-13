# DE art still on DA blocks (#70 leftovers)

Issue #70 gave DA's blocks their own art. This page lists every place a DA block, item or renderer still pointed at
Draconic Evolution's textures, models, OBJ meshes or shaders when the leftovers job started (main 654b50f), and
what each one became.

Found by searching `src/main/resources/assets/draconicascension` (every json) and the renderers in `src/main/java`
for `draconicevolution:`, `DraconicEvolution.MODID`, DE's texture constants and `DEShaders`.

`OwnArtTest` now fails if a DA asset json names a `draconicevolution:` texture or model, or if code points at a DE
texture, model, OBJ, GUI icon (`DEGuiTextures`, #174) or crystal / core / beam shader, outside its short exemption
list. Since #174 no file may use or import DE's energy-crystal shader (`DEShaders`, `EnergyCrystalShader`,
`RenderTileEnergyCrystal.crystalType`, `RenderItemEnergyCrystal.CRYSTAL`) any more. The one exemption (#180) is
`drakegear/client/DrakeWornLayer.java`, which names DE's shield shader only to keep DE's shield bubble on DA's worn
Drake chestpiece (DE's effect for its own shield module, not art).

## Table

| # | Where | What it used from DE | Now |
|---|---|---|---|
| 1 | Rift crystal portal rim (`rift/client/RiftModel.java`, `RIM`) | `draconicevolution:textures/block/draconium_block.png` | **Replaced**: `draconicascension:textures/block/rift_rim.png`, first a dark violet panel with a small rune slot; since #441 a graphite rail with a glowing cyan channel ("Circuit rail") |
| 2 | Rift crystal beams (`rift/client/RiftBeamFX.java`) | DE's beam texture `textures/particle/energy_beam_highlight.png` (`CrystalFXRenderer.HIGHLIGHT`) | **Replaced**: `textures/block/rift_beam.png`, same layout (beam across u 0.5..1, end glow in the corner). Still drawn by DE's effect renderer (its additive blend), which is code, not art |
| 3 | Compact Energy Core mini core (`gadget/client/CoreRenderer.java`) | `models/block/energy_core/energy_core_model.obj`, `energy_core_base.png`, `energy_core_overlay.png`, DE's energy-core swirl shader and its colour constants | **Replaced**: DA sphere `models/block/compact_core_sphere.obj`, `compact_core_inner.png` (first a pale plasma; since #441 a nebula swirl: two soft spiral arms, thin bright threads and star specks, turning at half the old speed; tinted cyan / orange) and `compact_core_shell.png` (see-through swirl, emissive), both tinted in code. No DE shader |
| 4 | Fusion Conductor crystal, block (`fusion/RenderTileFusionConductor.java`) | DE's energy-crystal shader (`RenderTileEnergyCrystal.crystalType`, `DEShaders.ENERGY_CRYSTAL`) on the crystal | **Replaced**: first (#70) by `fusion_conductor_crystal.png` (ice-white facet, bright edges, small glyph) with a slow stepped pulse (`ConductorPulse`); since #174 DA's crystal shader in ice blue up close, the facet texture and pulse far away or with "Animated crystals" off |
| 5 | Fusion Conductor crystal, item (`fusion/RenderItemFusionConductor.java`) | DE's item crystal shader (`RenderItemEnergyCrystal.CRYSTAL`) | **Replaced**: same as the block (DA's crystal shader, #174) |
| 6 | Fusion Conductor crystal mesh | DE's `crystal.obj` | Already DA's: hex crystal A from `tools/make_crystal_shapes.py` (73b4c55) |
| 7 | Fusion Conductor item model base | `draconicevolution:block/wyvern_relay_crystal` | Already DA's: `draconicascension:block/fusion_conductor` with DA's particle texture (73b4c55) |
| 8 | Ward Crystal core (`ward/client/WardModel.java`) | DE's energy-crystal shader (near look) | **Replaced** (#174): DA's crystal shader in Rose, block and item. Preview: `aurora-ward.png` |
| 9 | Field Crystal (`fieldcrystal/client/FieldCrystalModel.java`) | DE's energy-crystal shader (near look) | **Replaced** (#174): DA's crystal shader in the tier's teal, block and item. Preview: `aurora-field.png` |
| 10 | Solar Crystal core (`solar/client/SolarModel.java`) | DE's energy-crystal shader (near look) | **Replaced** (#174): DA's crystal shader in the tier colour, block and item (both drawn through `emit`). Preview: `aurora-solar.png` |
| 11 | Rift crystal core (`rift/client/RiftModel.java`) | DE's energy-crystal shader (near look) | **Replaced** (#174): DA's crystal shader in the tier colour (or the Void's violet), block and item. Preview: `aurora-rift.png` |
| 12 | Crystal Network Monitor (`catalyst` block, `catalyst/client/CatalystModel.java`) | DE's energy-crystal shader (near look) | **Replaced** (#174): DA's crystal shader in green, block and item. Preview: `aurora-catalyst.png` |
| 13 | Shared crystal cache (`client/CrystalCache.java`) | DE's energy-crystal shader, for rows 8-12 | **Replaced** (#174): `CrystalCache.crystal` (block) and `CrystalCache.bind` (item) draw DA's `client/AuroraShader`; the plain `crystal_far.png` fallback stays for far away and "Animated crystals" off |
| 14 | Drake pickaxe, sword, bow, chestpiece 3D models (`drakegear/client/DrakeGearClient.java`) | DE's modular tool models (DE's OBJ meshes and tool shaders, baked by DE's `ModularToolItemModel`; worn: DE's `ModularChestpieceModel`) | **Replaced** (#180): DA's own models, held and worn, from `tools/make_drake_meshes.py`; DE's models stay one client option away (`[drakeGear] drakeLook = DRACONIC`), with DA's skins as before. See "Drake gear meshes (#180)" below. Previews: `docs/mockups/drake-meshes/` |
| 15 | Crystal network link beams between DA and DE crystals | DE draws them itself (DE's network effect) | Kept: DE's own effect for its own energy network, not DA art |
| 16 | Celestial Manipulator screen icons (`celestial/client/CelestialScreen.java`) | `DEGuiTextures` "celestial_manipulator/..." button icons | **Replaced** (#174): ten DA icons in the shared sheet, `ui/weather_*`, `ui/time_*`, `ui/skip_days` (`UiIcons.celestial(action)`), drawn by `tools/make_ui_action_icons.py`. Preview: `docs/mockups/art-de-leftovers/celestial-icons.png` |

Not art, so not counted: DE item ids in recipes, quests, guide pages and GameTests (for example
`draconicevolution:wyvern_relay_crystal` in the Fusion Conductor guide page), DE lang keys DA renames, and DE multiblock
ids the Core Monitor reads.

## How the new art is made

DA's crystal shader (#174; called "aurora" in its file and class names, which stay) is DA's own GLSL: `shaders/core/aurora_crystal.vsh` / `.fsh` and
`shaders/include/aurora_params.glsl`, run by `client/AuroraShader` (built on Brandon's Core's `BCShader`, the same
public base DE's crystal shader uses; nothing of DE's shader is copied). Parameters: tier colour, time in seconds,
distance (softer far away) and the crystal's own space (`client/AuroraLayout` has the offsets and periods). The first
look (#174, 2026-12-08) was two wavy light ribbons drifting up. Since #441 it is "Caustic veins" (the owner's pick,
mockup D): a calm web of soft light veins in the tier colour that drifts slowly up the crystal; time enters only as
whole periods of the hourly clock wrap, so there is no jump once an hour (`AuroraShaderTest`).
`python -I tools/make_aurora_preview.py` writes `docs/mockups/art-de-leftovers/aurora-<crystal>.png` (every tier left
to right; the bottom row 1.5 s later), but it still draws the first #174 ribbons, not the #441 veins.

`python -I tools/make_de_leftover_art.py` draws the beam, Conductor and core shell textures and the sphere mesh from
shapes and colour maths (since #441 the core's inner texture and the Rift rim are drawn by their own #441 maths, not
by this script),
with plain zlib / struct PNG writing (no Pillow). It reads no DE, Brandon's Core or vanilla file. It also writes
`docs/mockups/art-de-leftovers/preview.png` (the five textures at 8x). The old art files are kept.

## Still DE's (#174)

#174 took the last three groups. Where each one stands:

1. **Crystal shader on the Ward, Field, Solar and Rift crystals, the Crystal Network Monitor and the Fusion Conductor**
   (rows 4, 5, 8-13): done. The owner picked a DA shader in the "aurora" ribbon look (2026-12-08), with no look
   switch; #441 changed its look to "Caustic veins". Both draw paths of every renderer use it: the cached block crystal (`CrystalCache.crystal`) and the item / uncached path
   (`CrystalCache.bind`). The plain texture stays as the fallback far away and with the client option "Animated
   crystals" off. `OwnArtTest` has no exemptions left. In game the owner still checks each crystal and tier (list in
   the #174 report).
2. **Drake pickaxe, sword, bow and chestpiece meshes** (row 14): done in #180, see below.
3. **Celestial Manipulator screen icons** (row 16): done, DA's own icons.

## Drake gear meshes (#180)

`python -I tools/make_drake_meshes.py` writes DA's own models for the Drake gear, with no 3D editor and no Pillow:

- **Held, on the ground, in a frame**: Minecraft JSON element models (cuboids, as Blockbench writes them),
  `models/item/drake_mesh/{pickaxe,sword,bow,bow_pulling_0..2,chestpiece}.json`, built from part lists in the script.
  The tools lie on the same diagonal as a 2D tool sprite, so the vanilla `handheld` and `bow` display numbers fit;
  the chestpiece uses block-like numbers. Gems, the pickaxe's handle trace and the sword's fuller glow through the
  vanilla element field `light_emission` (no shader). The bow has an idle model and three pull stages with an arrow.
- **Texture**: one 32 x 32 sheet of bevelled swatches, `textures/item/drake_gear_parts.png`, in the Drake colours of
  `make_drake_gear_art.py` (graphite metal, Drake-blue trim, light-blue gems).
- **Worn**: `drakegear/client/DrakeChestpieceModel` builds plain boxes on the body and arms from
  `DrakeChestpieceLayout` (64 x 64 `textures/entity/drake_chestpiece.png`, painted by the script box by box); gems drawn
  full bright. `DrakeWornLayer` draws it on players, armour stands and humanoid mobs, built like Brandon's Core's
  equipped item layer, and keeps DE's shield bubble by running DE's model with every draw but the shield's dropped.
- **Switch**: client option `[drakeGear] drakeLook`: `OWN` (default) or `DRACONIC` (DE's models with DA's skins, as
  before #180). The item files pick with the condition `draconicascension:drake_own_look`; worn,
  `DrakeGear.Chestpiece.shouldRenderInSlot` tells Brandon's Core's layer to skip DE's model in the own look.
- **Inventory**: both looks keep DA's flat 16 x 16 icons.
- **Pictures**: the script writes `docs/mockups/drake-meshes/{pickaxe,sword,bow,chestpiece,worn}.png` (a plain-Python
  render; front as in the hotbar, then turned). In game: `tools/capture_wiki.py --only gear` (PC).
- `DrakeMeshArtTest` checks the item files, the meshes, the worn boxes against the texture and the switch.

## Picked for the owner

- **Replace DE's crystal shader everywhere, or only on the Fusion Conductor?** First pick (#70): only the Fusion
  Conductor (DA texture + slow pulse). Owner's decision (#174, 2026-12-08): DA's own crystal shader on every DA crystal,
  the Conductor included; the facet texture is now its fallback.
- **Fusion Conductor crystal shader colour (#174).** Picked: ice blue (0.55, 0.8, 1.0), close to its ice-white facet
  texture. Other options: white, or the cyan of its injector beams.
- **"Shaders off" (#174).** Picked: a client option "Animated crystals" (`animatedCrystals` in `[crystals]`, on by
  default) that shows the plain fallback everywhere; there was no shader switch before, only distance. Other option:
  no option, fallback only far away.
- **Compact Core shell: keep DE's swirl shader with a DA texture, or no DE shader?** Picked: no DE shader; a DA swirl
  texture on a slightly bigger sphere, tinted, turning the other way. Other option: DE's core shader with the DA
  overlay (moves more, but still DE's shader).
- **Rift rim colour.** Picked: dark violet (close to the old draconium purple); replaced in #441 by the graphite and cyan "Circuit rail". Other options: steel like the inner
  rings, or the tier colour.
- **Drake gear default look (#180).** Picked: DA's own models (`OWN`), DE's one client option away. Other options:
  DE's look by default until the owner's in-game check; no option at all. Further picks are in `docs/plans/drake-meshes.md`.
