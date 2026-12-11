# Decorative Crystal (#224)

Status: built in this job. Follows the deco blocks (#67) and the performance pass (#223: "a still baked block model by
default, with no block entity and no renderer").

## What

One block, **Decorative Crystal** (`decorative_crystal`): the crystal of a DA block, placed as decoration. Every choice
is a block property, so one item and one block cover them all:

| Property | Values | Default |
|---|---|---|
| `style` | `rift`, `field`, `weave`, `celestial`, `conductor`, `chaos` | `rift` |
| `tier` | `drake`, `wyvern`, `draconic`, `chaotic` (the colour only) | `drake` |
| `facing` | the face it stands on, like an amethyst cluster (floor, ceiling, 4 walls) | the clicked face |
| `base` | a small stand (graphite, polished tier stone, a glowing tier band) or none: it floats | on |
| `tilted` | straight, or leaning 22.5 degrees | straight |
| `light` | 0, 5, 10 or 15 (the crystal itself glows at any setting) | 10 |
| `motion` | `still`, `spin` (one slow turn every 12 s), `bob` (0.6 px up and down every 4 s) | `still` |

## Styles (DA's own geometry and textures)

| Style | Shape | Texture | From |
|---|---|---|---|
| Rift Crystal | `crystal.obj` (hex crystal, two points) | `crystal_far` | Rift Crystal; same shape as the Solar Crystal, Catalyst and Fusion Conductor crystals |
| Field Crystal | `crystal_half.obj` (flat foot, one point) | `crystal_far` | Field and Ward Crystals |
| Weave Gem | the round brilliant from `WeaveGemGeo` (8 segments, same sizes) | `field_crystal_white` | Weave I/O, Relay, Tap |
| Celestial Crystal | the pendant's crystal parts from `PendantModel` (square pyramid, hex crystal, rounded point; no metal) | `crystal_far` | Celestial Manipulator |
| Fusion Crystal | `crystal.obj` | `fusion_conductor_crystal` (see-through) | Fusion Conductor |
| Chaos Crystal | the prism and tip of `chaos_summoning_crystal.json` | `crystal_far` | Chaos Summoning Crystal |

**Waits for own art:** none of DA's blocks has a crystal that exists only through DE's crystal shader or DE textures any
more (#70 and #174 replaced them). Not baked, so not a style: the near "aurora" look (DA's own shader, #174) is
animated and needs a renderer; the Rift Crystal style uses its far look, as #223 said. Draconic Evolution's own crystals
(energy crystals, reactor) are DE's art and stay out.

## How it is drawn

- **Still (default): a baked model, no block entity, no renderer.** `tools/deco_crystal_mesh.py` writes each style as an
  OBJ (straight and tilted) for NeoForge's OBJ loader; one small material per tier sets the colour (`Kd`) and makes the
  faces glow (`Ka`, light 15 on the faces). Each face carries a fixed shade (vertex colour), so the facets read apart
  although they glow. The base is a normal element model. The blockstate is a multipart: the base part when `base`, the
  crystal part when `motion=still`, both turned to the facing.
- **Spin / bob (opt-in): a block entity only while it moves.** `DecoCrystalBlock.newBlockEntity` returns one only when
  `motion` is not `still`; switching back to still removes it. `DecoCrystalRenderer` draws the crystal's own baked parts
  (looked up once per state and kept), turned or lifted along the facing. Nothing is made per frame (#261/#262): one
  scratch rotation, cached part lists, a shared empty tint array. Past "Animated range" (or with "Animated crystals" off)
  it stands still, like every other DA crystal (#223). The base stays in the chunk model.
- **Hitbox:** each style's own box (`DecoCrystalLook.box`), leaned for the tilt, plus the base when it has one, turned
  to the facing. A unit test checks every vertex of every mesh is inside its box.

## Picker

Sneak + use a placed crystal with an empty hand, or sneak + use the item in hand (in the air or on a block): a small
flat screen in the Crystal Light shape screen's look (#144, #231). A row of the six styles and a row of the four tiers as
3D item icons (the picked one in the picked blue), then four cycle buttons: Base, Tilt, Light, Motion (click = next,
right-click = back). Every click sends one choice (`DecoCrystalNet.Set`); the server checks the choice, the value, the
block or item and the reach. The screen stays open; every click says what changed in the status box.

## Rules

- **No dupes:** the loot table drops only `decorative_crystal`, with `copy_state` of style, tier, base, tilt, light and
  motion (not the facing), so a broken crystal places back the same. Nothing else drops.
- **Recipe:** 2 Amethyst Shards over 1 Polished Drake Stone make 2, behind the `decorative` switch (the tier is free in
  the picker: it is only a colour).
- **Old saves:** a new id only; nothing else changes. GameTests load old deco blocks and a crystal saved with only some
  properties (the rest take the defaults).
- **HD packs:** no new textures. The OBJ texture corners cover the whole texture, so the 32x and 64x copies of
  `crystal_far`, `fusion_conductor_crystal`, `field_crystal_white` and the deco textures (all in both packs already) fit.
  `DecoCrystalFilesTest` checks they are there.
- Sounds: `AMETHYST_CLUSTER`; the picker uses the shared UI click. Jade: no provider (decoration; the look shows it).

## Picked for the owner

- Picker: the issue's "right-click picker the deco blocks use" does not exist (#298 found none) / picked: a small flat
  screen on sneak + use, like the Crystal Light's shape screen / other options: sneak + right-click cycles style and
  right-click cycles tier (no room for the other four options); item variants in the creative tab and JEI (dozens of items).
- Tier colour on styles whose source has one fixed colour (Weave ruby, Fusion ice, Chaos dark red) / picked: every style
  takes the tier colour (style = shape, tier = colour, as the issue says) / other option: a fifth "own colour" tier.
- Facing and tilt / picked: the six faces (as the Crystal Light) and straight or leaning 22.5 degrees / other options:
  more lean angles or a lean direction (each one doubles the models).
- Light / picked: 0, 5, 10 (default) or 15; the crystal glows at any setting, like the door handle / other options: 0 to
  15 in steps of 1 (four times the block states), or a crystal that goes dark at 0.
- Motion / picked: still, slow spin (12 s a turn), bob (0.6 px, 4 s); off past "Animated range" / other options: spin
  and bob together; a speed setting.
- Base / picked: one deco base for every style (graphite stand, polished tier stone top, glowing tier band) / other
  option: each style on its source block's own base (Rift, Field and Chaos bases).
- Celestial style / picked: the default pendant look's crystal (pyramid + hex crystal), without its metal / other option:
  the older look's cube orb (its textures have no Drake colour).
- Recipe / picked: 2 Amethyst Shards over 1 Polished Drake Stone make 2 / other option: one recipe per tier's stone.

## Tests

- GameTests (`DecoCrystalGameTests`): every style in every tier placed with its item (floors and walls), keeping style,
  tier and facing, still with no block entity, light 10, a crystal-sized hitbox; the picker sets style, tier, base, tilt
  and light on a placed crystal and on the item in hand, and refuses bad values, other blocks and far crystals; breaking
  drops one crystal that keeps every choice and nothing else; motion adds and removes the block entity; every choice
  saves and loads; a partial save loads with defaults; old deco blocks still load.
- Unit: `DecoCrystalFilesTest` (name, tag, loot, recipe, a look for every still state and none for a moving one, every
  model / OBJ / material / texture, HD packs, meshes inside their hitboxes), `DecoCrystalLayoutTest` (fits 320x240),
  `JeiInfoTest`, `JadeCoverageTest`, `GuideNamesTest`.

## Left

- [ ] Owner's in-game look and feel (see the job report): the OBJ look per style, the glow, the shades, the tilt, the
      spin / bob, the picker screen.
- [ ] PC in-game pictures for the wiki.
