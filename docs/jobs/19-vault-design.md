# Rift Vault: the look (job 19 design, for step 2b)

Mockup: `19-assets/rift-vault.html`. It is self-contained: every texture is inlined as a data URI, and only three.js r128
loads from cdnjs (serve the folder over http, for example `python -m http.server`, if your browser blocks `file://`).
The files in `19-assets/textures/` are ready to ship. `19-assets/gen.py` + `vault-template.html` rebuild all of them
and the page (`python docs/jobs/19-assets/gen.py`, needs Pillow and numpy).

The mockup maps the **real 64×64 files** onto the model with a straight port of Minecraft 26.1.2's
`ModelPart.Cube` (same vertices, same face-to-UV rules). What you see there is what the BER will draw. Use
"UV debug texture" to compare with the game (see "Checking the UVs").

## The idea in one line
A **dark draconium strongbox** in the shape of DE's Draconium Chest, with a **lit tier trim**, a **recessed code strip**
on the lid holding **three full-bright colour inlays**, a heavy **tier-metal latch** whose socket holds the **scope gem**,
and a **tier-tinted rift swirl** under the lid that comes alive as it opens.

## Fit with DE and DA
- **Same silhouette and UV layout as DE's Draconium Chest** (which is vanilla's: lid 14×5×14, base 14×10×14, 64×64).
  DE's is a light greyscale panel-and-rivet design for dye tinting; ours keeps its frame black (`#161616`), panel
  bevels and corner rivets but goes dark, like DA's `gadget_frame` and the rift textures.
- Tier colours follow the spec (Drake orange, Wyvern purple, Draconic gold, Chaotic black/red). Drake is a deep
  ember orange and Draconic a bright yellow gold so the two never get mixed up side by side.
- The rift swirl is the same idea and render path as job 14's Riftglass (`PortalPaneRenderer`): a greyscale strip,
  frames stepped in code, tinted, additive.
- Nothing is taken from DimStorage, Ender Storage or Sophisticated Storage art. (Ender Storage puts three wool
  buttons on top of the lid; ours are inlays in a recessed strip on the front, plus a gem latch.)

## Files (copy map for 2b)
Copy `19-assets/textures/` into `src/main/resources/assets/draconicascension/textures/`:

| File | What | Used by |
|---|---|---|
| `block/rift_vault/drake.png`, `wyvern.png`, `draconic.png`, `chaotic.png` | 64×64 body texture per tier (body, lid, latch, both gems, inlay mask) | BER (raw `Identifier`, not an atlas sprite) |
| `block/rift_vault/<tier>_particle.png` | 16×16 lid-top look | block model `particle` (break/hit particles) |
| `block/rift_vault/uv_debug.png` | flat colour per face, white corner pixel | test only, **don't ship** |
| `misc/rift_vault_swirl.png` + `.mcmeta` | 16 frames of 16×16, greyscale | BER swirl quads |
| `item/rift_colour_key.png` | key, metal (layer0) | colour key item |
| `item/rift_colour_key_crystal.png` | white crystal mask in the bow (layer1) | colour key item, tinted |
| `item/wyvern_rift_vault_kit.png`, `draconic_…`, `chaotic_…` | tier-up kits | kit items |

The vault **item** has no texture of its own: it renders the same model through a special model renderer (see "Item").

## Model (BER, `LayerDefinition` 64×64)
Built like vanilla `ChestModel`: y up, **front = +z** (the latch side), lid hinge at the back. Rotate by facing the
way `ChestRenderer.modelTransformation` does (`Axis.YP.rotationDegrees(-facing.toYRot())` around 0.5, 0, 0.5).

| Part | `texOffs` | `addBox(x, y, z, w, h, d)` | Pivot (child of) | Render |
|---|---|---|---|---|
| `bottom` | 0, 19 | 1, 0, 1, 14, 10, 14 | 0, 0, 0 (root) | body |
| `lid` | 0, 0 | 1, 0, 0, 14, 5, 14 | 0, 9, 1 (root) | body |
| `latch` | 0, 0 | 6, −4, 14, 4, 4, 1 | 0, 9, 1 (root), same `xRot` as lid | body |
| `gem_team` | 0, 43 | 7, −3, 14.5, 2, 2, 1 | 0, 9, 1, same `xRot` | glow, only when scope = Team |
| `gem_owner` | 8, 43 | 7, −3, 14.5, 2, 2, 1 | 0, 9, 1, same `xRot` | glow, only when scope = Personal |
| `inlay_0` | 16, 43 | 3, 1, 13.5, 2, 2, 1 | 0, 9, 1, same `xRot` | glow, tinted colour 0 |
| `inlay_1` | 16, 43 | 7, 1, 13.5, 2, 2, 1 | 0, 9, 1, same `xRot` | glow, tinted colour 1 |
| `inlay_2` | 16, 43 | 11, 1, 13.5, 2, 2, 1 | 0, 9, 1, same `xRot` | glow, tinted colour 2 |

