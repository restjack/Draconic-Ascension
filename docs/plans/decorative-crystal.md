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
| `field` | Field Crystal | `FieldCrystalModel` | half crystal (aurora) + its steel ring | the tier's DE colour (#370: the real crystal is one teal, its tier shows on the slab strip in these colours) |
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
  draws the look. (#365: only Animated crystals now; a Still one is in the chunk mesh, see below.) The base stays in the chunk's baked model (`base` on). The crystal parts of the blockstate and the
  OBJ models are gone.
- **Look option** (the `motion` property, same saved values): `still` = **Still**, `spin` = **Animated**, `bob` (old
  saves) = Animated. The picker's button is now "Look: Still / Animated".
  - Animated: the real block's motion (spin, rings, bob) on the client clock, the aurora shader inside "Animated range"
    and the far look past it or with "Animated crystals" off, exactly the real crystals' rule (`CrystalCache.far`,
    `CrystalCache.animated`). With "Batched draws" on, the aurora joins the shared draw (#260).
  - Still: one frozen frame (a fixed time per block, from its position, so a row is not all the same) in the far look:
    no shader, nothing moves. It costs the same vertex work as a real crystal's far look, no draw of its own. (#365:
    baked into the chunk mesh, one fixed frame per state.)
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
  packet), so it shows its look. (#365: the fix now matches the block entity to the look both ways.)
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

# Static mesh for Still crystals (#365)

The Still look cost the same vertex work every frame as a real crystal's far look, though nothing in it moves. #365
puts it in the chunk mesh, and gives Animated crystals past "Animated range" the same frozen look with no vertex
written a frame. Real crystals do not change.

## Design

- **One source of geometry.** The static mesh is captured from the very code the block renderer runs: when models are
  baked (`ModelEvent.BakingCompleted`, render thread), `DecoStaticMeshes` runs `DecoLooks.extract` + `submit` for each
  style and tier at the Still frame into a recording collector (`DecoCapture`), which keeps every vertex (position,
  texture corner, normal, colour, light) and the Chaos prism's block quads. Nothing is drawn. No geometry is copied.
- **Into chunk quads.** Each captured quad becomes a `BakedQuad` on the block atlas (the textures the looks use are
  block textures, so they are atlas sprites): placed with the block renderer's own pose (`DecoLooks.place`), lit as the
  entity shader lights it (the two level lights, worked out once per vertex and kept in the colour, `DecoStaticGeo`),
  its own light kept as light emission (full bright stays full bright; parts drawn with the block's light take the
  world's light). Translucent faces get a reversed back quad (the entity pipelines draw both sides, the chunk mesh
  culls). The Weave gem's edge lines become thin tubes (the chunk mesh has no lines). Quads are made per state on first
  use and kept.
- **Still crystals:** every Still state's block model is wrapped (`DecoStaticModel`, `ModelEvent.ModifyBakingResult`):
  the base as before plus the crystal's quads, flat lit, unculled. **No block entity**: `newBlockEntity` returns one only
  for the Animated look, and turning a crystal Still removes it. Nothing ticks, extracts or draws a Still crystal a frame.
- **Animated crystals inside "Animated range":** unchanged (the #260 batched aurora and the motion stay).
- **Animated crystals past the range, or with "Animated crystals" off:** the block renderer draws nothing and only lists
  the crystal; `DecoFarDraw` draws the same static quads from GPU buffers kept per state and light (up to 96 meshes), the
  way chunk sections are drawn: the terrain pipelines, block atlas and light map, one section uniform per crystal, all
  listed crystals of a layer in one render pass, solid and cutout after the opaque chunk layers, translucent after the
  translucent ones, farthest first. No vertex is written a frame. A crystal is either drawn by the renderer or listed,
  never both, so there is no double drawing or z-fighting at the switch distance; the frozen look is the Still look,
  so the switch shows the motion stopping, not a new shape.
- **Old saves:** nothing changes in saved data (same block id, properties and values). A Still crystal saved by #361
  has a block entity; when its chunk loads, the `LoadMigrations` fix removes it (it holds nothing). An Animated crystal
  missing one gets it. The state count is unchanged (no new property).
- **Item icon:** unchanged (the special item renderer draws the Still look with the same code).

## Cost per frame

N crystals in view, V = vertices of one crystal's look (a few hundred to a few thousand, by style; the static mesh has a
few more: the back sides of translucent faces and the line tubes).

| Crystals | Before #365: draws | Before: vertices written | #365: draws | #365: vertices written |
|---|---|---|---|---|
| N Still | its share of the batched far-look draws | N x V | 0 (in the chunk sections) | 0 |
| N Animated, near | as #361 (batched aurora, #260) | N x V | same | same |
| N Animated, far | its share of the batched far-look draws | N x V | 1 to 3 per crystal in one render pass per layer group, no state change between them | 0 |

The static mesh costs once: chunk vertex memory (about V per Still crystal, made when its chunk section is meshed) and
one small GPU mesh per state and light for far Animated crystals.

## Bench (#223)

New steps after the old ones, on the same 200 spots: `crystals_200_real_only` (the 150 real crystals alone),
`deco_200_still`, `deco_200_animated` and `deco_200_animated_far` (range 0). Each step's result has `mix`,
`decorativeStill` and `decorativeSpinning`; the script's table shows real and deco still/animated counts.

## Picked for the owner (#365)

- Frozen frame / picked: one fixed frame per state (the item icon's), so a row of Still crystals all show the same
  frame / other option: a frame per block from its position (it would need a state per frame or a block entity).
- "Animated crystals" off / picked: Animated crystals show the frozen static look, as past the range / other option:
  the moving far look.
- Weave gem edges / picked: thin tubes (0.2 px half width) / other option: no edges in the static look.
- Bench deco steps / picked: style Rift, the spot's tier, as the mixed steps.

# Picker and item icons (#367)

The owner's check of #361: the picker's style and tier buttons (item icons) looked like the old flat icons. They
already drew the real look, but at the placed size on the base, seen from the block icon angle: the base filled the
icon and the crystal was a few pixels tall.

- **Icons show the crystal.** The item model picks by display context: in the GUI (inventory slots and the picker's
  buttons) only the crystal, its Still look in the item's tier, scaled to fill the icon (`"fit": true` on the special
  renderer). The size comes from the look's box in the #365 static mesh capture (`DecoStaticMeshes.box`,
  `DecoStaticGeo.fit`), so each style fills its icon the same way. In hand, on the ground and in frames it stays the
  placed crystal on its base.
