# Decorative pipes (#373)

From the ideas list (#348, I6): blocks that look like energy pipes, join each other and DA machines in the look, but
carry nothing. Tier colours to match the crystals; straight, corner, T and cross shapes from one block per tier, picked
by its joins. It must read as decoration, so players don't expect transport. DA's own art only: nothing copied or
traced from Draconic Evolution's pipes or crystals.

## What was built

- **Blocks:** `<tier>_decorative_pipe` (4), one class `deco/DecoPipeBlock`. No block entity: six side properties
  (`down` ... `east`, each `none`, `pipe` or `machine`) and `waterlogged`, worked out from the neighbours on placing and
  on every neighbour change, like a vanilla fence. The join rules are plain Java in `deco/PipeJoin` (shape, collar,
  hit boxes), so tests run them without the game.
- **Joins:** a side is `pipe` when the very same pipe (same tier) is there, `machine` when one of the DA machines below
  is there, else `none`. Pipes of different tiers don't join, so two runs can lie side by side. Nothing ever flows.
- **Machines it dresses up** (`DecoPipeBlock.machine`): Compact Generators, Compact Energy Cores, Mob Grinders and
  Soul Spawners, every tier and Creative. They are the full-block power and mob machines, so a flange sits flat on a
  face. The machine itself doesn't change.
- **Look** (`tools/make_deco_pipes.py`, run by `make_deco_blocks.py`; HD textures through `deco_hd.py`): a 6 px
  graphite steel tube with a glowing tier line along each of its four sides (emissive faces, no block light). A linked
  side draws an arm to the block edge, where a 1 px coupling ring meets the next pipe's ring. A machine side adds a
  10 x 10 bolted flange plate with a tier ring against the machine. The middle is plain tube on a straight run and an
  8 px joint collar (a tier ring round a hub on each face) on every other shape: end, corner, T, cross, junction, lone.
  Multipart blockstate: 3 straight middles, the collar (one OR of 19 cases), 6 arms, 6 flanges.
  Preview: `docs/mockups/deco-pipes/deco-pipes-16x.png` (`python -I tools/make_deco_pipes.py --preview`; the real
  look needs the client).
- **Says it is decoration:** the item tooltip starts "Decoration only: carries no energy, items or fluids."; the JEI
  page and the guide section say the same; Jade shows nothing extra (`docs/ui/JADE.md`).
- **Data:** recipe (4 Iron Ingots, a Glass Pane and the tier part make 8; behind the `decorative` switch), loot (drops
  itself), pickaxe tag, names, JEI page `decorative_pipe`, tab order after the Energy Trim, guide section "Decorative
  pipes".
- **Showcase:** `da:deco_showcase` z 111 to 113 (per tier a cross with ends, a flange into a Compact Generator, a corner
  up a riser to a T); `da:powered_deco` z 0 and 1 (an end, a T, straights and a flange into a Compact Generator, a
  corner up to a cross on a wall).
- **Tests:** `DecoPipeTest` (shapes by example and over all 729 link sets, the collar rule, hit boxes, the blockstate
  picks exactly the parts the rules say for all 729, glow, textures at 16x / 32x / 64x, recipe, tooltip), GameTests
  `deco_pipe_*` (shapes follow the joins as pipes come and go, other tiers and plain blocks don't join, the four
  machines show a flange that goes with the machine, a player's placing, waterlogging, hit box, no block entity,
  drops); `powered_deco_joins_hold` checks the showcase rows.

## Picked for the owner

| Question | Picked | Other options |
| --- | --- | --- |
| Name | Drake Decorative Pipe | Energy Conduit (Decorative); Crystal Conduit |
| Which machines it joins | Compact Generators, Compact Energy Cores, Mob Grinders, Soul Spawners (full blocks) | Every DA block entity; a block tag packs can fill; DE machines too |
| Joining other tiers | No, only the same tier (side-by-side runs stay apart) | Any tier joins any tier |
| How it says "decoration" | Tooltip line first: "Decoration only: carries no energy, items or fluids." (also JEI, guide) | A warning colour line; a name with "Dummy" |
| Shape picking | Multipart from six side properties (none / pipe / machine), no block entity | A block entity renderer; a single SHAPE property |
| Look | Graphite steel tube, glowing tier line, coupling rings, a joint collar where it turns or stops, a bolted flange on machines | Glass tube with a crystal core; plain coloured tube |
| Tube size | 6 px, collar 8 px, flange 10 px | 4 px thin conduit; 8 px thick pipe |
| Light | None; the tier line is emissive | Light 4 to 7 like other deco |
| Recipe | 4 Iron Ingots, a Glass Pane, the tier part: 8 | From Polished Stone Slabs; stonecutter |
| Strength and sound | 1.5 (blast 6), metal | Glass-like; the deco stone's |
| Waterlogging | Yes, like a fence | No |
| Turning off a side by hand (a wrench) | Not now: every side joins on its own | Sneak + use to cut a side (needs saved per-side flags) |

## Left / for the client

- The look in game: the tube, line and ring at 16x, the collar and the flange on each machine's face.
- The inventory icon (a straight pipe along x with a flange on the west end).
- HD textures are drawn (32x, 64x) but not looked at in game.
- A wrench-style "don't join this side" is a possible follow-up if parallel runs of one tier need to stay apart.
