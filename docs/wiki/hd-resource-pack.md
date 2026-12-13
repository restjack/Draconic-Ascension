# HD resource pack (wiki source)

Source text for the wiki (gh-pages is the wiki session's job). Issue #78.

Draconic Ascension's block textures are 16x, like Draconic Evolution and vanilla, so DA blocks match them out of the
box. The **DA HD packs** are optional resource packs with higher-resolution versions of DA's block textures: finer
bevels, round bolts and gems, brushed metal, smooth rings and glows, same layout and colours. The mod itself does not
change. There are two sizes, each drawn at its own size (not scaled from the other):

| Pack | Size | Pick it if |
|---|---|---|
| `...-hd32.zip` | 32x (twice 16x) | most players: the closest match to 16x DE and vanilla, small download |
| `...-hd64.zip` | 64x (four times 16x) | you play with a 64x pack for the rest of the game |

Use one of them, not both.

## Install

1. Get `DraconicAscension-<version>-hd32.zip` (or `-hd64.zip`) from the same place as the DA jar. Use the pack
   made for your DA version.
2. Put the zip, as it is (don't unzip it), in the `resourcepacks` folder of your Minecraft instance (the folder next
   to `mods`). In the game: Options, Resource Packs, Open Pack Folder.
3. In Options, Resource Packs, move **Draconic Ascension HD (32x)** (or **(64x)**) to the right-hand list (Selected).
4. Click Done. The game reloads its textures.

The pack is for Minecraft 26.1.2 (resource pack format 84). On a server, each player picks it for themselves; the
server needs nothing.

### With other packs

- Packs higher in the Selected list win. Put the DA HD pack **above** a general HD pack if that pack also changes DA's
  blocks, or below it to keep that pack's look.
- DE's blocks are not in this pack. With only the DA HD pack on, DA blocks are sharper than DE's 16x blocks next to
  them; with a DE HD pack on too, they match better.
- Blocks the pack doesn't have yet (below) stay at 16x and still work; mixing sizes is fine in Minecraft.

## What is in it

Every block texture that one of DA's texture scripts draws, every tier: the crystal slab and its bases (Field, Ward,
Rift and Solar Crystals, Crystal Catalyst, Compact Energy Core, Rift Magnet, Rift Charger, Draconic Sensor), the Solar
tops, the Crystal Weave, the Rift Magnet, the Rift Tank, the Vault Terminal, the Rift Meter and creative bases, the
Rift portal rim and beams, the Fusion Conductor, the Compact Core sphere, the Chaos Crux, Chaos Crystal and summoning
base, the Compact Generator, Mob Grinder (and its sword) and Celestial Manipulator, the gadget frame and tier plates,
and the Draconic Sensor's eye, the Advanced Dislocator Pedestal and its halo, the Core Monitor, the Rift Vaults (single
and double), and every decorative block (the stone set, rune stones, energy trims, crystal lights in
all shapes and the rainbow one, Rift lamps, lanterns, fences, walls, gates and trophy pedestals), with their joined
looks and animations.

That is every DA block texture. Items: the Crystal Laser Drills (icon and held shaft) and the Laser Drill modules
with DA's module chips under them (#375); every other item and the screens stay 16x.

## For builders: making the pack

- `python -I tools/make_hd_pack.py` draws every HD texture into `src/hdpack` (32x) and `src/hdpack64` (64x) (no
  Pillow needed), copies the animation files and lists the 16x block textures that have no HD version yet.
  `--scale 2` or `--scale 4` builds one pack; `--check` only checks.
- Each texture script takes `--scale N` (2 = 32x, 4 = 64x) and writes into that pack's source instead of the mod
  assets. The decorative blocks: `make_deco_blocks.py --scale N` (drawing in `tools/deco_hd.py`), which runs
  `make_deco_connect.py --scale N` to cut the joined pieces from the HD textures. The textures that were drawn by
  hand at 16x (Pedestal, Pedestal halo, Vaults) are redrawn at HD by `make_hd_handdrawn.py` from their own 16x files;
  `--preview` writes side-by-side sheets to `docs/mockups/hd-handdrawn/`.
- Two textures are no longer drawn by a script: the Compact Core's inner sphere (`compact_core_inner.png`, the nebula
  swirl) and the Rift portal rim (`rift_rim.png`, the graphite and cyan rail) were made from the owner's mockup picks
  in #441 at 16x, 32x and 64x and are kept as files. `make_de_leftover_art.py` no longer writes them (its old pale
  plasma and violet panel stay in the script for reference only), so `make_hd_pack.py` leaves them as they are.
- `gradlew hdPack hdPack64` (also part of `assemble` / `build`) zip the packs to `build/libs/` next to the jar.
- `HdPackTest` checks both packs: `pack.mcmeta`, that each HD texture replaces a real 16x texture at the same path, the
  exact 2x / 4x size, the animation frames and files, that every block texture is in both packs and that cut-out
  textures keep hard alpha.
