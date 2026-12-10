# HD resource pack (wiki source)

Source text for the wiki (gh-pages is the wiki session's job). Issue #78.

Draconic Ascension's block textures are 16x, like Draconic Evolution and vanilla, so DA blocks match them out of the
box. The **DA HD pack** is an optional resource pack with 32x versions of DA's block textures: twice the detail (finer
bevels, round bolts and gems, brushed metal, smooth rings), same layout and colours. The mod itself does not change.

## Install

1. Get `DraconicAscension-<version>-hd32.zip` from the same place as the DA jar. Use the pack made for your DA
   version.
2. Put the zip, as it is (don't unzip it), in the `resourcepacks` folder of your Minecraft instance (the folder next
   to `mods`). In the game: Options, Resource Packs, Open Pack Folder.
3. In Options, Resource Packs, move **Draconic Ascension HD (32x)** to the right-hand list (Selected).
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
and the Draconic Sensor's eye.

Not yet (16x in the pack): the decorative blocks (after the connecting-blocks work), the Advanced Dislocator Pedestal,
the Core Monitor, the Pedestal halo and the Vaults. Screens and items stay 16x.

## For builders: making the pack

- `python -I tools/make_hd_pack.py` draws every HD texture into `src/hdpack` (no Pillow needed), copies the
  animation files and lists the 16x block textures that have no HD version yet. `--check` only checks.
- Each texture script takes `--scale N` (2 = 32x, 4 = 64x) and writes into `src/hdpack` instead of the mod assets.
- `gradlew hdPack` (also part of `assemble` / `build`) zips `src/hdpack` to `build/libs/` next to the jar.
- `HdPackTest` checks `pack.mcmeta`, that each HD texture replaces a real 16x texture at the same path, the exact 2x
  size, and the animation files.
