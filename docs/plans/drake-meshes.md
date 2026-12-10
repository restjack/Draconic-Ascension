# Own 3D models for the Drake tools and chestpiece (#180)

Status: built in this job (see "Done"). The owner said go on 2026-12-10 and asked the builder to pick the suggested
answers. Split from #174 item 2.

## Where it stood

- The Drake pickaxe, sword, bow and chestpiece are Draconic Evolution's modular items at the Draconium tier.
- In the GUI they show DA's own flat 16x16 icons (`items/drake_*.json`, `display_context` = gui).
- Everywhere else (hand, ground, item frame) `draconicascension:drake_tool` bakes DE's `ModularToolItemModel` at tier 0:
  DE's OBJ meshes, DE's tool shaders, and DA's skins (`textures/item/equipment/draconium_*.png` under the
  `draconicevolution` namespace, from `tools/make_drake_gear_art.py`).
- Worn, the chestpiece is DE's `ModularChestpieceModel` (DE's OBJ, DE's shaders), drawn by Brandon's Core's equipped
  item layer. The same model also draws DE's shield bubble when a shield module is on.

## What this job builds

1. **Held / ground / frame meshes**: Minecraft JSON element models (cuboids, Blockbench style), one per item, plus the
   bow's three pull stages with an arrow. Drawn by `tools/make_drake_meshes.py` from a part list (no 3D editor, no
   Pillow), textured with one new 32 x 32 DA parts sheet (`textures/item/drake_gear_parts.png`) in the Drake colours
   of `make_drake_gear_art.py` (graphite metal, Drake-blue trim, glowing blue gems). Glowing parts use the vanilla
   `light_emission` element field (no shader).
2. **Display transforms**: the vanilla `handheld` numbers for the pickaxe and sword (the meshes are laid out on the
   same diagonal as a 2D tool sprite), the vanilla `bow` numbers for the bow, and a small chest for the chestpiece.
   GUI keeps DA's flat icons, as now.
3. **Worn chestpiece**: DA's own cuboid model on the body and arms (`DrakeChestpieceModel`), with its own 64 x 64
   texture (`textures/entity/drake_chestpiece.png`), glowing gems drawn full bright. Drawn by a DA render layer built
   like Brandon's Core's. DE's model is kept only for DE's shield bubble (an effect, not art).
4. **Switch**: client option `[drakeGear] drakeLook` in `draconicascension-client.toml`: `OWN` (default) or `DRACONIC`
   (DE's meshes with DA's skins, exactly as before). Live: no restart.
5. **Pictures**: `tools/make_drake_meshes.py` also writes `docs/mockups/drake-meshes/*.png` (a plain-Python render of
   each mesh), and `tools/capture_wiki.py --only gear` shoots the real thing in game (PC only).

## Picked for the owner

- **Default look**: `OWN`, with `DRACONIC` one switch away. Other options: default `DRACONIC` until the in-game check;
  no switch at all.
- **How the meshes are made**: JSON cuboid models from a script. Other options: OBJ meshes from a 3D editor (PC art
  job); Java-built geometry.
- **Skin**: one new DA parts sheet with flat bevelled swatches. Other option: map the cuboids onto the old DE-layout
  skins (their UVs are DE's OBJ layout, so faces would land on odd pixels).
- **Glow**: vanilla `light_emission` 15 on gem and trace cuboids (held), full-bright light (worn). Other option: DA's
  own shader like the aurora crystals.
- **Shield bubble**: kept by drawing only DE's shield parts. Other options: drop it in the own look; draw a DA bubble.
- **GUI icon**: stays the flat 16 x 16 icon. Other option: the 3D mesh in the GUI too.
- **Option values**: an enum `OWN` / `DRACONIC` like the Celestial Manipulator's `look`. Other option: a true / false.

## Done in this job

- [x] Plan doc
- [x] Mesh generator, parts sheet, models for pickaxe, sword, bow (idle + 3 pulls), chestpiece item
- [x] Item JSON: switch between own meshes and DE's model
- [x] Worn chestpiece: DA model and texture, DA layer, DE shield kept
- [x] Client option, lang, docs (ART-DE-LEFTOVERS row 14), tests
- [x] Preview pictures and a capture step for the PC

## Left

- [ ] Owner's in-game look: each item in first person, third person, on the ground, in an item frame; the bow while
      pulling; the chestpiece worn (also over other armour and as a curio), with a shield module on; both values of the
      option.
- [ ] PC in-game pictures (`tools/capture_wiki.py --only gear`, both looks).
- [ ] Optional 3D art polish on the PC: rounder shapes (Blockbench), a painted skin per item instead of swatches, an
      animated glow.