In block pixels (closed, facing south): the latch is x 6–10, y 5–9 and stands out to z 16; the gem is x 7–9, y 6–8
and stands 0.5 px proud of the latch; the inlays are x 3–5, 7–9, 11–13 at y 10–12 and stand 0.5 px proud of the lid
front (z 15.5). `inlay_0` is the **left** one as you face the vault. Lid open: `lid.xRot = -(open × π/2)` as vanilla,
and the latch, gems and inlays copy it. That's 8 cubes, 48 quads, plus 4 swirl quads.

The lid and base overlap at y 9–10 exactly as in vanilla; the texture paints both the same there, so there is no
visible z-fight.

### Box UV (from `ModelPart.Cube`, 26.1.2 sources)
For `texOffs(u, v)` and a box `w × h × d`:

| Face | u range | v range | How it lands |
|---|---|---|---|
| DOWN (−y) | u+d … u+d+w | v … v+d | top row of the region = front (+z) edge |
| UP (+y) | u+d+w … u+d+2w | v … v+d | stored upside down: top row = front edge |
| WEST (−x) | u … u+d | v+d … v+d+h | sides are **rotated 180°** against the file |
| NORTH (−z, back) | u+d … u+d+w | v+d … v+d+h | rotated 180° |
| EAST (+x) | u+d+w … u+2d+w | v+d … v+d+h | rotated 180° |
| SOUTH (+z, front) | u+2d+w … u+2d+2w | v+d … v+d+h | rotated 180° |

`ChestRenderer` draws y-up with no flip, so the first texture row of a side face lands at the **bottom** of the face.
That's why vanilla's chest texture looks upside down. `gen.py` paints each face as seen and turns it with
`put_face()`, so anyone editing the PNGs by hand should keep that in mind: **the side strips in the file are upside
down and mirrored**.

### Body texture map (64×64, same for every tier)
| Region (u, v, w × h) | Face | Painted |
|---|---|---|
| 14, 0, 14×14 | lid DOWN (inside of the lid) | tier-dark 1 px rim around a void; the swirl quad covers the inner 12×12 |
| 28, 0, 14×14 | lid UP (top) | black frame, lit tier trim ring, dark riveted panel, hollow rift diamond in the tier colour (Chaotic adds red cracks) |
| 0, 14, 14×5 / 14, 14 / 28, 14 | lid W / N / E | lit tier line on top, dark panel, tier-dark lip |
| 42, 14, 14×5 | lid S (front) | lit tier line on top, **recessed code strip** (cols 1–12, rows 1–3 seen) with three sockets under the inlays |
| 14, 19, 14×14 | base DOWN | dark panel |
| 28, 19, 14×14 | base UP (inside floor) | void with a tier-dark rim; the floor swirl covers it |
| 0, 33 / 14, 33 / 28, 33 / 42, 33, each 14×10 | base W / N / E / S | tier line under the lid, riveted dark panel, tier line near the foot, black plinth; the front adds a shadow plate behind the latch |
| 0, 0, 10×5 | latch | tier metal, lit top/left, dark bottom/right, **empty 2×2 socket** in the middle (= Public) |
| 0, 43, 6×3 | gem_team | emerald `#2FE39A` (lit `#C8FFE4`, shade `#0B7A50`) |
| 8, 43, 6×3 | gem_owner | sapphire `#3CA8FF` (lit `#D2F0FF`, shade `#1A46AA`) |
| 16, 43, 6×3 | inlay mask | **white/greyscale** bevel (255 / 236 / 206, sides 186): only ever drawn tinted |
| everything else | — | transparent, free |

### Tier colours
| Tier | Trim `T` | Lite | Dark | Panel | Swirl tint (= `T`) |
|---|---|---|---|---|---|
| Drake | `#E8661C` | `#FFB070` | `#6A2608` | `#2E2A36` | `#E8661C` |
| Wyvern | `#9248F2` | `#D2ADFF` | `#30105E` | `#2E2A36` | `#9248F2` |
| Draconic | `#FFC23A` | `#FFF2B0` | `#7A4A00` | `#2E2A36` | `#FFC23A` |
| Chaotic | `#E0182E` | `#FF7A86` | `#3A0008` | `#1A1517` (near black) | `#E0182E` |

