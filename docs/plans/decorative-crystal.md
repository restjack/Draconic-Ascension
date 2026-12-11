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

# The real crystal looks (#361)

Status: built in this job. The owner's in-game check of #224: the flat OBJ crystals do not look like DA's crystals.
Now every style is drawn by the **real block's own look code** (its model class, `CrystalCache`, the aurora shader,
`CrystalLook`, the #260 shared aurora draw), in the tier colour, with its rings and frame, without the machine base.

## Style to look

| Style (saved id) | Shown name | Drawn by | Parts drawn | Tier colour |
|---|---|---|---|---|
| `rift` | Rift Crystal | `RiftModel.frame` + `Frame.submitCrystal` | full crystal (aurora) + its two steel rings; no portal | Rift's own (`RiftModel.TIER_COLOUR`) |
| `field` | Field Crystal | `FieldCrystalModel` | half crystal (aurora) + its steel ring | Field's own teal per tier |
| `weave` | Weave Gem | `WeaveRenderer.submitGem` | the I/O's round brilliant and its edge lines, bobbing and turning | the tier's DE colour (Weave has one: ruby) |
| `celestial` | Celestial Crystal | `PendantModel.submit` | the whole pendant (plate, collar, crystal, hoop) | Celestial's own per tier |
| `conductor` | Fusion Crystal | `RenderTileFusionConductor` pieces | crystal (aurora, far: its facet texture) + rune ring | the tier's DE colour (Fusion has one: ice) |
| `chaos` | Chaos Crystal | the Chaos Summoning Crystal's own prism and tip (a block model of DA's, `deco/crystal/chaos`) | prism + tip, no base | its own texture in every tier (no colour to change) |
| `ward` (new) | Ward Crystal | `WardModel` | half crystal (aurora) + both gyroscope rings; no dome | the tier's DE colour (Ward has one: rose) |
| `solar` (new) | Solar Crystal | `SolarModel` | core (aurora) + shell + gimbal rings + posts; no corner gems | Solar's own per tier |
| `catalyst` (new) | Monitor Crystal (the Crystal Network Monitor, id `crystal_catalyst`) | `CatalystModel` | crystal (aurora) + the network map (circle, links, dots, sweep) | the tier's DE colour (Catalyst has one: green) |

"The tier's DE colour" is the Rift Crystal's table (Draconic Evolution's crystal colours: drake cyan, wyvern violet,
draconic orange, chaotic red), so every style changes with the tier except Chaos.

## Design

- **Every Decorative Crystal has a block entity now** (`DecoCrystalTile`, saves nothing) and `DecoCrystalRenderer`
  draws the look. The base stays in the chunk's baked model (`base` on). The crystal parts of the blockstate and the
  OBJ models are gone.
- **Look option** (the `motion` property, same saved values): `still` = **Still**, `spin` = **Animated**, `bob` (old
  saves) = Animated. The picker's button is now "Look: Still / Animated".
  - Animated: the real block's motion (spin, rings, bob) on the client clock, the aurora shader inside "Animated range"
    and the far look past it or with "Animated crystals" off, exactly the real crystals' rule (`CrystalCache.far`,
    `CrystalCache.animated`). With "Batched draws" on, the aurora joins the shared draw (#260).
  - Still: one frozen frame (a fixed time per block, from its position, so a row is not all the same) in the far look:
    no shader, nothing moves. It costs the same vertex work as a real crystal's far look, no draw of its own.
- **Placing it on a face:** one pose for the whole look: the face turn (the blockstate's x / y turns, the same steps as
  the hitbox), the lean about the foot, then the real block's look moved 2 px down (its slab top is 5 px, the deco foot
  is 3 px, on the base or floating). The look is the real block's size.
- **Shared pieces, not copies:** the deco renderer holds one model of each kind (as the real renderers do) and calls
  their own methods. Where a real renderer drew a part inline, that part moved into a method both now call: the Rift's
  crystal and rings (`RiftModel.Frame.submitCrystal`), the Weave I/O gem (`WeaveRenderer.submitGem`), the Fusion
  Conductor's crystal placement and ring (`RenderTileFusionConductor.crystalPose` / `submitRing`). Ward and Catalyst
  get a crystal colour overload; their own call passes their own colour. Same calls, same order, same floats.
- **Culling and range:** the same as the real crystals: box = the block grown by half a block, the default 64-block
  block entity range, no off-screen drawing.
- **Old saves:** block id and every property value kept (`style`, `tier`, `facing`, `base`, `tilted`, `light`,
  `motion`); the three new styles are new values at the end. A still crystal saved before #361 has no block entity:
  when its chunk loads, `LoadMigrations` (#145) gives it one and tells the client (`DecoCrystalTile` sends an update
  packet), so it shows its look.
- **Item:** the base model plus a special item renderer that draws the style's Still look (the same code) in the
  item's tier.
- **Removed:** the OBJ crystal models, their materials and json, `tools/deco_crystal_mesh.py`. Nothing else used the
  OBJ loader setup (the real crystals read `crystal.obj` through CCL, which stays).

## What stays the same

- Every real crystal looks exactly as before: the moved pieces are the same code in a method; the real renderers'
  extraction and submit order do not change. The geometry tests from #261 and #260's `AuroraBatchTest` still pass.
- The block, item, recipe, loot (copy_state of the same six properties), hitbox rule, light steps, picker packet and
  screen layout rules.

## Bench (#223)

`BenchPlan` still places Decorative crystals (style Rift), every other one `spin` (now Animated) and the rest `still`.
Both halves now go through the renderer: the Animated half costs about what a Rift crystal's crystal and rings cost (no
portal), the Still half about what its far look costs. `decorativeSpinning` keeps its meaning (the Animated ones).

## Picked for the owner (#361)

- Still look / picked: a frozen frame in the far look (no shader, nothing moves) / other option: a frozen frame with
  the aurora still swirling inside "Animated range".
- Styles whose real block has one colour (Ward, Weave, Fusion, Network Monitor) / picked: the tier's DE colour (the Rift
  table) / other options: always their own colour (the tier does nothing), or a fifth "own colour" tier.
- Chaos / picked: its own texture in every tier / other option: tinted by the tier (its dark red texture turns muddy).
- Rift / picked: crystal and rings, no floating portal (it reaches 0.7 block above the block and belongs to the link)
  / other option: the portal too.
- Solar / picked: core, shell, gimbal and posts, no corner gems (they show links) / other option: the gems too.
- Network Monitor (Catalyst) / picked: the crystal and its network map / other option: the crystal only.
- Old `bob` / picked: shown and drawn as Animated (the value stays for old saves) / other option: a third look
  "Animated, bobbing".
- New styles / picked: Ward, Solar and Network Monitor added (the Crystal Network Monitor is in the owner's screenshots) / other option: only
  the eight in the issue.
- Item icon / picked: the Still look (an icon never runs the shader) / other option: the animated look in hand.
