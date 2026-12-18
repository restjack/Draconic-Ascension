# Compact Energy Core (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `gadgets` (shared with the
Rift Magnet, on by default); the full in-game page is
`assets/draconicevolution/guides/draconicevolution/guide/energy_core/compact_energy_core.md`. Numbers are the defaults
in `[compactEnergyCore]` of `config/draconicascension-common.toml`.

## What it is

A one-block energy store for the mid game: no stabilizers, no multiblock. Each tier holds less than the Draconic Energy
Core one step up.

| Tier | Stores | In / out per tick |
|---|---|---|
| Drake | 4M OP | 64k OP/t |
| Wyvern | 64M OP | 512k OP/t |
| Draconic | 1G OP | 4M OP/t |
| Chaotic | 16G OP | 32M OP/t |

The rate is the most that goes in, and the most that goes out, each tick, shared by all sides.

## Look

A slab with a small floating orb above it, like a tiny Energy Core. The orb grows and brightens as the core fills. Inside
it turns a nebula swirl, with a see-through swirl shell around it turning the other way. Cyan for Drake, Wyvern and
Draconic, orange for Chaotic. Rings like stabilizer rings circle it: none on Drake, one on Wyvern, two on Draconic,
three on Chaotic.

## Screen

Right-click it.

- **Numbers:** stored and fill, flow in and out (per tick, over the last second), time until full or empty, and the
  tier's rate.
- **Sides:** each side is **In** (takes power), **Out** (gives power to the block there by itself) or **Off**. Set them
  on the 3D drawing, or all at once with the **Every side: In / Out / Off** buttons. Out sides share the rate evenly.
- **Control** side tab: Always on, With signal, Without signal or Always off. Only the Out sides follow it; In sides
  always take power.
- **Channel storage:** switch it on and pick a Rift channel. The core becomes that channel's battery: spare power fills
  it, and it gives power back when the channel's inputs stop. Its sides keep working at the same time. For reach and
  fees it counts as a Rift crystal of its tier: Drake 500 blocks, Wyvern 2,000 blocks (both in its own dimension),
  Draconic its whole dimension, Chaotic any dimension. It took the place of the old Rift Cell.
- Only the owner, the owner's team or an operator can change it.

## Power and redstone

- Works with OP and FE cables, Draconic crystals and anything that reads energy.
- **Comparator:** 0 only when empty, 15 only when full, the steps in between follow how full it is.

## Breaking and upgrading

Breaking it keeps the energy and every setting (sides, Control, channel storage) on the item; whoever places it next owns
it. The Fusion upgrade (the tier below as the catalyst) keeps both too. A Creative Compact Energy Core (creative only)
never runs dry and never fills.

## Recipes

| Tier | How |
|---|---|
| Drake | Crafting table: Draconic's Wyvern Energy Controller in the middle, a Draconium Core on each side, Draconium Ingots in the corners, Redstone Blocks above and below |
| Wyvern | Fusion on the Drake core: 2 Wyvern Energy Cores, 2 Draconium Blocks, 2 Wyvern Cores |
| Draconic | Fusion on the Wyvern core: 2 Draconic Energy Cores, 2 Awakened Draconium Blocks, 2 Awakened Cores |
| Chaotic | Fusion on the Draconic core: 2 Chaotic Energy Cores, 2 Large Chaos Fragments, 2 Chaotic Cores |

## ComputerCraft

With CC: Tweaked installed it is a `compact_energy_core` peripheral: energy, flow, rate, tier and side modes. The method
list is on the [ComputerCraft](computercraft.md) page. `getTier` returns `drake`, `wyvern`, `draconic` or `chaotic`.

## Config

In `config/draconicascension-common.toml`, one block per tier (`[compactEnergyCore.drake]` to
`[compactEnergyCore.chaotic]`). Changes apply when the file is saved. On a server, players see the server's numbers in
tooltips.

| Key | Drake | Wyvern | Draconic | Chaotic |
|---|---|---|---|---|
| `capacity` | 4,000,000 | 64,000,000 | 1,000,000,000 | 16,000,000,000 |
| `ratePerTick` | 64,000 | 512,000 | 4,000,000 | 32,000,000 |

A lowered `capacity` never deletes energy: a core above the new cap keeps it until it is spent.
