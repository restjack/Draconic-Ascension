# Crystal Doors (#298)

Status: built in this job. Follow-up to the decorative blocks (#67) and the stacked fence gates (#311).

## What

A **Crystal Door** for each tier (Drake, Wyvern, Draconic, Chaotic): `<tier>_crystal_door`. It is 2 blocks high like
a vanilla door, in the deco look: a dark graphite frame round a dark panel, one tier-coloured strip across the middle
(where the two halves meet) and a small glowing tier crystal as the handle.

## How it works (picked)

- **Opens by hand and by redstone**, both halves together. The issue left redstone open; picked: both. It is the
  vanilla door code (`DoorBlock`), so the two halves always move as one, and a signal at either half opens it.
- **Mobs treat it like an iron door.** Its block set says "not by hand" (`canOpenByHand` false), so villagers don't
  open it and zombies can't break it down; `CrystalDoorBlock` opens it by hand itself. Wind charges don't open it.
- **Sounds**: the iron door open / close sounds (the gate uses the iron trapdoor ones); place, break and step are the
  deco stone's deepslate bricks sound.
- **Loot**: only the lower half drops, so breaking either half drops one door (vanilla door loot).
- **No style picker**: none of the other deco blocks has a right-click style or tier picker (only the Crystal Light has
  its shape screen), so the door has none either. Each tier is its own block, like the gates.
- **Switch**: part of the `decorative` feature, like every deco block (recipe condition, registered with them).

## Art

No new textures. The models reuse the tier's existing deco textures through UVs:

| Part | Texture | Rows / area used |
|---|---|---|
| Frame (stiles, top and bottom rails, edges) | `graphite_post` | as is |
| Panel | `fence_gate_<tier>` | plain panel rows 9 to 12, the dark line (row 13) at the bottom, the light line (row 2) at the top |
| Tier strip | `fence_gate_<tier>` | the strip row (8), one pixel on each half, so two pixels where the halves meet |
| Handle | `crystal_<tier>` | the fence post crystal, glowing (light emission 15 on the element only; the door gives no light) |

So the HD packs (`src/hdpack`, `src/hdpack64`) need no new files: they already have every one of these textures at
32x and 64x, and the UVs pick the same areas at any size. The panel is set 0.5 px back from the frame, so the frame
reads as a frame.

Models (from `tools/make_deco_blocks.py`, `doors(t)`): `<id>_bottom_a`, `_bottom_b`, `_top_a`, `_top_b` (a = handle
on the +z side, b = on the -z side; vanilla's left / right_open use a, right / left_open use b) and `<id>_item` (both
halves, for the hand and the inventory). The blockstate is vanilla's iron door blockstate with these models.

## Double doors (#362)

- **Partner**: the same door (same tier) right beside it on the side away from its hinge, with the same facing, the
  other hinge and the same half (`CrystalDoorBlock.partnerSide` / `pairs`). Vanilla gives a door placed next to a door
  the mirrored hinge, so placing two side by side makes a pair. Another tier, a vanilla door, the same hinge or another
  facing stays single.
- **By hand**: the used door toggles as before (one sound); its partner is set to the same open state (a game event,
  no second sound).
- **By redstone (picked)**: the pair is powered while either door gets a signal. It opens when the first signal starts
  and closes when the last one stops; each door keeps its own `powered`. One sound, at the door that changed.
- **No loops**: the partner is set straight, with no neighbour update and no use call, so it never toggles back. Only
  real changes are written.

## Recipe

In the gate family: 5 Polished Stone and 1 Amethyst Shard (the handle), in the door shape, make 3 doors (like a
vanilla door).

```
SS
SA
SS
```

## Shared parts for the Crystal Trapdoors (later job)

- `deco/CrystalOpenings`: the deco block set (`BLOCK_SET`: iron door and trapdoor sounds, deepslate bricks sound type,
  not by hand for mobs), the block properties, and `openByHand(...)` (toggle `OPEN`, sound, game event) that a trapdoor
  can call from its own `useWithoutItem` with the trapdoor sounds.
- `make_deco_blocks.py`: `door_face(...)` builds the frame / panel / strip elements for any slab box, so a trapdoor's
  3 px slab can use the same look.
- `JeiInfo`, `TabOrder`: a family per block (`crystal_door`, later `crystal_trapdoor`).

## Tests

- GameTests (`DecoDoorGameTests`): placing makes both halves; hand use and redstone open and close both halves;
  breaking either half drops one door; old saves are unaffected (the old deco blocks load as before, and a door saved
  as a lower half with its upper half loads as it was).
- Unit: `DecoFilesTest` covers the door ids (files, name, tag, recipe, models, textures); a door blockstate test checks
  every vanilla door state has a model.

## Left

- [ ] Owner's in-game look and feel (see the job report).
- [ ] PC in-game pictures for the wiki.
- [x] Crystal Trapdoors: built in #349, below.

# Crystal Trapdoors (#349)

Status: built in this job, on the Crystal Doors' shared parts.

## What

A **Crystal Trapdoor** for each tier (Drake, Wyvern, Draconic, Chaotic): `<tier>_crystal_trapdoor`. The door's look in one
block: a dark graphite frame all round, a dark panel, a tier-coloured strip across the middle and a small glowing tier
crystal in the middle as the knob.

## How it works (picked)

- **Vanilla trapdoor code** (`CrystalTrapdoorBlock extends TrapDoorBlock`): top or bottom half (by where you click, like
  any trapdoor), open and shut, all four facings, waterlogging.
- **Opens by hand and by redstone**, like the Crystal Door. The block set is the door's `CrystalOpenings.BLOCK_SET`
  ("not by hand"), so it acts as an iron trapdoor to anything but a player's hand (no wind charge opens it);
  `CrystalOpenings.openByHand` opens it for players, with the iron trapdoor sounds.
- **No mob spawns on it** (`isValidSpawn` never), like vanilla trapdoors.
- **Sounds**: iron trapdoor open / close; place, break and step are the deco stone's deepslate bricks sound.
- **Loot**: itself, one per trapdoor.
- **Switch**: part of `decorative`, like every deco block.

## Art

No new textures, the same as the door: `door_face(...)` in `tools/make_deco_blocks.py` got a third kind, `"whole"`: a
rail at both ends, the panel rows from the gate texture, the strip (2 px) across the middle. The door's halves are
written exactly as before.

| Part | Texture | Rows / area used |
|---|---|---|
| Frame (all four sides) | `graphite_post` | as is |
| Panel | `fence_gate_<tier>` | plain panel rows 9 to 12, the dark line (row 13) at one end, the light line (row 2) at the other |
| Tier strip | `fence_gate_<tier>` | the strip row (8), twice, across the middle |
| Knob | `crystal_<tier>` | glowing (light emission 15 on the element only; the trapdoor gives no light), through both faces |

So the HD packs need no new files. One model per tier, `<id>`: the open trapdoor for facing north (a 3 px slab against
the south side, as vanilla's open trapdoor). The blockstate (vanilla's iron trapdoor states) turns it shut (x 270 for
the bottom half, x 90 for the top half) and to the facing (y 0 / 90 / 180 / 270), so every state shows the same art
and the strip lies along the hinge. The item model `<id>_item` is the same slab with NeoForge's `right_rotation` turning
it flat, so the item looks like a shut trapdoor (as vanilla's trapdoor item does).

## Recipe

In the door / gate family: 5 Polished Stone with an Amethyst Shard (the knob) in the middle of the top row make 2
trapdoors (a vanilla wooden trapdoor's count; the door makes 3).

```
SAS
SSS
```

## Tests

- GameTests (`DecoTrapdoorGameTests`): all four tiers place as the bottom half on a floor and the top half under a
  ceiling, and on a wall by the click's height, facing away from the wall; hand use and redstone open and shut every tier,
  top and bottom; breaking drops one trapdoor; old saves are unaffected (doors and gates load as before, every deco id is
  still registered, a saved trapdoor loads with every property).
- Unit: `DecoFilesTest` covers the trapdoor ids (files, name, tags, recipe, models, textures) and checks every
  trapdoor state's model and turn; `JeiInfoTest` (the `crystal_trapdoor` family), `JadeCoverageTest`.

## Left

- [ ] Owner's in-game look and feel (see the job report).
- [ ] PC in-game pictures for the wiki.