## Layers and render types
| Layer | What | Render type | Light | Colour |
|---|---|---|---|---|
| Body | bottom, lid, latch | `RenderTypes.entityCutoutCull(body)` (what `ChestModel` uses) | world light | white |
| Gem | `gem_team` or `gem_owner` (none for Public) | `RenderTypes.entityCutout(body)` | `FULL_BRIGHT` | white |
| Inlays | `inlay_0..2` | `RenderTypes.entityCutout(body)` | `FULL_BRIGHT` | dye colour × pulse |
| Swirl, lid | 2 quads under the lid | `RenderTypes.eyes(SWIRL)` (additive, as `PortalPaneRenderer.SURFACE`) | `FULL_BRIGHT` | tier `T`, alpha = lid openness |
| Swirl, floor (Should) | 2 quads on the inside floor | `RenderTypes.eyes(SWIRL)` | `FULL_BRIGHT` | tier `T` at 55 %, alpha = lid openness |

**Why `entityCutout` + `FULL_BRIGHT` for the "emissive" parts:** it's what makes them ignore the night, and it needs no
blending, so no sorting trouble. An extra `eyes` pass on the inlays (same parts, same colour at ~40 %) would add a soft
bloom; leave it out unless the inlays look flat in game.

**Inlay colour:** `DyeColor.getTextureDiffuseColor()` per channel colour, then **raise each RGB channel to at least
`0x2A`** so black (`#1D1D21`) and grey still read as a lit inlay at night. The mockup does the same.

