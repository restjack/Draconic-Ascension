---
navigation:
  title: "Chrono Crystal"
  parent: machines/index.md
  icon: draconicascension:drake_chrono_crystal
  position: 27
item_ids:
  - draconicascension:drake_chrono_crystal
  - draconicascension:wyvern_chrono_crystal
  - draconicascension:draconic_chrono_crystal
  - draconicascension:chaotic_chrono_crystal
  - draconicascension:creative_chrono_crystal
---

# Chrono Crystal

A **Chrono Crystal** speeds up the blocks in a cube around it: machines (anything that ticks by itself, like furnaces, smokers and hoppers) and growing plants (crops, saplings, sugar cane, berries, vines, cactus, bamboo, nether wart, chorus flowers, budding amethyst, dripstone). Grass, mycelium, leaves, ice, snow, farmland, coral and copper are not sped up. It comes in four tiers, plus a Creative one.

| Tier | Speed | Largest cube | Power for each block it speeds up |
|---|---|---|---|
| Drake | 2x | 7 x 7 x 7 | 3 x base a tick |
| Wyvern | 4x | 9 x 9 x 9 | 6 x base a tick |
| Draconic | 8x | 11 x 11 x 11 | 12 x base a tick |
| Chaotic | 16x | 13 x 13 x 13 | 24 x base a tick |
| Creative | the server's top speed | 13 x 13 x 13 | free |

The base is 8 OP by default, so a Drake crystal speeding up one furnace uses 24 OP a tick. The server sets the base, the radius of each tier and a top speed for every crystal.

## Using it

1. Place it, and feed it energy from a cable or a crystal binder.
2. Set the cube with the **Rad** and **Off** rows (X, Y and Z): the radius goes up to the tier's limit, and the cube can be moved off the crystal by up to that limit too. The eye in the side column (or **Show range** in Settings) draws the cube in the world.
3. Pick what it **Speeds up**: Machines, Growth or Both.
4. The list shows each machine in the cube and one row for each kind of growing block. Tick rows and pick **All**, **Allow** or **Deny**, and give each row its own speed (Off, 2x, 4x ... up to the tier's speed): a slower row costs less. Each row shows its power a tick.
5. Switch it **On**. The stats box shows how many blocks it speeds up and what a tick costs in all.

Short of energy, it waits and speeds nothing up. The **Control** tab sets how redstone runs it.

## Rules

- Crystals do not stack. Where two cubes overlap, the crystal that runs the block fastest speeds it up; with the same speed, just one of them does. A crystal that leaves a block out (Off, or not on its list) leaves it to the next one.
- A crystal with no power, switched off or stopped by redstone leaves its blocks to the next crystal in range. One that ran out of power starts again once it holds a second's worth.
- Spawners, reactors, energy cores, other speed-up blocks, the Chaos Crux and Chaos Planter Feeder, and AgriTech planters (so Chaos Fragments still need the Chaos Guardian) are never sped up, nor are blocks that gain nothing (chests and other storage, energy I/O, relay and wireless crystals, pylons, Rift Vaults, Rift Crystals, Rift Tanks and Weave blocks) or that would be unsafe (Celestial Manipulators, Ward Crystals, Chaos Summoning Crystals, Dislocator Pedestals, the fusion crafting core and injectors). They show greyed in the list, and the tooltip says why. Servers and packs change this with the block tag `draconicascension:chrono_blocked` (and `chrono_no_gain`) and the server's own list.
- Growth speeds up only the blocks in the tag `draconicascension:chrono_growth`.
- Another player's Ward Crystal or claim keeps it out of those chunks.
- Only the owner, their team or an op can change its settings.
- Jade shows its state, what it speeds up and what it costs.

## Sped-up machines

A sped-up machine works and draws power as many times faster as its speed. Draconic Ascension machines measure the power they really draw over the last second, so their screens and Jade show the real number, and Jade says "Sped up 16x by Chrono Crystal". The Crystal Quarry's Jobs card and Readout also multiply their speed and time left.

In the crystal's list, **Chrono** is what the crystal pays for a row, and **Normal -> now** is the block's own draw before and after the speed-up (measured). Blocks whose draw can't be read safely show "-". The stats box shows both totals: the crystal's cost and the blocks' extra draw.

Draconic Ascension blocks, the Quarry too, can be sped up unless the server turns that off (`speedDaBlocks` in the server config, or single blocks in its `blocked` list).

## Recipes

The Drake crystal is crafted from Draconium, a clock, a Draconium Core and a **Dragon Heart**, so it comes after the Ender Dragon (a respawned dragon drops another heart). Each tier above is fused from the one below: the Wyvern one with a Wyvern Core, two clocks and a Nether Star; the Draconic one with two Awakened Cores, a Draconic Energy Core, two Awakened Draconium Ingots and Dragon's Breath; the Chaotic one with two Chaotic Cores, a Chaotic Energy Core, a Chaos Shard and an Echo Shard.

<Recipe id="draconicascension:chrono_crystal/drake_chrono_crystal" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:chrono_crystal/wyvern_chrono_crystal" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:chrono_crystal/draconic_chrono_crystal" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:chrono_crystal/chaotic_chrono_crystal" fallbackText="This recipe is switched off on this server." />
