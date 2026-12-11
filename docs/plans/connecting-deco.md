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
- **Inner corners (#221)**: see "Inside corners (#221)" below.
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
      pillars, in every tier; inner corners of L shapes (#221).
- [ ] PC in-game pictures for the wiki (groups of each block).
- [ ] Later, if wanted: more blocks (tiles, chiseled stone), a sneak-place that keeps a block single.

## Inside corners (#221)

Found in the in-game check of #71: in an L-shaped or stepped group the block in the concave corner is joined on two
sides of a face but not across the diagonal, so it drew a plain middle and the trim of the two edges stopped short,
leaving a gap. Now that quarter draws an **inside-corner piece** (CTM style) that closes the trim.

**How the game knows the diagonal.** A face quarter towards sides du and dv is an inside corner when du and dv are
joined but the block at du + dv (the diagonal in that face's plane) is not the same block. The diagonal is not in
the blockstate: the client looks it up while it builds the chunk mesh. A small client model
(`deco/client/InnerCornerModel`) wraps the baked model of every joining block: it asks `DecoJoin.innerCorners` which
quarters are inside corners and, for each, swaps the quarter's middle piece for the inside-corner piece (lamps and
polished stone), or lays the frame's inside corner over it (rune stone, so the #220 vein variant stays as picked).
No new blockstate property, no block entity: the blockstate count is unchanged and old saves load exactly as before.
A block placed or broken on the diagonal re-meshes the section around it (vanilla marks the neighbours dirty), so
the corner follows.

**The art.** Cut from each block's own pieces by `tools/make_deco_connect.py`, at 16x and in both HD packs: the
`_i` texture takes, for each pixel of a quarter, the edge piece whose edge is nearer (u or v), so the two edge trims
meet in a mitred inside corner and the middle stays as it was. Lamps (on and off, normal and inverted), polished
stone, and the rune stone's frame, in every tier. Models: one quarter-pair model per corner and look
(`models/block/deco/join/<block>/..._i`), loaded as standalone models. Preview:
`inner-corners-16x.png`, `inner-corners-32x.png`, `inner-corners-64x.png` (per tier: the lit lamp without inside
corners, then with them: lit lamp, unlit lamp, rune stone, polished stone); `a-lamps.png`, `a-rune.png` and
`a-polished.png` show it on their L shape too.

### Picked for the owner

| Question | Picked | Other options |
|---|---|---|
| Where the diagonal comes from | Client model looks it up at mesh time (no blockstate change) | 12 diagonal booleans (x 4096 states per block, far too many); one 4-bit "corners" property for the main plane (x 16 states, ~57k new states, wrong on 3D groups) |
| Inside-corner look | Mitred join of the two edge trims, cut from the block's own pieces | A hand-drawn bracket or stud in the inside corner (needs new art per tier and pack) |
| Rune stone | Only the frame gets an inside corner; the veins keep their #220 tile | Redraw the vein tile per corner |
| Thick (3D) groups | Only the diagonal in the face's plane counts, like the side rule | Also check the block in front of the diagonal (full CTM) |
| Switch | Follows `[decorativeBlocks] connect` (no joined sides, no inside corner) | A separate client option |

### Scope of this job

- [x] Plan
- [x] `DecoJoin.innerCorners` rule and unit tests (`DecoJoinTest`, `DecoJoinFilesTest.insideCornerModels`)
- [x] Inside-corner textures (16x, 32x, 64x) and quarter models; preview `inner-corners-<size>x.png`
- [x] Client model wrapper (lamps, inverted lamps, rune stone, polished stone; every tier)
- [x] GameTest `deco_join_inside_corner_of_l`: L shapes on the floor and on a wall, the concave-corner block has the
      inside corner, the arms none; another tier on the diagonal leaves it, the same block closes it
- [ ] Owner's in-game look (left for the owner): L and stepped groups of each block, lit and unlit lamps, on floors,
      walls and ceilings; breaking and placing the diagonal block updates the corner

## Crystal Glass (#371)

From the ideas list (#348, I3): glass with a crystal frame in each tier colour, where a wall of it shows one outer
frame. Built on the same join as polished stone: `CrystalGlassBlock` (vanilla `TransparentBlock` plus the six
`JoinSides` properties), the nine-slice rule of `DecoJoin` with the lone block's own frame as the corner piece, and the
inside corners of #221 (`InnerCornerModel`). No new join code.

- **Blocks:** `<tier>_crystal_glass` ("Drake Crystal Glass") and `<tier>_tinted_crystal_glass` ("Tinted Drake Crystal
  Glass"), in every tier; tab and JEI after the Crystal Trapdoor.
- **Look:** drawn in code by `tools/make_deco_connect.py` (`glass`), at 16x and in both HD packs: a 2 px frame (a dark
  outer line, a bright tier line with a glint every 8 px, a crystal stud where two framed sides meet) round light
  tier-tinted glass with two faint diagonal streaks. The streaks lie on x + y lines, so they run on from block to block.
  Tinted: the same frame round dark smoke. Both textures have see-through pixels, so the game draws them in the
  translucent layer (like vanilla Tinted Glass). Preview: `docs/mockups/connecting-deco/crystal-glass-<size>x.png`
  (per tier: plain then tinted, a lone block, a 3 x 3 window and an L).
- **Joins:** only the very same block (plain never joins tinted, tiers never mix). Faces between two of the same glass
  are not drawn (vanilla glass culling), so a solid group shows only its outside. `[decorativeBlocks] connect` switches
  joining off as for the others.
- **Like glass:** no mob spawns, not a redstone conductor, no suffocation, see-through for the view. Hardness 0.6, a
  pickaxe is fastest, no tool needed. Plain glass lets light and sky light through; tinted stops both (light 15).
- **Recipes:** 8 Glass round the tier part make 8; 8 Crystal Glass round a vanilla Tinted Glass make 8 tinted. No
  stonecutter recipe. Loot: drops itself. Tags: `mineable/pickaxe`, `minecraft:impermeable` (like vanilla glass).
- **Showcase:** `da:deco_showcase` z 102 (3 x 3 windows and a lone block per tier) and z 105 (the same, tinted);
  `da:powered_deco` z 4 (a window and a tinted L per tier, checked by `powered_deco_joins_hold`).

### Picked for the owner

| Question | Picked | Other options |
|---|---|---|
| Tinted variant | Yes: Tinted Crystal Glass per tier, stops light like vanilla Tinted Glass | No tinted glass; tinted as a block property instead of its own block |
| Panes | No, not in this job (not cheap: a pane's frame needs its own up / down join states and a quarter model per pane arm; vanilla pane models can't take the nine-slice) | Framed panes that don't join (a grid look); joined panes as a follow-up issue |
| Frame width | 2 px at 16x (1/8 of the block; 4 px at 32x, 8 px at 64x) | 1 px (thin, hard to see the tier colour); 3 px (heavy, less glass) |
| Glass look | Light tier tint, mostly clear (alpha 80 of 255), two faint diagonal streaks | Clear glass like vanilla (cut-out, no tint); a stronger stained-glass tint |
| Names | "Drake Crystal Glass", "Tinted Drake Crystal Glass" | "Framed Drake Glass"; "Drake Crystal Window" |
| Plain and tinted join | No: only the very same block joins (the rule of every other joining block) | Join within a tier, mixing plain and tinted panes in one frame |
| Recipe | 8 Glass round the tier part make 8; 8 Crystal Glass round a Tinted Glass make 8 tinted | Glass + Polished Stone frame; amethyst shards for the tinted one |
| Stonecutter | None (glass, not stone; nothing to cut it into) | Plain to tinted in the stonecutter |
| Drops | Itself, no Silk Touch needed | Nothing without Silk Touch, like vanilla glass |
| Mining | Hardness 0.6, pickaxe fastest, no tool needed | Vanilla glass 0.3 with no tool tag |

### Scope of this job

- [x] Blocks, join, culling, light, tags, loot, recipes, lang, JEI pages, guide section, Jade note (no provider)
- [x] Art at 16x, 32x and 64x, quarter and inside-corner models, preview pictures
- [x] Tests: `DecoJoinFilesTest` (every state of every glass block against `DecoJoin`, inside-corner models),
      `CrystalGlassArtTest` (frames and seams at every size), `DecoFilesTest`, GameTests `deco_glass_*`
- [x] Showcase rows (`da:deco_showcase`, `da:powered_deco`)
- [ ] Owner's in-game look: windows, walls and L shapes of each tier, plain and tinted, from inside and outside; the
      glass through water and other translucent blocks; HD packs
- [ ] Later, if wanted: framed panes (see the pick above)

## Clear Crystal Glass (#378)

The owner's in-game check of #371 (2026-12-11): the diagonal white streaks across the Crystal Glass pane show too much.
Added a third look per tier; Crystal Glass and Tinted Crystal Glass stay as they are.

- **Blocks:** `<tier>_clear_crystal_glass` ("Clear Drake Crystal Glass"), in every tier; the same `CrystalGlassBlock`
  (not tinted: light and sky light pass), the same joined tier frame. Tab and JEI between Crystal Glass and Tinted
  Crystal Glass.
- **Look:** `tools/make_deco_connect.py` `GLASS_LOOKS["clear_"]`: the same frame round plain glass with no streaks, a
  faint whitish tier tint (85% white) at alpha 40 (half the plain glass's 80), every glass pixel the same. At 16x, 32x and
  64x; the preview `docs/mockups/connecting-deco/crystal-glass-<size>x.png` now shows per tier plain, clear, then tinted.
- **Joins:** only the very same block, as before (clear never joins plain or tinted, tiers never mix).
- **Recipe:** the stonecutter turns 1 Crystal Glass into 1 Clear Crystal Glass and back. Loot: drops itself. Tags:
  `mineable/pickaxe`, `minecraft:impermeable`.
- **Showcase:** `da:deco_showcase` z 116 (a 3 x 3 window and a lone block per tier); `da:powered_deco` z 6, x 4-6 per
  tier (a 3 x 3 window, checked by `powered_deco_joins_hold`).
- **Tests:** `CrystalGlassArtTest` (frames and seams of the clear pieces too; `clearGlassHasNoStreaks`),
  `DecoJoinFilesTest` (every state and the inside corners), `DecoFilesTest` (`clearCrystalGlassCutsBothWays`), GameTest
  `deco_glass_clear_joins_only_itself`.

### Picked for the owner

| Question | Picked | Other options |
|---|---|---|
| Name | "Clear Drake Crystal Glass" (id `drake_clear_crystal_glass`) | "Plain Drake Crystal Glass"; "Drake Crystal Window" |
| Recipe | Stonecutter, 1 Crystal Glass to 1 Clear, and back (reversible, no loss) | 8 Crystal Glass round a Glass make 8 clear; a shapeless 1 to 1 craft |
| Glass tint | A faint whitish tier tint at alpha 40 (half the streaked glass), so it still reads as glass | Fully clear (alpha 0, like vanilla glass's middle); the plain glass's tint (alpha 80) without the streaks |
| Change the streaked glass instead | No: kept, as the issue asks | Drop the streaks from Crystal Glass itself |

### Scope of this job

- [x] Blocks, join, light, tags, loot, recipes, lang, JEI text, guide line, tab order
- [x] Art at 16x, 32x and 64x, quarter and inside-corner models, preview pictures
- [x] Tests and showcase rows (`da:deco_showcase`, `da:powered_deco`)
- [ ] Owner's in-game look: clear windows of each tier, in daylight and at night, next to the streaked and tinted glass;
      HD packs