**Pulse** (another player has this channel's screen open): multiply the inlay colour by `0.55 + 0.45 × (0.5 + 0.5 ×
sin(2π × t))`, t in seconds (1 Hz). Needs one synced "others viewing" flag or count from the server; when it is 0,
the factor is 1.

### Swirl quads
`misc/rift_vault_swirl.png`: 16 frames of 16×16 stacked vertically, greyscale on opaque black (additive, so black is
nothing). The `.mcmeta` (`frametime 2`, `interpolate`) documents the timing; as in `PortalPaneRenderer`, a raw texture
does not animate by itself, so **step the frames in the BER**: `ft = ticks / 2`, `f = floor(ft) mod 16`,
`v = f / 16 … (f + 1) / 16`. Draw frame `f` at alpha `1 − frac(ft)` and frame `f + 1` at `frac(ft)` for the crossfade.

- **Lid:** in the lid's pose (after its `xRot`), a quad at lid-local y = −0.02 px, x 2–14, z 1–13, facing down
  (−y). The second (crossfade) quad goes 0.01 px further down.
- **Floor (Should):** in the block frame, y = 10.02 px, x 2–14, z 2–14, facing up, u mirrored, frames offset by 8 so
  the two layers never match.
- **Alpha** = `min(1, eased × 1.6)`, where `eased` is the lid's eased openness; draw nothing when it is closed (skip
  the quads, which also saves the work for every closed vault).

## Motion
| What | Look | Build |
|---|---|---|
| Slow lid | 1 s to open or close (vanilla is 0.5 s) | lid controller speed **0.05 / tick** instead of vanilla's 0.1, eased `1 − (1 − x)³` |
| Fusion tier-up lid burst | the lid snaps open (speed 0.25), the tier changes while it is up, a shimmer rises, then it closes slowly | client event on tier change, ~18 ticks open |
| Remote open shimmer | ~60 motes in the tier lite colour rise in a ring (r 0.55–0.7 block) around the vault for 1.4 s | client particles on a server event; vanilla `REVERSE_PORTAL` tinted or DE's `ParticlePortal` |
| Inlay pulse | see above | synced viewer flag |
| Scope | no gem / emerald / sapphire on the latch | from the synced scope |

## Hit areas (colour key on an inlay)
Block-local pixels for a vault facing south (rotate for other facings): the clicked face must be the front, then
y 10–12 and x 3–5 → inlay 0, x 7–9 → inlay 1, x 11–13 → inlay 2. A click elsewhere on the front (the gaps, the latch)
opens the vault as usual. If the block shape is vanilla's chest box (1, 0, 1 → 15, 14, 15), the hit lands on z = 15;
the inlays stand 0.5 px in front of it, which doesn't matter for the x/y test.

## Item
- **Vault item:** a special item model (the way vanilla chests use `minecraft:chest` in `items/*.json`) that draws
  the same model **closed**, with the inlays from the item's stored colours and the gem from its stored scope. GUI pose
  as `template_chest`: rotation 30, 45, 0, scale 0.625. The mockup's "Items" row renders exactly that. At 16 px the
  three inlays are 2×2 px dots each, readable as a colour code. If they turn out too small in game, scale only the
  inlay cubes ×1.5 in the GUI context.
- **Colour key:** one item, two layers. The easiest path with no client code: when the key's dye changes, also write
  vanilla's `minecraft:dyed_color` component (hidden in the tooltip) with `DyeColor.getTextureDiffuseColor()`, and
  tint layer1 with the built-in `minecraft:dye` source:
  ```json
  { "model": { "type": "minecraft:model", "model": "draconicascension:item/rift_colour_key",
      "tints": [ { "type": "minecraft:constant", "value": -1 }, { "type": "minecraft:dye", "default": 16383998 } ] } }
  ```
  with `models/item/rift_colour_key.json` = `item/generated`, `layer0` `item/rift_colour_key`, `layer1`
  `item/rift_colour_key_crystal`. (`16383998` is white's `#F9FFFE`.) The mockup shows all 16.
- **Kits:** `item/generated`, one texture each. Same family as the injector kits (a tier arrow over a base), but the
  base is a little vault with its three inlay dots.

## Sound brief (all vanilla events, no new files)
| Event | Sound | Volume, pitch | Note |
|---|---|---|---|
| Open | `block.ender_chest.open` + `entity.enderman.teleport` | 0.5, 0.75 + 0.25, 0.6 | heavier than a chest; the low teleport gives the rift whoosh |
| Close | `block.ender_chest.close` + `block.amethyst_block.chime` | 0.5, 0.7 + 0.4, 0.6 | a low thunk with a soft crystal ring |
| Hum while open | `block.beacon.ambient` | 0.25, 0.6 | client loop (`AbstractTickableSoundInstance`) at the vault while the lid is open, fading with the lid |
| Remote open at the vault | `block.respawn_anchor.charge` | 0.3, 1.4 | with the shimmer |
| Fusion tier-up | `block.beacon.power_select` + `block.end_portal_frame.fill` | 0.6, 1.0 + 0.6, 0.8 | with the lid burst |
| Colour set on an inlay | `block.amethyst_block.hit` | 0.6, pitch 0.8 + 0.05 × dye index | each colour sounds a little different |
| Locked (no access) | `block.chest.locked` | 1.0, 1.0 | vanilla's own "locked" click |

Register them as DA sound events (`rift_vault.open`, `.close`, `.hum`, …) whose `sounds.json` entries point at these
vanilla sounds (`"type": "event"`), so a resource pack can replace them later. Avoid vanilla's `block.vault.*`: that is
the trial-chamber Vault, a different block players already know.

## Checking the UVs in game
Temporarily point the BER at `block/rift_vault/uv_debug.png` and open the mockup with "UV debug texture" on. Each face
is one flat colour (blue west, green north/back, red east, yellow south/front, grey bottom, light grey top) with a
white pixel that must sit at the **top-left of the face as you look at it** (magenta on top faces: seen from above
with the front towards you, the back-left corner). If the game shows the same as the mockup, the real textures are right too.

## Cost
- One BER per vault: 48 model quads + 4 swirl quads only while open. Same order as a vanilla chest.
- Three render types per vault (body cutout, glow cutout, swirl eyes); the swirl is skipped when closed.
- No atlas work: raw textures, as job 14.

## Risks
- **Shader packs** (Iris/Oculus) may still shade `FULL_BRIGHT` cutout parts a little, and `eyes` can look different.
  The inlays and gems still show their colours.
- **Black inlays** read as dark grey because of the `0x2A` floor; that is on purpose (otherwise black = invisible).
- **Hand-editing the PNGs:** side strips are stored rotated 180° (see Box UV). Edit `gen.py` instead, or check with
  the UV debug texture.
- **GUI item size:** the inlays are 2 px dots in a 16 px icon (see Item for the fallback).

## The "must" list (cut in this order)
1. **Must:** body model + 4 tier textures, inlays tinted full bright, gem by scope.
2. **Must:** lid swirl (2 quads, frame stepping), slow lid, item special model with the colour code, colour key tint,
   kit textures.
3. **Should:** floor swirl, inlay pulse, open/close/hum sounds.
4. **Nice:** remote-open shimmer, fusion lid burst, colour-set chime.
