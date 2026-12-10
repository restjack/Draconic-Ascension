# Decorative blocks that connect (#71)

Status: built in this job (see "Done"). The owner said go on 2026-12-10 and asked the builder to pick the suggested
answers. Follow-up to the decorative blocks (#67).

## What connects

| Block (every tier) | How it joins | Group look |
|---|---|---|
| Rift lamp | Lamps of the same block next to it, on all six sides | One big lamp: the frame and the steel ring run round the outside of the group, the glow fills the inside. A 2 x 1 group is a capsule, 2 x 2 a rounded square, 3 x 3 and up a bigger one. |
| Rift rune stone | Rune stone of the same block, all six sides | A framed panel: a carved frame in the tier colour round the outside of the group, the stone and Rift veins run on inside. |
| Polished stone (building set) | Polished stone of the same block, all six sides | One big panel: the bevelled edge and the two tier bars run along the outside, plain polished stone inside. |
| Crystal lantern | Standing lanterns of the same block straight above or below | A taller pillar: one foot at the bottom, one glass column with a metal collar at each joint, one cap and crystal at the top. A lantern can now stand on a lantern of the same tier. |

Not changed: energy trim already joins like redstone dust, with corners and junctions (#67). Bricks, tiles,
chiseled stone, stairs, slabs, crystal lights, fences, gates, walls and pedestals stay as they are (walls, fences and
gates join the vanilla way already).

**Tiers never mix**: a block only joins the very same block (Drake lamp with Drake lamp). The old inverted lamp is
its own block, so it does not join a plain lamp.

## Options looked at (mockups in `docs/mockups/connecting-deco/`)

- **A. Nine-slice faces (picked).** Each face is cut in four quarters. A quarter looks at the two sides of the face
  it touches: neither joined = corner (the old look), one joined = edge, both joined = middle. So any group size
  (2 x 2, 3 x 3, 5 x 2, ...) gets corners at its corners, edges along its edges and a seamless middle.
  Built with plain blockstate properties (six booleans) and multipart models; no new mod, no custom model code.
  The edge and middle textures are made from each block's own texture by `tools/make_deco_connect.py`.
  `a-lamps.png`, `a-rune.png`, `a-polished.png`, `a-lantern.png`.
- **B. Fixed big tiles.** A 2 x 2 or 3 x 3 picture spread over the group, each block showing its part by its place in
  the world (x, z mod 2 or 3). Only fits groups of exactly that size; odd sizes cut the picture. `b-lamps.png`.
- **C. Edge strips only.** A plain frame strip drawn on the open sides, middles unchanged. Simplest, but the lamp's
  ring and glow stay one per block, so a group reads as a grid, not one piece. `c-lamps.png`.

## Rules (picked)

- **Old look kept.** The new properties are false by default, and all false is the old look, pixel for pixel. Old
  saves load unchanged; a placed block only joins when it or a neighbour changes (placing, breaking, a piston).
- **A lone face stays old.** Rune stone has no frame of its own, so a rune face with no joined side in its plane keeps
  the old look; a face that is part of a group gets the frame. Lamps and polished stone already have a frame, so for
  them the corner piece is the old texture.
- **Rune veins run on (#220)**: a joined rune face draws a seamless vein tile instead of the old veins. One vein
  crosses west to east, one top to bottom, and each leaves a side at the same point where it enters the opposite side
  (the start points of the tier's old vein), so veins run from block to block with no grid. Four variants per tier
  share those exit points and differ inside (bends, a short twig); the game picks one per block from its position
  random (vanilla weighted models: every quarter part lists the four in the same order, and the game seeds all parts
  of a block alike, so a block never mixes variants). The glow pulse moves one pixel a frame with a 16-frame cycle, so
  it runs on across edges too. No new blockstate property; a lone face keeps the old veins. Preview:
  `rune-field-16x.png`, `rune-field-32x.png`, `rune-field-64x.png` (per tier: a 4 x 4 wall, then the glow alone in
  frames 0 and 5). `RuneVeinTileTest` checks the exits at 16x, 32x and 64x.
- **Inner corners**: an L-shaped group has no frame piece in its inside corner (a face only knows its four sides,
  not the diagonal). Fine for panels and walls; noted for the in-game look.
- **Switch**: `[decorativeBlocks] connect` in `draconicascension-common.toml`, default true. False: new and changed
  blocks stay single (the old look); placed lanterns that stand on lanterns stay standing either way.
- **Lanterns**: only standing ones stack. Hanging lanterns keep the old look.

## Done in this job

- [x] Plan, options and preview pictures
- [x] Join rules (`deco/DecoJoin`), properties on the Rift lamp, rune stone, polished stone and crystal lantern
- [x] Art and models from `tools/make_deco_connect.py` (own art: cut from the blocks' own textures)
- [x] Config switch, tests (unit: rules and every blockstate against the rules; GameTests: groups, tiers, lantern
      stacks, switch off)

## Left

- [ ] Owner's in-game look: lamp groups (lit and off), rune panels, polished stone walls and floors, lantern
      pillars, in every tier; inner corners of L shapes.
- [ ] PC in-game pictures for the wiki (groups of each block).
- [ ] Later, if wanted: more blocks (tiles, chiseled stone), filled inner corners (needs diagonal info or a custom
      model), a sneak-place that keeps a block single.
