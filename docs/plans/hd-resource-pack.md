# DA HD resource pack (#78)

Status: first slice built (222fa19); second slice (the decorative blocks, and a 64x pack beside the 32x one) built
in the next job; slice 3 (every DA block texture in both packs) built in the finish job (see "Done" and "Left"). The owner said go on 2026-12-10 and asked the builder to
pick the suggested answers. Follow-up to #70 (own art for every block) and #66 (bases with resource packs).

## Goal

An optional resource pack with higher-resolution versions of DA's block textures. The mod jar keeps its 16x textures,
so players without HD packs still see DA matched with Draconic Evolution and vanilla.

## What this job builds

1. **Size: 32x** (each 16 x 16 texture becomes 32 x 32; strips and sheets keep their shape at twice the size).
2. **No Pillow needed**: `tools/pngio.py` reads and writes PNGs in plain Python (the writer from #180 / #70, plus a
   reader). `tools/hdkit.py` holds the resolution-aware drawing helpers (canvas in 16x units, brushed metal, bevels,
   round bolts and gems, anti-aliased discs and rings) and the pack paths. When Pillow is missing, `hdkit` also puts a
   small stand-in for the parts of Pillow the block scripts use (`tools/nopil/PIL`) on the path, so the old 16x paths
   of those scripts run too.
3. **Same scripts, new option**: each block-texture script gets `--scale N` (2 = 32x). At scale 1 nothing changes:
   the 16x drawing code is untouched. At scale 2 the script draws the same layout again at the higher size with
   real detail (finer bevels, round bolts, brushed grain, smooth gems and rings), not a nearest-neighbour upscale,
   and writes into the pack source instead of the mod assets.