- The picker draws these item icons (style row in the picked tier, tier row in the picked style), so it follows with no
  screen change; the icons do not depend on the font or theme.
- **Nothing old was left to remove:** #361 already removed the OBJ crystal models; `crystal_<tier>` textures are still
  used by the base's glowing band and the break particle.
- The `deco_crystal` export shot needs no change (it shows the same item icons).

## Picked for the owner (#367)

- GUI icon / picked: the crystal alone, fitted to the icon / other option: the base too, with the crystal larger than
  placed.
- Fit / picked: the longest side of the look's box fills 95% of the icon's block, centred / other option: a fixed scale
  for every style (tall ones would be cut, small ones tiny).

# Chaos and Monitor icons (#368)

In the #367 icons, two styles read badly: the Chaos prism (its own texture is nearly black) was a dark bar, worst on the
light theme, and the Monitor's wide, faint network map set the fit, so its crystal was tiny. GUI icons only; the placed
block, hand, ground and frames do not change, nor the other seven styles' icons.

- **Monitor:** the GUI icon draws the crystal alone (no network map), and the fit uses that crystal's box
  (`DecoStaticGeo.iconCrystalOnly`; the box comes from a second capture of the icon drawing, `DecoLooks.submitIcon`).
  Its colour is the tier colour lifted toward white (`DecoStaticGeo.iconTint`, `DecoLooks.extractIcon`), so it reads
  on the dark theme too, like the Field and Ward icons.
- **Chaos:** the GUI icon adds a light lift: a shell just outside the prism (0.05 px), drawn additively, red toward
  the veins (0xFF5060), brighter on top than on the sides and least underneath (`DecoStaticGeo.LIFT`: up 0.84,
  north/south 0.60, west/east 0.44, down 0.24), so the prism reads as dark red with brighter veins and its facets differ.

## Picked for the owner (#368)

- Monitor icon / picked: the crystal alone / other option: the map shrunk around a larger crystal.
- Chaos icon / picked: an additive light lift, brighter on top / other options: full-bright (the texture stays black),
  or a turn (black facets stay black).

# Tier colours and tooltips (#370)

The owner's look at the picker found the Field tiers all teal (Chaotic navy), the Ward tiers green / red / green /
black, the four Chaos tiers alike and the Solar style tooltip past the screen edge.

- **The cause of the odd colours:** the far look (icons and every Still or far crystal) packs its tint with CCL's
  `Colour.packRGBA(float...)`, which does not clamp: a channel over 1 spills into the next byte. The Ward's DE tier
  colours (x 0.8 x 1.4) went over 1 in one channel each, so cyan, violet, orange and red came out green, red, green and
  black; the Field's Chaotic teal (x 1.4) lost its green and turned navy. `client/FarTint` packs with each channel
  clamped; the Field, Ward, Solar and Monitor models use it (the real blocks' far looks too: the real Field Chaotic and
  Solar Draconic far crystals had the same spill). The Rift already clamped.
- **The real crystals:** the Field Crystal is teal in every tier (a little brighter each tier); the Ward Crystal is rose
  in every tier; both show their tier on the slab's strip (cyan / violet / orange / red, the DE colours). So the deco
  Field now takes the tier's DE colour, as the Ward, Weave, Fusion and Monitor do; placed crystals follow (the static
  mesh is captured with the same look code).
- **Chaos:** the real Chaos Summoning Crystal has one look. In the picker the tier still picks the base's colour, so
  the tier row stays; each tier's icon gets a light tint of its colour (`DecoStaticGeo.liftRgb`: the #368 lift moved
  0.4 toward the tier colour), and the tier tooltip says the tier sets the base's colour. Placed Chaos crystals are
  unchanged.
- **Tooltips:** the picker's tooltips wrap (`ui/WrappedTooltip`, `ui/TooltipWidth`): at most 200 px, or the room
  beside the mouse, then the vanilla positioner flips them at the right edge.

## Picked for the owner (#370)

- Field deco tier colours / picked: DE tier colours (the real block's strip colours) / other option: the real teal
  ramp, made stronger.
- Chaos tier row / picked: keep it (it sets the base), light tier tint on the icons, tooltip line / other options:
  hide or disable the row for Chaos (would hide the base choice), or tint the placed prism too.
