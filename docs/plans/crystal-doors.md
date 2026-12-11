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
- [ ] Crystal Trapdoors (separate job, same code).