4. **Pack source**: `src/hdpack/` (its own folder, not in the jar): `pack.mcmeta` for Minecraft 26.1.2
   (resource pack format 84.0, read from the 26.1.2 client jar's `version.json`), `pack.png`, and
   `assets/draconicascension/textures/block/...` at the same paths as the 16x files. Animated textures keep their
   `.png.mcmeta` (copied from the 16x file).
5. **`tools/make_hd_pack.py`**: runs every HD-capable script at the chosen scale, copies the animation files, and
   lists the 16x block textures that have no HD version yet.
6. **Gradle**: `hdPack` zips `src/hdpack` into `build/libs/draconicascension-<version>-hd32.zip`, next to the jar
   (`assemble` depends on it). No GitHub release: releasing it is the owner's call.
7. **Tests** (`HdPackTest`): `pack.mcmeta` has the right format, every HD texture has a 16x source at the same path,
   each HD texture is an exact whole multiple (the pack's scale) of its 16x source in both directions, and every
   animated 16x texture with an HD version has its `.mcmeta` in the pack, same content.
8. **Wiki**: `docs/wiki/hd-resource-pack.md`, how to install the pack.

## Slice 2: decorative blocks (after #71)

The owner said go again on 2026-12-10. Scope of this job:

1. `tools/make_deco_blocks.py --scale N` (N > 1) draws every decorative block texture (`textures/block/deco/**`: the
   building set, rune stone, energy trim, crystal lights in every shape colour and the rainbow one, Rift lamps,
   lanterns, fences, walls, gates, trophy pedestals) at the higher size into `src/hdpack`, with real detail (smooth
   glow falloff, fine stone grain, bevels and gems at the real resolution), not an upscale. Textures only: models,
   blockstates, recipes, tags and lang stay the 16x run's job. The HD drawing lives in a new `tools/deco_hd.py`, one
   function per 16x texture, same layout (the models' UVs stay in 16x units, so each part of a texture must sit where
   the 16x one has it).
2. `tools/make_deco_connect.py --scale N` cuts the joined pieces (`deco/join/*`) from the HD textures by the same rule
   as at 16x (the smooth lamp: middle column / row drawn out; the noisy stone: the middle half repeated), and draws the
   rune stone frame at HD. `make_deco_blocks.py --scale N` runs it at its end, as at 16x.
3. Animated textures keep their frame count and frame time; each frame is drawn at the higher size. Their `.mcmeta`
   is written with the texture, and `make_hd_pack.py` scales a `width` / `height` in an `.mcmeta` if one ever has one
   (none does today).
4. `make_hd_pack.py` runs `make_deco_blocks.py` (last, after the other scripts).
5. The 16x run of every changed script gives the same pixels as before (checked by running it and comparing every
   16x file with the committed one).
6. `HdPackTest`: the animation test now needs at least one animated HD texture, the same number of frames as the 16x
   one, and the same `.mcmeta` (with `width` / `height` scaled); a new test checks that every 16x decorative texture
   has an HD version.

7. **Two packs** (the owner asked for it during this job, 2026-12-10): 32x and 64x, each drawn natively by the
   scripts (`--scale 2` and `--scale 4`), never one made from the other. Sources: `src/hdpack` (32x, as before) and
   `src/hdpack64` (64x); `hdkit.pack_dir(scale)` picks the folder. `make_hd_pack.py` builds both (or one with
   `--scale`), writes the 64x `pack.mcmeta` from the 32x one (same format, its own description) and both icons.
   Gradle zips both next to the jar: `...-hd32.zip` (`hdPack`) and `...-hd64.zip` (`hdPack64`), both run by `assemble`.
   `HdPackTest` checks both packs (format, 16x source, exact 2x / 4x size, frames and `.mcmeta`, same file list).
8. **64x look**: one-real-pixel grain and one-real-pixel bevel lines look like static and hairlines at 64x. `hdkit`
   gained `fine(scale)` (1 real pixel up to 32x, half a logical pixel above): `metal()` and `noise_pick()` grain and
   `bevel()`'s default width use it, so 64x has the same grain size and line weight as 32x. The 32x and 16x output is
   unchanged by this (checked); only the pack icon (drawn at 64 x 64) changed a little.

Picked for the owner in slice 2 (easy to change, all in `tools/deco_hd.py`):

- **Animation frames**: the same count and timing as 16x (smoother look from more pixels, not more frames). Other
  option: twice the frames for smoother pulses (bigger files, would need new `.mcmeta` timings).
- **Stone and graphite grain**: drawn fresh at the real resolution in the same palette, with a soft 16x-sized
  mottle so a block still reads the same from afar. Other option: the 16x noise upscaled with fine grain on top.
- **Glow pixels** (lamp, rune veins, trim flow, crystals): smooth falloff with soft anti-aliased edges inside the same
  16x shapes; the vein paths and glyph spots stay where they are at 16x. Other option: keep the hard 16x edges.
- **Rainbow light**: the same 12 hue frames, each drawn at HD.
- **Cut-out stays cut-out**: shapes on see-through deco textures (veins, glow layers, rune frame) have hard edges at
  HD too (alpha 0 or 255 only), so the game keeps the same render layer as at 16x. Other option: soft edges, which
  would move those blocks to the translucent layer.
- **Where the 64x pack lives**: `src/hdpack64` next to `src/hdpack`. Other options: `src/hdpack/32x` and
  `src/hdpack/64x` (moves the existing pack); 64x only built on demand.
- **Which pack to recommend**: 32x for most players (closest to 16x DE and vanilla, small); 64x for players who use a
  64x pack for the rest of their game.

## Slice 3: finish (every DA block texture in both packs)

The owner said "Finish 78" on 2026-12-10 and to pick the suggested answers. Scope of this job:

1. **Core Monitor** (`core_monitor/*`, 2): `make_slab_assets.py --scale N` writes them (the #216 code already draws
   them at any scale).
2. **Hand-drawn textures** get script drawers in a new `tools/make_hd_handdrawn.py` (HD only; the 16x files stay as
   they are): each one reads its own 16x file pixel by pixel for its colours and shapes and redraws it at 32x and 64x
   with the same layout, colours and parts:
   - Advanced Dislocator Pedestal (`pedestal/*`, 17): column and gauge (lit tier strips, slots, gauge window), foot,
     plate side, top (corner pads, the glowing ring round the dark core, the purple flecks). The model UVs read single
     rows (the trim strip on row 4, the plate side rows 0.5 to 2), so every band stays on its 16x row.
   - Pedestal halo (32 x 32): the same glow formula as `make_crystal_shapes.py`, worked out per real pixel.
   - Vault sheets (`rift_vault/*`, 12): the 64 x 64 chest-style sheets keep their exact UV layout (every face at the
     same place times the scale). Each face is redrawn from the 16x sheet, colour region by colour region, with
     brushed grain on the steel and a lit / shaded edge on each region; the double sheets are cut from the HD single
     by the same rule as at 16x (`make_vault_gui.double_block`), the particle texture likewise.
   Side-by-side previews (16x scaled up / 32x / 64x) go in `docs/mockups/hd-handdrawn/`.
3. **HdPackTest**: every 16x block texture (`textures/block/**`) must have a 32x and a 64x version. Exception list:
   empty (nothing was found that cannot be drawn).
4. **en_us.json**: the two lines with a `\u00b7` escape now use a literal `·` like the rest of the file, so a full
   16x run of `make_deco_blocks.py` completes (its 16x output stays pixel- and byte-identical).
5. **compact_core_inner at 64x**: the thin swirl lines get their 32x weight (`hdkit.fine()`).

Picked for the owner in slice 3:

- **Vault sheets**: redrawn per colour region of the 16x sheet (same pixel-art shapes, real grain and bevels), not
  new round shapes, so the emblem and brackets of each tier stay exactly as approved. Other option: new round
  emblems per tier (a new look the owner would need to approve).
- **Hard alpha** on all the new HD textures (as at 16x), so render layers stay the same.
- **Pedestal ring**: a smooth round ring where the 16x one is an 8 x 8 pixel octagon, same size and colours.

## Picked for the owner

- **Size**: 32x. Twice the detail, still pixel art, so DA blocks don't look out of place beside 16x DE and vanilla
  blocks; files stay small (4x the pixels, not 16x). The scripts take any `--scale`, so a 64x pack is one run away if
  a DE HD pack ever needs a match. Other options: 64x now; ship both.
- **Where the pack lives**: `src/hdpack/` beside `src/main`, zipped by Gradle. Other options: a separate repo; built
  only on the PC.
- **Pack format range**: exactly 84 (26.1.2), as DA only supports 26.1.2. Other option: an open-ended max.
- **Slab metal**: the HD slab is drawn from scratch in DA's own steel (same layout: light rim, tier strip, socket and
  pips), so no DE pixels are in the pack. The 16x slab was a recolour of the Core Monitor side texture from the DE
  fork until #216; since then the same code draws it at scale 1 (make_slab_assets.py), and the machine, base, solar,
  weave and rift textures built on it follow.
- **Decorative blocks**: left for after #71 (connecting decorative blocks), which is changing the same scripts now.
- **Hand-made 16x textures that are only grain or a simple shape** (gadget frame / tier plates, sensor eye, far
  crystal): drawn at HD by a new `make_hd_extras.py` from their own 16x colours. Other option: leave them for the PC.
- **Pack zip name**: `DraconicAscension-<mc>-<version>-hd32.zip`, built by `assemble`. Other option: a separate task
  only run on demand.

## Done

- [x] Pick the size: 32x (above)
- [x] `tools/pngio.py` (plain-Python PNG read / write), `tools/hdkit.py` (drawing kit, `--scale`, pack paths),
      `tools/nopil/PIL` (Pillow stand-in: the 16x paths of the scripts below give the same pixels without Pillow)
- [x] `--scale` on make_slab_assets, make_block_bases, make_solar_assets, make_weave_art, make_gadget_assets (magnet),
      make_tank_art, make_rift_remote_assets (terminal), make_rift_assets (meter, creative bases), make_de_leftover_art,
      make_fusion_conductor_mockups (`ship`), make_chaos_art_mockups (`ship`), make_machine_art; new
      make_hd_extras.py for the simple hand-made ones (gadget frame / tier plates, sensor eye, far crystal, white
      crystal); make_hd_pack.py runs them all: 119 HD block textures, every tier
- [x] Pack layout, `pack.mcmeta` for 26.1.2 (format 84), pack icon, Gradle `hdPack` zip next to the jar
- [x] Tests: `HdPackTest` (format, 16x source, exact 2x size, animation files)
- [x] Wiki note: `docs/wiki/hd-resource-pack.md`

- [x] Slice 2: decorative blocks at HD: `make_deco_blocks.py --scale` / `make_deco_connect.py --scale` through
      `tools/deco_hd.py` (189 textures and 32 animation files per pack, joined pieces cut from the HD textures);
      16x output pixel-identical (checked)
- [x] 64x pack beside the 32x one (`src/hdpack64`, `...-hd64.zip`), every texture the 32x pack has, drawn natively;
      `hdkit.fine()` for grain and bevels at 64x
- [x] `HdPackTest` for both packs; the animation test now needs animated textures, same frame count and `.mcmeta`;
      new tests: every deco texture is in both packs, both packs have the same files, deco HD keeps hard alpha

- [x] Slice 3: every 16x block texture is in both packs. Core Monitor from `make_slab_assets.py --scale`; Pedestal
      (17), Pedestal halo and Vault sheets (12) from the new `tools/make_hd_handdrawn.py`, which redraws each from its
      own 16x file (same layout, colours and parts; Vault UVs exact; double sheets cut by the 16x rule, checked to give
      the shipped 16x doubles at scale 1). Previews: `docs/mockups/hd-handdrawn/` (16x / 32x / 64x side by side)
- [x] `HdPackTest`: every block texture in both packs (exception list `NOT_IN_PACK`, empty); hard alpha now checked
      on every block texture, not only deco (the Mob Grinder eyes overlay had soft edges at HD: fixed in
      `make_machine_art.py`)
- [x] `en_us.json`: the two `\u00b7` lines use a literal `·`; a full 16x run of `make_deco_blocks.py` completes, its
      16x output pixel-identical and its JSON byte-identical (checked)
- [x] `compact_core_inner` at 64x: the swirl lines are drawn a little wider in noise terms so they keep their 32x
      weight (32x and 16x unchanged)

## Left (for the issue)

- [ ] In-game look of both packs: deco glow layers and joined blocks, the Pedestal (strips, gauge window, top ring),
      the Vault single and double (lid, latch, base, gems), the Core Monitor
- [ ] In-game check of every block with the pack on, next to DE with and without a DE HD pack
- [ ] Small mismatches next to popular packs (#66): none found in the owner's check; fix in the pack if any show up
- [ ] Release the zips beside the jar (owner's call)
