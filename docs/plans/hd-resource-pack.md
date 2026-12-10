# DA HD resource pack (#78)

Status: first slice built in this job (see "Done" and "Left"). The owner said go on 2026-12-10 and asked the builder to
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

## Picked for the owner

- **Size**: 32x. Twice the detail, still pixel art, so DA blocks don't look out of place beside 16x DE and vanilla
  blocks; files stay small (4x the pixels, not 16x). The scripts take any `--scale`, so a 64x pack is one run away if
  a DE HD pack ever needs a match. Other options: 64x now; ship both.
- **Where the pack lives**: `src/hdpack/` beside `src/main`, zipped by Gradle. Other options: a separate repo; built
  only on the PC.
- **Pack format range**: exactly 84 (26.1.2), as DA only supports 26.1.2. Other option: an open-ended max.
- **Slab metal**: the 16x Field Crystal slab side is a recolour of DE's Core Monitor side texture (make_slab_assets.py).
  The HD slab is drawn from scratch in DA's own steel (same layout: light rim, tier strip, socket and pips), so no DE
  pixels are in the pack. Other option: leave the slab out of the pack until a 16x redraw.
- **Decorative blocks**: left for after #71 (connecting decorative blocks), which is changing the same scripts now.

## Done

- [x] Pick the size: 32x (above)
- [x] Plain-Python PNG helper and Pillow stand-in; `--scale` on the block-texture scripts listed in the wiki note
- [x] Pack layout, `pack.mcmeta` for 26.1.2, Gradle zip next to the jar
- [x] Tests (format, 16x source, exact multiples, animation files)
- [x] Wiki note on installing the pack

## Left (for the issue)

- [ ] Decorative blocks (`make_deco_blocks.py`, `make_deco_lights_v2.py`) at 32x, after #71 merges
- [ ] Hand-drawn pieces (no script): Dislocator Pedestal parts, Core Monitor, Draconic Sensor eye, gadget frame and
      tier plates, far crystal, pedestal halo, white field crystal; Drake gear icons; Vault sheets (see the wiki note's
      list) - PC hub art job
- [ ] In-game check of every block with the pack on, next to DE with and without a DE HD pack
- [ ] Small mismatches next to popular packs (#66): none found in the owner's check; fix in the pack if any show up
- [ ] Release the zip beside the jar (owner's call)
