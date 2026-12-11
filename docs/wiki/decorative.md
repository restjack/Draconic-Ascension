# Decorative Blocks

Blocks to build with, in four colour versions: **Drake** (blue), **Wyvern** (purple), **Draconic** (orange) and **Chaotic** (red). They look different but work the same, and one does not upgrade into the next. 29 blocks in each version, 116 in all, plus the Rainbow Crystal Light and the Decorative Crystal. Feature switch: `decorative` (new in 1.10.0; on by default in new config files, so an older server config has it off until it is switched on).

The tier part of every recipe:

| Tier | Tier part |
|---|---|
| Drake | Draconium Dust |
| Wyvern | Draconium Ingot |
| Draconic | Awakened Draconium Dust |
| Chaotic | Tiny Chaos Fragment |

## Building set

| Block | Recipe | Notes |
|---|---|---|
| Polished Stone | 8 Cobbled Deepslate around the tier part: 8 | The base of the set |
| Stone Bricks | 4 Polished Stone: 4, or the stonecutter | |
| Stone Tiles | 4 Stone Bricks: 4, or the stonecutter | |
| Chiseled Stone | 2 Polished Stone Slabs, or the stonecutter | |
| Stairs, slabs and walls | Usual shapes (walls: 6 in two rows make 6), or the stonecutter (1 block to 1 wall) | Of the polished stone, the bricks and the tiles; walls of the chiseled stone too. Walls join Crystal Fences and Fence Gates |
| Crystal Wall | 5 Stone Bricks and an Amethyst Shard: 6, or the stonecutter | A glowing crystal on each post, light 7 |
| Stone Pillar | 2 Polished Stone, one on the other: 2, or the stonecutter (1 to 1) | Standing or lying, like a log. Pillars of the same tier in a line join: a cap in the tier colour at each end, a plain fluted middle. Walls and fences join it (#355) |
| Stone Capital | 3 Polished Stone Slabs over a Stone Pillar: 2, or the stonecutter (1 Polished Stone to 1) | The wide carved top of a pillar. A full block; its look flares 2 px past the block on each side that has no full block or capital next to it, so a row of capitals is one long band. A pillar under it ends with no cap of its own (#355) |
| Stone Base | A Stone Pillar over 3 Polished Stone Slabs: 2, or the stonecutter (1 Polished Stone to 1) | The wide carved foot of a pillar, the capital upside down: it flares 2 px past the block at the bottom, on each side that has no full block or base next to it. A standing pillar on it ends with no bottom cap; a pillar between a base and a capital shows no caps (#364) |
| Glyph Tile | 4 Polished Stone round a Redstone Dust: 4 | A floor tile with a carved rune: right-click with an empty hand for the next of six runes, sneak + right-click for the one before. A redstone signal lights the rune in the tier colour with a slow pulse (signal 1 dim, 15 full; the block light follows). A player or mob standing on it gives signal 15, like a stone pressure plate, and lights it; it lets go a second after they step off. A pressed tile does not light the tiles next to it (#356). Tiles of the same tier in a filled square (2 x 2 to 5 x 5) join into one big rune in a carved ring: the corner tile's rune, turned for the whole square from any tile; one glow at the strongest signal any tile gets; one pressure plate (stand on any tile and all of them give the signal). Breaking a tile splits the square (#363) |

## Fences, gates, doors and trapdoors

| Block | Recipe | Notes |
|---|---|---|
| Crystal Fence | Polished Stone and Amethyst Shard, fence shape: 3 | Thick posts, glowing band and crystal, solid panels. Light 7 |
| Crystal Fence Gate | Amethyst Shard and Polished Stone, gate shape | Opens like a wooden gate, iron sounds. Two of the same tier and facing stacked in a 1 by 2 opening join into one tall gate (no frame line between) that opens and closes as one, by hand or redstone |
| Crystal Door | Polished Stone and Amethyst Shard, door shape: 3 | 2 blocks high: dark frame, a tier-coloured strip, a glowing crystal handle. Opens by hand or redstone, both halves together, iron door sounds. Two of the same tier side by side, hinges on the outside, make a double door that moves as one; a signal at either door opens both, and they stay open until neither has one (#362). Villagers and zombies can't open it (#298) |
| Crystal Trapdoor | Polished Stone and Amethyst Shard, trapdoor shape: 2 | The door's look in one block: dark frame, a tier-coloured strip, a glowing crystal in the middle. Top or bottom half, like any trapdoor. Opens by hand or redstone, iron trapdoor sounds (#349) |

## Lights

| Block | Recipe | Light | Notes |
|---|---|---|---|
| Crystal Light | 3 Amethyst Shards, the tier part, a Polished Stone Slab: 4 | 14 when on | Floor, wall or ceiling, like an amethyst cluster. Redstone: Without signal to start (a signal turns it off). 36 shapes (cube to start) and the redstone mode: sneak + use it in hand for a picture list, or sneak + use a placed light with an empty hand. A broken light keeps its shape (and a changed mode) |
| Rainbow Crystal Light | One Crystal Light of each tier: 4 | 14 when on | Its colour fades slowly through the rainbow (a 48 second cycle). Same 36 shapes and modes |
| Rift Lamp | Redstone Lamp + the tier part | 15 when on | Redstone: With signal to start, like a Redstone Lamp. Sneak + use with an empty hand for the next mode. The core pulses slowly |
| Crystal Lantern | Lantern + Amethyst Shard + the tier part | 15 when on | Stands on a block or hangs under one. Redstone: Always on to start; sneak + use with an empty hand for the next mode |

Redstone modes (same words as the machine screens): **Always on**, **With signal** (lit only with a signal), **Without
signal** (a signal turns it off). Jade shows the mode when it is not Always on.

The Inverted Crystal Light and Inverted Rift Lamp were removed in #129: they are the plain block in the other mode
now. Placed ones change into it when their chunk loads (same tier, shape and facing; they light the same way), and old
items still place it. You can no longer craft them.

## Rift theme

| Block | Recipe | Light | Notes |
|---|---|---|---|
| Rift Rune Stone | 8 Polished Stone around an Ender Pearl: 8 | 6 | Glowing cracks with a pulse running through them |
| Energy Trim | 2 Glass Panes, the tier part, 2 Polished Stone Slabs, Redstone: 16 | 7 | A 2 px strip with a flowing line. Floors, walls, ceilings; strips on the same face join, and strips that meet on two faces bend round the corner: inside corners, over block edges and round pillars (same tier only). No collision |

## Decorative Crystal

| Block | Recipe | Light | Notes |
|---|---|---|---|
| Decorative Crystal | 2 Amethyst Shards over a Polished Drake Stone: 2 | 0, 5, 10 (to start) or 15 | One block (#224). The crystal of a DA block, drawn by that block's own look (#361): Rift Crystal, Field Crystal, Weave Gem, Celestial Crystal, Fusion Crystal, Chaos Crystal, Ward Crystal, Solar Crystal or Monitor Crystal, in the Drake, Wyvern, Draconic or Chaotic colour, with its rings. Floor, wall or ceiling. Sneak + use (in hand, or a placed one with an empty hand) opens the picker: style, tier, base on / off, straight / leaning, light, and the look: Animated (moves and shimmers like the real crystal; past Animated range it stops in the Still look) or Still (one frozen frame, plain, built into the world's mesh so it costs nothing a frame, #365). The broken crystal keeps every pick; the hitbox is the crystal's size |

## Trophy Pedestal

Recipe: the tier part over Chiseled Stone over 3 Polished Stone Slabs. Shows one item floating over its top: right-click with an item to put one in, with an empty hand to take it back. Sneak + right-click with an empty hand turns spinning on or off. Four colour versions that work the same. The player who places it owns it: only the owner, their team or an operator can put, take or turn spinning on or off (anyone can look); a pedestal from before this belongs to the first player who puts or takes an item. Only the owner and their team can take the item out, even by breaking it: if anyone else breaks it (or an explosion does), the item stays saved on the pedestal item that drops, and placing that puts it back on, still with the old owner. When the owner, their team or an op breaks it (or nobody owns it yet), the item drops. A comparator reads 15 while it holds something. Light 7.
