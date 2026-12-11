# Glyph Tiles join into a rune square (#363)

Status: built in this job. Follow-up to the Glyph Tile (#356), from the owner's in-game check: tiles of the same tier
laid in a filled square show one large rune across all of them, light up together and work as one pressure plate.
A single tile keeps the #356 look and rules.

## What joins

- Glyph Tiles of the **same tier** (the same block) at the **same height**, in a **filled square** of 2 x 2, 3 x 3,
  4 x 4 or 5 x 5. The rune does not matter: the square takes one rune for all its tiles.
- 5 x 5 is the largest; a bigger floor splits into squares and single tiles.
- The config switch `[decorativeBlocks] connect` (#71) also switches this off: with it off, new squares stop forming
  (squares already built stay).

## How a tile knows its place: one blockstate property

`part` (0 to 54): 0 is a single tile; then for each size n (2, 3, 4, 5) its n x n places, row by row (x within z).
`GlyphRules.part(n, ox, oz)`, `size`, `offX`, `offZ` convert. One property, not three, so no state is wasted on a
place that can't exist (size 2 with offset 4).

State count per tier: 6 runes x 16 power x 2 pressed x 55 parts = 10,560 (was 192); 42,240 for the four tiers.
Without 4 x 4 it would be 7,488 per tier (39 parts). 4 x 4 is kept: a 4 x 4 floor would otherwise show a 3 x 3 rune and
seven loose tiles. Dropping it later is one change in `GlyphRules.SIZES` and the art script.

A block entity was the other way: no extra states, but every tile would need its own data, a save format and a sync
packet, and the model would have to read it. A blockstate needs none of that and the client model reads it for free.

## How a square is found (GlyphRules.best)

Only when a tile is **placed** (or pushed in by a piston) and when a tile of a square is **removed**; never per tick
and never on a plain redstone change.

- Placing a tile: look at every square of size 5, then 4, 3, 2 that contains the new tile, corners in order of lowest
  x, then lowest z. The first one that fits wins. A square fits when every place in it is a tile of the same block
  that is either single or in a square that lies wholly inside it. So squares grow (a 2 x 2 becomes part of a 3 x 3
  when the 3 x 3 is filled), but a new square never cuts into a square that sticks out of it.
- Removing a tile of a square: its other tiles become single, then each of them (lowest x, then lowest z) tries to
  join again by the same rule. Breaking the middle of a 3 x 3 leaves eight single tiles (every 2 x 2 in it needs the
  middle); breaking a corner leaves a 2 x 2 and four singles.
- Cost: at most 25 + 16 + 9 + 4 candidate squares of at most 25 places each (about 1,000 block reads) per placed
  tile. Stable: a square never moves unless one of its own tiles goes.

The result can depend on the order tiles are placed in a floor wider than 5 (which 5 x 5 forms first); a square
laid on its own always forms when its last tile goes in.

## Which rune shows

The square takes the rune of its corner tile (lowest x, lowest z) when it forms. Right-clicking any tile of the
square turns the rune of the whole square (sneak: back). When the square breaks up, its tiles keep that rune.

## The big rune art

One texture per tier, rune and size, drawn by `tools/make_deco_glyphs.py` across the whole square: the polished
frame round the outside, the tier studs in the corners, a carved ring (the "rune circle") and the rune scaled up
inside it, with a wider groove. The glow overlay has the same cut. Files: `textures/block/deco/glyph_square/<rune>_<tier>_<n>.png`
and `glow_<rune>_<tier>_<n>.png`.

Each tile shows its slice: the client model (`GlyphSquareModel`) wraps the tile's baked model and points the top
face (and the glow's top face) at the slice of the big texture for its place. No model files per place (that would be
about 2,600 model files); the blockstate and models of #356 stay as they are.

The big glow pulses with two frames blended (bright, dim; 40 ticks each), the same 4-second breath as the single
tile's 16 frames, so memory stays low at 64x (a 5 x 5 glow is 320 x 320 a frame there).

Files: 4 tiers x 6 runes x 4 sizes x (top + glow) = 192 textures and 96 .mcmeta per scale (16x in the mod, 32x and
64x in the HD packs).

## Shared glow and pressing

- **Glow:** a square's signal is the strongest signal any of its tiles gets from outside. A tile still reads a
  neighbouring tile only for strong signal (#356), and tiles give none, so the tiles never feed each other: the
  square's glow is not an input. Every tile stores that one value in `power`.
- **Pressure plate:** anyone standing on any tile of the square presses all of it: every tile gives signal 15, the
  whole square lights at 15. The check runs on the tile that was stepped on, over the whole square's top, and lets go
  20 ticks after the last one steps off.
- **No update storms:** a change to the square writes each tile that changes with client updates only (no neighbour
  updates inside the square), then, if the pressed signal changed, tells each block round the outside of the square
  once. A tile in the square never wakes another tile in the same square.
- **Writes only on real change (#264):** a tile is written only when its own value changes; a redstone clock next to
  a square writes each tile once per real change of the square's signal.

## Not done

- A square that loses a tile without block updates (a `/setblock` or `/fill` with `strict`) keeps its old look until
  a tile of it is placed or broken again.
